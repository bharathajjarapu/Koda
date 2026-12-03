package com.ivor.ivormusic.ui.home

import android.Manifest
import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarExitDirection
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivor.ivormusic.data.Song
import com.ivor.ivormusic.data.PlayerStyle
import com.ivor.ivormusic.ui.components.navBarScrub
import com.ivor.ivormusic.ui.components.navBarScrubItem
import com.ivor.ivormusic.ui.components.rememberPermissionState
import com.ivor.ivormusic.ui.components.scrollToTop
import com.ivor.ivormusic.ui.player.PlayerViewModel
import com.ivor.ivormusic.ui.player.ExpandablePlayer
import kotlinx.coroutines.launch
import com.ivor.ivormusic.ui.components.hiddenFraction
import com.ivor.ivormusic.ui.library.LibraryContent
import androidx.compose.animation.ExperimentalAnimationApi
import com.ivor.ivormusic.R
import androidx.compose.ui.res.stringResource

private val MINI_PLAYER_RESTING_GAP = 16.dp

/** The bubble's width plus its margin and a gap: what a bar beside it leaves free. */
private val MINI_BUBBLE_END_RESERVE = 92.dp

/** Scrolling down this far closes the music pill into its bubble. */
private val MINI_BUBBLE_COLLAPSE_SCROLL = 56.dp

/**
 * Scrolling back up this far opens the bubble into the pill again: about one
 * deliberate swipe. Less than this is somebody re-reading the row they just
 * passed, and the pill opening and closing under that read as a twitch.
 */
private val MINI_BUBBLE_EXPAND_SCROLL = 200.dp

/**
 * The widest the collapsed music pill grows beside a rail. Past this it stops
 * reading as a pill and starts reading as a banner, so on a tablet it centres
 * over the page instead of spanning it.
 */
