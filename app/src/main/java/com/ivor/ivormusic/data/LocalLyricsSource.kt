package com.ivor.ivormusic.data

import com.ivor.ivormusic.util.KLog

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.flac.FlacTag
import org.jaudiotagger.tag.id3.AbstractID3v2Frame
import org.jaudiotagger.tag.id3.AbstractID3v2Tag
import org.jaudiotagger.tag.id3.ID3v22Frames
import org.jaudiotagger.tag.id3.ID3v24Frames
import org.jaudiotagger.tag.id3.Id3SupportingTag
import org.jaudiotagger.tag.id3.framebody.FrameBodySYLT
import org.jaudiotagger.tag.vorbiscomment.VorbisCommentTag
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Collections
import java.util.LinkedHashMap

/** Reads lyrics that travel with a local audio file, without using the network. */
internal class LocalLyricsSource(
    private val sharedSidecarReader: (Song) -> String? = { null },
    private val sharedEmbeddedLyricsReader: ((Song) -> String?)? = null,
    private val context: Context? = null,
    // Keep this last: LocalLyricsSource { ... } is the test seam used for
    // ordinary file tags, and Kotlin binds a trailing lambda to the last arg.
    private val embeddedLyricsReader: ((File) -> String?)? = null
) {
    private class CachedSidecars(val stamp: Long, val files: List<File>)

    /**
     * Bounded because a shuffle across a library walks through folders without
     * ever coming back, and holding every one of them would be a leak with a
     * slow fuse. Access-ordered, so the folder being played out of stays.
     */
    private val sidecarCache = Collections.synchronizedMap(
        object : LinkedHashMap<String, CachedSidecars>(MAX_CACHED_DIRECTORIES, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, CachedSidecars>?
            ): Boolean = size > MAX_CACHED_DIRECTORIES
        }
    )

    fun find(song: Song): LyricsResult.Success? {
        if (song.source != SongSource.LOCAL) return null
        val storedFile = song.filePath
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
        val storedAudioFile = if (com.ivor.ivormusic.BuildConfig.LOCAL_EDITION) {
            storedFile?.takeIf(::isReadableFile)
        } else {
            storedFile
        }
        val uriFile = if (com.ivor.ivormusic.BuildConfig.LOCAL_EDITION && storedAudioFile == null) {
            song.uri?.let(::resolveUriFile)
        } else {
            null
        }
        val audioFile = storedAudioFile ?: uriFile?.takeIf(::isReadableFile)

        (audioFile ?: uriFile ?: storedFile)?.let(::findSidecar)?.let { return it }

        runCatching { sharedSidecarReader(song) }
            .onFailure { KLog.w(TAG, "Could not read downloaded lyric sidecar for ${song.title}", it) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && it.length <= MAX_SIDECAR_BYTES }
            ?.let(LyricsParser::parse)
            ?.let { return it.toResult("Downloaded LRC") }

        val embedded = runCatching {
            when {
                audioFile != null && embeddedLyricsReader != null ->
                    parseEmbeddedText(embeddedLyricsReader.invoke(audioFile))
                audioFile != null -> readEmbeddedLyrics(audioFile)
                sharedEmbeddedLyricsReader != null ->
                    parseEmbeddedText(sharedEmbeddedLyricsReader.invoke(song))
                else -> song.uri?.let { readEmbeddedFromUri(it, (uriFile ?: storedFile)?.extension) }
            }
        }
            .onFailure { KLog.w(TAG, "Could not read embedded lyrics from ${song.title}", it) }
            .getOrNull()

        return embedded?.toResult("Embedded lyrics")
    }

    private fun findSidecar(audioFile: File): LyricsResult.Success? {
        val parent = audioFile.parentFile ?: return null
        val stem = audioFile.nameWithoutExtension
        val candidates by lazy { sidecarsIn(parent) }
        if (!com.ivor.ivormusic.BuildConfig.LOCAL_EDITION) {
            val sidecar = SIDECAR_EXTENSIONS.firstNotNullOfOrNull { extension ->
                File(parent, "$stem.$extension").takeIf(File::isFile)
            } ?: SIDECAR_EXTENSIONS.firstNotNullOfOrNull { extension ->
                candidates.firstOrNull { candidate ->
                    candidate.extension.equals(extension, ignoreCase = true) &&
                        candidate.nameWithoutExtension.equals(stem, ignoreCase = true)
                }
            } ?: return null
            return parseSidecar(sidecar, sidecar.extension)
        }
        for (extension in SIDECAR_EXTENSIONS) {
            val exact = File(parent, "$stem.$extension")
            if (exact.isFile) parseSidecar(exact, extension)?.let { return it }
            for (candidate in candidates) {
                if (candidate != exact &&
                    candidate.extension.equals(extension, ignoreCase = true) &&
                    candidate.nameWithoutExtension.equals(stem, ignoreCase = true)
                ) {
                    parseSidecar(candidate, extension)?.let { return it }
                }
            }
        }
        return null
    }

    private fun parseSidecar(file: File, extension: String): LyricsResult.Success? {
        val content = readSidecar(file) ?: return null
        val parsed = if (extension == "txt") LyricsParser.parseUnsyncedText(content)
        else LyricsParser.parseLocal(content)
        return parsed?.toResult("Local ${extension.uppercase()}")
    }

    private fun resolveUriFile(uri: Uri): File? {
        val path = when {
            uri.scheme == "file" -> uri.path
            uri.scheme == "content" && uri.authority == MediaStore.AUTHORITY ->
                queryColumn(uri, MediaStore.Audio.Media.DATA)
            else -> null
        }
        return path?.takeIf { it.isNotBlank() }?.let(::File)
    }

    private fun queryColumn(uri: Uri, column: String): String? = runCatching {
        context?.contentResolver?.query(uri, arrayOf(column), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(it.getColumnIndexOrThrow(column)) else null
        }
    }.getOrNull()

    private fun readEmbeddedFromUri(uri: Uri, knownExtension: String?): ParsedLyrics? {
        val appContext = context ?: return null
        val extension = if (com.ivor.ivormusic.BuildConfig.LOCAL_EDITION) {
            knownExtension?.takeIf(AUDIO_EXTENSION::matches)
                ?: queryColumn(uri, OpenableColumns.DISPLAY_NAME)
                    ?.substringAfterLast('.', missingDelimiterValue = "")
                    ?.takeIf(AUDIO_EXTENSION::matches)
        } else null
        val temp = File.createTempFile("koda_lyrics_", ".${extension ?: "m4a"}", appContext.cacheDir)
        try {
            val input = appContext.contentResolver.openInputStream(uri) ?: return null
            input.use { stream ->
                temp.outputStream().use { stream.copyTo(it) }
            }
            return readEmbeddedLyrics(temp)
        } finally {
            temp.delete()
        }
    }

    /**
     * The lyric files sitting in [directory], remembered until the directory
     * itself changes.
     *
     * Most libraries carry no sidecars at all, which is exactly the case that
     * reaches the listing: without this, every track change lists the whole
     * music folder again to find nothing, and these are the devices that keep
     * thousands of files on an SD card. Keyed on `lastModified` so a sidecar
     * dropped in while the app is running is still picked up - adding or
     * removing a file bumps its directory's timestamp.
     */
    private fun sidecarsIn(directory: File): List<File> {
        val stamp = directory.lastModified()
        sidecarCache[directory.path]?.takeIf { it.stamp == stamp }?.let { return it.files }

        val files = runCatching {
            directory.listFiles { candidate: File ->
                candidate.isFile && candidate.extension.lowercase() in SIDECAR_EXTENSIONS
            }?.toList()
        }.onFailure {
            KLog.w(TAG, "Could not list ${directory.name} for lyric sidecars", it)
        }.getOrNull().orEmpty()

        sidecarCache[directory.path] = CachedSidecars(stamp, files)
        return files
    }

    private fun readSidecar(file: File): String? = runCatching {
        if (file.length() !in 1..MAX_SIDECAR_BYTES) return@runCatching null
        decodeSidecar(file.readBytes())
    }.onFailure {
        KLog.w(TAG, "Could not read lyric sidecar ${file.name}", it)
    }.getOrNull()

    /**
     * Decode a lyric sidecar, honoring a byte order mark.
     *
     * UTF-8 is the right default and the only encoding [LyricsParser] strips a
     * BOM for, but Windows editors save "Unicode" .lrc files as UTF-16 with
     * one, and reading those as UTF-8 does not fail. It yields a string of
     * replacement characters that no longer looks like LRC, so it parses as
     * plain text: the player shows a screen of garbage *and*, because a local
     * hit stops the search, never falls through to the embedded tag or a
     * provider. Sniffing two bytes is the whole fix. A file without a mark is
     * UTF-8, which is what every lyric tool other than Notepad writes.
     */
    private fun decodeSidecar(bytes: ByteArray): String = when {
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        else -> String(bytes, Charsets.UTF_8)
    }

    private fun ParsedLyrics.toResult(provider: String) = LyricsResult.Success(
        lines = lines,
        provider = provider,
        syncType = syncType
    )

    companion object {
        const val TAG = "LocalLyricsSource"
        const val MAX_SIDECAR_BYTES = 2L * 1024L * 1024L
        const val MAX_EMBEDDED_LYRICS_CHARS = 2 * 1024 * 1024
        const val MAX_CACHED_DIRECTORIES = 8
        private const val MAX_OPUS_TAGS_BYTES = 32 * 1024 * 1024
        val SIDECAR_EXTENSIONS = if (com.ivor.ivormusic.BuildConfig.LOCAL_EDITION) {
            listOf("lrc", "ttml", "txt")
        } else {
            listOf("lrc", "ttml")
        }
        private val AUDIO_EXTENSION = Regex("[A-Za-z0-9]{1,8}")

        private fun isReadableFile(file: File): Boolean = file.isFile && file.canRead()

        private fun parseEmbeddedText(content: String?): ParsedLyrics? =
            content?.takeIf { it.length <= MAX_EMBEDDED_LYRICS_CHARS }?.let(LyricsParser::parseLocal)

        private fun readEmbeddedLyrics(audioFile: File): ParsedLyrics? {
            if (!isReadableFile(audioFile)) return null
            if (audioFile.extension.equals("opus", ignoreCase = true)) {
                val comments = audioFile.inputStream().use(::opusComments) ?: return null
                fun field(key: String) = comments.firstOrNull { it.first.equals(key, ignoreCase = true) }?.second
                return parseEmbeddedText(field("LYRICS"))
                    ?: field("UNSYNCEDLYRICS")
                        ?.takeIf { it.length <= MAX_EMBEDDED_LYRICS_CHARS }
                        ?.let(LyricsParser::parseUnsyncedText)
            }
            val tag = AudioFileIO.read(audioFile).tag ?: return null
            if (!com.ivor.ivormusic.BuildConfig.LOCAL_EDITION) {
                return parseEmbeddedText(tag.getFirst(FieldKey.LYRICS))
            }
            val id3 = when (tag) {
                is AbstractID3v2Tag -> tag
                is Id3SupportingTag -> tag.getID3Tag()
                else -> null
            }
            if (id3 != null) {
                for (frameId in listOf(ID3v24Frames.FRAME_ID_SYNC_LYRIC, ID3v22Frames.FRAME_ID_V2_SYNC_LYRIC)) {
                    for (frame in id3.getFields(frameId)) {
                        val body = (frame as? AbstractID3v2Frame)?.body as? FrameBodySYLT ?: continue
                        val payload = body.lyrics ?: continue
                        if (payload.size > MAX_EMBEDDED_LYRICS_CHARS) continue
                        LyricsParser.decodeSylt(payload, body.textEncoding.toInt(), body.timeStampFormat)
                            ?.let { return it }
                    }
                }
            }

            val parsed = (id3 ?: tag).getAll(FieldKey.LYRICS).mapNotNull(::parseEmbeddedText)
            parsed.firstOrNull { it.syncType != LyricsSyncType.PLAIN }?.let { return it }
            parsed.firstOrNull()?.let { return it }

            val comments = when (tag) {
                is FlacTag -> tag.vorbisCommentTag
                is VorbisCommentTag -> tag
                else -> null
            }
            return comments?.getFirst("UNSYNCEDLYRICS")
                ?.takeIf { it.length <= MAX_EMBEDDED_LYRICS_CHARS }
                ?.let(LyricsParser::parseUnsyncedText)
        }

        /**
         * The Vorbis comments of an Ogg Opus stream, which jaudiotagger 3.0.1 cannot
         * read. They are the second packet; a cover can make it span many pages.
         */
        internal fun opusComments(input: InputStream): List<Pair<String, String>>? {
            val data = DataInputStream(BufferedInputStream(input))
            val packet = ByteArrayOutputStream()
            val header = ByteArray(27)
            val segment = ByteArray(255)
            var packetIndex = 0
            while (packetIndex < 2) {
                try {
                    data.readFully(header)
                } catch (e: EOFException) {
                    return null
                }
                if (String(header, 0, 4, Charsets.US_ASCII) != "OggS") return null
                val lacing = ByteArray(header[26].toInt() and 0xFF).also(data::readFully)
                for (value in lacing) {
                    val size = value.toInt() and 0xFF
                    data.readFully(segment, 0, size)
                    if (packetIndex == 1) {
                        if (packet.size() + size > MAX_OPUS_TAGS_BYTES) return null
                        packet.write(segment, 0, size)
                    }
                    if (size < 255 && ++packetIndex == 2) break
                }
            }
            val bytes = packet.toByteArray()
            if (bytes.size < 16 || String(bytes, 0, 8, Charsets.US_ASCII) != "OpusTags") return null
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            buffer.position(8)
            val vendorLength = buffer.int
            buffer.position(buffer.position() + vendorLength)
            val count = buffer.int
            val comments = mutableListOf<Pair<String, String>>()
            repeat(count) {
                val length = buffer.int
                val entry = String(bytes, buffer.position(), length, Charsets.UTF_8)
                buffer.position(buffer.position() + length)
                comments += entry.substringBefore('=') to entry.substringAfter('=', "")
            }
            return comments
        }

        /**
         * Content-URI counterpart used by downloads in scoped shared storage.
         * Their explicit LRC companion is the fast path; copying the M4A into
         * cache is only a recovery path if that sidecar was removed while the
         * embedded tag still survives.
         */
        fun forContext(context: Context): LocalLyricsSource {
            val appContext = context.applicationContext
            return LocalLyricsSource(
                sharedSidecarReader = { song ->
                    song.lyricsUri?.let { uri -> readContentUri(appContext, uri, MAX_SIDECAR_BYTES) }
                },
                context = appContext
            )
        }

        private fun readContentUri(context: Context, uri: Uri, maxBytes: Long): String? {
            return context.contentResolver.openInputStream(uri)?.use { input ->
                readBounded(input, maxBytes)?.let(::decodeSharedSidecar)
            }
        }

        /**
         * API-30-safe equivalent of reading at most one byte past the limit.
         * InputStream.readNBytes did not reach Android until API 33.
         */
        internal fun readBounded(input: InputStream, maxBytes: Long): ByteArray? {
            require(maxBytes in 0 until Int.MAX_VALUE.toLong())
            val hardLimit = (maxBytes + 1L).toInt()
            val output = ByteArrayOutputStream(minOf(DEFAULT_BUFFER_SIZE, hardLimit))
            val buffer = ByteArray(minOf(DEFAULT_BUFFER_SIZE, hardLimit))
            var total = 0

            while (total < hardLimit) {
                val read = input.read(buffer, 0, minOf(buffer.size, hardLimit - total))
                if (read < 0) break
                if (read == 0) {
                    val oneByte = input.read()
                    if (oneByte < 0) break
                    output.write(oneByte)
                    total++
                    continue
                }
                output.write(buffer, 0, read)
                total += read
            }

            return if (total > maxBytes) null else output.toByteArray()
        }

        private fun decodeSharedSidecar(bytes: ByteArray): String = when {
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> String(bytes, Charsets.UTF_8)
        }
    }
}
