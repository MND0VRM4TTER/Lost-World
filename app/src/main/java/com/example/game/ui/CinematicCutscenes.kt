package com.example.game.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.game.physics.GameEventType
import com.example.game.render.HudSnapshot
import com.example.ui.theme.BioCoreAmber
import com.example.ui.theme.BioCoreAmberBright
import com.example.ui.theme.BoneParchment
import com.example.ui.theme.FernSage
import com.example.ui.theme.JungleAbyss

@Composable
fun IntroCrashCutsceneScreen(
    onProgressChanged: (Float) -> Unit,
    onPlayCue: (GameEventType, Float) -> Unit,
    onSpeakNarration: (String) -> Unit,
    onFinishIntro: () -> Unit
) {
    val progress = remember { Animatable(0f) }
    var triggeredCueStage by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        onSpeakNarration("Five miles off Costa Rica. Approaching Isla Perdita through the storm.")
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 13200, easing = LinearEasing)
        )
        onFinishIntro()
    }

    val p = progress.value
    onProgressChanged(p)

    LaunchedEffect(p) {
        if (p >= 0.42f && triggeredCueStage < 1) {
            triggeredCueStage = 1
            onPlayCue(GameEventType.EXPLOSION, 0.78f)
            onSpeakNarration("Mayday! Port engine sheared! Brace for beach impact!")
        } else if (p >= 0.77f && triggeredCueStage < 2) {
            triggeredCueStage = 2
            onPlayCue(GameEventType.EXPLOSION, 1.0f)
        } else if (p >= 0.87f && triggeredCueStage < 3) {
            triggeredCueStage = 3
            onPlayCue(GameEventType.AMBIENT_BIRD_CALL, 0.75f)
            onPlayCue(GameEventType.TYRANT_ROAR, 0.45f)
        }
    }

    val caption = when {
        p < 0.30f -> "CHARTER FLIGHT 407 // ISLA PERDITA VISIBLE OFF THE PORT WING..."
        p < 0.43f -> "STORM TURBULENCE — ENGINE WARNING ALARMS IN THE COCKPIT!"
        p < 0.78f -> "MAYDAY! PORT TURBINE ON FIRE — AIRFRAME VIOLENTLY DIVING TO THE BEACH!"
        p < 0.88f -> "IMPACT ON BEACHHEAD SAND... AIRFRAME TORN OPEN ALONG THE SURF."
        else -> "DAYBREAK // SECTOR 01 — THE BEACHHEAD"
    }

    // Lightning/engine strike flash + crash explosion + brief blackout waking up on Beachhead
    val flashAlpha = when {
        p in 0.42f..0.46f -> 0.58f
        p in 0.77f..0.82f -> 0.85f
        else -> 0f
    }
    val blackoutAlpha = when {
        p in 0.79f..0.85f -> ((p - 0.79f) / 0.06f).coerceIn(0f, 1f) * 0.94f
        p in 0.85f..0.92f -> (1f - (p - 0.85f) / 0.07f).coerceIn(0f, 1f) * 0.94f
        else -> 0f
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Transparent overlay framing the LIVE 3D GameGLSurface plane crash sequence
        if (flashAlpha > 0f) {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFFE4B5).copy(alpha = flashAlpha)))
        }
        if (blackoutAlpha > 0f) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = blackoutAlpha)))
        }

        // Top & bottom cinema letterbox bars
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.88f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .align(Alignment.BottomCenter)
                .background(Color.Black.copy(alpha = 0.88f))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = JungleAbyss.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, BioCoreAmber.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = "LOST WORLD // CHARTER CRASH",
                        style = MaterialTheme.typography.labelSmall,
                        color = BioCoreAmberBright,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                OutlinedButton(
                    onClick = onFinishIntro,
                    border = BorderStroke(1.dp, BioCoreAmber.copy(alpha = 0.75f)),
                    modifier = Modifier.height(48.dp).testTag("skip_intro_button")
                ) {
                    Text("SKIP INTRO", style = MaterialTheme.typography.labelMedium, color = BoneParchment)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Skip Intro", tint = BioCoreAmberBright)
                }
            }

            Surface(
                color = JungleAbyss.copy(alpha = 0.82f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BioCoreAmber.copy(alpha = 0.45f)),
                modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 660.dp)
            ) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = BoneParchment,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
fun EndingExtractionCutsceneScreen(
    hud: HudSnapshot,
    onProgressChanged: (Float) -> Unit,
    onPlayCue: (GameEventType, Float) -> Unit,
    onSpeakNarration: (String) -> Unit,
    onNewCampaign: () -> Unit,
    onExitToMenu: () -> Unit
) {
    val progress = remember { Animatable(0f) }
    var stage by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        onPlayCue(GameEventType.KEYPAD_UNLOCK, 0.9f)
        onSpeakNarration("Summit evac signal received. Helicopter rising clear of Isla Perdita.")
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 10500, easing = LinearEasing)
        )
    }

    val p = progress.value
    onProgressChanged(p)

    LaunchedEffect(p) {
        if (p >= 0.35f && stage < 1) {
            stage = 1
            onPlayCue(GameEventType.TYRANT_ROAR, 0.70f)
        } else if (p >= 0.72f && stage < 2) {
            stage = 2
            onSpeakNarration("Nature reclaimed Isla Perdita long before we abandoned it. Leave this valley to its ancient rulers, and never look back.")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF281912).copy(alpha = 0.25f),
                        Color(0xFF0A1410).copy(alpha = 0.58f)
                    )
                )
            )
    ) {
        // Epilogue Card floating cleanly over the rising 3D Summit Helipad flyover
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = JungleAbyss.copy(alpha = 0.84f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, BioCoreAmber),
                modifier = Modifier.widthIn(max = 580.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "LOST WORLD ESCAPED",
                        style = MaterialTheme.typography.headlineMedium,
                        color = BioCoreAmberBright,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "\"Nature reclaimed Isla Perdita long before we abandoned it. Leave this valley to its ancient rulers, and never look back.\"",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = BoneParchment,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "All 8 Lost World Sectors Cleared • Summit Helipad Extraction Complete • Field Tapes Recovered: ${hud.discoveredLogsCount}/9 • Dinosaurs Neutralized: ${hud.dinosNeutralized}",
                        style = MaterialTheme.typography.labelMedium,
                        color = FernSage,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = onNewCampaign,
                            colors = ButtonDefaults.buttonColors(containerColor = BioCoreAmber, contentColor = JungleAbyss),
                            modifier = Modifier.height(48.dp).testTag("end_restart_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("NEW CAMPAIGN", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onExitToMenu,
                            modifier = Modifier.height(48.dp).testTag("end_menu_button")
                        ) {
                            Text("MAIN MENU", style = MaterialTheme.typography.labelLarge, color = BoneParchment)
                        }
                    }
                }
            }
        }
    }
}
