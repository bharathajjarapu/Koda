package com.ivor.ivormusic.ui.library

import com.ivor.ivormusic.data.Song
import com.ivor.ivormusic.data.SongSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PlaylistRowIdentityTest {

    @Test
    fun `duplicate songs receive unique stable row identities`() {
        val first = song("same", "First occurrence")
        val second = song("same", "Second occurrence")
        val rows = playlistSongRows(listOf(first, second), "playlist_test")

        assertNotEquals(rows[0].key, rows[1].key)

        val reordered = listOf(rows[1], rows[0])
        assertEquals(rows[1].key, reordered[0].key)
        assertEquals(rows[0].key, reordered[1].key)
    }
    @Test
    fun `restored rows resolve by path and keep their occurrence keys`() {
        val stored = song("old-id", "Stored").copy(filePath = "/music/track.mp3")
        val scanned = stored.copy(id = "current-id", title = "Scanned")
        val idCollision = stored.copy(filePath = "/music/different.mp3")
        val missing = song("missing", "Missing")
        val rows = playlistSongRows(listOf(stored, missing, stored), "playlist_test")

        val visible = visiblePlaylistRows(rows, listOf(scanned, idCollision))

        assertEquals(listOf(rows[0].key, rows[2].key), visible.map { it.key })
        assertEquals(listOf(scanned, scanned), visible.map { it.song })
    }

    private fun song(id: String, title: String) = Song(
        id = id,
        title = title,
        artist = "Artist",
        album = "Album",
        duration = 1_000L,
        source = SongSource.LOCAL
    )
}
