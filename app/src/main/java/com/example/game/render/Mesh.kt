package com.example.game.render

import android.opengl.GLES20
import com.example.game.data.BakedAssetStore
import com.example.game.data.BakedTerrainMap
import com.example.game.math.Vec3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

class Mesh(
    val rawVertices: FloatArray,
    val rawIndices: ShortArray
) {
    private val indexCount = rawIndices.size
    private val buffers = IntArray(2)
    private var uploaded = false

    private val vertexBuffer: FloatBuffer by lazy {
        ByteBuffer
            .allocateDirect(rawVertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(rawVertices)
                position(0)
            }
    }

    private val indexBuffer: ShortBuffer by lazy {
        ByteBuffer
            .allocateDirect(rawIndices.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .apply {
                put(rawIndices)
                position(0)
            }
    }

    private fun ensureUploaded() {
        if (uploaded) return
        GLES20.glGenBuffers(2, buffers, 0)
        if (buffers[0] != 0 && buffers[1] != 0) {
            vertexBuffer.position(0)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffers[0])
            GLES20.glBufferData(
                GLES20.GL_ARRAY_BUFFER,
                vertexBuffer.capacity() * 4,
                vertexBuffer,
                GLES20.GL_STATIC_DRAW
            )
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)

            indexBuffer.position(0)
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, buffers[1])
            GLES20.glBufferData(
                GLES20.GL_ELEMENT_ARRAY_BUFFER,
                indexBuffer.capacity() * 2,
                indexBuffer,
                GLES20.GL_STATIC_DRAW
            )
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
            uploaded = true
        }
    }

    fun draw(shader: ShaderProgram) {
        ensureUploaded()
        val stride = STRIDE_BYTES
        if (uploaded) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffers[0])
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, buffers[1])

            GLES20.glEnableVertexAttribArray(shader.aPosition)
            GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, stride, 0)

            GLES20.glEnableVertexAttribArray(shader.aNormal)
            GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)

            GLES20.glEnableVertexAttribArray(shader.aColor)
            GLES20.glVertexAttribPointer(shader.aColor, 3, GLES20.GL_FLOAT, false, stride, 6 * 4)

            GLES20.glEnableVertexAttribArray(shader.aTexCoord)
            GLES20.glVertexAttribPointer(shader.aTexCoord, 2, GLES20.GL_FLOAT, false, stride, 9 * 4)

            GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, 0)

            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
        } else {
            vertexBuffer.position(0)
            GLES20.glEnableVertexAttribArray(shader.aPosition)
            GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)

            vertexBuffer.position(3)
            GLES20.glEnableVertexAttribArray(shader.aNormal)
            GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)

            vertexBuffer.position(6)
            GLES20.glEnableVertexAttribArray(shader.aColor)
            GLES20.glVertexAttribPointer(shader.aColor, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)

            vertexBuffer.position(9)
            GLES20.glEnableVertexAttribArray(shader.aTexCoord)
            GLES20.glVertexAttribPointer(shader.aTexCoord, 2, GLES20.GL_FLOAT, false, stride, vertexBuffer)

            GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, indexBuffer)
        }
    }

    fun dispose() {
        if (uploaded) {
            GLES20.glDeleteBuffers(2, buffers, 0)
            buffers[0] = 0
            buffers[1] = 0
            uploaded = false
        }
    }

    companion object {
        const val FLOATS_PER_VERTEX = 11
        private const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4

        fun fromBakedAsset(meshName: String): Mesh {
            val data = BakedAssetStore.loadMeshData(meshName)
            return Mesh(data.vertices, data.indices)
        }

        fun fromBakedTerrain(
            map: BakedTerrainMap,
            gridSize: Int
        ): Mesh {
            val res = gridSize.coerceIn(16, map.gridX)
            val verts = FloatArray((res + 1) * (res + 1) * FLOATS_PER_VERTEX)
            val indices = ShortArray(res * res * 6)
            val step = (map.worldExtent * 2f) / res
            val eps = step * 0.5f

            var vp = 0
            for (gz in 0..res) {
                val z = -map.worldExtent + gz * step
                for (gx in 0..res) {
                    val x = -map.worldExtent + gx * step
                    val y = map.sampleHeight(x, z)
                    val hL = map.sampleHeight(x - eps, z)
                    val hR = map.sampleHeight(x + eps, z)
                    val hD = map.sampleHeight(x, z - eps)
                    val hU = map.sampleHeight(x, z + eps)
                    val n = Vec3(hL - hR, 2f * eps, hD - hU).normalized()
                    val c = map.sampleColor(x, z)

                    verts[vp++] = x; verts[vp++] = y; verts[vp++] = z
                    verts[vp++] = n.x; verts[vp++] = n.y; verts[vp++] = n.z
                    verts[vp++] = c.x; verts[vp++] = c.y; verts[vp++] = c.z
                    verts[vp++] = gx.toFloat() / res; verts[vp++] = gz.toFloat() / res
                }
            }

            val rowStride = res + 1
            var ip = 0
            for (gz in 0 until res) {
                for (gx in 0 until res) {
                    val i0 = (gz * rowStride + gx).toShort()
                    val i1 = (i0 + 1).toShort()
                    val i2 = ((gz + 1) * rowStride + gx).toShort()
                    val i3 = (i2 + 1).toShort()
                    indices[ip++] = i0; indices[ip++] = i2; indices[ip++] = i1
                    indices[ip++] = i1; indices[ip++] = i2; indices[ip++] = i3
                }
            }
            return Mesh(verts, indices)
        }
    }
}
