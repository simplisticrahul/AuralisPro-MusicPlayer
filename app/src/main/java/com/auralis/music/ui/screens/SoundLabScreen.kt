package com.auralis.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auralis.music.audio.AudioVisualizerState
import com.auralis.music.audio.EqBands
import com.auralis.music.audio.EqPreset
import com.auralis.music.audio.SpatialMode
import com.auralis.music.ui.MainUiState
import com.auralis.music.ui.components.EqCurveCanvas
import com.auralis.music.ui.components.RotaryKnob
import com.auralis.music.ui.components.StatusPill
import com.auralis.music.ui.components.VuMeterBar
import com.auralis.music.ui.theme.AuralisColors
import com.auralis.music.ui.theme.LocalDynamicAccent
import java.util.Locale

@Composable
fun SoundLabScreen(
    state: MainUiState,
    bottomPadding: PaddingValues,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onSaveCustomPresetClick: () -> Unit,
    onSelectSpatialMode: (SpatialMode) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onResetBands: () -> Unit,
    onPreampChange: (Float) -> Unit,
    onBassPunchChange: (Float) -> Unit,
    onStereoWidthChange: (Float) -> Unit,
    onSurroundDepthChange: (Float) -> Unit,
    onVocalClarityChange: (Float) -> Unit,
    onToggleVolumeLeveler: (Boolean) -> Unit,
    onToggleLimiter: (Boolean) -> Unit,
    onToggleAutoHeadroom: (Boolean) -> Unit,
    onToggleBassMono: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalDynamicAccent.current
    val dsp = state.dspConfig
    val visualizer by AudioVisualizerState.snapshot.collectAsState()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = bottomPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Master DSP Power Switch
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sound Lab", color = AuralisColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "32-bit DSP • 10-Band EQ • Spatial 3D Surround",
                        color = AuralisColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (dsp.enabled) accent.primary else Color(0x18FFFFFF))
                            .border(
                                1.dp,
                                if (dsp.enabled) accent.primary else AuralisColors.BorderHairline,
                                CircleShape
                            )
                            .clickable { onToggleEnabled(!dsp.enabled) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.PowerSettingsNew,
                            contentDescription = "Toggle DSP",
                            tint = if (dsp.enabled) Color(0xFF04070B) else AuralisColors.TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Hardware capability & active preset status pills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = state.hardwareSpatialInfo.label,
                    icon = Icons.Rounded.SpatialAudio,
                    tint = if (state.hardwareSpatialInfo.supported) AuralisColors.Emerald else accent.primary
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onSaveCustomPresetClick, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save preset", tint = accent.primary, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onResetBands, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset EQ", tint = AuralisColors.TextSecondary, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Dolby-inspired 3D Spatial Listening Modes
        item {
            SectionCard(title = "SPATIAL 3D MODES", subtitle = "Immersive Atmos-inspired stereo room profiles") {
                val modes = SpatialMode.entries
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    modes.chunked(3).forEach { rowModes ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            rowModes.forEach { mode ->
                                val selected = dsp.spatialMode == mode && dsp.enabled
                                SpatialModeTile(
                                    mode = mode,
                                    selected = selected,
                                    accent = accent.primary,
                                    secondary = accent.secondary,
                                    onClick = { onSelectSpatialMode(mode) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interactive 10-Band EQ Curve + Live Spectrum Analyzer
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "LIVE FREQUENCY RESPONSE",
                        color = AuralisColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp
                    )
                    val effPre = dsp.effectivePreampDb()
                    Text(
                        text = String.format(Locale.US, "AUTO GAIN %+.1f dB", effPre),
                        color = accent.primary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                EqCurveCanvas(
                    bandsDb = dsp.bandsDb,
                    bassPunch = dsp.bassPunch,
                    vocalClarity = dsp.vocalClarity,
                    spectrum = visualizer.spectrum,
                    enabled = dsp.enabled,
                    onBandChange = onBandChange
                )
            }
        }

        // Preset Carousel
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.allPresets, key = { it.id }) { preset ->
                    val selected = dsp.activePresetId == preset.id
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) accent.primary else AuralisColors.SurfaceCard)
                            .border(
                                1.dp,
                                if (selected) Color.Transparent else AuralisColors.BorderHairline,
                                CircleShape
                            )
                            .clickable { onSelectPreset(preset) }
                            .padding(start = 14.dp, end = if (preset.isCustom) 8.dp else 14.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = preset.name,
                            color = if (selected) Color(0xFF04070B) else AuralisColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                        if (preset.isCustom) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Delete preset",
                                tint = if (selected) Color(0xFF04070B) else AuralisColors.TextMuted,
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable { onDeleteCustomPreset(preset.id) }
                            )
                        }
                    }
                }
            }
        }

        // 10-Band Precision Vertical Faders
        item {
            SectionCard(title = "10-BAND GRAPHIC EQ", subtitle = "Drag vertically • Double-tap band to reset") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val bands = dsp.clampedBands()
                    for (i in 0 until EqBands.BAND_COUNT) {
                        VerticalEqFader(
                            label = EqBands.LABELS[i],
                            gainDb = bands[i],
                            enabled = dsp.enabled,
                            accentPrimary = accent.primary,
                            accentSecondary = accent.secondary,
                            onChange = { onBandChange(i, it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Pro Acoustic Rotary Dials
        item {
            SectionCard(title = "ACOUSTIC ENHANCERS", subtitle = "Drag dial up/down • Double-tap to reset") {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        RotaryKnob(
                            label = "Bass Punch",
                            valueText = "${(dsp.bassPunch * 100).toInt()}%",
                            value = dsp.bassPunch,
                            valueRange = 0f..1f,
                            defaultValue = 0.30f,
                            accentColor = AuralisColors.Amber,
                            enabled = dsp.enabled,
                            onValueChange = onBassPunchChange
                        )
                        RotaryKnob(
                            label = "Stereo Width",
                            valueText = "${(dsp.stereoWidth * 100).toInt()}%",
                            value = dsp.stereoWidth,
                            valueRange = 0f..2f,
                            defaultValue = 1.0f,
                            accentColor = accent.primary,
                            enabled = dsp.enabled,
                            onValueChange = onStereoWidthChange
                        )
                        RotaryKnob(
                            label = "3D Surround",
                            valueText = "${(dsp.surroundDepth * 100).toInt()}%",
                            value = dsp.surroundDepth,
                            valueRange = 0f..1f,
                            defaultValue = 0.35f,
                            accentColor = accent.secondary,
                            enabled = dsp.enabled,
                            onValueChange = onSurroundDepthChange
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        RotaryKnob(
                            label = "Vocal Air",
                            valueText = "${(dsp.vocalClarity * 100).toInt()}%",
                            value = dsp.vocalClarity,
                            valueRange = 0f..1f,
                            defaultValue = 0.2f,
                            accentColor = AuralisColors.Emerald,
                            enabled = dsp.enabled,
                            onValueChange = onVocalClarityChange
                        )
                        RotaryKnob(
                            label = "Pre-Amp",
                            valueText = String.format(Locale.US, "%+.1fdB", dsp.preampDb),
                            value = dsp.preampDb,
                            valueRange = -12f..12f,
                            defaultValue = 0f,
                            accentColor = AuralisColors.Coral,
                            enabled = dsp.enabled,
                            onValueChange = onPreampChange
                        )
                    }
                }
            }
        }

        // Real-Time Stereo VU Meter
        item {
            SectionCard(title = "SIGNAL TELEMETRY", subtitle = "Real-time stereo L/R output energy") {
                VuMeterBar(
                    peakLeft = visualizer.peakLeft,
                    peakRight = visualizer.peakRight,
                    rmsLeft = visualizer.rmsLeft,
                    rmsRight = visualizer.rmsRight,
                    limiterGrDb = visualizer.limiterGainReductionDb
                )
            }
        }

        // Mastering Switches
        item {
            SectionCard(title = "STUDIO MASTERING", subtitle = "Clean headroom & balanced loudness") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MasteringToggle(
                        title = "Volume Leveler",
                        subtitle = "Broadcast RMS compressor keeps quiet songs punchy",
                        checked = dsp.volumeLeveler,
                        enabled = dsp.enabled,
                        accent = accent.primary,
                        onCheckedChange = onToggleVolumeLeveler
                    )
                    MasteringToggle(
                        title = "True-Peak Soft Limiter",
                        subtitle = "Prevents harsh clipping at -0.3 dBFS ceiling",
                        checked = dsp.limiterEnabled,
                        enabled = dsp.enabled,
                        accent = accent.primary,
                        onCheckedChange = onToggleLimiter
                    )
                    MasteringToggle(
                        title = "Auto-Headroom Guard",
                        subtitle = "Compensates preamp automatically when boosting EQ",
                        checked = dsp.autoHeadroom,
                        enabled = dsp.enabled,
                        accent = accent.primary,
                        onCheckedChange = onToggleAutoHeadroom
                    )
                    MasteringToggle(
                        title = "Bass Mono Coherence",
                        subtitle = "Keeps sub-bass (<140 Hz) tight while widening highs",
                        checked = dsp.bassMonoCoherence,
                        enabled = dsp.enabled,
                        accent = accent.primary,
                        onCheckedChange = onToggleBassMono
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(AuralisColors.SurfaceCard)
            .border(1.dp, AuralisColors.BorderHairline, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text(
                text = title,
                color = AuralisColors.TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp
            )
            Text(subtitle, color = AuralisColors.TextSecondary, fontSize = 11.sp)
        }
        content()
    }
}

@Composable
private fun SpatialModeTile(
    mode: SpatialMode,
    selected: Boolean,
    accent: Color,
    secondary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon: ImageVector = when (mode) {
        SpatialMode.OFF -> Icons.Rounded.Speaker
        SpatialMode.MUSIC -> Icons.Rounded.MusicNote
        SpatialMode.CINEMA -> Icons.Rounded.Movie
        SpatialMode.DYNAMIC -> Icons.Rounded.GraphicEq
        SpatialMode.VOICE -> Icons.Rounded.RecordVoiceOver
        SpatialMode.STUDIO -> Icons.Rounded.Tune
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) Brush.linearGradient(listOf(accent.copy(alpha = 0.25f), secondary.copy(alpha = 0.22f)))
                else Brush.linearGradient(listOf(Color(0x0DFFFFFF), Color(0x08FFFFFF)))
            )
            .border(
                1.dp,
                if (selected) accent.copy(alpha = 0.65f) else AuralisColors.BorderHairline,
                RoundedCornerShape(16.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 11.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = mode.displayName,
            tint = if (selected) accent else AuralisColors.TextSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = mode.displayName,
            color = if (selected) AuralisColors.TextPrimary else AuralisColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VerticalEqFader(
    label: String,
    gainDb: Float,
    enabled: Boolean,
    accentPrimary: Color,
    accentSecondary: Color,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val norm = ((gainDb - EqBands.MIN_GAIN_DB) / (EqBands.MAX_GAIN_DB - EqBands.MIN_GAIN_DB)).coerceIn(0f, 1f)
    val trackColor = if (enabled) accentPrimary else AuralisColors.TextMuted

    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (gainDb >= 0f) "+${gainDb.toInt()}" else "${gainDb.toInt()}",
            color = if (enabled && kotlin.math.abs(gainDb) >= 0.5f) trackColor else AuralisColors.TextMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val frac = (1f - (change.position.y / h)).coerceIn(0f, 1f)
                        val nextDb = EqBands.MIN_GAIN_DB + frac * (EqBands.MAX_GAIN_DB - EqBands.MIN_GAIN_DB)
                        onChange(nextDb)
                    }
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(onDoubleTap = { onChange(0f) })
                },
            contentAlignment = Alignment.Center
        ) {
            // Track background
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Color(0x1FFFFFFF))
            )
            // Filled bar from bottom (or center 0dB)
            val centerNorm = 0.5f
            val lowFrac = minOf(norm, centerNorm)
            val highFrac = maxOf(norm, centerNorm)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(5.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Spacer(modifier = Modifier.weight((1f - highFrac).coerceAtLeast(0.001f)))
                    Box(
                        modifier = Modifier
                            .weight((highFrac - lowFrac).coerceAtLeast(0.004f))
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        if (enabled) accentPrimary else AuralisColors.TextMuted,
                                        if (enabled) accentSecondary else AuralisColors.TextMuted
                                    )
                                )
                            )
                    )
                    Spacer(modifier = Modifier.weight(lowFrac.coerceAtLeast(0.001f)))
                }
            }
            // Thumb knob aligned at norm
            Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.weight((1f - norm).coerceAtLeast(0.001f)))
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0F1A))
                        .border(2.2.dp, trackColor, CircleShape)
                )
                Spacer(modifier = Modifier.weight(norm.coerceAtLeast(0.001f)))
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = AuralisColors.TextSecondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun MasteringToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x0AFFFFFF))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = if (enabled) AuralisColors.TextPrimary else AuralisColors.TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = AuralisColors.TextMuted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF04070B),
                checkedTrackColor = accent,
                uncheckedThumbColor = AuralisColors.TextMuted,
                uncheckedTrackColor = Color(0x26FFFFFF)
            )
        )
    }
}
