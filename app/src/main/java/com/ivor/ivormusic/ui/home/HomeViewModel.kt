package com.ivor.ivormusic.ui.home
import com.ivor.ivormusic.util.KLog

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.ivor.ivormusic.ui.theme.playlistCoverSeeds
import androidx.lifecycle.viewModelScope
import com.ivor.ivormusic.data.Song
import com.ivor.ivormusic.data.SongRepository
import com.ivor.ivormusic.data.SongSource
import com.ivor.ivormusic.data.PlaylistTransfer
import com.ivor.ivormusic.data.EmbeddedArtwork
import com.ivor.ivormusic.data.FolderInfo
import com.ivor.ivormusic.data.PlaylistDisplayItem
import com.ivor.ivormusic.data.LikedSongsRepository
import com.ivor.ivormusic.data.isUnknownArtist
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.launch

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val app get() = getApplication<Application>()
    private val localRepository = SongRepository(application)
    private val playlistRepository = com.ivor.ivormusic.data.PlaylistRepository(application)
    private val searchHistoryRepository = com.ivor.ivormusic.data.SearchHistoryRepository(application)

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _pendingArtistPage = MutableStateFlow<String?>(null)
    val pendingArtistPage: StateFlow<String?> = _pendingArtistPage.asStateFlow()

    fun requestArtistPage(artistName: String) {
        _pendingArtistPage.value = artistName.takeIf { it.isNotBlank() }
    }

    fun consumeArtistPageRequest() {
        _pendingArtistPage.value = null
    }

    private val _searchHistory = MutableStateFlow(searchHistoryRepository.getHistory())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val likedSongsRepository = LikedSongsRepository(application)
    val likedSongs: StateFlow<List<Song>> = combine(
        _songs,
        likedSongsRepository.likedSongIds,
    ) { localSongs, likedIds ->
        localSongs.filter { it.id in likedIds }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userPlaylists: StateFlow<List<PlaylistDisplayItem>> = playlistRepository.userPlaylists
        .map { playlists ->
            playlists.map { playlist ->
                playlist.copy(songs = playlist.songs.filter { it.source == SongSource.LOCAL }).toDisplayItem()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localPlaylistIds: StateFlow<Set<String>> = playlistRepository.userPlaylists
        .map { playlists -> playlists.map { it.id }.toSet() }
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), emptySet())

    private val _recentlyPlayed = MutableStateFlow<List<Song>>(emptyList())
    val recentlyPlayed: StateFlow<List<Song>> = _recentlyPlayed.asStateFlow()

    private val _playCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val playCounts: StateFlow<Map<String, Int>> = _playCounts.asStateFlow()

    val isOnline: StateFlow<Boolean> = kotlinx.coroutines.flow.callbackFlow {
        val cm = getApplication<Application>()
            .getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
            as android.net.ConnectivityManager
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(
                network: android.net.Network,
                caps: android.net.NetworkCapabilities,
            ) {
                trySend(
                    caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                )
            }

            override fun onLost(network: android.net.Network) {
                trySend(false)
            }
        }
        trySend(hasNetworkConnection())
        val registered = runCatching { cm.registerDefaultNetworkCallback(callback) }.isSuccess
        awaitClose { if (registered) runCatching { cm.unregisterNetworkCallback(callback) } }
    }.distinctUntilChanged().stateIn(
        viewModelScope,
        kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
        true
    )

    fun hasNetworkConnection(): Boolean = try {
        val cm = getApplication<Application>()
            .getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
                as android.net.ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        // Unknown is treated as connected, so a permissions or API oddity does
        // not turn every empty feed into a bogus "check your connection".
        true
    }

    fun refreshRecentlyPlayed(limit: Int = 15): kotlinx.coroutines.Job =
        viewModelScope.launch {
            val profileId = activeProfileIdNow()
            val history = statsRepository.loadHistory().filter { it.source == SongSource.LOCAL }
            if (profileId != activeProfileIdNow()) return@launch
            _playCounts.value = history.groupingBy { it.songId }.eachCount()
            val localSongs = _songs.value.associateBy { it.id }
            val seen = mutableSetOf<String>()
            val recents = mutableListOf<Song>()
            for (entry in history) {
                if (!seen.add(entry.songId)) continue
                val song = localSongs[entry.songId]
                if (song != null) recents.add(song)
                if (recents.size >= limit) break
            }
            _recentlyPlayed.value = recents
        }

    init {
        observeProfileSwitches()
    }

    private fun observeProfileSwitches() {
        viewModelScope.launch {
            com.ivor.ivormusic.data.ProfileManager(getApplication())
                .activeProfileId
                .drop(1)
                .distinctUntilChanged()
                .collect { resetForProfileChange() }
        }
    }


    private fun resetForProfileChange() {
        _searchHistory.value = searchHistoryRepository.getHistory()
        _recentlyPlayed.value = emptyList()
        _playCounts.value = emptyMap()
        if (playHistoryProfileId != null) loadPlayHistory()
        refreshStats()
        refreshRecentlyPlayed()
    }

    fun loadSongs(excludedFolders: Set<String> = emptySet(), manualScan: Boolean = false) {
        val generation = ++scanGeneration
        scanJob?.cancel()
        lastDeviceScan = excludedFolders to manualScan
        scanJob = viewModelScope.launch {
            _isLoading.value = true
            try {
                libraryPart("device songs") {
                    _songs.value = localRepository.getSongs(excludedFolders, manualScan)
                }
            } finally {
                if (generation == scanGeneration) _isLoading.value = false
            }
        }
    }

    /**
     * The folders and scan mode of the last device scan, so the Library's
     * refresh rescans the same way. Null until the app can read device audio.
     */
    private var lastDeviceScan: Pair<Set<String>, Boolean>? = null
    private var scanJob: Job? = null
    private var scanGeneration = 0

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isLibraryRefreshing = MutableStateFlow(false)

    /** True only while a pull on the Library is being answered. */
    val isLibraryRefreshing: StateFlow<Boolean> = _isLibraryRefreshing.asStateFlow()
    private var libraryRefreshJob: Job? = null

    fun refreshLibrary() {
        if (libraryRefreshJob?.isActive == true) return
        libraryRefreshJob = viewModelScope.launch {
            _isLibraryRefreshing.value = true
            val startedAt = System.currentTimeMillis()
            try {
                kotlinx.coroutines.coroutineScope {
                    launch { libraryPart("device playlists") { playlistRepository.refreshPlaylists() } }
                    lastDeviceScan?.let { (folders, manual) ->
                        val generation = scanGeneration
                        launch {
                            libraryPart("device songs") {
                                scanJob?.join()
                                val songs = localRepository.getSongs(folders, manual)
                                if (generation == scanGeneration) _songs.value = songs
                            }
                        }
                    }
                }
            } finally {
                // A refresh that answers at once still shows that it ran.
                val shown = System.currentTimeMillis() - startedAt
                if (shown < 600L) kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    kotlinx.coroutines.delay(600L - shown)
                }
                _isLibraryRefreshing.value = false
            }
        }
    }

    private suspend fun libraryPart(name: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            KLog.e("HomeViewModel", "Library refresh: $name failed", e)
        }
    }

    /**
     * Get all available music folders for the folder exclusion UI.
     */
    suspend fun getAvailableFolders(): List<FolderInfo> {
        return localRepository.getAvailableFolders()
    }

    fun refresh(excludedFolders: Set<String> = emptySet(), manualScan: Boolean = false) {
        lastDeviceScan = excludedFolders to manualScan
        refreshLibrary()
    }

    suspend fun fetchPlaylistSongs(playlistId: String): List<Song> {
        val deviceSongs = _songs.value
        if (playlistId == "LM" || playlistId == "VLLM") {
            val likedIds = likedSongsRepository.getAllLikedSongIds()
            return deviceSongs.filter { it.id in likedIds }
        }
        val byId = deviceSongs.associateBy { it.id }
        val byPath = deviceSongs.mapNotNull { song -> song.filePath?.let { it to song } }.toMap()
        return playlistRepository.userPlaylists.value.firstOrNull { it.id == playlistId }?.songs.orEmpty()
            .filter { it.source == SongSource.LOCAL }
            .mapNotNull { stored ->
                byId[stored.id]?.takeIf { stored.filePath == null || it.filePath == stored.filePath }
                    ?: stored.filePath?.let { byPath[it] }
            }
    }

    /** Accent colors for a generated cover - see [playlistCoverSeeds]. */
    private fun coverSeedColors(): Pair<Int, Int>? = playlistCoverSeeds(getApplication())

    fun createLocalPlaylist(name: String, description: String?) {
        viewModelScope.launch {
            playlistRepository.createPlaylist(name, description, coverSeedColors())
        }
    }

    /** Replace a local playlist's artwork with an image the user picked. */
    fun setLocalPlaylistCover(playlistId: String, source: android.net.Uri) {
        viewModelScope.launch {
            playlistRepository.setCustomCover(playlistId, source)
        }
    }

    /**
     * Awaited variant for the playlist studio: the chosen cover is applied
     * before the new playlist's page opens, so it never flashes the generated
     * artwork first.
     */
    suspend fun applyLocalPlaylistCover(playlistId: String, source: android.net.Uri) {
        playlistRepository.setCustomCover(playlistId, source)
    }

    /**
     * Make a playlist's cover from its own songs' artwork: four different
     * covers as a grid, or the one cover there is. Different by image, so an
     * album listed four times is one tile rather than four of the same.
     *
     * @return false when no song had artwork that could be read.
     */
    suspend fun coverLocalPlaylistFromSongs(playlistId: String, songs: List<Song>): Boolean {
        val app = getApplication<Application>()
        val models = songs.asSequence()
            .mapNotNull { song -> song.albumArtUri ?: song.uri?.let(::EmbeddedArtwork) }
            .distinctBy { it.toString() }
            .take(12)
            .toList()
        val tiles = mutableListOf<android.graphics.Bitmap>()
        for (model in models) {
            if (tiles.size == 4) break
            val bitmap = try {
                val request = coil.request.ImageRequest.Builder(app)
                    .data(model)
                    .allowHardware(false)
                    .size(500)
                    .build()
                (coil.Coil.imageLoader(app).execute(request).drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (bitmap != null) tiles += bitmap
        }
        // Two or three covers would leave a hole in the grid; the first one
        // alone reads better than a grid with a gap.
        val laid = if (tiles.size >= 4) tiles else tiles.take(1)
        return playlistRepository.setCoverFromArtwork(playlistId, laid)
    }

    /** Drop a chosen cover and go back to the generated one. */
    fun resetLocalPlaylistCover(playlistId: String) {
        viewModelScope.launch {
            playlistRepository.resetCoverToGenerated(playlistId, coverSeedColors())
        }
    }

    fun addSongToLocalPlaylist(playlistId: String, song: Song) {
        viewModelScope.launch {
            playlistRepository.addSongToPlaylist(playlistId, song)
        }
    }

    /**
     * Append a selection of songs to a local playlist in one write, skipping
     * anything already in it. Suspend rather than fire-and-forget because the
     * import screen reports how many songs actually landed.
     */
    suspend fun addSongsToLocalPlaylist(playlistId: String, songs: List<Song>): Int =
        playlistRepository.addSongsToPlaylist(playlistId, songs)

    /**
     * Create a local playlist already holding [songs] - the playlist studio's
     * create action. Naming a playlist first and filling it later is valid.
     * @return the new playlist's id.
     */
    suspend fun createLocalPlaylistWithSongs(
        name: String,
        description: String?,
        songs: List<Song>
    ): String {
        val id = playlistRepository.createPlaylist(
            name.trim(),
            description?.trim()?.takeIf { it.isNotEmpty() },
            coverSeedColors()
        )
        val tracks = songs.distinctBy { it.id }
        if (tracks.isNotEmpty()) playlistRepository.replacePlaylistSongs(id, tracks)
        return id
    }

    data class PlaylistImportResult(
        val playlists: Int,
        val songs: Int,
        val missing: Int,
    )

    /** Null means the file was not a format we read. */
    suspend fun importPlaylists(uri: android.net.Uri): PlaylistImportResult? =
        withContext(Dispatchers.IO) {
            try {
                val fallbackName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
                    ?.ifBlank { null } ?: "Imported playlist"
                val file = app.contentResolver.openInputStream(uri)?.use { PlaylistTransfer.read(it, fallbackName) }
                    ?: return@withContext null
                if (file.playlists.isEmpty()) return@withContext null
                val device = _songs.value
                val byUri = device.mapNotNull { song -> song.uri?.toString()?.let { it to song } }.toMap()
                val byPath = device.mapNotNull { song -> song.filePath?.let { it to song } }.toMap()
                val byName = device.mapNotNull { song -> song.filePath?.substringAfterLast('/')?.let { it to song } }
                    .groupBy({ (name, _) -> name }, { (_, song) -> song })
                // Older CSV exports left the device location empty.
                val byMetadata = device.groupBy { song ->
                    Triple(song.title, song.artist.takeUnless(::isUnknownArtist).orEmpty(), song.album)
                }
                var songs = 0
                var missing = 0
                var created = 0
                file.playlists.forEach { playlist ->
                    val resolved = playlist.tracks.mapNotNull { track ->
                        val location = track.path?.replace('\\', '/')
                        val match = when {
                            location == null -> byMetadata[Triple(track.title, track.artist, track.album.orEmpty())]
                                ?.singleOrNull()
                            location.startsWith("file:", ignoreCase = true) ->
                                byUri[location] ?: android.net.Uri.parse(location).path?.let { byPath[it] }
                            location.startsWith("content:", ignoreCase = true) -> byUri[location]
                            else -> byPath[location] ?: byName[location.substringAfterLast('/')]?.singleOrNull()
                        }
                        if (match == null) missing++
                        match
                    }.distinctBy { it.id }
                    if (resolved.isNotEmpty()) {
                        createLocalPlaylistWithSongs(playlist.name, null, resolved)
                        created++
                        songs += resolved.size
                    }
                }
                PlaylistImportResult(created, songs, missing)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                KLog.w("HomeViewModel", "Playlist import failed", e)
                null
            }
        }

    /** Write a playlist's songs out as m3u8, or as CSV when [csv]. */
    suspend fun exportPlaylist(songs: List<Song>, uri: android.net.Uri, csv: Boolean = false): Boolean =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val text = if (csv) {
                    com.ivor.ivormusic.data.PlaylistTransfer.buildCsv(songs)
                } else {
                    com.ivor.ivormusic.data.PlaylistTransfer.buildM3u(songs)
                }
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use {
                    it.write(text.toByteArray(Charsets.UTF_8))
                } != null
            }.getOrDefault(false)
        }

    /**
     * What the playlist studio seeds its suggestion chips from: recency-ranked
     * favorites (as playable [Song]s), top artists and recent searches. Built
     * on demand rather than held as state - it reads the whole play history
     * and only the studio ever needs it.
     */
    data class PlaylistSeedProfile(
        val favorites: List<Song>,
        val topArtists: List<String>,
        val recentSearches: List<String>
    )

    suspend fun buildPlaylistSeedProfile(): PlaylistSeedProfile {
        val deviceSongs = _songs.value.associateBy { it.id }
        val recentSongs = statsRepository.loadHistory().asSequence()
            .filter { it.source == SongSource.LOCAL }
            .mapNotNull { deviceSongs[it.songId] }
            .distinctBy { it.id }
            .toList()
        return PlaylistSeedProfile(
            favorites = recentSongs.take(20),
            topArtists = recentSongs.map { it.artist }.distinct().take(4),
            recentSearches = searchHistoryRepository.getHistory().take(3)
        )
    }

    fun updateLocalPlaylist(playlistId: String, name: String, description: String?) {
        viewModelScope.launch {
            playlistRepository.updatePlaylist(playlistId, name, description, coverSeedColors())
        }
    }

    fun deleteLocalPlaylist(playlistId: String) {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlistId)
        }
    }

    fun moveSongInLocalPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            playlistRepository.moveSongInPlaylist(playlistId, fromIndex, toIndex)
        }
    }

    /** Store durations now available from the device scan for older playlist entries. */
    suspend fun backfillLocalPlaylistDurations(playlistId: String, songs: List<Song>): Map<String, Long> {
        val byId = _songs.value.associateBy { it.id }
        val found = songs.asSequence()
            .filter { it.source == SongSource.LOCAL && it.duration <= 0 }
            .mapNotNull { song -> byId[song.id]?.duration?.takeIf { it > 0 }?.let { song.id to it } }
            .toMap()
        playlistRepository.updateSongDurations(playlistId, found)
        return found
    }

    fun replaceLocalPlaylistSongs(playlistId: String, songs: List<Song>) {
        viewModelScope.launch {
            playlistRepository.replacePlaylistSongs(playlistId, songs)
        }
    }

    // Stats
    private val statsRepository = com.ivor.ivormusic.data.StatsRepository(application)
    private val _globalStats = MutableStateFlow(com.ivor.ivormusic.data.GlobalStats())
    val globalStats: StateFlow<com.ivor.ivormusic.data.GlobalStats> = _globalStats.asStateFlow()

    // Plays per day for the last 7 days, keyed "M/d" (see StatsRepository.getDailyPlays)
    private val _dailyPlays = MutableStateFlow<Map<String, Int>>(emptyMap())
    val dailyPlays: StateFlow<Map<String, Int>> = _dailyPlays.asStateFlow()

    fun refreshStats() {
        viewModelScope.launch {
            val profileId = activeProfileIdNow()
            val stats = statsRepository.getGlobalStats()
            val dailyPlays = statsRepository.getDailyPlays()
            if (profileId != activeProfileIdNow()) return@launch
            _globalStats.value = stats.copy(topSongs = stats.topSongs.filter { it.source == SongSource.LOCAL })
            _dailyPlays.value = dailyPlays
        }
    }

    // ---------------- Listening history ----------------

    // The raw play log, newest first - what the listening history screen shows.
    // Distinct from recentlyPlayed, which is the same source deduplicated down
    // to one card per song for the Library rail.
    private val _playHistory =
        MutableStateFlow<List<com.ivor.ivormusic.data.PlayHistoryEntry>>(emptyList())
    val playHistory: StateFlow<List<com.ivor.ivormusic.data.PlayHistoryEntry>> =
        _playHistory.map { entries -> entries.filter { it.source == SongSource.LOCAL } }
            .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isPlayHistoryLoading = MutableStateFlow(false)
    val isPlayHistoryLoading: StateFlow<Boolean> = _isPlayHistoryLoading.asStateFlow()

    /**
     * The profile [_playHistory] was read for. Undo writes a whole list back,
     * so a list read for one profile must never be restored into another's.
     */
    private var playHistoryProfileId: String? = null

    private fun activeProfileIdNow(): String =
        com.ivor.ivormusic.data.ProfileManager.requireActiveProfileId(getApplication())

    fun loadPlayHistory() {
        viewModelScope.launch {
            _isPlayHistoryLoading.value = true
            val profileId = activeProfileIdNow()
            val entries = statsRepository.loadHistory()
            if (profileId != activeProfileIdNow()) return@launch
            playHistoryProfileId = profileId
            _playHistory.value = entries
            _isPlayHistoryLoading.value = false
        }
    }

    /**
     * Remove one play, or every play of a song when [allPlaysOfSong] is set.
     *
     * [onRemoved] receives the list as it was beforehand, which is what Undo
     * needs: removing a song's whole run takes an unknown number of entries
     * with it, and putting them back in order is not something a single entry
     * can describe.
     */
    fun removePlayHistoryEntry(
        songId: String,
        timestamp: Long,
        allPlaysOfSong: Boolean = false,
        onRemoved: (List<com.ivor.ivormusic.data.PlayHistoryEntry>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val before = _playHistory.value
            _playHistory.value = if (allPlaysOfSong) {
                statsRepository.removeAllPlaysOf(songId)
            } else {
                statsRepository.removeEntry(songId, timestamp)
            }
            onRemoved(before)
            // The rail, the "Most played" sort and the stats screen all read the
            // same file. Leaving them stale is how a song deleted from history
            // stays visible one screen over.
            refreshRecentlyPlayed()
            refreshStats()
        }
    }

    fun restorePlayHistory(entries: List<com.ivor.ivormusic.data.PlayHistoryEntry>) {
        if (playHistoryProfileId != activeProfileIdNow()) return
        viewModelScope.launch {
            statsRepository.restoreHistory(entries)
            _playHistory.value = entries
            refreshRecentlyPlayed()
            refreshStats()
        }
    }

    fun clearPlayHistory() {
        viewModelScope.launch {
            statsRepository.clearHistory()
            _playHistory.value = emptyList()
            refreshRecentlyPlayed()
            refreshStats()
        }
    }

    // --- Search History Actions ---

    fun addToSearchHistory(query: String) {
        if (query.isBlank()) return
        searchHistoryRepository.addQuery(query)
        _searchHistory.value = searchHistoryRepository.getHistory()
    }

    fun removeFromSearchHistory(query: String) {
        searchHistoryRepository.removeQuery(query)
        _searchHistory.value = searchHistoryRepository.getHistory()
    }

    fun clearSearchHistory() {
        searchHistoryRepository.clearHistory()
        _searchHistory.value = emptyList()
    }
}
