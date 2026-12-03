package com.ivor.ivormusic.ui.library
import com.ivor.ivormusic.ui.components.AdaptiveModalSheet
import com.ivor.ivormusic.ui.components.DismissibleSnackbarHost
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ivor.ivormusic.R

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import com.ivor.ivormusic.ui.components.PredictiveBackStack
import com.ivor.ivormusic.data.PlaylistDisplayItem
import com.ivor.ivormusic.data.PlaylistRepository
import com.ivor.ivormusic.data.Song
import com.ivor.ivormusic.data.ThemePreferences
import com.ivor.ivormusic.data.albumArtistLabel
import com.ivor.ivormusic.data.groupSongsByAlbum
import com.ivor.ivormusic.data.groupSongsByArtist
import com.ivor.ivormusic.data.isUnknownAlbum
import com.ivor.ivormusic.data.isUnknownArtist
import com.ivor.ivormusic.data.sortedInAlbumOrder
import com.ivor.ivormusic.ui.artist.ArtistScreen
import com.ivor.ivormusic.ui.components.ExpressivePullToRefresh
import com.ivor.ivormusic.ui.components.VideoThumbnail
import com.ivor.ivormusic.ui.player.rememberArtworkColorScheme
import com.ivor.ivormusic.ui.theme.MontserratFamily
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.mutableFloatStateOf
import com.ivor.ivormusic.ui.home.HomeViewModel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The Main Library Navigation Hub.
 * Manages transitions between:
 * - Main Library View (Lists/Grid)
 * - Playlist/Album Details
 * - Artist Details
 * - Statistics
 */
@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryContent(
    songs: List<Song>,
    onPlayQueue: (List<Song>, Song?) -> Unit,
    /** Play a collection with shuffle mode on; see PlayerViewModel.playQueueShuffled. */
    onShuffleQueue: (List<Song>) -> Unit,
    contentPadding: PaddingValues,
    viewModel: HomeViewModel,
    initialArtist: String? = null,
    onInitialArtistConsumed: () -> Unit = {},
    /**
     * Whether the next hand-off ([initialArtist] or
     * [initialAlbum]) came from another tab. Back from what it opens - or from
     * anything reached inside it - returns to that tab through
     * [onReturnToCaller] instead of the Library root: the excursion was never
     * part of this tab's flow, and dropping the user on the root reads as the
     * navigation having lost their place.
     */
    initialReturnToCaller: Boolean = false,
    /** End an excursion that began on another tab: go back to that tab. */
    onReturnToCaller: () -> Unit = {},
    /**
     * Open straight onto a device album, named rather than passed whole: the
     * album route is built from a name plus that album's songs, and the player
     * - the one caller - has a [Song] and no list. The songs are gathered here
     * from the library this screen already holds.
     */
    initialAlbum: String? = null,
    onInitialAlbumConsumed: () -> Unit = {},
    /**
     * Long-press on a song row. Hoisted rather than handled here because the
     * options sheet acts on the player, and HomeScreen is where the
     * PlayerViewModel lives; hosting one sheet up there also keeps a single
     * instance alive across the Library's own sub-routes.
     */
    onSongLongPress: ((Song) -> Unit)? = null,
    /**
     * Queue a song from a playlist row. Same hoisting as [onSongLongPress]:
     * the queue lives in HomeScreen's PlayerViewModel. Null disarms the queue
     * swipe action. The boolean is play-next.
     */
    onEnqueueSong: ((Song, Boolean) -> Unit)? = null,
    /**
     * Hoisted by HomeScreen for the main route's All tab, which is the one the
     * tab opens on. The other sub-tabs and the playlist/artist/album routes keep
     * their own states, since each is a different list and sharing one would
     * restore another list's index.
     */
    allSongsListState: LazyListState = rememberLazyListState(),
    onNavigateToSettings: () -> Unit = {},
    onRequestAudioPermission: (() -> Unit)? = null
) {
    var currentRoute by rememberSaveable { mutableStateOf(LibraryRoute.Main) }
    LaunchedEffect(Unit) {
        // Routes that need arguments cannot recover from saved state alone.
        when (currentRoute) {
            LibraryRoute.Main, LibraryRoute.Stats, LibraryRoute.History, LibraryRoute.CreatePlaylist -> Unit
            else -> currentRoute = LibraryRoute.Main
        }
    }

    // Arguments for routes
    var selectedPlaylist by remember { mutableStateOf<PlaylistDisplayItem?>(null) }
    var selectedArtistName by remember { mutableStateOf<String?>(null) }
    // True while the open route is an excursion handed over from another tab:
    // back from it, or from anything opened inside it, ends the excursion on
    // that tab rather than on the Library root. Set with the hand-off that
    // opened it, cleared when back leaves.
    var returnsToCaller by remember { mutableStateOf(false) }
    var selectedAlbumName by remember { mutableStateOf<String?>(null) }
    var selectedAlbumSongs by remember { mutableStateOf<List<Song>>(emptyList()) }

    // The pages under the open one, for a route opened from inside another
    // (an album from an artist page). Back returns to the
    // top of it before anything else, so artist -> album -> back lands on the
    // artist rather than skipping to the root. Search has always worked this
    // way; the Library did not (#372). Emptied whenever the root is reached or
    // a page is opened from the root, a list or another tab.
    val backHistory = remember { mutableStateListOf<LibraryBackEntry>() }
    // True while a back is restoring a page from [backHistory], so the page
    // slides in from the side a back comes from.
    var poppingHistory by remember { mutableStateOf(false) }

    // Save the open page before opening another from inside it.
    fun pushHistory() {
        backHistory.add(
            LibraryBackEntry(
                route = currentRoute,
                playlist = selectedPlaylist,
                artistName = selectedArtistName,
                albumName = selectedAlbumName,
                albumSongs = selectedAlbumSongs
            )
        )
        poppingHistory = false
    }

    // A page opened from the root, a list or another tab: nothing under it.
    fun startFresh() {
        backHistory.clear()
        poppingHistory = false
    }

    LaunchedEffect(currentRoute) {
        if (currentRoute == LibraryRoute.Main) backHistory.clear()
    }

    fun openAlbum(album: String, albumSongs: List<Song>) {
        selectedAlbumName = album
        selectedAlbumSongs = albumSongs
        currentRoute = LibraryRoute.Album
    }

    // Handle initial deep link to artist
    LaunchedEffect(initialArtist) {
        if (initialArtist != null) {
            startFresh()
            selectedArtistName = initialArtist
            returnsToCaller = initialReturnToCaller
            currentRoute = LibraryRoute.Artist
            onInitialArtistConsumed()
        }
    }

    // Handle initial deep link to an album. Keyed on the song list as well, so
    // a request arriving before the device scan finishes is not resolved to an
    // empty album; an album with no songs is not opened at all, which is the
    // honest outcome for a name the library does not have.
    LaunchedEffect(initialAlbum, songs) {
        if (initialAlbum != null) {
            val requested = initialAlbum.trim()
            val albumSongs = songs.filter {
                it.album.trim().equals(requested, ignoreCase = true)
            }.sortedInAlbumOrder()
            if (albumSongs.isNotEmpty()) {
                startFresh()
                returnsToCaller = initialReturnToCaller
                openAlbum(initialAlbum, albumSongs)
                onInitialAlbumConsumed()
            }
        }
    }

    // Expressive motion physics for screen pushes/pops
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    // Back from any Library route: out to the tab an excursion began on, or
    // to the root. One function, so every screen's back control and the
    // system gesture agree with each other. Add Songs returns to the playlist
    // before the excursion check, which waits for the back that leaves the playlist.
    // A page opened from inside another returns to it first (backHistory).
    fun back() {
        if (currentRoute == LibraryRoute.AddSongs) {
            poppingHistory = false
            currentRoute = LibraryRoute.Playlist
        } else if (backHistory.isNotEmpty()) {
            val entry = backHistory.removeAt(backHistory.lastIndex)
            selectedPlaylist = entry.playlist
            selectedArtistName = entry.artistName
            selectedAlbumName = entry.albumName
            selectedAlbumSongs = entry.albumSongs
            poppingHistory = true
            currentRoute = entry.route
        } else if (returnsToCaller) {
            poppingHistory = false
            returnsToCaller = false
            onReturnToCaller()
        } else {
            poppingHistory = false
            currentRoute = LibraryRoute.Main
        }
    }

    // The root and the routes, as blocks both layouts below draw from.
    val mainScreen: @Composable () -> Unit = {
            LibraryMainScreen(
                songs = songs,
                viewModel = viewModel,
                contentPadding = contentPadding,
                onPlayQueue = onPlayQueue,
                onShuffleQueue = onShuffleQueue,
                onNavigateToPlaylist = { playlist ->
                    startFresh()
                    selectedPlaylist = playlist
                    currentRoute = LibraryRoute.Playlist
                },
                onNavigateToArtist = { artist ->
                    startFresh()
                    selectedArtistName = artist
                    returnsToCaller = false
                    currentRoute = LibraryRoute.Artist
                },
                onNavigateToAlbum = { album, songs -> startFresh(); openAlbum(album, songs) },
                onNavigateToStats = {
                    startFresh()
                    currentRoute = LibraryRoute.Stats
                },
                onNavigateToHistory = {
                    startFresh()
                    currentRoute = LibraryRoute.History
                },
                onCreatePlaylist = {
                    startFresh()
                    currentRoute = LibraryRoute.CreatePlaylist
                },
                onSongLongPress = onSongLongPress,
                allSongsListState = allSongsListState,
                onNavigateToSettings = onNavigateToSettings,
                onRequestAudioPermission = onRequestAudioPermission
            )
    }

    val routeContent: @Composable (LibraryRoute) -> Unit = { route ->
        when (route) {
            // Main lives underneath now; this layer is empty over it, and full
            // size so both states measure the same.
            LibraryRoute.Main -> Spacer(Modifier.fillMaxSize())
            LibraryRoute.Playlist -> {
                selectedPlaylist?.let { playlist ->
                    PlaylistDetailScreen(
                        playlist = playlist,
                        onBack = { back() },
                        onPlayQueue = onPlayQueue,
                        onShuffleQueue = onShuffleQueue,
                        viewModel = viewModel,
                        onSongLongPress = onSongLongPress,
                        onEnqueueSong = onEnqueueSong,
                        onSearchSongsRequest = {
                            poppingHistory = false
                            currentRoute = LibraryRoute.AddSongs
                        }
                    )
                }
            }
            LibraryRoute.Album -> {
                selectedAlbumName?.let { album ->
                    // Construct a pseudo-playlist item for the album wrapper.
                    // The artist line names the album's artist, or Various
                    // Artists for a compilation - never one contributor.
                    val albumItem = PlaylistDisplayItem(
                        name = album,
                        url = album, // ID is the name for local albums usually
                        uploaderName = albumArtistLabel(
                            selectedAlbumSongs,
                            stringResource(R.string.various_artists)
                        ),
                        itemCount = selectedAlbumSongs.size,
                        thumbnailUrl = selectedAlbumSongs.firstNotNullOfOrNull { it.albumArtUri?.toString() }
                    )
                    PlaylistDetailScreen(
                        playlist = albumItem,
                        onBack = { back() },
                        onPlayQueue = onPlayQueue,
                        onShuffleQueue = onShuffleQueue,
                        viewModel = viewModel,
                        preloadedSongs = selectedAlbumSongs,
                        isAlbum = true,
                        onSongLongPress = onSongLongPress,
                        onEnqueueSong = onEnqueueSong,
                        onSearchSongsRequest = null
                    )
                }
            }
            LibraryRoute.Artist -> {
                selectedArtistName?.let { artist ->
                    ArtistScreen(
                        artistName = artist,
                        songs = songs,
                        onBack = { back() },
                        onPlayQueue = onPlayQueue,
                        onShuffleQueue = onShuffleQueue,
                        onAlbumClick = { album, songs -> pushHistory(); openAlbum(album, songs) },
                        viewModel = viewModel,
                        onSongLongPress = onSongLongPress
                    )
                }
            }
            LibraryRoute.Stats -> {
                StatsScreen(
                    onBack = { back() },
                    viewModel = viewModel,
                    onPlayQueue = onPlayQueue,
                    contentPadding = contentPadding
                )
            }
            LibraryRoute.History -> {
                ListeningHistoryScreen(
                    onBack = { back() },
                    viewModel = viewModel,
                    onPlayQueue = onPlayQueue,
                    contentPadding = contentPadding
                )
            }
            LibraryRoute.CreatePlaylist -> {
                PlaylistStudioScreen(
                    viewModel = viewModel,
                    onBack = { back() },
                    onCreated = { created ->
                        // Straight onto the new playlist; back from there goes
                        // to the root, the same as any playlist opened from it.
                        startFresh()
                        selectedPlaylist = created
                        returnsToCaller = false
                        currentRoute = LibraryRoute.Playlist
                    }
                )
            }
            LibraryRoute.AddSongs -> {
                selectedPlaylist?.let { target ->
                    PlaylistAddSongsScreen(
                        targetPlaylist = target,
                        viewModel = viewModel,
                        onBack = { back() },
                        onDone = { back() }
                    )
                }
            }
            else -> Unit
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    if (maxWidth >= LIBRARY_TWO_PANE_MIN_WIDTH) {
        // List and detail side by side: the library stays where it is and
        // what it opens appears beside it, so moving between playlists is a
        // tap each rather than a push and a pop. Back closes the detail in
        // place; nothing departs the screen, so it is not a peel.
        BackHandler(enabled = currentRoute != LibraryRoute.Main) { back() }
        val listWidth = (maxWidth * 0.36f).coerceIn(340.dp, 440.dp)
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .width(listWidth)
                    .fillMaxHeight()
            ) {
                // The list marks what is open beside it.
                val openItem = when (currentRoute) {
                    LibraryRoute.Playlist, LibraryRoute.AddSongs ->
                        LibraryOpenItem(playlistId = selectedPlaylist?.id)
                    LibraryRoute.Album -> LibraryOpenItem(albumName = selectedAlbumName)
                    LibraryRoute.Artist -> LibraryOpenItem(artistName = selectedArtistName)
                    else -> null
                }
                CompositionLocalProvider(LocalLibraryOpenItem provides openItem) {
                    mainScreen()
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                AnimatedContent(
                    targetState = currentRoute,
                    label = "LibraryDetailPane",
                    transitionSpec = {
                        (fadeIn(animationSpec = effectsSpec) +
                            slideInHorizontally(animationSpec = spatialSpec) { it / 12 }) togetherWith
                            fadeOut(animationSpec = effectsSpec) using
                            SizeTransform(clip = false) { _, _ -> snap() }
                    }
                ) { route ->
                    if (route == LibraryRoute.Main) {
                        LibraryDetailPlaceholder(contentPadding = contentPadding)
                    } else {
                        routeContent(route)
                    }
                }
            }
        }
    } else
    PredictiveBackStack(
        childOpen = currentRoute != LibraryRoute.Main,
        onBack = { back() },
        // An excursion's back lands on another tab, not on the root the peel
        // would reveal, so it is not previewed; the tab slide carries it.
        // Add Songs returns to the playlist, so it does not preview the Library root.
        previewable = currentRoute != LibraryRoute.Main && !returnsToCaller &&
            backHistory.isEmpty() &&
            currentRoute != LibraryRoute.AddSongs,
        background = mainScreen
    ) { committedByGesture ->
    AnimatedContent(
        targetState = currentRoute,
        label = "LibraryNavigation",
        transitionSpec = {
            val content = when {
                // The finger already performed this exit.
                committedByGesture -> EnterTransition.None togetherWith ExitTransition.None
                targetState == LibraryRoute.Main ->
                    fadeIn(animationSpec = effectsSpec) togetherWith
                        (slideOutHorizontally(animationSpec = spatialSpec) { it } +
                            fadeOut(animationSpec = effectsSpec))
                // Back onto a page from the history: the reverse of opening.
                poppingHistory ->
                    (slideInHorizontally(animationSpec = spatialSpec) { -it / 3 } +
                        fadeIn(animationSpec = effectsSpec)) togetherWith
                        (slideOutHorizontally(animationSpec = spatialSpec) { it } +
                            fadeOut(animationSpec = effectsSpec))
                else ->
                    (slideInHorizontally(animationSpec = spatialSpec) { it } +
                        fadeIn(animationSpec = effectsSpec)) togetherWith
                        (slideOutHorizontally(animationSpec = spatialSpec) { -it / 3 } +
                            fadeOut(animationSpec = effectsSpec))
            }
            // Main is empty on this layer, so the default SizeTransform would
            // animate the container between nothing and full screen and clip
            // the route to it on the way.
            content using SizeTransform(clip = false) { _, _ -> snap() }
        }
    ) { route ->
        routeContent(route)
    }
    }
    }
}

