package com.example.game.physics

import com.example.game.data.BakedAssetStore
import com.example.game.math.Vec3

data class LevelAtmosphere(
    val fogColor: Vec3,
    val fogDensity: Float,
    val sunDir: Vec3,
    val groundTint: Vec3,
    val showOcean: Boolean
)

data class LevelObjectSpawn(
    val kind: ObjectKind,
    val x: Float,
    val z: Float,
    val hx: Float,
    val hy: Float,
    val hz: Float,
    val ammo: Int = 0,
    val maxAmmo: Int = 0,
    val damage: Float = 0f,
    val recoil: Float = 0f,
    val droop: Float = 0f,
    val yExtra: Float = 0.05f,
    val logId: Int = -1
)

data class LevelColliderSpawn(
    val kind: ColliderKind,
    val x: Float,
    val z: Float,
    val hx: Float,
    val hy: Float,
    val hz: Float,
    val color: Vec3,
    val yOffset: Float = 0f,
    val unlocked: Boolean = false
)

data class LevelDinoSpawn(
    val species: DinoSpecies,
    val x: Float,
    val z: Float,
    val yaw: Float = 0f
)

enum class TerrainArchetype {
    BEACH_COAST,
    JUNGLE_ROAD,
    DAM_RAVINE,
    TOWN_VALLEY,
    LAB_COMPOUND,
    MOUNTAIN_ASCENT,
    SUMMIT_RIDGE,
    HELIPAD_FINALE
}

data class LevelSpec(
    val index: Int, // 0..7
    val code: String,
    val title: String,
    val subtitle: String,
    val archetype: TerrainArchetype,
    val startPos: Vec3,
    val startYaw: Float,
    val exitPos: Vec3,
    val exitRadius: Float,
    val requiresGateUnlock: Boolean,
    val requiresEvacBeacon: Boolean,
    val initialObjective: String,
    val introSpeech: String,
    val atmosphere: LevelAtmosphere,
    val colliders: List<LevelColliderSpawn>,
    val objects: List<LevelObjectSpawn>,
    val dinosaurs: List<LevelDinoSpawn>,
    val logTexts: Map<Int, String>
)

object LevelCatalog {
    val levels: List<LevelSpec> by lazy {
        listOf(
            buildLevel1Beachhead(),
            buildLevel2JungleRoad(),
            buildLevel3IndustrialRavine(),
            buildLevel4SectorValley(),
            buildLevel5BioCoreLabs(),
            buildLevel6TheAscent(),
            buildLevel7MountPerdita(),
            buildLevel8SummitHelipad()
        )
    }

    fun getLevel(index: Int): LevelSpec = levels[index.coerceIn(0, levels.lastIndex)]

    fun heightAt(archetype: TerrainArchetype, x: Float, z: Float): Float =
        BakedAssetStore.loadMap(archetype.ordinal).sampleHeight(x, z)

    fun colorAt(archetype: TerrainArchetype, x: Float, y: Float, z: Float): Vec3 =
        BakedAssetStore.loadMap(archetype.ordinal).sampleColor(x, z)

    private fun staticTrees(coords: List<Pair<Float, Float>>): List<LevelColliderSpawn> =
        coords.map { (tx, tz) ->
            LevelColliderSpawn(ColliderKind.TREE_TRUNK, tx, tz, 0.42f, 2.7f, 0.42f, Vec3(0.38f, 0.27f, 0.17f))
        }

