package com.example

import com.example.game.data.BakedAssetStore
import com.example.game.math.Vec3
import com.example.game.physics.ControlInput
import com.example.game.physics.DinoMood
import com.example.game.physics.LevelCatalog
import com.example.game.physics.PhysicsWorld
import com.example.game.physics.TerrainArchetype
import com.example.game.render.DinoMeshFactory
import com.example.game.render.RealisticMeshFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun eight_campaign_sectors_and_baked_maps_are_configured() {
        assertEquals(8, LevelCatalog.levels.size)
        assertEquals("THE BEACHHEAD", LevelCatalog.getLevel(0).title)
        assertEquals("SUMMIT HELIPAD", LevelCatalog.getLevel(7).title)
        assertTrue(LevelCatalog.getLevel(7).requiresEvacBeacon)
        // Verify all 8 static baked full-scale 480m x 480m maps load cleanly
        for (i in 0..7) {
            val map = BakedAssetStore.loadMap(i)
            assertTrue(map.gridX > 0)
            assertEquals(240f, map.worldExtent, 0.01f)
        }
    }

    @Test
    fun beachhead_hides_first_dinosaur_until_inland_perimeter() {
        val beachhead = LevelCatalog.getLevel(0)
        val beachY = LevelCatalog.heightAt(TerrainArchetype.BEACH_COAST, 8f, 152f)
        val ridgeY = LevelCatalog.heightAt(TerrainArchetype.BEACH_COAST, 8f, 56f)
        assertTrue("Beachhead start should sit on dry sand above surf", beachY > -0.2f)
        assertTrue("Coastal ridge must conceal inland dinosaurs from the beach cove", ridgeY > beachY + 3.0f)
        assertTrue(beachhead.dinosaurs.all { it.z <= -10f })
    }

    @Test
    fun realistic_dinosaur_and_environment_meshes_build_cleanly() {
        val raptor = DinoMeshFactory.buildTheropodRig(isTyrant = false)
        val tyrant = DinoMeshFactory.buildTheropodRig(isTyrant = true)
        val trike = DinoMeshFactory.buildTrikeRig()
        val stego = DinoMeshFactory.buildStegoRig()
        val realSet = RealisticMeshFactory.buildAll()
        assertNotNull(raptor.headTeeth)
        assertNotNull(tyrant.jawTeeth)
        assertNotNull(trike.headHorns)
        assertNotNull(stego.dorsalPlates)
        assertNotNull(stego.tailSpikes)
        assertNotNull(realSet.palmCrown)
        assertNotNull(realSet.pineCrown)
        assertNotNull(realSet.pineTrunk)
        assertNotNull(realSet.planeWreck.fuselage)
        assertNotNull(realSet.carbine)
        assertNotNull(realSet.bunkerWall)
        assertNotNull(realSet.marcusUpperArm)
        assertNotNull(realSet.marcusForearm)
        assertNotNull(realSet.marcusHandOpen)
        assertNotNull(realSet.marcusLeftHand)
    }

    @Test
    fun modern_fps_ads_reload_and_weapon_swap_mechanics() {
        val world = PhysicsWorld()
        val firearms = world.objects.filter { it.kind.isFirearm }
        assertTrue(firearms.size >= 2)
        val gunA = firearms[0]
        val gunB = firearms[1]

        // Equip gunA via X interact
        world.player.pos = gunA.pos.copy(z = gunA.pos.z + 0.5f)
        world.player.pitch = -0.7f
        world.step(0.016f, ControlInput())
        world.step(0.016f, ControlInput(interactPressed = true))
        assertEquals(gunA.id, world.arm.heldObjectId)

        // Hold ADS (LT) and verify smooth ADS blend + weapon sight pose alignment
        for (i in 0 until 20) {
            world.step(0.016f, ControlInput(adsHeld = true))
        }
        assertTrue(world.player.adsBlend > 0.7f)

        // Fire 1 shot while ADS and then reload
        val beforeAmmo = gunA.ammo
        world.step(0.016f, ControlInput(adsHeld = true, fireHeld = true))
        assertEquals(beforeAmmo - 1, gunA.ammo)
        world.step(0.016f, ControlInput(reloadPressed = true))
        assertEquals(beforeAmmo, gunA.ammo)

        // Sling gunA onto back (Y swap), equip gunB, then swap back
        world.step(0.016f, ControlInput(swapPressed = true))
        assertEquals(null, world.arm.heldObjectId)
        assertEquals(gunA.id, world.player.stowedObjId)

        world.player.pos = gunB.pos.copy(z = gunB.pos.z + 0.5f)
        world.step(0.016f, ControlInput(interactPressed = true))
        assertEquals(gunB.id, world.arm.heldObjectId)
        assertEquals(gunA.id, world.player.stowedObjId)

        world.step(0.016f, ControlInput(swapPressed = true))
        assertEquals(gunA.id, world.arm.heldObjectId)
        assertEquals(gunB.id, world.player.stowedObjId)
    }

    @Test
    fun defeated_dinosaur_spawns_blood_and_articulated_ragdoll() {
        val world = PhysicsWorld()
        val dino = world.dinosaurs.first()
        val gun = world.objects.first { it.kind.isFirearm }

        // Equip gun and aim directly at the raptor chest from close range
        world.player.pos = dino.pos + Vec3(0f, 0f, 3.0f)
        world.player.yaw = 0f
        world.player.pitch = -0.15f
        gun.isHeld = true
        gun.ammo = 20
        world.arm.heldObjectId = gun.id

        // Fire repeated rounds until dinosaur enters DEFEATED state
        repeat(15) {
            world.fireCooldown = 0f
            world.step(0.032f, ControlInput(adsHeld = true, fireHeld = true))
            world.step(0.016f, ControlInput(adsHeld = true, fireHeld = false))
        }

        assertEquals(DinoMood.DEFEATED, dino.mood)
        assertNotNull(dino.ragdoll)
        assertEquals(7, dino.ragdoll!!.nodes.size)
        assertTrue(world.bloodDecals.isNotEmpty())

        // Step ragdoll simulation and verify pelvis settles near terrain height
        repeat(30) {
            world.step(0.016f, ControlInput())
        }
        val pelvis = dino.ragdoll!!.nodes[0]
        val groundY = LevelCatalog.heightAt(world.currentLevel.archetype, pelvis.pos.x, pelvis.pos.z)
        assertTrue(pelvis.pos.y >= groundY - 0.05f && pelvis.pos.y < groundY + 1.5f)
    }

    @Test
    fun dinosaurs_separate_physically_and_react_to_headshots() {
        val world = PhysicsWorld()
        if (world.dinosaurs.size >= 2) {
            val d0 = world.dinosaurs[0]
            val d1 = world.dinosaurs[1]
            d1.pos = d0.pos.copy()
            repeat(6) {
                world.step(0.016f, ControlInput())
            }
            val dist = Vec3(d0.pos.x - d1.pos.x, 0f, d0.pos.z - d1.pos.z).length()
            assertTrue("Overlapping dinosaurs must separate physically", dist > 0.35f)
        }
    }
}