/** One page under the open one in the Library's back history. */
private data class LibraryBackEntry(
    val route: LibraryRoute,
    val playlist: PlaylistDisplayItem?,
    val artistName: String?,
    val albumName: String?,
    val albumSongs: List<Song>
)

enum class LibraryRoute {
    Main, Playlist, Album, Artist, Stats, History,
    // Keep names from older rememberSaveable state.
    ReadyOffline,
    CreatePlaylist,
    ImportSongs,
    AddSongs,
    SpotifyImport
}

enum class LibraryTab(val label: String, @androidx.annotation.StringRes val labelRes: Int) {
    All("All", com.ivor.ivormusic.R.string.library_tab_all),
    Playlists("Playlists", com.ivor.ivormusic.R.string.library_tab_playlists),
    Artists("Artists", com.ivor.ivormusic.R.string.library_tab_artists),
    Albums("Albums", com.ivor.ivormusic.R.string.library_tab_albums)
}

/**
 * Sort orders for the All tab's track list. Labels state their own direction
 * ("Most played", not "Play count") so the list needs no asc/desc toggle.
 */
enum class PlaylistSortAction(val label: Int) {
    Title(R.string.lib_sort_title),
    Artist(R.string.lib_sort_artist),
    Album(R.string.lib_sort_album),
    Reverse(R.string.lib_sort_reverse),
    Shuffle(R.string.lib_sort_shuffle),
}

/**
 * Sort orders for the Artists and Albums tabs, which had none (feedback,
 * September 2026: "organize them by the number of songs"). Persisted by name,
 * so the constants are frozen.
 */
enum class LibraryGroupSort(val label: Int, val icon: ImageVector) {
    Name(R.string.lib_group_sort_name, Icons.Rounded.SortByAlpha),
    MostSongs(R.string.lib_group_sort_songs, Icons.Rounded.LibraryMusic),
    MostPlayed(R.string.lib_group_sort_played, Icons.Rounded.TrendingUp);

    /** [groups] (a name and its songs) in this order; ties fall back to the name. */
    fun <T> apply(groups: List<Pair<String, List<T>>>, plays: (T) -> Int): List<Pair<String, List<T>>> {
        val byName = compareBy<Pair<String, List<T>>> { it.first.lowercase() }
        return when (this) {
            Name -> groups.sortedWith(byName)
            MostSongs -> groups.sortedWith(compareByDescending<Pair<String, List<T>>> { it.second.size }.then(byName))
            MostPlayed -> groups.sortedWith(
                compareByDescending<Pair<String, List<T>>> { g -> g.second.sumOf(plays) }.then(byName)
            )
        }
    }

    companion object {
        fun from(name: String?): LibraryGroupSort = entries.firstOrNull { it.name == name } ?: Name
    }
}

/** The count and sort button above the Artists and Albums grids. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GroupSortHeader(
    countLabel: String,
    sort: LibraryGroupSort,
    onSortChange: (LibraryGroupSort) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            countLabel,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        LibrarySortButton(
            options = LibraryGroupSort.entries,
            selected = sort,
            label = { it.label },
            icon = { it.icon },
            onSelect = onSortChange
        )
    }
}

/**
 * The sort button the Library's tabs share: a tonal swap icon and a menu of
 * the tab's orders, the current one ticked. One control so Artists, Albums
 * and Playlists sort the same way.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> LibrarySortButton(
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    icon: (T) -> ImageVector,
    onSelect: (T) -> Unit
) {
    Box {
        var open by remember { mutableStateOf(false) }
        val sortLabel = stringResource(label(selected))
        FilledTonalIconButton(
            onClick = { open = true },
            modifier = Modifier.size(40.dp),
            shapes = IconButtonDefaults.shapes()
        ) {
            Icon(
                Icons.Rounded.SwapVert,
                contentDescription = stringResource(R.string.lib_group_sort_cd, sortLabel),
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                val isSelected = option == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(label(option)),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = {
                        onSelect(option)
                        open = false
                    },
                    leadingIcon = {
                        Icon(
                            icon(option),
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                )
            }
        }
    }
}

/**
 * Sort orders for the Playlists tab. The preference stores the enum name.
 */
enum class LibraryPlaylistSort(val label: Int, val icon: ImageVector) {
    Default(R.string.lib_pl_sort_default, Icons.Rounded.Restore),
    Name(R.string.lib_group_sort_name, Icons.Rounded.SortByAlpha),
    MostSongs(R.string.lib_group_sort_songs, Icons.Rounded.LibraryMusic),
    Creator(R.string.lib_pl_sort_creator, Icons.Rounded.Person),
    Custom(R.string.lib_pl_sort_custom, Icons.Rounded.DragHandle);

    /** @param order the listener's arrangement, read by [Custom] alone. */
    fun apply(playlists: List<PlaylistDisplayItem>, order: List<String> = emptyList()): List<PlaylistDisplayItem> {
        val byName = compareBy<PlaylistDisplayItem> { (it.name ?: "").lowercase() }
        return when (this) {
            Default -> playlists
            // A playlist not arranged yet leads, so a new one is not lost at
            // the end of a long list. The sort is stable, so those keep the
            // Library's own order among themselves.
            Custom -> {
                val position = order.withIndex().associate { it.value to it.index }
                playlists.sortedBy { position[it.id] ?: -1 }
            }
            Name -> playlists.sortedWith(byName)
            // An unknown count (-1) sorts last rather than as an empty list.
            MostSongs -> playlists.sortedWith(compareByDescending<PlaylistDisplayItem> { it.itemCount }.then(byName))
            Creator -> playlists
        }
    }

    companion object {
        fun from(name: String?): LibraryPlaylistSort =
            entries.firstOrNull { it.name == name && it != Creator } ?: Default
    }
}

enum class LibrarySortOption(val label: String, val icon: ImageVector) {
    Title("Title", Icons.Rounded.SortByAlpha),
    Artist("Artist", Icons.Rounded.Person),
    Album("Album", Icons.Rounded.Album),
    MostPlayed("Most played", Icons.Rounded.TrendingUp),
    RecentlyAdded("Recently added", Icons.Rounded.NewReleases)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryMainScreen(
    songs: List<Song>,
    viewModel: HomeViewModel,
    contentPadding: PaddingValues,
    onPlayQueue: (List<Song>, Song?) -> Unit,
    /** Play a collection with shuffle mode on; see PlayerViewModel.playQueueShuffled. */
    onShuffleQueue: (List<Song>) -> Unit,
    onNavigateToPlaylist: (PlaylistDisplayItem) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToAlbum: (String, List<Song>) -> Unit,
    onNavigateToStats: () -> Unit,
    onNavigateToHistory: () -> Unit,
    /** Opens the immersive creation flow. Required: a silent default here is
     * a New playlist button that does nothing. */
    onCreatePlaylist: () -> Unit,
    onSongLongPress: ((Song) -> Unit)? = null,
    allSongsListState: LazyListState = rememberLazyListState(),
    onNavigateToSettings: () -> Unit = {},
    onRequestAudioPermission: (() -> Unit)? = null
) {
    val libraryPlaylists by viewModel.userPlaylists.collectAsState()
    val likedSongs by viewModel.likedSongs.collectAsState()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsState()
    val playCounts by viewModel.playCounts.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isLibraryRefreshing by viewModel.isLibraryRefreshing.collectAsState()

    // Sort order sticks across launches, so it lives in prefs rather than in
    // rememberSaveable. Matched by name instead of valueOf so an option
    // removed in a later version falls back to Title instead of throwing.
    val context = LocalContext.current
    val themePreferences = remember(context) { ThemePreferences(context) }

    // The open tab is persisted for the same reason, and it is the same bug:
    // rememberSaveable survived rotation but not leaving the screen, and this
    // screen lives inside Home's AnimatedContent, so every trip out to a
    // playlist and back landed on All again. Someone who lives in Albums had
    // to re-select it all day.
    val storedTabName by themePreferences.libraryTab.collectAsState()
    // Tabs switched off under Home and navigation (#373). Never none: a
    // stored set naming every tab is read as naming none.
    val libraryNavigation by themePreferences.homeNavigation.collectAsState()
    val visibleTabs = remember(libraryNavigation.hiddenLibraryTabs) {
        LibraryTab.entries.filter { it.name !in libraryNavigation.hiddenLibraryTabs }
            .ifEmpty { LibraryTab.entries }
    }
    val selectedTab = remember(storedTabName, visibleTabs) {
        visibleTabs.firstOrNull { it.name == storedTabName } ?: visibleTabs.first()
    }
    val tabHaptics = com.ivor.ivormusic.util.rememberKodaHaptics()
    val storedSortName by themePreferences.librarySortOption.collectAsState()
    val sortOption = remember(storedSortName) {
        LibrarySortOption.entries.firstOrNull { it.name == storedSortName }
            ?: LibrarySortOption.Title
    }

    LaunchedEffect(songs) {
        viewModel.refreshRecentlyPlayed()
    }

    val sortedSongs = remember(songs, sortOption, playCounts) {
        when (sortOption) {
            LibrarySortOption.Title -> songs.sortedBy { it.title.lowercase() }
            LibrarySortOption.Artist -> songs.sortedBy { it.artist.lowercase() }
            LibrarySortOption.Album -> songs.sortedBy { it.album.lowercase() }
            // Never-played songs land at the bottom in a stable alphabetical
            // order rather than whatever order the library happened to build in
            LibrarySortOption.MostPlayed -> songs.sortedWith(
                compareByDescending<Song> { playCounts[it.id] ?: 0 }
                    .thenBy { it.title.lowercase() }
            )
            // Songs with no known add date (see Song.dateAdded) sort last
            LibrarySortOption.RecentlyAdded -> songs.sortedWith(
                compareByDescending<Song> { it.dateAdded ?: Long.MIN_VALUE }
                    .thenBy { it.title.lowercase() }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        // --- Header Section ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            // Top Row: Title + Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // headlineLarge matches the music Search title beside it.
                Text(
                    text = stringResource(R.string.tab_library),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalIconButton(
                        onClick = onCreatePlaylist,
                        modifier = Modifier.size(56.dp),
                        shapes = IconButtonDefaults.shapes()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = stringResource(R.string.action_new_playlist), modifier = Modifier.size(24.dp))
                    }
                    FilledTonalIconButton(
                        onClick = onNavigateToStats,
                        modifier = Modifier.size(56.dp),
                        shapes = IconButtonDefaults.shapes()
                    ) {
                        Icon(Icons.Rounded.Insights, contentDescription = stringResource(R.string.cd_listening_stats), modifier = Modifier.size(24.dp))
                    }
                    FilledTonalIconButton(
                        onClick = onNavigateToSettings,
                        modifier = Modifier.size(56.dp),
                        shapes = IconButtonDefaults.shapes()
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.cd_settings))
                    }
                }
            }

