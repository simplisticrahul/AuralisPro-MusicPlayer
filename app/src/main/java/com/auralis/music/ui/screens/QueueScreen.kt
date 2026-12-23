package com.auralis.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auralis.music.data.formatDuration
import com.auralis.music.ui.MainUiState
import com.auralis.music.ui.components.ArtworkImage
import com.auralis.music.ui.theme.AuralisColors
import com.auralis.music.ui.theme.LocalDynamicAccent

@Composable
fun QueueScreen(
    state: MainUiState,
    bottomPadding: PaddingValues,
    onPlayIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalDynamicAccent.current
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Up Next Queue", color = AuralisColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${state.queue.size} tracks queued • ${if (state.shuffleEnabled) "Shuffle On" else "In Order"}",
                    color = AuralisColors.TextMuted,
                    fontSize = 12.sp
                )
            }
        }

        if (state.queue.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = AuralisColors.TextMuted, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("Your queue is empty", color = AuralisColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("Pick any song from Discover or Library to start listening.", color = AuralisColors.TextMuted, fontSize = 12.sp)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    bottom = bottomPadding.calculateBottomPadding() + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(state.queue, key = { idx, song -> "q_${idx}_${song.id}" }) { idx, song ->
                    val isCurrent = idx == state.currentQueueIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isCurrent) accent.primary.copy(alpha = 0.14f) else AuralisColors.SurfaceCard)
                            .border(
                                1.dp,
                                if (isCurrent) accent.primary.copy(alpha = 0.35f) else AuralisColors.BorderHairline,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { onPlayIndex(idx) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkImage(
                            artworkUri = song.albumArtUri,
                            seed = song.title,
                            modifier = Modifier.size(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            iconSize = 20.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.title,
                                color = if (isCurrent) accent.primary else AuralisColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${song.artist} • ${formatDuration(song.durationMs)}",
                                color = AuralisColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isCurrent) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        IconButton(onClick = { onRemoveIndex(idx) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = AuralisColors.TextMuted, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}
