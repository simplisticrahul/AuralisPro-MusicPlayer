package com.auralis.music.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auralis.music.audio.AudioVisualizerState
import com.auralis.music.data.RepeatMode
import com.auralis.music.data.Song
import com.auralis.music.data.formatDuration
import com.auralis.music.ui.MainUiState
import com.auralis.music.ui.components.ArtworkImage
import com.auralis.music.ui.components.SpectrumVisualizer
import com.auralis.music.ui.components.StatusPill
import com.auralis.music.ui.theme.AuralisColors
import com.auralis.music.ui.theme.LocalDynamicAccent
import java.util.Locale

@Composable
fun NowPlayingScreen(
    song: Song,
    state: MainUiState,
    onCollapse: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenSoundLab: () -> Unit,
    onOpenQueue: () -> Unit,
    onInspectSong: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSpeed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalDynamicAccent.current
    val visualizer by AudioVisualizerState.snapshot.collectAsState()
    val isFavorite = song.id in state.favoriteIds
    val coverScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1.0f else 0.92f,
        animationSpec = tween(durationMillis = 360),
        label = "coverScale"
    )

    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }
    val dur = state.durationMs.coerceAtLeast(song.durationMs).coerceAtLeast(1L)
    val progress = if (isSeeking) seekFraction else (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accent.primary.copy(alpha = 0.28f),
                        Color(0xFF0A0F1B),
                        accent.secondary.copy(alpha = 0.16f),
                        AuralisColors.Background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCollapse) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Collapse", tint = AuralisColors.TextPrimary, modifier = Modifier.size(30.dp))
                }
                StatusPill(
                    text = if (state.dspConfig.enabled) "Spatial ${state.dspConfig.spatialMode.displayName} • EQ" else "Direct Bypass",
                    icon = Icons.Rounded.GraphicEq,
                    tint = if (state.dspConfig.enabled) accent.primary else AuralisColors.TextMuted,
                    onClick = onOpenSoundLab
                )
                IconButton(onClick = onInspectSong) {
                    Icon(Icons.Rounded.HighQuality, contentDescription = "Audio info", tint = AuralisColors.TextPrimary, modifier = Modifier.size(24.dp))
                }
            }

            Spacer(modifier = Modifier.weight(0.5f))

            // Elevated Artwork with Ambient Glow Halo
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .aspectRatio(1f)
                    .scale(coverScale),
                contentAlignment = Alignment.Center
            ) {
                ArtworkImage(
                    artworkUri = song.albumArtUri,
                    seed = song.title + song.artist,
                    modifier = Modifier
                        .fillMaxSize()
                        .shadow(
                            elevation = 32.dp,
                            shape = RoundedCornerShape(30.dp),
                            ambientColor = accent.primary,
                            spotColor = accent.secondary
                        )
                        .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(30.dp)),
                    shape = RoundedCornerShape(30.dp),
                    iconSize = 84.dp,
                    useVinylIcon = true
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Real-time symmetrical audio spectrum visualizer
            SpectrumVisualizer(
                spectrum = visualizer.spectrum,
                isPlaying = state.isPlaying,
                height = 30.dp,
                modifier = Modifier.padding(horizontal = 6.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Song title, artist, hi-res badge, favorite
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = AuralisColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${song.artist} — ${song.album}",
                        color = AuralisColors.TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = song.qualityBadge,
                        color = if (song.isLossless) AuralisColors.Amber else accent.primary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background((if (song.isLossless) AuralisColors.Amber else accent.primary).copy(alpha = 0.14f))
                            .clickable { onInspectSong() }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) AuralisColors.Coral else AuralisColors.TextSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Seek Slider
            Slider(
                value = progress,
                onValueChange = {
                    isSeeking = true
                    seekFraction = it
                },
                onValueChangeFinished = {
                    isSeeking = false
                    onSeek((seekFraction * dur).toLong())
                },
                colors = SliderDefaults.colors(
                    thumbColor = accent.primary,
                    activeTrackColor = accent.primary,
                    inactiveTrackColor = Color(0x2AFFFFFF)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val shownPos = if (isSeeking) (seekFraction * dur).toLong() else state.positionMs
                Text(formatDuration(shownPos), color = AuralisColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Text(formatDuration(dur), color = AuralisColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Main Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffleEnabled) accent.primary else AuralisColors.TextMuted,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = AuralisColors.TextPrimary, modifier = Modifier.size(38.dp))
                }
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .shadow(20.dp, CircleShape, ambientColor = accent.primary, spotColor = accent.primary)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(accent.primary, accent.secondary)))
                        .clickable { onTogglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = Color(0xFF04070B),
                        modifier = Modifier.size(40.dp)
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = AuralisColors.TextPrimary, modifier = Modifier.size(38.dp))
                }
                IconButton(onClick = onCycleRepeat) {
                    val icon = if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                    Icon(
                        icon,
                        contentDescription = "Repeat",
                        tint = if (state.repeatMode != RepeatMode.OFF) accent.primary else AuralisColors.TextMuted,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.6f))

            // Utility Bottom Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x14FFFFFF))
                    .border(1.dp, AuralisColors.BorderHairline, RoundedCornerShape(20.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                UtilityAction(
                    icon = Icons.Rounded.Speed,
                    label = String.format(Locale.US, "%.2gx", state.playbackSpeed),
                    active = kotlin.math.abs(state.playbackSpeed - 1.0f) > 0.02f,
                    onClick = onOpenSpeed
                )
                UtilityAction(
                    icon = Icons.Rounded.Bedtime,
                    label = when {
                        state.sleepTimerRemainingSec != null -> "${(state.sleepTimerRemainingSec + 59) / 60}m"
                        state.sleepAtEndOfTrack -> "End"
                        else -> "Timer"
                    },
                    active = state.sleepTimerRemainingSec != null || state.sleepAtEndOfTrack,
                    onClick = onOpenSleepTimer
                )
                UtilityAction(
                    icon = Icons.Rounded.PlaylistAdd,
                    label = "Playlist",
                    active = false,
                    onClick = onAddToPlaylist
                )
                UtilityAction(
                    icon = Icons.Rounded.QueueMusic,
                    label = "Queue",
                    active = false,
                    onClick = onOpenQueue
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun UtilityAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val accent = LocalDynamicAccent.current
    val tint = if (active) accent.primary else AuralisColors.TextSecondary
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}
