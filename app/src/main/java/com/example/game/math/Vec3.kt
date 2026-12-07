package com.example.game.math

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    operator fun times(o: Vec3) = Vec3(x * o.x, y * o.y, z * o.z)
    operator fun div(s: Float) = if (s != 0f) Vec3(x / s, y / s, z / s) else ZERO
    operator fun unaryMinus() = Vec3(-x, -y, -z)

    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z

    fun cross(o: Vec3): Vec3 = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )

    fun lengthSq(): Float = x * x + y * y + z * z

    fun length(): Float = sqrt(lengthSq())

    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-5f) this / len else Vec3(0f, 0f, -1f)
    }

    fun horizontalNormalized(): Vec3 {
        val len = sqrt(x * x + z * z)
        return if (len > 1e-5f) Vec3(x / len, 0f, z / len) else Vec3(0f, 0f, -1f)
    }

    fun lerp(target: Vec3, t: Float): Vec3 {
        val clamped = t.coerceIn(0f, 1f)
        return Vec3(
            x + (target.x - x) * clamped,
            y + (target.y - y) * clamped,
            z + (target.z - z) * clamped
        )
    }

    fun distanceTo(o: Vec3): Float = (this - o).length()

    fun distanceSqTo(o: Vec3): Float = (this - o).lengthSq()

    fun rotateY(rad: Float): Vec3 {
        val c = cos(rad)
        val s = sin(rad)
        return Vec3(x * c + z * s, y, -x * s + z * c)
    }

    fun rotateX(rad: Float): Vec3 {
        val c = cos(rad)
        val s = sin(rad)
        return Vec3(x, y * c - z * s, y * s + z * c)
    }

    fun rotateZ(rad: Float): Vec3 {
        val c = cos(rad)
        val s = sin(rad)
        return Vec3(x * c - y * s, x * s + y * c, z)
    }

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
        val UP = Vec3(0f, 1f, 0f)
        val FORWARD = Vec3(0f, 0f, -1f)
        val RIGHT = Vec3(1f, 0f, 0f)

        fun fromYawPitch(yawRad: Float, pitchRad: Float): Vec3 {
            val cosPitch = cos(pitchRad)
            return Vec3(
                x = sin(yawRad) * cosPitch,
                y = sin(pitchRad),
                z = -cos(yawRad) * cosPitch
            ).normalized()
        }

        fun yawFromDir(dir: Vec3): Float = atan2(dir.x, -dir.z)
    }
}

fun clamp(value: Float, minVal: Float, maxVal: Float): Float =
    value.coerceIn(minVal, maxVal)

fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)