    private fun buildLevel1Beachhead(): LevelSpec {
        val wall = Vec3(0.45f, 0.46f, 0.42f)
        val concrete = Vec3(0.54f, 0.54f, 0.50f)
        val rust = Vec3(0.48f, 0.29f, 0.20f)
        val fuselage = Vec3(0.76f, 0.78f, 0.76f)
        val wing = Vec3(0.66f, 0.68f, 0.68f)

        val cols = mutableListOf(
            // Sector 01 Beachhead: Crashed Charter Fuselage & Wings resting along the sandy cove
            LevelColliderSpawn(ColliderKind.PLANE_WRECK, -18f, 130f, 1.55f, 1.25f, 5.2f, fuselage),
            LevelColliderSpawn(ColliderKind.PLANE_WING, -23.5f, 129f, 3.6f, 0.22f, 1.2f, wing, yOffset = 0.6f),
            LevelColliderSpawn(ColliderKind.PLANE_WING, -12.5f, 131.5f, 2.8f, 0.20f, 1.0f, wing, yOffset = 0.2f),

            // Iconic Broken Concrete Monorail Pylons marching inland toward the Perimeter Gate
            LevelColliderSpawn(ColliderKind.BUNKER, 24f, 108f, 1.4f, 4.6f, 1.4f, concrete),
            LevelColliderSpawn(ColliderKind.BUNKER, 18f, 68f, 1.4f, 4.8f, 1.4f, concrete),
            LevelColliderSpawn(ColliderKind.BUNKER, 12f, 24f, 1.4f, 5.0f, 1.4f, concrete),

            // Coastal Ridge Boulders hiding inland valley from the beach crash cove
            LevelColliderSpawn(ColliderKind.BOULDER, -16f, 58f, 3.2f, 2.2f, 2.6f, wall),
            LevelColliderSpawn(ColliderKind.BOULDER, 26f, 54f, 3.4f, 2.3f, 2.8f, wall),

            // Inland Gatehouse near z = -34 holding Blue Card & Override Switch behind chain padlock
            LevelColliderSpawn(ColliderKind.BUNKER, 24f, -38f, 2.8f, 1.5f, 0.40f, wall),
            LevelColliderSpawn(ColliderKind.BUNKER, 26.8f, -34.5f, 0.40f, 1.5f, 3.2f, wall),
            LevelColliderSpawn(ColliderKind.BUNKER, 24f, -31f, 2.8f, 1.5f, 0.40f, wall),
            LevelColliderSpawn(ColliderKind.DESTRUCTIBLE_LOCK, 21.2f, -34.5f, 0.42f, 0.62f, 1.5f, rust, yOffset = 0.45f),
            LevelColliderSpawn(ColliderKind.GATE_SWITCH, 25.6f, -35.8f, 0.34f, 0.48f, 0.34f, Vec3(0.85f, 0.28f, 0.20f), yOffset = 0.78f),

            // Perimeter Security Wall & Sliding Monorail Gate at z = -105 (480m x 480m full sector scale)
            LevelColliderSpawn(ColliderKind.WALL, -20f, -105f, 14f, 1.8f, 0.75f, wall),
            LevelColliderSpawn(ColliderKind.WALL, 20f, -105f, 14f, 1.8f, 0.75f, wall),
            // Climbable collapsed west wall section (stack crates & bridge plank!)
            LevelColliderSpawn(ColliderKind.WALL, -38f, -105f, 4.0f, 1.05f, 0.75f, wall),
            LevelColliderSpawn(ColliderKind.GATE_DOOR, 0f, -105f, 5.8f, 1.75f, 0.40f, rust),
            LevelColliderSpawn(ColliderKind.KEYPAD_BLUE, 6.8f, -103.8f, 0.38f, 0.60f, 0.32f, Vec3(0.18f, 0.45f, 0.85f), yOffset = 0.6f),

            // North Sector Exit Portal leading into Jungle Road
            LevelColliderSpawn(ColliderKind.SECTOR_EXIT, 0f, -182f, 4.5f, 2.6f, 1.4f, Vec3(0.24f, 0.78f, 0.45f))
        )
        cols.addAll(
            staticTrees(
                listOf(
                    -36f to 132f, 34f to 134f, -44f to 96f, 42f to 92f, -34f to 74f, 40f to 68f,
                    -48f to 36f, 46f to 32f, -32f to 10f, 36f to 6f, -42f to -24f, 44f to -22f,
                    -28f to -58f, 34f to -64f, -48f to -82f, 48f to -86f, -34f to -134f, 34f to -138f,
                    -22f to -162f, 24f to -160f, -64f to 44f, 64f to 40f, -66f to -48f, 66f to -50f
                )
            )
        )

        return LevelSpec(
            index = 0,
            code = "SECTOR 01",
            title = "THE BEACHHEAD",
            subtitle = "Charter Beach Crash -> Monorail Perimeter Gate",
            archetype = TerrainArchetype.BEACH_COAST,
            startPos = Vec3(8f, 1.2f, 152f),
            startYaw = 0.26f,
            exitPos = Vec3(0f, 11.4f, -182f),
            exitRadius = 6.5f,
            requiresGateUnlock = false,
            requiresEvacBeacon = false,
            initialObjective = "Salvage weapons from the beach wreckage, cross the coastal ridge, and breach the Monorail Perimeter Gate.",
            introSpeech = "Marcus: That charter flight broke right over the bay... Nobody else walked out of the surf.",
            atmosphere = LevelAtmosphere(
                fogColor = Vec3(0.62f, 0.82f, 0.94f),
                fogDensity = 0.0042f,
                sunDir = Vec3(0.55f, 0.78f, 0.30f),
                groundTint = Vec3(1f, 1f, 1f),
                showOcean = true
            ),
            colliders = cols,
            objects = listOf(
                LevelObjectSpawn(ObjectKind.AUDIO_LOG, 4.5f, 146f, 0.16f, 0.07f, 0.12f, logId = 0),
                LevelObjectSpawn(ObjectKind.MELEE_PIPE, 10.5f, 147f, 0.06f, 0.06f, 0.42f, damage = 28f, droop = 0.22f),
                LevelObjectSpawn(ObjectKind.PISTOL, -13.5f, 134f, 0.06f, 0.10f, 0.18f, ammo = 8, maxAmmo = 8, damage = 34f, recoil = 0.40f, droop = 0.12f),
                LevelObjectSpawn(ObjectKind.MED_INJECTOR, -14.8f, 136f, 0.08f, 0.14f, 0.08f),
                LevelObjectSpawn(ObjectKind.CRATE, -10.5f, 136f, 0.50f, 0.50f, 0.50f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, -6f, 84f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.KEYCARD_BLUE, 23.8f, -34.2f, 0.14f, 0.03f, 0.10f),
                LevelObjectSpawn(ObjectKind.PISTOL, 22.8f, -33.2f, 0.06f, 0.10f, 0.18f, ammo = 8, maxAmmo = 8, damage = 34f, recoil = 0.40f, droop = 0.12f),
                LevelObjectSpawn(ObjectKind.SHOTGUN, 24.4f, -35.2f, 0.07f, 0.11f, 0.46f, ammo = 6, maxAmmo = 6, damage = 78f, recoil = 0.82f, droop = 0.46f),
                // Stackable crates + plank by the broken west perimeter section
                LevelObjectSpawn(ObjectKind.CRATE, -36.5f, -99f, 0.52f, 0.52f, 0.52f),
                LevelObjectSpawn(ObjectKind.CRATE, -39.0f, -98f, 0.52f, 0.52f, 0.52f),
                LevelObjectSpawn(ObjectKind.WOOD_PLANK, -34.2f, -98.5f, 0.44f, 0.09f, 1.65f, damage = 22f, droop = 0.38f),
                LevelObjectSpawn(ObjectKind.AUDIO_LOG, 2.0f, -138f, 0.16f, 0.07f, 0.12f, logId = 1)
            ),
            dinosaurs = listOf(
                // Kept inland behind the z = 56 coastal ridge so beach shoreline starts peaceful
                LevelDinoSpawn(DinoSpecies.RAPTOR, -10f, 16f, 0.3f),
                LevelDinoSpawn(DinoSpecies.STEGOSAURUS, -18f, -18f, 0.9f),
                LevelDinoSpawn(DinoSpecies.HERBIVORE, 30f, -48f, -1.3f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 8f, -78f, -0.5f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, -8f, -146f, 0.4f)
            ),
            logTexts = mapOf(
                0 to "Dr. Arthur Vance [Tape 01]: 'Site Zero was our factory floor... five miles off Costa Rica, hidden behind storm clouds and dead reefs.'",
                1 to "Dr. Arthur Vance [Tape 02]: 'Past the beach monorail runs the service highway. Our security teams learned too late what hunted the asphalt.'"
            )
        )
    }