            if (onRequestAudioPermission != null && selectedTab != LibraryTab.All) {
                TextButton(onClick = onRequestAudioPermission) {
                    Text(stringResource(R.string.action_grant_permission))
                }
            }

            // One tab left needs no strip to choose it.
            if (visibleTabs.size > 1) {
            Spacer(Modifier.height(28.dp))

            // M3 Expressive connected button group — replaces the segmented
            // button pattern for view switching (shape-morphs on select).
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                visibleTabs.forEachIndexed { index, tab ->
                    val selected = selectedTab == tab
                    ToggleButton(
                        checked = selected,
                        onCheckedChange = {
                            if (tab != selectedTab) {
                                tabHaptics.subtle()
                                themePreferences.setLibraryTab(tab.name)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            visibleTabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
            }
        }

        // --- Main Content ---
        ExpressivePullToRefresh(
            // Unlike the video screens this one never doubled up, because the
            // tab content has no loading state of its own. The problem was the
            // other way round: on first load the pull spinner span over a
            // completely blank tab. It now means only "refreshing what is
            // already here", and the empty first load gets skeletons below.
            // Its own flag (not Home's isLoading, which other loads move),
            // and shown whether or not the Library has anything in it yet.
            isRefreshing = isLibraryRefreshing,
            onRefresh = { viewModel.refreshLibrary() }
        ) {
            // No pager here, by decision: the Home shell owns the horizontal
            // flick (switching main tabs), and a pager inside it both ate
            // those flicks and fought them. Tab moves go through the strip
            // above, with a directional slide for orientation.
            AnimatedContent(
                targetState = selectedTab,
                label = "LibraryTab",
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    if (forward) {
                        (slideInHorizontally { width -> width } + fadeIn()) togetherWith
                            (slideOutHorizontally { width -> -width / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally { width -> -width / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { width -> width } + fadeOut())
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) { tab ->
                when (tab) {
                    LibraryTab.All -> if (isLoading && sortedSongs.isEmpty()) {
                        // First load over an empty library: placeholder rows
                        // rather than a bare pull spinner over nothing.
                        Column(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
                            TrackSkeletonList()
                        }
                    } else {
                        AllSongsList(
                            songs = sortedSongs,
                            likedSongs = likedSongs,
                            recentlyPlayed = recentlyPlayed,
                            playCounts = playCounts,
                            sortOption = sortOption,
                            onSortOptionChange = { themePreferences.setLibrarySortOption(it.name) },
                            onPlayQueue = onPlayQueue,
                            onShuffleQueue = onShuffleQueue,
                            onLikedSongsClick = {
                                onNavigateToPlaylist(PlaylistDisplayItem("Liked Songs", "LM", "You", likedSongs.size, null))
                            },
                            onNavigateToHistory = onNavigateToHistory,
                            contentPadding = contentPadding,
                            onSongLongPress = onSongLongPress,
                            listState = allSongsListState,
                            onRequestAudioPermission = onRequestAudioPermission
                        )
                    }
                    LibraryTab.Playlists -> {
                        PlaylistsGrid(
                            playlists = libraryPlaylists,
                            likedSongs = likedSongs,
                            onPlaylistClick = onNavigateToPlaylist,
                            onEditPlaylist = { playlist, newName, newDescription ->
                                viewModel.updateLocalPlaylist(playlist.id, newName, newDescription)
                            },
                            onDeletePlaylist = { playlist ->
                                viewModel.deleteLocalPlaylist(playlist.id)
                            },
                            onLikedSongsClick = {
                                onNavigateToPlaylist(PlaylistDisplayItem("Liked Songs", "LM", "You", likedSongs.size, null))
                            },
                            contentPadding = contentPadding,
                            importAction = { PlaylistImportButton(viewModel) },
                            onCreatePlaylist = onCreatePlaylist,
                            sort = LibraryPlaylistSort.from(themePreferences.libraryPlaylistSort.collectAsState().value),
                            onSortChange = { themePreferences.setLibraryPlaylistSort(it.name) },
                            customOrder = themePreferences.libraryPlaylistOrder.collectAsState().value,
                            onCustomOrderChange = themePreferences::setLibraryPlaylistOrder
                        )
                    }
                    LibraryTab.Artists -> {
                        val artistSort by themePreferences.libraryArtistSort.collectAsState()
                        ArtistsGrid(
                            songs = songs,
                            onArtistClick = onNavigateToArtist,
                            contentPadding = contentPadding,
                            sort = LibraryGroupSort.from(artistSort),
                            onSortChange = { themePreferences.setLibraryArtistSort(it.name) },
                            playCounts = playCounts
                        )
                    }
                    LibraryTab.Albums -> {
                        val albumSort by themePreferences.libraryAlbumSort.collectAsState()
                        AlbumsGrid(
                            songs = songs,
                            onAlbumClick = onNavigateToAlbum,
                            contentPadding = contentPadding,
                            sort = LibraryGroupSort.from(albumSort),
                            onSortChange = { themePreferences.setLibraryAlbumSort(it.name) },
                            playCounts = playCounts
                        )
                    }
                }
            }
        }
    }

    }
}

// ============ SUB-SCREENS (Lists & Grids) ============

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AllSongsList(
    songs: List<Song>,
    likedSongs: List<Song>,
    recentlyPlayed: List<Song>,
    playCounts: Map<String, Int>,
    sortOption: LibrarySortOption,
    onSortOptionChange: (LibrarySortOption) -> Unit,
    onPlayQueue: (List<Song>, Song?) -> Unit,
    /** Play a collection with shuffle mode on; see PlayerViewModel.playQueueShuffled. */
    onShuffleQueue: (List<Song>) -> Unit,
    onLikedSongsClick: () -> Unit,
    onNavigateToHistory: () -> Unit,
    contentPadding: PaddingValues,
    onSongLongPress: ((Song) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    onRequestAudioPermission: (() -> Unit)? = null
) {
    val todayLabel = stringResource(R.string.sc_today)
    val yesterdayLabel = stringResource(R.string.lh_yesterday)
    val likedIds = remember(likedSongs) { likedSongs.map { it.id }.toSet() }
    OfferSongsForSelection(songs)

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
            start = 16.dp,
            end = 16.dp
        ),
        modifier = Modifier.fillMaxSize()
    ) {
        if (likedSongs.isNotEmpty()) {
            item(key = "liked_hero") {
                ExpressiveLikedSongsCard(
                    count = likedSongs.size,
                    onClick = onLikedSongsClick
                )
            }
        }

        item(key = "library_shortcuts") {
            LibraryShortcutsCard(
                historyPlayCount = playCounts.values.sum(),
                onHistoryClick = onNavigateToHistory
            )
        }

        // Recently played rail
        if (recentlyPlayed.isNotEmpty()) {
            item(key = "recent_header") {
                // The rail is this list deduplicated down to one card a song,
                // so "See all" opening the full log is the honest thing behind
                // it - and it is where someone already looking at recents will
                // reach when the song they want is not one of the fifteen.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        stringResource(R.string.recently_played),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onNavigateToHistory) {
                        Text(stringResource(R.string.action_see_all))
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            item(key = "recent_row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(recentlyPlayed, key = { "recent_${it.id}" }) { song ->
                        RecentSongCard(
                            song = song,
                            onClick = { onPlayQueue(recentlyPlayed, song) },
                            onLongPress = onSongLongPress?.let { press -> { press(song) } }
                        )
                    }
                }
            }
        }

        // All tracks header: count + sort menu
        item(key = "tracks_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (songs.isEmpty()) "All tracks" else "All tracks • ${songs.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (songs.isNotEmpty()) {
                        FilledIconButton(
                            onClick = {
                                onShuffleQueue(songs)
                            },
                            modifier = Modifier.size(40.dp),
                            shapes = IconButtonDefaults.shapes()
                        ) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = stringResource(R.string.cd_shuffle),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Box {
                        var showSortMenu by remember { mutableStateOf(false) }
                        FilledTonalIconButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier.size(40.dp),
                            shapes = IconButtonDefaults.shapes()
                        ) {
                            Icon(
                                Icons.Rounded.SwapVert,
                                contentDescription = "Sort by ${sortOption.label}",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            LibrarySortOption.entries.forEach { option ->
                                val selected = option == sortOption
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            option.label,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        onSortOptionChange(option)
                                        showSortMenu = false
                                    },
                                    leadingIcon = {
                                        Icon(
                                            option.icon,
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    trailingIcon = {
                                        if (selected) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (songs.isEmpty()) {
            item(key = "empty_state") {
                EmptyLibraryState(
                    icon = Icons.Rounded.MusicNote,
                    title = stringResource(
                        if (onRequestAudioPermission != null) R.string.permission_required_title
                        else R.string.library_empty_title
                    ),
                    subtitle = "",
                    action = if (onRequestAudioPermission != null) {
                        {
                            Button(onClick = onRequestAudioPermission) {
                                Text(stringResource(R.string.action_grant_permission))
                            }
                        }
                    } else null
                )
            }
        } else {
            items(songs, key = { it.id }) { song ->
                // Under a non-alphabetical sort the order looks arbitrary
                // unless the value it sorted on is visible, so surface it in
                // place of the duration.
                val sortLabel = when (sortOption) {
                    LibrarySortOption.MostPlayed -> playCounts[song.id]
                        ?.takeIf { it > 0 }
                        ?.let { pluralStringResource(R.plurals.n_plays, it, it) }
                    LibrarySortOption.RecentlyAdded -> song.dateAdded?.let { formatRelativeDate(it, todayLabel, yesterdayLabel) }
                    else -> null
                }
                SongListItem(
                    song = song,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(20.dp),
                    tonalElevation = 2.dp,
                    isLiked = song.id in likedIds,
                    showDuration = sortLabel == null,
                    trailingLabel = sortLabel,
                    onLongClick = onSongLongPress?.let { press -> { press(song) } },
                    onClick = { onPlayQueue(songs, song) }
                )
            }
        }
    }
}

@Composable
private fun LibraryShortcutsCard(
    historyPlayCount: Int,
    onHistoryClick: () -> Unit
) {
    // Segmented, like Settings: each shortcut its own container.
    com.ivor.ivormusic.ui.components.SegmentedColumn(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        LibraryShortcutRow(
            icon = Icons.Rounded.History,
            iconContainerColor = MaterialTheme.colorScheme.tertiary,
            iconContentColor = MaterialTheme.colorScheme.onTertiary,
            title = stringResource(R.string.fab_listening_history),
            subtitle = when {
                historyPlayCount <= 0 -> stringResource(R.string.lib_everything_in_order)
                else -> pluralStringResource(R.plurals.n_plays, historyPlayCount, historyPlayCount)
            },
            onClick = onHistoryClick
        )
    }
}

@Composable
private fun LibraryShortcutRow(
    icon: ImageVector,
    iconContainerColor: Color,
    iconContentColor: Color,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.98f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "shortcutRowScale"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ) else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = iconContainerColor,
            modifier = Modifier.size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = iconContentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onClick != null) {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecentSongCard(
    song: Song,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .width(112.dp)
            .clip(RoundedCornerShape(16.dp))
            .songRowClick(onClick = onClick, onLongClick = onLongPress)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(112.dp)
        ) {
            Box(Modifier.fillMaxSize()) {
                val art = song.albumArtUri
                if (art != null) {
                    AsyncImage(model = art, contentDescription = song.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                com.ivor.ivormusic.ui.components.NowPlayingMark(song.id, Modifier.fillMaxSize(), barSize = 28.dp)
            }
        }
        Spacer(Modifier.height(6.dp))
        // 4dp in and 8dp of floor under the artist line, so both clear the
        // card's rounded clip; flush against it, the bottom corners cut the
        // ends and descenders off the artist.
        Text(
            song.title,
            style = MaterialTheme.typography.labelLarge,
            color = com.ivor.ivormusic.ui.components.nowPlayingTitleColor(
                song.id,
                MaterialTheme.colorScheme.onBackground
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Text(
            song.artist,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp)
        )
    }
}

@Composable
fun PlaylistsGrid(
    playlists: List<PlaylistDisplayItem>,
    likedSongs: List<Song>,
    onPlaylistClick: (PlaylistDisplayItem) -> Unit,
    onEditPlaylist: (playlist: PlaylistDisplayItem, newName: String, newDescription: String?) -> Unit,
    onDeletePlaylist: (playlist: PlaylistDisplayItem) -> Unit,
    onLikedSongsClick: () -> Unit,
    contentPadding: PaddingValues,
    importAction: @Composable () -> Unit,
    /** The empty state's own way out: it tells the user to make a playlist. */
    onCreatePlaylist: () -> Unit,
    /** The tab's sort, persisted by the caller. No default: one call site, wired. */
    sort: LibraryPlaylistSort,
    onSortChange: (LibraryPlaylistSort) -> Unit,
    /** Playlist ids in the listener's order, for [LibraryPlaylistSort.Custom]. */
    customOrder: List<String>,
    onCustomOrderChange: (List<String>) -> Unit
) {
    var showArrangeSheet by remember { mutableStateOf(false) }
    val sortedPlaylists = remember(playlists, sort, customOrder) { sort.apply(playlists, customOrder) }

    LazyVerticalGrid(
        // 150dp cells: two across any phone, as the grid always was, and more
        // as the window widens. 200dp gave one cover the width of the screen.
        columns = GridCells.Adaptive(150.dp),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
            start = 16.dp,
            end = 16.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Liked songs as a full-width hero banner, same card the Songs tab
        // uses, instead of an odd square tile among the playlists
        item(key = "liked_hero", span = { GridItemSpan(maxLineSpan) }) {
            ExpressiveLikedSongsCard(
                count = likedSongs.size,
                onClick = onLikedSongsClick
            )
        }

            item(key = "playlists_header", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your playlists • ${playlists.size}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    importAction()
                    if (playlists.size > 1) {
                        LibrarySortButton(
                            options = LibraryPlaylistSort.entries - LibraryPlaylistSort.Creator,
                            selected = sort,
                            label = { it.label },
                            icon = { it.icon },
                            onSelect = { choice ->
                                // Custom starts from what is on screen rather
                                // than jumping somewhere unasked, and choosing
                                // it again is the way back into the sheet.
                                if (choice == LibraryPlaylistSort.Custom) {
                                    if (customOrder.isEmpty()) {
                                        onCustomOrderChange(sortedPlaylists.map { it.id })
                                    }
                                    showArrangeSheet = true
                                }
                                onSortChange(choice)
                            }
                        )
                    }
                }
            }
        if (playlists.isEmpty()) {
            item(key = "playlists_empty", span = { GridItemSpan(maxLineSpan) }) {
                EmptyLibraryState(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    title = stringResource(R.string.spotlight_empty_no_playlists),
                    subtitle = stringResource(R.string.library_start_playlist_hint),
                    action = {
                        Button(onClick = onCreatePlaylist, shapes = ButtonDefaults.shapes()) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                            Text(stringResource(R.string.action_new_playlist))
                        }
                    }
                )
            }
        }

        items(sortedPlaylists) { playlist ->
            ExpressivePlaylistCard(
                name = playlist.name ?: stringResource(R.string.untitled_song),
                count = playlist.itemCount,
                thumbnailUrl = playlist.thumbnailUrl,
                description = playlist.description,
                isEditable = true,
                onEditConfirmed = { name, description -> onEditPlaylist(playlist, name, description) },
                onDeleteConfirmed = { onDeletePlaylist(playlist) },
                selected = LocalLibraryOpenItem.current?.playlistId == playlist.id,
                onClick = { onPlaylistClick(playlist) }
            )
        }
    }


    if (showArrangeSheet) {
        ArrangePlaylistsSheet(
            playlists = sortedPlaylists,
            onOrderChange = onCustomOrderChange,
            onDismiss = { showArrangeSheet = false }
        )
    }
}

/**
 * Puts the Playlists tab in the listener's own order. A list in a sheet rather
 * than a drag on the grid: the shared queue reorder works on a list, and two
 * columns of covers leave no handle to hold and no one direction to drag in.
 * Each drop is saved at once, so there is nothing to confirm and the grid
 * behind is already right when the sheet closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArrangePlaylistsSheet(
    playlists: List<PlaylistDisplayItem>,
    onOrderChange: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // The sheet's own copy: a drag moves it every frame, and only a drop saves.
    val rows = remember { playlists.distinctBy { it.id }.toMutableStateList() }
    val listState = rememberLazyListState()
    val keys = rows.map { it.id }
    val reorder = com.ivor.ivormusic.ui.components.rememberQueueReorderState(
        listState = listState,
        keys = keys,
        onMove = { from, to -> rows.add(to, rows.removeAt(from)) },
        onSettle = { onOrderChange(rows.map { it.id }) }
    )

    AdaptiveModalSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = stringResource(R.string.lib_pl_arrange_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.lib_pl_arrange_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(rows, key = { it.id }) { playlist ->
                    val dragging = reorder.isDragging(playlist.id)
                    com.ivor.ivormusic.ui.components.QueueRowContainer(
                        isDragging = dragging,
                        dragOffset = reorder.offsetFor(playlist.id),
                        removeEnabled = false,
                        onRemove = {},
                        modifier = if (dragging) Modifier else Modifier.animateItem()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center
                            ) {
                                val thumbnail = playlist.thumbnailUrl
                                if (thumbnail != null) {
                                    AsyncImage(
                                        model = thumbnail,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.PlaylistPlay,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = playlist.name ?: stringResource(R.string.untitled_song),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            com.ivor.ivormusic.ui.components.QueueDragHandle(
                                state = reorder,
                                rowKey = playlist.id,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
fun ArtistsGrid(
    songs: List<Song>,
    onArtistClick: (String) -> Unit,
    contentPadding: PaddingValues,
    sort: LibraryGroupSort = LibraryGroupSort.Name,
    onSortChange: (LibraryGroupSort) -> Unit = {},
    playCounts: Map<String, Int> = emptyMap()
) {
    val artists = remember(songs, sort, playCounts) {
        sort.apply(
            songs.filterNot { isUnknownArtist(it.artist) }.groupSongsByArtist()
        ) { song -> playCounts[song.id] ?: 0 }
    }

    if (artists.isEmpty()) {
        EmptyLibraryState(
            icon = Icons.Rounded.Person,
            title = stringResource(R.string.no_artists_yet),
            subtitle = stringResource(R.string.no_artists_yet_subtitle)
        )
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 140.dp), // Slightly smaller for artists
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
            start = 16.dp,
            end = 16.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "artists_sort", span = { GridItemSpan(maxLineSpan) }) {
            GroupSortHeader(
                countLabel = pluralStringResource(R.plurals.lib_artist_count, artists.size, artists.size),
                sort = sort,
                onSortChange = onSortChange
            )
        }
        items(artists, key = { (name, _) -> name }) { (artist, artistSongs) ->
             Column(
                 horizontalAlignment = Alignment.CenterHorizontally,
                 modifier = Modifier
                     .clip(RoundedCornerShape(20.dp))
                     .clickable { onArtistClick(artist) }
             ) {
                 Surface(
                     shape = CircleShape,
                     modifier = Modifier.size(140.dp),
                     color = MaterialTheme.colorScheme.surfaceContainerHigh,
                     shadowElevation = 6.dp,
                     border = libraryOpenBorder(LocalLibraryOpenItem.current?.artistName == artist)
                 ) {
                     val art = artistSongs.firstNotNullOfOrNull { it.albumArtUri }
                     if (art != null) {
                         AsyncImage(model = art, contentDescription = null, contentScale = ContentScale.Crop)
                     } else {
                         Box(contentAlignment = Alignment.Center) {
                             Icon(Icons.Rounded.Person, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                         }
                     }
                 }
                 Spacer(Modifier.height(12.dp))
                 Text(artist, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                 Text(
                     if (artistSongs.size == 1) "1 song" else "${artistSongs.size} songs",
                     style = MaterialTheme.typography.bodySmall,
                     color = MaterialTheme.colorScheme.onSurfaceVariant
                 )
             }
        }
    }
}

@Composable
fun AlbumsGrid(
    songs: List<Song>,
    onAlbumClick: (String, List<Song>) -> Unit,
    contentPadding: PaddingValues,
    sort: LibraryGroupSort = LibraryGroupSort.Name,
    onSortChange: (LibraryGroupSort) -> Unit = {},
    playCounts: Map<String, Int> = emptyMap()
) {
    // Filter BEFORE building grid items — filtering inside the item lambda
    // leaves blank holes in the grid for skipped albums.
    val albums = remember(songs, sort, playCounts) {
        sort.apply(
            songs.filterNot { isUnknownAlbum(it.album) }.groupSongsByAlbum()
        ) { song -> playCounts[song.id] ?: 0 }
    }

    if (albums.isEmpty()) {
        EmptyLibraryState(
            icon = Icons.Rounded.Album,
            title = stringResource(R.string.no_albums_yet),
            subtitle = stringResource(R.string.no_albums_yet_subtitle)
        )
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
            start = 16.dp,
            end = 16.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "albums_sort", span = { GridItemSpan(maxLineSpan) }) {
            GroupSortHeader(
                countLabel = pluralStringResource(R.plurals.lib_album_count, albums.size, albums.size),
                sort = sort,
                onSortChange = onSortChange
            )
        }
        items(albums, key = { (name, _) -> name }) { (album, albumSongs) ->
            val art = albumSongs.firstNotNullOfOrNull { it.albumArtUri?.toString() }
            ExpressivePlaylistCard(
                name = album,
                count = albumSongs.size,
                thumbnailUrl = art,
                subtitle = albumArtistLabel(
                    albumSongs,
                    stringResource(R.string.various_artists)
                ),
                selected = LocalLibraryOpenItem.current?.albumName == album,
                onClick = { onAlbumClick(album, albumSongs) }
            )
        }
    }
}

// ============ UI COMPONENTS ============

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveLikedSongsCard(count: Int, onClick: () -> Unit) {
    // A row, not a banner: the same height and rhythm as the shortcut rows
    // under it, so it reads as the first entry of the Library rather than a
    // poster in front of it. It keeps the tinted container and the heart in a
    // SoftBurst - that is what makes it findable - and drops the 120dp height
    // and headline type that made it shout.
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "likedCardScale"
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
        color = MaterialTheme.colorScheme.primaryContainer,
        border = libraryOpenBorder(LocalLibraryOpenItem.current?.playlistId == "LM")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialShapes.SoftBurst.toShape(),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Favorite,
                        null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.liked_songs),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (count == 1) "1 song" else "$count songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressivePlaylistCard(
    name: String,
    count: Int,
    thumbnailUrl: String?,
    subtitle: String? = null,
    description: String? = null,
    isLiked: Boolean = false,
    isEditable: Boolean = false,
    onEditConfirmed: (String, String?) -> Unit = { _, _ -> },
    onDeleteConfirmed: () -> Unit = {},
    /** Open in the detail pane beside the Library list; see [LocalLibraryOpenItem]. */
    selected: Boolean = false,
    onClick: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    // Flat expressive tile: no shadow — depth comes from tonal layering and
    // a press-scale spring, matching the settings rows and the liked hero
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "playlistCardScale"
    )

    // No clip on the column: the artwork Surface rounds itself, and clipping
    // here used to shave the corners off the title/subtitle text below it
    Column(
        modifier = Modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(1f)
                .fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxSize(),
                color = if (isLiked) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = libraryOpenBorder(selected)
            ) {
                if (thumbnailUrl != null && thumbnailUrl != "null") {
                    AsyncImage(model = thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop)
                } else {
                    // Placeholder art: icon seated in a morphing material shape
                    Box(contentAlignment = Alignment.Center) {
                        Surface(
                            shape = MaterialShapes.Cookie9Sided.toShape(),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (isLiked) Icons.Rounded.Favorite else Icons.AutoMirrored.Rounded.PlaylistPlay,
                                    null,
                                    modifier = Modifier.size(32.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
            // Track-count chip floating on the artwork
            if (count > 0) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.PlaylistPlay,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = Color.White
                        )
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitle ?: if (count == 1) "1 song" else "$count songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (isEditable) {
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Playlist options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_edit)) },
                                onClick = {
                                    showMenu = false
                                    showEditDialog = true
                                },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_delete)) },
                                onClick = {
                                    showMenu = false
                                    showDeleteDialog = true
                                },
                                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) }
                            )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditPlaylistDialog(
            initialName = name,
            initialDescription = description,
            onDismiss = { showEditDialog = false },
            onConfirm = { newName, newDescription ->
                onEditConfirmed(newName, newDescription)
                showEditDialog = false
            }
        )
    }
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_playlist_q)) },
            text = {
                Text(
                    "This will permanently remove \"$name\"."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteConfirmed()
                    showDeleteDialog = false
                }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun EditPlaylistDialog(
    initialName: String,
    initialDescription: String?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String?) -> Unit,
    title: String? = null
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        },
        title = { Text(title ?: stringResource(R.string.lib_edit_playlist)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.name_label)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.description_optional_label)) },
                    maxLines = 2
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim(), description.trim().ifBlank { null }) },
                enabled = name.isNotBlank()
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
fun SongListItem(
    song: Song,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Transparent,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(0.dp),
    isLiked: Boolean = false,
    showDuration: Boolean = false,
    /** Short metric shown where the duration normally sits (e.g. "12 plays"). */
    trailingLabel: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    /** Opens the song options sheet. Null leaves the row tap-only. */
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = shape,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation
    ) {
        ListItem(
            headlineContent = {
                Text(
                    song.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold,
                    color = com.ivor.ivormusic.ui.components.nowPlayingTitleColor(
                        song.id,
                        androidx.compose.material3.LocalContentColor.current
                    )
                )
            },
            supportingContent = { Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingContent = {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box {
                        if (song.albumArtUri != null)
                            AsyncImage(model = song.albumArtUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) { Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        com.ivor.ivormusic.ui.components.NowPlayingMark(song.id, Modifier.matchParentSize())
                        com.ivor.ivormusic.ui.components.SongSelectedMark(song, Modifier.matchParentSize())
                    }
                }
            },
            trailingContent = trailingContent ?: if (isLiked || showDuration || trailingLabel != null) {
                {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isLiked) {
                            Icon(
                                Icons.Rounded.Favorite,
                                contentDescription = stringResource(R.string.cd_favorite),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (trailingLabel != null) {
                            Text(
                                trailingLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (showDuration && song.duration > 0) {
                            Text(
                                formatSongDuration(song.duration),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else null,
            modifier = Modifier.songRowClick(onClick = onClick, onLongClick = onLongClick, song = song),
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
    }
}

/**
 * Tap to play, hold for the options sheet.
 *
 * Falls back to a plain `clickable` when there is no long-press action, because
 * `combinedClickable` with a null `onLongClick` still consumes the long press
 * and swallows it from anything underneath.
 *
 * Given its [song], the row also takes part in picking songs
 * ([com.ivor.ivormusic.ui.components.SongSelection]): while songs are being
 * picked, a tap or a hold ticks this one instead of playing it.
 */
@Composable
internal fun Modifier.songRowClick(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    song: Song? = null
): Modifier {
    val haptics = com.ivor.ivormusic.util.rememberKodaHaptics()
    val selection = com.ivor.ivormusic.ui.components.LocalSongSelection.current
    if (song != null && selection.isActive) {
        val pick = {
            haptics.performHapticFeedback(
                if (selection.isSelected(song)) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
            )
            selection.toggle(song)
        }
        return this.combinedClickable(onClick = pick, onLongClick = pick)
    }
    if (onLongClick == null) return this.clickable(onClick = onClick)
    return this.combinedClickable(
        onClick = onClick,
        onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongClick()
        }
    )
}

/**
 * Tells the song selection what this page lists, for Select all, and what
 * Remove means here. Withdrawn when the page leaves, so the deck never offers
 * a page's songs, or its removal, from somewhere else. A selection made here
 * ends with the page as well: leaving it is the user moving on.
 */
@Composable
internal fun OfferSongsForSelection(
    songs: List<Song>,
    remove: ((List<Song>) -> Unit)? = null
) {
    val selection = com.ivor.ivormusic.ui.components.LocalSongSelection.current
    val currentRemove by rememberUpdatedState(remove)
    val hasRemove = remove != null
    DisposableEffect(selection, songs, hasRemove) {
        selection.available = songs
        selection.removeAction = if (hasRemove) { picked -> currentRemove?.invoke(picked) } else null
        onDispose {
            if (selection.available === songs) {
                selection.available = emptyList()
                selection.removeAction = null
            }
        }
    }
    DisposableEffect(selection) {
        onDispose { selection.clear() }
    }
}

/** Compact "when was this added" label for the Recently added sort. */
private fun formatRelativeDate(
    timestamp: Long,
    todayLabel: String,
    yesterdayLabel: String
): String {
    val days = (System.currentTimeMillis() - timestamp) / 86_400_000L
    return when {
        days < 0L -> todayLabel // Clock skew or a file dated in the future
        days == 0L -> todayLabel
        days == 1L -> yesterdayLabel
        days < 7L -> "${days}d ago"
        days < 30L -> "${days / 7}w ago"
        days < 365L -> "${days / 30}mo ago"
        else -> "${days / 365}y ago"
    }
}

private fun formatSongDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
    }
}

/**
 * Vibrant floating toolbar shown instead of the play split button while the
 * playlist is in edit mode. Vibrant color is the M3 Expressive cue for a
 * temporary change in page behavior, and it keeps Done reachable mid-list.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ManageModeToolbar(
    hint: String,
    icon: ImageVector,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    HorizontalFloatingToolbar(
        expanded = true,
        modifier = modifier,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
        floatingActionButton = {
            FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = onDone) {
                Icon(Icons.Rounded.Done, contentDescription = "Finish editing")
            }
        }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.padding(start = 8.dp)
        )
        Text(
            text = hint,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}

@Composable
fun EmptyLibraryState(
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.AutoMirrored.Rounded.List,
    /** Optional recovery action, e.g. a Retry button on a failed fetch. */
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 100.dp)
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        )
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

// ============ PLAYLIST DETAIL SCREEN ============

/** Row height used only to size the loading skeleton; real rows measure themselves. */
private val TrackRowHeight = 68.dp

/**
 * Section header above the track list. Carries the count and, for editable
 * playlists, the Edit/Done toggle - the mode switch sits with the content it
 * changes rather than in the app bar.
 */
@Composable
private fun TrackSectionHeader(
    countLabel: String,
    manageEnabled: Boolean,
    canEdit: Boolean,
    /** The track sort control, or null where the list cannot be sorted. */
    sortButton: (@Composable () -> Unit)?,
    onToggleEdit: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Tracks",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                // Stands on the page's ground, not on a theme surface.
                color = playlistOnGround()
            )
            Text(
                text = countLabel,
                style = MaterialTheme.typography.bodySmall,
                color = playlistOnGround().copy(alpha = 0.78f)
            )
        }
        sortButton?.invoke()
        if (canEdit) {
            TextButton(
                onClick = onToggleEdit,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = if (manageEnabled) Icons.Rounded.Done else Icons.Rounded.EditNote,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(if (manageEnabled) stringResource(R.string.action_done) else stringResource(R.string.action_edit))
            }
        }
    }
}

