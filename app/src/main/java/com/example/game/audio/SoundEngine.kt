package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import com.example.R
import com.example.game.physics.GameEvent
import com.example.game.physics.GameEventType
import com.example.game.ui.ScreenMode
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * Plays static pre-baked WAV music, ambient biome soundscapes, wildlife calls,
 * dinosaur vocals, player pain grunts, and FPS weapon/puzzle effects via SoundPool + MediaPlayer.
 * Zero runtime procedural audio synthesis.
 */
class SoundEngine(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext

    var musicEnabled: Boolean = true
    var ambienceEnabled: Boolean = true
    var sfxEnabled: Boolean = true
    var voiceEnabled: Boolean = true
    var hapticsEnabled: Boolean = true

    private var currentLevelIndex: Int = 0
    private var currentScreenMode: ScreenMode = ScreenMode.MENU
    private var pausedByLifecycle: Boolean = false

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var soundPool: SoundPool? = null
    private val loadedSoundIds = ConcurrentHashMap<Int, Int>()
    private val readySamples = ConcurrentHashMap.newKeySet<Int>()

    private var bgPlayer: MediaPlayer? = null
    private var activeTrackResId: Int = 0

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    init {
        try {
            tts = TextToSpeech(appContext, this)
        } catch (_: Throwable) {
            ttsReady = false
        }
        initSoundPool()
    }

    private fun initSoundPool() {
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(16)
                .setAudioAttributes(attrs)
                .build()
            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) readySamples.add(sampleId)
            }
            soundPool = pool

            val rawIds = intArrayOf(
                R.raw.sfx_pistol,
                R.raw.sfx_shotgun,
                R.raw.sfx_carbine,
                R.raw.sfx_empty_click,
                R.raw.sfx_reload,
                R.raw.sfx_grab,
                R.raw.sfx_drop,
                R.raw.sfx_stow,
                R.raw.sfx_crate_thud,
                R.raw.sfx_melee_hit,
                R.raw.sfx_explosion,
                R.raw.sfx_keypad_ok,
                R.raw.sfx_keypad_err,
                R.raw.sfx_hurt,
                R.raw.sfx_pain_grunt_1,
                R.raw.sfx_pain_grunt_2,
                R.raw.sfx_pain_grunt_3,
                R.raw.sfx_heartbeat,
                R.raw.sfx_med_use,
                R.raw.sfx_power_insert,
                R.raw.sfx_switch_pull,
                R.raw.sfx_lock_break,
                R.raw.dino_raptor_bark,
                R.raw.dino_raptor_screech,
                R.raw.dino_tyrant_roar,
                R.raw.dino_tyrant_stomp,
                R.raw.dino_trike_bellow,
                R.raw.animal_bird_tropical,
                R.raw.animal_bird_hawk,
                R.raw.animal_frog_cicada,
                R.raw.animal_seagull
            )
            for (resId in rawIds) {
                val sampleId = pool.load(appContext, resId, 1)
                loadedSoundIds[resId] = sampleId
            }
        } catch (_: Throwable) {
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            tts?.setPitch(1.0f)
            tts?.setSpeechRate(1.04f)
            ttsReady = true
        }
    }

    fun updatePlaybackState(screenMode: ScreenMode, levelIndex: Int, paused: Boolean = pausedByLifecycle) {
        currentScreenMode = screenMode
        currentLevelIndex = levelIndex
        pausedByLifecycle = paused
        syncBackgroundAudio()
    }

    fun onAppPaused(paused: Boolean) {
        pausedByLifecycle = paused
        syncBackgroundAudio()
    }

    private fun syncBackgroundAudio() {
        val desiredResId = if (pausedByLifecycle) {
            0
        } else if (currentScreenMode == ScreenMode.PLAYING || currentScreenMode == ScreenMode.PAUSED) {
            if (!ambienceEnabled) 0 else when {
                currentLevelIndex == 0 -> R.raw.amb_beach_canopy
                currentLevelIndex <= 4 -> R.raw.amb_jungle_forest
                else -> R.raw.amb_mountain_wind
            }
        } else {
            if (musicEnabled) R.raw.music_menu_theme else 0
        }

        if (desiredResId == activeTrackResId) {
            try {
                if (desiredResId != 0 && bgPlayer?.isPlaying == false) {
                    bgPlayer?.start()
                }
            } catch (_: Throwable) {
            }
            return
        }

        stopAndReleaseBgPlayer()
        activeTrackResId = desiredResId
        if (desiredResId == 0) return

        try {
            val mp = MediaPlayer.create(appContext, desiredResId) ?: return
            mp.isLooping = true
            val vol = if (desiredResId == R.raw.music_menu_theme) 0.56f else 0.44f
            mp.setVolume(vol, vol)
            mp.start()
            bgPlayer = mp
        } catch (_: Throwable) {
            activeTrackResId = 0
        }
    }

    private fun stopAndReleaseBgPlayer() {
        try {
            bgPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (_: Throwable) {
        }
        bgPlayer = null
    }

    private fun playRaw(resId: Int, volume: Float = 1f, rate: Float = 1f) {
        val pool = soundPool ?: return
        val sampleId = loadedSoundIds[resId] ?: return
        if (!readySamples.contains(sampleId)) return
        try {
            val v = volume.coerceIn(0.05f, 1f)
            pool.play(sampleId, v, v, 1, 0, rate.coerceIn(0.75f, 1.35f))
        } catch (_: Throwable) {
        }
    }

    fun handleEvents(events: List<GameEvent>) {
        for (ev in events) {
            val isWildlife = ev.type == GameEventType.AMBIENT_BIRD_CALL || ev.type == GameEventType.AMBIENT_FOREST_ANIMAL
            if (isWildlife) {
                if (ambienceEnabled) playEventAudio(ev)
            } else if (sfxEnabled) {
                playEventAudio(ev)
            }

            if (hapticsEnabled) {
                triggerHaptic(ev.type)
            }

            if (voiceEnabled && (ev.type == GameEventType.AUDIO_LOG_FOUND || ev.type == GameEventType.EVAC_WIN)) {
                ev.message?.let { msg ->
                    if (ttsReady && ev.type == GameEventType.EVAC_WIN) {
                        val clean = msg.removePrefix("Marcus: ").removePrefix("Dr. Vance: ")
                        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "line_${System.nanoTime()}")
                    }
                }
            }
        }
    }

    private fun playEventAudio(ev: GameEvent) {
        val vol = ev.intensity.coerceIn(0.25f, 1f)
        when (ev.type) {
            GameEventType.GUNSHOT_PISTOL -> playRaw(R.raw.sfx_pistol, vol, 0.96f + Random.nextFloat() * 0.08f)
            GameEventType.GUNSHOT_SHOTGUN -> playRaw(R.raw.sfx_shotgun, vol, 0.97f + Random.nextFloat() * 0.06f)
            GameEventType.GUNSHOT_CARBINE -> playRaw(R.raw.sfx_carbine, vol, 0.95f + Random.nextFloat() * 0.10f)
            GameEventType.EMPTY_CLICK -> playRaw(R.raw.sfx_empty_click, vol)
            GameEventType.RELOAD -> playRaw(R.raw.sfx_reload, vol)
            GameEventType.GRAB_ITEM -> playRaw(R.raw.sfx_grab, vol)
            GameEventType.DROP_ITEM -> playRaw(R.raw.sfx_drop, vol)
            GameEventType.STOW_ITEM -> playRaw(R.raw.sfx_stow, vol)
            GameEventType.CRATE_THUD -> playRaw(R.raw.sfx_crate_thud, vol)
            GameEventType.MELEE_HIT -> playRaw(R.raw.sfx_melee_hit, vol)
            GameEventType.EXPLOSION -> playRaw(R.raw.sfx_explosion, vol)
            GameEventType.KEYPAD_UNLOCK, GameEventType.AUDIO_LOG_FOUND, GameEventType.EVAC_WIN, GameEventType.LEVEL_CLEARED ->
                playRaw(R.raw.sfx_keypad_ok, vol)
            GameEventType.KEYPAD_DENIED -> playRaw(R.raw.sfx_keypad_err, vol)
            GameEventType.POWER_INSERT -> playRaw(R.raw.sfx_power_insert, vol)
            GameEventType.SWITCH_PULL -> playRaw(R.raw.sfx_switch_pull, vol)
            GameEventType.LOCK_BREAK -> playRaw(R.raw.sfx_lock_break, vol)
            GameEventType.RAPTOR_BARK -> playRaw(R.raw.dino_raptor_bark, vol, 0.92f + Random.nextFloat() * 0.16f)
            GameEventType.RAPTOR_SCREECH -> playRaw(R.raw.dino_raptor_screech, vol, 0.95f + Random.nextFloat() * 0.12f)
            GameEventType.TYRANT_ROAR -> playRaw(R.raw.dino_tyrant_roar, vol, 0.94f + Random.nextFloat() * 0.08f)
            GameEventType.TYRANT_STOMP -> playRaw(R.raw.dino_tyrant_stomp, vol)
            GameEventType.TRIKE_BELLOW -> playRaw(R.raw.dino_trike_bellow, vol, 0.95f + Random.nextFloat() * 0.10f)
            GameEventType.AMBIENT_BIRD_CALL -> {
                val res = if (currentLevelIndex == 0 && Random.nextFloat() < 0.55f) {
                    R.raw.animal_seagull
                } else if (Random.nextFloat() < 0.65f) {
                    R.raw.animal_bird_tropical
                } else {
                    R.raw.animal_bird_hawk
                }
                playRaw(res, vol, 0.92f + Random.nextFloat() * 0.16f)
            }
            GameEventType.AMBIENT_FOREST_ANIMAL -> playRaw(R.raw.animal_frog_cicada, vol, 0.90f + Random.nextFloat() * 0.20f)
            GameEventType.PLAYER_HURT -> {
                playRaw(R.raw.sfx_hurt, vol)
                val gruntRes = when (Random.nextInt(3)) {
                    0 -> R.raw.sfx_pain_grunt_1
                    1 -> R.raw.sfx_pain_grunt_2
                    else -> R.raw.sfx_pain_grunt_3
                }
                playRaw(gruntRes, (vol * 1.05f).coerceAtMost(1f), 0.95f + Random.nextFloat() * 0.10f)
            }
            GameEventType.FALL_PAIN -> {
                val gruntRes = if (Random.nextBoolean()) R.raw.sfx_pain_grunt_1 else R.raw.sfx_pain_grunt_3
                playRaw(R.raw.sfx_crate_thud, vol * 0.8f)
                playRaw(gruntRes, vol, 0.92f + Random.nextFloat() * 0.12f)
            }
            GameEventType.PLAYER_DIED -> {
                playRaw(R.raw.sfx_pain_grunt_2, 1.0f, 0.86f)
            }
            GameEventType.HEARTBEAT -> playRaw(R.raw.sfx_heartbeat, vol)
            GameEventType.MED_USE -> playRaw(R.raw.sfx_med_use, vol)
        }
    }

    fun speakSubtitle(text: String) {
        if (!voiceEnabled || !ttsReady) return
        val clean = text.substringAfter(": ").trim('\'')
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "log_${System.nanoTime()}")
    }

    fun playCutsceneEffect(type: GameEventType, volume: Float = 0.85f) {
        if (!sfxEnabled) return
        when (type) {
            GameEventType.EXPLOSION -> playRaw(R.raw.sfx_explosion, volume)
            GameEventType.TYRANT_ROAR -> playRaw(R.raw.dino_tyrant_roar, volume)
            GameEventType.AMBIENT_BIRD_CALL -> playRaw(R.raw.animal_seagull, volume)
            GameEventType.KEYPAD_UNLOCK -> playRaw(R.raw.sfx_keypad_ok, volume)
            else -> {}
        }
        if (hapticsEnabled) triggerHaptic(type)
    }

    private fun triggerHaptic(type: GameEventType) {
        val vib = vibrator ?: return
        val ms = when (type) {
            GameEventType.GUNSHOT_SHOTGUN, GameEventType.EXPLOSION -> 55L
            GameEventType.GUNSHOT_PISTOL, GameEventType.GUNSHOT_CARBINE -> 22L
            GameEventType.PLAYER_HURT, GameEventType.FALL_PAIN, GameEventType.TYRANT_ROAR -> 72L
            GameEventType.TYRANT_STOMP -> 22L
            GameEventType.KEYPAD_UNLOCK, GameEventType.POWER_INSERT, GameEventType.LOCK_BREAK, GameEventType.GRAB_ITEM -> 18L
            else -> return
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(ms)
            }
        } catch (_: Throwable) {
        }
    }

    fun release() {
        stopAndReleaseBgPlayer()
        try {
            soundPool?.release()
        } catch (_: Throwable) {
        }
        soundPool = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        }
    }
}
