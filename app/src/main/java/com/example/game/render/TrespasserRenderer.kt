package com.example.game.render

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import com.example.game.data.BakedAssetStore
import com.example.game.data.FrameGenMode
import com.example.game.data.GraphicsQuality
import com.example.game.data.TargetFpsMode
import com.example.game.math.Mat4
import com.example.game.math.Vec3
import com.example.game.math.clamp
import com.example.game.math.lerpF
import com.example.game.physics.ColliderKind
import com.example.game.physics.ControlInput
import com.example.game.physics.DinoMood
import com.example.game.physics.DinoSpecies
import com.example.game.physics.Dinosaur
import com.example.game.physics.ObjectKind
import com.example.game.physics.PhysObject
import com.example.game.physics.PhysicsWorld
import com.example.game.physics.TerrainData
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

data class HudSnapshot(
    val levelIndex: Int = 0,
    val levelCode: String = "SECTOR 01",
    val levelTitle: String = "THE BEACHHEAD",
    val hp: Float = 100f,
    val stamina: Float = 100f,
    val holdingName: String? = null,
    val holdingIsFirearm: Boolean = false,
    val heldAmmo: Int = 0,
    val heldMaxAmmo: Int = 0,
    val heldReserveAmmo: Int = 0,
    val stowedName: String? = null,
    val carryingPropName: String? = null,
    val crosshairPrompt: String? = null,
    val hasBlueCard: Boolean = false,
    val hasRedCard: Boolean = false,
    val medkits: Int = 0,
    val adsBlend: Float = 0f,
    val moveSpeedNorm: Float = 0f,
    val isSprinting: Boolean = false,
    val objectiveText: String = "",
    val subtitleText: String = "",
    val discoveredLogsCount: Int = 0,
    val dinosNeutralized: Int = 0,
    val isCrouching: Boolean = false,
    val damageFlash: Float = 0f,
    val levelCleared: Boolean = false,
    val evacTriggered: Boolean = false,
    val gameOver: Boolean = false,
    val displayFps: Int = 60,
    val simHz: Int = 60,
    val frameGenActive: Boolean = false
)

