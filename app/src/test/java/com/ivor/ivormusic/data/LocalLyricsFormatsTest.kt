package com.ivor.ivormusic.data

import java.nio.ByteBuffer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalLyricsFormatsTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun decodesSyltMillisecondsInAllFourEncodings() {
        val charsets = listOf(Charsets.ISO_8859_1, Charsets.UTF_16, Charsets.UTF_16BE, Charsets.UTF_8)
        charsets.forEachIndexed { encoding, charset ->
            val terminator = ByteArray(if (encoding == 1 || encoding == 2) 2 else 1)
            val payload = "Déjà".toByteArray(charset) + terminator +
                ByteBuffer.allocate(4).putInt(1_234).array() +
                "Vu".toByteArray(charset) + terminator +
                ByteBuffer.allocate(4).putInt(2_345).array()

            val parsed = LyricsParser.decodeSylt(payload, encoding, timestampFormat = 2)!!

            assertEquals(LyricsSyncType.LINE, parsed.syncType)
            assertEquals(listOf(LrcLine(1_234L, "Déjà"), LrcLine(2_345L, "Vu")), parsed.lines)
            assertNull(LyricsParser.decodeSylt(payload, encoding, timestampFormat = 1))
            assertNull(LyricsParser.decodeSylt(payload.copyOf(payload.size - 1), encoding, timestampFormat = 2))
        }
    }

    @Test
    fun invalidSidecarsFallThroughToCaseInsensitivePlainText() {
        val audio = temporaryFolder.newFile("Track.mp3")
        val song = Song("1", "Track", "", "", 0L, filePath = audio.absolutePath)
        temporaryFolder.newFile("Track.lrc").writeText("[00:01.00]")
        val ttml = temporaryFolder.newFile("track.TTML")
        ttml.writeText("""<tt><body><p begin="1s">Timed line</p></body></tt>""")
        temporaryFolder.newFile("TRACK.TXT").writeText("[00:01.00]Literal text")
        val source = LocalLyricsSource { "Embedded line" }

        if (!com.ivor.ivormusic.BuildConfig.LOCAL_EDITION) {
            assertEquals("Embedded lyrics", source.find(song)?.provider)
            return
        }
        assertEquals("Local TTML", source.find(song)?.provider)
        ttml.writeText("<tt><body></body></tt>")

        val result = source.find(song)!!
        assertEquals("Local TXT", result.provider)
        assertEquals(LyricsSyncType.PLAIN, result.syncType)
        assertEquals(LrcLine(-1L, "[00:01.00]Literal text"), result.lines.single())
    }

    @Test
    fun localEditionMissSkipsRemoteConfiguration() = runBlocking {
        assumeTrue(com.ivor.ivormusic.BuildConfig.LOCAL_EDITION)
        val repository = LyricsRepository(configurationSource = { error("Remote configuration was read") })
        val song = Song("1", "Track", "", "", 0L)

        assertEquals(LyricsResult.NotFound, repository.fetchLyrics(song))
    }
}
