package com.ivor.ivormusic.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.ivor.ivormusic.data.EmbeddedArtwork
import com.ivor.ivormusic.data.Song

/** Album artwork from MediaStore with an embedded-artwork fallback. */
@Composable
fun SongArtwork(
    song: Song,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    Box(modifier = modifier) {
        val embeddedArtwork = song.uri?.let(::EmbeddedArtwork)
        var albumArtFailed by remember(song.albumArtUri, embeddedArtwork) { mutableStateOf(false) }
        AsyncImage(
            model = song.albumArtUri?.takeUnless { albumArtFailed } ?: embeddedArtwork,
            contentDescription = contentDescription,
            modifier = Modifier.matchParentSize(),
            contentScale = contentScale,
            onError = { if (song.albumArtUri != null) albumArtFailed = true }
        )
    }
}