/**
 * Placeholder rows shown while the track list is being fetched. Skeletons are
 * the house pattern for content whose shape is known in advance - they say how
 * much is coming, which a bare spinner cannot.
 */
@Composable
internal fun TrackSkeletonList(rows: Int = 6) {
    val transition = rememberInfiniteTransition(label = "trackSkeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.70f,
        // A pulse is a timed effect, not spatial motion, so a tween is correct here.
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "trackSkeletonAlpha"
    )
    val placeholder = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha)
    Column {
        repeat(rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TrackRowHeight)
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(placeholder)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(placeholder)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.36f)
                            .height(11.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(placeholder)
                    )
                }
            }
        }
    }
}

/**
 * One track row on the playlist page.
 *
 * Entering edit mode only swaps the trailing controls - rows keep their place
 * and their geometry. Only the row actually being dragged lifts into a card
 * (tonal fill, rounded corners, shadow, slight scale). That is the standard
 * reorder grammar, and it keeps mode entry to a content swap on the handful of
 * visible rows instead of a list-wide layout animation.
 *
 * The drag handle is a real handle: dragging it starts a reorder immediately.
 * A long press anywhere on the row is the accelerator for the same gesture.
 * Because the handle works on touch, no row needs a "hold" caption explaining
 * itself, and the destructive Remove stays a calm outlined glyph instead of a
 * filled block competing with the track for attention.
 *
 * Note on specs: the Dp animations below deliberately use a non-bouncy spring.
 * Corner radius and shadow elevation are clamped non-negative by the framework,
 * and an Expressive *spatial* spec is bouncy - it undershoots past zero on the
 * way back down and throws. Bouncy specs belong on scale, which can overshoot
 * safely.
 */
