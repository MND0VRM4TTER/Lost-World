package com.example.game.physics

import com.example.game.math.Vec3
import kotlin.math.sin

enum class ObjectKind(
    val displayName: String,
    val mass: Float,
    val isWeapon: Boolean,
    val isFirearm: Boolean,
    val isConsumable: Boolean = false
) {
    CRATE("Supply Crate", 18f, false, false),
    WOOD_PLANK("Timber Plank", 9.5f, true, false),
    BARREL_EXPLOSIVE("Fuel Drum", 24f, false, false),
    POWER_CELL("Power Cell", 2.2f, false, false),
    PISTOL("BioCore 9mm Sidearm", 1.4f, true, true),
    SHOTGUN("12G Pump Shotgun", 4.2f, true, true),
    CARBINE("Tactical M4 Carbine", 3.4f, true, true),
    MELEE_PIPE("Steel Rebar", 2.8f, true, false),
    KEYCARD_BLUE("Blue Security Card", 0.2f, false, false),
    KEYCARD_RED("Red Override Card", 0.2f, false, false),
    ROCK("Island Stone", 3.5f, true, false),
    AUDIO_LOG("Field Recorder", 0.4f, false, false),
    MED_INJECTOR("Bio-Med Injector", 0.3f, false, false, isConsumable = true)
}

data class PhysObject(
    val id: Int,
    val kind: ObjectKind,
    var pos: Vec3,
    var vel: Vec3 = Vec3.ZERO,
    val halfExtents: Vec3,
    var yaw: Float = 0f,
    var pitch: Float = 0f,
    var roll: Float = 0f,
    var angVel: Vec3 = Vec3.ZERO,
    var isHeld: Boolean = false,
    var isStowed: Boolean = false,
    var ammo: Int = 0,
    val maxAmmo: Int = 0,
    var reserveAmmo: Int = if (maxAmmo > 0) maxAmmo * 2 else 0,
    val damage: Float = 0f,
    val recoilImpulse: Float = 0f,
    val weightDroop: Float = 0f,
    var exploded: Boolean = false,
    var used: Boolean = false,
    val logId: Int = -1
)

enum class ColliderKind {
    WALL,
    FENCE_POST,
    BUNKER,
    GATE_DOOR,
    KEYPAD_BLUE,
    KEYPAD_RED,
    POWER_DOCK,
    GATE_SWITCH,
    PRESSURE_PLATE,
    DESTRUCTIBLE_LOCK,
    HELIPAD_BEACON,
    TREE_TRUNK,
    BOULDER,
    PLANE_WRECK,
    PLANE_WING,
    SECTOR_EXIT
}

data class StaticCollider(
    val id: Int,
    val kind: ColliderKind,
    var pos: Vec3,
    val halfExtents: Vec3,
    val color: Vec3,
    var isActive: Boolean = true,
    var openProgress: Float = 0f,
    var unlocked: Boolean = false,
    val basePos: Vec3 = pos
)

enum class DinoSpecies(val label: String, val maxHp: Float, val speed: Float, val attackDmg: Float) {
    RAPTOR("Velociraptor", 90f, 7.2f, 16f),
    TYRANT("Tyrannosaur", 360f, 5.4f, 38f),
    HERBIVORE("Triceratops", 220f, 2.8f, 18f),
    STEGOSAURUS("Stegosaurus", 280f, 2.5f, 22f)
}

enum class DinoMood {
    CURIOUS,
    STALKING,
    AGGRESSIVE,
    FEARFUL,
    DEFEATED
}

data class RagdollNode(
    var pos: Vec3,
    var vel: Vec3 = Vec3.ZERO,
    val radius: Float = 0.22f
)

data class RagdollConstraint(
    val nodeA: Int,
    val nodeB: Int,
    val restLength: Float
)

/**
 * Multi-node articulated skeletal ragdoll for defeated dinosaurs.
 * Node layout:
 *  0 = pelvis, 1 = chest, 2 = head, 3 = tailMid, 4 = tailTip, 5 = footL, 6 = footR
 */
class DinoRagdoll(
    val nodes: Array<RagdollNode>,
    val constraints: List<RagdollConstraint>,
    var restYaw: Float = 0f,
    var sideRollSign: Float = 1f,
    var settleTimer: Float = 6.0f
)