    private fun buildLevel2JungleRoad(): LevelSpec {
        val wall = Vec3(0.42f, 0.43f, 0.40f)
        val rust = Vec3(0.55f, 0.36f, 0.18f)
        val cols = mutableListOf(
            // Overturned Caterpillar Excavator along Jungle Road
            LevelColliderSpawn(ColliderKind.BUNKER, -6.5f, 92f, 2.2f, 1.35f, 3.2f, Vec3(0.72f, 0.54f, 0.16f)),
            LevelColliderSpawn(ColliderKind.BOULDER, 16f, 114f, 2.4f, 1.6f, 2.0f, Vec3(0.38f, 0.39f, 0.36f)),
            LevelColliderSpawn(ColliderKind.BOULDER, -18f, 22f, 2.6f, 1.7f, 2.2f, Vec3(0.38f, 0.39f, 0.36f)),

            // Padlocked Jungle Shack holding Shotgun & Blue Keycard
            LevelColliderSpawn(ColliderKind.BUNKER, 24f, -14f, 2.6f, 1.5f, 0.40f, wall),
            LevelColliderSpawn(ColliderKind.BUNKER, 26.6f, -10.5f, 0.40f, 1.5f, 3.2f, wall),
            LevelColliderSpawn(ColliderKind.BUNKER, 24f, -7f, 2.6f, 1.5f, 0.40f, wall),
            LevelColliderSpawn(ColliderKind.DESTRUCTIBLE_LOCK, 21.4f, -10.5f, 0.42f, 0.65f, 1.5f, rust, yOffset = 0.48f),

            // Checkpoint Wall & Gate at z = -105 (Blue Card Keypad OR Weighted Pressure Plate)
            LevelColliderSpawn(ColliderKind.WALL, -20f, -105f, 14f, 1.8f, 0.75f, wall),
            LevelColliderSpawn(ColliderKind.WALL, 20f, -105f, 14f, 1.8f, 0.75f, wall),
            LevelColliderSpawn(ColliderKind.GATE_DOOR, 0f, -105f, 5.8f, 1.75f, 0.40f, rust),
            LevelColliderSpawn(ColliderKind.KEYPAD_BLUE, -6.8f, -103.8f, 0.38f, 0.60f, 0.32f, Vec3(0.18f, 0.45f, 0.85f), yOffset = 0.6f),
            LevelColliderSpawn(ColliderKind.PRESSURE_PLATE, 9.5f, -99f, 1.05f, 0.16f, 1.05f, Vec3(0.76f, 0.55f, 0.18f)),

            LevelColliderSpawn(ColliderKind.SECTOR_EXIT, 0f, -182f, 4.5f, 2.6f, 1.4f, Vec3(0.24f, 0.78f, 0.45f))
        )
        cols.addAll(
            staticTrees(
                listOf(
                    -32f to 156f, 32f to 152f, -38f to 122f, 36f to 118f, -30f to 80f, 34f to 74f,
                    -40f to 42f, 40f to 36f, -34f to 4f, 42f to -28f, -38f to -48f, 38f to -64f,
                    -44f to -86f, 44f to -88f, -32f to -138f, 32f to -142f, -58f to 24f, 58f to 18f
                )
            )
        )

        return LevelSpec(
            index = 1,
            code = "SECTOR 02",
            title = "JUNGLE ROAD",
            subtitle = "Service Highway -> Geothermal Checkpoint",
            archetype = TerrainArchetype.JUNGLE_ROAD,
            startPos = Vec3(0f, 3.0f, 182f),
            startYaw = 0f,
            exitPos = Vec3(0f, 16.0f, -182f),
            exitRadius = 6.5f,
            requiresGateUnlock = true,
            requiresEvacBeacon = false,
            initialObjective = "Follow the overgrown highway, smash the Supply Shack padlock for the Blue Card, and unlock the Checkpoint Gate.",
            introSpeech = "Marcus: Whole road's choked in vines and washouts... Sounds like something big is pacing the trees.",
            atmosphere = LevelAtmosphere(
                fogColor = Vec3(0.58f, 0.78f, 0.88f),
                fogDensity = 0.0046f,
                sunDir = Vec3(0.42f, 0.85f, 0.25f),
                groundTint = Vec3(0.98f, 1.0f, 0.95f),
                showOcean = false
            ),
            colliders = cols,
            objects = listOf(
                LevelObjectSpawn(ObjectKind.SHOTGUN, -2.8f, 162f, 0.07f, 0.11f, 0.46f, ammo = 6, maxAmmo = 6, damage = 78f, recoil = 0.82f, droop = 0.46f),
                LevelObjectSpawn(ObjectKind.WOOD_PLANK, 2.2f, 60f, 0.44f, 0.09f, 1.65f, damage = 22f, droop = 0.38f),
                LevelObjectSpawn(ObjectKind.CRATE, -1.8f, 61f, 0.52f, 0.52f, 0.52f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, 3.5f, 94f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.KEYCARD_BLUE, 23.6f, -10.5f, 0.14f, 0.03f, 0.10f),
                LevelObjectSpawn(ObjectKind.MED_INJECTOR, 24.4f, -11.8f, 0.08f, 0.14f, 0.08f),
                LevelObjectSpawn(ObjectKind.CRATE, 28.5f, -10.5f, 0.52f, 0.52f, 0.52f),
                LevelObjectSpawn(ObjectKind.CRATE, 8.8f, -92f, 0.52f, 0.52f, 0.52f),
                LevelObjectSpawn(ObjectKind.AUDIO_LOG, 4.5f, 18f, 0.16f, 0.07f, 0.12f, logId = 2),
                LevelObjectSpawn(ObjectKind.PISTOL, 2.5f, -44f, 0.06f, 0.10f, 0.18f, ammo = 8, maxAmmo = 8, damage = 34f, recoil = 0.40f, droop = 0.12f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, -4.0f, -88f, 0.38f, 0.56f, 0.38f)
            ),
            dinosaurs = listOf(
                LevelDinoSpawn(DinoSpecies.STEGOSAURUS, 14f, 114f, -1.2f),
                LevelDinoSpawn(DinoSpecies.TYRANT, -10f, 92f, 1.1f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, -14f, 44f, 0.6f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 14f, -38f, -0.7f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 6f, -142f, 0.1f)
            ),
            logTexts = mapOf(
                2 to "Dr. Arthur Vance [Tape 03]: 'The crews thought heavy machinery would tame Site Zero. When Cyclone Elena struck, every fence went dark.'"
            )
        )
    }

