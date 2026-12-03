package com.ivor.ivormusic.service

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.ivor.ivormusic.data.PlaylistDisplayItem
import com.ivor.ivormusic.data.PlaylistRepository
import com.ivor.ivormusic.data.Song
import com.ivor.ivormusic.data.SongRepository
import com.ivor.ivormusic.data.SongSource
import com.ivor.ivormusic.data.StatsRepository
import com.ivor.ivormusic.data.ThemePreferences
import com.ivor.ivormusic.util.KLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.LinkedHashMap

/**
 * The media browse tree Android Auto and other media browsers walk: root tabs,
 * the Library's categories, playlists and search.
 *
 * Every store is read through a service-owned, bounded cache. Blocking
 * repository work outlives a timed-out waiter, so another Auto request joins
 * it instead of duplicating it.
 *
 * A profile switch bumps [generation]; any request started under the old one
 * is answered with an error rather than the old profile's library.
 *
 * Main-thread owned, apart from the caches' own loaders on [ioScope].
 *
 * @param localSongCache lets tests seed device songs directly.
 */
@UnstableApi
internal class MusicBrowseTree(
    private val context: Context,
    private val mainScope: CoroutineScope,
    ioScope: CoroutineScope,
    private val likedSongs: () -> List<Song>,
    private val statsRepository: () -> StatsRepository,
    private val songRepository: () -> SongRepository,
    private val preferences: () -> ThemePreferences,
    private val notifyChildrenChanged: (parentId: String, itemCount: Int) -> Unit,
    localSongCache: MediaBrowseCache<String, List<Song>>? = null,
) {
    private val localPlaylists by lazy { PlaylistRepository(context) }

    private val localBrowseSongs: MediaBrowseCache<String, List<Song>> = localSongCache ?: MediaBrowseCache(ioScope,
        ttlForValue = { if (it.isEmpty()) 15_000L else 5 * 60 * 1000L },
        onUpdated = { id, songs -> mainScope.launch {
            if (localBrowseSongs.peek(id) === songs) notifyChildrenChanged(id, songs.size)
        } })

    private data class SearchKey(val browser: MediaSession.ControllerInfo, val query: String)

    // Keep terminal errors for the legacy bridge's follow-up request.
    private val searchResults = object : LinkedHashMap<SearchKey, LibraryResult<ImmutableList<MediaItem>>>(32, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<SearchKey, LibraryResult<ImmutableList<MediaItem>>>,
        ): Boolean = size > 32
    }

    /** Bumped on every profile switch; a request that sees it change gives up. */
    var generation = 0L
        private set

    /** Forget everything the old profile's library put in the tree. */
    fun invalidate() {
        generation++
        localBrowseSongs.clear()
        searchResults.clear()
    }

    fun onDisconnected(controller: MediaSession.ControllerInfo) {
        searchResults.keys.removeAll { it.browser == controller }
    }

    // --- Callback answers ---

    fun libraryRoot(): ListenableFuture<LibraryResult<MediaItem>> =
        Futures.immediateFuture(
            LibraryResult.ofItem(
                buildRootItem(),
                MediaLibraryService.LibraryParams.Builder().setExtras(contentStyleExtras(GRID_ITEM, LIST_ITEM)).build(),
            )
        )

    fun item(mediaId: String): ListenableFuture<LibraryResult<MediaItem>> {
        // Clients use this to restore state or verify a single item after
        // reconnecting. The default answer is an error, which some
        // browsers treat as "this app's tree is gone" - so resolve real
        // answers from the same stores the browse tree serves.
        if (mediaId == "root") {
            return Futures.immediateFuture(LibraryResult.ofItem(buildRootItem(), null))
        }
        return browseResult {
            (rootItems() + libraryItems()).firstOrNull { it.mediaId == mediaId }?.let {
                return@browseResult LibraryResult.ofItem(it, null)
            }
            if (mediaId.startsWith("PLAYLIST_")) {
                val playlistId = mediaId.removePrefix("PLAYLIST_")
                val playlist = playlistsForBrowse()
                    .firstOrNull { it.url == playlistId }
                if (playlist != null) {
                    return@browseResult LibraryResult.ofItem(playlistEntry(playlist), null)
                }
            }
            findSong(mediaId)?.let { song ->
                return@browseResult LibraryResult.ofItem(toBrowseItem(song), null)
            }
            LibraryResult.ofError(SessionResult.RESULT_ERROR_BAD_VALUE)
        }
    }

    fun children(
        parentId: String,
        page: Int,
        pageSize: Int,
        params: MediaLibraryService.LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        if (page < 0 || pageSize <= 0) {
            return Futures.immediateFuture(LibraryResult.ofError(SessionResult.RESULT_ERROR_BAD_VALUE))
        }
        if (parentId == "root") {
            return Futures.immediateFuture(LibraryResult.ofItemList(mediaBrowsePage(rootItems(), page, pageSize), params))
        }
        return browseResult {
            val items = childrenOf(parentId)
            LibraryResult.ofItemList(mediaBrowsePage(items, page, pageSize), params)
        }
    }

    fun search(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        params: MediaLibraryService.LibraryParams?,
    ): ListenableFuture<LibraryResult<Void>> = mainScope.future {
        val started = generation
        val result = loadSearch(query, params)
        if (started != generation) {
            // Complete the legacy request, but never expose the old profile.
            session.notifySearchResultChanged(browser, query, 0, params)
            return@future LibraryResult.ofError(SessionResult.RESULT_ERROR_INVALID_STATE)
        }
        searchResults[SearchKey(browser, query.trim())] = result
        // Required even for zero results/errors. Media3's legacy bridge
        // ignores the returned future and waits for this notification.
        session.notifySearchResultChanged(browser, query, result.value?.size ?: 0, params)
        if (result.resultCode == LibraryResult.RESULT_SUCCESS) LibraryResult.ofVoid()
        else LibraryResult.ofError(result.resultCode)
    }

    fun searchResult(
        browser: MediaSession.ControllerInfo,
        query: String,
        page: Int,
        pageSize: Int,
        params: MediaLibraryService.LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = browseResult {
        if (page < 0 || pageSize <= 0) {
            return@browseResult LibraryResult.ofError(SessionResult.RESULT_ERROR_BAD_VALUE)
        }
        val result = searchResults[SearchKey(browser, query.trim())]
            ?: loadSearch(query, params)
        val items = result.value
        if (result.resultCode != LibraryResult.RESULT_SUCCESS || items == null) {
            LibraryResult.ofError(result.resultCode)
        } else {
            LibraryResult.ofItemList(mediaBrowsePage(items, page, pageSize), params)
        }
    }

    // --- Lookups shared with playback ---

    suspend fun findSong(mediaId: String): Song? = deviceSongsById()[mediaId]

    suspend fun searchSongs(query: String): List<Song> {
        val term = query.trim()
        if (term.isEmpty()) return emptyList()
        return deviceSongs().filter {
            "${it.title} ${it.artist}".contains(term, ignoreCase = true) ||
                "${it.artist} ${it.title}".contains(term, ignoreCase = true)
        }
    }

    fun toBrowseItem(song: Song): MediaItem {
        val extras = contentStyleExtras(LIST_ITEM, LIST_ITEM).apply {
            song.filePath?.let { putString(EXTRA_SONG_FILE_PATH, it) }
            song.lyricsUri?.takeIf { it.isDeviceMediaUri() }?.let { putString(EXTRA_SONG_LYRICS_URI, it.toString()) }
        }
        val builder = MediaItem.Builder()
            .setMediaId(song.id)
            .setMediaMetadata(MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setAlbumTitle(song.album)
                .setLocalSongTags(song)
                .setDurationMs(song.duration.takeIf { it > 0L })
                .setArtworkUri(song.albumArtUri.forSessionArtwork())
                .setTrackNumber(song.trackNumber)
                .setDiscNumber(song.discNumber)
                .setReleaseYear(song.releaseYear)
                .setExtras(extras)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .build())
        if (song.isDeviceSong()) {
            builder.setUri(song.uri)
        }
        return builder.build()
    }

    // --- The tree ---

    /** Return a terminal library error instead of an exceptional/hanging callback. */
    private fun <T : Any> browseResult(block: suspend () -> LibraryResult<T>): ListenableFuture<LibraryResult<T>> =
        mainScope.future {
            val started = generation
            try {
                val result = withTimeout(10_000L) { block() }
                if (started == generation) result
                else LibraryResult.ofError(SessionResult.RESULT_ERROR_INVALID_STATE)
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                KLog.w(TAG, "Media browse request timed out", e)
                LibraryResult.ofError(SessionResult.RESULT_ERROR_IO)
            } catch (e: kotlinx.coroutines.CancellationException) {
                currentCoroutineContext().ensureActive()
                LibraryResult.ofError(SessionResult.RESULT_ERROR_INVALID_STATE)
            } catch (e: Exception) {
                KLog.e(TAG, "Media browse request failed", e)
                LibraryResult.ofError(SessionResult.RESULT_ERROR_IO)
            }
        }

    private suspend fun loadSearch(
        query: String,
        params: MediaLibraryService.LibraryParams?,
    ): LibraryResult<ImmutableList<MediaItem>> = try {
        withTimeout(10_000L) {
            LibraryResult.ofItemList(searchSongs(query).map(::toBrowseItem), params)
        }
    } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
        KLog.w(TAG, "Media browse search timed out", e)
        LibraryResult.ofError(SessionResult.RESULT_ERROR_IO)
    } catch (e: kotlinx.coroutines.CancellationException) {
        currentCoroutineContext().ensureActive()
        LibraryResult.ofError(SessionResult.RESULT_ERROR_INVALID_STATE)
    } catch (e: Exception) {
        KLog.e(TAG, "Media browse search failed", e)
        LibraryResult.ofError(SessionResult.RESULT_ERROR_IO)
    }

    private fun rootItems(): ImmutableList<MediaItem> = ImmutableList.of(
        browsableCategoryItem("LIBRARY", "Library"),
        browsableCategoryItem("PLAYLISTS", "Playlists"),
    )

    private fun libraryItems(): ImmutableList<MediaItem> = ImmutableList.of(
        browsableCategoryItem("LIKED", "Liked Songs"),
        browsableCategoryItem("RECENT", "Recently Played"),
        browsableCategoryItem("LOCAL_SONGS", "On This Device"),
    )

    private fun browsableCategoryItem(
        mediaId: String,
        title: String,
    ): MediaItem =
        MediaItem.Builder()
            .setMediaId(mediaId)
            .setMediaMetadata(MediaMetadata.Builder()
                .setTitle(title)
                // Categories carry no song art of their own, and head units
                // render artless grid tiles as a broken-image glyph - the
                // warning triangles in the field photo. A deterministic tile
                // from AutoArtworkProvider instead (content:// PNG, offline).
                .setArtworkUri(AutoArtwork.categoryKey(mediaId)?.let { AutoArtwork.uriFor(context, it) })
                .setExtras(contentStyleExtras(GRID_ITEM, LIST_ITEM))
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .build())
            .build()

    private suspend fun childrenOf(parentId: String): List<MediaItem> = when (parentId) {
        "LIBRARY" -> libraryItems()
        "PLAYLISTS" -> playlistsForBrowse().map(::playlistEntry)
        "LIKED" -> deviceBackedRows(likedSongs()).map(::toBrowseItem)
        "RECENT" -> localBrowseSongs.get(parentId) { recentlyPlayedSongs() }.map(::toBrowseItem)
        "LOCAL_SONGS" -> localBrowseSongs.get(parentId) { localDeviceSongs() }.map(::toBrowseItem)
        else -> {
            require(parentId.startsWith("PLAYLIST_")) { "Unknown browse parent" }
            val playlistId = parentId.removePrefix("PLAYLIST_")
            val rows = localPlaylistRows().firstOrNull { it.id == playlistId }?.songs.orEmpty()
            deviceBackedRows(rows).map(::toBrowseItem)
        }
    }

    private suspend fun localPlaylistRows() = withContext(Dispatchers.IO) { localPlaylists.userPlaylists.value }

    private suspend fun playlistsForBrowse(): List<PlaylistDisplayItem> {
        val deviceSongs = deviceSongsById()
        // A folder with nothing on this device to play would open empty in the car.
        return localPlaylistRows().mapNotNull { playlist ->
            val songs = playlist.songs.mapNotNull { deviceSongs[it.id] }
            playlist.copy(songs = songs).takeIf { songs.isNotEmpty() }?.toDisplayItem()
        }
    }

    private suspend fun deviceBackedRows(rows: List<Song>): List<Song> {
        if (rows.isEmpty()) return rows
        val deviceSongs = deviceSongsById()
        return rows.mapNotNull { deviceSongs[it.id] }
    }

    private suspend fun deviceSongsById(): Map<String, Song> = deviceSongs().associateBy(Song::id)

    private suspend fun deviceSongs(): List<Song> =
        localBrowseSongs.get("LOCAL_SONGS") { localDeviceSongs() }
            .filter { it.isDeviceSong() }
            .distinctBy(Song::id)

    private fun Song.isDeviceSong(): Boolean = source == SongSource.LOCAL && uri.isDeviceMediaUri()

    private fun playlistEntry(playlist: PlaylistDisplayItem): MediaItem {
        return MediaItem.Builder()
            .setMediaId("PLAYLIST_${playlist.url}")
            .setMediaMetadata(MediaMetadata.Builder()
                .setTitle(playlist.name)
                .setSubtitle(playlist.uploaderName)
                .setArtworkUri(playlist.thumbnailUrl.toArtworkUri())
                .setExtras(contentStyleExtras(LIST_ITEM, LIST_ITEM))
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .build())
            .build()
    }

    /** History stores IDs without local URIs, so join it to the device library. */
    private suspend fun recentlyPlayedSongs(): List<Song> =
        try {
            val history = statsRepository().loadHistory()
            val deviceSongs = deviceSongsById()
            history.asSequence()
                .mapNotNull { deviceSongs[it.songId] }
                .distinctBy(Song::id)
                .take(RECENTLY_PLAYED_LIMIT)
                .toList()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            KLog.e(TAG, "Failed to load listening history for browse", e)
            emptyList()
        }

    private suspend fun localDeviceSongs(): List<Song> =
        try {
            val prefs = preferences()
            val songs = songRepository().getSongs(
                excludedFolders = prefs.excludedFolders.value,
                manualScan = prefs.manualScanEnabled.value
            )
            songs.filter { it.isDeviceSong() }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            KLog.e(TAG, "Failed to scan device library for browse", e)
            emptyList()
        }

    /**
     * A usable artwork [Uri], or null when there is no artwork.
     *
     * `Uri.parse("")` yields an empty Uri rather than "no artwork", and a media
     * browser handed one tries to load it and fails. Android Auto can fail the
     * whole item on that, not just the picture, so a missing thumbnail has to
     * mean the field is absent.
     */
    private fun String?.toArtworkUri(): Uri? =
        this?.takeIf { it.isNotBlank() }?.let(Uri::parse).forSessionArtwork()

    /**
     * Content style hints tell Auto how to render each item: as a grid or a
     * list, as browsable or playable. Set per item rather than only at the
     * root, because the root hints alone leave deeper levels to the client's
     * default - which is why every category renders as a grid and every song
     * list as a list.
     */
    private fun contentStyleExtras(browsableHint: Int, playableHint: Int): android.os.Bundle =
        android.os.Bundle().apply {
            putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED", true)
            putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", browsableHint)
            putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", playableHint)
        }

    private fun buildRootItem(): MediaItem =
        MediaItem.Builder()
            .setMediaId("root")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Root")
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .build()
            )
            .build()

    private companion object {
        const val TAG = "MusicService"
        // Cap on the "Recently Played" browse node - a car screen does not
        // want thousands of history rows, just what you have been listening to.
        const val RECENTLY_PLAYED_LIMIT = 50
        // android.media.browse.ContentStyle values: how Auto renders items.
        const val LIST_ITEM = 1
        const val GRID_ITEM = 2
    }
}
