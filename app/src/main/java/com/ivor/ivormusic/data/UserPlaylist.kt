package com.ivor.ivormusic.data

import kotlinx.serialization.Serializable

@Serializable
data class UserPlaylist(
    val id: String,
    val name: String,
    val description: String? = null,
    val coverUri: String? = null, // Custom cover art URI (file:// or content://)
    val createdAt: Long = System.currentTimeMillis(),
    val songs: List<Song> = emptyList()
) {
    // Helper to convert to PlaylistDisplayItem for UI consistency
    fun toDisplayItem(): PlaylistDisplayItem {
        val localSongs = songs.filter { it.source == SongSource.LOCAL }
        return PlaylistDisplayItem(
            name = name,
            url = id,
            uploaderName = "You",
            itemCount = localSongs.size,
            thumbnailUrl = coverUri ?: localSongs.firstOrNull()?.albumArtUri?.toString(),
            description = description
        )
    }
}
