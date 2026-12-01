package com.ivor.ivormusic.data

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.request.Options
import okio.Buffer

data class EmbeddedArtwork(val uri: Uri)

class EmbeddedArtworkFetcher private constructor(
    private val context: Context,
    private val data: EmbeddedArtwork,
) : Fetcher {
    override suspend fun fetch(): SourceResult? {
        val retriever = MediaMetadataRetriever()
        val picture = try {
            retriever.setDataSource(context, data.uri)
            retriever.embeddedPicture
        } finally {
            retriever.release()
        } ?: return null

        return SourceResult(
            source = ImageSource(Buffer().write(picture), context),
            mimeType = null,
            dataSource = DataSource.DISK,
        )
    }

    class Factory : Fetcher.Factory<EmbeddedArtwork> {
        override fun create(
            data: EmbeddedArtwork,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher? = when (data.uri.scheme) {
            ContentResolver.SCHEME_FILE, ContentResolver.SCHEME_CONTENT ->
                EmbeddedArtworkFetcher(options.context, data)
            else -> null
        }
    }

    class ArtworkKeyer : Keyer<EmbeddedArtwork> {
        override fun key(data: EmbeddedArtwork, options: Options): String =
            "embedded-artwork:${data.uri}"
    }
}