    private fun buildLevel3IndustrialRavine(): LevelSpec {
        val concrete = Vec3(0.46f, 0.47f, 0.44f)
        val rust = Vec3(0.48f, 0.30f, 0.21f)
        val fuselage = Vec3(0.72f, 0.74f, 0.72f)
        val wing = Vec3(0.62f, 0.64f, 0.64f)

        val cols = mutableListOf(
            // Industrial Ravine: Crashed DC-3 Cargo Plane smoking on the south ravine plateau
            LevelColliderSpawn(ColliderKind.PLANE_WRECK, -30f, 115f, 1.75f, 1.40f, 5.8f, fuselage),
            LevelColliderSpawn(ColliderKind.PLANE_WING, -36f, 114f, 4.0f, 0.22f, 1.3f, wing, yOffset = 0.7f),
            LevelColliderSpawn(ColliderKind.PLANE_WING, -24f, 117f, 3.4f, 0.20f, 1.1f, wing, yOffset = 0.25f),

            // Dam Control Bunker before spillway (x = -22, z = 42) holding Power Cell + Blue Card
            LevelColliderSpawn(ColliderKind.BUNKER, -25.5f, 42f, 0.40f, 1.5f, 3.0f, concrete),
            LevelColliderSpawn(ColliderKind.BUNKER, -22f, 39f, 3.2f, 1.5f, 0.40f, concrete),

            // Hydroelectric Dam Buttresses & Spillway Gate across the gorge causeway at z = -12
            LevelColliderSpawn(ColliderKind.WALL, -16f, -12f, 10.5f, 2.2f, 2.4f, concrete),
            LevelColliderSpawn(ColliderKind.WALL, 16f, -12f, 10.5f, 2.2f, 2.4f, concrete),
            LevelColliderSpawn(ColliderKind.GATE_DOOR, 0f, -12f, 5.6f, 1.75f, 0.40f, rust),
            LevelColliderSpawn(ColliderKind.KEYPAD_BLUE, 5.2f, -9.2f, 0.38f, 0.60f, 0.32f, Vec3(0.18f, 0.45f, 0.85f), yOffset = 0.6f),
            LevelColliderSpawn(ColliderKind.POWER_DOCK, 5.2f, -7.2f, 0.48f, 0.55f, 0.48f, Vec3(0.86f, 0.62f, 0.18f)),
            LevelColliderSpawn(ColliderKind.PRESSURE_PLATE, -3.8f, -7.8f, 1.0f, 0.16f, 1.0f, Vec3(0.76f, 0.55f, 0.18f)),

            LevelColliderSpawn(ColliderKind.SECTOR_EXIT, 0f, -182f, 4.5f, 2.6f, 1.4f, Vec3(0.24f, 0.78f, 0.45f))
        )
        cols.addAll(
            staticTrees(
                listOf(
                    -38f to 156f, 38f to 152f, -48f to 92f, 40f to 88f, -44f to 58f, 44f to 54f,
                    -42f to -54f, 42f to -58f, -36f to -110f, 36f to -114f, -34f to -156f, 34f to -154f
                )
            )
        )

        return LevelSpec(
            index = 2,
            code = "SECTOR 03",
            title = "INDUSTRIAL RAVINE",
            subtitle = "Crashed Cargo Plane & Hydroelectric Dam",
            archetype = TerrainArchetype.DAM_RAVINE,
            startPos = Vec3(0f, 7.2f, 180f),
            startYaw = 0f,
            exitPos = Vec3(0f, 12.0f, -182f),
            exitRadius = 6.5f,
            requiresGateUnlock = true,
            requiresEvacBeacon = false,
            initialObjective = "Search the DC-3 wreck & Control Bunker for the Power Cell, energize the Dam Dock (or weight the Plate), and swipe the Blue Card.",
            introSpeech = "Marcus: That cargo plane went straight into the pines... Hydro dam ahead has auxiliary locks engaged.",
            atmosphere = LevelAtmosphere(
                fogColor = Vec3(0.60f, 0.76f, 0.86f),
                fogDensity = 0.0046f,
                sunDir = Vec3(0.60f, 0.72f, 0.20f),
                groundTint = Vec3(0.97f, 0.98f, 0.99f),
                showOcean = false
            ),
            colliders = cols,
            objects = listOf(
                LevelObjectSpawn(ObjectKind.CARBINE, -26f, 114f, 0.07f, 0.12f, 0.42f, ammo = 24, maxAmmo = 24, damage = 26f, recoil = 0.30f, droop = 0.30f),
                LevelObjectSpawn(ObjectKind.POWER_CELL, -22.8f, 43.2f, 0.22f, 0.24f, 0.22f),
                LevelObjectSpawn(ObjectKind.KEYCARD_BLUE, -21.2f, 42.0f, 0.14f, 0.03f, 0.10f),
                LevelObjectSpawn(ObjectKind.MED_INJECTOR, -20.8f, 43.6f, 0.08f, 0.14f, 0.08f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, 1.5f, 16f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.CRATE, -5.5f, 22f, 0.50f, 0.50f, 0.50f),
                LevelObjectSpawn(ObjectKind.SHOTGUN, 4.0f, -44f, 0.07f, 0.11f, 0.46f, ammo = 6, maxAmmo = 6, damage = 78f, recoil = 0.82f, droop = 0.46f),
                LevelObjectSpawn(ObjectKind.AUDIO_LOG, -2.5f, -88f, 0.16f, 0.07f, 0.12f, logId = 3)
            ),
            dinosaurs = listOf(
                LevelDinoSpawn(DinoSpecies.RAPTOR, -12f, 92f, 0.4f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 10f, 48f, -0.5f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 0f, -54f, 0.0f),
                LevelDinoSpawn(DinoSpecies.STEGOSAURUS, -22f, -118f, 1.0f)
            ),
            logTexts = mapOf(
                3 to "Dr. Arthur Vance [Tape 04]: 'Past the geothermal dam sits the worker village of Solaris—built for our geneticists, empty before sunset.'"
            )
        )
    }

