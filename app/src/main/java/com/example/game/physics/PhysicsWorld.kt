package com.example.game.physics

import com.example.game.math.Vec3
import com.example.game.math.clamp
import com.example.game.math.lerpF
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class PhysicsWorld {
    val player = PlayerState()
    val arm = ArmController()
    val objects = mutableListOf<PhysObject>()
    val colliders = mutableListOf<StaticCollider>()
    val dinosaurs = mutableListOf<Dinosaur>()
    val particles = mutableListOf<ParticleFx>()
    val tracers = mutableListOf<TracerFx>()
    val bloodDecals = mutableListOf<BloodDecal>()

    var currentLevelIndex = 0
        private set
    var currentLevel: LevelSpec = LevelCatalog.getLevel(0)
        private set

    @Volatile
    var terrainDirty = true

    var worldTime = 0f
    var flashPos = Vec3.ZERO
    var flashColor = Vec3.ZERO
    var flashTimer = 0f

    var levelCleared = false
    var evacTriggered = false
    var gameOver = false
    var discoveredLogs = mutableSetOf<Int>()
    var dinosNeutralized = 0
    var objectiveText = ""
    var lastSubtitledSpeech = ""
    var subtitleTimer = 0f

    var fireCooldown = 0f
    private var prevFireHeld = false
    private var heartbeatTimer = 0f
    private var smokeTimer = 0f
    private var wildlifeTimer = 2.8f
    private val pendingEvents = mutableListOf<GameEvent>()

    init {
        loadLevel(0, resetCampaign = true)
    }

    fun resetWorld() {
        loadLevel(currentLevelIndex, resetCampaign = false)
    }

    fun startCampaignAt(levelIndex: Int) {
        loadLevel(levelIndex, resetCampaign = true)
    }

    fun advanceToNextLevel() {
        val next = (currentLevelIndex + 1).coerceAtMost(LevelCatalog.levels.lastIndex)
        loadLevel(next, resetCampaign = false, preserveGear = true)
    }

    fun loadLevel(
        levelIndex: Int,
        resetCampaign: Boolean = false,
        preserveGear: Boolean = false
    ) {
        val carriedHeld = if (preserveGear) {
            arm.heldObjectId?.let { id -> objects.find { it.id == id } }
        } else null
        val carriedStowed = if (preserveGear) {
            player.stowedObjId?.let { id -> objects.find { it.id == id } }
        } else null
        val savedMedkits = if (preserveGear) player.medkits else 1

        currentLevelIndex = levelIndex.coerceIn(0, LevelCatalog.levels.lastIndex)
        currentLevel = LevelCatalog.getLevel(currentLevelIndex)
        TerrainData.activeArchetype = currentLevel.archetype
        terrainDirty = true

        objects.clear()
        colliders.clear()
        dinosaurs.clear()
        particles.clear()
        tracers.clear()
        bloodDecals.clear()
        pendingEvents.clear()

        if (resetCampaign) {
            discoveredLogs.clear()
            dinosNeutralized = 0
        }

        worldTime = 0f
        flashTimer = 0f
        flashColor = Vec3.ZERO
        fireCooldown = 0f
        prevFireHeld = false
        wildlifeTimer = 2.5f
        levelCleared = false
        evacTriggered = false
        gameOver = false
        objectiveText = currentLevel.initialObjective
        lastSubtitledSpeech = currentLevel.introSpeech
        subtitleTimer = 5.2f

        val startY = TerrainData.heightAt(currentLevel.startPos.x, currentLevel.startPos.z)
        player.pos = Vec3(currentLevel.startPos.x, startY, currentLevel.startPos.z)
        player.vel = Vec3.ZERO
        player.yaw = currentLevel.startYaw
        player.pitch = -0.02f
        player.hp = if (preserveGear) player.hp.coerceAtLeast(65f) else 100f
        player.stamina = 100f
        player.isSprinting = false
        player.isCrouching = false
        player.isGrounded = true
        player.adsBlend = 0f
        player.stowedObjId = null
        player.carriedPropId = null
        player.hasBlueCard = false
        player.hasRedCard = false
        player.medkits = savedMedkits
        player.damageFlash = 0f
        player.cameraShake = 0f

        arm.heldObjectId = null
        arm.resetPose()

        buildLevelFromSpec(currentLevel)

        // Restore player's carried weapons across sectors
        var nextId = (objects.maxOfOrNull { it.id } ?: 0) + 1
        if (carriedHeld != null && carriedHeld.kind.isWeapon) {
            val copy = carriedHeld.copy(id = nextId++, isHeld = true, isStowed = false)
            objects.add(copy)
            arm.heldObjectId = copy.id
        }
        if (carriedStowed != null && carriedStowed.kind.isWeapon) {
            val copy = carriedStowed.copy(id = nextId++, isHeld = false, isStowed = true)
            objects.add(copy)
            player.stowedObjId = copy.id
        }
    }

    private fun buildLevelFromSpec(spec: LevelSpec) {
        var nextColId = 1
        for (c in spec.colliders) {
            val baseY = TerrainData.heightAt(c.x, c.z) + c.hy + c.yOffset
            val pos = Vec3(c.x, baseY, c.z)
            colliders.add(
                StaticCollider(
                    id = nextColId++,
                    kind = c.kind,
                    pos = pos,
                    halfExtents = Vec3(c.hx, c.hy, c.hz),
                    color = c.color,
                    unlocked = c.unlocked,
                    basePos = pos
                )
            )
        }

        var nextObjId = 1
        for (o in spec.objects) {
            val y = TerrainData.heightAt(o.x, o.z) + o.hy + o.yExtra
            objects.add(
                PhysObject(
                    id = nextObjId++,
                    kind = o.kind,
                    pos = Vec3(o.x, y, o.z),
                    halfExtents = Vec3(o.hx, o.hy, o.hz),
                    ammo = o.ammo,
                    maxAmmo = o.maxAmmo,
                    reserveAmmo = o.maxAmmo * 3,
                    damage = o.damage,
                    recoilImpulse = o.recoil,
                    weightDroop = o.droop,
                    logId = o.logId
                )
            )
        }

        var nextDinoId = 1
        for (d in spec.dinosaurs) {
            dinosaurs.add(
                Dinosaur(
                    id = nextDinoId++,
                    species = d.species,
                    pos = Vec3(d.x, TerrainData.heightAt(d.x, d.z), d.z),
                    yaw = d.yaw
                )
            )
        }
    }

    fun drainEvents(): List<GameEvent> {
        if (pendingEvents.isEmpty()) return emptyList()
        val copy = pendingEvents.toList()
        pendingEvents.clear()
        return copy
    }

    fun getCrosshairPrompt(): String? {
        if (player.carriedPropId != null) {
            val nearDock = colliders.firstOrNull {
                it.kind == ColliderKind.POWER_DOCK && !it.unlocked &&
                    it.pos.distanceTo(player.eyePos) < 3.4f
            }
            val carried = objects.find { it.id == player.carriedPropId }
            if (carried?.kind == ObjectKind.POWER_CELL && nearDock != null) {
                return "[X] SLOT POWER CELL"
            }
            return "[X] DROP ${carried?.kind?.displayName?.uppercase() ?: "PROP"}"
        }

        val eye = player.eyePos
        val lookDir = Vec3.fromYawPitch(player.yaw, player.pitch)

        // Check static interactive world elements (keypads, switches, docks, helipad)
        var bestPrompt: String? = null
        var bestDist = 3.2f
        for (col in colliders) {
            if (!col.isActive) continue
            val d = col.pos.distanceTo(eye)
            if (d > bestDist) continue
            val aimDot = (col.pos - eye).normalized().dot(lookDir)
            if (aimDot < 0.62f && d > 1.7f) continue
            when (col.kind) {
                ColliderKind.KEYPAD_BLUE -> if (!col.unlocked) {
                    bestDist = d
                    bestPrompt = if (player.hasBlueCard) "[X] SWIPE BLUE CARD" else "LOCKED (BLUE KEYCARD)"
                }
                ColliderKind.KEYPAD_RED -> if (!col.unlocked) {
                    bestDist = d
                    bestPrompt = if (player.hasRedCard) "[X] SWIPE RED CARD" else "LOCKED (RED KEYCARD)"
                }
                ColliderKind.GATE_SWITCH -> if (!col.unlocked) {
                    bestDist = d
                    bestPrompt = "[X] PULL OVERRIDE SWITCH"
                }
                ColliderKind.HELIPAD_BEACON -> if (!evacTriggered && currentLevel.requiresEvacBeacon) {
                    bestDist = d
                    bestPrompt = if (player.hasRedCard) "[X] ACTIVATE EVAC BEACON" else "EVAC LOCKED (RED CARD)"
                }
                ColliderKind.DESTRUCTIBLE_LOCK -> if (!col.unlocked) {
                    bestDist = d
                    bestPrompt = "PADLOCK (SHOOT OR BASH [RB])"
                }
                else -> {}
            }
        }

        // Check physical objects
        for (obj in objects) {
            if (obj.isHeld || obj.isStowed || obj.exploded) continue
            val d = obj.pos.distanceTo(eye)
            if (d > bestDist) continue
            val aimDot = (obj.pos - eye).normalized().dot(lookDir)
            if (aimDot < 0.65f && d > 1.65f) continue
            bestDist = d
            bestPrompt = when (obj.kind) {
                ObjectKind.AUDIO_LOG -> "[X] PLAY FIELD LOG"
                ObjectKind.MED_INJECTOR -> "[X] TAKE BIO-MED (+1)"
                ObjectKind.KEYCARD_BLUE, ObjectKind.KEYCARD_RED -> "[X] TAKE ${obj.kind.displayName.uppercase()}"
                ObjectKind.CRATE, ObjectKind.WOOD_PLANK, ObjectKind.BARREL_EXPLOSIVE, ObjectKind.POWER_CELL ->
                    "[X] CARRY ${obj.kind.displayName.uppercase()}"
                else -> "[X] EQUIP ${obj.kind.displayName.uppercase()}"
            }
        }
        return bestPrompt
    }

    fun step(rawDt: Float, input: ControlInput) {
        val dt = rawDt.coerceIn(0.001f, 0.045f)
        worldTime += dt

        if (subtitleTimer > 0f) subtitleTimer = (subtitleTimer - dt).coerceAtLeast(0f)
        if (fireCooldown > 0f) fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)
        if (flashTimer > 0f) {
            flashTimer = (flashTimer - dt).coerceAtLeast(0f)
            if (flashTimer <= 0f) flashColor = Vec3.ZERO
        }
        if (player.damageFlash > 0f) player.damageFlash = (player.damageFlash - dt * 1.8f).coerceAtLeast(0f)
        if (player.cameraShake > 0f) player.cameraShake = (player.cameraShake - dt * 2.8f).coerceAtLeast(0f)

        // Charter / Plane wreckage smoke wherever PLANE_WRECK exists in the sector
        val planeWreck = colliders.firstOrNull { it.kind == ColliderKind.PLANE_WRECK }
        if (planeWreck != null) {
            smokeTimer -= dt
            if (smokeTimer <= 0f) {
                smokeTimer = 0.22f
                val wreckPos = planeWreck.pos + Vec3(0f, planeWreck.halfExtents.y + 0.5f, 0f)
                particles.add(
                    ParticleFx(
                        pos = wreckPos,
                        vel = Vec3((Random.nextFloat() - 0.5f) * 0.7f, 2.2f + Random.nextFloat(), (Random.nextFloat() - 0.5f) * 0.7f),
                        color = Vec3(0.24f, 0.23f, 0.22f),
                        size = 0.44f,
                        life = 1.6f,
                        maxLife = 1.6f
                    )
                )
            }
        }

        if (gameOver || evacTriggered || levelCleared) {
            updateDinosaursAndRagdolls(dt)
            updateParticles(dt)
            return
        }

        // Ambient tropical wildlife calls (seagulls on beach, macaws & forest frogs inland)
        wildlifeTimer -= dt
        if (wildlifeTimer <= 0f) {
            wildlifeTimer = 5.4f + Random.nextFloat() * 4.5f
            val type = if (currentLevelIndex == 0 || Random.nextFloat() < 0.62f) {
                GameEventType.AMBIENT_BIRD_CALL
            } else {
                GameEventType.AMBIENT_FOREST_ANIMAL
            }
            pendingEvents.add(GameEvent(type, intensity = 0.32f + Random.nextFloat() * 0.28f))
        }

        updatePlayer(dt, input)
        updateWeaponsAndInteractions(dt, input)
        updatePhysicsObjects(dt)
        updatePressurePlates()
        updateStaticGateAnimations(dt)
        updateDinosaursAndRagdolls(dt)
        updateParticles(dt)
        checkSectorExitReached()

        // Low-health heartbeat pulse
        if (player.hp in 1f..42f) {
            heartbeatTimer -= dt
            if (heartbeatTimer <= 0f) {
                heartbeatTimer = lerpF(0.45f, 1.05f, player.hp / 42f)
                pendingEvents.add(GameEvent(GameEventType.HEARTBEAT, intensity = 1f - player.hp / 50f))
            }
        }
    }

    private fun checkSectorExitReached() {
        if (currentLevel.requiresEvacBeacon) return
        val distToExit = Vec3(player.pos.x, 0f, player.pos.z)
            .distanceTo(Vec3(currentLevel.exitPos.x, 0f, currentLevel.exitPos.z))
        if (distToExit <= currentLevel.exitRadius) {
            levelCleared = true
            lastSubtitledSpeech = "Marcus: Cleared ${currentLevel.title}. Moving north to the next sector."
            subtitleTimer = 4.0f
            pendingEvents.add(GameEvent(GameEventType.LEVEL_CLEARED, message = "${currentLevel.title} Cleared"))
        }
    }

    private fun updatePlayer(dt: Float, input: ControlInput) {
        val adsSensMult = lerpF(1.0f, 0.52f, player.adsBlend)
        player.yaw += input.lookDeltaYaw * adsSensMult
        player.pitch = clamp(player.pitch - input.lookDeltaPitch * adsSensMult, -1.38f, 1.32f)

        if (input.crouchToggled) {
            player.isCrouching = !player.isCrouching
            if (player.isCrouching) player.isSprinting = false
        }

        val fwd = Vec3(sin(player.yaw), 0f, -cos(player.yaw)).normalized()
        val right = Vec3(cos(player.yaw), 0f, sin(player.yaw)).normalized()
        val moveDir = (fwd * input.moveY + right * input.moveX)
        val moveMag = moveDir.length().coerceAtMost(1f)

        val wantsSprint = (input.sprintHeld || input.moveY > 0.86f) && !player.isCrouching && !input.adsHeld && moveMag > 0.65f
        if (wantsSprint && player.stamina > 8f) {
            player.isSprinting = true
            player.stamina = (player.stamina - 18f * dt).coerceAtLeast(0f)
            if (player.stamina <= 0.5f) player.isSprinting = false
        } else {
            player.isSprinting = false
            val regenRate = if (moveMag < 0.1f) 24f else 14f
            player.stamina = (player.stamina + regenRate * dt).coerceAtMost(player.maxStamina)
        }

        val targetAds = if (input.adsHeld && !player.isSprinting && player.carriedPropId == null) 1f else 0f
        player.adsBlend = lerpF(player.adsBlend, targetAds, (dt * 11f).coerceAtMost(1f))

        val speed = when {
            player.isCrouching -> 3.0f
            player.adsBlend > 0.4f -> 3.6f
            player.isSprinting -> 8.1f
            else -> 5.4f
        }

        if (moveMag > 0.05f) {
            val wish = moveDir.normalized() * (speed * moveMag)
            player.vel = player.vel.copy(
                x = lerpF(player.vel.x, wish.x, (dt * 12f).coerceAtMost(1f)),
                z = lerpF(player.vel.z, wish.z, (dt * 12f).coerceAtMost(1f))
            )
            if (player.isGrounded) {
                player.walkBobPhase += dt * when {
                    player.isSprinting -> 14f
                    player.isCrouching -> 6f
                    else -> 10f
                }
            }
        } else {
            player.vel = player.vel.copy(
                x = lerpF(player.vel.x, 0f, (dt * 10f).coerceAtMost(1f)),
                z = lerpF(player.vel.z, 0f, (dt * 10f).coerceAtMost(1f))
            )
        }

        if (input.jumpPressed && player.isGrounded) {
            player.vel = player.vel.copy(y = 6.7f)
            player.isGrounded = false
            player.isCrouching = false
        }

        player.vel = player.vel.copy(y = player.vel.y - 16.5f * dt)

        var nextPos = player.pos + player.vel * dt
        nextPos = nextPos.copy(
            x = clamp(nextPos.x, -TerrainData.WORLD_EXTENT + 3f, TerrainData.WORLD_EXTENT - 3f),
            z = clamp(nextPos.z, -TerrainData.WORLD_EXTENT + 3f, TerrainData.WORLD_EXTENT - 3f)
        )

        val playerRadius = 0.42f
        val playerHeight = if (player.isCrouching) 1.15f else 1.80f

        var supportY = TerrainData.heightAt(nextPos.x, nextPos.z)
        for (col in colliders) {
            if (!col.isActive || col.kind == ColliderKind.SECTOR_EXIT || col.kind == ColliderKind.PRESSURE_PLATE) continue
            if (abs(nextPos.x - col.pos.x) > col.halfExtents.x + playerRadius + 0.2f) continue
            if (abs(nextPos.z - col.pos.z) > col.halfExtents.z + playerRadius + 0.2f) continue
            val min = col.pos - col.halfExtents
            val max = col.pos + col.halfExtents
            val overlapX = nextPos.x + playerRadius > min.x && nextPos.x - playerRadius < max.x
            val overlapZ = nextPos.z + playerRadius > min.z && nextPos.z - playerRadius < max.z
            if (overlapX && overlapZ) {
                if (player.pos.y >= max.y - 0.38f && nextPos.y <= max.y + 0.08f) {
                    supportY = max(supportY, max.y)
                } else if (nextPos.y < max.y && nextPos.y + playerHeight > min.y) {
                    val pushLeft = (nextPos.x + playerRadius) - min.x
                    val pushRight = max.x - (nextPos.x - playerRadius)
                    val pushFront = (nextPos.z + playerRadius) - min.z
                    val pushBack = max.z - (nextPos.z - playerRadius)
                    val minPush = minOf(pushLeft, pushRight, pushFront, pushBack)
                    nextPos = when (minPush) {
                        pushLeft -> nextPos.copy(x = min.x - playerRadius)
                        pushRight -> nextPos.copy(x = max.x + playerRadius)
                        pushFront -> nextPos.copy(z = min.z - playerRadius)
                        else -> nextPos.copy(z = max.z + playerRadius)
                    }
                }
            }
        }

        for (obj in objects) {
            if (obj.isHeld || obj.isStowed || obj.exploded || obj.id == player.carriedPropId) continue
            if (obj.kind != ObjectKind.CRATE && obj.kind != ObjectKind.BARREL_EXPLOSIVE && obj.kind != ObjectKind.WOOD_PLANK) continue
            if (abs(nextPos.x - obj.pos.x) > obj.halfExtents.x + playerRadius + 0.2f) continue
            if (abs(nextPos.z - obj.pos.z) > obj.halfExtents.z + playerRadius + 0.2f) continue
            val min = obj.pos - obj.halfExtents
            val max = obj.pos + obj.halfExtents
            val overlapX = nextPos.x + playerRadius > min.x && nextPos.x - playerRadius < max.x
            val overlapZ = nextPos.z + playerRadius > min.z && nextPos.z - playerRadius < max.z
            if (overlapX && overlapZ) {
                if (player.pos.y >= max.y - 0.40f) {
                    supportY = max(supportY, max.y)
                } else if (nextPos.y < max.y && nextPos.y + playerHeight > min.y) {
                    val pushVec = (obj.pos - nextPos).horizontalNormalized()
                    obj.vel += pushVec * 2.4f
                    nextPos = nextPos - pushVec * 0.03f
                }
            }
        }

        if (nextPos.y <= supportY) {
            val impactVy = player.vel.y
            if (!player.isGrounded && impactVy < -11.5f) {
                val fallDmg = ((abs(impactVy) - 11.5f) * 6.5f).coerceIn(8f, 48f)
                applyDamageToPlayer(fallDmg, isFall = true)
            }
            nextPos = nextPos.copy(y = supportY)
            player.vel = player.vel.copy(y = 0f)
            player.isGrounded = true
        } else {
            player.isGrounded = false
        }

        player.pos = nextPos
    }

    private fun applyDamageToPlayer(dmg: Float, isFall: Boolean) {
        if (gameOver) return
        player.hp = (player.hp - dmg).coerceAtLeast(0f)
        player.damageFlash = 1f
        player.cameraShake = max(player.cameraShake, if (isFall) 0.45f else 0.55f)
        pendingEvents.add(
            GameEvent(
                type = if (isFall) GameEventType.FALL_PAIN else GameEventType.PLAYER_HURT,
                intensity = (dmg / 32f).coerceIn(0.45f, 1.0f)
            )
        )
        if (player.hp <= 0f) {
            gameOver = true
            objectiveText = "Marcus Cole fell in ${currentLevel.title}."
            lastSubtitledSpeech = "Marcus: No... not like this..."
            subtitleTimer = 5f
            pendingEvents.add(GameEvent(GameEventType.PLAYER_DIED))
        }
    }

    private fun updateWeaponsAndInteractions(dt: Float, input: ControlInput) {
        val heldWeapon = arm.heldObjectId?.let { id -> objects.find { it.id == id } }
        arm.update(dt, player, heldWeapon, colliders)

        val lookDir = Vec3.fromYawPitch(player.yaw, player.pitch)
        val eye = player.eyePos

        if (heldWeapon != null) {
            val weaponSeatDist = 0f
            heldWeapon.pos = arm.handPos + arm.handForward * weaponSeatDist
            heldWeapon.vel = arm.handVel
            heldWeapon.yaw = atan2(-arm.handForward.x, -arm.handForward.z)
            heldWeapon.pitch = -kotlin.math.asin(clamp(arm.handForward.y, -0.99f, 0.99f))
            heldWeapon.roll = 0f
        }

        // Carried Heavy Prop (Crate, Timber Plank, Barrel, Power Cell) floats smoothly in front of crosshair
        val carriedProp = player.carriedPropId?.let { id -> objects.find { it.id == id } }
        if (carriedProp != null) {
            val holdDist = if (carriedProp.kind == ObjectKind.WOOD_PLANK) 2.1f else 1.55f
            val targetPos = eye + lookDir * holdDist
            val groundFloor = TerrainData.heightAt(targetPos.x, targetPos.z) + carriedProp.halfExtents.y + 0.05f
            val finalPos = targetPos.copy(y = max(targetPos.y, groundFloor))
            carriedProp.pos = carriedProp.pos.lerp(finalPos, (dt * 18f).coerceAtMost(1f))
            carriedProp.vel = Vec3.ZERO
            carriedProp.yaw = player.yaw
            carriedProp.pitch = 0f
            carriedProp.roll = 0f

            if (carriedProp.kind == ObjectKind.POWER_CELL) {
                tryInsertPowerCellIntoDock(carriedProp, maxDist = 2.1f)
            }
        }

        // LB: Bio-Med Quick Heal
        if (input.healPressed) {
            if (player.medkits > 0 && player.hp < player.maxHp - 1f) {
                player.medkits -= 1
                player.hp = (player.hp + 48f).coerceAtMost(player.maxHp)
                lastSubtitledSpeech = "Marcus: Bio-Med shot... steadies the pulse. (${player.medkits} left)"
                subtitleTimer = 3.0f
                pendingEvents.add(GameEvent(GameEventType.MED_USE))
            } else if (player.medkits <= 0) {
                lastSubtitledSpeech = "Marcus: No Bio-Med injectors left."
                subtitleTimer = 2.0f
                pendingEvents.add(GameEvent(GameEventType.EMPTY_CLICK))
            }
        }

        // R: Firearm Reload from Reserve Ammo
        if (input.reloadPressed && heldWeapon != null && heldWeapon.kind.isFirearm) {
            val needed = heldWeapon.maxAmmo - heldWeapon.ammo
            if (needed > 0 && heldWeapon.reserveAmmo > 0) {
                val transfer = min(needed, heldWeapon.reserveAmmo)
                heldWeapon.ammo += transfer
                heldWeapon.reserveAmmo -= transfer
                arm.triggerReload()
                lastSubtitledSpeech = "Marcus: Reloaded (${heldWeapon.ammo}/${heldWeapon.reserveAmmo})."
                subtitleTimer = 2.2f
                pendingEvents.add(GameEvent(GameEventType.RELOAD))
            } else {
                val speech = when {
                    heldWeapon.ammo <= 0 -> "Marcus: Completely dry!"
                    else -> "Marcus: Mag's topped off (${heldWeapon.ammo}/${heldWeapon.reserveAmmo})."
                }
                lastSubtitledSpeech = speech
                subtitleTimer = 2.2f
                pendingEvents.add(GameEvent(GameEventType.EMPTY_CLICK))
            }
        }

        // Y: Swap Equipped Weapon <-> Backup Slung Weapon
        if (input.swapPressed) {
            val stowed = player.stowedObjId?.let { id -> objects.find { it.id == id } }
            if (heldWeapon != null && stowed != null) {
                heldWeapon.isHeld = false
                heldWeapon.isStowed = true
                stowed.isStowed = false
                stowed.isHeld = true
                arm.heldObjectId = stowed.id
                player.stowedObjId = heldWeapon.id
                arm.triggerStowReach()
                pendingEvents.add(GameEvent(GameEventType.STOW_ITEM, message = "Swapped to ${stowed.kind.displayName}"))
            } else if (heldWeapon != null) {
                heldWeapon.isHeld = false
                heldWeapon.isStowed = true
                arm.heldObjectId = null
                player.stowedObjId = heldWeapon.id
                arm.triggerStowReach()
                pendingEvents.add(GameEvent(GameEventType.STOW_ITEM, message = "Slung ${heldWeapon.kind.displayName}"))
            } else if (stowed != null) {
                stowed.isStowed = false
                stowed.isHeld = true
                player.stowedObjId = null
                arm.heldObjectId = stowed.id
                arm.triggerStowReach()
                pendingEvents.add(GameEvent(GameEventType.GRAB_ITEM, message = "Equipped ${stowed.kind.displayName}"))
            }
        }

        // X: Smart FPS Interact / Pick up / Carry / Drop / Pull Switch / Swipe Keypad
        if (input.interactPressed) {
            if (carriedProp != null) {
                if (carriedProp.kind == ObjectKind.POWER_CELL && tryInsertPowerCellIntoDock(carriedProp, maxDist = 3.2f)) {
                    // Docked cleanly
                } else {
                    player.carriedPropId = null
                    carriedProp.vel = lookDir * 1.8f
                    pendingEvents.add(GameEvent(GameEventType.DROP_ITEM))
                }
            } else {
                performSmartFpsInteract(eye, lookDir)
            }
        }

        // RB: Throw Carried Prop OR Quick Melee Bash
        if (input.bashThrowPressed) {
            if (carriedProp != null) {
                player.carriedPropId = null
                carriedProp.vel = lookDir * (if (carriedProp.kind == ObjectKind.ROCK) 16f else 11.5f) + Vec3(0f, 2.4f, 0f)
                arm.triggerMeleeSwing()
                pendingEvents.add(GameEvent(GameEventType.DROP_ITEM))
            } else {
                arm.triggerMeleeSwing()
                performMeleeStrike((heldWeapon?.damage?.times(0.75f) ?: 18f).coerceAtLeast(18f), 2.15f)
            }
        }

        // RT: Fire Weapon or Melee Strike
        val justPressedFire = input.fireHeld && !prevFireHeld
        val wantsAuto = heldWeapon?.kind == ObjectKind.CARBINE
        if (input.fireHeld && (justPressedFire || wantsAuto) && fireCooldown <= 0f) {
            if (carriedProp != null) {
                // Firing while carrying drops/launches prop cleanly
                player.carriedPropId = null
                carriedProp.vel = lookDir * 10.5f + Vec3(0f, 2.0f, 0f)
                pendingEvents.add(GameEvent(GameEventType.DROP_ITEM))
                fireCooldown = 0.28f
            } else if (heldWeapon != null && heldWeapon.kind.isFirearm) {
                fireHeldWeapon(heldWeapon)
                fireCooldown = when (heldWeapon.kind) {
                    ObjectKind.CARBINE -> 0.11f
                    ObjectKind.SHOTGUN -> 0.65f
                    else -> 0.22f
                }
            } else if (justPressedFire) {
                arm.triggerMeleeSwing()
                performMeleeStrike(heldWeapon?.damage?.coerceAtLeast(24f) ?: 16f, 2.15f)
                fireCooldown = 0.34f
            }
        }
        prevFireHeld = input.fireHeld
    }

    private fun performSmartFpsInteract(eye: Vec3, lookDir: Vec3) {
        // 1. Check world consoles / switches / keypads / helipad beacon first
        val nearCol = colliders
            .filter { it.isActive && !it.unlocked }
            .filter {
                it.kind == ColliderKind.KEYPAD_BLUE ||
                    it.kind == ColliderKind.KEYPAD_RED ||
                    it.kind == ColliderKind.GATE_SWITCH ||
                    (it.kind == ColliderKind.HELIPAD_BEACON && currentLevel.requiresEvacBeacon)
            }
            .mapNotNull { col ->
                val d = col.pos.distanceTo(eye)
                val aimDot = (col.pos - eye).normalized().dot(lookDir)
                if (d < 3.2f && (aimDot > 0.58f || d < 1.85f)) col to d else null
            }
            .minByOrNull { it.second }?.first

        if (nearCol != null) {
            when (nearCol.kind) {
                ColliderKind.GATE_SWITCH -> {
                    triggerGateSwitch(nearCol)
                    return
                }
                ColliderKind.KEYPAD_BLUE -> {
                    if (player.hasBlueCard) {
                        checkKeypadSwipe(nearCol.pos, ColliderKind.KEYPAD_BLUE, maxDist = 3.5f)
                    } else {
                        lastSubtitledSpeech = "Marcus: Requires the Blue Security Keycard."
                        subtitleTimer = 2.6f
                        pendingEvents.add(GameEvent(GameEventType.KEYPAD_DENIED))
                    }
                    return
                }
                ColliderKind.KEYPAD_RED, ColliderKind.HELIPAD_BEACON -> {
                    if (player.hasRedCard) {
                        checkKeypadSwipe(nearCol.pos, ColliderKind.KEYPAD_RED, maxDist = 3.5f)
                    } else {
                        lastSubtitledSpeech = "Marcus: Need the Red Override Keycard first."
                        subtitleTimer = 2.6f
                        pendingEvents.add(GameEvent(GameEventType.KEYPAD_DENIED))
                    }
                    return
                }
                else -> {}
            }
        }

        // 2. Otherwise pick up / interact with nearest looked-at PhysObject
        val candidate = objects
            .filter { !it.isHeld && !it.isStowed && !it.exploded }
            .mapNotNull { obj ->
                val eyeDist = obj.pos.distanceTo(eye)
                val horizDist = Vec3(obj.pos.x - player.pos.x, 0f, obj.pos.z - player.pos.z).length()
                val aimDot = (obj.pos - eye).normalized().dot(lookDir)
                if ((eyeDist < 3.2f && aimDot > 0.62f) || horizDist < 1.55f) {
                    obj to (eyeDist - aimDot * 0.5f)
                } else null
            }
            .minByOrNull { it.second }?.first ?: return

        when (candidate.kind) {
            ObjectKind.AUDIO_LOG -> triggerAudioLog(candidate)
            ObjectKind.MED_INJECTOR -> {
                candidate.exploded = true
                if (player.hp < 55f) {
                    player.hp = (player.hp + 48f).coerceAtMost(player.maxHp)
                    lastSubtitledSpeech = "Marcus: Bio-Med shot applied."
                    pendingEvents.add(GameEvent(GameEventType.MED_USE))
                } else {
                    player.medkits += 1
                    lastSubtitledSpeech = "Marcus: Pocketed Bio-Med Injector (Hold: ${player.medkits})."
                    pendingEvents.add(GameEvent(GameEventType.GRAB_ITEM))
                }
                subtitleTimer = 2.6f
            }
            ObjectKind.KEYCARD_BLUE -> {
                candidate.exploded = true
                player.hasBlueCard = true
                objectiveText = "Blue Security Card acquired! Use [X] on the Sector Gate reader."
                lastSubtitledSpeech = "Marcus: Got the Blue Security Card."
                subtitleTimer = 2.8f
                pendingEvents.add(GameEvent(GameEventType.GRAB_ITEM, message = "Blue Keycard"))
            }
            ObjectKind.KEYCARD_RED -> {
                candidate.exploded = true
                player.hasRedCard = true
                objectiveText = if (currentLevel.requiresEvacBeacon) {
                    "Red Override Card acquired! Activate the Summit Helipad Evac Beacon!"
                } else {
                    "Red Override Card acquired! Swipe at the Blast Gate terminal."
                }
                lastSubtitledSpeech = "Marcus: Got the Red Override Card."
                subtitleTimer = 2.8f
                pendingEvents.add(GameEvent(GameEventType.GRAB_ITEM, message = "Red Keycard"))
            }
            ObjectKind.CRATE, ObjectKind.WOOD_PLANK, ObjectKind.BARREL_EXPLOSIVE, ObjectKind.POWER_CELL -> {
                player.carriedPropId = candidate.id
                pendingEvents.add(GameEvent(GameEventType.GRAB_ITEM, message = "Carrying ${candidate.kind.displayName}"))
            }
            else -> {
                // Equip Weapon (one active + one slung backup)
                val currentHeld = arm.heldObjectId?.let { id -> objects.find { it.id == id } }
                if (currentHeld != null) {
                    if (player.stowedObjId == null) {
                        currentHeld.isHeld = false
                        currentHeld.isStowed = true
                        player.stowedObjId = currentHeld.id
                    } else {
                        // Drop old held gun at feet
                        currentHeld.isHeld = false
                        currentHeld.pos = player.pos + lookDir.horizontalNormalized() * 0.7f + Vec3(0f, 0.35f, 0f)
                        currentHeld.vel = lookDir.horizontalNormalized() * 1.4f
                    }
                }
                candidate.isHeld = true
                candidate.vel = Vec3.ZERO
                arm.heldObjectId = candidate.id
                arm.triggerStowReach()
                pendingEvents.add(GameEvent(GameEventType.GRAB_ITEM, message = "Equipped ${candidate.kind.displayName}"))
            }
        }
    }

    private fun tryInsertPowerCellIntoDock(cell: PhysObject, maxDist: Float): Boolean {
        val dock = colliders.firstOrNull {
            it.kind == ColliderKind.POWER_DOCK && !it.unlocked &&
                (it.pos.distanceTo(cell.pos) <= maxDist || it.pos.distanceTo(player.eyePos) <= maxDist + 0.5f)
        } ?: return false

        dock.unlocked = true
        cell.isHeld = false
        cell.used = true
        cell.exploded = true
        if (player.carriedPropId == cell.id) player.carriedPropId = null
        if (arm.heldObjectId == cell.id) arm.heldObjectId = null

        pendingEvents.add(GameEvent(GameEventType.POWER_INSERT, message = "Generator Powered"))
        val hasKeypad = colliders.any { it.kind == ColliderKind.KEYPAD_BLUE || it.kind == ColliderKind.KEYPAD_RED }
        if (hasKeypad) {
            objectiveText = "Backup power restored! Swipe the security keycard at the gate terminal."
            lastSubtitledSpeech = "Marcus: Power cell locked in! Gate terminal is online."
        } else {
            colliders.filter { it.kind == ColliderKind.GATE_DOOR }.forEach { it.unlocked = true }
            objectiveText = "Power restored! Main Blast Gate is opening."
            lastSubtitledSpeech = "Marcus: Generators roaring back to life—gate's opening!"
        }
        subtitleTimer = 4.0f
        return true
    }

    private fun triggerGateSwitch(switchCol: StaticCollider) {
        if (switchCol.unlocked) return
        switchCol.unlocked = true
        colliders.filter { it.kind == ColliderKind.GATE_DOOR }.forEach { it.unlocked = true }
        if (currentLevel.requiresEvacBeacon) {
            colliders.filter { it.kind == ColliderKind.POWER_DOCK }.forEach { it.unlocked = true }
            objectiveText = "Radio relay powered! Swipe the Red Override Card at the Helipad terminal."
            lastSubtitledSpeech = "Marcus: Relay switch threw backup juice to the helipad beacon!"
        } else {
            objectiveText = "Override Switch thrown! Proceed north through the Sector Exit beacon."
            lastSubtitledSpeech = "Marcus: Emergency override tripped—that gate's sliding open!"
        }
        subtitleTimer = 4.0f
        pendingEvents.add(GameEvent(GameEventType.SWITCH_PULL, message = "Override Switch Pulled"))
    }

    private fun updatePressurePlates() {
        for (plate in colliders) {
            if (plate.kind != ColliderKind.PRESSURE_PLATE || plate.unlocked) continue
            val playerOnPlate = abs(player.pos.x - plate.pos.x) < plate.halfExtents.x + 0.45f &&
                abs(player.pos.z - plate.pos.z) < plate.halfExtents.z + 0.45f &&
                abs(player.pos.y - plate.pos.y) < 1.1f
            val objOnPlate = objects.any { obj ->
                !obj.isHeld && !obj.isStowed && !obj.exploded && obj.id != player.carriedPropId &&
                    (obj.kind == ObjectKind.CRATE || obj.kind == ObjectKind.BARREL_EXPLOSIVE || obj.kind == ObjectKind.WOOD_PLANK) &&
                    abs(obj.pos.x - plate.pos.x) < plate.halfExtents.x + obj.halfExtents.x &&
                    abs(obj.pos.z - plate.pos.z) < plate.halfExtents.z + obj.halfExtents.z &&
                    abs(obj.pos.y - plate.pos.y) < 1.2f
            }
            if (playerOnPlate || objOnPlate) {
                plate.unlocked = true
                colliders.filter { it.kind == ColliderKind.GATE_DOOR }.forEach { it.unlocked = true }
                objectiveText = "Weighted Pressure Plate latched! Blast Gate unlocked."
                lastSubtitledSpeech = "Marcus: Hear that hydraulic release? Pressure pad unlocked the gate!"
                subtitleTimer = 4.0f
                pendingEvents.add(GameEvent(GameEventType.KEYPAD_UNLOCK, message = "Pressure Pad Triggered"))
            }
        }
    }

    private fun triggerAudioLog(logObj: PhysObject) {
        if (logObj.used) return
        logObj.used = true
        discoveredLogs.add(logObj.logId)
        val text = currentLevel.logTexts[logObj.logId]
            ?: "Dr. Vance: 'Site Zero was never meant to be contained.'"
        lastSubtitledSpeech = text
        subtitleTimer = 7.5f
        pendingEvents.add(GameEvent(GameEventType.AUDIO_LOG_FOUND, message = "Field Log #${logObj.logId + 1}", logId = logObj.logId))
    }

    private fun checkKeypadSwipe(cardPos: Vec3, keypadKind: ColliderKind, maxDist: Float = 3.2f) {
        val keypad = colliders.firstOrNull { it.kind == keypadKind } ?: return
        if (keypad.unlocked) return
        val unpoweredDock = colliders.firstOrNull { it.kind == ColliderKind.POWER_DOCK && !it.unlocked }
        if (unpoweredDock != null) {
            lastSubtitledSpeech = "Marcus: Panel's dead... need to find a Power Cell and slot it into the generator dock."
            subtitleTimer = 3.6f
            pendingEvents.add(GameEvent(GameEventType.KEYPAD_DENIED))
            return
        }
        if (cardPos.distanceTo(keypad.pos) <= maxDist || player.eyePos.distanceTo(keypad.pos) <= maxDist + 0.5f) {
            keypad.unlocked = true
            if (currentLevel.requiresEvacBeacon && keypadKind == ColliderKind.KEYPAD_RED) {
                evacTriggered = true
                objectiveText = "Evac Beacon Active — Rescue Helicopter Inbound!"
                lastSubtitledSpeech = "Marcus: Signal locked! Chopper is inbound to the summit!"
                subtitleTimer = 6.0f
                pendingEvents.add(GameEvent(GameEventType.EVAC_WIN, message = "Rescue Signal Sent!"))
            } else {
                colliders.filter { it.kind == ColliderKind.GATE_DOOR }.forEach { it.unlocked = true }
                objectiveText = "Gate unlocked! Proceed north through the Sector Exit beacon."
                lastSubtitledSpeech = "Marcus: Access granted. Gate is sliding open."
                subtitleTimer = 4.0f
                pendingEvents.add(GameEvent(GameEventType.KEYPAD_UNLOCK, message = "Sector Gate Unlocked"))
            }
        }
    }

    private fun fireHeldWeapon(weapon: PhysObject) {
        if (weapon.ammo <= 0) {
            lastSubtitledSpeech = "Marcus: Empty! Tap [R] to reload."
            subtitleTimer = 2.0f
            pendingEvents.add(GameEvent(GameEventType.EMPTY_CLICK))
            return
        }
        weapon.ammo -= 1
        arm.triggerRecoil(weapon.recoilImpulse * (1f - player.adsBlend * 0.30f))
        player.cameraShake = (player.cameraShake + weapon.recoilImpulse * 0.28f).coerceAtMost(0.38f)

        val eye = player.eyePos
        val lookDir = Vec3.fromYawPitch(player.yaw, player.pitch)
        val muzzlePos = weapon.pos + arm.handForward * weapon.halfExtents.z
        flashPos = muzzlePos
        flashColor = Vec3(1.6f, 1.05f, 0.42f)
        flashTimer = 0.08f

        val eventType = when (weapon.kind) {
            ObjectKind.SHOTGUN -> GameEventType.GUNSHOT_SHOTGUN
            ObjectKind.CARBINE -> GameEventType.GUNSHOT_CARBINE
            else -> GameEventType.GUNSHOT_PISTOL
        }
        pendingEvents.add(GameEvent(eventType, intensity = 1f))

        repeat(6) {
            particles.add(
                ParticleFx(
                    pos = muzzlePos,
                    vel = arm.handForward * (4f + Random.nextFloat() * 4f) + Vec3(
                        (Random.nextFloat() - 0.5f) * 2f,
                        (Random.nextFloat() - 0.5f) * 2f,
                        (Random.nextFloat() - 0.5f) * 2f
                    ),
                    color = Vec3(1f, 0.78f, 0.25f),
                    size = 0.05f,
                    life = 0.14f,
                    maxLife = 0.14f
                )
            )
        }

        val camRight = Vec3(cos(player.yaw), 0f, sin(player.yaw)).normalized()
        val camUp = camRight.cross(lookDir).normalized()

        // Eject hot brass shell casing to the right
        particles.add(
            ParticleFx(
                pos = weapon.pos + camRight * 0.04f + camUp * 0.03f,
                vel = camRight * (1.8f + Random.nextFloat() * 0.8f) + camUp * (1.7f + Random.nextFloat() * 0.6f) - lookDir * 0.6f,
                color = Vec3(0.92f, 0.76f, 0.28f),
                size = 0.024f,
                life = 0.55f,
                maxLife = 0.55f
            )
        )
        val pellets = if (weapon.kind == ObjectKind.SHOTGUN) 6 else 1
        val baseSpread = if (weapon.kind == ObjectKind.SHOTGUN) 0.068f else 0.016f
        val spread = baseSpread * lerpF(1.0f, 0.35f, player.adsBlend)

        repeat(pellets) {
            val shotDir = (lookDir +
                camRight * ((Random.nextFloat() - 0.5f) * spread) +
                camUp * ((Random.nextFloat() - 0.5f) * spread)).normalized()
            castBulletRay(eye, muzzlePos, shotDir, weapon.damage / (if (pellets > 1) 2.9f else 1f))
        }

        for (dino in dinosaurs) {
            if (dino.mood != DinoMood.DEFEATED && dino.pos.distanceTo(player.pos) < 58f) {
                dino.alertTimer = 11f
                if (dino.mood == DinoMood.CURIOUS) dino.mood = DinoMood.STALKING
            }
        }
    }

    private fun castBulletRay(rayOrigin: Vec3, tracerStart: Vec3, dir: Vec3, dmg: Float) {
        var bestDist = 130f
        var hitDino: Dinosaur? = null
        var hitObj: PhysObject? = null
        var hitLock: StaticCollider? = null
        var hitPos = rayOrigin + dir * bestDist

        for (col in colliders) {
            if (!col.isActive || col.kind == ColliderKind.SECTOR_EXIT) continue
            val t = intersectRayBox(rayOrigin, dir, col.pos - col.halfExtents, col.pos + col.halfExtents)
            if (t != null && t < bestDist) {
                bestDist = t
                hitLock = if (col.kind == ColliderKind.DESTRUCTIBLE_LOCK) col else null
                hitDino = null
                hitObj = null
                hitPos = rayOrigin + dir * t
            }
        }

        for (obj in objects) {
            if (obj.isHeld || obj.isStowed || obj.exploded || obj.id == player.carriedPropId) continue
            val t = intersectRayBox(rayOrigin, dir, obj.pos - obj.halfExtents, obj.pos + obj.halfExtents)
            if (t != null && t < bestDist) {
                bestDist = t
                hitObj = obj
                hitDino = null
                hitLock = null
                hitPos = rayOrigin + dir * t
            }
        }

        var hitHeadshot = false
        for (dino in dinosaurs) {
            val scale = when (dino.species) {
                DinoSpecies.TYRANT -> 2.45f
                DinoSpecies.HERBIVORE -> 1.58f
                DinoSpecies.STEGOSAURUS -> 1.82f
                DinoSpecies.RAPTOR -> 1.28f
            }
            val half = when (dino.species) {
                DinoSpecies.TYRANT -> Vec3(1.42f, 2.15f, 2.30f)
                DinoSpecies.HERBIVORE -> Vec3(1.25f, 1.32f, 1.82f)
                DinoSpecies.STEGOSAURUS -> Vec3(1.38f, 1.72f, 2.25f)
                DinoSpecies.RAPTOR -> Vec3(0.70f, 1.08f, 1.25f)
            }
            if (dino.ragdoll != null) {
                val center = (dino.ragdoll!!.nodes[0].pos + dino.ragdoll!!.nodes[1].pos) * 0.5f
                val hitHalf = Vec3(half.x, 0.58f, half.z)
                val t = intersectRayBox(rayOrigin, dir, center - hitHalf, center + hitHalf)
                if (t != null && t < bestDist) {
                    bestDist = t
                    hitDino = dino
                    hitHeadshot = false
                    hitObj = null
                    hitLock = null
                    hitPos = rayOrigin + dir * t
                }
            } else {
                val fwd = Vec3(sin(dino.yaw), 0f, cos(dino.yaw))
                val headCenter = dino.pos + fwd * (0.95f * scale) + Vec3(0f, 1.35f * scale, 0f)
                val headHalf = Vec3(0.32f * scale, 0.30f * scale, 0.42f * scale)
                val tHead = intersectRayBox(rayOrigin, dir, headCenter - headHalf, headCenter + headHalf)
                if (tHead != null && tHead < bestDist) {
                    bestDist = tHead
                    hitDino = dino
                    hitHeadshot = true
                    hitObj = null
                    hitLock = null
                    hitPos = rayOrigin + dir * tHead
                } else {
                    val torsoCenter = dino.pos + Vec3(0f, half.y, 0f)
                    val tTorso = intersectRayBox(rayOrigin, dir, torsoCenter - half, torsoCenter + half)
                    if (tTorso != null && tTorso < bestDist) {
                        bestDist = tTorso
                        hitDino = dino
                        hitHeadshot = false
                        hitObj = null
                        hitLock = null
                        hitPos = rayOrigin + dir * tTorso
                    }
                }
            }
        }

        tracers.add(TracerFx(tracerStart, hitPos, life = 0.085f))

        if (hitDino != null) {
            if (hitDino.mood == DinoMood.DEFEATED && hitDino.ragdoll != null) {
                // Impulse transfer into dead ragdoll limbs!
                val rag = hitDino.ragdoll!!
                rag.nodes[1].vel += dir * 6.5f + Vec3(0f, 2.2f, 0f)
                rag.nodes[2].vel += dir * 8.0f + Vec3(0f, 2.6f, 0f)
                rag.settleTimer = 4.0f
                spawnImpactParticles(hitPos, Vec3(0.68f, 0.14f, 0.12f), 6)
            } else {
                val critMult = if (hitHeadshot) 1.85f else 1.0f
                if (hitHeadshot) {
                    hitDino.headSnapPitch = -0.48f
                }
                damageDinosaur(hitDino, dmg * critMult, dir, hitPos)
                spawnImpactParticles(hitPos, Vec3(0.75f, 0.14f, 0.12f), if (hitHeadshot) 14 else 8)
            }
        } else if (hitLock != null) {
            breakPadlock(hitLock, hitPos)
        } else if (hitObj != null) {
            hitObj.vel += dir * (18f / hitObj.kind.mass.coerceAtLeast(1f))
            if (hitObj.kind == ObjectKind.BARREL_EXPLOSIVE) {
                detonateBarrel(hitObj)
            } else {
                spawnImpactParticles(hitPos, Vec3(0.85f, 0.78f, 0.62f), 5)
            }
        } else {
            spawnImpactParticles(hitPos, Vec3(0.62f, 0.60f, 0.54f), 4)
        }
    }

    private fun breakPadlock(lock: StaticCollider, impactPos: Vec3) {
        if (!lock.isActive || lock.unlocked) return
        lock.unlocked = true
        lock.isActive = false
        spawnImpactParticles(impactPos, Vec3(0.95f, 0.68f, 0.24f), 14, speed = 5.5f)
        lastSubtitledSpeech = "Marcus: Smashed the rusted padlock!"
        subtitleTimer = 2.6f
        pendingEvents.add(GameEvent(GameEventType.LOCK_BREAK, message = "Padlock Shattered"))
    }

    private fun performMeleeStrike(dmg: Float, reach: Float) {
        val eye = player.eyePos
        val lookDir = Vec3.fromYawPitch(player.yaw, player.pitch)
        val strikePos = eye + lookDir * 1.15f

        for (col in colliders) {
            if (col.isActive && col.kind == ColliderKind.DESTRUCTIBLE_LOCK && col.pos.distanceTo(strikePos) < reach + 0.6f) {
                breakPadlock(col, col.pos)
                return
            }
        }
        for (dino in dinosaurs) {
            if (dino.mood == DinoMood.DEFEATED) continue
            if (dino.pos.distanceTo(strikePos) < reach + 0.9f) {
                damageDinosaur(dino, dmg, lookDir, dino.pos + Vec3(0f, 1f, 0f))
                pendingEvents.add(GameEvent(GameEventType.MELEE_HIT))
                spawnImpactParticles(dino.pos + Vec3(0f, 1f, 0f), Vec3(0.85f, 0.25f, 0.18f), 7)
                return
            }
        }
        for (obj in objects) {
            if (obj.isHeld || obj.isStowed || obj.exploded || obj.id == player.carriedPropId) continue
            if (obj.pos.distanceTo(strikePos) < reach) {
                obj.vel += lookDir * (12f / obj.kind.mass.coerceAtLeast(1f)) + Vec3(0f, 1.4f, 0f)
                pendingEvents.add(GameEvent(GameEventType.CRATE_THUD, intensity = 0.8f))
                if (obj.kind == ObjectKind.BARREL_EXPLOSIVE) detonateBarrel(obj)
                return
            }
        }
    }

    private fun detonateBarrel(barrel: PhysObject) {
        if (barrel.exploded) return
        barrel.exploded = true
        flashPos = barrel.pos + Vec3(0f, 0.5f, 0f)
        flashColor = Vec3(2.4f, 1.1f, 0.3f)
        flashTimer = 0.26f
        player.cameraShake = 0.82f
        pendingEvents.add(GameEvent(GameEventType.EXPLOSION, intensity = 1f))

        spawnImpactParticles(barrel.pos + Vec3(0f, 0.5f, 0f), Vec3(1f, 0.55f, 0.12f), 28, speed = 9.0f)

        val blastRadius = 9.0f
        for (col in colliders) {
            if (col.isActive && col.kind == ColliderKind.DESTRUCTIBLE_LOCK && col.pos.distanceTo(barrel.pos) < blastRadius) {
                breakPadlock(col, col.pos)
            }
        }
        for (dino in dinosaurs) {
            val d = dino.pos.distanceTo(barrel.pos)
            if (d < blastRadius) {
                val falloff = 1f - (d / blastRadius)
                val dir = (dino.pos - barrel.pos + Vec3(0f, 0.8f, 0f)).normalized()
                if (dino.mood == DinoMood.DEFEATED && dino.ragdoll != null) {
                    dino.ragdoll!!.nodes.forEach { n -> n.vel += dir * (14f * falloff) }
                    dino.ragdoll!!.settleTimer = 5.0f
                } else {
                    damageDinosaur(dino, 220f * falloff, dir, dino.pos, blastImpulse = 13f * falloff)
                }
            }
        }
        for (other in objects) {
            if (other.id == barrel.id || other.exploded || other.isHeld || other.isStowed) continue
            val d = other.pos.distanceTo(barrel.pos)
            if (d < blastRadius) {
                val dir = (other.pos - barrel.pos + Vec3(0f, 1.2f, 0f)).normalized()
                other.vel += dir * ((1f - d / blastRadius) * 14f)
            }
        }
    }

    private fun damageDinosaur(
        dino: Dinosaur,
        dmg: Float,
        knockDir: Vec3,
        impactPos: Vec3,
        blastImpulse: Float = 0f
    ) {
        if (dino.mood == DinoMood.DEFEATED) return
        dino.hp = (dino.hp - dmg).coerceAtLeast(0f)
        dino.hitFlashTimer = 0.18f
        dino.staggerTimer = 0.24f
        val kb = if (dino.species == DinoSpecies.TYRANT) 1.8f else 5.2f
        dino.vel += knockDir.horizontalNormalized() * kb
        spawnBloodDecal(impactPos.x + (Random.nextFloat() - 0.5f) * 0.5f, impactPos.z + (Random.nextFloat() - 0.5f) * 0.5f, radius = 0.75f, isPool = false)

        if (dino.hp <= 0f) {
            dino.mood = DinoMood.DEFEATED
            dinosNeutralized += 1
            spawnDinoRagdoll(dino, knockDir, max(kb * 1.45f, blastImpulse))
            val poolR = when (dino.species) {
                DinoSpecies.TYRANT -> 2.4f
                DinoSpecies.STEGOSAURUS -> 1.95f
                DinoSpecies.HERBIVORE -> 1.65f
                DinoSpecies.RAPTOR -> 1.15f
            }
            spawnBloodDecal(dino.pos.x, dino.pos.z, radius = poolR, isPool = true)
            if (dino.species == DinoSpecies.TYRANT) {
                lastSubtitledSpeech = "Marcus: That giant is finally down..."
                subtitleTimer = 4.0f
            }
        } else if (dino.hp < dino.maxHp * 0.25f && dino.species == DinoSpecies.RAPTOR) {
            dino.mood = DinoMood.FEARFUL
        } else {
            dino.mood = DinoMood.AGGRESSIVE
            dino.alertTimer = 16f
        }
    }

    private fun spawnBloodDecal(x: Float, z: Float, radius: Float, isPool: Boolean) {
        if (bloodDecals.size >= 48) bloodDecals.removeAt(0)
        bloodDecals.add(
            BloodDecal(
                pos = Vec3(x, TerrainData.heightAt(x, z) + 0.055f, z),
                radius = radius,
                rotYaw = Random.nextFloat() * 6.28f,
                isPool = isPool
            )
        )
    }

    private fun spawnDinoRagdoll(dino: Dinosaur, knockDir: Vec3, impulseMag: Float) {
        val scale = when (dino.species) {
            DinoSpecies.TYRANT -> 2.45f
            DinoSpecies.HERBIVORE -> 1.58f
            DinoSpecies.STEGOSAURUS -> 1.82f
            DinoSpecies.RAPTOR -> 1.28f
        }
        val fwd = Vec3(sin(dino.yaw), 0f, cos(dino.yaw)).normalized()
        val right = Vec3(cos(dino.yaw), 0f, -sin(dino.yaw)).normalized()

        val pelvisPos = dino.pos + Vec3(0f, 0.92f * scale, 0f)
        val chestPos = pelvisPos + fwd * (0.58f * scale) + Vec3(0f, 0.16f * scale, 0f)
        val headPos = chestPos + fwd * (0.68f * scale) + Vec3(0f, 0.28f * scale, 0f)
        val tailMidPos = pelvisPos - fwd * (0.78f * scale) - Vec3(0f, 0.04f * scale, 0f)
        val tailTipPos = tailMidPos - fwd * (0.88f * scale) - Vec3(0f, 0.08f * scale, 0f)
        val footLPos = dino.pos - right * (0.28f * scale)
        val footRPos = dino.pos + right * (0.28f * scale)

        val baseVel = dino.vel + knockDir * (impulseMag * 0.55f)
        val sideTorque = right * ((Random.nextFloat() - 0.5f) * 3.8f)

        val nodes = arrayOf(
            RagdollNode(pelvisPos, baseVel, radius = 0.34f * scale),
            RagdollNode(chestPos, baseVel + knockDir * (impulseMag * 0.95f) + Vec3(0f, 2.4f, 0f) + sideTorque, radius = 0.32f * scale),
            RagdollNode(headPos, baseVel + knockDir * (impulseMag * 1.25f) + Vec3(0f, 3.0f, 0f) + sideTorque * 1.3f, radius = 0.24f * scale),
            RagdollNode(tailMidPos, baseVel - sideTorque * 0.6f, radius = 0.20f * scale),
            RagdollNode(tailTipPos, baseVel - sideTorque * 0.9f + Vec3(0f, 0.8f, 0f), radius = 0.12f * scale),
            RagdollNode(footLPos, baseVel * 0.4f, radius = 0.16f * scale),
            RagdollNode(footRPos, baseVel * 0.4f, radius = 0.16f * scale)
        )

        val constraints = listOf(
            RagdollConstraint(0, 1, 0.60f * scale), // pelvis -> chest
            RagdollConstraint(1, 2, 0.72f * scale), // chest -> head
            RagdollConstraint(0, 3, 0.78f * scale), // pelvis -> tailMid
            RagdollConstraint(3, 4, 0.88f * scale), // tailMid -> tailTip
            RagdollConstraint(0, 5, 0.94f * scale), // pelvis -> footL
            RagdollConstraint(0, 6, 0.94f * scale), // pelvis -> footR
            RagdollConstraint(5, 6, 0.56f * scale), // foot separation
            RagdollConstraint(0, 2, 1.28f * scale)  // spine stiffness prevent fold-in-half
        )

        val sideRoll = if (knockDir.dot(right) >= 0f) 1f else -1f

        dino.ragdoll = DinoRagdoll(
            nodes = nodes,
            constraints = constraints,
            restYaw = dino.yaw,
            sideRollSign = sideRoll
        )
    }

    private fun updateRagdoll(rag: DinoRagdoll, dt: Float) {
        if (rag.settleTimer <= 0f) return
        rag.settleTimer = (rag.settleTimer - dt).coerceAtLeast(0f)

        val gravity = -18.5f
        val damping = (1f - dt * 1.6f).coerceIn(0.85f, 0.99f)
        for (n in rag.nodes) {
            n.vel = n.vel.copy(
                x = n.vel.x * damping,
                y = n.vel.y + gravity * dt,
                z = n.vel.z * damping
            )
            n.pos += n.vel * dt
        }

        // Rigid constraint distance solver (4 passes for stability)
        repeat(4) {
            for (c in rag.constraints) {
                val a = rag.nodes[c.nodeA]
                val b = rag.nodes[c.nodeB]
                val delta = b.pos - a.pos
                val dist = delta.length().coerceAtLeast(0.001f)
                val diff = (dist - c.restLength) / dist
                val corr = delta * (diff * 0.5f)
                a.pos += corr
                b.pos -= corr
            }

            // Ground & obstacle collisions per node
            for (n in rag.nodes) {
                n.pos = n.pos.copy(
                    x = clamp(n.pos.x, -TerrainData.WORLD_EXTENT + 4f, TerrainData.WORLD_EXTENT - 4f),
                    z = clamp(n.pos.z, -TerrainData.WORLD_EXTENT + 4f, TerrainData.WORLD_EXTENT - 4f)
                )
                val floorY = TerrainData.heightAt(n.pos.x, n.pos.z) + n.radius
                if (n.pos.y < floorY) {
                    n.pos = n.pos.copy(y = floorY)
                    // Slope slide + friction
                    n.vel = Vec3(n.vel.x * 0.78f, if (n.vel.y < -1.5f) -n.vel.y * 0.16f else 0f, n.vel.z * 0.78f)
                }

                for (col in colliders) {
                    if (!col.isActive || col.kind == ColliderKind.SECTOR_EXIT || col.kind == ColliderKind.PRESSURE_PLATE) continue
                    if (abs(n.pos.x - col.pos.x) > col.halfExtents.x + n.radius + 0.1f) continue
                    if (abs(n.pos.z - col.pos.z) > col.halfExtents.z + n.radius + 0.1f) continue
                    val min = col.pos - col.halfExtents - Vec3(n.radius, n.radius, n.radius)
                    val max = col.pos + col.halfExtents + Vec3(n.radius, n.radius, n.radius)
                    if (n.pos.x in min.x..max.x && n.pos.y in min.y..max.y && n.pos.z in min.z..max.z) {
                        val px1 = n.pos.x - min.x
                        val px2 = max.x - n.pos.x
                        val pz1 = n.pos.z - min.z
                        val pz2 = max.z - n.pos.z
                        val py2 = max.y - n.pos.y
                        val m = minOf(px1, px2, pz1, pz2, py2)
                        when (m) {
                            px1 -> n.pos = n.pos.copy(x = min.x)
                            px2 -> n.pos = n.pos.copy(x = max.x)
                            pz1 -> n.pos = n.pos.copy(z = min.z)
                            pz2 -> n.pos = n.pos.copy(z = max.z)
                            else -> {
                                n.pos = n.pos.copy(y = max.y)
                                n.vel = Vec3(n.vel.x * 0.8f, 0f, n.vel.z * 0.8f)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updatePhysicsObjects(dt: Float) {
        for (obj in objects) {
            if (obj.isHeld || obj.isStowed || obj.exploded || obj.id == player.carriedPropId) continue

            obj.vel = obj.vel.copy(y = obj.vel.y - 16.5f * dt)
            obj.pos += obj.vel * dt

            var floorY = TerrainData.heightAt(obj.pos.x, obj.pos.z) + obj.halfExtents.y

            for (other in objects) {
                if (other.id == obj.id || other.isHeld || other.isStowed || other.exploded || other.id == player.carriedPropId) continue
                if (abs(obj.pos.x - other.pos.x) > 2.4f || abs(obj.pos.z - other.pos.z) > 2.4f) continue
                val ox = abs(obj.pos.x - other.pos.x) < (obj.halfExtents.x + other.halfExtents.x) * 0.92f
                val oz = abs(obj.pos.z - other.pos.z) < (obj.halfExtents.z + other.halfExtents.z) * 0.92f
                if (ox && oz && obj.pos.y >= other.pos.y + other.halfExtents.y * 0.5f) {
                    floorY = max(floorY, other.pos.y + other.halfExtents.y + obj.halfExtents.y)
                }
            }

            if (obj.pos.y <= floorY) {
                if (obj.vel.y < -3.2f && (obj.kind == ObjectKind.CRATE || obj.kind == ObjectKind.WOOD_PLANK)) {
                    pendingEvents.add(GameEvent(GameEventType.CRATE_THUD, intensity = 0.55f))
                }
                obj.pos = obj.pos.copy(y = floorY)
                obj.vel = Vec3(obj.vel.x * (1f - (dt * 7f).coerceAtMost(0.9f)), 0f, obj.vel.z * (1f - (dt * 7f).coerceAtMost(0.9f)))
            }

            for (col in colliders) {
                if (!col.isActive || col.kind == ColliderKind.SECTOR_EXIT || col.kind == ColliderKind.PRESSURE_PLATE) continue
                if (abs(obj.pos.x - col.pos.x) > col.halfExtents.x + obj.halfExtents.x + 0.1f) continue
                if (abs(obj.pos.z - col.pos.z) > col.halfExtents.z + obj.halfExtents.z + 0.1f) continue
                val min = col.pos - col.halfExtents - obj.halfExtents
                val max = col.pos + col.halfExtents + obj.halfExtents
                if (obj.pos.x in min.x..max.x && obj.pos.y in min.y..max.y && obj.pos.z in min.z..max.z) {
                    val pushX1 = obj.pos.x - min.x
                    val pushX2 = max.x - obj.pos.x
                    val pushZ1 = obj.pos.z - min.z
                    val pushZ2 = max.z - obj.pos.z
                    val m = minOf(pushX1, pushX2, pushZ1, pushZ2)
                    when (m) {
                        pushX1 -> { obj.pos = obj.pos.copy(x = min.x); obj.vel = obj.vel.copy(x = -abs(obj.vel.x) * 0.3f) }
                        pushX2 -> { obj.pos = obj.pos.copy(x = max.x); obj.vel = obj.vel.copy(x = abs(obj.vel.x) * 0.3f) }
                        pushZ1 -> { obj.pos = obj.pos.copy(z = min.z); obj.vel = obj.vel.copy(z = -abs(obj.vel.z) * 0.3f) }
                        else -> { obj.pos = obj.pos.copy(z = max.z); obj.vel = obj.vel.copy(z = abs(obj.vel.z) * 0.3f) }
                    }
                }
            }

            if (obj.kind == ObjectKind.POWER_CELL) {
                tryInsertPowerCellIntoDock(obj, maxDist = 1.9f)
            }
        }
    }

    private fun updateStaticGateAnimations(dt: Float) {
        for (col in colliders) {
            if (col.kind == ColliderKind.GATE_DOOR && col.unlocked && col.openProgress < 1f) {
                col.openProgress = (col.openProgress + dt * 0.55f).coerceAtMost(1f)
                col.pos = col.basePos + Vec3(col.openProgress * 7.8f, 0f, 0f)
                if (col.openProgress >= 0.95f) col.isActive = false
            }
        }
    }

    private fun updateDinosaursAndRagdolls(dt: Float) {
        for (dino in dinosaurs) {
            if (dino.hitFlashTimer > 0f) dino.hitFlashTimer = (dino.hitFlashTimer - dt).coerceAtLeast(0f)
            if (dino.attackCooldown > 0f) dino.attackCooldown = (dino.attackCooldown - dt).coerceAtLeast(0f)
            if (dino.lungeCooldown > 0f) dino.lungeCooldown = (dino.lungeCooldown - dt).coerceAtLeast(0f)
            if (dino.staggerTimer > 0f) dino.staggerTimer = (dino.staggerTimer - dt).coerceAtLeast(0f)
            if (dino.alertTimer > 0f) dino.alertTimer = (dino.alertTimer - dt).coerceAtLeast(0f)
            dino.headSnapPitch = lerpF(dino.headSnapPitch, 0f, (dt * 7.5f).coerceAtMost(1f))

            if (dino.mood == DinoMood.DEFEATED) {
                dino.jawOpen = lerpF(dino.jawOpen, 0.18f, dt * 4f)
                dino.ragdoll?.let { updateRagdoll(it, dt) }
                continue
            }

            val toPlayer = player.pos - dino.pos
            val dist = toPlayer.length()
            val dirToPlayer = toPlayer.horizontalNormalized()

            // Stealth-sensitive detection radius (crouching narrows dino sight!)
            val detectMult = if (player.isCrouching) 0.65f else 1.0f

            // Periodic dinosaur ambient vocalizations
            dino.vocalTimer -= dt
            if (dino.vocalTimer <= 0f) {
                dino.vocalTimer = 4.2f + Random.nextFloat() * 5.0f
                if (dist < 62f) {
                    val atten = (1f - dist / 64f).coerceIn(0.22f, 0.94f)
                    when (dino.species) {
                        DinoSpecies.RAPTOR -> pendingEvents.add(GameEvent(GameEventType.RAPTOR_BARK, intensity = atten))
                        DinoSpecies.TYRANT -> pendingEvents.add(GameEvent(GameEventType.TYRANT_ROAR, intensity = atten))
                        DinoSpecies.HERBIVORE, DinoSpecies.STEGOSAURUS -> pendingEvents.add(GameEvent(GameEventType.TRIKE_BELLOW, intensity = atten))
                    }
                }
            }

            when (dino.species) {
                DinoSpecies.HERBIVORE, DinoSpecies.STEGOSAURUS -> {
                    dino.mood = if (dist < 6.5f * detectMult) DinoMood.FEARFUL else DinoMood.CURIOUS
                }
                DinoSpecies.RAPTOR -> {
                    if (dino.hp < dino.maxHp * 0.25f) {
                        dino.mood = DinoMood.FEARFUL
                    } else if (dist < 28f * detectMult || dino.alertTimer > 0f) {
                        if (dino.mood == DinoMood.CURIOUS) {
                            pendingEvents.add(GameEvent(GameEventType.RAPTOR_SCREECH))
                        }
                        dino.mood = if (dist < 17f) DinoMood.AGGRESSIVE else DinoMood.STALKING
                    } else if (dist > 44f) {
                        dino.mood = DinoMood.CURIOUS
                    }
                }
                DinoSpecies.TYRANT -> {
                    if (dist < 36f * detectMult || dino.alertTimer > 0f) {
                        if (dino.mood != DinoMood.AGGRESSIVE) {
                            pendingEvents.add(GameEvent(GameEventType.TYRANT_ROAR))
                            player.cameraShake = max(player.cameraShake, 0.50f)
                        }
                        dino.mood = DinoMood.AGGRESSIVE
                    } else {
                        dino.mood = DinoMood.CURIOUS
                    }
                }
            }

            var moveDir = Vec3.ZERO
            var moveSpeed = 0f

            when (dino.mood) {
                DinoMood.CURIOUS -> {
                    // Tyrannosaurs also size up nearby Stegosaurus/Triceratops herds when unalerted
                    val preyHerbivore = if (dino.species == DinoSpecies.TYRANT) {
                        dinosaurs.firstOrNull {
                            it.id != dino.id && it.mood != DinoMood.DEFEATED &&
                                (it.species == DinoSpecies.STEGOSAURUS || it.species == DinoSpecies.HERBIVORE) &&
                                it.pos.distanceTo(dino.pos) < 28f
                        }
                    } else null
                    if (preyHerbivore != null) {
                        val toPrey = preyHerbivore.pos - dino.pos
                        val preyDist = toPrey.length()
                        if (preyDist > 4.2f) {
                            moveDir = toPrey.horizontalNormalized()
                            moveSpeed = dino.species.speed * 0.42f
                            dino.jawOpen = lerpF(dino.jawOpen, 0.22f, dt * 5f)
                        } else {
                            moveDir = toPrey.horizontalNormalized()
                            moveSpeed = 0.08f
                            dino.jawOpen = lerpF(dino.jawOpen, 0.55f + sin(worldTime * 3.5f) * 0.22f, dt * 6f)
                        }
                    } else {
                        val orbitAngle = worldTime * 0.32f + dino.id * 1.7f
                        val patrolTarget = dino.homePos + Vec3(cos(orbitAngle) * 5.0f, 0f, sin(orbitAngle) * 5.0f)
                        val toPatrol = patrolTarget - dino.pos
                        if (toPatrol.length() > 0.7f) {
                            moveDir = toPatrol.horizontalNormalized()
                            moveSpeed = dino.species.speed * 0.34f
                        }
                        dino.jawOpen = lerpF(dino.jawOpen, 0.05f, dt * 5f)
                    }
                }
                DinoMood.STALKING -> {
                    val strafe = Vec3(-dirToPlayer.z, 0f, dirToPlayer.x) * (if (dino.id % 2 == 0) 0.62f else -0.62f)
                    moveDir = (dirToPlayer * 0.68f + strafe).horizontalNormalized()
                    moveSpeed = dino.species.speed * 0.74f
                    dino.jawOpen = lerpF(dino.jawOpen, 0.25f, dt * 6f)
                }
                DinoMood.AGGRESSIVE -> {
                    val attackRange = if (dino.species == DinoSpecies.TYRANT) 3.5f else 2.25f
                    if (dist > attackRange) {
                        moveDir = dirToPlayer
                        moveSpeed = dino.species.speed * (if (dino.staggerTimer > 0f) 0.35f else 1.0f)
                        dino.jawOpen = lerpF(dino.jawOpen, 0.48f + sin(worldTime * 8f) * 0.16f, dt * 8f)

                        // Velociraptor realistic leap / pounce physics!
                        if (dino.species == DinoSpecies.RAPTOR && dino.isGrounded && dino.lungeCooldown <= 0f && dist in 4.0f..7.5f) {
                            dino.lungeCooldown = 4.2f
                            dino.vertVel = 4.9f
                            dino.isGrounded = false
                            dino.vel = dirToPlayer * (dino.species.speed * 1.55f)
                            pendingEvents.add(GameEvent(GameEventType.RAPTOR_SCREECH, intensity = 0.85f))
                        }
                    } else {
                        dino.jawOpen = 0.88f
                        if (dino.attackCooldown <= 0f) {
                            dino.attackCooldown = if (dino.species == DinoSpecies.TYRANT) 1.55f else 1.10f
                            applyDamageToPlayer(dino.species.attackDmg, isFall = false)
                            if (dino.species == DinoSpecies.RAPTOR) {
                                pendingEvents.add(GameEvent(GameEventType.RAPTOR_SCREECH))
                            } else {
                                pendingEvents.add(GameEvent(GameEventType.TYRANT_ROAR))
                            }
                        }
                    }
                }
                DinoMood.FEARFUL -> {
                    moveDir = -dirToPlayer
                    moveSpeed = dino.species.speed * 0.85f
                    dino.jawOpen = 0.2f
                }
                DinoMood.DEFEATED -> {}
            }

            // Species-calibrated stride cadence (prevents foot skating), turn banking & real turn inertia
            val actualSpeed = Vec3(dino.vel.x, 0f, dino.vel.z).length()
            if (moveSpeed > 0.1f || actualSpeed > 0.2f) {
                if (moveSpeed > 0.1f) {
                    val targetYaw = atan2(moveDir.x, moveDir.z)
                    val diff = atan2(sin(targetYaw - dino.yaw), cos(targetYaw - dino.yaw))
                    val maxTurnRate = when (dino.species) {
                        DinoSpecies.TYRANT -> 2.3f
                        DinoSpecies.HERBIVORE, DinoSpecies.STEGOSAURUS -> 2.0f
                        DinoSpecies.RAPTOR -> 5.2f
                    }
                    val stepYaw = clamp(diff * 5.4f * dt, -maxTurnRate * dt, maxTurnRate * dt)
                    dino.yaw += stepYaw
                    dino.yawRate = lerpF(dino.yawRate, stepYaw / dt.coerceAtLeast(0.001f), (dt * 8f).coerceAtMost(1f))

                    val targetRoll = clamp(-diff * 0.36f * (actualSpeed / dino.species.speed).coerceIn(0f, 1f), -0.30f, 0.30f)
                    dino.bodyRoll = lerpF(dino.bodyRoll, targetRoll, (dt * 6.5f).coerceAtMost(1f))
                } else {
                    dino.bodyRoll = lerpF(dino.bodyRoll, 0f, (dt * 5f).coerceAtMost(1f))
                    dino.yawRate = lerpF(dino.yawRate, 0f, (dt * 6f).coerceAtMost(1f))
                }

                val strideFreq = when (dino.species) {
                    DinoSpecies.TYRANT -> 0.88f
                    DinoSpecies.HERBIVORE, DinoSpecies.STEGOSAURUS -> 1.18f
                    DinoSpecies.RAPTOR -> 1.64f
                }
                if (dino.isGrounded) {
                    dino.animPhase += dt * max(actualSpeed, moveSpeed * 0.28f) * strideFreq
                }

                // Synchronized footstep events & dust puffs when stride crosses stance plant!
                val stepSin = sin(dino.animPhase)
                if ((dino.prevStepSin < 0f && stepSin >= 0f) || (dino.prevStepSin > 0f && stepSin <= 0f)) {
                    if (dino.species == DinoSpecies.TYRANT && dist < 44f && dino.isGrounded) {
                        val shake = (1f - dist / 44f) * 0.38f
                        player.cameraShake = max(player.cameraShake, shake)
                        pendingEvents.add(GameEvent(GameEventType.TYRANT_STOMP, intensity = 1f - dist / 44f))
                        spawnImpactParticles(dino.pos + Vec3(0f, 0.15f, 0f), Vec3(0.42f, 0.38f, 0.30f), 4, speed = 2.4f)
                    }
                }
                dino.prevStepSin = stepSin
            } else {
                dino.bodyRoll = lerpF(dino.bodyRoll, 0f, (dt * 5f).coerceAtMost(1f))
                dino.yawRate = lerpF(dino.yawRate, 0f, (dt * 6f).coerceAtMost(1f))
            }

            // Predatory Head-Tracking + Iconic Raptor Inquisitive Head-Cocking
            val targetHeadYaw = if (dino.mood == DinoMood.STALKING || dino.mood == DinoMood.AGGRESSIVE) {
                val pYaw = atan2(dirToPlayer.x, dirToPlayer.z)
                clamp(atan2(sin(pYaw - dino.yaw), cos(pYaw - dino.yaw)), -0.68f, 0.68f)
            } else {
                sin(worldTime * 0.95f + dino.id * 1.4f) * 0.32f
            }
            val targetHeadRoll = when {
                dino.species == DinoSpecies.RAPTOR && dino.mood == DinoMood.STALKING ->
                    sin(worldTime * 1.3f + dino.id) * 0.32f
                dino.species == DinoSpecies.RAPTOR && dino.mood == DinoMood.CURIOUS ->
                    sin(worldTime * 0.85f + dino.id) * 0.24f
                else -> -dino.bodyRoll * 0.45f
            }
            dino.headLookYaw = lerpF(dino.headLookYaw, targetHeadYaw, (dt * 6.0f).coerceAtMost(1f))
            dino.headRoll = lerpF(dino.headRoll, targetHeadRoll, (dt * 4.5f).coerceAtMost(1f))

            if (dino.isGrounded) {
                val wishVel = moveDir * moveSpeed
                val accel = if (dino.species == DinoSpecies.TYRANT) 4.4f else 8.2f
                dino.vel = Vec3(
                    lerpF(dino.vel.x, wishVel.x, (dt * accel).coerceAtMost(1f)),
                    0f,
                    lerpF(dino.vel.z, wishVel.z, (dt * accel).coerceAtMost(1f))
                )
            } else {
                dino.vertVel -= 16.5f * dt
            }

            var nextPos = dino.pos + dino.vel * dt + Vec3(0f, dino.vertVel * dt, 0f)

            val dinoRadius = when (dino.species) {
                DinoSpecies.TYRANT -> 1.38f
                DinoSpecies.HERBIVORE -> 1.05f
                DinoSpecies.STEGOSAURUS -> 1.25f
                DinoSpecies.RAPTOR -> 0.58f
            }

            // Solid separation against other dinosaurs (no overlapping packs!)
            for (other in dinosaurs) {
                if (other.id == dino.id || other.mood == DinoMood.DEFEATED) continue
                val otherRadius = when (other.species) {
                    DinoSpecies.TYRANT -> 1.38f
                    DinoSpecies.HERBIVORE -> 1.05f
                    DinoSpecies.STEGOSAURUS -> 1.25f
                    DinoSpecies.RAPTOR -> 0.58f
                }
                val diffD = Vec3(nextPos.x - other.pos.x, 0f, nextPos.z - other.pos.z)
                val minSep = dinoRadius + otherRadius
                val dLen = diffD.length()
                if (dLen in 0.001f..minSep) {
                    val push = diffD / dLen
                    nextPos += push * ((minSep - dLen) * 0.52f)
                }
            }

            // Physical body push against crates / barrels so dinosaurs knock props realistically
            for (obj in objects) {
                if (obj.isHeld || obj.isStowed || obj.exploded || obj.id == player.carriedPropId) continue
                if (obj.kind != ObjectKind.CRATE && obj.kind != ObjectKind.BARREL_EXPLOSIVE && obj.kind != ObjectKind.WOOD_PLANK) continue
                val diffO = Vec3(obj.pos.x - nextPos.x, 0f, obj.pos.z - nextPos.z)
                val objMin = dinoRadius + max(obj.halfExtents.x, obj.halfExtents.z)
                val dO = diffO.length()
                if (dO in 0.001f..objMin) {
                    val pushDir = diffO / dO
                    val massFactor = if (dino.species == DinoSpecies.TYRANT) 14f else 6f
                    obj.vel += pushDir * (massFactor / obj.kind.mass.coerceAtLeast(1f)) * dt * 20f
                    nextPos -= pushDir * ((objMin - dO) * 0.25f)
                }
            }

            // Physical body contact pushback with player capsule
            val playerMinSep = dinoRadius + 0.42f
            val pHoriz = Vec3(player.pos.x - nextPos.x, 0f, player.pos.z - nextPos.z)
            val pDist = pHoriz.length()
            if (pDist in 0.001f..playerMinSep && abs(player.pos.y - nextPos.y) < 1.9f) {
                val pushP = pHoriz / pDist
                val overlap = playerMinSep - pDist
                player.pos += pushP * (overlap * 0.6f)
                nextPos -= pushP * (overlap * 0.4f)
            }

            for (col in colliders) {
                if (!col.isActive || col.kind == ColliderKind.SECTOR_EXIT || col.kind == ColliderKind.PRESSURE_PLATE) continue
                if (abs(nextPos.x - col.pos.x) > col.halfExtents.x + dinoRadius + 0.2f) continue
                if (abs(nextPos.z - col.pos.z) > col.halfExtents.z + dinoRadius + 0.2f) continue
                val min = col.pos - col.halfExtents - Vec3(dinoRadius, 2f, dinoRadius)
                val max = col.pos + col.halfExtents + Vec3(dinoRadius, 2f, dinoRadius)
                if (nextPos.x in min.x..max.x && nextPos.z in min.z..max.z) {
                    val px1 = nextPos.x - min.x
                    val px2 = max.x - nextPos.x
                    val pz1 = nextPos.z - min.z
                    val pz2 = max.z - nextPos.z
                    val m = minOf(px1, px2, pz1, pz2)
                    nextPos = when (m) {
                        px1 -> nextPos.copy(x = min.x)
                        px2 -> nextPos.copy(x = max.x)
                        pz1 -> nextPos.copy(z = min.z)
                        else -> nextPos.copy(z = max.z)
                    }
                }
            }

            nextPos = nextPos.copy(
                x = clamp(nextPos.x, -TerrainData.WORLD_EXTENT + 4f, TerrainData.WORLD_EXTENT - 4f),
                z = clamp(nextPos.z, -TerrainData.WORLD_EXTENT + 4f, TerrainData.WORLD_EXTENT - 4f)
            )
            val groundY = TerrainData.heightAt(nextPos.x, nextPos.z)
            if (nextPos.y <= groundY) {
                nextPos = nextPos.copy(y = groundY)
                dino.vertVel = 0f
                dino.isGrounded = true
            }

            // Compute terrain slope pitch along facing direction for realistic hill climbing posture
            val fwdX = sin(dino.yaw)
            val fwdZ = cos(dino.yaw)
            val hAhead = TerrainData.heightAt(nextPos.x + fwdX * 1.1f, nextPos.z + fwdZ * 1.1f)
            val hBehind = TerrainData.heightAt(nextPos.x - fwdX * 1.1f, nextPos.z - fwdZ * 1.1f)
            val slopePitch = clamp(atan2(hBehind - hAhead, 2.2f), -0.45f, 0.45f)
            dino.bodyPitch = lerpF(dino.bodyPitch, slopePitch, (dt * 6f).coerceAtMost(1f))

            dino.pos = nextPos
        }
    }

    private fun spawnImpactParticles(pos: Vec3, color: Vec3, count: Int, speed: Float = 4.2f) {
        val allowed = (48 - particles.size).coerceAtLeast(0).coerceAtMost(count)
        repeat(allowed) {
            particles.add(
                ParticleFx(
                    pos = pos,
                    vel = Vec3(
                        (Random.nextFloat() - 0.5f) * speed,
                        Random.nextFloat() * speed * 0.9f,
                        (Random.nextFloat() - 0.5f) * speed
                    ),
                    color = color,
                    size = 0.08f + Random.nextFloat() * 0.08f,
                    life = 0.48f,
                    maxLife = 0.48f
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        val pIt = particles.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            p.life -= dt
            if (p.life <= 0f) {
                pIt.remove()
            } else {
                p.vel = p.vel.copy(y = p.vel.y - 9.8f * dt)
                p.pos += p.vel * dt
            }
        }
        val tIt = tracers.iterator()
        while (tIt.hasNext()) {
            val t = tIt.next()
            t.life -= dt
            if (t.life <= 0f) tIt.remove()
        }
    }

    private fun intersectRayBox(origin: Vec3, dir: Vec3, min: Vec3, max: Vec3): Float? {
        var tMin = 0.0f
        var tMax = 160f

        fun checkAxis(o: Float, d: Float, bMin: Float, bMax: Float): Boolean {
            if (abs(d) < 1e-6f) {
                return o in bMin..bMax
            }
            var t1 = (bMin - o) / d
            var t2 = (bMax - o) / d
            if (t1 > t2) {
                val tmp = t1; t1 = t2; t2 = tmp
            }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            return tMin <= tMax
        }

        if (!checkAxis(origin.x, dir.x, min.x, max.x)) return null
        if (!checkAxis(origin.y, dir.y, min.y, max.y)) return null
        if (!checkAxis(origin.z, dir.z, min.z, max.z)) return null
        return if (tMin >= 0f) tMin else null
    }
}
