package com.auralis.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auralis.music.data.Song
import com.auralis.music.ui.MainUiState
import com.auralis.music.ui.components.ArtworkImage
import com.auralis.music.ui.components.StatusPill
import com.auralis.music.ui.theme.AuralisColors
import com.auralis.music.ui.theme.LocalDynamicAccent
import java.util.Calendar

@Composable
fun HomeScreen(
    state: MainUiState,
    bottomPadding: PaddingValues,
    onSongClick: (Song, List<Song>) -> Unit,
    onShuffleAll: () -> Unit,
    onOpenSoundLab: () -> Unit,
    onOpenLibrary: () -> Unit,
    onRescan: () -> Unit,
    onPlayMood: (List<Song>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onInspectSong: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalDynamicAccent.current
    val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "Good Morning"
        in 12..16 -> "Good Afternoon"
        in 17..21 -> "Good Evening"
        else -> "Late Night Hi-Fi"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 18.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header + Rescan
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = greeting,
                        color = AuralisColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Auralis Pro",
                        color = AuralisColors.TextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(20.dp),
                            color = accent.primary,
                            strokeWidth = 2.dp
                        )
                    }
                    IconButton(
                        onClick = onRescan,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0x14FFFFFF))
                            .border(1.dp, AuralisColors.BorderHairline, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Rescan songs",
                            tint = AuralisColors.TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Auto-scan live feedback pill
        item {
            AnimatedVisibility(visible = state.scanStatusMessage != null || state.allSongs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = state.scanStatusMessage ?: "${state.allSongs.size} songs indexed",
                        icon = Icons.Rounded.AutoAwesome,
                        tint = accent.primary,
                        onClick = onRescan
                    )
                    StatusPill(
                        text = if (state.dspConfig.enabled) "Spatial ${state.dspConfig.spatialMode.displayName}" else "DSP Bypassed",
                        icon = Icons.Rounded.SurroundSound,
                        tint = if (state.dspConfig.enabled) accent.secondary else AuralisColors.TextMuted,
                        onClick = onOpenSoundLab
                    )
                }
            }
        }

        // Hero Spatial Audio Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accent.primary.copy(alpha = 0.24f),
                                Color(0xFF10182C),
                                accent.secondary.copy(alpha = 0.22f)
                            )
                        )
                    )
                    .border(1.dp, accent.primary.copy(alpha = 0.30f), RoundedCornerShape(24.dp))
                    .clickable { onOpenSoundLab() }
                    .padding(18.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accent.primary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = accent.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Pro 3D Spatial Engine",
                                    color = AuralisColors.TextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${state.activePresetName} • Width ${(state.dspConfig.stereoWidth * 100).toInt()}% • 10-Band EQ",
                                    color = AuralisColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        HeroActionChip(
                            icon = Icons.Rounded.Shuffle,
                            label = "Shuffle All",
                            filled = true,
                            accent = accent.primary,
                            onClick = onShuffleAll,
                            modifier = Modifier.weight(1f)
                        )
                        HeroActionChip(
                            icon = Icons.Rounded.GraphicEq,
                            label = "Tune Pro EQ",
                            filled = false,
                            accent = accent.primary,
                            onClick = onOpenSoundLab,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick Mixes 2x2 Grid
        item {
            Column(modifier = Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Smart Collections", color = AuralisColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    SmartCollectionCard(
                        icon = Icons.Rounded.Favorite,
                        title = "Favorites",
                        count = "${state.favoriteSongs.size} tracks",
                        tint = AuralisColors.Coral,
                        onClick = { if (state.favoriteSongs.isNotEmpty()) onPlayMood(state.favoriteSongs) else onOpenLibrary() },
                        modifier = Modifier.weight(1f)
                    )
                    SmartCollectionCard(
                        icon = Icons.Rounded.HighQuality,
                        title = "Hi-Res / HQ",
                        count = "${state.hiResSongs.size} tracks",
                        tint = accent.primary,
                        onClick = { if (state.hiResSongs.isNotEmpty()) onPlayMood(state.hiResSongs) else onOpenLibrary() },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    SmartCollectionCard(
                        icon = Icons.Rounded.History,
                        title = "Recently Played",
                        count = "${state.recentlyPlayedSongs.size} tracks",
                        tint = accent.secondary,
                        onClick = { if (state.recentlyPlayedSongs.isNotEmpty()) onPlayMood(state.recentlyPlayedSongs) else onOpenLibrary() },
                        modifier = Modifier.weight(1f)
                    )
                    SmartCollectionCard(
                        icon = Icons.Rounded.TrendingUp,
                        title = "Most Played",
                        count = "${state.mostPlayedSongs.size} tracks",
                        tint = AuralisColors.Amber,
                        onClick = { if (state.mostPlayedSongs.isNotEmpty()) onPlayMood(state.mostPlayedSongs) else onOpenLibrary() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Recently Played Horizontal Shelf
        if (state.recentlyPlayedSongs.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Continue Listening",
                        color = AuralisColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.recentlyPlayedSongs.take(10), key = { "rec_${it.id}" }) { song ->
                            FeaturedSongCard(
                                song = song,
                                onClick = { onSongClick(song, state.recentlyPlayedSongs) }
                            )
                        }
                    }
                }
            }
        }

        // Recently Added Tracks
        val latest = state.allSongs.sortedByDescending { it.dateAddedSec }.take(10)
        if (latest.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recently Added", color = AuralisColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "See All",
                        color = accent.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onOpenLibrary() }
                    )
                }
            }
            items(latest, key = { "lat_${it.id}" }) { song ->
                SongRowItem(
                    song = song,
                    isPlaying = state.currentSong?.id == song.id,
                    isFavorite = song.id in state.favoriteIds,
                    onClick = { onSongClick(song, latest) },
                    onToggleFavorite = { onToggleFavorite(song.id) },
                    onInspect = { onInspectSong(song) },
                    onAddToPlaylist = { onAddToPlaylist(song) },
                    onPlayNext = { onPlayNext(song) },
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        } else if (!state.isScanning) {
            item {
                EmptyLibraryCard(onRescan = onRescan, modifier = Modifier.padding(horizontal = 18.dp))
            }
        }
    }
}