    private fun buildLevel4SectorValley(): LevelSpec {
        val stucco = Vec3(0.66f, 0.62f, 0.52f)
        val concrete = Vec3(0.44f, 0.45f, 0.43f)
        val rust = Vec3(0.46f, 0.28f, 0.20f)
        val cols = mutableListOf(
            // BioCore Worker Town Layout inside the flattened basin (z = +110..-105, y = 4.0m)
            LevelColliderSpawn(ColliderKind.BUNKER, -34f, 58f, 4.5f, 2.1f, 4.2f, stucco),
            LevelColliderSpawn(ColliderKind.BUNKER, 34f, 58f, 4.5f, 2.1f, 4.2f, stucco),
            LevelColliderSpawn(ColliderKind.BUNKER, -36f, 14f, 4.2f, 2.1f, 4.2f, stucco),
            LevelColliderSpawn(ColliderKind.BUNKER, 36f, 14f, 4.2f, 2.1f, 4.2f, stucco),

            // Padlocked Armory Bunker on west side of plaza (-32, -36)
            LevelColliderSpawn(ColliderKind.BUNKER, -36f, -36f, 0.45f, 1.8f, 4.4f, concrete),
            LevelColliderSpawn(ColliderKind.BUNKER, -31.5f, -40.4f, 4.5f, 1.8f, 0.45f, concrete),
            LevelColliderSpawn(ColliderKind.BUNKER, -31.5f, -31.6f, 4.5f, 1.8f, 0.45f, concrete),
            LevelColliderSpawn(ColliderKind.DESTRUCTIBLE_LOCK, -27.2f, -36f, 0.45f, 0.72f, 1.7f, rust, yOffset = 0.50f),

            // East Operations Hall & Override Switch
            LevelColliderSpawn(ColliderKind.BUNKER, 32f, -38f, 4.4f, 2.0f, 4.4f, stucco),
            LevelColliderSpawn(ColliderKind.GATE_SWITCH, 26.8f, -38f, 0.34f, 0.50f, 0.34f, Vec3(0.85f, 0.25f, 0.20f), yOffset = 0.78f),

            // North Town Security Wall & Main Gate at z = -105 (Blue Card Keypad OR East Switch OR Weighted Plate)
            LevelColliderSpawn(ColliderKind.WALL, -20f, -105f, 14f, 1.9f, 0.75f, concrete),
            LevelColliderSpawn(ColliderKind.WALL, 20f, -105f, 14f, 1.9f, 0.75f, concrete),
            LevelColliderSpawn(ColliderKind.GATE_DOOR, 0f, -105f, 5.8f, 1.8f, 0.40f, rust),
            LevelColliderSpawn(ColliderKind.KEYPAD_BLUE, 6.8f, -103.8f, 0.38f, 0.60f, 0.32f, Vec3(0.18f, 0.45f, 0.85f), yOffset = 0.6f),
            LevelColliderSpawn(ColliderKind.PRESSURE_PLATE, -10.5f, -99f, 1.05f, 0.16f, 1.05f, Vec3(0.76f, 0.55f, 0.18f)),

            LevelColliderSpawn(ColliderKind.SECTOR_EXIT, 0f, -182f, 4.5f, 2.6f, 1.4f, Vec3(0.24f, 0.78f, 0.45f))
        )
        cols.addAll(
            staticTrees(
                listOf(
                    -54f to 96f, 54f to 96f, -56f to 36f, 56f to 36f, -54f to -16f, 54f to -16f,
                    -54f to -72f, 54f to -72f, -38f to -138f, 38f to -138f, -26f to 146f, 26f to 146f
                )
            )
        )

        return LevelSpec(
            index = 3,
            code = "SECTOR 04",
            title = "SECTOR SOLARIS",
            subtitle = "BioCore Worker Town & Central Plaza",
            archetype = TerrainArchetype.TOWN_VALLEY,
            startPos = Vec3(0f, 23.6f, 180f),
            startYaw = 0f,
            exitPos = Vec3(0f, 22.2f, -182f),
            exitRadius = 6.5f,
            requiresGateUnlock = true,
            requiresEvacBeacon = false,
            initialObjective = "Descend into Solaris Town, breach the Armory padlock for the Blue Card (or flip the East Switch), and survive the Alpha T-Rex.",
            introSpeech = "Marcus: Whole BioCore town rotting in the valley... Wait—those footprints in the concrete are huge!",
            atmosphere = LevelAtmosphere(
                fogColor = Vec3(0.76f, 0.74f, 0.66f),
                fogDensity = 0.0042f,
                sunDir = Vec3(0.68f, 0.62f, 0.35f),
                groundTint = Vec3(1.04f, 0.97f, 0.90f),
                showOcean = false
            ),
            colliders = cols,
            objects = listOf(
                LevelObjectSpawn(ObjectKind.PISTOL, 2.4f, 152f, 0.06f, 0.10f, 0.18f, ammo = 8, maxAmmo = 8, damage = 34f, recoil = 0.40f, droop = 0.12f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, -6.0f, 26f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, 8.0f, -8f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, -4.0f, -64f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.CARBINE, -31.8f, -36.4f, 0.07f, 0.12f, 0.42f, ammo = 24, maxAmmo = 24, damage = 28f, recoil = 0.30f, droop = 0.30f),
                LevelObjectSpawn(ObjectKind.SHOTGUN, -33.4f, -38.0f, 0.07f, 0.11f, 0.46f, ammo = 6, maxAmmo = 6, damage = 80f, recoil = 0.82f, droop = 0.46f),
                LevelObjectSpawn(ObjectKind.KEYCARD_BLUE, -31.0f, -34.2f, 0.14f, 0.03f, 0.10f),
                LevelObjectSpawn(ObjectKind.MED_INJECTOR, -34.0f, -34.6f, 0.08f, 0.14f, 0.08f),
                LevelObjectSpawn(ObjectKind.CRATE, 14f, 18f, 0.52f, 0.52f, 0.52f),
                LevelObjectSpawn(ObjectKind.CRATE, -12.5f, -92f, 0.52f, 0.52f, 0.52f),
                LevelObjectSpawn(ObjectKind.AUDIO_LOG, 24.5f, -38f, 0.16f, 0.07f, 0.12f, logId = 4)
            ),
            dinosaurs = listOf(
                LevelDinoSpawn(DinoSpecies.TYRANT, 2f, -4f, 0.2f),
                LevelDinoSpawn(DinoSpecies.STEGOSAURUS, -6f, 12f, 1.5f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, -16f, 72f, 0.6f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 18f, 44f, -0.5f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, -14f, -74f, 0.3f)
            ),
            logTexts = mapOf(
                4 to "Dr. Arthur Vance [Tape 05]: 'BioCore's crown town—abandoned the night an apex Tyrannosaur claimed Main Street as its hunting ground.'"
            )
        )
    }

