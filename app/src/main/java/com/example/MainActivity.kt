package com.example

import android.app.Activity
import android.content.pm.ActivityInfo
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.data.TargetFpsMode
import com.example.game.ui.ChaptersScreen
import com.example.game.ui.EndingExtractionCutsceneScreen
import com.example.game.ui.FieldManualScreen
import com.example.game.ui.GameControlsOverlay
import com.example.game.ui.GameViewModel
import com.example.game.ui.IntroCrashCutsceneScreen
import com.example.game.ui.PauseOverlayModal
import com.example.game.ui.SaveLoadScreen
import com.example.game.ui.ScreenMode
import com.example.game.ui.SettingsScreen
import com.example.game.ui.TitleMenuScreen
import com.example.ui.theme.IslaPerditaTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Enforce landscape gameplay on all phones, foldables, and tablets
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        setContent {
            IslaPerditaTheme {
                IslaPerditaApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun IslaPerditaApp(viewModel: GameViewModel) {
    val screenMode by viewModel.screenMode.collectAsStateWithLifecycle()
    val hasStarted by viewModel.hasStartedSession.collectAsStateWithLifecycle()
    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val saveSlots by viewModel.saveSlots.collectAsStateWithLifecycle()
    val unlockedMax by viewModel.unlockedLevelIndex.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Sync lifecycle pause/resume so menu music and biome ambience stop cleanly in background
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onLifecyclePauseChanged(false)
                Lifecycle.Event.ON_PAUSE -> viewModel.onLifecyclePauseChanged(true)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Request optimal display refresh rate on Android devices supporting Display.Mode (API 23+)
    LaunchedEffect(settings.targetFps) {
        val activity = context as? Activity ?: return@LaunchedEffect
        val window = activity.window ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            }
            val modes = display?.supportedModes ?: return@LaunchedEffect
            val desiredHz = settings.targetFps.targetHz.toFloat()
            val bestMode = when (settings.targetFps) {
                TargetFpsMode.FPS_MAX -> modes.maxByOrNull { it.refreshRate }
                else -> modes.minByOrNull { kotlin.math.abs(it.refreshRate - desiredHz) }
            }
            if (bestMode != null) {
                val lp = window.attributes
                if (lp.preferredDisplayModeId != bestMode.modeId) {
                    lp.preferredDisplayModeId = bestMode.modeId
                    window.attributes = lp
                }
            }
        }
    }

    BackHandler(enabled = screenMode != ScreenMode.MENU) {
        viewModel.navigateBack()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (hasStarted) {
            GameGLSurface(
                renderer = viewModel.renderer,
                modifier = Modifier.fillMaxSize()
            )
        }

        when (screenMode) {
            ScreenMode.MENU -> {
                TitleMenuScreen(
                    hasActiveSession = hasStarted,
                    onEnterIsland = { viewModel.startCampaignWithIntro() },
                    onResume = { viewModel.resumeExpedition() },
                    onOpenSaveLoad = { viewModel.openSaveLoad(ScreenMode.MENU) },
                    onOpenChapters = { viewModel.openChapters(ScreenMode.MENU) },
                    onOpenManual = { viewModel.openManual(ScreenMode.MENU) },
                    onOpenSettings = { viewModel.openSettings(ScreenMode.MENU) }
                )
            }
            ScreenMode.INTRO_CUTSCENE -> {
                IntroCrashCutsceneScreen(
                    onProgressChanged = { p -> viewModel.renderer.cutsceneProgress = p },
                    onPlayCue = { type, vol -> viewModel.soundEngine.playCutsceneEffect(type, vol) },
                    onSpeakNarration = { line -> viewModel.soundEngine.speakSubtitle(line) },
                    onFinishIntro = { viewModel.completeIntro() }
                )
            }
            ScreenMode.PLAYING -> {
                GameControlsOverlay(
                    hud = hud,
                    renderer = viewModel.renderer,
                    frameGenMode = settings.frameGenMode,
                    lookSensitivity = settings.lookSensitivity,
                    invertY = settings.invertY,
                    showSubtitles = settings.showSubtitles,
                    showFpsCounter = settings.showFpsCounter,
                    autoHideControls = settings.autoHideControls,
                    onPauseClick = { viewModel.pauseGame() },
                    onNextLevelClick = { viewModel.proceedToNextSector() },
                    onRestartClick = {
                        if (hud.evacTriggered) viewModel.startCampaignWithIntro()
                        else viewModel.restartCurrentSector()
                    },
                    onExitToMenuClick = { viewModel.exitToMenu() }
                )
            }
            ScreenMode.PAUSED -> {
                PauseOverlayModal(
                    onResume = { viewModel.resumeExpedition() },
                    onOpenSaveLoad = { viewModel.openSaveLoad(ScreenMode.PAUSED) },
                    onRestart = { viewModel.restartCurrentSector() },
                    onOpenManual = { viewModel.openManual(ScreenMode.PAUSED) },
                    onOpenSettings = { viewModel.openSettings(ScreenMode.PAUSED) },
                    onExitToMenu = { viewModel.exitToMenu() }
                )
            }
            ScreenMode.ENDING_CUTSCENE -> {
                EndingExtractionCutsceneScreen(
                    hud = hud,
                    onProgressChanged = { p -> viewModel.renderer.cutsceneProgress = p },
                    onPlayCue = { type, vol -> viewModel.soundEngine.playCutsceneEffect(type, vol) },
                    onSpeakNarration = { line -> viewModel.soundEngine.speakSubtitle(line) },
                    onNewCampaign = { viewModel.startCampaignWithIntro() },
                    onExitToMenu = { viewModel.exitToMenu() }
                )
            }
            ScreenMode.SAVE_LOAD -> {
                SaveLoadScreen(
                    canSaveCurrent = hasStarted,
                    slots = saveSlots,
                    onSaveSlot = { slot -> viewModel.saveToSlot(slot) },
                    onLoadSlot = { slot -> viewModel.loadFromSlot(slot) },
                    onDeleteSlot = { slot -> viewModel.deleteSaveSlot(slot) },
                    onBack = { viewModel.navigateBack() }
                )
            }
            ScreenMode.CHAPTERS -> {
                ChaptersScreen(
                    unlockedMaxIndex = unlockedMax,
                    onSelectChapter = { idx ->
                        if (idx == 0) viewModel.startCampaignWithIntro() else viewModel.startNewExpedition(idx)
                    },
                    onBack = { viewModel.navigateBack() }
                )
            }
            ScreenMode.MANUAL -> {
                FieldManualScreen(onBack = { viewModel.navigateBack() })
            }
            ScreenMode.SETTINGS -> {
                SettingsScreen(
                    settings = settings,
                    onUpdate = { viewModel.updateSettings(it) },
                    onBack = { viewModel.navigateBack() }
                )
            }
        }
    }
}

@Composable
private fun GameGLSurface(
    renderer: com.example.game.render.TrespasserRenderer,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    // Native SurfaceHolder layout sizing only (prevents BLASTBufferQueue active_size vs buffer mismatches)
    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier
    )
}