class TrespasserRenderer(
    private val appContext: Context,
    val world: PhysicsWorld,
    private val onEvents: (List<com.example.game.physics.GameEvent>) -> Unit,
    private val onHudUpdate: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private lateinit var shader: ShaderProgram
    private lateinit var textures: TextureManager
    private var activeBoundDiffuseTex = -1

    private var terrainMesh: Mesh? = null
    private lateinit var oceanMesh: Mesh
    private lateinit var unitBox: Mesh
    private lateinit var unitSphere: Mesh
    private lateinit var unitCyl: Mesh

    private lateinit var raptorRig: TheropodRig
    private lateinit var tyrantRig: TheropodRig
    private lateinit var trikeRig: TrikeRig
    private lateinit var stegoRig: StegoRig
    private lateinit var realMeshes: RealisticMeshSet

    private val projMatrix = Mat4()
    private val viewMatrix = Mat4()
    private val vpMatrix = Mat4()
    private val modelMatrix = Mat4()
    private val mvpMatrix = Mat4()
    private val scratchMat1 = Mat4()
    private val scratchMat2 = Mat4()
    private val scratchMat3 = Mat4()

    private var surfaceWidth = 1280
    private var surfaceHeight = 720
    private var lastFrameNs = System.nanoTime()
    private var hudTickTimer = 0f
    private var lastProjFov = 68f

    // Real-time FPS telemetry
    private var fpsFrameCount = 0
    private var fpsTimer = 0f
    private var currentDisplayFps = 60
    private var simTickCount = 0
    private var currentSimHz = 60

    // Graphics & Frame Gen Configuration
    @Volatile var graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM
    @Volatile var particlesAndFlash: Boolean = true
    @Volatile var fogDistanceFactor: Float = 1.0f
    @Volatile var targetFpsMode: TargetFpsMode = TargetFpsMode.FPS_60
    @Volatile var frameGenMode: FrameGenMode = FrameGenMode.INTERPOLATED_2X
    @Volatile var projDirty: Boolean = false

    private var loadedTerrainGrid = -1

    // Frame Generation Interpolation Snapshot
    private var simAccumulator = 0f
    private var prevEye = Vec3.ZERO
    private var prevAdsBlend = 0f
    private var prevShoulder = Vec3.ZERO
    private var prevElbow = Vec3.ZERO
    private var prevHand = Vec3.ZERO
    private val prevDinoPos = HashMap<Int, Vec3>()
    private val prevDinoYaw = HashMap<Int, Float>()
    private val prevObjPos = HashMap<Int, Vec3>()
    private var hasSnapshot = false

    private val inputRef = AtomicReference(ControlInput())
    @Volatile var isPaused: Boolean = false
    @Volatile var cutsceneMode: Int = 0 // 0 = NONE, 1 = INTRO_CRASH, 2 = ENDING_HELI
    @Volatile var cutsceneProgress: Float = 0f

    private val inputLock = Any()
    private var accLookYaw = 0f
    private var accLookPitch = 0f
    private var pendJump = false
    private var pendCrouch = false
    private var pendInteract = false
    private var pendSwap = false
    private var pendReload = false
    private var pendHeal = false
    private var pendBashThrow = false

    @Volatile private var lookStickX = 0f
    @Volatile private var lookStickY = 0f
    @Volatile private var stickLookSens = 1f
    @Volatile private var stickInvertY = false

    fun setContinuousInput(
        moveX: Float,
        moveY: Float,
        lookX: Float = 0f,
        lookY: Float = 0f,
        adsHeld: Boolean = false,
        fireHeld: Boolean = false,
        sprintHeld: Boolean = false,
        lookSensitivity: Float = 1f,
        invertY: Boolean = false
    ) {
        synchronized(inputLock) {
            val cur = inputRef.get()
            inputRef.set(
                cur.copy(
                    moveX = moveX,
                    moveY = moveY,
                    adsHeld = adsHeld,
                    fireHeld = fireHeld,
                    sprintHeld = sprintHeld
                )
            )
            lookStickX = lookX
            lookStickY = lookY
            stickLookSens = lookSensitivity
            stickInvertY = invertY
        }
    }

    fun addLookDelta(dYaw: Float, dPitch: Float) {
        synchronized(inputLock) {
            accLookYaw += dYaw
            accLookPitch += dPitch
        }
    }

    fun triggerJump() { synchronized(inputLock) { pendJump = true } }
    fun triggerCrouch() { synchronized(inputLock) { pendCrouch = true } }
    fun triggerInteract() { synchronized(inputLock) { pendInteract = true } }
    fun triggerSwap() { synchronized(inputLock) { pendSwap = true } }
    fun triggerReload() { synchronized(inputLock) { pendReload = true } }
    fun triggerHeal() { synchronized(inputLock) { pendHeal = true } }
    fun triggerBashThrow() { synchronized(inputLock) { pendBashThrow = true } }

    fun resetInterpolationSnapshot() {
        hasSnapshot = false
        simAccumulator = 0f
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.54f, 0.62f, 0.56f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        shader = ShaderProgram()
        textures = TextureManager(appContext).apply { loadAll() }
        activeBoundDiffuseTex = -1

        rebuildTerrainMesh()
        oceanMesh = Mesh.fromBakedAsset("ocean_plane")
        unitBox = Mesh.fromBakedAsset("unit_box")
        unitSphere = Mesh.fromBakedAsset("unit_sphere")
        unitCyl = Mesh.fromBakedAsset("unit_cyl")

        raptorRig = DinoMeshFactory.buildTheropodRig(isTyrant = false)
        tyrantRig = DinoMeshFactory.buildTheropodRig(isTyrant = true)
        trikeRig = DinoMeshFactory.buildTrikeRig()
        stegoRig = DinoMeshFactory.buildStegoRig()
        realMeshes = RealisticMeshFactory.buildAll()

        lastFrameNs = System.nanoTime()
    }

    private fun rebuildTerrainMesh() {
        val grid = graphicsQuality.terrainGrid
        terrainMesh?.dispose()
        terrainMesh = Mesh.fromBakedTerrain(
            map = BakedAssetStore.loadMap(world.currentLevelIndex),
            gridSize = grid
        )
        loadedTerrainGrid = grid
        world.terrainDirty = false
        resetInterpolationSnapshot()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        updateProjectionMatrix(lastProjFov)
    }

    private fun updateProjectionMatrix(fovDeg: Float) {
        val aspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        val farDist = maxOf(780f, graphicsQuality.maxDrawDist * 1.45f)
        projMatrix.setPerspective(fovDeg, aspect, 0.045f, farDist)
        lastProjFov = fovDeg
        projDirty = false
    }

    override fun onDrawFrame(gl: GL10?) {
        val frameStartNs = System.nanoTime()
        val dt = ((frameStartNs - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.06f)
        lastFrameNs = frameStartNs

        if (world.terrainDirty || loadedTerrainGrid != graphicsQuality.terrainGrid) {
            rebuildTerrainMesh()
        }

        fpsFrameCount++
        fpsTimer += dt
        if (fpsTimer >= 0.5f) {
            currentDisplayFps = (fpsFrameCount / fpsTimer).toInt().coerceAtLeast(1)
            currentSimHz = (simTickCount / fpsTimer).toInt().coerceAtLeast(0)
            fpsFrameCount = 0
            simTickCount = 0
            fpsTimer = 0f
        }

        var interpAlpha = 1f

        if (!isPaused && cutsceneMode != 0) {
            world.worldTime += dt
        } else if (!isPaused) {
            val adsSens = lerpF(1.0f, 0.50f, world.player.adsBlend)
            val stickYawDelta = lookStickX * 2.55f * stickLookSens * adsSens * dt
            val stickPitchDelta = lookStickY * 1.75f * stickLookSens * adsSens * dt * (if (stickInvertY) -1f else 1f)

            val fgMode = frameGenMode
            if (fgMode == FrameGenMode.OFF) {
                val frameInput = drainFrameInput(
                    applyLookDirectly = true,
                    extraYaw = stickYawDelta,
                    extraPitch = -stickPitchDelta
                )
                world.step(dt, frameInput)
                simTickCount++
                val events = world.drainEvents()
                if (events.isNotEmpty()) onEvents(events)
                interpAlpha = 1f
            } else {
                val fixedSimDt = 1f / fgMode.simStepHz
                val lookInput = drainLookOnlyInput()
                world.player.yaw += lookInput.first * adsSens + stickYawDelta
                world.player.pitch = clamp(
                    world.player.pitch - lookInput.second * adsSens + stickPitchDelta,
                    -1.38f,
                    1.32f
                )

                simAccumulator += dt
                var steps = 0
                while (simAccumulator >= fixedSimDt && steps < 3) {
                    capturePrevSnapshot()
                    val stepInput = drainFrameInput(applyLookDirectly = false)
                    world.step(fixedSimDt, stepInput)
                    simTickCount++
                    val events = world.drainEvents()
                    if (events.isNotEmpty()) onEvents(events)
                    simAccumulator -= fixedSimDt
                    steps++
                }
                if (simAccumulator > fixedSimDt) simAccumulator = fixedSimDt
                interpAlpha = if (hasSnapshot) (simAccumulator / fixedSimDt).coerceIn(0f, 1f) else 1f
            }
        }

        hudTickTimer += dt
        if (hudTickTimer >= 0.06f) {
            hudTickTimer = 0f
            publishHudSnapshot()
        }

        renderScene(interpAlpha)

        if (isPaused) {
            try {
                Thread.sleep(48L)
            } catch (_: InterruptedException) {
            }
            return
        }

        val targetHz = targetFpsMode.targetHz
        if (targetHz == 30) {
            val targetFrameNs = 1_000_000_000L / 30L
            val elapsedNs = System.nanoTime() - frameStartNs
            val remainingMs = ((targetFrameNs - elapsedNs) / 1_000_000L) - 2L
            if (remainingMs in 1..32) {
                try {
                    Thread.sleep(remainingMs)
                } catch (_: InterruptedException) {
                }
            }
        } else if (targetHz == 60 && currentDisplayFps > 66) {
            val targetFrameNs = 1_000_000_000L / 60L
            val elapsedNs = System.nanoTime() - frameStartNs
            val remainingMs = ((targetFrameNs - elapsedNs) / 1_000_000L) - 3L
            if (remainingMs in 1..14) {
                try {
                    Thread.sleep(remainingMs)
                } catch (_: InterruptedException) {
                }
            }
        }
    }

    private fun capturePrevSnapshot() {
        prevEye = world.player.eyePos
        prevAdsBlend = world.player.adsBlend
        prevShoulder = world.arm.shoulderPos
        prevElbow = world.arm.elbowPos
        prevHand = world.arm.handPos
        prevDinoPos.clear()
        prevDinoYaw.clear()
        for (d in world.dinosaurs) {
            prevDinoPos[d.id] = d.pos
            prevDinoYaw[d.id] = d.yaw
        }
        prevObjPos.clear()
        for (o in world.objects) {
            prevObjPos[o.id] = o.pos
        }
        hasSnapshot = true
    }

    private fun drainLookOnlyInput(): Pair<Float, Float> {
        synchronized(inputLock) {
            val ly = accLookYaw
            val lp = accLookPitch
            accLookYaw = 0f
            accLookPitch = 0f
            return ly to lp
        }
    }

    private fun drainFrameInput(
        applyLookDirectly: Boolean,
        extraYaw: Float = 0f,
        extraPitch: Float = 0f
    ): ControlInput {
        return synchronized(inputLock) {
            val base = inputRef.get()
            val inp = base.copy(
                lookDeltaYaw = if (applyLookDirectly) accLookYaw + extraYaw else 0f,
                lookDeltaPitch = if (applyLookDirectly) accLookPitch + extraPitch else 0f,
                jumpPressed = pendJump,
                crouchToggled = pendCrouch,
                interactPressed = pendInteract,
                swapPressed = pendSwap,
                reloadPressed = pendReload,
                healPressed = pendHeal,
                bashThrowPressed = pendBashThrow
            )
            if (applyLookDirectly) {
                accLookYaw = 0f; accLookPitch = 0f
            }
            pendJump = false; pendCrouch = false
            pendInteract = false; pendSwap = false
            pendReload = false; pendHeal = false; pendBashThrow = false
            inp
        }
    }

    private fun publishHudSnapshot() {
        val held = world.arm.heldObjectId?.let { id -> world.objects.find { it.id == id } }
        val stowed = world.player.stowedObjId?.let { id -> world.objects.find { it.id == id } }
        val carriedProp = world.player.carriedPropId?.let { id -> world.objects.find { it.id == id } }
        val speedHoriz = hypot(world.player.vel.x, world.player.vel.z)

        onHudUpdate(
            HudSnapshot(
                levelIndex = world.currentLevelIndex,
                levelCode = world.currentLevel.code,
                levelTitle = world.currentLevel.title,
                hp = world.player.hp,
                stamina = world.player.stamina,
                holdingName = held?.kind?.displayName,
                holdingIsFirearm = held?.kind?.isFirearm == true,
                heldAmmo = held?.ammo ?: 0,
                heldMaxAmmo = held?.maxAmmo ?: 0,
                heldReserveAmmo = held?.reserveAmmo ?: 0,
                stowedName = stowed?.kind?.displayName,
                carryingPropName = carriedProp?.kind?.displayName,
                crosshairPrompt = world.getCrosshairPrompt(),
                hasBlueCard = world.player.hasBlueCard,
                hasRedCard = world.player.hasRedCard,
                medkits = world.player.medkits,
                adsBlend = world.player.adsBlend,
                moveSpeedNorm = (speedHoriz / 6.0f).coerceIn(0f, 1.3f),
                isSprinting = world.player.isSprinting,
                objectiveText = world.objectiveText,
                subtitleText = if (world.subtitleTimer > 0f) world.lastSubtitledSpeech else "",
                discoveredLogsCount = world.discoveredLogs.size,
                dinosNeutralized = world.dinosNeutralized,
                isCrouching = world.player.isCrouching,
                damageFlash = world.player.damageFlash,
                levelCleared = world.levelCleared,
                evacTriggered = world.evacTriggered,
                gameOver = world.gameOver,
                displayFps = currentDisplayFps,
                simHz = currentSimHz,
                frameGenActive = frameGenMode != FrameGenMode.OFF
            )
        )
    }

    private fun bindCommonEnvironmentTextures() {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.cliffRock)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.sandBeach)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.foliageFrond)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    private fun bindDiffuseTexture(texId: Int) {
        if (activeBoundDiffuseTex != texId) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            activeBoundDiffuseTex = texId
        }
    }

    private fun renderScene(alpha: Float) {
        val atmo = world.currentLevel.atmosphere
        GLES20.glClearColor(atmo.fogColor.x, atmo.fogColor.y, atmo.fogColor.z, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        shader.use()
        bindCommonEnvironmentTextures()

        val p = world.player
        val activeCutscene = cutsceneMode
        val cutP = cutsceneProgress.coerceIn(0f, 1f)
        val adsInterp = if (activeCutscene == 0 && hasSnapshot && frameGenMode != FrameGenMode.OFF) {
            lerpF(prevAdsBlend, p.adsBlend, alpha)
        } else if (activeCutscene == 0) p.adsBlend else 0f
        val desiredFov = if (activeCutscene == 1) 74f else if (activeCutscene == 2) 70f else lerpF(68f, 44f, adsInterp)
        if (projDirty || abs(desiredFov - lastProjFov) > 0.08f) {
            updateProjectionMatrix(desiredFov)
        }

        val eye: Vec3
        val lookDir: Vec3
        var camUpVec = Vec3.UP
        var activeFlashPos = if (particlesAndFlash) world.flashPos else Vec3.ZERO
        var activeFlashColor = if (particlesAndFlash) world.flashColor else Vec3.ZERO
        var planePos3d: Vec3? = null
        var planePitch3d = 0f
        var planeYaw3d = 0f
        var planeRoll3d = 0f
        var planeOnFire = false
        var planeExploding = false

        if (activeCutscene == 1) {
            // TRUE 1ST-PERSON CHARTER PLANE CABIN CRASH INTRO!
            // -Z = nose/cockpit forward, +Z = cabin rear, -X = left window, +X = right aisle seats
            val beachH = TerrainData.heightAt(8f, 152f)
            val wreckGroundY = TerrainData.heightAt(-18f, 130f) + 1.4f
            if (cutP < 0.80f) {
                val flightT = (cutP / 0.80f).coerceIn(0f, 1f)
                val shakeFactor = if (cutP >= 0.42f) ((cutP - 0.42f) / 0.38f).coerceIn(0f, 1f) else 0f

                if (flightT < 0.54f) {
                    val f1 = flightT / 0.54f
                    val px = lerpF(-6f, -12f, f1)
                    val py = lerpF(48f, 34f, f1) + sin(cutP * 11f) * 0.45f
                    val pz = lerpF(285f, 205f, f1)
                    planePos3d = Vec3(px, py, pz)
                    planeYaw3d = 0.08f
                    planePitch3d = -0.05f + sin(cutP * 9f) * 0.025f
                    planeRoll3d = sin(cutP * 12f) * 0.055f
                } else {
                    val dive = ((flightT - 0.54f) / 0.46f).coerceIn(0f, 1f)
                    val shakeAirX = sin(cutP * 175f) * (0.28f + dive * 0.55f)
                    val shakeAirY = cos(cutP * 215f) * (0.24f + dive * 0.48f)
                    val px = lerpF(-12f, -18f, dive) + shakeAirX
                    val py = lerpF(34f, wreckGroundY + 0.8f, dive * dive) + shakeAirY
                    val pz = lerpF(205f, 134f, dive)
                    planePos3d = Vec3(px, py, pz)
                    planeYaw3d = 0.08f + sin(cutP * 68f) * 0.075f + dive * 0.22f
                    planePitch3d = -0.26f - dive * 0.22f + sin(cutP * 190f) * (0.045f + dive * 0.06f)
                    planeRoll3d = -0.32f - dive * 0.35f + sin(cutP * 150f) * (0.14f + dive * 0.16f)
                    planeOnFire = true
                    planeExploding = cutP >= 0.74f
                }

                // Plane basis from position + Yaw / Pitch / Roll
                val pMat = scratchMat2.setIdentity()
                    .translate(planePos3d)
                    .rotateY(planeYaw3d)
                    .rotateX(planePitch3d)
                    .rotateZ(planeRoll3d)
                    .data

                fun xformPlanePt(lx: Float, ly: Float, lz: Float): Vec3 = Vec3(
                    pMat[0] * lx + pMat[4] * ly + pMat[8] * lz + pMat[12],
                    pMat[1] * lx + pMat[5] * ly + pMat[9] * lz + pMat[13],
                    pMat[2] * lx + pMat[6] * ly + pMat[10] * lz + pMat[14]
                )
                fun xformPlaneDir(lx: Float, ly: Float, lz: Float): Vec3 = Vec3(
                    pMat[0] * lx + pMat[4] * ly + pMat[8] * lz,
                    pMat[1] * lx + pMat[5] * ly + pMat[9] * lz,
                    pMat[2] * lx + pMat[6] * ly + pMat[10] * lz
                ).normalized()

                // First-person camera seated in Row 2 Left seat (-0.56, +0.22, +0.56)
                val seatShakeX = sin(cutP * 240f) * 0.055f * shakeFactor
                val seatShakeY = cos(cutP * 290f) * 0.045f * shakeFactor
                val seatLocalX = -0.56f + seatShakeX
                val seatLocalY = 0.22f + seatShakeY
                val seatLocalZ = 0.56f

                // Camera gaze timeline:
                // 0.00..0.30: Look LEFT out Marcus's cabin window at the port wing & Isla Perdita island!
                // 0.30..0.44: Turn head FORWARD down the aisle seeing other seats & cockpit entrance!
                // 0.44..0.80: Staring forward through cockpit entrance & windshield as plane shakes violently and crashes!
                val panForwardT = ((cutP - 0.30f) / 0.14f).coerceIn(0f, 1f)
                val smoothPan = panForwardT * panForwardT * (3f - 2f * panForwardT)

                val leftWindowDir = Vec3(-0.92f, -0.14f, -0.36f).normalized()
                // Slightly angled toward center aisle so BOTH seats across/ahead AND cockpit doorway are framed!
                val forwardCabinDir = Vec3(0.14f, -0.04f, -0.99f).normalized()
                val localGaze = leftWindowDir.lerp(forwardCabinDir, smoothPan).normalized()

                eye = xformPlanePt(seatLocalX, seatLocalY, seatLocalZ)
                lookDir = xformPlaneDir(localGaze.x, localGaze.y, localGaze.z)
                camUpVec = xformPlaneDir(0f, 1f, 0f)

                if (cutP in 0.42f..0.48f) {
                    activeFlashPos = xformPlanePt(-3.2f, 0.2f, -1.2f)
                    activeFlashColor = Vec3(2.2f, 2.3f, 2.8f)
                } else if (planeOnFire) {
                    val flicker = 0.7f + 0.3f * sin(cutP * 110f)
                    activeFlashPos = xformPlanePt(-2.8f, 0.0f, -1.2f)
                    activeFlashColor = Vec3(2.6f, 1.05f, 0.22f) * flicker
                }
            } else {
                // Wake up along the surf line looking toward the smoking plane wreck on Beachhead sand
                val wakeT = ((cutP - 0.80f) / 0.20f).coerceIn(0f, 1f)
                planeExploding = cutP < 0.86f
                eye = Vec3(8f, beachH + lerpF(0.45f, p.eyeHeight, wakeT), 152f)
                val targetFocus = Vec3(-18f, wreckGroundY + lerpF(0.6f, 1.4f, wakeT), 130f)
                val endLook = Vec3.fromYawPitch(p.yaw, p.pitch)
                lookDir = (targetFocus - eye).normalized().lerp(endLook, (wakeT * 1.25f - 0.25f).coerceIn(0f, 1f)).normalized()
                if (planeExploding) {
                    activeFlashPos = Vec3(-18f, wreckGroundY + 1.5f, 130f)
                    activeFlashColor = Vec3(2.4f, 1.1f, 0.28f) * (1f - (cutP - 0.80f) / 0.06f).coerceIn(0f, 1f)
                }
            }
        } else if (activeCutscene == 2) {
            // Live 3D Summit Helipad Extraction Ascent
            val padY = TerrainData.heightAt(0f, -142f)
            eye = Vec3(sin(cutP * 1.8f) * 14f, padY + 4.5f + cutP * 42f, -134f + cutP * 34f)
            val lookAtHeli = Vec3(0f, padY + 3.2f + cutP * 22f, -142f)
            lookDir = (lookAtHeli - eye).normalized()
        } else {
            val shake = p.cameraShake
            val shakeVec = if (shake > 0.01f) {
                Vec3(
                    sin(world.worldTime * 48f) * shake * 0.055f,
                    cos(world.worldTime * 54f) * shake * 0.055f,
                    0f
                )
            } else Vec3.ZERO

            val eyeInterp = if (hasSnapshot && frameGenMode != FrameGenMode.OFF) {
                prevEye.lerp(p.eyePos, alpha)
            } else p.eyePos

            eye = eyeInterp + shakeVec
            lookDir = Vec3.fromYawPitch(p.yaw, p.pitch)
        }

        viewMatrix.setLookAt(eye, eye + lookDir, camUpVec)
        vpMatrix.multiplyInto(projMatrix, viewMatrix)

        val fogVal = if (activeCutscene == 1 && cutP < 0.78f) {
            0.0044f
        } else {
            (atmo.fogDensity / (fogDistanceFactor * 1.65f)).coerceIn(0.0014f, 0.009f)
        }
        GLES20.glUniform3f(shader.uSunDir, atmo.sunDir.x, atmo.sunDir.y, atmo.sunDir.z)
        GLES20.glUniform3f(shader.uCameraPos, eye.x, eye.y, eye.z)
        GLES20.glUniform3f(shader.uFogColor, atmo.fogColor.x, atmo.fogColor.y, atmo.fogColor.z)
        GLES20.glUniform1f(shader.uFogDensity, fogVal)
        GLES20.glUniform1f(shader.uWoundLevel, 0f)

        GLES20.glUniform3f(shader.uFlashPos, activeFlashPos.x, activeFlashPos.y, activeFlashPos.z)
        GLES20.glUniform3f(shader.uFlashColor, activeFlashColor.x, activeFlashColor.y, activeFlashColor.z)
        GLES20.glUniform1f(shader.uTime, world.worldTime)

        val farSkyRadius = maxOf(780f, graphicsQuality.maxDrawDist * 1.45f) * 0.85f

        // 1. Atmospheric Sky Dome
        GLES20.glDepthMask(false)
        GLES20.glCullFace(GLES20.GL_FRONT)
        modelMatrix.setIdentity().translate(eye).scale(farSkyRadius)
        drawMesh(unitSphere, Vec3(1f, 1f, 1f), ShaderProgram.MAT_SKY)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glDepthMask(true)

        // 2. Baked Terrain & Realistic Ocean
        bindDiffuseTexture(textures.jungleGround)
        modelMatrix.setIdentity()
        terrainMesh?.let { drawMesh(it, atmo.groundTint, ShaderProgram.MAT_TERRAIN) }

        if (atmo.showOcean) {
            modelMatrix.setIdentity().translate(0f, -0.35f, 0f)
            drawMesh(oceanMesh, Vec3(1f, 1f, 1f), ShaderProgram.MAT_WATER)
        }

        // Render live 3D Charter Plane Cabin Interior + Seats + Cockpit Entrance + Wings + Fire during Intro Cutscene
        if (activeCutscene == 1 && planePos3d != null) {
            scratchMat1.setIdentity()
                .translate(planePos3d)
                .rotateY(planeYaw3d)
                .rotateX(planePitch3d)
                .rotateZ(planeRoll3d)

            // Interior Cabin Walls, Floor, Ceiling & Cockpit Bulkhead
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            bindDiffuseTexture(textures.rustedMetal)

            // Left Cabin Wall
            modelMatrix.copyFrom(scratchMat1).translate(-1.28f, 0.35f, 0f).scale(0.12f, 1.85f, 5.8f)
            drawMesh(unitBox, Vec3(0.85f, 0.88f, 0.90f), ShaderProgram.MAT_METAL)

            // Right Cabin Wall
            modelMatrix.copyFrom(scratchMat1).translate(1.28f, 0.35f, 0f).scale(0.12f, 1.85f, 5.8f)
            drawMesh(unitBox, Vec3(0.85f, 0.88f, 0.90f), ShaderProgram.MAT_METAL)

            // Cabin Floor
            modelMatrix.copyFrom(scratchMat1).translate(0f, -0.58f, 0f).scale(2.56f, 0.12f, 5.8f)
            drawMesh(unitBox, Vec3(0.72f, 0.74f, 0.76f), ShaderProgram.MAT_METAL)

            // Cabin Ceiling
            modelMatrix.copyFrom(scratchMat1).translate(0f, 1.38f, 0f).scale(2.56f, 0.12f, 5.8f)
            drawMesh(unitBox, Vec3(0.88f, 0.90f, 0.92f), ShaderProgram.MAT_METAL)

            // Cockpit Bulkhead at z = -2.3 with open doorway gap (x = -0.45..0.45)
            modelMatrix.copyFrom(scratchMat1).translate(-0.9f, 0.35f, -2.3f).scale(0.85f, 1.85f, 0.12f)
            drawMesh(unitBox, Vec3(0.82f, 0.85f, 0.88f), ShaderProgram.MAT_METAL)
            modelMatrix.copyFrom(scratchMat1).translate(0.9f, 0.35f, -2.3f).scale(0.85f, 1.85f, 0.12f)
            drawMesh(unitBox, Vec3(0.82f, 0.85f, 0.88f), ShaderProgram.MAT_METAL)
            modelMatrix.copyFrom(scratchMat1).translate(0f, 1.0f, -2.3f).scale(0.95f, 0.75f, 0.12f)
            drawMesh(unitBox, Vec3(0.82f, 0.85f, 0.88f), ShaderProgram.MAT_METAL)

            GLES20.glEnable(GLES20.GL_CULL_FACE)

            // Passenger Seats (Row 1 & Row 2) & Cockpit Dash Console
            bindDiffuseTexture(textures.concreteRust)
            // Row 1 Left & Right
            modelMatrix.copyFrom(scratchMat1).translate(-0.58f, -0.15f, -1.0f).scale(0.52f, 0.72f, 0.55f)
            drawMesh(unitBox, Vec3(0.68f, 0.42f, 0.28f), ShaderProgram.MAT_CONCRETE)
            modelMatrix.copyFrom(scratchMat1).translate(0.58f, -0.15f, -1.0f).scale(0.52f, 0.72f, 0.55f)
            drawMesh(unitBox, Vec3(0.68f, 0.42f, 0.28f), ShaderProgram.MAT_CONCRETE)
            // Row 2 Right (across aisle from Marcus)
            modelMatrix.copyFrom(scratchMat1).translate(0.58f, -0.15f, 0.5f).scale(0.52f, 0.72f, 0.55f)
            drawMesh(unitBox, Vec3(0.68f, 0.42f, 0.28f), ShaderProgram.MAT_CONCRETE)

            // Instrument Panel Console in Cockpit
            modelMatrix.copyFrom(scratchMat1).translate(0f, 0.15f, -2.25f).scale(1.7f, 0.55f, 0.35f)
            drawMesh(unitBox, Vec3(0.35f, 0.38f, 0.42f), ShaderProgram.MAT_METAL)

            // Cockpit Master Warning & Fire LEDs strobing inside the cockpit entrance
            val alarmPulse = if (planeOnFire) (0.4f + 0.6f * abs(sin(cutP * 48f))) else 0.35f
            val ledCol = if (planeOnFire) Vec3(1.6f, 0.18f, 0.10f) * alarmPulse else Vec3(0.22f, 0.85f, 0.45f)
            modelMatrix.copyFrom(scratchMat1).translate(-0.24f, 0.22f, -2.22f).scale(0.08f, 0.04f, 0.03f)
            drawMesh(unitBox, ledCol, ShaderProgram.MAT_EMISSIVE)
            modelMatrix.copyFrom(scratchMat1).translate(0.24f, 0.22f, -2.22f).scale(0.08f, 0.04f, 0.03f)
            drawMesh(unitBox, if (planeOnFire) Vec3(1.4f, 0.55f, 0.12f) * alarmPulse else Vec3(0.22f, 0.65f, 0.95f), ShaderProgram.MAT_EMISSIVE)

            // Port & Starboard Exterior Wings & Engine Nacelles visible directly through side windows!
            bindDiffuseTexture(textures.rustedMetal)
            modelMatrix.copyFrom(scratchMat1).translate(-4.7f, -0.05f, -0.7f).scale(6.8f, 0.34f, 2.2f)
            drawMesh(realMeshes.planeWing, Vec3(0.82f, 0.84f, 0.84f), ShaderProgram.MAT_METAL)
            modelMatrix.copyFrom(scratchMat1).translate(4.7f, -0.05f, -0.7f).scale(6.8f, 0.34f, 2.2f)
            drawMesh(realMeshes.planeWing, Vec3(0.82f, 0.84f, 0.84f), ShaderProgram.MAT_METAL)
            // Left turboprop engine nacelle outside Marcus's left window
            modelMatrix.copyFrom(scratchMat1).translate(-3.1f, -0.14f, -1.25f).rotateX(1.57f).scale(0.55f, 1.55f, 0.55f)
            drawMesh(unitCyl, Vec3(0.42f, 0.44f, 0.46f), ShaderProgram.MAT_METAL)

            if (planeOnFire) {
                val pM = scratchMat1.data
                for (s in 0..7) {
                    val f = s / 7f
                    val lx = -3.1f - f * 0.4f + sin(cutP * 40f + s) * 0.25f
                    val ly = -0.05f + f * 1.1f + cos(cutP * 32f + s) * 0.22f
                    val lz = -1.3f + f * 6.5f
                    val wPos = Vec3(
                        pM[0] * lx + pM[4] * ly + pM[8] * lz + pM[12],
                        pM[1] * lx + pM[5] * ly + pM[9] * lz + pM[13],
                        pM[2] * lx + pM[6] * ly + pM[10] * lz + pM[14]
                    )
                    val flameTint = if (s <= 3) Vec3(2.1f, 0.72f, 0.16f) else Vec3(0.16f, 0.15f, 0.15f)
                    modelMatrix.setIdentity().translate(wPos).scale(0.55f + f * 1.65f)
                    drawMesh(unitSphere, flameTint, ShaderProgram.MAT_EMISSIVE)
                }
            }
            if (planeExploding) {
                val blastRadius = 2.8f + ((cutP - 0.74f) * 32f).coerceIn(0f, 5.5f)
                modelMatrix.copyFrom(scratchMat1).translate(0f, 0.2f, -2.5f).scale(blastRadius)
                drawMesh(unitSphere, Vec3(2.4f, 1.05f, 0.25f), ShaderProgram.MAT_EMISSIVE)
            }
        }

        val maxDist = maxOf(560f, graphicsQuality.maxDrawDist * 1.45f * fogDistanceFactor.coerceIn(0.85f, 1.45f))
        val maxDistSq = maxDist * maxDist
        val shadowColor = Vec3(0.06f, 0.08f, 0.06f)

        // 3. Soft Feathered Contact Shadows + Persistent Blood Decals on Terrain
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)

        if (graphicsQuality != GraphicsQuality.LOW) {
            for (col in world.colliders) {
                val radius = maxOf(col.halfExtents.x, col.halfExtents.y, col.halfExtents.z) * 1.8f + 1.5f
                if (!isVisibleInView(col.pos, radius, eye, lookDir, maxDistSq)) continue
                when (col.kind) {
                    ColliderKind.TREE_TRUNK -> drawGroundShadow(col.pos.x, col.pos.z, 4.2f, 4.2f, shadowColor)
                    ColliderKind.BOULDER -> drawGroundShadow(col.pos.x, col.pos.z, col.halfExtents.x * 2.5f, col.halfExtents.z * 2.5f, shadowColor)
                    ColliderKind.PLANE_WRECK -> if (!(activeCutscene == 1 && cutP < 0.72f)) {
                        drawGroundShadow(col.pos.x, col.pos.z, col.halfExtents.x * 2.8f, col.halfExtents.z * 2.6f, shadowColor)
                    }
                    else -> {}
                }
            }
            for (obj in world.objects) {
                if (obj.isHeld || obj.isStowed || obj.exploded) continue
                if (obj.kind != ObjectKind.CRATE && obj.kind != ObjectKind.BARREL_EXPLOSIVE && obj.kind != ObjectKind.WOOD_PLANK) continue
                val drawPos = if (hasSnapshot && frameGenMode != FrameGenMode.OFF) {
                    prevObjPos[obj.id]?.lerp(obj.pos, alpha) ?: obj.pos
                } else obj.pos
                if (!isVisibleInView(drawPos, 2.2f, eye, lookDir, maxDistSq)) continue
                drawGroundShadow(drawPos.x, drawPos.z, obj.halfExtents.x * 2.6f, obj.halfExtents.z * 2.6f, shadowColor)
            }
            for (dino in world.dinosaurs) {
                val drawPos = if (dino.ragdoll != null) {
                    dino.ragdoll!!.nodes[0].pos
                } else if (hasSnapshot && frameGenMode != FrameGenMode.OFF) {
                    prevDinoPos[dino.id]?.lerp(dino.pos, alpha) ?: dino.pos
                } else dino.pos
                if (!isVisibleInView(drawPos, 4.5f, eye, lookDir, maxDistSq)) continue
                val s = when (dino.species) {
                    DinoSpecies.TYRANT -> 4.8f
                    DinoSpecies.STEGOSAURUS -> 4.2f
                    DinoSpecies.HERBIVORE -> 3.4f
                    DinoSpecies.RAPTOR -> 2.1f
                }
                drawGroundShadow(drawPos.x, drawPos.z, s, s * 1.35f, shadowColor)
            }
        }

        // Blood splatters & pools
        for (bd in world.bloodDecals) {
            if (!isVisibleInView(bd.pos, bd.radius + 1f, eye, lookDir, maxDistSq)) continue
            modelMatrix.setIdentity()
                .translate(bd.pos)
                .rotateY(bd.rotYaw)
                .scale(bd.radius * (if (bd.isPool) 1.5f else 1.0f), 1f, bd.radius)
            drawMesh(realMeshes.shadowQuad, Vec3(1f, 1f, 1f), ShaderProgram.MAT_BLOOD_DECAL)
        }

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)

        // 4. Sculpted Environment Landmarks, Foliage & Puzzle Hardware
        for (col in world.colliders) {
            if (!col.isActive && col.kind == ColliderKind.DESTRUCTIBLE_LOCK) continue
            if (activeCutscene == 1 && cutP < 0.72f && (col.kind == ColliderKind.PLANE_WRECK || col.kind == ColliderKind.PLANE_WING)) continue
            val radius = maxOf(col.halfExtents.x, col.halfExtents.y, col.halfExtents.z) * 1.8f + 1.5f
            if (!isVisibleInView(col.pos, radius, eye, lookDir, maxDistSq)) continue
            when (col.kind) {
                ColliderKind.TREE_TRUNK -> {
                    val isPalm = (world.currentLevelIndex == 0 && col.pos.z > 20f) ||
                        (world.currentLevelIndex <= 1 && col.id % 3 == 0)
                    val leanYaw = col.id * 0.95f
                    bindDiffuseTexture(textures.barkPalm)

                    if (isPalm) {
                        modelMatrix.setIdentity()
                            .translate(col.pos)
                            .rotateY(leanYaw)
                            .scale(col.halfExtents.x * 2.3f, col.halfExtents.y * 2.6f, col.halfExtents.z * 2.3f)
                        drawMesh(realMeshes.palmTrunk, col.color, ShaderProgram.MAT_TREE_BARK)

                        val tipOffX = sin(leanYaw) * 0.02f * (col.halfExtents.z * 2.3f) + cos(leanYaw) * 0.03f * (col.halfExtents.x * 2.3f)
                        val tipOffZ = cos(leanYaw) * 0.02f * (col.halfExtents.z * 2.3f) - sin(leanYaw) * 0.03f * (col.halfExtents.x * 2.3f)
                        val topY = col.pos.y + col.halfExtents.y * 1.48f
                        GLES20.glDisable(GLES20.GL_CULL_FACE)
                        bindDiffuseTexture(textures.foliageFrond)
                        modelMatrix.setIdentity()
                            .translate(col.pos.x + tipOffX, topY, col.pos.z + tipOffZ)
                            .rotateY(col.id * 1.15f)
                            .scale(1.38f, 1.32f, 1.38f)
                        drawMesh(realMeshes.palmCrown, Vec3(1.0f, 1.04f, 0.94f), ShaderProgram.MAT_FOLIAGE)
                        GLES20.glEnable(GLES20.GL_CULL_FACE)
                    } else {
                        // Towering Lost World Redwood / Pine tree (14m trunk + high sprawling canopy overhead)
                        val groundY = col.pos.y - col.halfExtents.y
                        val trunkH = col.halfExtents.y * 5.2f
                        modelMatrix.setIdentity()
                            .translate(col.pos.x, groundY + trunkH * 0.5f, col.pos.z)
                            .rotateY(leanYaw)
                            .scale(col.halfExtents.x * 2.4f, trunkH, col.halfExtents.z * 2.4f)
                        drawMesh(realMeshes.pineTrunk, col.color, ShaderProgram.MAT_TREE_BARK)

                        GLES20.glDisable(GLES20.GL_CULL_FACE)
                        bindDiffuseTexture(textures.pineBough)
                        modelMatrix.setIdentity()
                            .translate(col.pos.x, groundY, col.pos.z)
                            .rotateY(col.id * 1.15f)
                            .scale(1.06f, 1.06f, 1.06f)
                        drawMesh(realMeshes.pineCrown, Vec3(1.0f, 1.04f, 0.96f), ShaderProgram.MAT_FOLIAGE)
                        GLES20.glEnable(GLES20.GL_CULL_FACE)
                    }

                    // Forest floor fern clusters visible across all sectors & quality presets
                    GLES20.glDisable(GLES20.GL_CULL_FACE)
                    bindDiffuseTexture(textures.foliageFrond)
                    val fx = col.pos.x + cos(col.id * 1.7f) * 1.45f
                    val fz = col.pos.z + sin(col.id * 1.7f) * 1.45f
                    val fy = TerrainData.heightAt(fx, fz) - 0.04f
                    modelMatrix.setIdentity()
                        .translate(fx, fy, fz)
                        .rotateY(col.id * 2.1f)
                        .scale(1.22f + (col.id % 3) * 0.24f)
                    drawMesh(realMeshes.jungleFern, Vec3(0.95f, 1.02f, 0.92f), ShaderProgram.MAT_FOLIAGE)
                    GLES20.glEnable(GLES20.GL_CULL_FACE)
                }
                ColliderKind.BOULDER -> {
                    bindDiffuseTexture(textures.cliffRock)
                    modelMatrix.setIdentity()
                        .translate(col.pos)
                        .rotateY(col.id * 0.85f)
                        .scale(col.halfExtents.x * 2.1f, col.halfExtents.y * 2.0f, col.halfExtents.z * 2.1f)
                    drawMesh(realMeshes.boulder, col.color, ShaderProgram.MAT_CONCRETE)
                }
                ColliderKind.PLANE_WRECK -> {
                    bindDiffuseTexture(textures.rustedMetal)
                    scratchMat1.setIdentity()
                        .translate(col.pos)
                        .rotateY(0.28f)
                        .rotateZ(-0.18f)
                    modelMatrix.copyFrom(scratchMat1)
                        .scale(col.halfExtents.x * 2.0f, col.halfExtents.y * 2.1f, col.halfExtents.z * 2.0f)
                    drawMesh(realMeshes.planeWreck.fuselage, col.color, ShaderProgram.MAT_METAL)
                    drawMesh(realMeshes.planeWreck.glass, Vec3(1f, 1f, 1f), ShaderProgram.MAT_METAL)
                    drawMesh(realMeshes.planeWreck.orangeFin, Vec3(1f, 1f, 1f), ShaderProgram.MAT_METAL)
                }
                ColliderKind.PLANE_WING -> {
                    bindDiffuseTexture(textures.rustedMetal)
                    modelMatrix.setIdentity()
                        .translate(col.pos)
                        .rotateY(0.32f)
                        .rotateZ(0.14f)
                        .scale(col.halfExtents.x * 2.0f, col.halfExtents.y * 2.2f, col.halfExtents.z * 2.0f)
                    drawMesh(realMeshes.planeWing, col.color, ShaderProgram.MAT_METAL)
                }
                ColliderKind.SECTOR_EXIT -> {
                    bindDiffuseTexture(textures.rustedMetal)
                    val pulse = 0.65f + 0.35f * sin(world.worldTime * 4.5f)
                    modelMatrix.setIdentity().translate(col.pos.x - 2.6f, col.pos.y, col.pos.z).scale(0.55f, col.halfExtents.y * 2f, 0.55f)
                    drawMesh(realMeshes.bunkerWall, Vec3(0.34f, 0.36f, 0.34f), ShaderProgram.MAT_METAL)
                    modelMatrix.setIdentity().translate(col.pos.x + 2.6f, col.pos.y, col.pos.z).scale(0.55f, col.halfExtents.y * 2f, 0.55f)
                    drawMesh(realMeshes.bunkerWall, Vec3(0.34f, 0.36f, 0.34f), ShaderProgram.MAT_METAL)
                    modelMatrix.setIdentity().translate(col.pos.x - 2.6f, col.pos.y + col.halfExtents.y + 0.3f, col.pos.z).scale(0.42f)
                    drawMesh(unitSphere, col.color * pulse, ShaderProgram.MAT_EMISSIVE)
                    modelMatrix.setIdentity().translate(col.pos.x + 2.6f, col.pos.y + col.halfExtents.y + 0.3f, col.pos.z).scale(0.42f)
                    drawMesh(unitSphere, col.color * pulse, ShaderProgram.MAT_EMISSIVE)
                }
                ColliderKind.KEYPAD_BLUE, ColliderKind.KEYPAD_RED -> {
                    bindDiffuseTexture(textures.rustedMetal)
                    modelMatrix.setIdentity()
                        .translate(col.pos)
                        .scale(col.halfExtents.x * 2f, col.halfExtents.y * 2f, col.halfExtents.z * 2f)
                    drawMesh(realMeshes.keypadPedestal, Vec3(0.75f, 0.78f, 0.80f), ShaderProgram.MAT_METAL)
                    val ledColor = if (col.unlocked) Vec3(0.2f, 1.0f, 0.4f) else col.color * (0.7f + 0.3f * sin(world.worldTime * 4f))
                    modelMatrix.setIdentity()
                        .translate(col.pos.x, col.pos.y + col.halfExtents.y * 0.52f, col.pos.z + col.halfExtents.z + 0.04f)
                        .scale(0.20f, 0.14f, 0.06f)
                    drawMesh(unitBox, ledColor, ShaderProgram.MAT_EMISSIVE)
                }
                ColliderKind.POWER_DOCK -> {
                    bindDiffuseTexture(textures.rustedMetal)
                    modelMatrix.setIdentity()
                        .translate(col.pos)
                        .scale(col.halfExtents.x * 2f, col.halfExtents.y * 2f, col.halfExtents.z * 2f)
                    drawMesh(realMeshes.powerDock, col.color, ShaderProgram.MAT_METAL)
                    val pulse = if (col.unlocked) Vec3(0.22f, 1.0f, 0.45f) else Vec3(0.95f, 0.35f, 0.14f) * (0.55f + 0.45f * sin(world.worldTime * 5f))
                    modelMatrix.setIdentity()
                        .translate(col.pos.x, col.pos.y + col.halfExtents.y * 0.55f, col.pos.z + col.halfExtents.z * 0.4f)
                        .scale(0.18f, 0.28f, 0.18f)
                    drawMesh(unitBox, pulse, ShaderProgram.MAT_EMISSIVE)
                }
                ColliderKind.GATE_SWITCH -> {
                    bindDiffuseTexture(textures.rustedMetal)
                    modelMatrix.setIdentity()
                        .translate(col.pos)
                        .rotateX(if (col.unlocked) -0.65f else 0.35f)
                        .scale(col.halfExtents.x * 2.2f, col.halfExtents.y * 2.0f, col.halfExtents.z * 2.2f)
                    drawMesh(realMeshes.gateSwitch, col.color, ShaderProgram.MAT_METAL)
                    val led = if (col.unlocked) Vec3(0.22f, 1.0f, 0.45f) else Vec3(1.0f, 0.45f, 0.15f)
                    modelMatrix.setIdentity().translate(col.pos + Vec3(0f, col.halfExtents.y * 0.65f, 0.16f)).scale(0.14f)
                    drawMesh(unitSphere, led, ShaderProgram.MAT_EMISSIVE)
                }
                ColliderKind.PRESSURE_PLATE -> {
                    bindDiffuseTexture(textures.rustedMetal)
                    val sinkY = if (col.unlocked) -0.05f else 0f
                    modelMatrix.setIdentity()
                        .translate(col.pos + Vec3(0f, sinkY, 0f))
                        .scale(col.halfExtents.x * 2f, col.halfExtents.y * 2f, col.halfExtents.z * 2f)
                    drawMesh(realMeshes.pressurePlate, if (col.unlocked) Vec3(0.25f, 0.85f, 0.42f) else col.color, ShaderProgram.MAT_METAL)
                }
                ColliderKind.DESTRUCTIBLE_LOCK -> {
                    bindDiffuseTexture(textures.rustedMetal)
                    modelMatrix.setIdentity()
                        .translate(col.pos)
                        .scale(col.halfExtents.x * 2.4f, col.halfExtents.y * 2.2f, col.halfExtents.z * 2.2f)
                    drawMesh(realMeshes.padlock, col.color, ShaderProgram.MAT_METAL)
                }
                ColliderKind.HELIPAD_BEACON -> {
                    bindDiffuseTexture(textures.rustedMetal)
                    modelMatrix.setIdentity()
                        .translate(col.pos)
                        .scale(col.halfExtents.x * 1.9f, col.halfExtents.y * 2f, col.halfExtents.z * 1.9f)
                    drawMesh(realMeshes.helipadDeck, col.color, ShaderProgram.MAT_METAL)
                    val pulse = sin(world.worldTime * 5f) * 0.35f + 0.65f
                    val beaconColor = if (world.evacTriggered) Vec3(0.2f, 1f, 0.45f) else Vec3(1f, 0.62f, 0.14f) * pulse
                    modelMatrix.setIdentity()
                        .translate(col.pos.x, col.pos.y + col.halfExtents.y + 0.35f, col.pos.z)
                        .scale(0.45f)
                    drawMesh(unitSphere, beaconColor, ShaderProgram.MAT_EMISSIVE)
                }
                ColliderKind.GATE_DOOR -> {
                    bindDiffuseTexture(textures.rustedMetal)
                    modelMatrix.setIdentity()
                        .translate(col.pos)
                        .scale(col.halfExtents.x * 2f, col.halfExtents.y * 2f, col.halfExtents.z * 2f)
                    drawMesh(realMeshes.blastGate, col.color, ShaderProgram.MAT_METAL)
                }
                else -> {
                    bindDiffuseTexture(textures.concreteRust)
                    modelMatrix.setIdentity()
                        .translate(col.pos)
                        .scale(col.halfExtents.x * 2f, col.halfExtents.y * 2f, col.halfExtents.z * 2f)
                    drawMesh(realMeshes.bunkerWall, col.color, ShaderProgram.MAT_CONCRETE)
                }
            }
        }

        if (world.currentLevel.requiresEvacBeacon) {
            bindDiffuseTexture(textures.concreteRust)
            val padCol = world.colliders.firstOrNull { it.kind == ColliderKind.HELIPAD_BEACON }
            val hx = padCol?.pos?.x ?: world.currentLevel.exitPos.x
            val hz = padCol?.pos?.z ?: world.currentLevel.exitPos.z
            val padY = TerrainData.heightAt(hx, hz) + 0.08f
            val hColor = Vec3(0.95f, 0.74f, 0.22f)
            modelMatrix.setIdentity().translate(hx - 2.6f, padY, hz).scale(0.85f, 0.06f, 7.2f)
            drawMesh(unitBox, hColor, ShaderProgram.MAT_EMISSIVE)
            modelMatrix.setIdentity().translate(hx + 2.6f, padY, hz).scale(0.85f, 0.06f, 7.2f)
            drawMesh(unitBox, hColor, ShaderProgram.MAT_EMISSIVE)
            modelMatrix.setIdentity().translate(hx, padY, hz).scale(5.2f, 0.06f, 0.85f)
            drawMesh(unitBox, hColor, ShaderProgram.MAT_EMISSIVE)
        }

        // 5. Physics Props & World Weapons
        val interpHand = if (hasSnapshot && frameGenMode != FrameGenMode.OFF) {
            prevHand.lerp(world.arm.handPos, alpha)
        } else world.arm.handPos

        for (obj in world.objects) {
            if (obj.isStowed || obj.exploded || obj.isHeld) continue
            val drawPos = if (hasSnapshot && frameGenMode != FrameGenMode.OFF) {
                prevObjPos[obj.id]?.lerp(obj.pos, alpha) ?: obj.pos
            } else obj.pos
            if (!isVisibleInView(drawPos, 2.2f, eye, lookDir, maxDistSq)) continue
            renderPhysObject(obj, drawPos, isFirstPersonView = false)
        }

        // 6. Hyper-Realistic Dinosaurs (Live Locomotion OR Multi-Body Articulated Ragdoll!)
        for (dino in world.dinosaurs) {
            val drawPos = if (dino.ragdoll != null) {
                dino.ragdoll!!.nodes[0].pos
            } else if (hasSnapshot && frameGenMode != FrameGenMode.OFF) {
                prevDinoPos[dino.id]?.lerp(dino.pos, alpha) ?: dino.pos
            } else dino.pos
            if (!isVisibleInView(drawPos, 5.0f, eye, lookDir, maxDistSq)) continue
            val drawYaw = if (hasSnapshot && frameGenMode != FrameGenMode.OFF) {
                lerpAngle(prevDinoYaw[dino.id] ?: dino.yaw, dino.yaw, alpha)
            } else dino.yaw
            renderDinosaur(dino, drawPos, drawYaw)
        }

        // 7. First-Person FPS Viewmodel (hidden during full-screen 3D cutscenes)
        if (activeCutscene == 0) {
            renderFpsViewmodel(alpha, interpHand)
        }

        // 8. Tracers, Brass Shells, Smoke & Impact Particles
        if (particlesAndFlash) {
            for (tr in world.tracers) {
                val mid = (tr.start + tr.end) * 0.5f
                val dir = (tr.end - tr.start)
                val len = dir.length().coerceAtLeast(0.05f)
                val yaw = atan2(dir.x, dir.z)
                modelMatrix.setIdentity()
                    .translate(mid)
                    .rotateY(yaw)
                    .scale(0.025f, 0.025f, len)
                drawMesh(unitBox, Vec3(1.0f, 0.92f, 0.48f), ShaderProgram.MAT_EMISSIVE)
            }

            for (pt in world.particles) {
                if (!isVisibleInView(pt.pos, 0.8f, eye, lookDir, maxDistSq)) continue
                val alphaScale = (pt.life / pt.maxLife).coerceIn(0.1f, 1f)
                modelMatrix.setIdentity()
                    .translate(pt.pos)
                    .scale(pt.size * alphaScale)
                drawMesh(unitSphere, pt.color, ShaderProgram.MAT_EMISSIVE)
            }
        }
        GLES20.glUniform1f(shader.uWoundLevel, 0f)
    }

    private fun drawGroundShadow(x: Float, z: Float, widthX: Float, lengthZ: Float, color: Vec3) {
        val y = TerrainData.heightAt(x, z) + 0.045f
        modelMatrix.setIdentity()
            .translate(x, y, z)
            .scale(widthX, 1f, lengthZ)
        drawMesh(realMeshes.shadowQuad, color, ShaderProgram.MAT_SHADOW)
    }

    private fun isVisibleInView(
        pos: Vec3,
        radius: Float,
        eye: Vec3,
        lookDir: Vec3,
        maxDistSq: Float
    ): Boolean {
        val dx = pos.x - eye.x
        val dy = pos.y - eye.y
        val dz = pos.z - eye.z
        val distSq = dx * dx + dy * dy + dz * dz
        if (distSq > maxDistSq) return false
        if (distSq < (radius + 4f) * (radius + 4f)) return true
        val dot = dx * lookDir.x + dy * lookDir.y + dz * lookDir.z
        return dot >= -radius - 2.0f
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        val diff = atan2(sin(b - a), cos(b - a))
        return a + diff * t
    }

    private fun renderPhysObject(
        obj: PhysObject,
        drawPos: Vec3,
        isFirstPersonView: Boolean = false
    ) {
        modelMatrix.setIdentity().translate(drawPos)
        if (obj.isHeld && isFirstPersonView) {
            modelMatrix.setFromBasis(drawPos, world.arm.handRight, world.arm.handUp, world.arm.handForward)
        } else {
            modelMatrix.rotateY(obj.yaw).rotateX(obj.pitch).rotateZ(obj.roll)
        }

        when (obj.kind) {
            ObjectKind.CRATE -> {
                bindDiffuseTexture(textures.woodPlank)
                modelMatrix.scale(obj.halfExtents.x * 2f, obj.halfExtents.y * 2f, obj.halfExtents.z * 2f)
                drawMesh(realMeshes.woodCrate, Vec3(0.84f, 0.72f, 0.56f), ShaderProgram.MAT_WOOD_CRATE)
            }
            ObjectKind.WOOD_PLANK -> {
                bindDiffuseTexture(textures.woodPlank)
                modelMatrix.scale(obj.halfExtents.x * 2f, obj.halfExtents.y * 2f, obj.halfExtents.z * 2f)
                drawMesh(realMeshes.woodPlank, Vec3(0.82f, 0.70f, 0.54f), ShaderProgram.MAT_WOOD_CRATE)
            }
            ObjectKind.BARREL_EXPLOSIVE -> {
                bindDiffuseTexture(textures.rustedMetal)
                modelMatrix.scale(obj.halfExtents.x * 2f, obj.halfExtents.y * 2f, obj.halfExtents.z * 2f)
                drawMesh(realMeshes.fuelDrum, Vec3(0.84f, 0.22f, 0.18f), ShaderProgram.MAT_METAL)
            }
            ObjectKind.POWER_CELL -> {
                bindDiffuseTexture(textures.rustedMetal)
                scratchMat1.copyFrom(modelMatrix)
                modelMatrix.copyFrom(scratchMat1).scale(obj.halfExtents.x * 2.2f, obj.halfExtents.y * 2.2f, obj.halfExtents.z * 2.2f)
                drawMesh(realMeshes.powerCell, Vec3(0.85f, 0.88f, 0.92f), ShaderProgram.MAT_METAL)
                val glow = 0.7f + 0.3f * sin(world.worldTime * 6f)
                modelMatrix.copyFrom(scratchMat1).scale(obj.halfExtents.x * 1.4f, obj.halfExtents.y * 0.7f, obj.halfExtents.z * 1.4f)
                drawMesh(unitCyl, Vec3(0.18f, 0.92f, 1.0f) * glow, ShaderProgram.MAT_EMISSIVE)
            }
            ObjectKind.PISTOL -> {
                bindDiffuseTexture(textures.gunFinish)
                scratchMat1.copyFrom(modelMatrix)
                drawMesh(realMeshes.pistol, Vec3(1f, 1f, 1f), ShaderProgram.MAT_METAL)
                if (isFirstPersonView) {
                    // Glowing green tritium 3-dot iron sights: 2 rear dots (+Z) flanking 1 front post (-Z muzzle)
                    modelMatrix.copyFrom(scratchMat1).translate(-0.009f, 0.080f, 0.080f).scale(0.0030f)
                    drawMesh(unitSphere, Vec3(0.25f, 1.0f, 0.45f), ShaderProgram.MAT_EMISSIVE)
                    modelMatrix.copyFrom(scratchMat1).translate(0.009f, 0.080f, 0.080f).scale(0.0030f)
                    drawMesh(unitSphere, Vec3(0.25f, 1.0f, 0.45f), ShaderProgram.MAT_EMISSIVE)
                    modelMatrix.copyFrom(scratchMat1).translate(0f, 0.081f, -0.162f).scale(0.0036f)
                    drawMesh(unitSphere, Vec3(0.30f, 1.0f, 0.50f), ShaderProgram.MAT_EMISSIVE)
                }
            }
            ObjectKind.SHOTGUN -> {
                bindDiffuseTexture(textures.gunFinish)
                scratchMat1.copyFrom(modelMatrix)
                drawMesh(realMeshes.shotgun.metal, Vec3(1f, 1f, 1f), ShaderProgram.MAT_METAL)
                bindDiffuseTexture(textures.woodPlank)
                modelMatrix.copyFrom(scratchMat1)
                drawMesh(realMeshes.shotgun.wood, Vec3(1f, 1f, 1f), ShaderProgram.MAT_WOOD_CRATE)
                if (isFirstPersonView) {
                    modelMatrix.copyFrom(scratchMat1).translate(0f, 0.076f, -0.660f).scale(0.0040f)
                    drawMesh(unitSphere, Vec3(1.0f, 0.52f, 0.16f), ShaderProgram.MAT_EMISSIVE)
                }
            }
            ObjectKind.CARBINE -> {
                bindDiffuseTexture(textures.gunFinish)
                scratchMat1.copyFrom(modelMatrix)
                drawMesh(realMeshes.carbine, Vec3(1f, 1f, 1f), ShaderProgram.MAT_METAL)
                if (isFirstPersonView) {
                    // Glowing crimson reflex reticle centered inside holographic optic hood
                    modelMatrix.copyFrom(scratchMat1).translate(0f, 0.078f, -0.020f).scale(0.0030f)
                    drawMesh(unitSphere, Vec3(1.0f, 0.16f, 0.14f), ShaderProgram.MAT_EMISSIVE)
                }
            }
            ObjectKind.MELEE_PIPE -> {
                bindDiffuseTexture(textures.rustedMetal)
                drawMesh(realMeshes.meleePipe, Vec3(0.95f, 0.96f, 0.98f), ShaderProgram.MAT_METAL)
            }
            ObjectKind.KEYCARD_BLUE -> {
                bindDiffuseTexture(textures.rustedMetal)
                drawMesh(realMeshes.keycard, Vec3(0.22f, 0.60f, 1.0f), ShaderProgram.MAT_METAL)
            }
            ObjectKind.KEYCARD_RED -> {
                bindDiffuseTexture(textures.rustedMetal)
                drawMesh(realMeshes.keycard, Vec3(0.96f, 0.24f, 0.18f), ShaderProgram.MAT_METAL)
            }
            ObjectKind.AUDIO_LOG -> {
                bindDiffuseTexture(textures.rustedMetal)
                scratchMat1.copyFrom(modelMatrix)
                drawMesh(realMeshes.audioLog, Vec3(0.88f, 0.90f, 0.88f), ShaderProgram.MAT_METAL)
                val led = if (obj.used) Vec3(0.2f, 0.7f, 0.4f) else Vec3(1f, 0.68f, 0.15f) * (0.6f + 0.4f * sin(world.worldTime * 6f))
                modelMatrix.copyFrom(scratchMat1).translate(0.09f, 0.050f, -0.05f).scale(0.018f)
                drawMesh(unitSphere, led, ShaderProgram.MAT_EMISSIVE)
            }
            ObjectKind.MED_INJECTOR -> {
                bindDiffuseTexture(textures.rustedMetal)
                scratchMat1.copyFrom(modelMatrix)
                drawMesh(realMeshes.medInjector, Vec3(1f, 1f, 1f), ShaderProgram.MAT_METAL)
                modelMatrix.copyFrom(scratchMat1).translate(0f, -0.03f, 0f).scale(0.045f, 0.08f, 0.045f)
                drawMesh(unitCyl, Vec3(0.18f, 0.95f, 0.45f), ShaderProgram.MAT_EMISSIVE)
            }
            ObjectKind.ROCK -> {
                bindDiffuseTexture(textures.cliffRock)
                modelMatrix.scale(obj.halfExtents.x * 2.1f)
                drawMesh(realMeshes.boulder, Vec3(0.68f, 0.64f, 0.56f), ShaderProgram.MAT_CONCRETE)
            }
        }
    }

    private fun renderDinosaur(dino: Dinosaur, drawPos: Vec3, drawYaw: Float) {
        val woundLevel = (1f - dino.hp / dino.maxHp).coerceIn(0f, 1f)
        GLES20.glUniform1f(shader.uWoundLevel, woundLevel)

        bindDiffuseTexture(
            when (dino.species) {
                DinoSpecies.RAPTOR -> textures.raptorHide
                DinoSpecies.TYRANT -> textures.tyrantHide
                DinoSpecies.STEGOSAURUS -> textures.stegoHide
                DinoSpecies.HERBIVORE -> textures.trikeHide
            }
        )

        val flash = if (dino.hitFlashTimer > 0f) Vec3(1.42f, 0.78f, 0.78f) else Vec3(1f, 1f, 1f)
        val scale = when (dino.species) {
            DinoSpecies.TYRANT -> 2.45f
            DinoSpecies.STEGOSAURUS -> 1.82f
            DinoSpecies.HERBIVORE -> 1.58f
            DinoSpecies.RAPTOR -> 1.28f
        }
        // Species colors, countershading, and prehistoric hide patterns are baked into each texture + mesh
        val hideColor = Vec3(1f, 1f, 1f) * flash

        val rag = dino.ragdoll
        if (rag != null) {
            renderRagdollDinosaur(dino, rag, scale, hideColor, flash)
            GLES20.glUniform1f(shader.uWoundLevel, 0f)
            return
        }

        scratchMat1.setIdentity()
            .translate(drawPos)
            .rotateY(drawYaw)
            .rotateX(dino.bodyPitch)
            .rotateZ(dino.bodyRoll)

        val speedMag = dino.vel.length()
        val moveWeight = (speedMag / dino.species.speed.coerceAtLeast(1f)).coerceIn(0.05f, 1f)
        val bob = abs(cos(dino.animPhase)) * 0.052f * scale * moveWeight
        val breathe = sin(world.worldTime * 2.4f + dino.id) * 0.016f
        val flinchTilt = if (dino.staggerTimer > 0f) sin(dino.staggerTimer * 26f) * 0.14f else 0f

        if (dino.species == DinoSpecies.HERBIVORE) {
            val rig = trikeRig
            val bodyPitch = sin(dino.animPhase) * 0.028f * moveWeight + flinchTilt
            val hipSwayX = sin(dino.animPhase) * 0.032f * scale * moveWeight
            modelMatrix.copyFrom(scratchMat1)
                .translate(hipSwayX, bob, 0f)
                .rotateX(bodyPitch)
                .scale(scale, scale * (1f + breathe), scale)
            drawMesh(rig.bodySkin, hideColor, ShaderProgram.MAT_DINO_SKIN)

            val headBob = cos(dino.animPhase) * 0.038f * moveWeight + dino.headSnapPitch
            scratchMat2.copyFrom(scratchMat1)
                .translate(rig.headPivot.x * scale + hipSwayX * 0.5f, rig.headPivot.y * scale + bob * 0.55f, rig.headPivot.z * scale)
                .rotateY(dino.headLookYaw)
                .rotateX(headBob)
                .rotateZ(dino.headRoll)
            modelMatrix.copyFrom(scratchMat2).scale(scale)
            drawMesh(rig.headSkin, hideColor * 1.02f, ShaderProgram.MAT_DINO_SKIN)
            drawMesh(rig.headHorns, Vec3(1f, 1f, 1f) * flash, ShaderProgram.MAT_TEETH_HORN)
            drawMesh(rig.headEyes, Vec3(1f, 1f, 1f), ShaderProgram.MAT_DINO_EYE)

            val trikeTailTurn = clamp(-dino.yawRate * 0.14f, -0.35f, 0.35f)
            modelMatrix.copyFrom(scratchMat1)
                .translate(rig.tailPivot.x * scale + hipSwayX, rig.tailPivot.y * scale + bob * 0.6f, rig.tailPivot.z * scale)
                .rotateY(sin(dino.animPhase * 0.5f + dino.id) * 0.16f + trikeTailTurn)
                .scale(scale)
            drawMesh(rig.tailSkin, hideColor * 0.96f, ShaderProgram.MAT_DINO_SKIN)

            // 4-beat diagonal quadruped gait (FL, FR, RL, RR)
            for (idx in HERBIVORE_LEG_X.indices) {
                val pLeg = dino.animPhase + HERBIVORE_PHASE_OFFSETS[idx]
                val swing = sin(pLeg) * 0.36f * moveWeight
                val liftY = cos(pLeg).coerceAtLeast(0f) * 0.045f * scale * moveWeight
                scratchMat2.copyFrom(scratchMat1)
                    .translate(HERBIVORE_LEG_X[idx] * scale + hipSwayX * 0.4f, 0.72f * scale + liftY, HERBIVORE_LEG_Z[idx] * scale)
                    .rotateX(swing)
                modelMatrix.copyFrom(scratchMat2).scale(scale)
                drawMesh(rig.legMesh, hideColor * 0.94f, ShaderProgram.MAT_DINO_SKIN)
                drawMesh(rig.hornToeClaws, Vec3(1f, 1f, 1f) * flash, ShaderProgram.MAT_TEETH_HORN)
            }
            GLES20.glUniform1f(shader.uWoundLevel, 0f)
            return
        }

        if (dino.species == DinoSpecies.STEGOSAURUS) {
            val rig = stegoRig
            val bodyPitch = sin(dino.animPhase) * 0.025f * moveWeight + flinchTilt
            val hipSwayX = sin(dino.animPhase) * 0.030f * scale * moveWeight
            modelMatrix.copyFrom(scratchMat1)
                .translate(hipSwayX, bob, 0f)
                .rotateX(bodyPitch)
                .scale(scale, scale * (1f + breathe), scale)
            drawMesh(rig.bodySkin, hideColor, ShaderProgram.MAT_DINO_SKIN)
            drawMesh(rig.dorsalPlates, hideColor * 1.04f, ShaderProgram.MAT_DINO_SKIN)

            val headBob = cos(dino.animPhase) * 0.035f * moveWeight + dino.headSnapPitch
            scratchMat2.copyFrom(scratchMat1)
                .translate(rig.headPivot.x * scale + hipSwayX * 0.45f, rig.headPivot.y * scale + bob * 0.5f, rig.headPivot.z * scale)
                .rotateY(dino.headLookYaw * 0.6f)
                .rotateX(headBob)
                .rotateZ(dino.headRoll)
            modelMatrix.copyFrom(scratchMat2).scale(scale)
            drawMesh(rig.headSkin, hideColor * 1.02f, ShaderProgram.MAT_DINO_SKIN)
            drawMesh(rig.headEyes, Vec3(1f, 1f, 1f), ShaderProgram.MAT_DINO_EYE)

            val stegoTailTurn = clamp(-dino.yawRate * 0.16f, -0.40f, 0.40f)
            scratchMat2.copyFrom(scratchMat1)
                .translate(rig.tailPivot.x * scale + hipSwayX, rig.tailPivot.y * scale + bob * 0.55f, rig.tailPivot.z * scale)
                .rotateY(sin(dino.animPhase * 0.5f + dino.id) * 0.22f + stegoTailTurn)
            modelMatrix.copyFrom(scratchMat2).scale(scale)
            drawMesh(rig.tailSkin, hideColor * 0.96f, ShaderProgram.MAT_DINO_SKIN)
            drawMesh(rig.tailSpikes, Vec3(1f, 1f, 1f) * flash, ShaderProgram.MAT_TEETH_HORN)

            for (idx in HERBIVORE_LEG_X.indices) {
                val pLeg = dino.animPhase + HERBIVORE_PHASE_OFFSETS[idx]
                val swing = sin(pLeg) * 0.34f * moveWeight
                val liftY = cos(pLeg).coerceAtLeast(0f) * 0.042f * scale * moveWeight
                scratchMat2.copyFrom(scratchMat1)
                    .translate(HERBIVORE_LEG_X[idx] * scale + hipSwayX * 0.4f, 0.72f * scale + liftY, HERBIVORE_LEG_Z[idx] * scale)
                    .rotateX(swing)
                modelMatrix.copyFrom(scratchMat2).scale(scale)
                drawMesh(rig.legMesh, hideColor * 0.94f, ShaderProgram.MAT_DINO_SKIN)
                drawMesh(rig.hornToeClaws, Vec3(1f, 1f, 1f) * flash, ShaderProgram.MAT_TEETH_HORN)
            }
            GLES20.glUniform1f(shader.uWoundLevel, 0f)
            return
        }

        val rig = if (dino.species == DinoSpecies.TYRANT) tyrantRig else raptorRig
        val stalkPitch = (if (dino.mood == DinoMood.AGGRESSIVE) 0.16f else 0.04f) + flinchTilt
        val hipSwayX = cos(dino.animPhase) * 0.044f * scale * moveWeight

        modelMatrix.copyFrom(scratchMat1)
            .translate(hipSwayX, bob, 0f)
            .rotateX(stalkPitch)
            .scale(scale, scale * (1f + breathe), scale)
        drawMesh(rig.bodySkin, hideColor, ShaderProgram.MAT_DINO_SKIN)
        drawMesh(rig.bodyClaws, Vec3(1f, 1f, 1f) * flash, ShaderProgram.MAT_TEETH_HORN)

        // S-curve neck stabilization + predatory tracking + Raptor head-cocking
        val neckPitch = (if (dino.mood == DinoMood.AGGRESSIVE) 0.19f else 0.05f) + dino.headSnapPitch * 0.42f
        scratchMat2.copyFrom(scratchMat1)
            .translate(rig.neckPivot.x * scale + hipSwayX * 0.55f, rig.neckPivot.y * scale + bob * 0.45f, rig.neckPivot.z * scale)
            .rotateY(dino.headLookYaw * 0.52f)
            .rotateX(neckPitch)
            .rotateZ(dino.headRoll * 0.35f)
        modelMatrix.copyFrom(scratchMat2).scale(scale)
        drawMesh(rig.neckSkin, hideColor, ShaderProgram.MAT_DINO_SKIN)

        val headPitch = -neckPitch * 0.52f + cos(dino.animPhase) * 0.035f * moveWeight + dino.headSnapPitch
        scratchMat3.copyFrom(scratchMat2)
            .translate(rig.headPivotFromNeck.x * scale, rig.headPivotFromNeck.y * scale - bob * 0.25f, rig.headPivotFromNeck.z * scale)
            .rotateY(dino.headLookYaw * 0.48f)
            .rotateX(headPitch)
            .rotateZ(dino.headRoll)
        modelMatrix.copyFrom(scratchMat3).scale(scale)
        drawMesh(rig.headSkin, hideColor * 1.02f, ShaderProgram.MAT_DINO_SKIN)
        drawMesh(rig.headTeeth, Vec3(1f, 1f, 1f) * flash, ShaderProgram.MAT_TEETH_HORN)
        drawMesh(rig.headEyes, Vec3(1f, 1f, 1f), ShaderProgram.MAT_DINO_EYE)

        val jawAngle = dino.jawOpen * 0.65f
        modelMatrix.copyFrom(scratchMat3)
            .translate(rig.jawPivotFromHead.x * scale, rig.jawPivotFromHead.y * scale, rig.jawPivotFromHead.z * scale)
            .rotateX(jawAngle)
            .scale(scale)
        drawMesh(rig.jawSkin, hideColor * 0.94f, ShaderProgram.MAT_DINO_SKIN)
        drawMesh(rig.jawTeeth, Vec3(1f, 1f, 1f) * flash, ShaderProgram.MAT_TEETH_HORN)

        // Inertial S-wave tail counterbalance responding to turn rate & body roll
        val turnTail = clamp(-dino.yawRate * 0.18f, -0.42f, 0.42f)
        val tailSway1 = sin(dino.animPhase * 0.5f + world.worldTime * 1.4f + dino.id) * 0.14f + turnTail - dino.bodyRoll * 0.55f
        val tailSway2 = sin(dino.animPhase * 0.5f + world.worldTime * 1.4f + dino.id - 0.85f) * 0.19f + turnTail * 0.85f - dino.bodyRoll * 0.40f
        scratchMat2.copyFrom(scratchMat1)
            .translate(rig.tailBasePivot.x * scale + hipSwayX, rig.tailBasePivot.y * scale + bob * 0.48f, rig.tailBasePivot.z * scale)
            .rotateY(tailSway1)
            .rotateX(stalkPitch * 0.35f)
        modelMatrix.copyFrom(scratchMat2).scale(scale)
        drawMesh(rig.tailBase, hideColor * 0.98f, ShaderProgram.MAT_DINO_SKIN)

        modelMatrix.copyFrom(scratchMat2)
            .translate(rig.tailTipPivotFromBase.x * scale, rig.tailTipPivotFromBase.y * scale, rig.tailTipPivotFromBase.z * scale)
            .rotateY(tailSway2)
            .scale(scale)
        drawMesh(rig.tailTip, hideColor * 0.96f, ShaderProgram.MAT_DINO_SKIN)

        // Two-phase stance/swing theropod digitigrade leg stride (folded knee lift on forward swing)
        val phaseL = dino.animPhase
        val phaseR = dino.animPhase + PI.toFloat()
        val hipAngleL = sin(phaseL) * 0.52f * moveWeight
        val hipAngleR = sin(phaseR) * 0.52f * moveWeight
        val kneeBendL = -hipAngleL * 0.88f + cos(phaseL).coerceAtLeast(0f) * 0.42f * moveWeight
        val kneeBendR = -hipAngleR * 0.88f + cos(phaseR).coerceAtLeast(0f) * 0.42f * moveWeight

        scratchMat2.copyFrom(scratchMat1)
            .translate(-rig.hipX * scale + hipSwayX, rig.hipY * scale + bob * 0.35f, rig.hipZ * scale)
            .rotateX(hipAngleL)
        modelMatrix.copyFrom(scratchMat2).scale(scale)
        drawMesh(rig.thighLeft, hideColor * 0.94f, ShaderProgram.MAT_DINO_SKIN)
        scratchMat2.translate(rig.kneeOffsetFromHip.x * scale, rig.kneeOffsetFromHip.y * scale, rig.kneeOffsetFromHip.z * scale)
            .rotateX(kneeBendL)
        modelMatrix.copyFrom(scratchMat2).scale(scale)
        drawMesh(rig.shinFootLeft, hideColor * 0.92f, ShaderProgram.MAT_DINO_SKIN)

        scratchMat2.copyFrom(scratchMat1)
            .translate(rig.hipX * scale + hipSwayX, rig.hipY * scale + bob * 0.35f, rig.hipZ * scale)
            .rotateX(hipAngleR)
        modelMatrix.copyFrom(scratchMat2).scale(scale)
        drawMesh(rig.thighRight, hideColor * 0.94f, ShaderProgram.MAT_DINO_SKIN)
        scratchMat2.translate(rig.kneeOffsetFromHip.x * scale, rig.kneeOffsetFromHip.y * scale, rig.kneeOffsetFromHip.z * scale)
            .rotateX(kneeBendR)
        modelMatrix.copyFrom(scratchMat2).scale(scale)
        drawMesh(rig.shinFootRight, hideColor * 0.92f, ShaderProgram.MAT_DINO_SKIN)

        GLES20.glUniform1f(shader.uWoundLevel, 0f)
    }

    /**
     * Renders a defeated dinosaur directly from its multi-body physics ragdoll skeleton!
     */
    private fun renderRagdollDinosaur(
        dino: Dinosaur,
        rag: com.example.game.physics.DinoRagdoll,
        scale: Float,
        hideColor: Vec3,
        flash: Vec3
    ) {
        val pelvis = rag.nodes[0].pos
        val chest = rag.nodes[1].pos
        val head = rag.nodes[2].pos
        val tailMid = rag.nodes[3].pos
        val tailTip = rag.nodes[4].pos
        val footL = rag.nodes[5].pos
        val footR = rag.nodes[6].pos

        val spineDir = (chest - pelvis).normalized()
        val sideDir = (footR - footL).normalized()
        val rollTilt = 1.44f * rag.sideRollSign

        val spineYaw = atan2(spineDir.x, spineDir.z)
        val spinePitch = -kotlin.math.asin(clamp(spineDir.y, -0.98f, 0.98f))
        val headDir = (head - chest).normalized()
        val headYaw = atan2(headDir.x, headDir.z)
        val headPitch = -kotlin.math.asin(clamp(headDir.y, -0.98f, 0.98f))

        if (dino.species == DinoSpecies.STEGOSAURUS) {
            val rig = stegoRig
            modelMatrix.setIdentity().translate(pelvis).rotateY(spineYaw).rotateX(spinePitch).rotateZ(rollTilt).scale(scale)
            drawMesh(rig.bodySkin, hideColor, ShaderProgram.MAT_DINO_SKIN)
            drawMesh(rig.dorsalPlates, hideColor, ShaderProgram.MAT_DINO_SKIN)

            modelMatrix.setIdentity().translate(chest).rotateY(headYaw).rotateX(headPitch).rotateZ(rollTilt * 0.9f).scale(scale)
            drawMesh(rig.headSkin, hideColor, ShaderProgram.MAT_DINO_SKIN)
            drawMesh(rig.headEyes, Vec3(1f, 1f, 1f), ShaderProgram.MAT_DINO_EYE)

            val tailDir = (pelvis - tailMid).normalized()
            modelMatrix.setIdentity().translate(tailMid).rotateY(atan2(tailDir.x, tailDir.z)).rotateZ(rollTilt * 0.7f).scale(scale)
            drawMesh(rig.tailSkin, hideColor * 0.94f, ShaderProgram.MAT_DINO_SKIN)
            drawMesh(rig.tailSpikes, Vec3(1f, 1f, 1f) * flash, ShaderProgram.MAT_TEETH_HORN)

            modelMatrix.setIdentity().translate((pelvis + footL) * 0.5f).rotateY(spineYaw).rotateZ(rollTilt).scale(scale)
            drawMesh(rig.legMesh, hideColor * 0.9f, ShaderProgram.MAT_DINO_SKIN)
            modelMatrix.setIdentity().translate((pelvis + footR) * 0.5f).rotateY(spineYaw).rotateZ(rollTilt).scale(scale)
            drawMesh(rig.legMesh, hideColor * 0.9f, ShaderProgram.MAT_DINO_SKIN)
            return
        }

        if (dino.species == DinoSpecies.HERBIVORE) {
            val rig = trikeRig
            modelMatrix.setIdentity().translate(pelvis).rotateY(spineYaw).rotateX(spinePitch).rotateZ(rollTilt).scale(scale)
            drawMesh(rig.bodySkin, hideColor, ShaderProgram.MAT_DINO_SKIN)

            modelMatrix.setIdentity().translate(chest).rotateY(headYaw).rotateX(headPitch).rotateZ(rollTilt * 0.9f).scale(scale)
            drawMesh(rig.headSkin, hideColor, ShaderProgram.MAT_DINO_SKIN)
            drawMesh(rig.headHorns, Vec3(1f, 1f, 1f) * flash, ShaderProgram.MAT_TEETH_HORN)
            drawMesh(rig.headEyes, Vec3(1f, 1f, 1f), ShaderProgram.MAT_DINO_EYE)

            val tailDir = (pelvis - tailMid).normalized()
            modelMatrix.setIdentity().translate(tailMid).rotateY(atan2(tailDir.x, tailDir.z)).rotateZ(rollTilt * 0.7f).scale(scale)
            drawMesh(rig.tailSkin, hideColor * 0.94f, ShaderProgram.MAT_DINO_SKIN)

            modelMatrix.setIdentity().translate((pelvis + footL) * 0.5f).rotateY(spineYaw).rotateZ(rollTilt).scale(scale)
            drawMesh(rig.legMesh, hideColor * 0.9f, ShaderProgram.MAT_DINO_SKIN)
            modelMatrix.setIdentity().translate((pelvis + footR) * 0.5f).rotateY(spineYaw).rotateZ(rollTilt).scale(scale)
            drawMesh(rig.legMesh, hideColor * 0.9f, ShaderProgram.MAT_DINO_SKIN)
            return
        }

        val rig = if (dino.species == DinoSpecies.TYRANT) tyrantRig else raptorRig
        val basePos = pelvis - Vec3(0f, 0.68f * scale, 0f)
        scratchMat1.setIdentity().translate(basePos + sideDir * 0.05f).rotateY(spineYaw).rotateX(spinePitch).rotateZ(rollTilt)
        modelMatrix.copyFrom(scratchMat1).scale(scale)
        drawMesh(rig.bodySkin, hideColor, ShaderProgram.MAT_DINO_SKIN)
        drawMesh(rig.bodyClaws, Vec3(1f, 1f, 1f) * flash, ShaderProgram.MAT_TEETH_HORN)

        // Neck + Skull along ragdoll head node
        modelMatrix.setIdentity().translate(chest).rotateY(headYaw).rotateX(headPitch).rotateZ(rollTilt * 0.9f).scale(scale)
        drawMesh(rig.neckSkin, hideColor, ShaderProgram.MAT_DINO_SKIN)

        scratchMat2.setIdentity().translate(head).rotateY(headYaw).rotateX(headPitch).rotateZ(rollTilt * 0.85f)
        modelMatrix.copyFrom(scratchMat2).scale(scale)
        drawMesh(rig.headSkin, hideColor, ShaderProgram.MAT_DINO_SKIN)
        drawMesh(rig.headTeeth, Vec3(1f, 1f, 1f) * flash, ShaderProgram.MAT_TEETH_HORN)
        drawMesh(rig.headEyes, Vec3(1f, 1f, 1f), ShaderProgram.MAT_DINO_EYE)
        modelMatrix.copyFrom(scratchMat2).rotateX(0.32f).scale(scale)
        drawMesh(rig.jawSkin, hideColor * 0.9f, ShaderProgram.MAT_DINO_SKIN)

        // Tail following tailMid -> tailTip ragdoll nodes
        val t1Dir = (pelvis - tailMid).normalized()
        modelMatrix.setIdentity().translate(tailMid).rotateY(atan2(t1Dir.x, t1Dir.z)).rotateX(-kotlin.math.asin(clamp(t1Dir.y, -0.95f, 0.95f))).rotateZ(rollTilt * 0.8f).scale(scale)
        drawMesh(rig.tailBase, hideColor * 0.95f, ShaderProgram.MAT_DINO_SKIN)

        val t2Dir = (tailMid - tailTip).normalized()
        modelMatrix.setIdentity().translate(tailTip).rotateY(atan2(t2Dir.x, t2Dir.z)).rotateX(-kotlin.math.asin(clamp(t2Dir.y, -0.95f, 0.95f))).rotateZ(rollTilt * 0.6f).scale(scale)
        drawMesh(rig.tailTip, hideColor * 0.90f, ShaderProgram.MAT_DINO_SKIN)

        // Articulated Ragdoll Thigh + Shin/Foot aligned along pelvis -> knee -> foot vectors
        val hipL = pelvis - sideDir * (0.20f * scale)
        val kneeL = (hipL + footL) * 0.5f + spineDir * (0.14f * scale)
        val lThighDir = (kneeL - hipL).normalized()
        val lShinDir = (footL - kneeL).normalized()
        modelMatrix.setIdentity().translate(hipL).rotateY(atan2(lThighDir.x, lThighDir.z)).rotateX(0.55f).rotateZ(rollTilt * 0.95f).scale(scale)
        drawMesh(rig.thighLeft, hideColor * 0.92f, ShaderProgram.MAT_DINO_SKIN)
        modelMatrix.setIdentity().translate(kneeL).rotateY(atan2(lShinDir.x, lShinDir.z)).rotateX(0.25f).rotateZ(rollTilt * 0.90f).scale(scale)
        drawMesh(rig.shinFootLeft, hideColor * 0.90f, ShaderProgram.MAT_DINO_SKIN)

        val hipR = pelvis + sideDir * (0.20f * scale)
        val kneeR = (hipR + footR) * 0.5f + spineDir * (0.14f * scale)
        val rThighDir = (kneeR - hipR).normalized()
        val rShinDir = (footR - kneeR).normalized()
        modelMatrix.setIdentity().translate(hipR).rotateY(atan2(rThighDir.x, rThighDir.z)).rotateX(0.35f).rotateZ(rollTilt * 0.80f).scale(scale)
        drawMesh(rig.thighRight, hideColor * 0.92f, ShaderProgram.MAT_DINO_SKIN)
        modelMatrix.setIdentity().translate(kneeR).rotateY(atan2(rShinDir.x, rShinDir.z)).rotateX(-0.15f).rotateZ(rollTilt * 0.78f).scale(scale)
        drawMesh(rig.shinFootRight, hideColor * 0.90f, ShaderProgram.MAT_DINO_SKIN)
    }

    private fun renderFpsViewmodel(alpha: Float, interpHand: Vec3) {
        val arm = world.arm
        val p = world.player
        val useInterp = hasSnapshot && frameGenMode != FrameGenMode.OFF
        val shoulder = if (useInterp) prevShoulder.lerp(arm.shoulderPos, alpha) else arm.shoulderPos
        val elbow = if (useInterp) prevElbow.lerp(arm.elbowPos, alpha) else arm.elbowPos
        val eye = if (useInterp) prevEye.lerp(p.eyePos, alpha) else p.eyePos

        val playerWound = (1f - p.hp / p.maxHp).coerceIn(0f, 1f)
        GLES20.glUniform1f(shader.uWoundLevel, playerWound)

        // Sculpted human right arm: terracotta field shirt sleeve cuff + bare forearm + 5-finger gripping hand
        val wristTarget = interpHand - arm.handForward * 0.085f
        bindDiffuseTexture(textures.humanSkin)
        drawLimbSegment(shoulder, elbow, 0.068f, Vec3(1f, 1f, 1f), ShaderProgram.MAT_ARM_SKIN, realMeshes.marcusUpperArm)
        drawLimbSegment(elbow, wristTarget, 0.056f, Vec3(1f, 1f, 1f), ShaderProgram.MAT_ARM_SKIN, realMeshes.marcusForearm)

        // Sculpted 5-finger right gripping human hand (seated cleanly around weapon grip below slide)
        scratchMat2.setFromBasis(interpHand, arm.handRight, arm.handUp, arm.handForward)
        modelMatrix.copyFrom(scratchMat2)
        drawMesh(realMeshes.marcusHandOpen, Vec3(1f, 1f, 1f), ShaderProgram.MAT_ARM_SKIN)

        // Support Left Arm + 5-finger Left Hand cradling two-handed rifles/shotguns
        val heldWeapon = arm.heldObjectId?.let { id -> world.objects.find { it.id == id } }
        val adsInterp = if (useInterp) lerpF(prevAdsBlend, p.adsBlend, alpha) else p.adsBlend
        val showSupportArm = heldWeapon != null && p.carriedPropId == null && (
            heldWeapon.kind == ObjectKind.SHOTGUN ||
                heldWeapon.kind == ObjectKind.CARBINE ||
                (heldWeapon.kind == ObjectKind.PISTOL && adsInterp > 0.35f)
            )
        if (showSupportArm) {
            val supportHandPos = when (heldWeapon.kind) {
                ObjectKind.SHOTGUN -> interpHand + arm.handForward * 0.32f - arm.handUp * 0.005f - arm.handRight * 0.006f
                ObjectKind.CARBINE -> interpHand + arm.handForward * 0.25f - arm.handUp * 0.005f - arm.handRight * 0.006f
                else -> interpHand - arm.handRight * 0.018f - arm.handUp * 0.022f - arm.handForward * 0.012f
            }
            val camRight = Vec3(cos(p.yaw), 0f, sin(p.yaw)).normalized()
            val camFwd = Vec3.fromYawPitch(p.yaw, p.pitch)
            val camUp = camRight.cross(camFwd).normalized()
            val leftShoulder = eye - camRight * 0.24f - camUp * 0.23f + camFwd * 0.02f
            val leftElbow = leftShoulder * 0.48f + supportHandPos * 0.52f - camRight * 0.16f - camUp * 0.15f
            val leftWrist = supportHandPos - arm.handForward * 0.085f
            drawLimbSegment(leftShoulder, leftElbow, 0.066f, Vec3(1f, 1f, 1f), ShaderProgram.MAT_ARM_SKIN, realMeshes.marcusUpperArm)
            drawLimbSegment(leftElbow, leftWrist, 0.054f, Vec3(1f, 1f, 1f), ShaderProgram.MAT_ARM_SKIN, realMeshes.marcusForearm)
            modelMatrix.setFromBasis(supportHandPos, arm.handRight, arm.handUp, arm.handForward)
            drawMesh(realMeshes.marcusLeftHand, Vec3(1f, 1f, 1f), ShaderProgram.MAT_ARM_SKIN)
        }

        GLES20.glUniform1f(shader.uWoundLevel, 0f)

        // Active FPS Firearm / Melee Weapon seated cleanly inside gripping palm
        if (heldWeapon != null && p.carriedPropId == null) {
            renderPhysObject(heldWeapon, interpHand, isFirstPersonView = true)
        }
    }

    private fun drawLimbSegment(a: Vec3, b: Vec3, radius: Float, color: Vec3, matType: Float, limbMesh: Mesh) {
        val diff = b - a
        val len = diff.length().coerceAtLeast(0.01f)
        val mid = (a + b) * 0.5f
        val dir = diff / len
        val yaw = atan2(dir.x, dir.z)
        val horiz = sqrt(dir.x * dir.x + dir.z * dir.z)
        val pitch = atan2(horiz, dir.y)

        modelMatrix.setIdentity()
            .translate(mid)
            .rotateY(yaw)
            .rotateX(pitch)
            .scale(radius * 2f, len, radius * 2f)
        drawMesh(limbMesh, color, matType)
    }

    private fun drawMesh(mesh: Mesh, tint: Vec3, materialType: Float) {
        mvpMatrix.multiplyInto(vpMatrix, modelMatrix)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix.data, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix.data, 0)
        GLES20.glUniform3f(shader.uTintColor, tint.x, tint.y, tint.z)
        GLES20.glUniform1f(shader.uMaterialType, materialType)
        mesh.draw(shader)
    }

    companion object {
        private val HERBIVORE_LEG_X = floatArrayOf(-0.42f, 0.42f, -0.42f, 0.42f)
        private val HERBIVORE_LEG_Z = floatArrayOf(0.58f, 0.58f, -0.58f, -0.58f)
        private val HERBIVORE_PHASE_OFFSETS = floatArrayOf(0f, PI.toFloat(), PI.toFloat() + 0.22f, 0.22f)
    }
}
