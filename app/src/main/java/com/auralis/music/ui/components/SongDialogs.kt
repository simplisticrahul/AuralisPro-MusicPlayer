package com.auralis.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auralis.music.data.AudioTechDetails
import com.auralis.music.data.Playlist
import com.auralis.music.data.Song
import com.auralis.music.data.formatDuration
import com.auralis.music.data.formatFileSize
import com.auralis.music.ui.theme.AuralisColors
import com.auralis.music.ui.theme.LocalDynamicAccent
import java.util.Locale

@Composable
fun TrackInfoDialog(
    song: Song,
    details: AudioTechDetails?,
    onDismiss: () -> Unit
) {
    val accent = LocalDynamicAccent.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF101624),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = accent.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Hi-Res Audio Inspector", color = AuralisColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(song.title, color = AuralisColors.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Text("${song.artist} — ${song.album}", color = AuralisColors.TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                if (details == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = accent.primary, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Inspecting audio stream…", color = AuralisColors.TextSecondary, fontSize = 13.sp)
                    }
                } else {
                    InfoRow("Codec", details.codec)
                    InfoRow("Sample Rate", details.sampleRateFormatted)
                    InfoRow("Bitrate", if (details.bitrateBps > 0) "${details.bitrateBps / 1000} kbps" else "Variable")
                    InfoRow("Pipeline", details.bitDepthHint)
                    InfoRow("Channels", details.channelFormatted)
                    InfoRow("Duration", formatDuration(song.durationMs))
                    InfoRow("File Size", formatFileSize(details.fileSizeBytes))
                    InfoRow("Folder", song.folderName)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = accent.primary, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x0DFFFFFF))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = AuralisColors.TextMuted, fontSize = 12.sp)
        Text(value, color = AuralisColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun TextInputDialog(
    title: String,
    placeholder: String,
    confirmText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalDynamicAccent.current
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF101624),
        title = { Text(title, color = AuralisColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(placeholder, color = AuralisColors.TextMuted) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent.primary,
                    unfocusedBorderColor = AuralisColors.BorderHairline,
                    focusedTextColor = AuralisColors.TextPrimary,
                    unfocusedTextColor = AuralisColors.TextPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                enabled = text.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = Color(0xFF04070B))
            ) {
                Text(confirmText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AuralisColors.TextSecondary)
            }
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    song: Song,
    playlists: List<Playlist>,
    onAdd: (playlistId: String) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalDynamicAccent.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF101624),
        title = {
            Text("Add to Playlist", color = AuralisColors.TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(song.title, color = AuralisColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.primary.copy(alpha = 0.14f))
                        .border(1.dp, accent.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable { onCreateNew() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = accent.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create New Playlist", color = accent.primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                if (playlists.isEmpty()) {
                    Text("No playlists yet. Tap above to create one.", color = AuralisColors.TextMuted, fontSize = 12.sp)
                } else {
                    playlists.forEach { pl ->
                        val contains = song.id in pl.songIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x0DFFFFFF))
                                .clickable { onAdd(pl.id) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PlaylistPlay, contentDescription = null, tint = AuralisColors.TextSecondary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, color = AuralisColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                Text("${pl.songIds.size} tracks", color = AuralisColors.TextMuted, fontSize = 11.sp)
                            }
                            if (contains) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = accent.primary)
            }
        }
    )
}

@Composable
fun SleepTimerDialog(
    activeRemainingSec: Int?,
    endOfTrack: Boolean,
    onSelectMinutes: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalDynamicAccent.current
    val options = listOf(
        null to "Off",
        15 to "15 Minutes",
        30 to "30 Minutes",
        45 to "45 Minutes",
        60 to "60 Minutes",
        -1 to "End of Current Track"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF101624),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = accent.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sleep Timer", color = AuralisColors.TextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activeRemainingSec != null) {
                    Text(
                        "Stops in ${formatDuration(activeRemainingSec * 1000L)}",
                        color = accent.primary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                } else if (endOfTrack) {
                    Text("Stops after this track", color = accent.primary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
                options.forEach { (mins, label) ->
                    val isSelected = (mins == -1 && endOfTrack) || (mins == null && activeRemainingSec == null && !endOfTrack)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) accent.primary.copy(alpha = 0.16f) else Color(0x0DFFFFFF))
                            .clickable {
                                onSelectMinutes(mins)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, color = AuralisColors.TextPrimary, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                        if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = accent.primary) }
        }
    )
}

@Composable
fun PlaybackSpeedDialog(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalDynamicAccent.current
    val speeds = listOf(0.5f, 0.75f, 0.9f, 1.0f, 1.15f, 1.25f, 1.5f, 2.0f)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF101624),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Speed, contentDescription = null, tint = accent.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Playback Speed", color = AuralisColors.TextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                speeds.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { spd ->
                            val selected = kotlin.math.abs(spd - currentSpeed) < 0.02f
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) accent.primary else Color(0x14FFFFFF))
                                    .clickable {
                                        onSelectSpeed(spd)
                                        onDismiss()
                                    }
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.2gx", spd),
                                    color = if (selected) Color(0xFF04070B) else AuralisColors.TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = accent.primary) }
        }
    )
}
