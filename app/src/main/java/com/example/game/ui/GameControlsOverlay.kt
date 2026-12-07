package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Hearing
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.FrameGenMode
import com.example.game.render.HudSnapshot
import com.example.game.render.TrespasserRenderer
import com.example.ui.theme.BioCoreAmber
import com.example.ui.theme.BioCoreAmberBright
import com.example.ui.theme.BoneParchment
import com.example.ui.theme.FernSage
import com.example.ui.theme.JungleAbyss
import com.example.ui.theme.JungleSurface
import com.example.ui.theme.SlateMist
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VitalCrimson
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val XboxGreen = Color(0xFF22C55E)
private val XboxRed = Color(0xFFEF4444)
private val XboxBlue = Color(0xFF3B82F6)
private val XboxYellow = Color(0xFFEAB308)
private val BloodDark = Color(0xFF5A060B)
private val BloodBright = Color(0xFFB9121B)

private data class BloodDropletSpec(
    val normX: Float,
    val normY: Float,
    val radiusFrac: Float,
    val streakLenFrac: Float,
    val angleRad: Float,
    val thresholdHp: Float
)

private val ArterialDroplets = listOf(
    BloodDropletSpec(0.08f, 0.14f, 0.022f, 0.055f, 1.35f, 95f),
    BloodDropletSpec(0.92f, 0.16f, 0.019f, 0.045f, 1.75f, 92f),
    BloodDropletSpec(0.14f, 0.78f, 0.026f, 0.060f, 1.48f, 82f),
    BloodDropletSpec(0.86f, 0.80f, 0.024f, 0.052f, 1.62f, 80f),
    BloodDropletSpec(0.05f, 0.48f, 0.030f, 0.070f, 1.52f, 70f),
    BloodDropletSpec(0.95f, 0.45f, 0.028f, 0.068f, 1.60f, 68f),
    BloodDropletSpec(0.24f, 0.10f, 0.017f, 0.040f, 1.40f, 58f),
    BloodDropletSpec(0.76f, 0.11f, 0.018f, 0.044f, 1.70f, 55f),
    BloodDropletSpec(0.20f, 0.34f, 0.015f, 0.032f, 1.45f, 44f),
    BloodDropletSpec(0.80f, 0.32f, 0.016f, 0.036f, 1.68f, 42f),
    BloodDropletSpec(0.12f, 0.62f, 0.021f, 0.058f, 1.56f, 36f),
    BloodDropletSpec(0.88f, 0.63f, 0.021f, 0.054f, 1.58f, 34f)
)

