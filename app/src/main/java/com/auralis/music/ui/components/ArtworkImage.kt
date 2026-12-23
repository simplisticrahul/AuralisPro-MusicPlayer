package com.auralis.music.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import kotlin.math.abs

/**
 * Loads album cover art via Coil with crisp deterministic obsidian gradient fallback artwork.
 */
@Composable
fun ArtworkImage(
    artworkUri: Uri?,
    seed: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    iconSize: Dp = 24.dp,
    useVinylIcon: Boolean = false
) {
    val palette = fallbackPaletteFor(seed)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.first, palette.second, Color(0xFF0B1020))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (artworkUri != null && artworkUri != Uri.EMPTY) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(artworkUri)
                    .crossfade(true)
                    .build(),
                contentDescription = "Album Artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = {
                    FallbackArtworkGlyph(iconSize, useVinylIcon, palette.third)
                },
                loading = {
                    FallbackArtworkGlyph(iconSize, useVinylIcon, palette.third.copy(alpha = 0.65f))
                }
            )
        } else {
            FallbackArtworkGlyph(iconSize, useVinylIcon, palette.third)
        }
    }
}

@Composable
private fun FallbackArtworkGlyph(iconSize: Dp, useVinylIcon: Boolean, tint: Color) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (useVinylIcon) Icons.Rounded.Album else Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = tint.copy(alpha = 0.85f),
            modifier = Modifier.size(iconSize)
        )
    }
}

private fun fallbackPaletteFor(seed: String): Triple<Color, Color, Color> {
    val gradients = listOf(
        Triple(Color(0xFF0F2942), Color(0xFF281A4B), Color(0xFF22D3EE)),
        Triple(Color(0xFF2D1645), Color(0xFF0C223A), Color(0xFFA78BFA)),
        Triple(Color(0xFF3A1D2E), Color(0xFF1A173B), Color(0xFFFB7185)),
        Triple(Color(0xFF123632), Color(0xFF111C34), Color(0xFF34D399)),
        Triple(Color(0xFF3A2812), Color(0xFF1A1830), Color(0xFFFBBF24)),
        Triple(Color(0xFF16284F), Color(0xFF241747), Color(0xFF60A5FA))
    )
    return gradients[abs(seed.hashCode()) % gradients.size]
}
