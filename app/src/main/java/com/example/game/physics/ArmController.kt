package com.example.game.physics

import com.example.game.math.Vec3
import com.example.game.math.lerpF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Modern FPS Viewmodel & Tactical Weapon Rig with realistic shoulder-elbow-hand IK.
 * Drives crisp hip-fire -> ADS sight alignment, sprint weapon cant, recoil kick, reload dip,
 * melee bash arc, and forward physics-carry anchor for crates/planks/barrels/power cells.
 */
class ArmController {
    var handPos = Vec3.ZERO
    var handVel = Vec3.ZERO
    var shoulderPos = Vec3.ZERO
    var elbowPos = Vec3.ZERO

    var handForward = Vec3.FORWARD
    var handUp = Vec3.UP
    var handRight = Vec3.RIGHT

    var heldObjectId: Int? = null
    var gripAmount = 0f

    private var recoilPitchOffset = 0f
    private var recoilPitchVel = 0f
    private var recoilBackOffset = 0f
    private var swingTimer = 0f
    private var swapTimer = 0f
    private var reloadTimer = 0f
    private var initialized = false

    val upperArmLen = 0.34f
    val forearmLen = 0.33f
    val maxReach = upperArmLen + forearmLen - 0.02f

    fun triggerRecoil(impulse: Float) {
        recoilPitchVel += impulse * 9.0f
        recoilBackOffset = (recoilBackOffset + impulse * 0.12f).coerceAtMost(0.16f)
    }

    fun triggerMeleeSwing() {
        swingTimer = 0.26f
    }

    fun triggerStowReach() {
        swapTimer = 0.28f
    }

    fun triggerReload() {
        reloadTimer = 0.55f
    }

    fun resetPose() {
        recoilPitchOffset = 0f
        recoilPitchVel = 0f
        recoilBackOffset = 0f
        swingTimer = 0f
        swapTimer = 0f
        reloadTimer = 0f
    }

    fun update(
        dt: Float,
        player: PlayerState,
        heldObj: PhysObject?,
        @Suppress("UNUSED_PARAMETER") staticColliders: List<StaticCollider>
    ) {
        val camYaw = player.yaw
        val camPitch = player.pitch
        val camForward = Vec3.fromYawPitch(camYaw, camPitch)
        val camRight = Vec3(cos(camYaw), 0f, sin(camYaw)).normalized()
        val camUp = camRight.cross(camForward).normalized()

        val eye = player.eyePos
        shoulderPos = eye + camRight * 0.22f - camUp * 0.20f + camForward * 0.03f

        // Recoil spring recovery
        val recoilSpring = -recoilPitchOffset * 76f - recoilPitchVel * 12f
        recoilPitchVel += recoilSpring * dt
        recoilPitchOffset += recoilPitchVel * dt
        recoilBackOffset = (recoilBackOffset - dt * 0.85f).coerceAtLeast(0f)

        var swingForward = 0f
        var swingSide = 0f
        var swingUp = 0f
        if (swingTimer > 0f) {
            swingTimer = (swingTimer - dt).coerceAtLeast(0f)
            val phase = 1f - (swingTimer / 0.26f)
            val wave = sin(phase * PI.toFloat())
            swingForward = wave * 0.26f
            swingSide = -wave * 0.22f
            swingUp = -wave * 0.04f
        }
        if (swapTimer > 0f) {
            swapTimer = (swapTimer - dt).coerceAtLeast(0f)
            val wave = sin((1f - swapTimer / 0.28f) * PI.toFloat())
            swingUp -= wave * 0.22f
            swingSide -= wave * 0.08f
        }
        if (reloadTimer > 0f) {
            reloadTimer = (reloadTimer - dt).coerceAtLeast(0f)
            val wave = sin((1f - reloadTimer / 0.55f) * PI.toFloat())
            swingUp -= wave * 0.14f
            swingSide -= wave * 0.10f
        }

        val walkSpeed = sqrt(player.vel.x * player.vel.x + player.vel.z * player.vel.z)
        val bobAmp = (walkSpeed / 6f).coerceIn(0f, 1.2f) * (1f - player.adsBlend * 0.72f)
        val swayX = sin(player.walkBobPhase * 0.5f) * 0.016f * bobAmp
        val swayY = kotlin.math.abs(cos(player.walkBobPhase * 0.5f)) * 0.012f * bobAmp
        val sprintDip = if (player.isSprinting && heldObj != null) 0.06f else 0f

        // Modern FPS Viewmodel Placement: Hip-fire on right vs ADS centered on 3-dot tritium iron sights
        val hipRight = if (heldObj?.kind?.isFirearm == true) 0.22f else 0.24f
        val hipUp = if (heldObj?.kind?.isFirearm == true) -0.145f else -0.18f
        val hipFwd = if (heldObj?.kind?.isFirearm == true) 0.44f else 0.46f

        val adsRight = 0.002f
        val adsUp = -0.078f
        val adsFwd = 0.35f

        val offRight = lerpF(hipRight, adsRight, player.adsBlend) + swayX + swingSide
        val offUp = lerpF(hipUp, adsUp, player.adsBlend) - swayY - sprintDip + swingUp
        val offFwd = lerpF(hipFwd, adsFwd, player.adsBlend) + swingForward - recoilBackOffset

        val desiredHand = eye + camRight * offRight + camUp * offUp + camForward * offFwd
        if (!initialized) {
            handPos = desiredHand
            initialized = true
        } else {
            val prev = handPos
            val follow = (dt * 28f).coerceAtMost(1f)
            handPos = prev.lerp(desiredHand, follow)
            handVel = (handPos - prev) / dt.coerceAtLeast(0.001f)
        }

        // 2-bone elbow IK for first-person sleeve/forearm aesthetics
        val toHand = handPos - shoulderPos
        val finalDist = toHand.length().coerceIn(0.16f, maxReach)
        val shoulderToHandDir = toHand.normalized()
        val poleDir = (camRight * 0.72f - camUp * 0.65f - camForward * 0.25f).normalized()
        val cosAngle = ((upperArmLen * upperArmLen + finalDist * finalDist - forearmLen * forearmLen) /
            (2f * upperArmLen * finalDist)).coerceIn(-0.98f, 0.98f)
        val sinAngle = sqrt((1f - cosAngle * cosAngle).coerceAtLeast(0f))
        val orthoPole = (poleDir - shoulderToHandDir * poleDir.dot(shoulderToHandDir)).normalized()
        elbowPos = shoulderPos +
            shoulderToHandDir * (upperArmLen * cosAngle) +
            orthoPole * (upperArmLen * sinAngle)

        // Orientation tracks camera crosshair cleanly (+ slight sprint cant + recoil pitch)
        val cantRoll = if (player.isSprinting && player.adsBlend < 0.3f) 0.42f else 0f
        val totalPitch = recoilPitchOffset + (if (reloadTimer > 0f) -0.35f else 0f)
        val pitchedFwd = (camForward * cos(totalPitch) + camUp * sin(totalPitch)).normalized()
        val pitchedUp = (camUp * cos(totalPitch) - camForward * sin(totalPitch)).normalized()

        val rolledRight = (camRight * cos(cantRoll) + pitchedUp * sin(cantRoll)).normalized()
        val rolledUp = (pitchedUp * cos(cantRoll) - camRight * sin(cantRoll)).normalized()

        handForward = pitchedFwd
        handRight = rolledRight
        handUp = rolledUp

        gripAmount = if (heldObj != null) 1f else 0.2f
    }
}
