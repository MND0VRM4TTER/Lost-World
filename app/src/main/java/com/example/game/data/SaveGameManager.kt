package com.example.game.data

import android.content.Context
import com.example.game.math.Vec3
import com.example.game.physics.DinoMood
import com.example.game.physics.PhysicsWorld
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SaveSlotSummary(
    val slotIndex: Int, // 0 = Autosave, 1..4 = Manual slots
    val exists: Boolean,
    val title: String = "EMPTY SLOT",
    val sectorCode: String = "",
    val hp: Float = 0f,
    val logsFound: Int = 0,
    val timestampText: String = ""
)

enum class GraphicsQuality(val label: String, val terrainGrid: Int, val maxDrawDist: Float) {
    LOW("LOW (Compatible)", 88, 300f),
    MEDIUM("MEDIUM (Balanced)", 128, 420f),
    HIGH("HIGH (Ultra LOD)", 160, 560f)
}

enum class ResolutionScale(val label: String, val factor: Float) {
    SCALE_65("65% (Fast)", 0.65f),
    SCALE_85("85% (Sharp)", 0.85f),
    SCALE_100("100% (Native)", 1.0f)
}

enum class TargetFpsMode(val label: String, val targetHz: Int) {
    FPS_30("30 FPS (Battery)", 30),
    FPS_60("60 FPS (Smooth)", 60),
    FPS_MAX("MAX / 120Hz", 120)
}

enum class FrameGenMode(val label: String, val simStepHz: Float) {
    OFF("OFF (Direct 1:1)", 60f),
    INTERPOLATED_2X("2X MOTION INTERP", 30f),
    ADAPTIVE_SMOOTH("ADAPTIVE SUB-FRAME", 40f),
    ULTRA_3X("3X BUDGET BOOST", 20f)
}

data class GameSettings(
    val lookSensitivity: Float = 1.0f,
    val invertY: Boolean = false,
    val musicEnabled: Boolean = true,
    val ambienceEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val voiceEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val showSubtitles: Boolean = true,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val resolutionScale: ResolutionScale = ResolutionScale.SCALE_85,
    val particlesAndFlash: Boolean = true,
    val fogDistanceFactor: Float = 1.0f, // 0.7 = dense, 1.0 = normal, 1.3 = clear
    val targetFps: TargetFpsMode = TargetFpsMode.FPS_60,
    val frameGenMode: FrameGenMode = FrameGenMode.INTERPOLATED_2X,
    val showFpsCounter: Boolean = true,
    val autoHideControls: Boolean = true
)

class SaveGameManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("isla_perdita_prefs", Context.MODE_PRIVATE)
    private val saveDir = File(appContext.filesDir, "saves").apply { mkdirs() }

    fun getUnlockedMaxLevel(): Int = prefs.getInt("unlocked_level_idx", 0).coerceIn(0, 7)

    fun unlockLevel(levelIndex: Int) {
        val current = getUnlockedMaxLevel()
        if (levelIndex > current) {
            prefs.edit().putInt("unlocked_level_idx", levelIndex.coerceIn(0, 7)).apply()
        }
    }

    fun loadSettings(): GameSettings {
        val gq = runCatching {
            GraphicsQuality.valueOf(prefs.getString("gfx_quality", GraphicsQuality.MEDIUM.name)!!)
        }.getOrDefault(GraphicsQuality.MEDIUM)
        val rs = runCatching {
            ResolutionScale.valueOf(prefs.getString("res_scale", ResolutionScale.SCALE_85.name)!!)
        }.getOrDefault(ResolutionScale.SCALE_85)
        val fps = runCatching {
            TargetFpsMode.valueOf(prefs.getString("target_fps", TargetFpsMode.FPS_60.name)!!)
        }.getOrDefault(TargetFpsMode.FPS_60)
        val fg = runCatching {
            FrameGenMode.valueOf(prefs.getString("frame_gen", FrameGenMode.INTERPOLATED_2X.name)!!)
        }.getOrDefault(FrameGenMode.INTERPOLATED_2X)

        return GameSettings(
            lookSensitivity = prefs.getFloat("look_sens", 1.0f),
            invertY = prefs.getBoolean("invert_y", false),
            musicEnabled = prefs.getBoolean("music", true),
            ambienceEnabled = prefs.getBoolean("ambience", true),
            sfxEnabled = prefs.getBoolean("sfx", true),
            voiceEnabled = prefs.getBoolean("voice", true),
            hapticsEnabled = prefs.getBoolean("haptics", true),
            showSubtitles = prefs.getBoolean("subtitles", true),
            graphicsQuality = gq,
            resolutionScale = rs,
            particlesAndFlash = prefs.getBoolean("particles_flash", true),
            fogDistanceFactor = prefs.getFloat("fog_dist", 1.0f),
            targetFps = fps,
            frameGenMode = fg,
            showFpsCounter = prefs.getBoolean("show_fps", true),
            autoHideControls = prefs.getBoolean("auto_hide_controls", true)
        )
    }

    fun saveSettings(s: GameSettings) {
        prefs.edit()
            .putFloat("look_sens", s.lookSensitivity)
            .putBoolean("invert_y", s.invertY)
            .putBoolean("music", s.musicEnabled)
            .putBoolean("ambience", s.ambienceEnabled)
            .putBoolean("sfx", s.sfxEnabled)
            .putBoolean("voice", s.voiceEnabled)
            .putBoolean("haptics", s.hapticsEnabled)
            .putBoolean("subtitles", s.showSubtitles)
            .putString("gfx_quality", s.graphicsQuality.name)
            .putString("res_scale", s.resolutionScale.name)
            .putBoolean("particles_flash", s.particlesAndFlash)
            .putFloat("fog_dist", s.fogDistanceFactor)
            .putString("target_fps", s.targetFps.name)
            .putString("frame_gen", s.frameGenMode.name)
            .putBoolean("show_fps", s.showFpsCounter)
            .putBoolean("auto_hide_controls", s.autoHideControls)
            .apply()
    }

    private fun slotFile(slotIndex: Int): File =
        File(saveDir, if (slotIndex == 0) "autosave.json" else "slot_$slotIndex.json")

    fun listSaveSlots(): List<SaveSlotSummary> {
        val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.US)
        return (0..4).map { idx ->
            val f = slotFile(idx)
            if (!f.exists()) {
                SaveSlotSummary(slotIndex = idx, exists = false)
            } else {
                try {
                    val json = JSONObject(f.readText())
                    val ts = json.optLong("timestamp", f.lastModified())
                    SaveSlotSummary(
                        slotIndex = idx,
                        exists = true,
                        title = json.optString("levelTitle", "THE BEACHHEAD"),
                        sectorCode = json.optString("levelCode", "SECTOR 01"),
                        hp = json.optDouble("hp", 100.0).toFloat(),
                        logsFound = json.optJSONArray("logs")?.length() ?: 0,
                        timestampText = fmt.format(Date(ts))
                    )
                } catch (_: Throwable) {
                    SaveSlotSummary(slotIndex = idx, exists = false)
                }
            }
        }
    }

    fun saveWorldToSlot(slotIndex: Int, world: PhysicsWorld): Boolean {
        return try {
            val root = JSONObject()
            root.put("timestamp", System.currentTimeMillis())
            root.put("levelIndex", world.currentLevelIndex)
            root.put("levelCode", world.currentLevel.code)
            root.put("levelTitle", world.currentLevel.title)
            root.put("hp", world.player.hp.toDouble())
            root.put("stamina", world.player.stamina.toDouble())
            root.put("px", world.player.pos.x.toDouble())
            root.put("py", world.player.pos.y.toDouble())
            root.put("pz", world.player.pos.z.toDouble())
            root.put("yaw", world.player.yaw.toDouble())
            root.put("pitch", world.player.pitch.toDouble())
            root.put("crouch", world.player.isCrouching)
            root.put("heldId", world.arm.heldObjectId ?: -1)
            root.put("stowedId", world.player.stowedObjId ?: -1)
            root.put("carriedPropId", world.player.carriedPropId ?: -1)
            root.put("hasBlueCard", world.player.hasBlueCard)
            root.put("hasRedCard", world.player.hasRedCard)
            root.put("medkits", world.player.medkits)
            root.put("dinosNeutralized", world.dinosNeutralized)
            root.put("objective", world.objectiveText)

            val logsArr = JSONArray()
            world.discoveredLogs.forEach { logsArr.put(it) }
            root.put("logs", logsArr)

            val objArr = JSONArray()
            for (o in world.objects) {
                val jo = JSONObject()
                jo.put("id", o.id)
                jo.put("x", o.pos.x.toDouble())
                jo.put("y", o.pos.y.toDouble())
                jo.put("z", o.pos.z.toDouble())
                jo.put("yaw", o.yaw.toDouble())
                jo.put("pitch", o.pitch.toDouble())
                jo.put("roll", o.roll.toDouble())
                jo.put("ammo", o.ammo)
                jo.put("reserveAmmo", o.reserveAmmo)
                jo.put("held", o.isHeld)
                jo.put("stowed", o.isStowed)
                jo.put("exploded", o.exploded)
                jo.put("used", o.used)
                objArr.put(jo)
            }
            root.put("objects", objArr)

            val colArr = JSONArray()
            for (c in world.colliders) {
                if (c.unlocked || !c.isActive) {
                    val jc = JSONObject()
                    jc.put("id", c.id)
                    jc.put("unlocked", c.unlocked)
                    jc.put("active", c.isActive)
                    jc.put("open", c.openProgress.toDouble())
                    colArr.put(jc)
                }
            }
            root.put("colliders", colArr)

            val dinoArr = JSONArray()
            for (d in world.dinosaurs) {
                val jd = JSONObject()
                jd.put("id", d.id)
                jd.put("x", d.pos.x.toDouble())
                jd.put("y", d.pos.y.toDouble())
                jd.put("z", d.pos.z.toDouble())
                jd.put("yaw", d.yaw.toDouble())
                jd.put("hp", d.hp.toDouble())
                jd.put("mood", d.mood.name)
                dinoArr.put(jd)
            }
            root.put("dinosaurs", dinoArr)

            slotFile(slotIndex).writeText(root.toString())
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun loadWorldFromSlot(slotIndex: Int, world: PhysicsWorld): Boolean {
        val f = slotFile(slotIndex)
        if (!f.exists()) return false
        return try {
            val root = JSONObject(f.readText())
            val levelIndex = root.getInt("levelIndex")
            world.loadLevel(levelIndex, resetCampaign = false, preserveGear = false)

            world.player.hp = root.optDouble("hp", 100.0).toFloat()
            world.player.stamina = root.optDouble("stamina", 100.0).toFloat()
            world.player.pos = Vec3(
                root.getDouble("px").toFloat(),
                root.getDouble("py").toFloat(),
                root.getDouble("pz").toFloat()
            )
            world.player.yaw = root.optDouble("yaw", 0.0).toFloat()
            world.player.pitch = root.optDouble("pitch", 0.0).toFloat()
            world.player.isCrouching = root.optBoolean("crouch", false)
            world.player.hasBlueCard = root.optBoolean("hasBlueCard", false)
            world.player.hasRedCard = root.optBoolean("hasRedCard", false)
            world.player.medkits = root.optInt("medkits", 1)
            world.dinosNeutralized = root.optInt("dinosNeutralized", 0)
            world.objectiveText = root.optString("objective", world.objectiveText)

            val heldId = root.optInt("heldId", -1)
            val stowedId = root.optInt("stowedId", -1)
            val carriedPropId = root.optInt("carriedPropId", -1)
            world.arm.heldObjectId = if (heldId > 0) heldId else null
            world.player.stowedObjId = if (stowedId > 0) stowedId else null
            world.player.carriedPropId = if (carriedPropId > 0) carriedPropId else null

            world.discoveredLogs.clear()
            root.optJSONArray("logs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    world.discoveredLogs.add(arr.getInt(i))
                }
            }

            root.optJSONArray("objects")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val jo = arr.getJSONObject(i)
                    val id = jo.getInt("id")
                    world.objects.find { it.id == id }?.let { o ->
                        o.pos = Vec3(jo.getDouble("x").toFloat(), jo.getDouble("y").toFloat(), jo.getDouble("z").toFloat())
                        o.yaw = jo.optDouble("yaw", o.yaw.toDouble()).toFloat()
                        o.pitch = jo.optDouble("pitch", o.pitch.toDouble()).toFloat()
                        o.roll = jo.optDouble("roll", o.roll.toDouble()).toFloat()
                        o.ammo = jo.optInt("ammo", o.ammo)
                        o.reserveAmmo = jo.optInt("reserveAmmo", o.reserveAmmo)
                        o.isHeld = jo.optBoolean("held", false)
                        o.isStowed = jo.optBoolean("stowed", false)
                        o.exploded = jo.optBoolean("exploded", false)
                        o.used = jo.optBoolean("used", false)
                    }
                }
            }

            root.optJSONArray("colliders")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val jc = arr.getJSONObject(i)
                    val id = jc.getInt("id")
                    world.colliders.find { it.id == id }?.let { c ->
                        c.unlocked = jc.optBoolean("unlocked", false)
                        c.isActive = jc.optBoolean("active", true)
                        c.openProgress = jc.optDouble("open", 0.0).toFloat()
                        if (c.unlocked) {
                            c.pos = c.basePos + Vec3(c.openProgress * 7.8f, 0f, 0f)
                        }
                    }
                }
            }

            root.optJSONArray("dinosaurs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val jd = arr.getJSONObject(i)
                    val id = jd.getInt("id")
                    world.dinosaurs.find { it.id == id }?.let { d ->
                        d.pos = Vec3(jd.getDouble("x").toFloat(), jd.getDouble("y").toFloat(), jd.getDouble("z").toFloat())
                        d.yaw = jd.optDouble("yaw", 0.0).toFloat()
                        d.hp = jd.optDouble("hp", d.maxHp.toDouble()).toFloat()
                        d.mood = runCatching { DinoMood.valueOf(jd.optString("mood", "CURIOUS")) }.getOrDefault(DinoMood.CURIOUS)
                    }
                }
            }

            world.lastSubtitledSpeech = "Marcus: Expedition log restored."
            world.subtitleTimer = 2.8f
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun deleteSlot(slotIndex: Int) {
        slotFile(slotIndex).delete()
    }
}