    private fun buildLevel5BioCoreLabs(): LevelSpec {
        val labWall = Vec3(0.56f, 0.60f, 0.58f)
        val rust = Vec3(0.35f, 0.42f, 0.48f)
        val cols = mutableListOf(
            // Large BioCore Genetics Laboratory Compound inside flattened valley (z = +105..-105)
            LevelColliderSpawn(ColliderKind.WALL, -44f, 0f, 0.85f, 2.2f, 102f, labWall),
            LevelColliderSpawn(ColliderKind.WALL, 44f, 0f, 0.85f, 2.2f, 102f, labWall),

            // Interior Lab Wing Dividers
            LevelColliderSpawn(ColliderKind.BUNKER, -20f, 40f, 10f, 1.9f, 0.65f, labWall),
            LevelColliderSpawn(ColliderKind.BUNKER, 20f, 40f, 10f, 1.9f, 0.65f, labWall),
            LevelColliderSpawn(ColliderKind.BUNKER, -20f, -34f, 10f, 1.9f, 0.65f, labWall),
            LevelColliderSpawn(ColliderKind.BUNKER, 20f, -34f, 10f, 1.9f, 0.65f, labWall),

            // Lab Generator Power Dock + Specimen Bay Weighted Pressure Plate
            LevelColliderSpawn(ColliderKind.POWER_DOCK, -9.5f, -101f, 0.48f, 0.55f, 0.48f, Vec3(0.86f, 0.62f, 0.18f)),
            LevelColliderSpawn(ColliderKind.PRESSURE_PLATE, -24f, -6f, 1.05f, 0.16f, 1.05f, Vec3(0.76f, 0.55f, 0.18f)),

            // North Lab Containment Wall & Gate at z = -105 (+ Padlocked Supply Vault at x=24, z=30)
            LevelColliderSpawn(ColliderKind.BUNKER, 24f, 26f, 2.8f, 1.6f, 0.45f, labWall),
            LevelColliderSpawn(ColliderKind.BUNKER, 27f, 30f, 0.45f, 1.6f, 3.6f, labWall),
            LevelColliderSpawn(ColliderKind.BUNKER, 24f, 34f, 2.8f, 1.6f, 0.45f, labWall),
            LevelColliderSpawn(ColliderKind.DESTRUCTIBLE_LOCK, 21f, 30f, 0.45f, 0.70f, 1.5f, rust, yOffset = 0.48f),
            LevelColliderSpawn(ColliderKind.WALL, -24f, -105f, 18f, 2.0f, 0.75f, labWall),
            LevelColliderSpawn(ColliderKind.WALL, 24f, -105f, 18f, 2.0f, 0.75f, labWall),
            LevelColliderSpawn(ColliderKind.GATE_DOOR, 0f, -105f, 5.8f, 1.9f, 0.40f, rust),
            LevelColliderSpawn(ColliderKind.KEYPAD_BLUE, -6.8f, -103.8f, 0.38f, 0.60f, 0.32f, Vec3(0.18f, 0.45f, 0.85f), yOffset = 0.6f),

            LevelColliderSpawn(ColliderKind.SECTOR_EXIT, 0f, -182f, 4.5f, 2.6f, 1.4f, Vec3(0.24f, 0.78f, 0.45f))
        )
        cols.addAll(
            staticTrees(
                listOf(
                    -56f to 82f, 56f to 82f, -56f to -22f, 56f to -22f,
                    -36f to -142f, 36f to -142f, -28f to 144f, 28f to 144f
                )
            )
        )

        return LevelSpec(
            index = 4,
            code = "SECTOR 05",
            title = "BIOCORE LABS",
            subtitle = "Genetics Facility & Containment Wing",
            archetype = TerrainArchetype.LAB_COMPOUND,
            startPos = Vec3(0f, 22.1f, 180f),
            startYaw = 0f,
            exitPos = Vec3(0f, 20.0f, -182f),
            exitRadius = 6.5f,
            requiresGateUnlock = true,
            requiresEvacBeacon = false,
            initialObjective = "Slot the Power Cell into the Lab Dock (or weight the Pressure Plate) and swipe the Blue Card to exit north.",
            introSpeech = "Marcus: BioCore Genetics Wing... Glass tanks are smashed open and the corridor is crawling with packs.",
            atmosphere = LevelAtmosphere(
                fogColor = Vec3(0.58f, 0.72f, 0.80f),
                fogDensity = 0.0044f,
                sunDir = Vec3(0.45f, 0.82f, 0.25f),
                groundTint = Vec3(0.95f, 0.98f, 1.0f),
                showOcean = false
            ),
            colliders = cols,
            objects = listOf(
                LevelObjectSpawn(ObjectKind.CARBINE, 3.0f, 134f, 0.07f, 0.12f, 0.42f, ammo = 24, maxAmmo = 24, damage = 28f, recoil = 0.30f, droop = 0.30f),
                LevelObjectSpawn(ObjectKind.KEYCARD_BLUE, 26f, 8f, 0.14f, 0.03f, 0.10f),
                LevelObjectSpawn(ObjectKind.POWER_CELL, 25.5f, -6f, 0.22f, 0.24f, 0.22f),
                LevelObjectSpawn(ObjectKind.CRATE, -24.5f, 12f, 0.52f, 0.52f, 0.52f),
                LevelObjectSpawn(ObjectKind.MED_INJECTOR, -25f, 6f, 0.08f, 0.14f, 0.08f),
                LevelObjectSpawn(ObjectKind.SHOTGUN, -22f, 8f, 0.07f, 0.11f, 0.46f, ammo = 6, maxAmmo = 6, damage = 80f, recoil = 0.82f, droop = 0.46f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, 0f, 4f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, -8f, -62f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.AUDIO_LOG, 18f, -54f, 0.16f, 0.07f, 0.12f, logId = 5)
            ),
            dinosaurs = listOf(
                LevelDinoSpawn(DinoSpecies.RAPTOR, -18f, 70f, 0.4f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 18f, 70f, -0.4f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 0f, -6f, 0.0f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 14f, -68f, -1.0f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, -12f, -142f, 0.5f)
            ),
            logTexts = mapOf(
                5 to "Dr. Arthur Vance [Tape 06]: 'Up the mountain switchbacks lies the radio ridge—our last hope to summon off-island extraction.'"
            )
        )
    }

