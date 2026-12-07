package com.example.game.data

import android.content.Context
import android.content.res.AssetManager
import com.example.game.math.Vec3
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap

class BakedTerrainMap(
    val gridX: Int,
    val gridZ: Int,
    val worldExtent: Float,
    private val heights: FloatArray,
    private val colorsR: FloatArray,
    private val colorsG: FloatArray,
    private val colorsB: FloatArray
) {
    private val stride = gridX + 1
    private val step = (worldExtent * 2f) / gridX

    fun gridSampleHeight(gx: Int, gz: Int): Float {
        val cx = gx.coerceIn(0, gridX)
        val cz = gz.coerceIn(0, gridZ)
        return heights[cz * stride + cx]
    }

    fun gridSampleColor(gx: Int, gz: Int): Vec3 {
        val cx = gx.coerceIn(0, gridX)
        val cz = gz.coerceIn(0, gridZ)
        val idx = cz * stride + cx
        return Vec3(colorsR[idx], colorsG[idx], colorsB[idx])
    }

    fun sampleHeight(x: Float, z: Float): Float {
        val fx = ((x + worldExtent) / step).coerceIn(0f, gridX.toFloat())
        val fz = ((z + worldExtent) / step).coerceIn(0f, gridZ.toFloat())
        val x0 = fx.toInt().coerceIn(0, gridX - 1)
        val z0 = fz.toInt().coerceIn(0, gridZ - 1)
        val tx = fx - x0
        val tz = fz - z0

        val h00 = heights[z0 * stride + x0]
        val h10 = heights[z0 * stride + x0 + 1]
        val h01 = heights[(z0 + 1) * stride + x0]
        val h11 = heights[(z0 + 1) * stride + x0 + 1]
        val h0 = h00 + (h10 - h00) * tx
        val h1 = h01 + (h11 - h01) * tx
        return h0 + (h1 - h0) * tz
    }

    fun sampleColor(x: Float, z: Float): Vec3 {
        val fx = ((x + worldExtent) / step).coerceIn(0f, gridX.toFloat())
        val fz = ((z + worldExtent) / step).coerceIn(0f, gridZ.toFloat())
        val x0 = fx.toInt().coerceIn(0, gridX - 1)
        val z0 = fz.toInt().coerceIn(0, gridZ - 1)
        val tx = fx - x0
        val tz = fz - z0

        fun bilerp(arr: FloatArray): Float {
            val v00 = arr[z0 * stride + x0]
            val v10 = arr[z0 * stride + x0 + 1]
            val v01 = arr[(z0 + 1) * stride + x0]
            val v11 = arr[(z0 + 1) * stride + x0 + 1]
            val v0 = v00 + (v10 - v00) * tx
            val v1 = v01 + (v11 - v01) * tx
            return v0 + (v1 - v0) * tz
        }
        return Vec3(bilerp(colorsR), bilerp(colorsG), bilerp(colorsB))
    }
}

class BakedMeshData(
    val vertices: FloatArray,
    val indices: ShortArray
)

object BakedAssetStore {
    @Volatile
    private var assetManager: AssetManager? = null

    private val mapCache = ConcurrentHashMap<Int, BakedTerrainMap>()
    private val meshCache = ConcurrentHashMap<String, BakedMeshData>()

    fun init(context: Context) {
        assetManager = context.applicationContext.assets
    }

    private fun openAssetStream(relativePath: String): InputStream {
        assetManager?.let { am ->
            runCatching { return BufferedInputStream(am.open(relativePath)) }
        }
        val candidates = listOf(
            File("src/main/assets/$relativePath"),
            File("app/src/main/assets/$relativePath"),
            File("/app/src/main/assets/$relativePath")
        )
        for (f in candidates) {
            if (f.exists()) {
                return BufferedInputStream(FileInputStream(f))
            }
        }
        throw IllegalStateException("Missing baked static asset: $relativePath")
    }

    fun loadMap(levelIndex: Int): BakedTerrainMap {
        val idx = levelIndex.coerceIn(0, 7)
        mapCache[idx]?.let { return it }

        val bytes = openAssetStream("maps/sector_$idx.map").use { it.readBytes() }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        require(magic == 0x4D415031) { "Invalid baked map magic: $magic for sector_$idx.map" }
        val gridX = buf.int
        val gridZ = buf.int
        val extent = buf.float
        val count = (gridX + 1) * (gridZ + 1)
        val heights = FloatArray(count)
        val r = FloatArray(count)
        val g = FloatArray(count)
        val b = FloatArray(count)
        for (i in 0 until count) {
            heights[i] = buf.float
            r[i] = buf.float
            g[i] = buf.float
            b[i] = buf.float
        }
        return BakedTerrainMap(gridX, gridZ, extent, heights, r, g, b).also {
            mapCache[idx] = it
        }
    }

    fun loadMeshData(meshName: String): BakedMeshData {
        meshCache[meshName]?.let { return it }
        val bytes = openAssetStream("meshes/$meshName.msh").use { it.readBytes() }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        require(magic == 0x4D534831) { "Invalid baked mesh magic: $magic for $meshName.msh" }
        val floatCount = buf.int
        val verts = FloatArray(floatCount)
        for (i in 0 until floatCount) {
            verts[i] = buf.float
        }
        val indexCount = buf.int
        val indices = ShortArray(indexCount)
        for (i in 0 until indexCount) {
            indices[i] = buf.short
        }
        return BakedMeshData(verts, indices).also {
            meshCache[meshName] = it
        }
    }
}
