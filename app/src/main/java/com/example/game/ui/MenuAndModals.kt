package com.example.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.Hearing
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.data.FrameGenMode
import com.example.game.data.GameSettings
import com.example.game.data.GraphicsQuality
import com.example.game.data.ResolutionScale
import com.example.game.data.SaveSlotSummary
import com.example.game.data.TargetFpsMode
import com.example.game.physics.LevelCatalog
import com.example.ui.theme.BioCoreAmber
import com.example.ui.theme.BioCoreAmberBright
import com.example.ui.theme.BoneParchment
import com.example.ui.theme.FernSage
import com.example.ui.theme.JungleAbyss
import com.example.ui.theme.JungleSurface
import com.example.ui.theme.JungleSurfaceElevated
import com.example.ui.theme.SlateMist
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VitalCrimson

@Composable
fun TitleMenuScreen(
    hasActiveSession: Boolean,
    onEnterIsland: () -> Unit,
    onResume: () -> Unit,
    onOpenSaveLoad: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenManual: () -> Unit,
    onOpenSettings: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wideLandscape = maxWidth >= 560.dp
        val compactHeight = maxHeight < 420.dp

        Image(
            painter = painterResource(id = R.drawable.img_island_backdrop_1796534694886),
            contentDescription = "Isla Perdita overgrown coast",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            JungleAbyss.copy(alpha = 0.90f),
                            JungleAbyss.copy(alpha = 0.72f),
                            JungleAbyss.copy(alpha = 0.92f)
                        )
                    )
                )
        )

        if (wideLandscape) {
            // Ergonomic 2-column landscape dashboard so the entire menu fits without clipping on phones & tablets
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = if (compactHeight) 18.dp else 28.dp, vertical = if (compactHeight) 12.dp else 20.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .widthIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        color = JungleSurface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BioCoreAmber.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = "BIOCORE SITE ZERO // 8-SECTOR SURVIVAL FPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = BioCoreAmberBright,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(if (compactHeight) 10.dp else 14.dp))
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = if (compactHeight) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayLarge,
                        color = BoneParchment
                    )
                    Text(
                        text = stringResource(R.string.game_subtitle),
                        style = MaterialTheme.typography.titleMedium,
                        color = BioCoreAmber
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Fight from Sector 01 Beachhead to the Summit Helipad with modern ADS gunplay, realistic weapon ballistics, Xbox dual-stick controls, and articulated dinosaur ragdoll physics.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMist
                    )
                }

                TitleCommandCard(
                    hasActiveSession = hasActiveSession,
                    compactHeight = compactHeight,
                    onEnterIsland = onEnterIsland,
                    onResume = onResume,
                    onOpenChapters = onOpenChapters,
                    onOpenSaveLoad = onOpenSaveLoad,
                    onOpenManual = onOpenManual,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier
                        .weight(0.9f)
                        .widthIn(max = 400.dp)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = MaterialTheme.typography.headlineLarge,
                        color = BoneParchment,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.game_subtitle),
                        style = MaterialTheme.typography.titleMedium,
                        color = BioCoreAmber
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                TitleCommandCard(
                    hasActiveSession = hasActiveSession,
                    compactHeight = compactHeight,
                    onEnterIsland = onEnterIsland,
                    onResume = onResume,
                    onOpenChapters = onOpenChapters,
                    onOpenSaveLoad = onOpenSaveLoad,
                    onOpenManual = onOpenManual,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp)
                )
            }
        }
    }
}