    private fun buildLevel6TheAscent(): LevelSpec {
        val rock = Vec3(0.42f, 0.40f, 0.37f)
        val stone = Vec3(0.45f, 0.43f, 0.38f)
        val rust = Vec3(0.48f, 0.29f, 0.20f)
        val cols = mutableListOf(
            // Mayan Stone Ruins & Boulder Avalanche along Mount Perdita Switchbacks
            LevelColliderSpawn(ColliderKind.BUNKER, -22f, 84f, 4.2f, 2.2f, 1.4f, stone),
            LevelColliderSpawn(ColliderKind.BUNKER, 22f, 84f, 4.2f, 2.2f, 1.4f, stone),
            LevelColliderSpawn(ColliderKind.BOULDER, -16f, 124f, 2.8f, 2.0f, 2.4f, rock),
            LevelColliderSpawn(ColliderKind.BOULDER, 18f, 68f, 3.0f, 2.1f, 2.6f, rock),
            LevelColliderSpawn(ColliderKind.BOULDER, -22f, 6f, 3.2f, 2.2f, 2.6f, rock),
            // Padlocked Mountain Supply Bunker (-18, -32)
            LevelColliderSpawn(ColliderKind.BUNKER, -21f, -32f, 0.45f, 1.6f, 3.4f, stone),
            LevelColliderSpawn(ColliderKind.BUNKER, -17.5f, -35.4f, 3.4f, 1.6f, 0.45f, stone),
            LevelColliderSpawn(ColliderKind.BUNKER, -17.5f, -28.6f, 3.4f, 1.6f, 0.45f, stone),
            LevelColliderSpawn(ColliderKind.DESTRUCTIBLE_LOCK, -14.1f, -32f, 0.42f, 0.65f, 1.5f, rust, yOffset = 0.48f),
            LevelColliderSpawn(ColliderKind.BOULDER, 18f, -64f, 2.8f, 2.0f, 2.4f, rock),
            LevelColliderSpawn(ColliderKind.SECTOR_EXIT, 0f, -182f, 4.8f, 2.6f, 1.4f, Vec3(0.24f, 0.78f, 0.45f))
        )
        cols.addAll(
            staticTrees(
                listOf(
                    -40f to 146f, 40f to 136f, -44f to 84f, 44f to 76f,
                    -42f to 16f, 42f to 8f, -46f to -54f, 46f to -68f,
                    -36f to -126f, 36f to -134f
                )
            )
        )

        return LevelSpec(
            index = 5,
            code = "SECTOR 06",
            title = "THE ASCENT",
            subtitle = "Mount Perdita Foothill Switchbacks",
            archetype = TerrainArchetype.MOUNTAIN_ASCENT,
            startPos = Vec3(0f, 3.5f, 180f),
            startYaw = 0f,
            exitPos = Vec3(0f, 48.0f, -182f),
            exitRadius = 6.8f,
            requiresGateUnlock = false,
            requiresEvacBeacon = false,
            initialObjective = "Climb the Mount Perdita switchbacks, gather supplies, and survive the ridge apex predator ambush.",
            introSpeech = "Marcus: Steep climb straight into the cloud line... Stay alert around the switchback boulders.",
            atmosphere = LevelAtmosphere(
                fogColor = Vec3(0.64f, 0.80f, 0.91f),
                fogDensity = 0.0040f,
                sunDir = Vec3(0.65f, 0.72f, 0.28f),
                groundTint = Vec3(1.0f, 0.99f, 0.96f),
                showOcean = false
            ),
            colliders = cols,
            objects = listOf(
                LevelObjectSpawn(ObjectKind.SHOTGUN, 2.5f, 154f, 0.07f, 0.11f, 0.46f, ammo = 6, maxAmmo = 6, damage = 82f, recoil = 0.82f, droop = 0.46f),
                LevelObjectSpawn(ObjectKind.CARBINE, -4.5f, 96f, 0.07f, 0.12f, 0.42f, ammo = 24, maxAmmo = 24, damage = 28f, recoil = 0.30f, droop = 0.30f),
                LevelObjectSpawn(ObjectKind.WOOD_PLANK, 4.0f, 24f, 0.44f, 0.09f, 1.65f, damage = 22f, droop = 0.38f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, 3.5f, 38f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, -4.5f, -58f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.MED_INJECTOR, 5.0f, 16f, 0.08f, 0.14f, 0.08f),
                LevelObjectSpawn(ObjectKind.CRATE, -3.5f, 52f, 0.52f, 0.52f, 0.52f),
                LevelObjectSpawn(ObjectKind.CRATE, 2.2f, 22f, 0.52f, 0.52f, 0.52f),
                LevelObjectSpawn(ObjectKind.AUDIO_LOG, 3.0f, -112f, 0.16f, 0.07f, 0.12f, logId = 6)
            ),
            dinosaurs = listOf(
                LevelDinoSpawn(DinoSpecies.RAPTOR, -10f, 112f, 0.4f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 10f, 44f, -0.5f),
                LevelDinoSpawn(DinoSpecies.TYRANT, 0f, -44f, 0.1f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, -8f, -126f, 0.2f)
            ),
            logTexts = mapOf(
                6 to "Dr. Arthur Vance [Tape 07]: 'Past the stone ridge steps sits the Relay Bunker. You will need the Red Override Card up top.'"
            )
        )
    }

    private fun buildLevel7MountPerdita(): LevelSpec {
        val concrete = Vec3(0.42f, 0.43f, 0.42f)
        val rust = Vec3(0.50f, 0.28f, 0.20f)
        val cols = mutableListOf(
            // Ancient Volcanic Crater / Mayan Fortification Walls
            LevelColliderSpawn(ColliderKind.WALL, -24f, 44f, 11f, 2.2f, 1.4f, concrete),
            LevelColliderSpawn(ColliderKind.WALL, 24f, 44f, 11f, 2.2f, 1.4f, concrete),

            // Relay Bunker sealed by Padlock holding Red Override Card & Power Cell (-20, -18)
            LevelColliderSpawn(ColliderKind.BUNKER, -24.5f, -18f, 0.45f, 1.8f, 4.2f, concrete),
            LevelColliderSpawn(ColliderKind.BUNKER, -20.5f, -22.2f, 4.0f, 1.8f, 0.45f, concrete),
            LevelColliderSpawn(ColliderKind.BUNKER, -20.5f, -13.8f, 4.0f, 1.8f, 0.45f, concrete),
            LevelColliderSpawn(ColliderKind.DESTRUCTIBLE_LOCK, -16.5f, -18.0f, 0.45f, 0.72f, 1.6f, rust, yOffset = 0.50f),

            // Heavy Crater Blast Gate + Power Dock + Weighted Pressure Plate at z = -105
            LevelColliderSpawn(ColliderKind.WALL, -20f, -105f, 14f, 2.0f, 0.8f, concrete),
            LevelColliderSpawn(ColliderKind.WALL, 20f, -105f, 14f, 2.0f, 0.8f, concrete),
            LevelColliderSpawn(ColliderKind.GATE_DOOR, 0f, -105f, 5.8f, 1.85f, 0.40f, rust),
            LevelColliderSpawn(ColliderKind.KEYPAD_RED, 6.8f, -103.8f, 0.38f, 0.60f, 0.32f, Vec3(0.88f, 0.24f, 0.18f), yOffset = 0.6f),
            LevelColliderSpawn(ColliderKind.POWER_DOCK, -6.8f, -103.4f, 0.48f, 0.55f, 0.48f, Vec3(0.86f, 0.62f, 0.18f)),
            LevelColliderSpawn(ColliderKind.PRESSURE_PLATE, 11.5f, -99f, 1.05f, 0.16f, 1.05f, Vec3(0.76f, 0.55f, 0.18f)),

            LevelColliderSpawn(ColliderKind.SECTOR_EXIT, 0f, -182f, 4.5f, 2.6f, 1.4f, Vec3(0.24f, 0.78f, 0.45f))
        )
        return LevelSpec(
            index = 6,
            code = "SECTOR 07",
            title = "MOUNT PERDITA",
            subtitle = "Volcanic Crater Ridge & Relay Bunker",
            archetype = TerrainArchetype.SUMMIT_RIDGE,
            startPos = Vec3(0f, 38.2f, 180f),
            startYaw = 0f,
            exitPos = Vec3(0f, 60.9f, -182f),
            exitRadius = 6.5f,
            requiresGateUnlock = true,
            requiresEvacBeacon = false,
            initialObjective = "Break the Relay Bunker padlock, slot the Power Cell into the Blast Gate Dock, and swipe the Red Override Card.",
            introSpeech = "Marcus: Thin air up on the rim... That blast gate's cut off from relay power.",
            atmosphere = LevelAtmosphere(
                fogColor = Vec3(0.66f, 0.76f, 0.88f),
                fogDensity = 0.0042f,
                sunDir = Vec3(0.58f, 0.65f, 0.40f),
                groundTint = Vec3(0.96f, 0.96f, 0.99f),
                showOcean = false
            ),
            colliders = cols,
            objects = listOf(
                LevelObjectSpawn(ObjectKind.CARBINE, 2.4f, 146f, 0.07f, 0.12f, 0.42f, ammo = 24, maxAmmo = 24, damage = 28f, recoil = 0.30f, droop = 0.30f),
                LevelObjectSpawn(ObjectKind.KEYCARD_RED, -20.2f, -17.6f, 0.14f, 0.03f, 0.10f),
                LevelObjectSpawn(ObjectKind.POWER_CELL, -22.4f, -16.8f, 0.22f, 0.24f, 0.22f),
                LevelObjectSpawn(ObjectKind.SHOTGUN, -21.5f, -18.8f, 0.07f, 0.11f, 0.46f, ammo = 6, maxAmmo = 6, damage = 82f, recoil = 0.82f, droop = 0.46f),
                LevelObjectSpawn(ObjectKind.MED_INJECTOR, -18.8f, -19.2f, 0.08f, 0.14f, 0.08f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, 4.5f, 68f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, -4.5f, -54f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.AUDIO_LOG, 4.5f, -72f, 0.16f, 0.07f, 0.12f, logId = 7)
            ),
            dinosaurs = listOf(
                LevelDinoSpawn(DinoSpecies.RAPTOR, -10f, 82f, 0.3f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 10f, 74f, -0.3f),
                LevelDinoSpawn(DinoSpecies.TYRANT, 4f, -14f, 0.1f)
            ),
            logTexts = mapOf(
                7 to "Dr. Arthur Vance [Tape 08]: 'At last, the Summit Helipad. Trigger the evacuation beacon—and pray somebody hears Isla Perdita.'"
            )
        )
    }