@Composable
private fun HeroActionChip(
    icon: ImageVector,
    label: String,
    filled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (filled) accent else Color(0x18FFFFFF))
            .border(
                width = 1.dp,
                color = if (filled) Color.Transparent else AuralisColors.BorderHairline,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (filled) Color(0xFF04070B) else AuralisColors.TextPrimary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = if (filled) Color(0xFF04070B) else AuralisColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SmartCollectionCard(
    icon: ImageVector,
    title: String,
    count: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(AuralisColors.SurfaceCard)
            .border(1.dp, AuralisColors.BorderHairline, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(title, color = AuralisColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(count, color = AuralisColors.TextMuted, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
private fun FeaturedSongCard(song: Song, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clickable { onClick() }
    ) {
        Box {
            ArtworkImage(
                artworkUri = song.albumArtUri,
                seed = song.title + song.album,
                modifier = Modifier.size(136.dp),
                shape = RoundedCornerShape(18.dp),
                iconSize = 42.dp,
                useVinylIcon = true
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC06080D)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(song.title, color = AuralisColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(song.artist, color = AuralisColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun EmptyLibraryCard(onRescan: () -> Unit, modifier: Modifier = Modifier) {
    val accent = LocalDynamicAccent.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AuralisColors.SurfaceCard)
            .border(1.dp, AuralisColors.BorderHairline, RoundedCornerShape(20.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accent.primary, modifier = Modifier.size(40.dp))
        Spacer(modifier = Modifier.height(10.dp))
        Text("No audio files detected yet", color = AuralisColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Copy MP3, FLAC, WAV, or AAC tracks into your Music or Download folder, then tap rescan.",
            color = AuralisColors.TextSecondary,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(14.dp))
        HeroActionChip(
            icon = Icons.Rounded.Refresh,
            label = "Deep Rescan Storage",
            filled = true,
            accent = accent.primary,
            onClick = onRescan,
            modifier = Modifier.fillMaxWidth(0.7f)
        )
    }
}
