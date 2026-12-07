package com.example

import android.content.Context
import android.content.pm.ActivityInfo
import androidx.test.core.app.ApplicationProvider
import com.example.game.data.FrameGenMode
import com.example.game.data.GraphicsQuality
import com.example.game.data.ResolutionScale
import com.example.game.data.SaveGameManager
import com.example.game.data.TargetFpsMode
import com.example.game.physics.PhysicsWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Lost World", appName)
    }

    @Test
    fun `save and load preserves sector, player hp, keycards, and settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = SaveGameManager(context)

        val customSettings = manager.loadSettings().copy(
            graphicsQuality = GraphicsQuality.HIGH,
            resolutionScale = ResolutionScale.SCALE_65,
            targetFps = TargetFpsMode.FPS_MAX,
            frameGenMode = FrameGenMode.ULTRA_3X,
            musicEnabled = false,
            ambienceEnabled = true
        )
        manager.saveSettings(customSettings)
        val reloaded = manager.loadSettings()
        assertEquals(GraphicsQuality.HIGH, reloaded.graphicsQuality)
        assertEquals(ResolutionScale.SCALE_65, reloaded.resolutionScale)
        assertEquals(TargetFpsMode.FPS_MAX, reloaded.targetFps)
        assertEquals(FrameGenMode.ULTRA_3X, reloaded.frameGenMode)
        assertEquals(false, reloaded.musicEnabled)
        assertEquals(true, reloaded.ambienceEnabled)

        val world = PhysicsWorld()
        world.loadLevel(3) // Sector 04 Solaris
        world.player.hp = 67f
        world.player.hasBlueCard = true
        world.player.medkits = 3
        assertTrue(manager.saveWorldToSlot(1, world))

        val loadedWorld = PhysicsWorld()
        assertTrue(manager.loadWorldFromSlot(1, loadedWorld))
        assertEquals(3, loadedWorld.currentLevelIndex)
        assertEquals(67f, loadedWorld.player.hp, 0.01f)
        assertTrue(loadedWorld.player.hasBlueCard)
        assertEquals(3, loadedWorld.player.medkits)
    }

    @Test
    fun `GameViewModel and MainActivity initialize cleanly in landscape`() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, activity.requestedOrientation)
        val vm = androidx.lifecycle.ViewModelProvider(activity)[com.example.game.ui.GameViewModel::class.java]
        assertEquals(0, vm.world.currentLevelIndex)
    }
}