private val MINI_PLAYER_MAX_WIDE_WIDTH = 560.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalAnimationApi::class)
@Composable
fun HomeScreen(
    playerViewModel: PlayerViewModel,
    viewModel: HomeViewModel = viewModel(),
    onNavigateToSettings: () -> Unit = {},
    excludedFolders: Set<String> = emptySet(),
    ambientBackground: Boolean = true,
    playerArtworkColors: Boolean = true,
    playerStyle: PlayerStyle = PlayerStyle.EDITORIAL,
    onPlayerStyleChange: (PlayerStyle) -> Unit = {},
    manualScan: Boolean = false,
    /** Use Material 3's compact bar instead of the default floating toolbar. */
    nonExpressiveNavigationBar: Boolean = false,
    floatingToolbarState: androidx.compose.material3.FloatingToolbarState =
        androidx.compose.material3.rememberFloatingToolbarState(),
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val homePreferences = remember(context) { com.ivor.ivormusic.data.ThemePreferences(context) }
    val localSongs by viewModel.songs.collectAsState()
    val currentSong by playerViewModel.currentSong.collectAsState()
    val isPlaying by playerViewModel.isPlaying.collectAsState()
    val isBuffering by playerViewModel.isBuffering.collectAsState()
    val playWhenReady by playerViewModel.playWhenReady.collectAsState()
    val progress by playerViewModel.progress.collectAsState()
    val duration by playerViewModel.duration.collectAsState()
    
    val progressFraction = if (duration > 0) progress.toFloat() / duration.toFloat() else 0f
    
    var showPlayerSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    
    val permissionState = rememberPermissionState(
        permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    )

    LaunchedEffect(Unit) {
        if (!permissionState.isGranted) permissionState.launchPermissionRequest()
    }

    LaunchedEffect(permissionState.isGranted, excludedFolders, manualScan) {
        if (permissionState.isGranted) viewModel.loadSongs(excludedFolders, manualScan)
    }

    val musicTabOrder = listOf(2, 1)
    var savedTab by androidx.compose.runtime.saveable.rememberSaveable {
        mutableIntStateOf(2)
    }
    val selectedTab = if (savedTab in musicTabOrder) savedTab else 2
    val searchState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()

    // Keep each tab's position outside the animated content, where the nav bar can reset it.
    val musicSearchScrollState = rememberLazyListState()
    val musicLibraryScrollState = rememberLazyListState()
    val currentTabScrollState = if (selectedTab == 1) musicSearchScrollState else musicLibraryScrollState

    // Material owns both the offset range and the settle/fling behavior. The
    // toolbar is bottom-centred, so its exit direction is down and the Home
    // shell only needs to forward nested scroll from whichever tab is active.
    // The user's choices for the bar: whether it hides, and when it names
    // its tabs.
    val homeNavigation by homePreferences.homeNavigation.collectAsState()
    val barHidesOnScroll = homeNavigation.barHidesOnScroll
    // A bar told to stay put is brought back if it was away, and everything
    // that follows it (the mini player, the bars floating above) with it.
    LaunchedEffect(barHidesOnScroll) {
        if (!barHidesOnScroll) {
            floatingToolbarState.offset = 0f
            floatingToolbarState.contentOffset = 0f
        }
    }
    val floatingToolbarScrollBehavior = FloatingToolbarDefaults.exitAlwaysScrollBehavior(
        exitDirection = FloatingToolbarExitDirection.Bottom,
        state = floatingToolbarState
    )

    BackHandler(enabled = selectedTab != 2) { savedTab = 2 }

    val backgroundColor = MaterialTheme.colorScheme.background
    // Artist screen state (for navigation from player)
    var viewedArtistFromPlayer by remember { mutableStateOf<String?>(null) }
    // A collaboration's artists, waiting for the listener to pick one.
    var artistChoice by remember {
        mutableStateOf<List<com.ivor.ivormusic.data.ArtistCredit>?>(null)
    }
    // Back from an artist or album opened from Search returns to Search.
    var libraryReturnTab by remember { mutableStateOf<Int?>(null) }
    fun noteLibraryReturn() {
        libraryReturnTab = selectedTab.takeIf { it != 2 }
    }

    // The album counterpart, from the player's overflow menu. A name rather
    // than a PlaylistDisplayItem, because a device album is identified by its
    // name and the Library builds the rest from the songs it already has.
    var viewedAlbumFromPlayer by remember { mutableStateOf<String?>(null) }

    val pendingArtistPage by viewModel.pendingArtistPage.collectAsState()
    LaunchedEffect(pendingArtistPage) {
        pendingArtistPage?.let { artist ->
            noteLibraryReturn()
            viewedArtistFromPlayer = artist
            savedTab = 2
            viewModel.consumeArtistPageRequest()
        }
    }

    var songOptionsTarget by remember { mutableStateOf<Song?>(null) }

    // Keep the selection shared across both tabs and end it when the page changes.
    val songSelection = remember { com.ivor.ivormusic.ui.components.SongSelection() }
    LaunchedEffect(selectedTab) { songSelection.clear() }
    LaunchedEffect(showPlayerSheet) { if (showPlayerSheet) songSelection.clear() }
    LaunchedEffect(songSelection.isActive) {
        if (songSelection.isActive) {
            floatingToolbarState.offset = 0f
            floatingToolbarState.contentOffset = 0f
        }
    }

    val musicPillVisible = currentSong != null
    // From 600dp across, navigation moves to a rail on the start edge and the
    // page starts where the rail ends. The horizontal safe-drawing inset is
    // taken here too: a phone on its side has its cutout and (with three-button
    // navigation) its system bar on the left or right, which a portrait-only
    // app never had to think about.
    val windowLayout = com.ivor.ivormusic.ui.theme.currentWindowLayout()
    val useRail = windowLayout.usesNavigationRail
    val shellLayoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val safeHorizontalInsets = com.ivor.ivormusic.ui.theme.safeHorizontalInsets().asPaddingValues()
    val safeStartInset = safeHorizontalInsets.calculateStartPadding(shellLayoutDirection)
    val safeEndInset = safeHorizontalInsets.calculateEndPadding(shellLayoutDirection)
    val contentStartInset = safeStartInset + when {
        !useRail -> 0.dp
        nonExpressiveNavigationBar -> HOME_STANDARD_RAIL_RESERVE
        else -> HOME_FLOATING_RAIL_RESERVE
    }
    val contentEndInset = safeEndInset
    // The pages themselves run past the camera cutout on the end edge: on a
    // phone on its side the notch is a small hole, and keeping the whole page
    // clear of it left an empty band down that side. A system bar there
    // (three-button navigation) is still kept clear. The start edge needs
    // nothing new, since the rail already stands between the cutout and the
    // page, and the floating chrome (rail, mini player, the shell top bar)
    // keeps the full safe area.
    val pageEndInset = WindowInsets.systemBars
        .only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal)
        .asPaddingValues()
        .calculateEndPadding(shellLayoutDirection)
    // The standard non-expressive NavigationBar is 80dp tall. The expressive
    // toolbar occupies 84dp including its bottom breathing room. Keep the same
    // clearance above either variant so overlaid controls do not jump or
    // collide when this preference changes. With a rail there is no bar at the
    // bottom at all, and the pill rests just above the system inset.
    val navigationOverlayInset = when {
        useRail -> 0.dp
        nonExpressiveNavigationBar -> 84.dp
        else -> 88.dp
    }
    val miniPlayerCollapsedSpacing = when {
        useRail -> 12.dp
        nonExpressiveNavigationBar -> 96.dp
        else -> 100.dp
    }
    // Only the floating toolbar hides on scroll; the standard NavigationBar
    // stays pinned, so there is nothing for the pill to follow there, and a
    // rail never hides.
    val miniPlayerFollowDistancePx = with(androidx.compose.ui.platform.LocalDensity.current) {
        if (nonExpressiveNavigationBar || useRail) 0f
        else (miniPlayerCollapsedSpacing - MINI_PLAYER_RESTING_GAP).toPx()
    }
    val miniPlayerFollowOffsetPx: () -> Float = {
        miniPlayerFollowDistancePx * floatingToolbarState.hiddenFraction()
    }
    // Whether the music pill is closed into its bubble. A latch with two
    // different distances rather than the toolbar's own hidden fraction: the
    // toolbar comes back on the first pixel of an upward scroll, which is
    // right for navigation and made the pill open and close on every small
    // correction. [scar October 2026] It closes after a short scroll down and
    // opens after a deliberate scroll up, or as soon as the list is back
    // where the downward scroll began - which is what opens it at the top of
    // a list, where there is no further up to scroll.
    val bubbleDensity = androidx.compose.ui.platform.LocalDensity.current
    val miniBubbleCollapsePx = with(bubbleDensity) { MINI_BUBBLE_COLLAPSE_SCROLL.toPx() }
    val miniBubbleExpandPx = with(bubbleDensity) { MINI_BUBBLE_EXPAND_SCROLL.toPx() }
    var miniBubble by remember { mutableStateOf(false) }
    // Keyed on the tab: the scroll total is shared by every tab's list, so a
    // new tab starts as a pill, measured from wherever the total stands.
    LaunchedEffect(floatingToolbarState, selectedTab) {
        miniBubble = false
        // The content offset falls as the list scrolls down and rises as it
        // scrolls up. `turn` is the furthest point of the current run.
        var turn = floatingToolbarState.contentOffset
        var downRunStart = turn
        androidx.compose.runtime.snapshotFlow { floatingToolbarState.contentOffset }.collect { offset ->
            if (!miniBubble) {
                if (offset > turn) turn = offset
                if (turn - offset >= miniBubbleCollapsePx) {
                    downRunStart = turn
                    turn = offset
                    miniBubble = true
                }
            } else {
                if (offset < turn) turn = offset
                if (offset - turn >= miniBubbleExpandPx || offset >= downRunStart) {
                    turn = offset
                    miniBubble = false
                }
            }
        }
    }
    // Only the floating toolbar feeds that scroll total; a pinned navigation
    // bar or a rail leaves the pill a pill.
    //
    // The user can also pin it either way: never a bubble, or always one.
    // Always still needs the floating toolbar, for the same reason.
    val miniShrinkContext = androidx.compose.ui.platform.LocalContext.current
    val miniShrink = remember(miniShrinkContext) {
        com.ivor.ivormusic.data.ThemePreferences(miniShrinkContext)
    }.miniPlayerCustomization.collectAsState().value.shrink
    val miniBubbleWanted = when (miniShrink) {
        com.ivor.ivormusic.data.MiniPlayerShrink.NEVER -> false
        com.ivor.ivormusic.data.MiniPlayerShrink.ALWAYS -> true
        com.ivor.ivormusic.data.MiniPlayerShrink.ON_SCROLL -> miniBubble
    }
    val miniBubbleFraction = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (miniBubbleWanted && !nonExpressiveNavigationBar && !useRail) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "miniBubbleFraction"
    )
    val bottomOverlayInset by androidx.compose.animation.core.animateDpAsState(
        targetValue = when {
            musicPillVisible -> navigationOverlayInset + 100.dp
            else -> navigationOverlayInset
        },
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "bottomOverlayInset"
    )
    // Let floating UI follow the toolbar and leave room beside the music bubble.
    val overlaysMove by rememberUpdatedState(
        !nonExpressiveNavigationBar && !useRail
    )
    val overlayNavInset by rememberUpdatedState(navigationOverlayInset)
    val overlayHasMusicPill by rememberUpdatedState(musicPillVisible)
    val overlayRestingInset = rememberUpdatedState(bottomOverlayInset)
    val bottomOverlayMotion = remember(floatingToolbarState, bubbleDensity) {
        com.ivor.ivormusic.ui.components.BottomOverlayMotion(
            bottomPx = {
                with(bubbleDensity) {
                    val resting = overlayRestingInset.value
                    if (!overlaysMove) {
                        resting.toPx()
                    } else {
                        val hidden = floatingToolbarState.hiddenFraction()
                        val bubble = miniBubbleFraction.value.coerceIn(0f, 1f)
                        val nav = overlayNavInset.toPx()
                        val base = nav + (MINI_PLAYER_RESTING_GAP.toPx() - nav) * hidden
                        // The pill rides down with the toolbar and closes the
                        // gap between them as it goes.
                        val pill = (resting.toPx() - nav) * (1f - 0.12f * hidden) * (1f - bubble)
                        base + pill
                    }
                }
            },
            endInsetPx = {
                if (!overlaysMove || !overlayHasMusicPill) 0f
                else with(bubbleDensity) {
                    MINI_BUBBLE_END_RESERVE.toPx() * miniBubbleFraction.value.coerceIn(0f, 1f)
                }
            }
        )
    }
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusBarInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // The one inset every tab list scrolls inside, top and bottom. It belongs
    // in each list's contentPadding and never on a parent modifier: padding a
    // scroll container shrinks its viewport, so content is clipped at the
    // status bar instead of passing under it, and the top of the screen reads
    // as a system title bar. The bottom already worked this way.
    val listContentPadding = PaddingValues(
        top = statusBarInset,
        bottom = bottomOverlayInset + navBarInset + 16.dp
    )

    // Use Box overlay instead of Scaffold for truly floating navbar
    androidx.compose.runtime.CompositionLocalProvider(
        com.ivor.ivormusic.ui.components.LocalBottomOverlayInset provides bottomOverlayInset,
        com.ivor.ivormusic.ui.components.LocalBottomOverlayMotion provides bottomOverlayMotion,
        com.ivor.ivormusic.ui.components.LocalSongSelection provides songSelection,
    ) {
    // Experiment: flick between the main tabs with a swipe, same contract as
    // the channel page - a fast horizontal flick moves to the next/previous
    // visible destination and the existing AnimatedContent slide carries it,
    // so there is deliberately no follow-the-finger pager here. Observe-only:
    // nothing is consumed, taps and vertical scrolling are untouched. The flick
    // gates (fast, far, horizontal) alone did not keep shelf browsing or the
    // mini player's swipes from tripping it, so a gesture any child consumed
    // is never a tab flick. Uses the nav bar's own destination order, so hidden
    // destinations are never landed on.
    val gestureHaptics = com.ivor.ivormusic.util.rememberKodaHaptics()
    val gestureDensity = LocalDensity.current
    val gestureTabIds = musicTabOrder
    val flickToTab: (towardNext: Boolean) -> Unit = { towardNext ->
        val tab = selectedTab
        val index = gestureTabIds.indexOf(tab)
        val target = if (towardNext) gestureTabIds.getOrNull(index + 1)
        else gestureTabIds.getOrNull(index - 1)
        if (target != null && target != tab) {
            gestureHaptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            savedTab = target
        }
    }
    val currentFlickToTab by rememberUpdatedState(flickToTab)
    val shelfEdgeFlick = remember(gestureDensity) {
        object : NestedScrollConnection {
            val minDistancePx = with(gestureDensity) { 72.dp.toPx() }
            val minVelocityPx = with(gestureDensity) { 600.dp.toPx() }
            // Any real movement of the shelf means the swipe was browsing it.
            val slackPx = with(gestureDensity) { 2.dp.toPx() }
            var shelfMovedX = 0f
            var leftoverX = 0f

            fun reset() {
                shelfMovedX = 0f
                leftoverX = 0f
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput) {
                    shelfMovedX += kotlin.math.abs(consumed.x)
                    leftoverX += available.x
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val edgeFlick = shelfMovedX <= slackPx &&
                    kotlin.math.abs(leftoverX) >= minDistancePx &&
                    kotlin.math.abs(available.x) >= minVelocityPx &&
                    (available.x < 0f) == (leftoverX < 0f)
                val towardNext = leftoverX < 0f
                reset()
                if (edgeFlick) currentFlickToTab(towardNext)
                return Velocity.Zero
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .then(
                if (nonExpressiveNavigationBar || useRail || !barHidesOnScroll) Modifier
                else Modifier.nestedScroll(floatingToolbarScrollBehavior)
            )
            .nestedScroll(shelfEdgeFlick)
            .pointerInput(selectedTab, gestureTabIds) {
                val minDistancePx = with(gestureDensity) { 96.dp.toPx() }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // A drag that ended without a fling never reaches
                    // onPostFling, so each gesture starts from a clean slate.
                    shelfEdgeFlick.reset()
                    var totalX = 0f
                    var totalY = 0f
                    val startTime = down.uptimeMillis
                    var endTime = startTime
                    var aborted = false
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.size > 1) {
                            aborted = true
                            break
                        }
                        // A child claimed this gesture: a shelf or carousel
                        // scrolling, the mini player's swipe-to-skip or its
                        // drag to dismiss. Their drag detectors consume every
                        // move once past touch slop (even at a list's end),
                        // and children see the Main pass before this parent,
                        // so a consumed change means the swipe was theirs.
                        if (event.changes.any { it.isConsumed }) {
                            aborted = true
                            break
                        }
                        for (change in event.changes) {
                            totalX += change.position.x - change.previousPosition.x
                            totalY += change.position.y - change.previousPosition.y
                        }
                        endTime = event.changes.firstOrNull()?.uptimeMillis ?: endTime
                        if (event.changes.all { !it.pressed }) break
                    }
                    if (aborted) return@awaitEachGesture
                    val duration = endTime - startTime
                    if (duration in 1..400 &&
                        kotlin.math.abs(totalX) >= minDistancePx &&
                        kotlin.math.abs(totalX) >= 1.5f * kotlin.math.abs(totalY)
                    ) {
                        flickToTab(totalX < 0f)
                    }
                }
            }
    ) {
        // Main content
            androidx.compose.animation.AnimatedContent(
                modifier = Modifier.padding(start = contentStartInset, end = pageEndInset),
                targetState = selectedTab,
                label = "TabTransition",
                transitionSpec = {
                    val initialRank = musicTabOrder.indexOf(initialState)
                    val targetRank = musicTabOrder.indexOf(targetState)
                    val direction = if (targetRank > initialRank) 1 else -1
                    if (direction > 0) {
                        // Moving forward (Right): New enters from Right, Old leaves to Left
                        (androidx.compose.animation.slideInHorizontally { width -> width } + 
                                androidx.compose.animation.fadeIn()) togetherWith
                                (androidx.compose.animation.slideOutHorizontally { width -> -width / 3 } + 
                                        androidx.compose.animation.fadeOut())
                    } else {
                        // Moving backward (Left): New enters from Left, Old leaves to Right
                        (androidx.compose.animation.slideInHorizontally { width -> -width / 3 } + 
                                androidx.compose.animation.fadeIn()) togetherWith
                                (androidx.compose.animation.slideOutHorizontally { width -> width } + 
                                        androidx.compose.animation.fadeOut())
                    }
                }
            ) { targetTab ->
                when (targetTab) {
                    1 -> searchState.SaveableStateProvider(1) {
                        com.ivor.ivormusic.ui.search.SearchScreen(
                            songs = localSongs,
                            onPlayQueue = { songList, song ->
                                playerViewModel.playQueue(songList, song)
                                showPlayerSheet = true
                            },
                            onShuffleQueue = { songList ->
                                playerViewModel.playQueueShuffled(songList)
                                showPlayerSheet = true
                            },
                            onSongLongPress = { song -> songOptionsTarget = song },
                            contentPadding = listContentPadding,
                            viewModel = viewModel,
                            requestInitialFocus = targetTab == selectedTab &&
                                homeNavigation.searchOpensKeyboard && !showPlayerSheet,
                            listState = musicSearchScrollState
                        )
                    }
                    2 -> {
                            LibraryContent(
                                songs = localSongs,
                                onPlayQueue = { songs: List<Song>, selectedSong: Song? ->
                                    playerViewModel.playQueue(songs, selectedSong)
                                    showPlayerSheet = true
                                },
                                onShuffleQueue = { songs: List<Song> ->
                                    playerViewModel.playQueueShuffled(songs)
                                    showPlayerSheet = true
                                },
                                contentPadding = listContentPadding,
                                viewModel = viewModel,
                                initialArtist = viewedArtistFromPlayer,
                                onInitialArtistConsumed = { viewedArtistFromPlayer = null },
                                initialReturnToCaller = libraryReturnTab != null,
                                onReturnToCaller = {
                                    // The tab slide reads as going back; the
                                    // player keeps whatever state it was in.
                                    libraryReturnTab?.let { savedTab = it }
                                    libraryReturnTab = null
                                },
                                initialAlbum = viewedAlbumFromPlayer,
                                onInitialAlbumConsumed = { viewedAlbumFromPlayer = null },
                                onNavigateToSettings = onNavigateToSettings,
                                onRequestAudioPermission = if (!permissionState.isGranted) {
                                    {
                                        if (permissionState.shouldShowRationale) {
                                            permissionState.launchPermissionRequest()
                                        } else {
                                            context.startActivity(android.content.Intent(
                                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                android.net.Uri.fromParts("package", context.packageName, null)
                                            ))
                                        }
                                    }
                                } else null,
                                onSongLongPress = { song -> songOptionsTarget = song },
                                onEnqueueSong = { song, playNext ->
                                    if (playNext) playerViewModel.playNext(song)
                                    else playerViewModel.addToQueue(song)
                                },
                                allSongsListState = musicLibraryScrollState
                            )
                    }
                }
            }

        // Both navigation variants use the same destinations and interaction
        // contract. Only their Material container and item presentation differ.
        val navBarHaptics = com.ivor.ivormusic.util.rememberKodaHaptics()
        val navTabs = listOf(
            Triple(2, stringResource(R.string.tab_library), Pair(Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic)),
            Triple(1, stringResource(R.string.tab_search), Pair(Icons.Filled.Search, Icons.Outlined.Search)),
        )
        val selectNavTab: (Int) -> Unit = { index ->
            if (selectedTab == index) {
                if (currentTabScrollState.canScrollBackward) {
                    navBarHaptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    scope.launch { currentTabScrollState.scrollToTop() }
                }
            } else {
                navBarHaptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                savedTab = index
            }
        }
        // Slide a thumb along the bar to pick a tab; the highlight follows the
        // finger and the tab opens on release. A release on the tab already
        // open does nothing - unlike a tap, it is not a scroll-to-top request.
        val navScrub = com.ivor.ivormusic.ui.components.rememberNavBarScrubState(
            tabIds = navTabs.map { it.first },
            onHoverChange = { navBarHaptics.performHapticFeedback(HapticFeedbackType.SegmentTick) },
            onCommit = { target ->
                if (target != selectedTab) {
                    navBarHaptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    savedTab = target
                }
            }
        )

        if (useRail) {
            val railTabs = navTabs.map { (index, label, icons) ->
                HomeNavTab(index, label, icons.first, icons.second)
            }
            if (nonExpressiveNavigationBar) {
                HomeStandardRail(
                    tabs = railTabs,
                    selectedTab = selectedTab,
                    scrub = navScrub,
                    onSelect = selectNavTab,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
            } else {
                HomeFloatingRail(
                    tabs = railTabs,
                    selectedTab = selectedTab,
                    scrub = navScrub,
                    onSelect = selectNavTab,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = safeStartInset + 12.dp)
                )
            }
        } else if (nonExpressiveNavigationBar) {
            NavigationBar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navBarScrub(navScrub)
            ) {
                navTabs.forEach { (index, label, icons) ->
                    val selected = (navScrub.hoveredTab ?: selectedTab) == index
                    val (filledIcon, outlinedIcon) = icons
                    NavigationBarItem(
                        modifier = Modifier
                            .weight(1f)
                            .navBarScrubItem(navScrub, index),
                        selected = selected,
                        onClick = { selectNavTab(index) },
                        icon = {
                            Icon(
                                imageVector = if (selected) filledIcon else outlinedIcon,
                                contentDescription = label
                            )
                        },
                        // The standard bar names every tab unless the
                        // user asked otherwise.
                        label = if (homeNavigation.tabLabels == com.ivor.ivormusic.data.NavTabLabels.NEVER) {
                            null
                        } else {
                            { Text(label) }
                        },
                        alwaysShowLabel =
                            homeNavigation.tabLabels != com.ivor.ivormusic.data.NavTabLabels.SELECTED
                    )
                }
            }
        } else {
            // Gives way to the selection deck in the same place, so the bar
            // reads as changing what it holds rather than being replaced.
            androidx.compose.animation.AnimatedVisibility(
                visible = !songSelection.isActive,
                enter = androidx.compose.animation.fadeIn() +
                    androidx.compose.animation.scaleIn(initialScale = 0.9f),
                exit = androidx.compose.animation.fadeOut() +
                    androidx.compose.animation.scaleOut(targetScale = 0.9f),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
            HorizontalFloatingToolbar(
                expanded = true,
                scrollBehavior = if (barHidesOnScroll) floatingToolbarScrollBehavior else null,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp)
                    .navBarScrub(navScrub),
                content = {
                    navTabs.forEach { (index, label, icons) ->
                        val selected = (navScrub.hoveredTab ?: selectedTab) == index
                        val (filledIcon, outlinedIcon) = icons

                        // fastSpatialSpec: snappy expressive motion — StiffnessLow
                        // springs took ~1s to settle and felt sluggish here.
                        val animatedPadding by androidx.compose.animation.core.animateDpAsState(
                            targetValue = if (selected) 20.dp else 12.dp,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "padding"
                        )

                        val animatedContainerColor by androidx.compose.animation.animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            animationSpec = androidx.compose.animation.core.tween(durationMillis = 200),
                            label = "containerColor"
                        )

                        val animatedContentColor by androidx.compose.animation.animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = androidx.compose.animation.core.tween(durationMillis = 200),
                            label = "contentColor"
                        )

                        Surface(
                            selected = selected,
                            onClick = { selectNavTab(index) },
                            shape = CircleShape,
                            color = animatedContainerColor,
                            contentColor = animatedContentColor,
                            modifier = Modifier
                                .height(48.dp)
                                .navBarScrubItem(navScrub, index)
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(horizontal = animatedPadding)
                                    .animateContentSize(
                                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
                                    ),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (selected) filledIcon else outlinedIcon,
                                    contentDescription = label,
                                    modifier = Modifier.size(24.dp)
                                )
                                androidx.compose.animation.AnimatedVisibility(
                                    // The floating bar names only the open
                                    // tab unless the user asked otherwise.
                                    visible = when (homeNavigation.tabLabels) {
                                        com.ivor.ivormusic.data.NavTabLabels.ALWAYS -> true
                                        com.ivor.ivormusic.data.NavTabLabels.NEVER -> false
                                        else -> selected
                                    },
                                    enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandHorizontally(
                                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
                                    ),
                                    exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkHorizontally(
                                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
                                    )
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            )
            }
        }

        // Where the bar for picked songs stands: in the floating bar's own
        // place, and above a standard bar or the mini player beside a rail,
        // which stay where they are.
        SongSelectionDeck(
            homeViewModel = viewModel,
            playerViewModel = playerViewModel,
            bottomPadding = when {
                useRail -> 96.dp
                nonExpressiveNavigationBar -> 92.dp
                else -> 20.dp
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        DisposableEffect(showPlayerSheet) {
            playerViewModel.setPlayerExpanded(showPlayerSheet)
            onDispose { playerViewModel.setPlayerExpanded(false) }
        }

        ExpandablePlayer(
            isExpanded = showPlayerSheet,
            onExpandChange = { showPlayerSheet = it },
            currentSong = currentSong,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            playWhenReady = playWhenReady,
            progress = progressFraction,
            duration = duration,
            onPlayPauseClick = { playerViewModel.togglePlayPause() },
            onNextClick = { playerViewModel.skipToNext() },
            viewModel = playerViewModel,
            ambientBackground = ambientBackground,
            artworkColors = playerArtworkColors,
            playerStyle = playerStyle,
            onPlayerStyleChange = onPlayerStyleChange,
            collapsedBottomSpacing = miniPlayerCollapsedSpacing,
            collapsedFollowOffsetPx = miniPlayerFollowOffsetPx,
            // Read in the lambda, so the bubble animating does not recompose
            // this screen.
            collapsedBubbleFraction = { miniBubbleFraction.value.coerceIn(0f, 1f) },
            collapsedStartInset = contentStartInset,
            collapsedEndInset = contentEndInset,
            collapsedMaxWidth = if (useRail) MINI_PLAYER_MAX_WIDE_WIDTH else androidx.compose.ui.unit.Dp.Unspecified,
            onArtistClick = { artistName ->
                when (val tap = com.ivor.ivormusic.ui.artist.resolveArtistTap(
                    artistName, currentSong?.artistCredits.orEmpty()
                )) {
                    is com.ivor.ivormusic.ui.artist.ArtistTap.Open -> {
                        noteLibraryReturn()
                        showPlayerSheet = false
                        viewedArtistFromPlayer = tap.name
                        savedTab = 2
                    }
                    // The player stays open under the question.
                    is com.ivor.ivormusic.ui.artist.ArtistTap.Choose -> artistChoice = tap.credits
                }
            },
            onAlbumClick = { albumName ->
                noteLibraryReturn()
                showPlayerSheet = false
                viewedAlbumFromPlayer = albumName
                savedTab = 2
            },
        )
    }
    }

    songOptionsTarget?.let { song ->
        com.ivor.ivormusic.ui.player.SongOptionsSheet(
            song = song,
            viewModel = playerViewModel,
            onDismiss = { songOptionsTarget = null },
            onArtistClick = { artist ->
                when (val tap = com.ivor.ivormusic.ui.artist.resolveArtistTap(artist, song.artistCredits)) {
                    is com.ivor.ivormusic.ui.artist.ArtistTap.Open -> {
                        noteLibraryReturn()
                        viewedArtistFromPlayer = tap.name
                        savedTab = 2
                    }
                    is com.ivor.ivormusic.ui.artist.ArtistTap.Choose -> artistChoice = tap.credits
                }
            },
            onSelect = { songSelection.start(song) }
        )
    }

    artistChoice?.let { credits ->
        com.ivor.ivormusic.ui.artist.ArtistChooserSheet(
            credits = credits,
            onChoose = { credit ->
                artistChoice = null
                noteLibraryReturn()
                showPlayerSheet = false
                viewedArtistFromPlayer = credit.name
                savedTab = 2
            },
            onDismiss = { artistChoice = null },
        )
    }
}
