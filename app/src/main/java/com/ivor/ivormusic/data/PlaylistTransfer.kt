package com.ivor.ivormusic.data

import java.io.ByteArrayOutputStream
import java.io.InputStream

data class ImportedTrack(
    val title: String,
    val artist: String,
    val durationMs: Long,
    val path: String? = null,
    val album: String? = null,
)

data class ImportedPlaylist(val name: String, val tracks: List<ImportedTrack>)

data class PlaylistImportFile(val playlists: List<ImportedPlaylist> = emptyList())

/** Device playlist interchange in M3U/M3U8 and CSV. */
object PlaylistTransfer {

    private const val MAX_TEXT_BYTES = 8 * 1024 * 1024
    private const val CSV_HEADER = "Track name,Artist name,Album,Duration (seconds),URL"
    private val uriScheme = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

    fun read(input: InputStream, fallbackName: String): PlaylistImportFile {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (bytes.size() + count > MAX_TEXT_BYTES) return PlaylistImportFile()
            bytes.write(buffer, 0, count)
        }
        val source = bytes.toString(Charsets.UTF_8.name()).trimStart('\uFEFF')
        val tracks = if (source.lineSequence().firstOrNull()?.equals(CSV_HEADER, ignoreCase = true) == true) {
            parseCsv(source)
        } else {
            parseM3u(source)
        }
        return if (tracks.isEmpty()) PlaylistImportFile()
        else PlaylistImportFile(playlists = listOf(ImportedPlaylist(fallbackName, tracks)))
    }

    private fun isDeviceLocation(path: String): Boolean {
        if (path.isBlank() || path.any(Char::isISOControl)) return false
        if (path.startsWith("//") || path.startsWith("\\\\")) return false
        val scheme = uriScheme.find(path)?.value ?: return true
        return scheme.equals("file:", ignoreCase = true) || scheme.equals("content:", ignoreCase = true) ||
            (scheme.length == 2 && (path.getOrNull(2) == '/' || path.getOrNull(2) == '\\'))
    }

    fun parseM3u(text: String): List<ImportedTrack> {
        val out = mutableListOf<ImportedTrack>()
        var pendingTitle: String? = null
        var pendingArtist = ""
        var pendingDuration = 0L
        text.trimStart('﻿').lineSequence().map { it.trim() }.forEach { line ->
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val body = line.substringAfter(':', "")
                    val seconds = body.substringBefore(',').substringBefore(' ').trim().toLongOrNull()
                    pendingDuration = secondsToMillis(seconds)
                    val display = body.substringAfter(',', "").trim()
                    val split = display.indexOf(" - ")
                    if (split > 0) {
                        pendingArtist = display.substring(0, split).trim()
                        pendingTitle = display.substring(split + 3).trim()
                    } else {
                        pendingArtist = ""
                        pendingTitle = display.ifBlank { null }
                    }
                }
                line.startsWith("#") -> Unit
                else -> {
                    if (isDeviceLocation(line)) {
                        val fileName = line.substringAfterLast('/').substringAfterLast('\\')
                        out += ImportedTrack(
                            title = pendingTitle ?: fileName.substringBeforeLast('.').ifBlank { line },
                            artist = pendingArtist,
                            durationMs = pendingDuration,
                            path = line,
                        )
                    }
                    pendingTitle = null
                    pendingArtist = ""
                    pendingDuration = 0L
                }
            }
        }
        return out
    }

    fun buildM3u(songs: List<Song>): String = buildString {
        append("#EXTM3U\n")
        songs.forEach { song ->
            if (song.source != SongSource.LOCAL) return@forEach
            val location = deviceLocation(song) ?: return@forEach
            val seconds = if (song.duration > 0) song.duration / 1000 else -1
            val artist = song.artist.takeUnless { isUnknownArtist(it) }
            val label = if (artist != null) "$artist - ${song.title}" else song.title
            append("#EXTINF:").append(seconds).append(',')
                .append(label.replace('\r', ' ').replace('\n', ' ')).append('\n')
            append(location).append('\n')
        }
    }

    private fun deviceLocation(song: Song): String? =
        song.filePath?.takeIf(::isDeviceLocation) ?: song.uri?.toString()?.takeIf(::isDeviceLocation)

    /** Keep the existing CSV columns so older exports can still be read. */
    fun buildCsv(songs: List<Song>): String = buildString {
        append(CSV_HEADER).append("\r\n")
        songs.forEach { song ->
            if (song.source != SongSource.LOCAL) return@forEach
            val location = deviceLocation(song) ?: return@forEach
            val fields = listOf(
                song.title,
                song.artist.takeUnless { isUnknownArtist(it) }.orEmpty(),
                song.album,
                if (song.duration > 0) (song.duration / 1000).toString() else "",
                location,
            )
            append(fields.joinToString(",") { csvField(it) }).append("\r\n")
        }
    }

    internal fun csvField(value: String): String {
        val flat = value.replace("\r", " ").replace("\n", " ")
        return if (flat.any { it == ',' || it == '"' }) "\"" + flat.replace("\"", "\"\"") + "\"" else flat
    }

    private fun parseCsv(source: String): List<ImportedTrack> =
        source.lineSequence().drop(1).mapNotNull { line ->
            val fields = csvFields(line)
            if (fields.size != 5 || fields[0].isBlank()) return@mapNotNull null
            val location = fields[4].takeIf(String::isNotBlank)
            if (location != null && !isDeviceLocation(location)) return@mapNotNull null
            ImportedTrack(
                title = fields[0],
                artist = fields[1],
                durationMs = secondsToMillis(fields[3].toLongOrNull()),
                path = location,
                album = fields[2],
            )
        }.toList()

    private fun secondsToMillis(seconds: Long?): Long =
        seconds?.takeIf { it in 1..Long.MAX_VALUE / 1000 }?.times(1000) ?: 0L

    private fun csvFields(line: String): List<String> {
        val fields = mutableListOf<String>()
        var offset = 0
        while (true) {
            if (line.getOrNull(offset) == '"') {
                val field = StringBuilder()
                offset++
                while (true) {
                    val quote = line.indexOf('"', offset)
                    if (quote < 0) return emptyList()
                    field.append(line, offset, quote)
                    offset = quote + 1
                    if (line.getOrNull(offset) != '"') break
                    field.append('"')
                    offset++
                }
                fields.add(field.toString())
            } else {
                val end = line.indexOf(',', offset).takeIf { it >= 0 } ?: line.length
                fields.add(line.substring(offset, end))
                offset = end
            }
            if (offset == line.length) return fields
            if (fields.size == 5 || line[offset++] != ',') return emptyList()
        }
    }
}