    private fun buildLevel8SummitHelipad(): LevelSpec {
        val concrete = Vec3(0.40f, 0.42f, 0.41f)
        val cols = mutableListOf(
            // Radio Command Bunker on Summit Mesa (-28, 18)
            LevelColliderSpawn(ColliderKind.BUNKER, -28f, 22f, 4.0f, 1.8f, 0.45f, concrete),
            LevelColliderSpawn(ColliderKind.BUNKER, -32f, 18f, 0.45f, 1.8f, 4.0f, concrete),
            // Radio Switch + Generator Dock + Summit Helipad Red Terminal & Evacuation Beacon!
            LevelColliderSpawn(ColliderKind.GATE_SWITCH, -26.2f, 18.2f, 0.34f, 0.50f, 0.34f, Vec3(0.92f, 0.28f, 0.18f), yOffset = 0.72f),
            LevelColliderSpawn(ColliderKind.POWER_DOCK, -6.5f, -128f, 0.48f, 0.55f, 0.48f, Vec3(0.86f, 0.62f, 0.18f)),
            LevelColliderSpawn(ColliderKind.KEYPAD_RED, 0f, -129f, 0.60f, 0.90f, 0.60f, Vec3(0.92f, 0.24f, 0.18f)),
            LevelColliderSpawn(ColliderKind.HELIPAD_BEACON, 0f, -142f, 1.5f, 2.6f, 1.5f, Vec3(0.28f, 0.32f, 0.30f))
        )
        cols.addAll(
            staticTrees(
                listOf(
                    -46f to 84f, 46f to 84f, -50f to 16f, 50f to 16f,
                    -48f to -54f, 48f to -54f, -44f to -118f, 44f to -118f
                )
            )
        )

        return LevelSpec(
            index = 7,
            code = "SECTOR 08",
            title = "SUMMIT HELIPAD",
            subtitle = "Radio Tower & Final Extraction",
            archetype = TerrainArchetype.HELIPAD_FINALE,
            startPos = Vec3(0f, 43.8f, 180f),
            startYaw = 0f,
            exitPos = Vec3(0f, 62.0f, -142f),
            exitRadius = 6.0f,
            requiresGateUnlock = false,
            requiresEvacBeacon = true,
            initialObjective = "Power the Summit Dock with the Bunker Cell, grab the Red Override Card, and activate the Helipad Evacuation Beacon!",
            introSpeech = "Marcus: That's the Summit Helipad ahead! Clear the mesa and get that evac beacon online!",
            atmosphere = LevelAtmosphere(
                fogColor = Vec3(0.78f, 0.70f, 0.60f),
                fogDensity = 0.0038f,
                sunDir = Vec3(0.75f, 0.52f, 0.35f),
                groundTint = Vec3(1.06f, 0.96f, 0.88f),
                showOcean = false
            ),
            colliders = cols,
            objects = listOf(
                LevelObjectSpawn(ObjectKind.KEYCARD_RED, -28.4f, 18.2f, 0.14f, 0.03f, 0.10f),
                LevelObjectSpawn(ObjectKind.POWER_CELL, -29.2f, 15.8f, 0.22f, 0.24f, 0.22f),
                LevelObjectSpawn(ObjectKind.CARBINE, -29.8f, 19.2f, 0.07f, 0.12f, 0.42f, ammo = 24, maxAmmo = 24, damage = 30f, recoil = 0.28f, droop = 0.28f),
                LevelObjectSpawn(ObjectKind.SHOTGUN, 6.0f, 54f, 0.07f, 0.11f, 0.46f, ammo = 6, maxAmmo = 6, damage = 85f, recoil = 0.82f, droop = 0.46f),
                LevelObjectSpawn(ObjectKind.MED_INJECTOR, -27.2f, 19.5f, 0.08f, 0.14f, 0.08f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, -10f, -48f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, 10f, -48f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.BARREL_EXPLOSIVE, 0f, -18f, 0.38f, 0.56f, 0.38f),
                LevelObjectSpawn(ObjectKind.AUDIO_LOG, 3.5f, 96f, 0.16f, 0.07f, 0.12f, logId = 8)
            ),
            dinosaurs = listOf(
                LevelDinoSpawn(DinoSpecies.TYRANT, 0f, -52f, 0.0f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, -14f, -12f, 0.4f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 14f, -12f, -0.4f),
                LevelDinoSpawn(DinoSpecies.RAPTOR, 0f, -94f, 0.0f)
            ),
            logTexts = mapOf(
                8 to "Dr. Arthur Vance [Final Tape]: 'Nature reclaimed Isla Perdita long before we abandoned it. Leave this valley to its ancient rulers, and never look back.'"
            )
        )
    }
}
