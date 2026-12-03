package com.ivor.ivormusic.ui.library

import com.ivor.ivormusic.data.Song
import com.ivor.ivormusic.data.SongSource
import com.ivor.ivormusic.ui.components.queueRowKeys

/**
 * One concrete occurrence in a playlist.
 *
 * Repeated songs each keep their own key when reordering or removing a row.
 */
internal data class PlaylistSongRow(
    val key: String,
    val song: Song
)

internal fun playlistSongRows(
    songs: List<Song>,
    keyPrefix: String
): List<PlaylistSongRow> {
    val keys = queueRowKeys(songs.map { it.id }, keyPrefix)
    return songs.mapIndexed { index, song -> PlaylistSongRow(keys[index], song) }
}

internal fun visiblePlaylistRows(rows: List<PlaylistSongRow>, deviceSongs: List<Song>): List<PlaylistSongRow> {
    val byId = deviceSongs.associateBy { it.id }
    val byPath = deviceSongs.mapNotNull { song -> song.filePath?.let { it to song } }.toMap()
    return rows.mapNotNull { row ->
        val stored = row.song
        if (stored.source != SongSource.LOCAL) return@mapNotNull null
        val song = byId[stored.id]?.takeIf { stored.filePath == null || it.filePath == stored.filePath }
            ?: stored.filePath?.let { byPath[it] }
        song?.let { row.copy(song = it) }
    }
}
