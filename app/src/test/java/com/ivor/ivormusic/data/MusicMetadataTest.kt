package com.ivor.ivormusic.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicMetadataTest {
    @Test fun `release identity survives song persistence and old songs still decode`() {
        val song = Json.decodeFromString<Song>(
            """{"id":"old-video","title":"Song","artist":"Artist","album":"Album","duration":1,
                "source":"YOUTUBE","albumId":"old-album","releaseYear":2023,"releaseType":"EP",
                "artistCredits":[{"name":"Artist","id":"old-artist"}],"isUpload":true}"""
        )
        assertEquals(SongSource.YOUTUBE, song.source)
        assertEquals(MusicReleaseType.EP, song.releaseType)
        assertEquals(song, Json.decodeFromString<Song>(Json.encodeToString(song)))
        val legacy = Json.decodeFromString<Song>("""{"id":"old","title":"Song","artist":"Artist","album":"Album","duration":1}""")
        assertNull(legacy.albumId)
        assertNull(legacy.releaseYear)
        assertNull(legacy.releaseType)
    }
}
