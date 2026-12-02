package com.ivor.ivormusic.data

import java.nio.ByteBuffer
import java.nio.ByteOrder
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
    fun plainLyricsOpeningOnASectionHeaderStillParse() {
        val parsed = LyricsParser.parseLocal("[Verse 1]\nFirst line\n[ar:Someone]\nSecond line")!!

        assertEquals(LyricsSyncType.PLAIN, parsed.syncType)
        assertEquals(listOf("[Verse 1]", "First line", "Second line"), parsed.lines.map { it.text })
        assertNull(LyricsParser.parseLocal("[00:01.00]"))
    }

    @Test
    fun singerTagsBecomeDuetSidesAndNeverShow() {
        val duet = LyricsParser.parseLocal(
            "[00:01.00]v1: <00:01.00>First <00:01.50>voice\n[00:03.00]v2: <00:03.00>Second\n[00:05.00]v1000: Both"
        )!!
        assertEquals(listOf("First voice", "Second", "Both"), duet.lines.map { it.text })
        assertEquals(listOf(LyricVoice.LEAD, LyricVoice.DUET, LyricVoice.TOGETHER), duet.lines.map { it.voice })

        val solo = LyricsParser.parseLocal("[00:01.00]v1: Only me\n[00:03.00]v1: Still me")!!
        assertEquals(listOf("Only me", "Still me"), solo.lines.map { it.text })
        assertEquals(setOf(LyricVoice.LEAD), solo.lines.map { it.voice }.toSet())
    }

    @Test
    fun readsOpusCommentsAcrossPages() {
        val cover = "METADATA_BLOCK_PICTURE=" + "x".repeat(70_000)
        val stream = opusFile("Lavf62.12.102", cover, "TITLE=Song", "lyrics=[00:01.00]Hello")

        val comments = LocalLyricsSource.opusComments(stream.inputStream())!!

        assertEquals(listOf("METADATA_BLOCK_PICTURE", "TITLE", "lyrics"), comments.map { it.first })
        assertEquals("[00:01.00]Hello", comments.last().second)
        assertNull(LocalLyricsSource.opusComments(ByteArray(40).inputStream()))
    }

    @Test
    fun playsWordTimedLyricsEmbeddedInAnOpusFile() {
        val lyrics = "[ti:Song]\n[ar:Someone]\n\n" +
            "[00:09.05]<00:09.05>Just <00:09.282>come <00:09.508>outside\n" +
            "[bg:<00:11.992>(Yeah)]\n" +
            "[00:12.476]<00:12.476>Take <00:12.75>your <00:12.958>time"
        val audio = temporaryFolder.newFile("Song (feat. Someone).opus")
        audio.writeBytes(
            opusFile("Lavf62.12.102", "METADATA_BLOCK_PICTURE=" + "x".repeat(900_000), "LYRICS=$lyrics", "UNSYNCEDLYRICS=$lyrics")
        )
        val song = Song("1", "Song", "", "", 0L, filePath = audio.absolutePath)

        val result = LocalLyricsSource().find(song)!!

        assertEquals("Embedded lyrics", result.provider)
        assertEquals(LyricsSyncType.WORD, result.syncType)
        assertEquals(listOf("Just come outside", "Take your time"), result.lines.map { it.text })
        assertEquals(9_050L, result.lines.first().timeMs)
    }

    private fun le(value: Int) = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()

    private fun comment(text: String) = text.toByteArray().let { le(it.size) + it }

    /** An OpusHead page, then the OpusTags packet split across pages of at most 255 segments. */
    private fun opusFile(vendor: String, vararg comments: String): ByteArray {
        fun pages(packet: ByteArray): ByteArray {
            val lacing = List(packet.size / 255) { 255 } + (packet.size % 255)
            return lacing.chunked(255).fold(ByteArray(0) to 0) { (out, offset), chunk ->
                val size = chunk.sum()
                val header = "OggS".toByteArray() + ByteArray(22) + byteArrayOf(chunk.size.toByte()) +
                    ByteArray(chunk.size) { chunk[it].toByte() }
                (out + header + packet.copyOfRange(offset, offset + size)) to offset + size
            }.first
        }
        val tags = comments.fold("OpusTags".toByteArray() + comment(vendor) + le(comments.size)) { out, c -> out + comment(c) }
        return pages("OpusHead".toByteArray() + ByteArray(11)) + pages(tags)
    }

    @Test
    fun localEditionMissSkipsRemoteConfiguration() = runBlocking {
        assumeTrue(com.ivor.ivormusic.BuildConfig.LOCAL_EDITION)
        val repository = LyricsRepository(configurationSource = { error("Remote configuration was read") })
        val song = Song("1", "Track", "", "", 0L)

        assertEquals(LyricsResult.NotFound, repository.fetchLyrics(song))
    }
}
