package com.ivor.ivormusic.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistTransferTest {

    @Test
    fun parsesExtendedM3uWithDevicePathsAndContentUris() {
        val tracks = PlaylistTransfer.parseM3u(
            """
            #EXTM3U
            #EXTINF:215,Old remote title
            https://music.youtube.com/watch?v=FGBhQbmPwH8
            /storage/emulated/0/Music/local.mp3
            #EXTINF:180,Artist - Another Song
            content://media/external/audio/media/42
            """.trimIndent()
        )
        assertEquals(2, tracks.size)
        assertEquals("local", tracks[0].title)
        assertEquals("/storage/emulated/0/Music/local.mp3", tracks[0].path)
        assertEquals("Another Song", tracks[1].title)
        assertEquals("Artist", tracks[1].artist)
        assertEquals(180_000L, tracks[1].durationMs)
        assertEquals("content://media/external/audio/media/42", tracks[1].path)
    }

    @Test
    fun localExportsRoundTripAndSkipLegacyRemoteRows() {
        val local = Song("1", "One More, \"Time\"", "Daft Punk", "Discovery", 215_000,
            filePath = "/storage/emulated/0/Music/song,one.mp3")
        val remote = local.copy(id = "old", title = "Remote song", source = SongSource.YOUTUBE)
        val songs = listOf(local, remote)
        listOf(PlaylistTransfer.buildM3u(songs), PlaylistTransfer.buildCsv(songs)).forEach { text ->
            val playlist = PlaylistTransfer.read(text.byteInputStream(), "Imported").playlists.single()
            assertEquals("Imported", playlist.name)
            val track = playlist.tracks.single()
            assertEquals(local.filePath, track.path)
            assertEquals(local.title, track.title)
            assertEquals(local.artist, track.artist)
            assertEquals(local.duration, track.durationMs)
        }
    }

    @Test
    fun rejectsNetworkEntriesAndReadsOlderCsvWithoutLocations() {
        val csv = "Track name,Artist name,Album,Duration (seconds),URL\r\n" +
            "Local song,Artist,Album,123,\r\nRemote song,Artist,Album,123,https://example.org/song.mp3\r\n"
        val track = PlaylistTransfer.read(csv.byteInputStream(), "Imported").playlists.single().tracks.single()
        assertEquals(ImportedTrack("Local song", "Artist", 123_000, album = "Album"), track)
        assertTrue(PlaylistTransfer.parseM3u("https://example.org/song.mp3").isEmpty())
    }
}