@Composable
private fun TitleCommandCard(
    hasActiveSession: Boolean,
    compactHeight: Boolean,
    onEnterIsland: () -> Unit,
    onResume: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenSaveLoad: () -> Unit,
    onOpenManual: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val btnHeight = if (compactHeight) 48.dp else 50.dp
    Surface(
        color = JungleSurface.copy(alpha = 0.92f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SteelBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(if (compactHeight) 14.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(if (compactHeight) 8.dp else 10.dp)
        ) {
            if (hasActiveSession) {
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = BioCoreAmber, contentColor = JungleAbyss),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(btnHeight)
                        .testTag("menu_resume_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.btn_continue), style = MaterialTheme.typography.labelLarge)
                }
            }

            Button(
                onClick = onEnterIsland,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (hasActiveSession) FernSage else BioCoreAmber,
                    contentColor = JungleAbyss
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(btnHeight)
                    .testTag("menu_start_button")
            ) {
                Icon(Icons.Filled.Explore, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.btn_new_expedition), style = MaterialTheme.typography.labelLarge)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenChapters,
                    border = BorderStroke(1.dp, SteelBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("menu_chapters_button")
                ) {
                    Icon(Icons.Filled.Map, contentDescription = null, tint = BioCoreAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("SECTORS", style = MaterialTheme.typography.labelMedium, color = BoneParchment, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenSaveLoad,
                    border = BorderStroke(1.dp, SteelBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("menu_saveload_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = FernSage, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("LOAD", style = MaterialTheme.typography.labelMedium, color = BoneParchment, maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenManual,
                    border = BorderStroke(1.dp, SteelBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("menu_manual_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = BioCoreAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("MANUAL", style = MaterialTheme.typography.labelMedium, color = BoneParchment, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    border = BorderStroke(1.dp, SteelBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("menu_settings_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, tint = SlateMist, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("OPTIONS", style = MaterialTheme.typography.labelMedium, color = BoneParchment, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun PauseOverlayModal(
    onResume: () -> Unit,
    onOpenSaveLoad: () -> Unit,
    onRestart: () -> Unit,
    onOpenManual: () -> Unit,
    onOpenSettings: () -> Unit,
    onExitToMenu: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(JungleAbyss.copy(alpha = 0.82f)),
        contentAlignment = Alignment.Center
    ) {
        val compactHeight = maxHeight < 440.dp
        Surface(
            color = JungleSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, BioCoreAmber.copy(alpha = 0.65f)),
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp)
                .widthIn(max = if (compactHeight) 560.dp else 410.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(if (compactHeight) 16.dp else 20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "EXPEDITION PAUSED",
                    style = MaterialTheme.typography.headlineMedium,
                    color = BioCoreAmberBright
                )

                if (compactHeight) {
                    // 2-column compact landscape grid so all pause actions stay comfortably visible
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onResume,
                            colors = ButtonDefaults.buttonColors(containerColor = BioCoreAmber, contentColor = JungleAbyss),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pause_resume_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("RESUME", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = onOpenSaveLoad,
                            colors = ButtonDefaults.buttonColors(containerColor = FernSage, contentColor = JungleAbyss),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pause_saveload_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SAVE / LOAD", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onRestart,
                            border = BorderStroke(1.dp, SteelBorder),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pause_restart_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = FernSage)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("RESTART", style = MaterialTheme.typography.labelLarge, color = BoneParchment)
                        }
                        OutlinedButton(
                            onClick = onOpenManual,
                            border = BorderStroke(1.dp, SteelBorder),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pause_manual_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = BioCoreAmber)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("MANUAL", style = MaterialTheme.typography.labelLarge, color = BoneParchment)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenSettings,
                            border = BorderStroke(1.dp, SteelBorder),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pause_settings_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = null, tint = SlateMist)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("OPTIONS", style = MaterialTheme.typography.labelLarge, color = BoneParchment)
                        }
                        OutlinedButton(
                            onClick = onExitToMenu,
                            border = BorderStroke(1.dp, SteelBorder),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pause_exit_button")
                        ) {
                            Text("MAIN MENU", style = MaterialTheme.typography.labelLarge, color = SlateMist)
                        }
                    }
                } else {
                    Button(
                        onClick = onResume,
                        colors = ButtonDefaults.buttonColors(containerColor = BioCoreAmber, contentColor = JungleAbyss),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_resume_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("RESUME", style = MaterialTheme.typography.labelLarge)
                    }

                    Button(
                        onClick = onOpenSaveLoad,
                        colors = ButtonDefaults.buttonColors(containerColor = FernSage, contentColor = JungleAbyss),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_saveload_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SAVE / LOAD GAME", style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = onRestart,
                        border = BorderStroke(1.dp, SteelBorder),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_restart_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = FernSage)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("RESTART SECTOR", style = MaterialTheme.typography.labelLarge, color = BoneParchment)
                    }

                    OutlinedButton(
                        onClick = onOpenManual,
                        border = BorderStroke(1.dp, SteelBorder),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_manual_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = BioCoreAmber)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("COMBAT & CONTROLS MANUAL", style = MaterialTheme.typography.labelLarge, color = BoneParchment)
                    }

                    OutlinedButton(
                        onClick = onOpenSettings,
                        border = BorderStroke(1.dp, SteelBorder),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_settings_button")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = SlateMist)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GRAPHICS & OPTIONS", style = MaterialTheme.typography.labelLarge, color = BoneParchment)
                    }

                    OutlinedButton(
                        onClick = onExitToMenu,
                        border = BorderStroke(1.dp, SteelBorder),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_exit_button")
                    ) {
                        Text("RETURN TO TITLE", style = MaterialTheme.typography.labelLarge, color = SlateMist)
                    }
                }
            }
        }
    }
}

@Composable
fun SaveLoadScreen(
    canSaveCurrent: Boolean,
    slots: List<SaveSlotSummary>,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit,
    onBack: () -> Unit
) {
    var statusBanner by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JungleAbyss)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp).testTag("saveload_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BioCoreAmber)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text("EXPEDITION SAVE / LOAD", style = MaterialTheme.typography.headlineMedium, color = BoneParchment)
        }

        if (statusBanner != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = FernSage.copy(alpha = 0.22f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, FernSage)
            ) {
                Text(
                    text = statusBanner!!,
                    style = MaterialTheme.typography.labelMedium,
                    color = BoneParchment,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            for (slot in slots) {
                val isAuto = slot.slotIndex == 0
                Surface(
                    color = JungleSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (slot.exists) BioCoreAmber.copy(alpha = 0.45f) else SteelBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAuto) "AUTO-SAVE ARCHIVE" else "EXPEDITION SLOT 0${slot.slotIndex}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isAuto) FernSage else BioCoreAmber
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            if (slot.exists) {
                                Text(
                                    text = "${slot.sectorCode} // ${slot.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BoneParchment
                                )
                                Text(
                                    text = "HP ${slot.hp.toInt()}% • Tapes ${slot.logsFound} • ${slot.timestampText}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SlateMist
                                )
                            } else {
                                Text("Empty Expedition Record", style = MaterialTheme.typography.bodyMedium, color = SlateMist)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (canSaveCurrent && !isAuto) {
                                Button(
                                    onClick = {
                                        onSaveSlot(slot.slotIndex)
                                        statusBanner = "Saved progress to Slot 0${slot.slotIndex}"
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BioCoreAmber, contentColor = JungleAbyss),
                                    modifier = Modifier.height(48.dp).testTag("save_slot_${slot.slotIndex}")
                                ) {
                                    Text("SAVE", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (slot.exists) {
                                Button(
                                    onClick = { onLoadSlot(slot.slotIndex) },
                                    colors = ButtonDefaults.buttonColors(containerColor = FernSage, contentColor = JungleAbyss),
                                    modifier = Modifier.height(48.dp).testTag("load_slot_${slot.slotIndex}")
                                ) {
                                    Text("LOAD", style = MaterialTheme.typography.labelSmall)
                                }
                                if (!isAuto) {
                                    IconButton(
                                        onClick = { onDeleteSlot(slot.slotIndex) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete save", tint = VitalCrimson)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChaptersScreen(
    unlockedMaxIndex: Int,
    onSelectChapter: (Int) -> Unit,
    onBack: () -> Unit
) {
    var sandboxUnlockAll by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JungleAbyss)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().widthIn(max = 820.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp).testTag("chapters_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BioCoreAmber)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("ISLAND SECTORS (8)", style = MaterialTheme.typography.headlineMedium, color = BoneParchment)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("UNLOCK ALL", style = MaterialTheme.typography.labelSmall, color = SlateMist)
                Spacer(modifier = Modifier.width(6.dp))
                Switch(
                    checked = sandboxUnlockAll,
                    onCheckedChange = { sandboxUnlockAll = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = JungleAbyss, checkedTrackColor = BioCoreAmber)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            for (level in LevelCatalog.levels) {
                val unlocked = sandboxUnlockAll || level.index <= unlockedMaxIndex
                Surface(
                    color = JungleSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (unlocked) BioCoreAmber.copy(alpha = 0.45f) else SteelBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(level.code, style = MaterialTheme.typography.labelSmall, color = BioCoreAmber)
                            Text(level.title, style = MaterialTheme.typography.titleMedium, color = BoneParchment)
                            Text(
                                text = level.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMist,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        if (unlocked) {
                            Button(
                                onClick = { onSelectChapter(level.index) },
                                colors = ButtonDefaults.buttonColors(containerColor = BioCoreAmber, contentColor = JungleAbyss),
                                modifier = Modifier.height(48.dp).testTag("chapter_play_${level.index}")
                            ) {
                                Text("DEPLOY", style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = SlateMist)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FieldManualScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JungleAbyss)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().widthIn(max = 820.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp).testTag("manual_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BioCoreAmber)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text("COMBAT & SURVIVAL MANUAL", style = MaterialTheme.typography.headlineMedium, color = BoneParchment)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ManualCard(
                icon = Icons.Outlined.SportsEsports,
                title = "XBOX VIRTUAL FPS CONTROLS",
                body = "Use the Left Stick (LS) to move and push forward to Sprint. Aim with the Right Stick (RS) or swipe anywhere on the screen. Tap A (Green) to Jump, B (Red) to Crouch, X (Blue) to Equip/Carry/Interact/Swipe Keycards, and Y (Yellow) to Swap between your primary and slung weapons."
            )
            ManualCard(
                icon = Icons.Outlined.GpsFixed,
                title = "HIP-FIRE & AIM DOWN SIGHTS (LT / RT)",
                body = "Hip-fire instantly with RT using the dynamic crosshair, or tap/hold LT (AIM) to raise Marcus's weapon to eye level and aim cleanly through 3D glowing tritium sights and red-dot reflex optics. Press R to reload from reserve ammo and RB to Melee Bash or Throw heavy crates/barrels."
            )
            ManualCard(
                icon = Icons.Outlined.FavoriteBorder,
                title = "SURVIVAL VITALS, BIO-MED & PHYSICS PUZZLES",
                body = "Press LB to inject a collected Bio-Med stim when wounded. Carry Supply Crates or Fuel Drums with X and throw them with RB onto pressure plates or shoot padlocks to breach locked BioCore gates. Watch for falling injuries and listen for raptor pack calls."
            )
            ManualCard(
                icon = Icons.Outlined.Layers,
                title = "8-SECTOR CAMPAIGN & ARTICULATED RAGDOLLS",
                body = "Advance from Sector 01 Beachhead through Jungle Road, Industrial Ravine, Solaris Town, BioCore Labs, The Ascent, Mount Perdita, and Summit Helipad. Predators react to inertia, terrain slopes, and transition into multi-bone ragdoll physics when neutralized."
            )
            ManualCard(
                icon = Icons.Outlined.Hearing,
                title = "FRAME GENERATION FOR EVERY ANDROID DEVICE",
                body = "All textures, maps, models, and audio are pre-baked for maximum efficiency on any Android GPU. Enable 2X Motion Interp or 3X Budget Boost in Options to multiply smooth frame rates on budget hardware."
            )
        }
    }
}

@Composable
private fun ManualCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    Surface(
        color = JungleSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SteelBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Surface(
                color = JungleSurfaceElevated,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = BioCoreAmber)
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = BioCoreAmberBright)
                Spacer(modifier = Modifier.height(4.dp))
                Text(body, style = MaterialTheme.typography.bodyMedium, color = BoneParchment.copy(alpha = 0.9f))
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JungleAbyss)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().widthIn(max = 820.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp).testTag("settings_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BioCoreAmber)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text("GRAPHICS, FRAME GEN & OPTIONS", style = MaterialTheme.typography.headlineMedium, color = BoneParchment)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. GRAPHICS QUALITY & HARDWARE PRESETS
            Surface(
                color = JungleSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, SteelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("GRAPHICS ENGINE & HARDWARE PRESETS", style = MaterialTheme.typography.labelLarge, color = BioCoreAmberBright)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onUpdate {
                                    it.copy(
                                        graphicsQuality = GraphicsQuality.LOW,
                                        resolutionScale = ResolutionScale.SCALE_65,
                                        particlesAndFlash = false,
                                        targetFps = TargetFpsMode.FPS_60,
                                        frameGenMode = FrameGenMode.ULTRA_3X
                                    )
                                }
                            },
                            border = BorderStroke(1.dp, FernSage.copy(alpha = 0.7f)),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("preset_ultralite")
                        ) {
                            Text("BUDGET 3X", style = MaterialTheme.typography.labelSmall, color = FernSage, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                onUpdate {
                                    it.copy(
                                        graphicsQuality = GraphicsQuality.MEDIUM,
                                        resolutionScale = ResolutionScale.SCALE_85,
                                        particlesAndFlash = true,
                                        targetFps = TargetFpsMode.FPS_60,
                                        frameGenMode = FrameGenMode.INTERPOLATED_2X
                                    )
                                }
                            },
                            border = BorderStroke(1.dp, BioCoreAmber.copy(alpha = 0.7f)),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("preset_balanced")
                        ) {
                            Text("BALANCED", style = MaterialTheme.typography.labelSmall, color = BioCoreAmber, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                onUpdate {
                                    it.copy(
                                        graphicsQuality = GraphicsQuality.HIGH,
                                        resolutionScale = ResolutionScale.SCALE_100,
                                        particlesAndFlash = true,
                                        targetFps = TargetFpsMode.FPS_MAX,
                                        frameGenMode = FrameGenMode.ADAPTIVE_SMOOTH
                                    )
                                }
                            },
                            border = BorderStroke(1.dp, SteelBorder),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("preset_max")
                        ) {
                            Text("ULTRA 120Hz", style = MaterialTheme.typography.labelSmall, color = BoneParchment, maxLines = 1)
                        }
                    }

                    SelectorChipsRow(
                        title = "Terrain & Mesh Detail",
                        options = GraphicsQuality.entries.map { it to it.label },
                        selected = settings.graphicsQuality,
                        onSelect = { q -> onUpdate { it.copy(graphicsQuality = q) } }
                    )

                    SelectorChipsRow(
                        title = "Internal Render Preset",
                        options = ResolutionScale.entries.map { it to it.label },
                        selected = settings.resolutionScale,
                        onSelect = { r -> onUpdate { it.copy(resolutionScale = r) } }
                    )

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Fog & Draw Visibility", style = MaterialTheme.typography.bodyLarge, color = BoneParchment)
                            Text(
                                text = "${(settings.fogDistanceFactor * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = BioCoreAmber
                            )
                        }
                        Slider(
                            value = settings.fogDistanceFactor,
                            onValueChange = { v -> onUpdate { it.copy(fogDistanceFactor = v) } },
                            valueRange = 0.65f..1.45f,
                            colors = SliderDefaults.colors(thumbColor = BioCoreAmber, activeTrackColor = BioCoreAmber)
                        )
                    }

                    SettingToggleRow("Dynamic Muzzle Flash & Blood Spray Particles", settings.particlesAndFlash) { checked ->
                        onUpdate { it.copy(particlesAndFlash = checked) }
                    }
                }
            }

            // 2. FRAME GENERATION & TARGET FPS
            Surface(
                color = JungleSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, FernSage.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("FRAME GENERATION & REFRESH RATE", style = MaterialTheme.typography.labelLarge, color = FernSage)

                    SelectorChipsRow(
                        title = "Motion Frame Generation",
                        options = FrameGenMode.entries.map { it to it.label },
                        selected = settings.frameGenMode,
                        onSelect = { fg -> onUpdate { it.copy(frameGenMode = fg) } }
                    )

                    SelectorChipsRow(
                        title = "Target Frame Rate Cap",
                        options = TargetFpsMode.entries.map { it to it.label },
                        selected = settings.targetFps,
                        onSelect = { fps -> onUpdate { it.copy(targetFps = fps) } }
                    )

                    SettingToggleRow("Live FPS & Frame Gen Telemetry", settings.showFpsCounter) { checked ->
                        onUpdate { it.copy(showFpsCounter = checked) }
                    }
                }
            }

            // 3. CONTROLS & AUDIO
            Surface(
                color = JungleSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, SteelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("CONTROLS & AUDIO", style = MaterialTheme.typography.labelLarge, color = BioCoreAmberBright)

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Look & ADS Aim Sensitivity", style = MaterialTheme.typography.bodyLarge, color = BoneParchment)
                            Text(
                                text = String.format("%.1fx", settings.lookSensitivity),
                                style = MaterialTheme.typography.labelLarge,
                                color = BioCoreAmber
                            )
                        }
                        Slider(
                            value = settings.lookSensitivity,
                            onValueChange = { v -> onUpdate { it.copy(lookSensitivity = v) } },
                            valueRange = 0.5f..2.0f,
                            colors = SliderDefaults.colors(thumbColor = BioCoreAmber, activeTrackColor = BioCoreAmber)
                        )
                    }

                    SettingToggleRow("Auto-Hide Controls After 5s Idle", settings.autoHideControls) { checked ->
                        onUpdate { it.copy(autoHideControls = checked) }
                    }
                    SettingToggleRow("Invert Look Y-Axis", settings.invertY) { checked ->
                        onUpdate { it.copy(invertY = checked) }
                    }
                    SettingToggleRow("Menu Theme Music", settings.musicEnabled) { checked ->
                        onUpdate { it.copy(musicEnabled = checked) }
                    }
                    SettingToggleRow("Island Ambience, Wind & Wildlife", settings.ambienceEnabled) { checked ->
                        onUpdate { it.copy(ambienceEnabled = checked) }
                    }
                    SettingToggleRow("Gunshots, Reloads, Dinosaurs & Pain Audio", settings.sfxEnabled) { checked ->
                        onUpdate { it.copy(sfxEnabled = checked) }
                    }
                    SettingToggleRow("Voice Logs & Radio Speech", settings.voiceEnabled) { checked ->
                        onUpdate { it.copy(voiceEnabled = checked) }
                    }
                    SettingToggleRow("Tactile Weapon & Impact Haptics", settings.hapticsEnabled) { checked ->
                        onUpdate { it.copy(hapticsEnabled = checked) }
                    }
                    SettingToggleRow("Field Log Subtitles", settings.showSubtitles) { checked ->
                        onUpdate { it.copy(showSubtitles = checked) }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> SelectorChipsRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = BoneParchment)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                Surface(
                    onClick = { onSelect(value) },
                    color = if (isSelected) BioCoreAmber else JungleSurfaceElevated,
                    contentColor = if (isSelected) JungleAbyss else BoneParchment,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isSelected) BioCoreAmberBright else SteelBorder),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = BoneParchment, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = JungleAbyss,
                checkedTrackColor = BioCoreAmber,
                uncheckedThumbColor = SlateMist,
                uncheckedTrackColor = JungleSurfaceElevated
            )
        )
    }
}
