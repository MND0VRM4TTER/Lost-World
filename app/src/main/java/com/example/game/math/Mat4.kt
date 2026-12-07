package com.example.game.math

import android.opengl.Matrix
import kotlin.math.PI

class Mat4 {
    val data = FloatArray(16)

    init {
        Matrix.setIdentityM(data, 0)
    }

    fun setIdentity(): Mat4 {
        Matrix.setIdentityM(data, 0)
        return this
    }

    fun setPerspective(fovDeg: Float, aspect: Float, near: Float, far: Float): Mat4 {
        Matrix.perspectiveM(data, 0, fovDeg, aspect, near, far)
        return this
    }

    fun setLookAt(eye: Vec3, target: Vec3, up: Vec3 = Vec3.UP): Mat4 {
        Matrix.setLookAtM(
            data, 0,
            eye.x, eye.y, eye.z,
            target.x, target.y, target.z,
            up.x, up.y, up.z
        )
        return this
    }

    fun translate(x: Float, y: Float, z: Float): Mat4 {
        Matrix.translateM(data, 0, x, y, z)
        return this
    }

    fun translate(v: Vec3): Mat4 = translate(v.x, v.y, v.z)

    fun rotateY(rad: Float): Mat4 {
        Matrix.rotateM(data, 0, rad * RAD_TO_DEG, 0f, 1f, 0f)
        return this
    }

    fun rotateX(rad: Float): Mat4 {
        Matrix.rotateM(data, 0, rad * RAD_TO_DEG, 1f, 0f, 0f)
        return this
    }

    fun rotateZ(rad: Float): Mat4 {
        Matrix.rotateM(data, 0, rad * RAD_TO_DEG, 0f, 0f, 1f)
        return this
    }

    fun scale(x: Float, y: Float, z: Float): Mat4 {
        Matrix.scaleM(data, 0, x, y, z)
        return this
    }

    fun scale(s: Float): Mat4 = scale(s, s, s)

    fun setFromBasis(origin: Vec3, right: Vec3, up: Vec3, forward: Vec3): Mat4 {
        data[0] = right.x; data[1] = right.y; data[2] = right.z; data[3] = 0f
        data[4] = up.x; data[5] = up.y; data[6] = up.z; data[7] = 0f
        data[8] = -forward.x; data[9] = -forward.y; data[10] = -forward.z; data[11] = 0f
        data[12] = origin.x; data[13] = origin.y; data[14] = origin.z; data[15] = 1f
        return this
    }

    fun multiplyInto(lhs: Mat4, rhs: Mat4): Mat4 {
        Matrix.multiplyMM(data, 0, lhs.data, 0, rhs.data, 0)
        return this
    }

    fun copyFrom(other: Mat4): Mat4 {
        other.data.copyInto(data)
        return this
    }

    companion object {
        private const val RAD_TO_DEG = (180.0 / PI).toFloat()
    }
}
