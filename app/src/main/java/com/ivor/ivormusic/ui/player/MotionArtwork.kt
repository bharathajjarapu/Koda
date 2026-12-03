package com.ivor.ivormusic.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.ivor.ivormusic.data.Song
import com.ivor.ivormusic.ui.components.SongArtwork

@Composable
internal fun PlayerArtwork(
    song: Song,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    SongArtwork(song, contentDescription, modifier, contentScale)
}
