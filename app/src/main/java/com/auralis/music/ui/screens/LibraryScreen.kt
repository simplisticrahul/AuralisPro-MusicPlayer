package com.auralis.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import com.auralis.music.data.LibraryTab
import com.auralis.music.data.Playlist
import com.auralis.music.data.Song
import com.auralis.music.data.SortOrder
import com.auralis.music.data.formatDuration
import com.auralis.music.ui.MainUiState
import com.auralis.music.ui.components.ArtworkImage
import com.auralis.music.ui.theme.AuralisColors
import com.auralis.music.ui.theme.LocalDynamicAccent

@Composable
fun LibraryScreen(
    state: MainUiState,
    bottomPadding: PaddingValues,
    songsForPlaylist: (Playlist) -> List<Song>,
    onTabChange: (LibraryTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onRescan: () -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onShuffleList: (List<Song>) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onInspectSong: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onSelectAlbum: (com.auralis.music.data.Album?) -> Unit,
    onSelectArtist: (com.auralis.music.data.Artist?) -> Unit,
    onSelectFolder: (com.auralis.music.data.MusicFolder?) -> Unit,
    onSelectPlaylist: (Playlist?) -> Unit,
    onCreatePlaylist: () -> Unit,
    onDeletePlaylist: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalDynamicAccent.current
    var showSortMenu by remember { mutableStateOf(false) }

    // Drill-down sub-views for Album / Artist / Folder / Playlist
    val drillTitle: String?
    val drillSubtitle: String?
    val drillSongs: List<Song>?
    val onBackDrill: (() -> Unit)?

    when {
        state.selectedAlbum != null -> {
            drillTitle = state.selectedAlbum.name
            drillSubtitle = "${state.selectedAlbum.artist} • ${state.selectedAlbum.songCount} tracks"
            drillSongs = state.selectedAlbum.songs
            onBackDrill = { onSelectAlbum(null) }
        }
        state.selectedArtist != null -> {
            drillTitle = state.selectedArtist.name
            drillSubtitle = "${state.selectedArtist.albumCount} albums • ${state.selectedArtist.songCount} tracks"
            drillSongs = state.selectedArtist.songs
            onBackDrill = { onSelectArtist(null) }
        }
        state.selectedFolder != null -> {
            drillTitle = state.selectedFolder.name
            drillSubtitle = state.selectedFolder.path
            drillSongs = state.selectedFolder.songs
            onBackDrill = { onSelectFolder(null) }
        }
        state.selectedPlaylist != null -> {
            val plSongs = songsForPlaylist(state.selectedPlaylist)
            drillTitle = state.selectedPlaylist.name
            drillSubtitle = "${plSongs.size} tracks"
            drillSongs = plSongs
            onBackDrill = { onSelectPlaylist(null) }
        }
        else -> {
            drillTitle = null; drillSubtitle = null; drillSongs = null; onBackDrill = null
        }
    }

    if (drillSongs != null && drillTitle != null && onBackDrill != null) {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 14.dp, bottom = bottomPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackDrill) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = AuralisColors.TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(drillTitle, color = AuralisColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (drillSubtitle != null) {
                            Text(drillSubtitle, color = AuralisColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (drillSongs.isNotEmpty()) {
                        IconButton(
                            onClick = { onShuffleList(drillSongs) },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(accent.primary)
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle", tint = Color(0xFF04070B))
                        }
                    }
                }
            }
            items(drillSongs, key = { "dr_${it.id}" }) { song ->
                SongRowItem(
                    song = song,
                    isPlaying = state.currentSong?.id == song.id,
                    isFavorite = song.id in state.favoriteIds,
                    onClick = { onSongClick(song, drillSongs) },
                    onToggleFavorite = { onToggleFavorite(song.id) },
                    onInspect = { onInspectSong(song) },
                    onAddToPlaylist = { onAddToPlaylist(song) },
                    onPlayNext = { onPlayNext(song) },
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 12.dp, top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Library", color = AuralisColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("${state.allSongs.size} songs automatically found", color = AuralisColors.TextMuted, fontSize = 12.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.Rounded.Sort, contentDescription = "Sort", tint = AuralisColors.TextPrimary)
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        modifier = Modifier.background(Color(0xFF141A29))
                    ) {
                        SortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        order.label,
                                        color = if (state.sortOrder == order) accent.primary else AuralisColors.TextPrimary,
                                        fontWeight = if (state.sortOrder == order) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSortChange(order)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
                IconButton(onClick = onRescan) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = AuralisColors.TextPrimary)
                }
            }
        }

        // Instant Search Bar
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search songs, artists, albums, folders…", color = AuralisColors.TextMuted, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = AuralisColors.TextSecondary, modifier = Modifier.size(20.dp)) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = AuralisColors.TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = AuralisColors.SurfaceCard,
                unfocusedContainerColor = AuralisColors.SurfaceCard,
                focusedBorderColor = accent.primary.copy(alpha = 0.7f),
                unfocusedBorderColor = AuralisColors.BorderHairline,
                focusedTextColor = AuralisColors.TextPrimary,
                unfocusedTextColor = AuralisColors.TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp)
        )

        // Category Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            items(LibraryTab.entries) { tab ->
                val selected = state.selectedLibraryTab == tab
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) accent.primary else AuralisColors.SurfaceCard)
                        .border(1.dp, if (selected) Color.Transparent else AuralisColors.BorderHairline, CircleShape)
                        .clickable { onTabChange(tab) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) Color(0xFF04070B) else AuralisColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        // Tab content
        when (state.selectedLibraryTab) {
            LibraryTab.SONGS -> {
                val list = state.filteredSongs
                if (list.isEmpty()) {
                    EmptyLibraryCard(onRescan = onRescan, modifier = Modifier.padding(18.dp))
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            bottom = bottomPadding.calculateBottomPadding() + 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(list, key = { it.id }) { song ->
                            SongRowItem(
                                song = song,
                                isPlaying = state.currentSong?.id == song.id,
                                isFavorite = song.id in state.favoriteIds,
                                onClick = { onSongClick(song, list) },
                                onToggleFavorite = { onToggleFavorite(song.id) },
                                onInspect = { onInspectSong(song) },
                                onAddToPlaylist = { onAddToPlaylist(song) },
                                onPlayNext = { onPlayNext(song) }
                            )
                        }
                    }
                }
            }

            LibraryTab.ALBUMS -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = bottomPadding.calculateBottomPadding() + 24.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(state.albums, key = { "${it.id}_${it.name}" }) { album ->
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(AuralisColors.SurfaceCard)
                                .border(1.dp, AuralisColors.BorderHairline, RoundedCornerShape(18.dp))
                                .clickable { onSelectAlbum(album) }
                                .padding(10.dp)
                        ) {
                            ArtworkImage(
                                artworkUri = album.albumArtUri,
                                seed = album.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                                shape = RoundedCornerShape(14.dp),
                                iconSize = 40.dp,
                                useVinylIcon = true
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(album.name, color = AuralisColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${album.artist} • ${album.songCount}", color = AuralisColors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            LibraryTab.ARTISTS -> {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = bottomPadding.calculateBottomPadding() + 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.artists, key = { it.name }) { artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AuralisColors.SurfaceCard)
                                .border(1.dp, AuralisColors.BorderHairline, RoundedCornerShape(16.dp))
                                .clickable { onSelectArtist(artist) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(accent.secondary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = accent.secondary, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(artist.name, color = AuralisColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${artist.albumCount} albums • ${artist.songCount} songs", color = AuralisColors.TextMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            LibraryTab.FOLDERS -> {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = bottomPadding.calculateBottomPadding() + 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.folders, key = { it.path }) { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AuralisColors.SurfaceCard)
                                .border(1.dp, AuralisColors.BorderHairline, RoundedCornerShape(16.dp))
                                .clickable { onSelectFolder(folder) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(accent.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = accent.primary, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.name, color = AuralisColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                                Text(folder.path, color = AuralisColors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text("${folder.songCount}", color = accent.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }

            LibraryTab.PLAYLISTS -> {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = bottomPadding.calculateBottomPadding() + 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(accent.primary.copy(alpha = 0.14f))
                                .border(1.dp, accent.primary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                .clickable { onCreatePlaylist() }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = accent.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Create New Playlist", color = accent.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                    items(state.playlists, key = { it.id }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AuralisColors.SurfaceCard)
                                .border(1.dp, AuralisColors.BorderHairline, RoundedCornerShape(16.dp))
                                .clickable { onSelectPlaylist(pl) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(accent.secondary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PlaylistPlay, contentDescription = null, tint = accent.secondary, modifier = Modifier.size(26.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, color = AuralisColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text("${pl.songIds.size} tracks", color = AuralisColors.TextMuted, fontSize = 12.sp)
                            }
                            IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = AuralisColors.TextMuted, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SongRowItem(
    song: Song,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onInspect: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onPlayNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalDynamicAccent.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isPlaying) accent.primary.copy(alpha = 0.12f) else Color.Transparent)
            .border(
                width = if (isPlaying) 1.dp else 0.dp,
                color = if (isPlaying) accent.primary.copy(alpha = 0.30f) else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkImage(
            artworkUri = song.albumArtUri,
            seed = song.title + song.artist,
            modifier = Modifier.size(50.dp),
            shape = RoundedCornerShape(12.dp),
            iconSize = 22.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = song.title,
                    color = if (isPlaying) accent.primary else AuralisColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (song.isHiRes) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = song.shortFormatBadge,
                        color = if (song.isLossless) AuralisColors.Amber else accent.primary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background((if (song.isLossless) AuralisColors.Amber else accent.primary).copy(alpha = 0.15f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = "${song.artist}  •  ${formatDuration(song.durationMs)}",
                color = AuralisColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (isFavorite) AuralisColors.Coral else AuralisColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = AuralisColors.TextMuted, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.background(Color(0xFF141A29))
            ) {
                DropdownMenuItem(
                    text = { Text("Play Next", color = AuralisColors.TextPrimary) },
                    onClick = { menuExpanded = false; onPlayNext() }
                )
                DropdownMenuItem(
                    text = { Text("Add to Playlist", color = AuralisColors.TextPrimary) },
                    onClick = { menuExpanded = false; onAddToPlaylist() }
                )
                DropdownMenuItem(
                    text = { Text("Hi-Res Track Info", color = AuralisColors.TextPrimary) },
                    onClick = { menuExpanded = false; onInspect() }
                )
            }
        }
    }
}