@Composable
fun GameControlsOverlay(
    hud: HudSnapshot,
    renderer: TrespasserRenderer,
    frameGenMode: FrameGenMode,
    lookSensitivity: Float,
    invertY: Boolean,
    showSubtitles: Boolean,
    showFpsCounter: Boolean,
    autoHideControls: Boolean,
    onPauseClick: () -> Unit,
    onNextLevelClick: () -> Unit,
    onRestartClick: () -> Unit,
    onExitToMenuClick: () -> Unit
) {
    var moveX by remember { mutableFloatStateOf(0f) }
    var moveY by remember { mutableFloatStateOf(0f) }
    var lookX by remember { mutableFloatStateOf(0f) }
    var lookY by remember { mutableFloatStateOf(0f) }
    var adsToggled by remember { mutableStateOf(false) }
    var adsPointerHeld by remember { mutableStateOf(false) }
    var fireHeld by remember { mutableStateOf(false) }
    var sprintHeld by remember { mutableStateOf(false) }

    val adsEffective = (adsToggled || adsPointerHeld) && hud.holdingIsFirearm && hud.carryingPropName == null

    // 5-second idle auto-hide state for virtual controls
    var touchTick by remember { mutableIntStateOf(0) }
    var isAnyPointerDown by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    val isAnyControlActive =
        moveX != 0f || moveY != 0f || lookX != 0f || lookY != 0f || fireHeld || adsPointerHeld

    LaunchedEffect(touchTick, autoHideControls, isAnyControlActive, isAnyPointerDown) {
        controlsVisible = true
        if (autoHideControls && !isAnyControlActive && !isAnyPointerDown) {
            delay(5000L)
            controlsVisible = false
        }
    }

    // Clear ADS toggle automatically if weapon is put away or player dies
    LaunchedEffect(hud.holdingIsFirearm, hud.gameOver) {
        if (!hud.holdingIsFirearm || hud.gameOver) {
            adsToggled = false
        }
    }

    val controlsAlpha by animateFloatAsState(
        targetValue = if (controlsVisible || !autoHideControls) 1f else 0.08f,
        animationSpec = tween(durationMillis = if (controlsVisible) 160 else 600),
        label = "virtual_controls_fade"
    )

    fun pushContinuous() {
        touchTick++
        renderer.setContinuousInput(
            moveX = moveX,
            moveY = moveY,
            lookX = lookX,
            lookY = lookY,
            adsHeld = adsEffective,
            fireHeld = fireHeld,
            sprintHeld = sprintHeld,
            lookSensitivity = lookSensitivity,
            invertY = invertY
        )
    }

    LaunchedEffect(adsEffective, fireHeld, sprintHeld, lookSensitivity, invertY) {
        renderer.setContinuousInput(
            moveX = moveX,
            moveY = moveY,
            lookX = lookX,
            lookY = lookY,
            adsHeld = adsEffective,
            fireHeld = fireHeld,
            sprintHeld = sprintHeld,
            lookSensitivity = lookSensitivity,
            invertY = invertY
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val anyPressed = event.changes.any { it.pressed }
                        if (anyPressed != isAnyPointerDown) {
                            isAnyPointerDown = anyPressed
                        }
                        if (anyPressed) {
                            controlsVisible = true
                            touchTick++
                        }
                    }
                }
            }
    ) {
        // Scale HUD & Xbox virtual controller proportions cleanly for compact phones up to large tablets
        val uiScale = minOf(maxHeight.value / 390f, maxWidth.value / 820f).coerceIn(0.76f, 1.32f)
        val stickSizeDp = (108f * uiScale).coerceIn(88f, 146f).dp
        val faceBtnSizeDp = (48f * uiScale).coerceAtLeast(48f).dp
        val diamondSpanDp = (146f * uiScale).coerceIn(134f, 198f).dp
        val shoulderHeightDp = (48f * uiScale).coerceAtLeast(48f).dp
        val isCompactWidth = maxWidth < 680.dp

        // 1. Center Fullscreen Swipe-Look Surface (works simultaneously with right stick)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(lookSensitivity, invertY, adsEffective) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed || change.changedToUpIgnoreConsumed()) break
                            val dragAmount = change.positionChange()
                            if (dragAmount != Offset.Zero) {
                                change.consume()
                                val adsDampen = if (adsEffective) 0.62f else 1f
                                val yawScale = 0.0036f * lookSensitivity * adsDampen
                                val pitchScale = 0.0032f * lookSensitivity * adsDampen * (if (invertY) -1f else 1f)
                                renderer.addLookDelta(dragAmount.x * yawScale, dragAmount.y * pitchScale)
                            }
                        }
                    }
                }
        )

        // 2. Hyper-Realistic Multi-Droplet Arterial Blood Splatter & Injury Vignette
        val injurySeverity = ((1f - (hud.hp / 100f)).coerceIn(0f, 1f) * 0.72f + hud.damageFlash * 0.78f).coerceIn(0f, 1f)
        if (injurySeverity > 0.03f) {
            BloodSplatterOverlay(
                hp = hud.hp,
                damageFlash = hud.damageFlash,
                severity = injurySeverity,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 3. Dynamic Expanding Hip-Fire Crosshair + ADS 3D Sight Fade + Context Prompt
        val crosshairAlpha = (1f - hud.adsBlend * 1.45f).coerceIn(0f, 1f)
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(modifier = Modifier.size((44f * uiScale).dp)) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val hasPrompt = hud.crosshairPrompt != null

                    if (crosshairAlpha > 0.05f) {
                        val spreadPx = (7f + hud.moveSpeedNorm * 11f - hud.adsBlend * 5f).coerceAtLeast(3f) * density
                        val tickLen = 7f * density
                        val strokeW = 1.8f * density
                        val col = (if (hasPrompt) BioCoreAmberBright else BoneParchment).copy(alpha = 0.86f * crosshairAlpha)

                        // Top, Bottom, Left, Right dynamic ticks
                        drawLine(col, Offset(cx, cy - spreadPx - tickLen), Offset(cx, cy - spreadPx), strokeW, StrokeCap.Round)
                        drawLine(col, Offset(cx, cy + spreadPx), Offset(cx, cy + spreadPx + tickLen), strokeW, StrokeCap.Round)
                        drawLine(col, Offset(cx - spreadPx - tickLen, cy), Offset(cx - spreadPx, cy), strokeW, StrokeCap.Round)
                        drawLine(col, Offset(cx + spreadPx, cy), Offset(cx + spreadPx + tickLen, cy), strokeW, StrokeCap.Round)
                    }

                    // Center micro pip for unarmed/interaction or faint hip center dot
                    val pipAlpha = if (hasPrompt) 0.95f else (0.55f * crosshairAlpha).coerceAtLeast(0.10f)
                    drawCircle(
                        color = (if (hasPrompt) BioCoreAmberBright else BoneParchment).copy(alpha = pipAlpha),
                        radius = if (hasPrompt) 2.8f * density else 1.8f * density,
                        center = Offset(cx, cy)
                    )
                }

                if (hud.crosshairPrompt != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = JungleAbyss.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BioCoreAmber.copy(alpha = 0.72f))
                    ) {
                        Text(
                            text = hud.crosshairPrompt,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = BioCoreAmberBright,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // 4. Top Landscape Tactical Bar (Safe-area padded, proportional width weighting)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = (10f * uiScale).dp, vertical = (6f * uiScale).dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Left Sector, HP/Stamina Bars, FPS/FrameGen Telemetry & Objective
            Surface(
                color = JungleAbyss.copy(alpha = 0.74f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SteelBorder.copy(alpha = 0.8f)),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = (430f * uiScale).dp)
                    .alpha(0.55f + 0.45f * controlsAlpha)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${hud.levelCode} // ${hud.levelTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BioCoreAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!isCompactWidth) {
                            Text(
                                text = "TAPES ${hud.discoveredLogsCount}/9",
                                style = MaterialTheme.typography.labelSmall,
                                color = FernSage
                            )
                        }
                        if (showFpsCounter) {
                            val genShort = when (frameGenMode) {
                                FrameGenMode.OFF -> ""
                                FrameGenMode.INTERPOLATED_2X -> " • 2X GEN"
                                FrameGenMode.ADAPTIVE_SMOOTH -> " • ADPT GEN"
                                FrameGenMode.ULTRA_3X -> " • 3X GEN"
                            }
                            Text(
                                text = if (hud.frameGenActive) "${hud.displayFps} FPS$genShort" else "${hud.displayFps} FPS",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = FernSage,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Health & Stamina Bars
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val hpFrac = (hud.hp / 100f).coerceIn(0f, 1f)
                        val hpColor = when {
                            hud.hp > 55f -> FernSage
                            hud.hp > 25f -> BioCoreAmber
                            else -> VitalCrimson
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("HP", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = hpColor)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(JungleSurface)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(hpFrac)
                                        .height(6.dp)
                                        .background(hpColor)
                                )
                            }
                        }

                        val stamFrac = (hud.stamina / 100f).coerceIn(0f, 1f)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(0.85f)
                        ) {
                            Text("STM", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = BioCoreAmberBright)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(JungleSurface)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(stamFrac)
                                        .height(6.dp)
                                        .background(if (hud.isSprinting) BioCoreAmberBright else BioCoreAmber.copy(alpha = 0.85f))
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = hud.objectiveText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = if (isCompactWidth) 11.sp else 12.sp),
                        color = BoneParchment,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right Loadout Telemetry, Keycards, Medkits & Pause Button
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top,
                modifier = Modifier.alpha(controlsAlpha)
            ) {
                Surface(
                    color = JungleAbyss.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SteelBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val activeLabel = when {
                                hud.carryingPropName != null -> "CARRY: ${hud.carryingPropName.uppercase()}"
                                hud.holdingName != null -> hud.holdingName.uppercase()
                                else -> "UNARMED"
                            }
                            Text(
                                text = activeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (hud.holdingName != null || hud.carryingPropName != null) BioCoreAmberBright else SlateMist,
                                maxLines = 1
                            )
                            if (hud.holdingIsFirearm) {
                                Text(
                                    text = "${hud.heldAmmo}/${hud.heldReserveAmmo}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (hud.heldAmmo == 0) VitalCrimson else BoneParchment
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (hud.stowedName != null) {
                                Text(
                                    text = "SLUNG: ${hud.stowedName.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = FernSage,
                                    maxLines = 1
                                )
                            }
                            if (hud.hasBlueCard) {
                                MiniBadge("BLUE", XboxBlue)
                            }
                            if (hud.hasRedCard) {
                                MiniBadge("RED", XboxRed)
                            }
                            MiniBadge("MED x${hud.medkits}", if (hud.medkits > 0) FernSage else SlateMist.copy(alpha = 0.55f))
                        }
                    }
                }

                IconButton(
                    onClick = {
                        touchTick++
                        if (controlsAlpha > 0.12f) onPauseClick()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(JungleSurface.copy(alpha = 0.82f))
                        .border(1.dp, SteelBorder, CircleShape)
                        .testTag("pause_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = "Pause Expedition",
                        tint = BoneParchment
                    )
                }
            }
        }

        // 5. Voice / Field Log Subtitle Banner
        AnimatedVisibility(
            visible = showSubtitles && hud.subtitleText.isNotBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = (66f * uiScale).dp, start = 20.dp, end = 20.dp)
        ) {
            Surface(
                color = JungleAbyss.copy(alpha = 0.86f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BioCoreAmber.copy(alpha = 0.5f)),
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Hearing,
                        contentDescription = "Audio subtitle",
                        tint = BioCoreAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = hud.subtitleText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoneParchment,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 6. Xbox-Style Dual-Stick Virtual Controller Overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = (12f * uiScale).dp, vertical = (8f * uiScale).dp)
                .alpha(controlsAlpha),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            // LEFT SIDE: LB (Heal) + LT (ADS Aim) over Left MOVE/SPRINT Thumbstick
            Column(
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy((8f * uiScale).dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy((6f * uiScale).dp)) {
                    XboxShoulderButton(
                        bumperTag = "LB",
                        label = "MED (${hud.medkits})",
                        accentColor = FernSage,
                        active = false,
                        heightDp = shoulderHeightDp,
                        testTag = "heal_button",
                        onClick = {
                            touchTick++
                            if (controlsAlpha > 0.12f) renderer.triggerHeal()
                        }
                    )

                    // LT: Smart ADS button — works both as Hold-to-Aim AND quick Tap-to-Toggle!
                    Box(
                        modifier = Modifier
                            .height(shoulderHeightDp)
                            .sizeIn(minWidth = 86.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (adsEffective) BioCoreAmber else JungleSurface.copy(alpha = 0.86f)
                            )
                            .border(
                                width = 1.5.dp,
                                color = if (adsEffective) BioCoreAmberBright else BioCoreAmber.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .testTag("ads_button")
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        touchTick++
                                        val startNs = System.nanoTime()
                                        adsPointerHeld = true
                                        pushContinuous()
                                        tryAwaitRelease()
                                        val heldMs = (System.nanoTime() - startNs) / 1_000_000L
                                        adsPointerHeld = false
                                        if (heldMs < 240L) {
                                            adsToggled = !adsToggled
                                        } else {
                                            adsToggled = false
                                        }
                                        pushContinuous()
                                    }
                                )
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "LT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (adsEffective) JungleAbyss else BioCoreAmberBright
                            )
                            Text(
                                text = if (adsEffective) "ADS ON" else "AIM",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (adsEffective) JungleAbyss else BoneParchment
                            )
                        }
                    }
                }

                VirtualStickPad(
                    sizeDp = stickSizeDp,
                    ringColor = if (sprintHeld) BioCoreAmberBright else SlateMist,
                    knobColor = BioCoreAmber,
                    label = if (sprintHeld) "SPRINT" else "LS · MOVE",
                    sprintHalo = sprintHeld,
                    testTag = "move_joystick",
                    onStickChanged = { x, y, _ ->
                        moveX = x
                        moveY = y
                        sprintHeld = y > 0.78f || hypot(x, y) > 0.90f
                        pushContinuous()
                    }
                )
            }

            // RIGHT SIDE: R (Reload) + RB (Bash/Throw) + RT (Hold/Tap Fire) over Xbox Diamond (A/B/X/Y) + Right Look Stick
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy((8f * uiScale).dp)
            ) {
                // Right Shoulder Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy((6f * uiScale).dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hud.holdingIsFirearm) {
                        XboxShoulderButton(
                            bumperTag = "R",
                            label = "RELOAD",
                            accentColor = BioCoreAmberBright,
                            active = hud.heldAmmo == 0,
                            heightDp = shoulderHeightDp,
                            testTag = "reload_button",
                            onClick = {
                                touchTick++
                                if (controlsAlpha > 0.12f) renderer.triggerReload()
                            }
                        )
                    }

                    XboxShoulderButton(
                        bumperTag = "RB",
                        label = if (hud.carryingPropName != null) "THROW" else "BASH",
                        accentColor = SlateMist,
                        active = false,
                        heightDp = shoulderHeightDp,
                        testTag = "bash_button",
                        onClick = {
                            touchTick++
                            if (controlsAlpha > 0.12f) renderer.triggerBashThrow()
                        }
                    )

                    // RT Trigger: Holdable continuous FIRE button
                    Box(
                        modifier = Modifier
                            .height(shoulderHeightDp)
                            .sizeIn(minWidth = 96.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    fireHeld -> VitalCrimson
                                    hud.holdingIsFirearm -> VitalCrimson.copy(alpha = 0.86f)
                                    else -> BioCoreAmber.copy(alpha = 0.90f)
                                }
                            )
                            .border(
                                width = 1.5.dp,
                                color = if (fireHeld) BoneParchment else Color.White.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .testTag("use_fire_button")
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        touchTick++
                                        fireHeld = true
                                        pushContinuous()
                                        tryAwaitRelease()
                                        fireHeld = false
                                        pushContinuous()
                                    }
                                )
                            }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "RT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = BoneParchment
                            )
                            Text(
                                text = if (hud.holdingIsFirearm) "FIRE" else "ATTACK",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                        }
                    }
                }

                // Bottom Right: Xbox Colored Face Diamond + Right LOOK/AIM Stick
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy((10f * uiScale).dp)
                ) {
                    XboxFaceDiamond(
                        spanDp = diamondSpanDp,
                        buttonSizeDp = faceBtnSizeDp,
                        isCrouching = hud.isCrouching,
                        onJump = {
                            touchTick++
                            if (controlsAlpha > 0.12f) renderer.triggerJump()
                        },
                        onCrouch = {
                            touchTick++
                            if (controlsAlpha > 0.12f) renderer.triggerCrouch()
                        },
                        onInteract = {
                            touchTick++
                            if (controlsAlpha > 0.12f) renderer.triggerInteract()
                        },
                        onSwap = {
                            touchTick++
                            if (controlsAlpha > 0.12f) renderer.triggerSwap()
                        }
                    )

                    VirtualStickPad(
                        sizeDp = stickSizeDp,
                        ringColor = FernSage,
                        knobColor = BioCoreAmberBright,
                        label = "RS · AIM",
                        sprintHalo = false,
                        testTag = "look_joystick",
                        onStickChanged = { x, y, _ ->
                            lookX = x
                            lookY = y
                            pushContinuous()
                        }
                    )
                }
            }
        }

        // 7. Sector Cleared / Victory / Defeat Overlay
        if (hud.levelCleared || hud.evacTriggered || hud.gameOver) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(JungleAbyss.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = JungleSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (hud.evacTriggered || hud.levelCleared) FernSage else VitalCrimson
                    ),
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(16.dp)
                        .widthIn(max = 520.dp)
                ) {
                    Column(
                        modifier = Modifier.padding((20f * uiScale).dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = when {
                                hud.evacTriggered -> "LOST WORLD ESCAPED"
                                hud.levelCleared -> "${hud.levelCode} CLEARED"
                                else -> "SIGNAL LOST"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (hud.evacTriggered || hud.levelCleared) BioCoreAmberBright else VitalCrimson,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = when {
                                hud.evacTriggered -> "Marcus Cole breached all 8 sectors and triggered the Summit Helipad evacuation beacon. Tapes recovered: ${hud.discoveredLogsCount}/9."
                                hud.levelCleared -> "${hud.levelTitle} complete. Carried weapons preserved and progress auto-saved. Predators neutralized: ${hud.dinosNeutralized}."
                                else -> "Marcus Cole fell in ${hud.levelTitle}. Use LT to Aim Down Sights, sprint with the left stick, and heal with LB Bio-Med."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = BoneParchment,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (hud.levelCleared && !hud.evacTriggered) {
                                Button(
                                    onClick = onNextLevelClick,
                                    colors = ButtonDefaults.buttonColors(containerColor = BioCoreAmber, contentColor = JungleAbyss),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("next_sector_button")
                                ) {
                                    Text("NEXT SECTOR", style = MaterialTheme.typography.labelLarge)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                                }
                            } else {
                                Button(
                                    onClick = onRestartClick,
                                    colors = ButtonDefaults.buttonColors(containerColor = BioCoreAmber, contentColor = JungleAbyss),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("end_restart_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (hud.evacTriggered) "NEW CAMPAIGN" else "RETRY SECTOR",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onExitToMenuClick,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("end_menu_button")
                            ) {
                                Text("MAIN MENU", style = MaterialTheme.typography.labelLarge, color = BoneParchment)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniBadge(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.65f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun XboxShoulderButton(
    bumperTag: String,
    label: String,
    accentColor: Color,
    active: Boolean,
    heightDp: Dp,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (active) accentColor else JungleSurface.copy(alpha = 0.85f),
        contentColor = if (active) JungleAbyss else BoneParchment,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, if (active) Color.White else accentColor.copy(alpha = 0.65f)),
        modifier = Modifier
            .height(heightDp)
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = bumperTag,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = if (active) JungleAbyss else accentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun XboxFaceDiamond(
    spanDp: Dp,
    buttonSizeDp: Dp,
    isCrouching: Boolean,
    onJump: () -> Unit,
    onCrouch: () -> Unit,
    onInteract: () -> Unit,
    onSwap: () -> Unit
) {
    val armOffset = (spanDp - buttonSizeDp) * 0.5f
    Box(
        modifier = Modifier.size(spanDp),
        contentAlignment = Alignment.Center
    ) {
        // Y (Top - Yellow): Weapon Swap
        XboxFaceButton(
            letter = "Y",
            subLabel = "SWAP",
            accent = XboxYellow,
            active = false,
            sizeDp = buttonSizeDp,
            testTag = "stow_button",
            onClick = onSwap,
            modifier = Modifier.offset(y = -armOffset)
        )
        // X (Left - Blue): Smart Interact / Grab / Drop / Switch / Card
        XboxFaceButton(
            letter = "X",
            subLabel = "USE",
            accent = XboxBlue,
            active = false,
            sizeDp = buttonSizeDp,
            testTag = "grab_drop_button",
            onClick = onInteract,
            modifier = Modifier.offset(x = -armOffset)
        )
        // B (Right - Red): Crouch
        XboxFaceButton(
            letter = "B",
            subLabel = if (isCrouching) "STND" else "CRCH",
            accent = XboxRed,
            active = isCrouching,
            sizeDp = buttonSizeDp,
            testTag = "crouch_button",
            onClick = onCrouch,
            modifier = Modifier.offset(x = armOffset)
        )
        // A (Bottom - Green): Jump
        XboxFaceButton(
            letter = "A",
            subLabel = "JUMP",
            accent = XboxGreen,
            active = false,
            sizeDp = buttonSizeDp,
            testTag = "jump_button",
            onClick = onJump,
            modifier = Modifier.offset(y = armOffset)
        )
    }
}

@Composable
private fun XboxFaceButton(
    letter: String,
    subLabel: String,
    accent: Color,
    active: Boolean,
    sizeDp: Dp,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) accent else JungleAbyss.copy(alpha = 0.84f),
        border = BorderStroke(2.dp, if (active) Color.White else accent),
        modifier = modifier
            .size(sizeDp)
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = letter,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 16.sp
                ),
                color = if (active) JungleAbyss else accent
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 9.sp
                ),
                color = if (active) JungleAbyss else BoneParchment.copy(alpha = 0.90f)
            )
        }
    }
}

@Composable
private fun BloodSplatterOverlay(
    hp: Float,
    damageFlash: Float,
    severity: Float,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            BloodDark.copy(alpha = (severity * 0.45f).coerceIn(0f, 0.50f)),
                            BloodBright.copy(alpha = (severity * 0.68f).coerceIn(0f, 0.78f))
                        )
                    )
                )
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minDim = size.minDimension
            val flashBoost = damageFlash * 0.45f

            for (drop in ArterialDroplets) {
                val visibleFactor = (((drop.thresholdHp - hp) / 28f) + flashBoost).coerceIn(0f, 1f)
                if (visibleFactor <= 0.05f) continue

                val cx = drop.normX * w
                val cy = drop.normY * h
                val r = drop.radiusFrac * minDim * (0.75f + 0.4f * visibleFactor)
                val endX = cx + cos(drop.angleRad) * drop.streakLenFrac * minDim * visibleFactor
                val endY = cy + sin(drop.angleRad) * drop.streakLenFrac * minDim * visibleFactor
                val alpha = (0.68f * visibleFactor).coerceIn(0f, 0.84f)

                val dripPath = Path().apply {
                    moveTo(cx - r * 0.55f, cy)
                    quadraticTo(cx, cy + r * 0.65f, endX, endY)
                    quadraticTo(cx + r * 0.45f, cy + r * 0.4f, cx + r * 0.55f, cy)
                    close()
                }
                drawPath(path = dripPath, color = BloodDark.copy(alpha = alpha))
                drawCircle(
                    color = BloodBright.copy(alpha = alpha * 0.95f),
                    radius = r,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = VitalCrimson.copy(alpha = alpha * 0.55f),
                    radius = r * 0.42f,
                    center = Offset(cx - r * 0.25f, cy - r * 0.25f)
                )
            }
        }
    }
}