@Composable
private fun PlaylistTrackRow(
    song: Song,
    manageEnabled: Boolean,
    reorderEnabled: Boolean,
    isDragging: Boolean,
    dragHandleModifier: Modifier,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    /**
     * Connected-group geometry: the list gives the first row a round top and
     * the last row a round bottom while the seams between rows stay small, so
     * the whole track list reads as one container like the library shortcuts
     * card. A dragged row still lifts into a fully round card of its own.
     */
    topCorner: Dp = 20.dp,
    bottomCorner: Dp = 20.dp
) {
    val liftSpec = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
    // Rows stand on the page's own ground rather than on a neutral surface
    // role - see [playlistRaisedSurface] for why a `surfaceContainerLow` card
    // lands on the wrong side of a colored ground in a dark theme.
    // The playing row is the segmented list's "selected" state: a solid
    // `primary` fill and a fully rounded segment, so it stands out of the group
    // at a glance and moves when playback moves on. Not primaryContainer: this
    // page's ground *is* that colour (see playlistPageGround), so a container
    // fill vanished into it. `primary` is the cover's colour at the opposite
    // tone - bright on the dark ground, deep on the light one - which is the
    // contrast that survives every cover.
    // Derived per row, so a song change recomposes this row and the one that
    // was playing, not the track list around them.
    val highlighted = com.ivor.ivormusic.ui.components.isNowPlayingSong(song.id) && !isDragging
    val containerColor by animateColorAsState(
        targetValue = when {
            isDragging -> MaterialTheme.colorScheme.secondaryContainer
            highlighted -> MaterialTheme.colorScheme.primary
            else -> playlistRaisedSurface()
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "trackContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.onPrimary else playlistOnGround(),
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "trackContent"
    )
    val topRadius by animateDpAsState(
        targetValue = when {
            isDragging -> 24.dp
            highlighted -> 16.dp
            else -> topCorner
        },
        animationSpec = liftSpec,
        label = "trackTopCorner"
    )
    val bottomRadius by animateDpAsState(
        targetValue = when {
            isDragging -> 24.dp
            highlighted -> 16.dp
            else -> bottomCorner
        },
        animationSpec = liftSpec,
        label = "trackBottomCorner"
    )
    val shadowElevation by animateDpAsState(
        targetValue = if (isDragging) 12.dp else 0.dp,
        animationSpec = liftSpec,
        label = "trackShadow"
    )
    val liftScale by animateFloatAsState(
        targetValue = if (isDragging) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "trackLift"
    )

    Surface(
        modifier = modifier.graphicsLayer {
            scaleX = liftScale
            scaleY = liftScale
        },
        color = containerColor,
        shape = RoundedCornerShape(
            topStart = topRadius.coerceAtLeast(0.dp),
            topEnd = topRadius.coerceAtLeast(0.dp),
            bottomStart = bottomRadius.coerceAtLeast(0.dp),
            bottomEnd = bottomRadius.coerceAtLeast(0.dp)
        ),
        tonalElevation = 2.dp,
        shadowElevation = shadowElevation.coerceAtLeast(0.dp)
    ) {
        // A plain Row rather than ListItem: on material3 1.5 alphas a long
        // headline starved the trailing duration to zero width.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = (if (manageEnabled) Modifier else Modifier.songRowClick(onClick = onClick, onLongClick = onLongClick, song = song))
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(start = 16.dp, end = if (manageEnabled) 4.dp else 16.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (song.albumArtUri != null) {
                        AsyncImage(
                            model = song.albumArtUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    com.ivor.ivormusic.ui.components.NowPlayingMark(song.id, Modifier.matchParentSize())
                    com.ivor.ivormusic.ui.components.SongSelectedMark(song, Modifier.matchParentSize())
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold
                )
                Text(
                    song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (manageEnabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRemove, enabled = !isDragging) {
                        Icon(
                            imageVector = Icons.Rounded.RemoveCircleOutline,
                            contentDescription = "Remove ${song.title}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    if (reorderEnabled) {
                        Box(
                            modifier = dragHandleModifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragIndicator,
                                contentDescription = "Reorder ${song.title}",
                                tint = if (isDragging) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            } else if (song.duration > 0) {
                Text(
                    formatSongDuration(song.duration),
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor.copy(alpha = 0.7f),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * The swipe chrome around one playlist row. Both directions arm from the
 * swipe-actions setting, each naming its own action - remove, play or the
 * options sheet - so a right swipe can play while a left swipe removes.
 *
 * A swipe never keeps a dismissed row: removal leaves the list on its own
 * (a local row with an undo, a remote row through its confirm dialog), and
 * play and options leave nothing behind at all.
 */
@Composable
private fun PlaylistTrackSwipeContainer(
    startAction: String?,
    endAction: String?,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // `rememberSwipeToDismissBoxState` holds the lambda it was first given,
    // so the actions resolve through updated state - a settings change must
    // reach rows that are already on screen.
    val currentStart by rememberUpdatedState(startAction)
    val currentEnd by rememberUpdatedState(endAction)
    val currentAction by rememberUpdatedState(onAction)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            val action = when (value) {
                SwipeToDismissBoxValue.StartToEnd -> currentStart
                SwipeToDismissBoxValue.EndToStart -> currentEnd
                SwipeToDismissBoxValue.Settled -> null
            }
            if (action != null) currentAction(action)
            false
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        // A null direction does not arm rather than snapping back from a
        // gesture that looked like it worked.
        enableDismissFromStartToEnd = startAction != null,
        enableDismissFromEndToStart = endAction != null,
        backgroundContent = {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
                // A snapshot read, so the backdrop recomposes with every
                // pixel of the drag rather than only past the threshold.
                val offsetPx = runCatching { dismissState.requireOffset() }.getOrDefault(0f)
                PlaylistTrackSwipeBackground(
                    offsetPx = offsetPx,
                    widthPx = widthPx,
                    startAction = startAction,
                    endAction = endAction,
                )
            }
        },
        modifier = modifier,
    ) {
        content()
    }
}

/**
 * What sits behind a playlist row being swiped: a tonal wash in the action's
 * color with the action riding it as a solid pill - icon plus name. The label
 * is the point: a wash alone does not say whether letting go plays the song
 * or removes it.
 *
 * The pill grows out of the drag - small and faint at first touch, full size
 * and ink at the threshold - leans slightly toward the finger, and lifts with
 * a shadow once past it, so "letting go runs this" is visible before it
 * happens. Finger-driven throughout, so values map straight off the offset
 * with no spring or tween involved.
 *
 * @param offsetPx live drag offset, 0 at rest. Its sign picks the side, its
 * magnitude the intensity: 1.0 is the dismiss threshold, half the row.
 */
@Composable
private fun PlaylistTrackSwipeBackground(
    offsetPx: Float,
    widthPx: Float,
    startAction: String?,
    endAction: String?,
) {
    val action = when {
        offsetPx > 0.5f -> startAction
        offsetPx < -0.5f -> endAction
        else -> null
    }
    val intensity = if (widthPx > 0f) {
        (kotlin.math.abs(offsetPx) / widthPx / 0.5f).coerceIn(0f, 1f)
    } else {
        0f
    }
    // Nothing to show at rest: the row covers this layer entirely, so settled
    // rows in a long list skip the icon and label work below.
    if (intensity <= 0f) return
    val container = when (action) {
        ThemePreferences.PLAYLIST_SWIPE_ACTION_REMOVE -> MaterialTheme.colorScheme.errorContainer
        ThemePreferences.PLAYLIST_SWIPE_ACTION_PLAY -> MaterialTheme.colorScheme.primaryContainer
        ThemePreferences.PLAYLIST_SWIPE_ACTION_QUEUE -> MaterialTheme.colorScheme.secondaryContainer
        ThemePreferences.PLAYLIST_SWIPE_ACTION_OPTIONS -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val content = when (action) {
        ThemePreferences.PLAYLIST_SWIPE_ACTION_REMOVE -> MaterialTheme.colorScheme.onErrorContainer
        ThemePreferences.PLAYLIST_SWIPE_ACTION_PLAY -> MaterialTheme.colorScheme.onPrimaryContainer
        ThemePreferences.PLAYLIST_SWIPE_ACTION_QUEUE -> MaterialTheme.colorScheme.onSecondaryContainer
        ThemePreferences.PLAYLIST_SWIPE_ACTION_OPTIONS -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val icon = when (action) {
        ThemePreferences.PLAYLIST_SWIPE_ACTION_REMOVE -> Icons.Rounded.DeleteOutline
        ThemePreferences.PLAYLIST_SWIPE_ACTION_PLAY -> Icons.Rounded.PlayArrow
        ThemePreferences.PLAYLIST_SWIPE_ACTION_QUEUE -> Icons.AutoMirrored.Rounded.QueueMusic
        else -> Icons.Rounded.MoreVert
    }
    val label = when (action) {
        ThemePreferences.PLAYLIST_SWIPE_ACTION_REMOVE -> stringResource(R.string.swipe_action_remove)
        ThemePreferences.PLAYLIST_SWIPE_ACTION_PLAY -> stringResource(R.string.swipe_action_play)
        ThemePreferences.PLAYLIST_SWIPE_ACTION_QUEUE -> stringResource(R.string.swipe_action_queue)
        ThemePreferences.PLAYLIST_SWIPE_ACTION_OPTIONS -> stringResource(R.string.swipe_action_options)
        else -> null
    }
    // Past the dismiss threshold the finger has committed.
    val committed = intensity >= 1f

    // No clip of its own: the swipe container is already clipped to the row's
    // connected-group shape, so this wash is exactly card-shaped for free.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(container.copy(alpha = 0.35f + 0.65f * intensity)),
        contentAlignment = if (offsetPx < 0f) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = container,
            contentColor = content,
            tonalElevation = 2.dp,
            shadowElevation = if (committed) 6.dp else 0.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .graphicsLayer {
                    val scale = (0.6f + 0.4f * intensity) * (if (committed) 1.08f else 1f)
                    scaleX = scale
                    scaleY = scale
                    alpha = intensity
                    // The pill leans toward the finger without chasing it.
                    translationX = (offsetPx * 0.18f).coerceIn(-72f, 72f)
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Playlist / album detail page.
 *
 * Layout follows the house grammar: one hero (the artwork), one primary action
 * (the play split button), page actions in the app bar overflow, and the edit
 * mode toggle in the track section header next to what it changes. Destructive
 * actions (delete playlist, remove track) run calm - no bounce, plain glyphs,
 * and an undo where the change is locally reversible.
 *
 * Reordering measures the real laid-out row geometry from the lazy list rather
 * than assuming a fixed row height, swaps at most once per frame from the
 * frame loop (so a burst of pointer events cannot double-swap against stale
 * layout), and auto-scrolls when the dragged row nears a viewport edge.
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class
)
@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistDisplayItem,
    onBack: () -> Unit,
    onPlayQueue: (List<Song>, Song?) -> Unit,
    /** Play a collection with shuffle mode on; see PlayerViewModel.playQueueShuffled. */
    onShuffleQueue: (List<Song>) -> Unit,
    viewModel: HomeViewModel,
    preloadedSongs: List<Song>? = null,
    isAlbum: Boolean = false,
    onSongLongPress: ((Song) -> Unit)? = null,
    /**
     * Queue a song without playing it. Hoisted like [onSongLongPress] because
     * the queue lives in the PlayerViewModel up in HomeScreen. Null leaves the
     * queue swipe action disarmed. The boolean is play-next: true inserts after
     * the current song, false appends at the end.
     */
    onEnqueueSong: ((Song, Boolean) -> Unit)? = null,
    /** Open the add-songs screen for a device playlist. */
    onSearchSongsRequest: (() -> Unit)?
) {
    val userPlaylists by viewModel.userPlaylists.collectAsState()
    val localPlaylistIds by viewModel.localPlaylistIds.collectAsState()
    val resolvedPlaylist = remember(playlist, userPlaylists, isAlbum) {
        if (isAlbum) playlist else userPlaylists.firstOrNull { it.id == playlist.id } ?: playlist
    }
    val isLocalPlaylist = remember(playlist.id, localPlaylistIds, isAlbum) {
        !isAlbum && localPlaylistIds.contains(playlist.id)
    }

    val shareContext = LocalContext.current
    val likedSongs by viewModel.likedSongs.collectAsState()
    val playlistRepository = remember(shareContext) { PlaylistRepository(shareContext.applicationContext) }
    val trackKeyPrefix = "playlist_${resolvedPlaylist.id}"
    var songRows by remember(resolvedPlaylist.id, preloadedSongs, isAlbum) {
        val initialSongs = when {
            preloadedSongs != null -> if (isAlbum) preloadedSongs.sortedInAlbumOrder() else preloadedSongs
            resolvedPlaylist.id == "LM" -> likedSongs
            // Edits write the stored rows, including tracks absent from the current scan.
            else -> playlistRepository.userPlaylists.value.firstOrNull { it.id == resolvedPlaylist.id }?.songs.orEmpty()
        }
        mutableStateOf(playlistSongRows(initialSongs, trackKeyPrefix))
    }
    val deviceSongs by viewModel.songs.collectAsState()
    val visibleRows = remember(songRows, deviceSongs) {
        visiblePlaylistRows(songRows, deviceSongs)
    }
    val songs = remember(visibleRows) { visibleRows.map { it.song } }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var isReorderMode by remember { mutableStateOf(false) }
    var descriptionExpanded by remember { mutableStateOf(false) }
    var reorderDirty by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptics = com.ivor.ivormusic.util.rememberKodaHaptics()
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    // Swipe actions, read live so a settings change reaches rows that are
    // already on screen - no DI here, one instance per screen.
    val swipePrefs = remember(shareContext) { ThemePreferences(shareContext) }
    val swipeEnabled by swipePrefs.playlistSwipeEnabled.collectAsState()
    val swipeStartSetting by swipePrefs.playlistSwipeStartAction.collectAsState()
    val swipeEndSetting by swipePrefs.playlistSwipeEndAction.collectAsState()

    // Search state
    var searchQuery by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }

    val hasCustomCover = resolvedPlaylist.thumbnailUrl?.contains("/custom_") == true
    val coverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        // Null is the user backing out of the picker, which is not a failure
        // and must not clear the cover they already have.
        if (uri != null) viewModel.setLocalPlaylistCover(resolvedPlaylist.id, uri)
    }
    val pickCover: () -> Unit = {
        coverPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }
    val exportDone: (Boolean) -> Unit = { ok ->
        scope.launch {
            snackbarHostState.showSnackbar(
                shareContext.getString(if (ok) R.string.pl_export_done else R.string.pl_export_failed)
            )
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri ->
        if (uri != null) scope.launch {
            exportDone(viewModel.exportPlaylist(songs, uri))
        }
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) scope.launch {
            exportDone(viewModel.exportPlaylist(songs, uri, csv = true))
        }
    }
    var showExportSheet by remember { mutableStateOf(false) }
    if (showExportSheet) {
        PlaylistExportSheet(
            songCount = songs.size,
            onPick = { csv ->
                showExportSheet = false
                val base = (resolvedPlaylist.name ?: "playlist").replace(Regex("[\\\\/:*?\"<>|]"), "_")
                if (csv) exportCsvLauncher.launch("$base.csv") else exportLauncher.launch("$base.m3u8")
            },
            onDismiss = { showExportSheet = false }
        )
    }

    // Drag state. The dragged row is addressed by its lazy list key so the
    // reorder maths can read real offsets and sizes out of the layout.
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    // The track sort: a view over songRows, never a write to the playlist,
    // remembered per playlist. An album keeps its track order - sorting a
    // record's tracks is not something people reach for - and Edit shows the
    // playlist's own order, because that is the order a drag rearranges.
    val canSortTracks = !isAlbum
    var trackSort by remember(resolvedPlaylist.id) {
        mutableStateOf(PlaylistTrackSortChoice.decode(swipePrefs.getPlaylistTrackSort(resolvedPlaylist.id)))
    }
    val shownSort = if (isReorderMode || !canSortTracks) PlaylistTrackSortChoice.Default else trackSort
    val sortedRows = remember(visibleRows, shownSort) { visibleRows.sortedForPlaylist(shownSort) { it.song } }
    val sortedSongs = remember(sortedRows) { sortedRows.map { it.song } }

    val filteredRows = remember(sortedRows, searchQuery) {
        if (searchQuery.isBlank()) sortedRows
        else sortedRows.filter { row ->
            row.song.title.contains(searchQuery, ignoreCase = true) ||
                row.song.artist.contains(searchQuery, ignoreCase = true)
        }
    }
    val filteredSongs = remember(filteredRows) { filteredRows.map { it.song } }

    // How far the hero header has scrolled away, 0..1. Drives the app bar fade
    // and the artwork parallax continuously - a boolean threshold makes the bar
    // pop, which is exactly the snap the motion rules forbid.
    //
    // These stay as State objects and are only ever read inside graphicsLayer /
    // drawBehind lambdas. Reading them in the composable body would recompose
    // the whole page (LazyColumn content included) on every scroll frame; read
    // from a deferred lambda, a scroll only re-runs the layer or the draw.
    val headerCollapse = remember {
        derivedStateOf {
            val header = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }
            when {
                header == null -> 1f
                header.size <= 0 -> 0f
                else -> (-header.offset.toFloat() / header.size).coerceIn(0f, 1f)
            }
        }
    }
    val barAlpha = remember {
        derivedStateOf {
            if (isSearchActive) 1f else (headerCollapse.value / 0.55f).coerceIn(0f, 1f)
        }
    }

    if (resolvedPlaylist.id == "LM" && preloadedSongs == null) {
        LaunchedEffect(likedSongs) {
            songRows = playlistSongRows(likedSongs, trackKeyPrefix)
        }
    }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            withFrameNanos { }
            runCatching { searchFocus.requestFocus() }
        } else {
            focusManager.clearFocus()
        }
    }

    val commitLocalOrder: () -> Unit = {
        if (reorderDirty) {
            viewModel.replaceLocalPlaylistSongs(
                resolvedPlaylist.id,
                songRows.map { it.song }
            )
            reorderDirty = false
        }
    }

    val exitReorderMode: () -> Unit = {
        isReorderMode = false
        draggingKey = null
        dragOffsetY = 0f
        commitLocalOrder()
    }

    // Back leaves the transient modes before it leaves the page.
    BackHandler(enabled = isSearchActive || isReorderMode) {
        if (isSearchActive) {
            isSearchActive = false
            searchQuery = ""
        } else {
            exitReorderMode()
        }
    }

    val finishReorderDrag: () -> Unit = {
        val movedKey = draggingKey
        draggingKey = null
        dragOffsetY = 0f
        if (movedKey != null) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        commitLocalOrder()
    }

    val beginDrag: (PlaylistSongRow) -> Unit = { row ->
        draggingKey = row.key
        dragOffsetY = 0f
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // Swaps the dragged row with whichever row its centre currently covers.
    // Offsets come from the live layout, so rows of any height (edit mode adds
    // padding) stay glued to the finger. Called once per frame from the drag
    // loop below, never straight from a pointer event, because layoutInfo only
    // refreshes after relayout and two swaps against one snapshot would jump.
    val settleSwap: () -> Unit = settle@{
        val key = draggingKey ?: return@settle
        val info = listState.layoutInfo
        val current = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return@settle
        val centre = current.offset + current.size / 2f + dragOffsetY
        val target = info.visibleItemsInfo.firstOrNull { candidate ->
            val candidateKey = candidate.key
            candidateKey is String &&
                candidateKey != key &&
                candidateKey.startsWith(trackKeyPrefix) &&
                centre >= candidate.offset &&
                centre <= candidate.offset + candidate.size
        } ?: return@settle
        val from = songRows.indexOfFirst { it.key == key }
        val to = songRows.indexOfFirst { it.key == target.key }
        if (from < 0 || to < 0 || from == to) return@settle
        songRows = songRows.toMutableList().apply { add(to, removeAt(from)) }
        // The row's settled slot just moved to the target's; cancel that out of
        // the drag offset so the row does not visibly jump under the finger.
        dragOffsetY -= (target.offset - current.offset).toFloat()
        if (isLocalPlaylist) reorderDirty = true
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    // Per-frame drag loop: auto-scroll near the viewport edges, then resolve a
    // swap. Running the swap here (not in onDrag) also means a finger parked at
    // the edge keeps reordering while the list scrolls under it.
    LaunchedEffect(draggingKey) {
        val key = draggingKey ?: return@LaunchedEffect
        val edge = with(density) { 96.dp.toPx() }
        val maxStep = with(density) { 14.dp.toPx() }
        while (isActive) {
            withFrameNanos { }
            val info = listState.layoutInfo
            val current = info.visibleItemsInfo.firstOrNull { it.key == key }
            if (current != null) {
                val top = current.offset + dragOffsetY
                val bottom = top + current.size
                val delta = when {
                    bottom > info.viewportEndOffset - edge ->
                        (bottom - (info.viewportEndOffset - edge)).coerceAtMost(maxStep)
                    top < info.viewportStartOffset + edge ->
                        (top - (info.viewportStartOffset + edge)).coerceAtLeast(-maxStep)
                    else -> 0f
                }
                if (delta != 0f) listState.scrollBy(delta)
            }
            settleSwap()
        }
    }

    val sortLocal: (PlaylistSortAction) -> Unit = { action ->
        val previous = songRows
        songRows = when (action) {
            PlaylistSortAction.Title -> songRows.sortedBy { it.song.title.lowercase() }
            PlaylistSortAction.Artist -> songRows.sortedWith(
                compareBy({ it.song.artist.lowercase() }, { it.song.title.lowercase() })
            )
            PlaylistSortAction.Album -> songRows.sortedWith(
                compareBy({ it.song.album.lowercase() }, { it.song.title.lowercase() })
            )
            PlaylistSortAction.Reverse -> songRows.reversed()
            PlaylistSortAction.Shuffle -> songRows.shuffled()
        }
        if (songRows != previous) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            viewModel.replaceLocalPlaylistSongs(resolvedPlaylist.id, songRows.map { it.song })
            reorderDirty = false
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = shareContext.getString(R.string.lib_sorted),
                    actionLabel = shareContext.getString(R.string.undo),
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    songRows = previous
                    viewModel.replaceLocalPlaylistSongs(resolvedPlaylist.id, previous.map { it.song })
                }
            }
        }
    }

    val removeSong: (PlaylistSongRow) -> Unit = { row ->
        val song = row.song
        val previous = songRows
        songRows = songRows.filterNot { it.key == row.key }
        viewModel.replaceLocalPlaylistSongs(
            resolvedPlaylist.id,
            songRows.map { it.song }
        )
        reorderDirty = false
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Removed ${song.title}",
                actionLabel = shareContext.getString(R.string.undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                songRows = previous
                viewModel.replaceLocalPlaylistSongs(
                    resolvedPlaylist.id,
                    previous.map { it.song }
                )
            }
        }
    }

    // Picking songs on this page: Select all takes what the page shows (the
    // search filter included), and a device playlist can drop the picked
    // songs in one go, with the same undo a single removal gets.
    OfferSongsForSelection(
        songs = filteredSongs,
        remove = if (isLocalPlaylist && !isReorderMode) {
            { picked ->
                val ids = picked.mapTo(HashSet()) { it.id }
                val keys = visibleRows.filter { it.song.id in ids }.mapTo(HashSet()) { it.key }
                val previous = songRows
                songRows = songRows.filterNot { it.key in keys }
                if (songRows.size != previous.size) {
                    viewModel.replaceLocalPlaylistSongs(resolvedPlaylist.id, songRows.map { it.song })
                    reorderDirty = false
                    scope.launch {
                        val result = snackbarHostState.showSnackbar(
                            message = shareContext.resources.getQuantityString(
                                R.plurals.sel_removed, previous.size - songRows.size, previous.size - songRows.size
                            ),
                            actionLabel = shareContext.getString(R.string.undo),
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            songRows = previous
                            viewModel.replaceLocalPlaylistSongs(resolvedPlaylist.id, previous.map { it.song })
                        }
                    }
                }
            }
        } else null
    )

    // A swipe direction names its action in settings. Remove only arms where
    // this page can actually remove, queue only where someone above handed a
    // queue over, options only where a sheet exists to open.
    val resolveSwipeSetting: (String) -> String? = { setting ->
        when {
            setting == ThemePreferences.PLAYLIST_SWIPE_ACTION_OFF -> null
            setting == ThemePreferences.PLAYLIST_SWIPE_ACTION_REMOVE && !isLocalPlaylist -> null
            setting == ThemePreferences.PLAYLIST_SWIPE_ACTION_QUEUE && onEnqueueSong == null -> null
            setting == ThemePreferences.PLAYLIST_SWIPE_ACTION_OPTIONS &&
                onSongLongPress == null -> null
            setting != ThemePreferences.PLAYLIST_SWIPE_ACTION_PLAY &&
                setting != ThemePreferences.PLAYLIST_SWIPE_ACTION_QUEUE &&
                setting != ThemePreferences.PLAYLIST_SWIPE_ACTION_REMOVE &&
                setting != ThemePreferences.PLAYLIST_SWIPE_ACTION_OPTIONS -> null
            else -> setting
        }
    }

    // The page dresses in the cover. Palette accents extracted from the
    // artwork replace the theme's accent roles while surfaces stay on the app
    // theme (the player's own rememberArtworkColorScheme, reused), so Play,
    // Save, the FAB and the wash behind the list all match the art. The base
    // theme holds while extraction runs, when the art has no usable swatches,
    // and when the user has turned artwork colors off - someone who switched
    // that off did so because they want the app's own palette, and a page
    // that tints itself from the cover anyway is the switch not working.
    val heroArt = resolvedPlaylist.thumbnailUrl?.takeIf { it.isNotBlank() && it != "null" }
    val artworkColorsEnabled by swipePrefs.playerArtworkColors.collectAsState()
    val artworkScheme = rememberArtworkColorScheme(
        enabled = artworkColorsEnabled,
        albumArtUri = heroArt,
        base = MaterialTheme.colorScheme
    )
    MaterialTheme(colorScheme = artworkScheme) {
    Scaffold(
        topBar = {
            // The bar settles into the page's ground rather than onto it: an
            // untinted `surface` slab fading in over a cover-colored page
            // reads as a grey card sliding over it. It is the ground exactly,
            // so what the bar separates is the scrolling rows passing under
            // it, not itself from the page.
            val barColor = playlistPageGround()
            Box(modifier = Modifier.drawBehind { drawRect(barColor, alpha = barAlpha.value) }) {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                resolvedPlaylist.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.graphicsLayer {
                                    alpha = barAlpha.value
                                    translationY = (1f - barAlpha.value) * 20.dp.toPx()
                                }
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = {
                                commitLocalOrder()
                                onBack()
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                            }
                        },
                        actions = {
                            if (onSearchSongsRequest != null && !isSearchActive && isLocalPlaylist) {
                                IconButton(onClick = {
                                    if (isReorderMode) exitReorderMode()
                                    onSearchSongsRequest()
                                }) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.import_title)
                                    )
                                }
                            }
                            IconButton(onClick = {
                                if (isReorderMode) exitReorderMode()
                                isSearchActive = !isSearchActive
                                if (!isSearchActive) searchQuery = ""
                            }) {
                                Icon(
                                    imageVector = if (isSearchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = if (isSearchActive) stringResource(R.string.cd_clear_search) else stringResource(R.string.lib_search_in_playlist)
                                )
                            }
                            // Page-level actions live behind one overflow so the
                            // bar keeps to the 1-2 visible actions M3E asks for,
                            // and Delete is not a peer of Rename on the page.
                            val canCopyToLocal = !isLocalPlaylist && songs.isNotEmpty()
                            if (isLocalPlaylist || songs.isNotEmpty()) {
                                Box {
                                    IconButton(onClick = { showOverflow = true }) {
                                        Icon(Icons.Rounded.MoreVert, "More options")
                                    }
                                    DropdownMenu(
                                        expanded = showSortMenu,
                                        onDismissRequest = { showSortMenu = false }
                                    ) {
                                        PlaylistSortAction.entries.forEach { action ->
                                            DropdownMenuItem(
                                                text = { Text(stringResource(action.label)) },
                                                onClick = {
                                                    showSortMenu = false
                                                    sortLocal(action)
                                                }
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = showOverflow,
                                        onDismissRequest = { showOverflow = false }
                                    ) {
                                        if (isLocalPlaylist) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.lib_edit_details)) },
                                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                                onClick = {
                                                    showOverflow = false
                                                    showEditDialog = true
                                                }
                                            )
                                        }
                                        if (isLocalPlaylist && songs.size > 1) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.lib_sort_playlist)) },
                                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Sort, null) },
                                                onClick = {
                                                    showOverflow = false
                                                    showSortMenu = true
                                                }
                                            )
                                        }
                                        if (songs.isNotEmpty()) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.pl_export_title)) },
                                                leadingIcon = { Icon(Icons.Rounded.FileUpload, null) },
                                                onClick = {
                                                    showOverflow = false
                                                    showExportSheet = true
                                                }
                                            )
                                        }
                                        if (isLocalPlaylist) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.lib_change_cover)) },
                                                leadingIcon = { Icon(Icons.Rounded.PhotoCamera, null) },
                                                onClick = {
                                                    showOverflow = false
                                                    pickCover()
                                                }
                                            )
                                            if (songs.any { it.albumArtUri != null }) {
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.lib_cover_from_songs)) },
                                                    leadingIcon = { Icon(Icons.Rounded.GridView, null) },
                                                    onClick = {
                                                        showOverflow = false
                                                        scope.launch {
                                                            val ok = viewModel.coverLocalPlaylistFromSongs(
                                                                resolvedPlaylist.id,
                                                                songs
                                                            )
                                                            snackbarHostState.showSnackbar(
                                                                shareContext.getString(
                                                                    if (ok) R.string.lib_cover_from_songs_done
                                                                    else R.string.lib_cover_from_songs_failed
                                                                )
                                                            )
                                                        }
                                                    }
                                                )
                                            }
                                            // Only offered once there is
                                            // something to undo: on a generated
                                            // cover it would do nothing visible.
                                            if (hasCustomCover) {
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.lib_reset_cover)) },
                                                    leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                                                    onClick = {
                                                        showOverflow = false
                                                        viewModel.resetLocalPlaylistCover(resolvedPlaylist.id)
                                                    }
                                                )
                                            }
                                        }
                                        if (canCopyToLocal) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.lib_copy_editable)) },
                                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                                onClick = {
                                                    showOverflow = false
                                                    haptics.performHapticFeedback(
                                                        HapticFeedbackType.Confirm
                                                    )
                                                    scope.launch {
                                                        viewModel.createLocalPlaylistWithSongs(
                                                            name = resolvedPlaylist.name,
                                                            description = resolvedPlaylist.description,
                                                            songs = songs
                                                        )
                                                        snackbarHostState.showSnackbar(
                                                            shareContext.getString(R.string.lib_copy_editable_done)
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                        if (isLocalPlaylist) {
                                            HorizontalDivider()
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        stringResource(R.string.delete_playlist),
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Rounded.Delete,
                                                        null,
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                onClick = {
                                                    showOverflow = false
                                                    showDeleteDialog = true
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent
                        )
                    )
                    // Pinned rather than sticky in the list: the field is always
                    // reachable while searching, and it composes immediately so
                    // it can take focus without waiting for a scroll.
                    // Default (non-bouncy) size springs on purpose: an
                    // Expressive spatial spec bounces, and a bouncing height
                    // undershoots negative. Bounce belongs on scale and
                    // translation, not on anything that measures.
                    AnimatedVisibility(
                        visible = isSearchActive,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Find in ${if (isAlbum) "album" else "playlist"}") },
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, "Clear search")
                                    }
                                }
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 12.dp)
                                .focusRequester(searchFocus),
                            shape = RoundedCornerShape(28.dp),
                            colors = TextFieldDefaults.colors(
                                // Stands on the ground the same way the rows
                                // it filters do.
                                focusedContainerColor = playlistRaisedSurface(),
                                unfocusedContainerColor = playlistRaisedSurface(),
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent
                            ),
                            singleLine = true
                        )
                    }
                }
            }
        },
        snackbarHost = {
            DismissibleSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(
                    bottom = com.ivor.ivormusic.ui.components.LocalBottomOverlayInset.current
                )
            )
        },
        floatingActionButton = {
            if (isReorderMode) {
                // Vibrant floating toolbar = the M3 Expressive signal for a
                // temporary edit mode; stays reachable however far the list scrolls
                ManageModeToolbar(
                    hint = stringResource(R.string.lib_drag_hint),
                    icon = Icons.Rounded.DragIndicator,
                    onDone = exitReorderMode,
                    modifier = Modifier.padding(
                        bottom = com.ivor.ivormusic.ui.components.LocalBottomOverlayInset.current
                    )
                )
            }
        }
    ) { _ ->
        // The scaffold's inset is deliberately dropped: the cover draws under
        // the transparent top bar and the status bar, which is the whole point
        // of the hero, and the list carries its own bottom padding for the
        // navigation bar and the floating overlays.
        // The cover's color is the page, not a flourish at the top of it: one
        // flat ground the artwork blends into and the page then carries to the
        // bottom, however long the track list is. See [playlistPageGround] for
        // why this is not a gradient.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(playlistPageGround())
        ) {
        // Enough scroll clearance for the floating overlays plus the FAB
        val listBottomPadding = com.ivor.ivormusic.ui.components.LocalBottomOverlayInset.current +
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 88.dp
        // The page's items, as one block both layouts draw from: a phone gets
        // header and tracks in one list, a wide pane gets the header in a
        // column of its own beside the tracks (see the layout at the end).
        val pageItems: androidx.compose.foundation.lazy.LazyListScope.(
            showHeader: Boolean,
            showTracks: Boolean
        ) -> Unit = { showHeader, showTracks ->
            // Hero: the cover fills the top of the page edge to edge under
            // the status bar, then dissolves into the page's own tint, with
            // the title, the facts and the controls stacked on that tint
            // below it - the artist page's immersive top, for collections.
            //
            // The title sits *below* the cover rather than on it. On the
            // artist page a name can be set over a photo because a portrait
            // has a predictable shape; a playlist cover is any image at all,
            // including a white one, and no scrim tuning makes type over it
            // reliable across every cover. Below it, the title is drawn on
            // the page's own tint, so it reads in both themes on all of the
            // app's palettes.
            if (showHeader) item {
                // The status-bar scrim is drawn in the page's ground rather
                // than in the bare background, so the band the app bar fades
                // in over is already the page's own color.
                val windowHeight = com.ivor.ivormusic.ui.theme.windowDpSize().height
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Beside the tracks the cover is an object in a column,
                    // not a banner across the page: square, rounded, inset.
                    if (!showTracks) PlaylistSideCover(
                        heroArt = heroArt,
                        isAlbum = isAlbum,
                        onPickCover = if (isLocalPlaylist) pickCover else null
                    ) else BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            // Below the transparent app bar rather than under
                            // it: the back and overflow buttons sit on the
                            // page's own ground, and the cover is whole.
                            .statusBarsPadding()
                            .padding(top = 64.dp)
                    ) {
                        // A square cover in the middle of the page, the way
                        // music players set a playlist: big enough to know it
                        // by, small enough that the title, the controls and
                        // the first tracks are on screen with it. It was a
                        // full-width banner ~0.94 of the width tall, which on a
                        // phone filled the screen before a single track.
                        val coverSize = (maxWidth * 0.62f)
                            .coerceAtMost(windowHeight * 0.32f)
                            .coerceIn(160.dp, 280.dp)
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(coverSize)
                                .graphicsLayer {
                                    // Scroll-driven, not time-driven: the
                                    // cover settles back as the list rises,
                                    // so there is nothing here to reduce.
                                    val collapse = headerCollapse.value
                                    translationY = collapse * size.height * 0.18f
                                    alpha = 1f - collapse * 0.5f
                                    val scale = 1f - collapse * 0.08f
                                    scaleX = scale
                                    scaleY = scale
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .then(
                                        // The cover is the affordance for
                                        // changing it, where people look.
                                        if (isLocalPlaylist) {
                                            Modifier.clickable(onClick = pickCover)
                                        } else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (heroArt != null) {
                                    VideoThumbnail(
                                        model = heroArt,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        showProgress = false,
                                        placeholderColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                } else {
                                    // No cover anywhere: the collection's
                                    // glyph on the theme's containers.
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        MaterialTheme.colorScheme.primaryContainer,
                                                        MaterialTheme.colorScheme.tertiaryContainer
                                                    )
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isAlbum) Icons.Rounded.Album else Icons.AutoMirrored.Rounded.PlaylistPlay,
                                            contentDescription = null,
                                            modifier = Modifier.size(coverSize * 0.3f),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }

                            // Badge on the cover's corner, so the artwork
                            // reads as editable without a caption.
                            if (isLocalPlaylist) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                        .clickable(onClick = pickCover)
                                ) {
                                    Icon(
                                        Icons.Rounded.PhotoCamera,
                                        contentDescription = stringResource(R.string.lib_change_cover_art),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier
                                            .padding(9.dp)
                                            .size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Title and facts, set the way the artist page sets a
                    // name: poster face, start-aligned, sized down rather
                    // than cut when the name is a long one.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PLAYLIST_GUTTER)
                            .padding(top = 14.dp)
                    ) {
                        Text(
                            text = resolvedPlaylist.name,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = MontserratFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.02).em,
                                lineHeight = 1.08.em
                            ),
                            color = playlistOnGround(),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            // Big for "Focus", smaller rather than cut for
                            // "Songs to sing in the shower at 3am".
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 24.sp,
                                maxFontSize = 38.sp,
                                stepSize = 2.sp
                            )
                        )

                        val totalDurationLabel = remember(songs) {
                            formatTotalDuration(songs.sumOf { it.duration })
                        }
                        val releaseType = songs.firstOrNull()?.releaseType ?: resolvedPlaylist.releaseType
                        val releaseYear = songs.firstOrNull()?.releaseYear ?: resolvedPlaylist.releaseYear
                        val kindLabel = stringResource(releaseType?.labelRes ?: R.string.label_album)
                        Text(
                            text = listOfNotNull(
                                if (isAlbum) kindLabel else stringResource(R.string.label_playlist),
                                resolvedPlaylist.uploaderName.takeIf { isAlbum && it.isNotBlank() },
                                releaseYear?.toString()?.takeIf { isAlbum },
                                if (songs.size == 1) "1 track" else "${songs.size} tracks",
                                totalDurationLabel
                            ).joinToString("  ·  "),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = playlistOnGround().copy(alpha = 0.8f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    // Playback is the page's one primary action, directly
                    // under the facts it acts on. Everything else is a
                    // quieter row beneath it.
                    if (songs.isNotEmpty() && !isReorderMode && !isSearchActive) {
                        CollectionPlaybackActions(
                            // Plays in the order on screen, sorted or not.
                            onPlay = { onPlayQueue(sortedSongs, sortedSongs.first()) },
                            onShuffle = { onShuffleQueue(songs) },
                            modifier = Modifier
                                .padding(horizontal = PLAYLIST_GUTTER)
                                .padding(top = 18.dp),
                        )
                    }

                    // Tap to expand: a published playlist's description can
                    // run to paragraphs, and two lines is all the page owes
                    // it before the tracks.
                    if (!resolvedPlaylist.description.isNullOrBlank()) {
                        Text(
                            text = resolvedPlaylist.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = playlistOnGround().copy(alpha = 0.78f),
                            maxLines = if (descriptionExpanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PLAYLIST_GUTTER)
                                .padding(top = 14.dp)
                                .animateContentSize()
                                .clickable { descriptionExpanded = !descriptionExpanded }
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                }
            }

            if (showTracks) {
            // Track section header. Hidden while searching - the search field
            // already labels what the list below it is.
            if (!isSearchActive && songs.isNotEmpty()) {
                item {
                    TrackSectionHeader(
                        countLabel = if (songs.size == 1) "1 track" else "${songs.size} tracks",
                        manageEnabled = isReorderMode,
                        canEdit = isLocalPlaylist,
                        sortButton = if (canSortTracks && !isReorderMode && songs.size > 1) {
                            {
                                PlaylistTrackSortButton(
                                    choice = trackSort,
                                    offerRecentlyAdded = isLocalPlaylist || resolvedPlaylist.id == "LM",
                                    onChoice = { choice ->
                                        trackSort = choice
                                        swipePrefs.setPlaylistTrackSort(resolvedPlaylist.id, choice.encode())
                                        // The top of the new order is where
                                        // the eye goes; stay with the header.
                                        scope.launch { listState.animateScrollToItem(0) }
                                    },
                                    tint = playlistOnGround()
                                )
                            }
                        } else null,
                        onToggleEdit = {
                            if (isReorderMode) {
                                exitReorderMode()
                            } else {
                                isReorderMode = true
                                isSearchActive = false
                                searchQuery = ""
                            }
                        }
                    )
                }
            }

            if (isSearchActive && searchQuery.isNotBlank() && filteredSongs.isNotEmpty()) {
                item {
                    Text(
                        text = if (filteredSongs.size == 1) "1 result" else "${filteredSongs.size} results",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp)
                    )
                }
            }

            when {
                filteredSongs.isEmpty() && searchQuery.isNotBlank() -> item {
                    EmptyLibraryState(
                        icon = Icons.Rounded.SearchOff,
                        title = stringResource(R.string.search_no_results),
                        subtitle = "Nothing in this ${if (isAlbum) "album" else "playlist"} matches \"$searchQuery\""
                    )
                }

                songs.isEmpty() -> item {
                    // A fresh local playlist's empty state offers the way to
                    // fill it rather than only reporting that it is empty.
                    EmptyLibraryState(
                        icon = Icons.Rounded.MusicNote,
                        title = stringResource(if (isAlbum) R.string.lib_album_empty else R.string.lib_playlist_empty),
                        subtitle = "Songs you add to this ${if (isAlbum) "album" else "playlist"} will show up here",
                        action = if (isLocalPlaylist && onSearchSongsRequest != null) {
                            { Button(onClick = onSearchSongsRequest) { Text(stringResource(R.string.import_title)) } }
                        } else null
                    )
                }

                else -> itemsIndexed(
                    items = filteredRows,
                    key = { _, row -> row.key }
                ) { index, row ->
                    val song = row.song
                    val manageEnabled = isReorderMode && searchQuery.isBlank() && isLocalPlaylist
                    val reorderEnabled = manageEnabled
                    val isDragging = draggingKey == row.key

                    // The handle drags on touch (the discoverable path); long
                    // pressing anywhere on the row is the accelerator for the
                    // same reorder. Both feed the one drag state.
                    val handleDrag = if (reorderEnabled) {
                        Modifier.pointerInput(row.key) {
                            detectDragGestures(
                                onDragStart = { beginDrag(row) },
                                onDragEnd = { finishReorderDrag() },
                                onDragCancel = { finishReorderDrag() },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffsetY += amount.y
                                }
                            )
                        }
                    } else Modifier
                    val rowDrag = if (reorderEnabled) {
                        Modifier.pointerInput(row.key) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { beginDrag(row) },
                                onDragEnd = { finishReorderDrag() },
                                onDragCancel = { finishReorderDrag() },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffsetY += amount.y
                                }
                            )
                        }
                    } else Modifier

                    // Connected track group: rows sit flush inside one visual
                    // container - round outer corners, small seams, a divider
                    // between rows - instead of floating as separate cards.
                    // The dividers live outside the swipe container so a swipe
                    // moves only its own row, and indices are untouched because
                    // no extra lazy items are added (reorder math relies on that).
                    val isFirstTrack = index == 0
                    val isLastTrack = index == filteredRows.lastIndex
                    // Segmented list geometry (16dp outer, 4dp inner, 2dp gaps),
                    // the same tokens as every other grouped list in the app.
                    val trackTopCorner = if (isFirstTrack) 16.dp else 4.dp
                    val trackBottomCorner = if (isLastTrack) 16.dp else 4.dp
                    val trackShape = RoundedCornerShape(
                        topStart = trackTopCorner,
                        topEnd = trackTopCorner,
                        bottomStart = trackBottomCorner,
                        bottomEnd = trackBottomCorner
                    )

                    // The swipe disarms while the row is managed or dragged:
                    // both gestures start from the same finger, and a reorder
                    // that ends in an accidental removal is the worst outcome
                    // either of them can produce.
                    val swipeArmed = swipeEnabled && !manageEnabled && !isDragging
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (isDragging) Modifier else Modifier.animateItem())
                            // The group's 20dp inset and its breathing room
                            // live here, on the item, so the swipe wash behind
                            // each row shares the row's exact bounds instead
                            // of flooding past the card.
                            .padding(
                                start = 20.dp,
                                end = 20.dp,
                                top = if (isFirstTrack) 12.dp else 0.dp,
                                bottom = if (isLastTrack) 16.dp else ListItemDefaults.SegmentedGap
                            )
                    ) {
                    PlaylistTrackSwipeContainer(
                        startAction = if (swipeArmed) resolveSwipeSetting(swipeStartSetting) else null,
                        endAction = if (swipeArmed) resolveSwipeSetting(swipeEndSetting) else null,
                        onAction = { action ->
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            when (action) {
                                ThemePreferences.PLAYLIST_SWIPE_ACTION_REMOVE -> removeSong(row)
                                ThemePreferences.PLAYLIST_SWIPE_ACTION_PLAY -> onPlayQueue(filteredSongs, song)
                                ThemePreferences.PLAYLIST_SWIPE_ACTION_QUEUE -> onEnqueueSong?.invoke(song, false)
                                ThemePreferences.PLAYLIST_SWIPE_ACTION_OPTIONS -> onSongLongPress?.invoke(song)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            // The swipe wash stays inside the group's rounded
                            // corners. Skipped while dragging so it never clips
                            // the lifted row's shadow.
                            .then(if (isDragging) Modifier else Modifier.clip(trackShape))
                            .zIndex(if (isDragging) 2f else 0f)
                            .offset { IntOffset(0, if (isDragging) dragOffsetY.roundToInt() else 0) }
                            .then(rowDrag)
                    ) {
                        PlaylistTrackRow(
                            song = song,
                            manageEnabled = manageEnabled,
                            reorderEnabled = reorderEnabled,
                            isDragging = isDragging,
                            dragHandleModifier = handleDrag,
                            onClick = { onPlayQueue(filteredSongs, song) },
                            onLongClick = onSongLongPress?.let { press -> { press(song) } },
                            onRemove = { removeSong(row) },
                            topCorner = trackTopCorner,
                            bottomCorner = trackBottomCorner,
                            // No padding of its own: the inset lives on the
                            // item above so the swipe wash matches these bounds.
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    }
                }
            }
            } // showTracks
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wide = maxWidth >= PLAYLIST_WIDE_MIN_WIDTH
            if (wide) {
                // Under the transparent top bar, which the tracks scroll
                // beneath and which fades in over them as they do.
                val topClearance = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp
                val sideListState = androidx.compose.foundation.lazy.rememberLazyListState()
                val headerColumnWidth = (maxWidth * 0.4f).coerceIn(320.dp, 460.dp)
                Row(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = sideListState,
                        contentPadding = PaddingValues(top = topClearance, bottom = listBottomPadding),
                        modifier = Modifier
                            .width(headerColumnWidth)
                            .fillMaxHeight()
                    ) { pageItems(true, false) }
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = topClearance, bottom = listBottomPadding),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) { pageItems(false, true) }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = listBottomPadding),
                    modifier = Modifier.fillMaxSize()
                ) { pageItems(true, true) }
            }
        }
        }
    }
    } // MaterialTheme(artworkScheme)

    if (showEditDialog && isLocalPlaylist) {
        EditPlaylistDialog(
            initialName = resolvedPlaylist.name,
            initialDescription = resolvedPlaylist.description,
            onDismiss = { showEditDialog = false },
            onConfirm = { newName, newDescription ->
                viewModel.updateLocalPlaylist(resolvedPlaylist.id, newName, newDescription)
                showEditDialog = false
            }
        )
    }

    if (showDeleteDialog && isLocalPlaylist) {
        // Destructive confirmation runs calm: no bounce, no scale-in entrance.
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            shape = RoundedCornerShape(32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            },
            title = { Text(stringResource(R.string.delete_playlist_q)) },
            text = {
                Text(
                    "This will permanently remove \"${resolvedPlaylist.name}\" from this device.",
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteLocalPlaylist(resolvedPlaylist.id)
                        showDeleteDialog = false
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
