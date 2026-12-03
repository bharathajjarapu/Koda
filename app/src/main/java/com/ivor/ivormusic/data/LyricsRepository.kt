package com.ivor.ivormusic.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Loads lyrics stored with a device audio file. */
class LyricsRepository internal constructor(
    context: Context? = null,
    private val localLyricsSource: LocalLyricsSource =
        context?.let(LocalLyricsSource::forContext) ?: LocalLyricsSource()
) {
    @Suppress("UNUSED_PARAMETER")
    suspend fun fetchLyrics(song: Song, allowRemote: Boolean = true): LyricsResult = withContext(Dispatchers.IO) {
        localLyricsSource.find(song) ?: LyricsResult.NotFound
    }

    /** Kept public for callers that need to parse imported LRC text. */
    fun parseLrc(lrcContent: String): List<LrcLine> =
        LyricsParser.parseLrc(lrcContent)?.lines.orEmpty()
}