@Composable
private fun VirtualStickPad(
    sizeDp: Dp,
    ringColor: Color,
    knobColor: Color,
    label: String,
    sprintHalo: Boolean,
    testTag: String,
    onStickChanged: (Float, Float, Boolean) -> Unit
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        JungleSurface.copy(alpha = 0.70f),
                        JungleAbyss.copy(alpha = 0.62f)
                    )
                )
            )
            .testTag(testTag)
            .pointerInput(Unit) {
                val maxR = size.width * 0.36f
                val centerPt = Offset(size.width * 0.5f, size.height * 0.5f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId = down.id

                    fun updateFromPos(pos: Offset) {
                        val rel = pos - centerPt
                        val dist = hypot(rel.x, rel.y)
                        val clamped = if (dist > maxR) {
                            val a = atan2(rel.y, rel.x)
                            Offset(cos(a) * maxR, sin(a) * maxR)
                        } else rel
                        knobOffset = clamped
                        val normDist = (dist / maxR).coerceIn(0f, 1f)
                        if (normDist < 0.08f) {
                            onStickChanged(0f, 0f, true)
                        } else {
                            val scaled = ((normDist - 0.08f) / 0.92f).coerceIn(0f, 1f)
                            val dirX = clamped.x / dist.coerceAtLeast(0.001f)
                            val dirY = -clamped.y / dist.coerceAtLeast(0.001f)
                            onStickChanged(dirX * scaled, dirY * scaled, true)
                        }
                    }

                    try {
                        down.consume()
                        updateFromPos(down.position)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                                change.consume()
                                break
                            }
                            change.consume()
                            updateFromPos(change.position)
                        }
                    } finally {
                        knobOffset = Offset.Zero
                        onStickChanged(0f, 0f, false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.46f
            drawCircle(
                color = ringColor.copy(alpha = if (sprintHalo) 0.85f else 0.52f),
                radius = r,
                style = Stroke(width = (if (sprintHalo) 3.dp else 2.dp).toPx())
            )
            // Subtle directional crosshair guides
            drawLine(
                color = ringColor.copy(alpha = 0.22f),
                start = Offset(center.x - r * 0.72f, center.y),
                end = Offset(center.x + r * 0.72f, center.y),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = ringColor.copy(alpha = 0.22f),
                start = Offset(center.x, center.y - r * 0.72f),
                end = Offset(center.x, center.y + r * 0.72f),
                strokeWidth = 1.dp.toPx()
            )
            // Concave Xbox-style thumbstick cap
            val capCenter = center + knobOffset
            val capR = size.minDimension * 0.20f
            drawCircle(
                color = Color.Black.copy(alpha = 0.45f),
                radius = capR + 2.dp.toPx(),
                center = capCenter + Offset(0f, 2.dp.toPx())
            )
            drawCircle(
                color = Color(0xFF2B3238),
                radius = capR,
                center = capCenter
            )
            drawCircle(
                color = knobColor.copy(alpha = 0.88f),
                radius = capR * 0.88f,
                center = capCenter,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = Color(0xFF1A1F24),
                radius = capR * 0.52f,
                center = capCenter
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
            color = if (sprintHalo) BioCoreAmberBright else BoneParchment.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 5.dp)
        )
    }
}