data class Dinosaur(
    val id: Int,
    val species: DinoSpecies,
    var pos: Vec3,
    var vel: Vec3 = Vec3.ZERO,
    var yaw: Float = 0f,
    var bodyPitch: Float = 0f,
    var bodyRoll: Float = 0f,
    var headLookYaw: Float = 0f,
    var headSnapPitch: Float = 0f,
    var headRoll: Float = 0f,
    var yawRate: Float = 0f,
    var hp: Float = species.maxHp,
    val maxHp: Float = species.maxHp,
    var mood: DinoMood = DinoMood.CURIOUS,
    var animPhase: Float = 0f,
    var prevStepSin: Float = 0f,
    var attackCooldown: Float = 0f,
    var lungeCooldown: Float = 1.5f,
    var isGrounded: Boolean = true,
    var vertVel: Float = 0f,
    var staggerTimer: Float = 0f,
    var jawOpen: Float = 0f,
    var hitFlashTimer: Float = 0f,
    var stepTimer: Float = 0f,
    val homePos: Vec3 = pos,
    var alertTimer: Float = 0f,
    var vocalTimer: Float = 1.8f + (id % 5) * 1.1f,
    var ragdoll: DinoRagdoll? = null
)

data class PlayerState(
    var pos: Vec3 = Vec3(0f, 1.5f, 52f),
    var vel: Vec3 = Vec3.ZERO,
    var yaw: Float = 0f,
    var pitch: Float = -0.05f,
    var hp: Float = 100f,
    val maxHp: Float = 100f,
    var stamina: Float = 100f,
    val maxStamina: Float = 100f,
    var isSprinting: Boolean = false,
    var isCrouching: Boolean = false,
    var isGrounded: Boolean = true,
    var adsBlend: Float = 0f,
    var stowedObjId: Int? = null,
    var carriedPropId: Int? = null,
    var hasBlueCard: Boolean = false,
    var hasRedCard: Boolean = false,
    var medkits: Int = 0,
    var damageFlash: Float = 0f,
    var cameraShake: Float = 0f,
    var walkBobPhase: Float = 0f
) {
    val eyeHeight: Float
        get() = if (isCrouching) 1.08f else 1.74f

    val eyePos: Vec3
        get() = pos + Vec3(0f, eyeHeight + sin(walkBobPhase) * 0.032f, 0f)
}

data class ParticleFx(
    var pos: Vec3,
    var vel: Vec3,
    var color: Vec3,
    var size: Float,
    var life: Float,
    val maxLife: Float
)

data class TracerFx(
    val start: Vec3,
    val end: Vec3,
    var life: Float
)

data class BloodDecal(
    val pos: Vec3,
    val radius: Float,
    val rotYaw: Float,
    val isPool: Boolean = false
)

data class ControlInput(
    val moveX: Float = 0f,         // -1..1 strafe
    val moveY: Float = 0f,         // -1..1 forward/back
    val lookDeltaYaw: Float = 0f,
    val lookDeltaPitch: Float = 0f,
    val adsHeld: Boolean = false,      // LT: Aim Down Sights
    val fireHeld: Boolean = false,     // RT: Continuous/Semi fire
    val sprintHeld: Boolean = false,
    val jumpPressed: Boolean = false,  // A
    val crouchToggled: Boolean = false,// B
    val interactPressed: Boolean = false, // X: Grab/Use/Activate/Carry
    val swapPressed: Boolean = false,     // Y: Swap Weapon
    val reloadPressed: Boolean = false,   // R: Reload / Ammo check
    val healPressed: Boolean = false,     // LB: Use Bio-Med Injector
    val bashThrowPressed: Boolean = false // RB: Melee Bash or Throw Prop
)

enum class GameEventType {
    GUNSHOT_PISTOL,
    GUNSHOT_SHOTGUN,
    GUNSHOT_CARBINE,
    EMPTY_CLICK,
    RELOAD,
    GRAB_ITEM,
    DROP_ITEM,
    STOW_ITEM,
    CRATE_THUD,
    MELEE_HIT,
    EXPLOSION,
    KEYPAD_UNLOCK,
    KEYPAD_DENIED,
    POWER_INSERT,
    SWITCH_PULL,
    LOCK_BREAK,
    RAPTOR_BARK,
    RAPTOR_SCREECH,
    TYRANT_ROAR,
    TYRANT_STOMP,
    TRIKE_BELLOW,
    AMBIENT_BIRD_CALL,
    AMBIENT_FOREST_ANIMAL,
    PLAYER_HURT,
    FALL_PAIN,
    HEARTBEAT,
    MED_USE,
    AUDIO_LOG_FOUND,
    LEVEL_CLEARED,
    EVAC_WIN,
    PLAYER_DIED
}

data class GameEvent(
    val type: GameEventType,
    val intensity: Float = 1f,
    val message: String? = null,
    val logId: Int = -1
)

object TerrainData {
    const val WORLD_EXTENT = 240f

    @Volatile
    var activeArchetype: TerrainArchetype = TerrainArchetype.BEACH_COAST

    fun heightAt(x: Float, z: Float): Float = LevelCatalog.heightAt(activeArchetype, x, z)

    fun colorAt(x: Float, y: Float, z: Float): Vec3 = LevelCatalog.colorAt(activeArchetype, x, y, z)
}
