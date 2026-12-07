package com.example.game.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.game.audio.SoundEngine
import com.example.game.data.BakedAssetStore
import com.example.game.data.GameSettings
import com.example.game.data.SaveGameManager
import com.example.game.data.SaveSlotSummary
import com.example.game.physics.GameEventType
import com.example.game.physics.PhysicsWorld
import com.example.game.render.HudSnapshot
import com.example.game.render.TrespasserRenderer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ScreenMode {
    MENU,
    INTRO_CUTSCENE,
    PLAYING,
    PAUSED,
    ENDING_CUTSCENE,
    SAVE_LOAD,
    CHAPTERS,
    MANUAL,
    SETTINGS
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    // Must initialize static baked asset loader BEFORE PhysicsWorld builds sector 0
    init {
        BakedAssetStore.init(application)
    }

    val world = PhysicsWorld()
    val soundEngine = SoundEngine(application)
    val saveManager = SaveGameManager(application)

    private val _screenMode = MutableStateFlow(ScreenMode.MENU)
    val screenMode: StateFlow<ScreenMode> = _screenMode.asStateFlow()

    private val _hasStartedSession = MutableStateFlow(false)
    val hasStartedSession: StateFlow<Boolean> = _hasStartedSession.asStateFlow()

    private val _hudState = MutableStateFlow(HudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    private val _settings = MutableStateFlow(saveManager.loadSettings())
    val settings: StateFlow<GameSettings> = _settings.asStateFlow()

    private val _saveSlots = MutableStateFlow(saveManager.listSaveSlots())
    val saveSlots: StateFlow<List<SaveSlotSummary>> = _saveSlots.asStateFlow()

    private val _unlockedLevelIndex = MutableStateFlow(saveManager.getUnlockedMaxLevel())
    val unlockedLevelIndex: StateFlow<Int> = _unlockedLevelIndex.asStateFlow()

    private var returnFromSubscreen = ScreenMode.MENU
    private var lifecyclePaused = false

    val renderer: TrespasserRenderer = TrespasserRenderer(
        appContext = application,
        world = world,
        onEvents = { events ->
            soundEngine.handleEvents(events)
            events.firstOrNull { it.type == GameEventType.AUDIO_LOG_FOUND }?.let {
                soundEngine.speakSubtitle(world.lastSubtitledSpeech)
            }
            events.firstOrNull { it.type == GameEventType.LEVEL_CLEARED }?.let {
                val nextIdx = (world.currentLevelIndex + 1).coerceAtMost(7)
                saveManager.unlockLevel(nextIdx)
                _unlockedLevelIndex.value = saveManager.getUnlockedMaxLevel()
                saveManager.saveWorldToSlot(0, world)
                refreshSaveSlots()
            }
            events.firstOrNull { it.type == GameEventType.EVAC_WIN }?.let {
                saveManager.saveWorldToSlot(0, world)
                refreshSaveSlots()
                renderer.cutsceneMode = 2
                renderer.cutsceneProgress = 0f
                renderer.isPaused = lifecyclePaused
                _screenMode.value = ScreenMode.ENDING_CUTSCENE
                syncAudioPlayback()
            }
        },
        onHudUpdate = { snapshot ->
            _hudState.value = snapshot
        }
    ).apply {
        isPaused = true
    }

    init {
        applySettingsToEngine(_settings.value)
        syncAudioPlayback()
    }

    private fun syncAudioPlayback() {
        soundEngine.updatePlaybackState(_screenMode.value, world.currentLevelIndex, lifecyclePaused)
    }

    private fun applySettingsToEngine(s: GameSettings) {
        soundEngine.musicEnabled = s.musicEnabled
        soundEngine.ambienceEnabled = s.ambienceEnabled
        soundEngine.sfxEnabled = s.sfxEnabled
        soundEngine.voiceEnabled = s.voiceEnabled
        soundEngine.hapticsEnabled = s.hapticsEnabled
        renderer.graphicsQuality = s.graphicsQuality
        renderer.particlesAndFlash = s.particlesAndFlash
        renderer.fogDistanceFactor = s.fogDistanceFactor
        renderer.targetFpsMode = s.targetFps
        renderer.frameGenMode = s.frameGenMode
        renderer.projDirty = true
        syncAudioPlayback()
    }

    fun onLifecyclePauseChanged(paused: Boolean) {
        lifecyclePaused = paused
        soundEngine.onAppPaused(paused)
        if (paused) {
            renderer.isPaused = true
        } else if (_screenMode.value == ScreenMode.PLAYING || _screenMode.value == ScreenMode.INTRO_CUTSCENE || _screenMode.value == ScreenMode.ENDING_CUTSCENE) {
            renderer.isPaused = false
        }
    }

    fun startCampaignWithIntro() {
        world.startCampaignAt(0)
        renderer.resetInterpolationSnapshot()
        _hasStartedSession.value = true
        renderer.cutsceneMode = 1
        renderer.cutsceneProgress = 0f
        renderer.isPaused = lifecyclePaused
        _screenMode.value = ScreenMode.INTRO_CUTSCENE
        syncAudioPlayback()
    }

    fun completeIntro() {
        if (_screenMode.value == ScreenMode.INTRO_CUTSCENE) {
            renderer.cutsceneMode = 0
            renderer.cutsceneProgress = 0f
            renderer.resetInterpolationSnapshot()
            renderer.isPaused = lifecyclePaused
            _screenMode.value = ScreenMode.PLAYING
            syncAudioPlayback()
        }
    }

    fun startNewExpedition(levelIndex: Int = 0) {
        world.startCampaignAt(levelIndex)
        renderer.cutsceneMode = 0
        renderer.cutsceneProgress = 0f
        renderer.resetInterpolationSnapshot()
        _hasStartedSession.value = true
        renderer.isPaused = lifecyclePaused
        _screenMode.value = ScreenMode.PLAYING
        syncAudioPlayback()
    }

    fun restartCurrentSector() {
        world.resetWorld()
        renderer.cutsceneMode = 0
        renderer.cutsceneProgress = 0f
        renderer.resetInterpolationSnapshot()
        _hasStartedSession.value = true
        renderer.isPaused = lifecyclePaused
        _screenMode.value = ScreenMode.PLAYING
        syncAudioPlayback()
    }

    fun proceedToNextSector() {
        world.advanceToNextLevel()
        saveManager.unlockLevel(world.currentLevelIndex)
        _unlockedLevelIndex.value = saveManager.getUnlockedMaxLevel()
        saveManager.saveWorldToSlot(0, world)
        refreshSaveSlots()
        renderer.cutsceneMode = 0
        renderer.cutsceneProgress = 0f
        renderer.resetInterpolationSnapshot()
        renderer.isPaused = lifecyclePaused
        _screenMode.value = ScreenMode.PLAYING
        syncAudioPlayback()
    }

    fun resumeExpedition() {
        if (!_hasStartedSession.value) {
            startNewExpedition(0)
            return
        }
        renderer.resetInterpolationSnapshot()
        renderer.isPaused = lifecyclePaused
        _screenMode.value = ScreenMode.PLAYING
        syncAudioPlayback()
    }

    fun pauseGame() {
        if (_screenMode.value == ScreenMode.PLAYING) {
            renderer.isPaused = true
            _screenMode.value = ScreenMode.PAUSED
            syncAudioPlayback()
        }
    }

    fun openSaveLoad(from: ScreenMode) {
        returnFromSubscreen = from
        renderer.isPaused = true
        refreshSaveSlots()
        _screenMode.value = ScreenMode.SAVE_LOAD
        syncAudioPlayback()
    }

    fun openChapters(from: ScreenMode) {
        returnFromSubscreen = from
        renderer.isPaused = true
        _unlockedLevelIndex.value = saveManager.getUnlockedMaxLevel()
        _screenMode.value = ScreenMode.CHAPTERS
        syncAudioPlayback()
    }

    fun openManual(from: ScreenMode) {
        returnFromSubscreen = from
        renderer.isPaused = true
        _screenMode.value = ScreenMode.MANUAL
        syncAudioPlayback()
    }

    fun openSettings(from: ScreenMode) {
        returnFromSubscreen = from
        renderer.isPaused = true
        _screenMode.value = ScreenMode.SETTINGS
        syncAudioPlayback()
    }

    fun saveToSlot(slotIndex: Int): Boolean {
        val ok = saveManager.saveWorldToSlot(slotIndex, world)
        refreshSaveSlots()
        return ok
    }

    fun loadFromSlot(slotIndex: Int): Boolean {
        val ok = saveManager.loadWorldFromSlot(slotIndex, world)
        if (ok) {
            renderer.cutsceneMode = 0
            renderer.cutsceneProgress = 0f
            renderer.resetInterpolationSnapshot()
            _hasStartedSession.value = true
            renderer.isPaused = lifecyclePaused
            _screenMode.value = ScreenMode.PLAYING
            syncAudioPlayback()
        }
        return ok
    }

    fun deleteSaveSlot(slotIndex: Int) {
        saveManager.deleteSlot(slotIndex)
        refreshSaveSlots()
    }

    fun refreshSaveSlots() {
        _saveSlots.value = saveManager.listSaveSlots()
    }

    fun navigateBack() {
        when (_screenMode.value) {
            ScreenMode.INTRO_CUTSCENE -> completeIntro()
            ScreenMode.PLAYING -> pauseGame()
            ScreenMode.PAUSED -> resumeExpedition()
            ScreenMode.ENDING_CUTSCENE -> exitToMenu()
            ScreenMode.MANUAL, ScreenMode.SETTINGS, ScreenMode.SAVE_LOAD, ScreenMode.CHAPTERS -> {
                _screenMode.value = returnFromSubscreen
                if (returnFromSubscreen == ScreenMode.PLAYING) {
                    renderer.isPaused = lifecyclePaused
                }
                syncAudioPlayback()
            }
            ScreenMode.MENU -> {}
        }
    }

    fun exitToMenu() {
        renderer.cutsceneMode = 0
        renderer.cutsceneProgress = 0f
        renderer.isPaused = true
        _screenMode.value = ScreenMode.MENU
        syncAudioPlayback()
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        _settings.update { old ->
            val next = transform(old)
            saveManager.saveSettings(next)
            applySettingsToEngine(next)
            next
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
    }
}
