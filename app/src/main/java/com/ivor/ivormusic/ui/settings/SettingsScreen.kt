package com.ivor.ivormusic.ui.settings
import androidx.compose.ui.res.stringResource
import com.ivor.ivormusic.R

import android.content.Intent
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.util.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivor.ivormusic.BuildConfig
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ivor.ivormusic.service.MusicProgressLiveUpdate
import com.ivor.ivormusic.data.FolderInfo
import com.ivor.ivormusic.data.BackupRepository
import com.ivor.ivormusic.data.AccountSwitcher
import com.ivor.ivormusic.data.UI_SCALE_DEFAULT
import kotlin.math.roundToInt
import com.ivor.ivormusic.data.ThemePreferences

import com.ivor.ivormusic.ui.components.coveredBy
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Check
import com.ivor.ivormusic.data.PlayerStyle
import com.ivor.ivormusic.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * One page of the settings screen. These are not nav routes on purpose: the
 * screen takes ~60 parameters, and threading those into a NavHost destination
 * per category would mean repeating the whole list eleven times. The Home tab
 * system solves the same problem the same way.
 */
internal enum class SettingsPage {
    HUB,
    ACCOUNT,
    APPEARANCE,
    PLAYER,
    PLAYBACK,
    CONTENT,
    VIDEO_HOME,
    SUBSCRIPTIONS,
    STORAGE,
    NOTIFICATIONS,
    LOCAL_LIBRARY,
    ADVANCED,
    DISPLAY_SIZE,
    LYRICS,
    LYRICS_APPEARANCE,
    LASTFM,
    LISTENBRAINZ,
    SPONSORBLOCK,
    APP_ICON,
    BACKUP,
    MINI_PLAYER,
    CUSTOMIZATION,
    HOME_NAVIGATION,
    GESTURES,
    VIDEO_PLAYER,
    VIDEO_FEED,
    VIDEO_SHADERS,
    STANDBY;

    // rememberSaveable can deserialize an enum written by an earlier build.
    val isRetired: Boolean
        get() = when (this) {
            CONTENT, VIDEO_HOME, SUBSCRIPTIONS, STORAGE, LASTFM, LISTENBRAINZ,
            SPONSORBLOCK, VIDEO_PLAYER, VIDEO_FEED, VIDEO_SHADERS -> true
            else -> false
        }

    /**
     * Where back goes from this page. Most pages are opened from the hub;
     * a nested one returns to the page that opened it, because what it holds
     * is usually adjusted more than once before it is right.
     */
    val parent: SettingsPage
        get() = when (this) {
            APPEARANCE, APP_ICON, DISPLAY_SIZE, PLAYER, MINI_PLAYER,
            HOME_NAVIGATION, GESTURES, STANDBY, LYRICS_APPEARANCE -> CUSTOMIZATION
            else -> HUB
        }

    /** The hub row this page lives under: itself, or the top of its chain of parents. */
    val root: SettingsPage
        get() = if (this == HUB || parent == HUB) this else parent.root
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    currentThemeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    amoledTheme: Boolean,
    onAmoledThemeToggle: (Boolean) -> Unit,
    colorPalette: String = ThemePreferences.DEFAULT_COLOR_PALETTE,
    onNavigateToColorPalette: () -> Unit = {},
    paletteStyle: com.ivor.ivormusic.ui.theme.PaletteStyle = com.ivor.ivormusic.ui.theme.PaletteStyle.TONAL_SPOT,
    appIcon: String = ThemePreferences.DEFAULT_APP_ICON,
    ambientBackground: Boolean,
    onAmbientBackgroundToggle: (Boolean) -> Unit,
    playerArtworkColors: Boolean = true,
    onPlayerArtworkColorsToggle: (Boolean) -> Unit = {},
    waveformSeekBar: Boolean,
    onWaveformSeekBarToggle: (Boolean) -> Unit,
    nonExpressiveNavigationBar: Boolean = false,
    onNonExpressiveNavigationBarToggle: (Boolean) -> Unit = {},
    playerStyle: PlayerStyle,
    onPlayerStyleChange: (PlayerStyle) -> Unit,
    saveMusicHistory: Boolean,
    onSaveMusicHistoryToggle: (Boolean) -> Unit,
    livePlaybackUpdates: Boolean,
    onLivePlaybackUpdatesToggle: (Boolean) -> Unit,
    playlistSwipeEnabled: Boolean,
    onPlaylistSwipeEnabledToggle: (Boolean) -> Unit,
    playlistSwipeStartAction: String,
    onPlaylistSwipeStartActionChange: (String) -> Unit,
    playlistSwipeEndAction: String,
    onPlaylistSwipeEndActionChange: (String) -> Unit,
    onNavigateToBackup: () -> Unit = {},
    onNavigateToReportBug: () -> Unit = {},
    onNavigateToTimeLimit: () -> Unit = {},
    excludedFolders: Set<String>,
    onAddExcludedFolder: (String) -> Unit,
    onRemoveExcludedFolder: (String) -> Unit,
    homeViewModel: com.ivor.ivormusic.ui.home.HomeViewModel,
    onBackClick: () -> Unit,
    crossfadeEnabled: Boolean,
    onCrossfadeEnabledToggle: (Boolean) -> Unit,
    crossfadeAuto: Boolean,
    onCrossfadeAutoChange: (Boolean) -> Unit,
    crossfadeDurationMs: Int,
    onCrossfadeDurationChange: (Int) -> Unit,
    hapticsLevel: String,
    onHapticsLevelChange: (String) -> Unit,
    oemFixEnabled: Boolean,
    onOemFixEnabledToggle: (Boolean) -> Unit,
    manualScanEnabled: Boolean,
    onManualScanEnabledToggle: (Boolean) -> Unit,
    uiScale: Float = UI_SCALE_DEFAULT,
    onUiScaleChange: (Float) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(),
    /** Opens the open-source licences screen, from the About dialog. */
    onNavigateToLicenses: () -> Unit = {},
    rotateWithDevice: Boolean = false,
    onRotateWithDeviceToggle: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Whether the OS currently lets Koda post promoted (Live Update)
    // notifications. Re-read on resume, because the only way to change it is to
    // leave for system settings and come back.
    val notificationHelper = remember { MusicProgressLiveUpdate(context) }
    var canPostPromoted by remember(livePlaybackUpdates) { mutableStateOf(notificationHelper.canPostLiveUpdates()) }
    val settingsActivity = context as? androidx.activity.ComponentActivity
    DisposableEffect(settingsActivity, livePlaybackUpdates) {
        val lifecycle = settingsActivity?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canPostPromoted = notificationHelper.canPostLiveUpdates()
            }
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
    // Which category page is open, and what is typed in the hub's search box.
    // Saveable because the palette and a few others are routes of
    // their own: going to one takes Settings out of composition, and plain
    // remember came back from it on the hub rather than the page that opened it.
    var savedPage by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(SettingsPage.HUB) }
    val page = savedPage.takeUnless { it.isRetired } ?: SettingsPage.HUB
    var searchQuery by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    // A result picked from the search: its page scrolls to the row and pulses it.
    val settingsJump = remember { SettingsJumpState() }

    // Backup and restore is a page like the others, so on a wide window it
    // opens beside the hub instead of taking the whole screen. Its work runs
    // in the page's own scope, and beside the hub another category is one tap
    // away - which would cancel a backup half written or a restore half
    // applied. While it is busy the page stays where it is.
    var backupBusy by remember { mutableStateOf(false) }
    val openPage: (SettingsPage) -> Unit = { target ->
        if (!backupBusy) savedPage = target
    }

    // List-detail on a window wide enough for both: the hub stays on the
    // start side and the open category fills the rest, rather than a phone's
    // one-screen-at-a-time stack stretched across a tablet. The hub is still
    // the same composable and the pages the same pages; only where they sit
    // changes. "No page open" means the first category is shown, because an
    // empty detail pane is a hole in the screen rather than a state.
    val settingsWindow = com.ivor.ivormusic.ui.theme.currentWindowLayout()
    val twoPane = settingsWindow.supportsTwoPanes
    val defaultDetailPage = SettingsPage.LOCAL_LIBRARY
    val detailPage = if (page == SettingsPage.HUB) defaultDetailPage else page
    val nestedPage = page != SettingsPage.HUB && page.parent != SettingsPage.HUB

    /**
     * Back unwinds one step at a time: an open page returns to the hub, then a
     * live query clears, and only then does Settings close. The query survives
     * opening a result on purpose, so coming back lands on the same list.
     *
     * The first of those steps is previewed while the finger is still down.
     * The manifest has opted into the modern back API for a long time, so a
     * plain `BackHandler` here was not neutral: it swallowed the gesture and
     * left the platform with nothing to draw, which is worse than never having
     * opted in.
     *
     * `peel` runs 0..2 and is deliberately one continuous value rather than a
     * preview animation plus a separate exit. 0..1 is the drag, 1..2 carries
     * the page the rest of the way off after the user commits, so releasing
     * continues the movement instead of snapping home to replay it.
     *
     * Clearing the query is not previewed. Nothing leaves the screen for that
     * step - the hub restates itself - so there is nothing to draw behind, and
     * a page-shaped animation over a list that is staying put would be a lie
     * about what is happening.
     */
    val peel = remember { Animatable(0f) }
    var isPeeling by remember { mutableStateOf(false) }
    var peelCommitted by remember { mutableStateOf(false) }
    // Whether the gesture in hand began on a page opened from another page,
    // so it is that page's parent it uncovers rather than the hub.
    var peelNested by remember { mutableStateOf(false) }
    // +1 when the finger came from the left edge, so the page leaves the way
    // the hand is already moving. Physical, so it needs no RTL adjustment.
    var peelSign by remember { mutableFloatStateOf(1f) }
    var containerWidth by remember { mutableFloatStateOf(0f) }

    // Side by side, back only unwinds what is stacked: a nested page returns to
    // its parent and a query clears. A top-level category is not "on top" of
    // anything there, so back leaves Settings as it would from the hub.
    PredictiveBackHandler(
        enabled = if (twoPane) nestedPage || searchQuery.isNotEmpty()
        else page != SettingsPage.HUB || searchQuery.isNotEmpty()
    ) { events ->
        if (twoPane) {
            try {
                events.collect { }
                if (nestedPage) savedPage = page.parent else searchQuery = ""
            } catch (cancelled: CancellationException) {
                // Nothing moved, so there is nothing to spring back.
            }
            return@PredictiveBackHandler
        }
        val hasPage = page != SettingsPage.HUB
        var dragged = false
        try {
            events.collect { event ->
                if (!hasPage) return@collect
                if (!dragged) peelNested = page.parent != SettingsPage.HUB
                dragged = true
                isPeeling = true
                peelSign = if (event.swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                peel.snapTo(event.progress.coerceIn(0f, 1f))
            }
            when {
                // Committed a real drag: finish the move it started.
                hasPage && dragged -> {
                    peelCommitted = true
                    peel.animateTo(
                        targetValue = 2f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                    savedPage = page.parent
                }
                // A button press, or three-button navigation: no gesture to
                // continue from, so the ordinary transition is still the right
                // one and the peel stays out of it entirely.
                hasPage -> savedPage = page.parent
                else -> searchQuery = ""
            }
        } catch (cancelled: CancellationException) {
            // The user changed their mind, and this is the case the feature
            // lives or dies on: a preview of leaving that does not come back
            // cleanly is worse than no preview at all.
            //
            // The spring has to be launched from the screen's own scope. This
            // coroutine is the one the system has just cancelled, so an
            // animation started here would be dead on arrival and the page
            // would stay stranded mid-peel.
            // Cleared here as well as after a swap: a second gesture can start
            // while the first is still finishing, and a commit flag left set on
            // a page that came back would make the next ordinary back vanish it
            // with no animation at all.
            peelCommitted = false
            if (dragged) {
                coroutineScope.launch {
                    peel.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                    isPeeling = false
                }
            } else {
                isPeeling = false
            }
        }
    }

    // Put the peel away once the page layer has gone, ready for the next
    // gesture.
    //
    // The flags come down before the value, and that order is the whole point:
    // `snapTo` suspends, so clearing `isPeeling` after it leaves a frame where
    // the peel reads 0 while the hub is still wearing its peel layer, and the
    // hub jumps to 0.94 scale for exactly one frame. With the flag cleared
    // first there is no layer left for the value to feed.
    // A window that became two panes mid-peel (a foldable opening) must not
    // carry a committed peel into the next single-pane transition.
    LaunchedEffect(twoPane) {
        if (twoPane && (peelCommitted || isPeeling)) {
            peelCommitted = false
            isPeeling = false
            peel.snapTo(0f)
        }
    }

    // Any landing, not only the hub: a page under Customization goes back to
    // Customization, and a peel left committed there would hold that page in
    // the shrunken layer the gesture drew.
    LaunchedEffect(page) {
        if (peelCommitted) {
            peelCommitted = false
            isPeeling = false
            peel.snapTo(0f)
        }
    }

    // Dialog state for About
    var showAboutDialog by remember { mutableStateOf(false) }

    // The one dialog behind every hold-to-explain gesture. Rows hand their
    // request up through LocalSettingsInfoSink because a dialog owned by a
    // page dies with the page transition.
    var settingsInfo by remember { mutableStateOf<SettingsInfoData?>(null) }

    // Dialog state for Folder Exclusion
    var showFolderExclusionDialog by remember { mutableStateOf(false) }
    var showAutoHelpDialog by remember { mutableStateOf(false) }
    var availableFolders by remember { mutableStateOf<List<FolderInfo>>(emptyList()) }
    var isFoldersLoading by remember { mutableStateOf(false) }

    val openFolderExclusion: () -> Unit = {
        // Load available folders when opening dialog
        isFoldersLoading = true
        coroutineScope.launch {
            availableFolders = homeViewModel.getAvailableFolders()
            isFoldersLoading = false
        }
        showFolderExclusionDialog = true
    }

    // Not remembered: the closures capture callbacks that arrive as parameters,
    // and ~38 small objects per recomposition is cheaper than a stale index.
    val searchEntries = buildSettingsSearchIndex(
        onOpenPage = openPage,
        onShowAbout = { showAboutDialog = true },
        onOpenFolderExclusion = openFolderExclusion,
        onNavigateToColorPalette = onNavigateToColorPalette,
        onNavigateToBackup = { openPage(SettingsPage.BACKUP) },
        onNavigateToReportBug = onNavigateToReportBug,
        onNavigateToTimeLimit = onNavigateToTimeLimit,
        supportsLiveUpdates = ThemePreferences.SUPPORTS_LIVE_UPDATES
    )

    val pageContent: @Composable (SettingsPage) -> Unit = { currentPage ->
        when (currentPage) {
        SettingsPage.CUSTOMIZATION -> CustomizationSettingsPage(
            currentThemeMode = currentThemeMode,
            colorPalette = colorPalette,
            appIcon = appIcon,
            uiScale = uiScale,
            playerStyle = playerStyle,
            nonExpressiveNavigationBar = nonExpressiveNavigationBar,
            hapticsLevel = hapticsLevel,
            onOpenPage = openPage,
            onBack = { savedPage = SettingsPage.HUB }
        )

        SettingsPage.APPEARANCE -> AppearanceSettingsPage(
            paletteStyle = paletteStyle,
            currentThemeMode = currentThemeMode,
            onThemeModeChange = onThemeModeChange,
            colorPalette = colorPalette,
            onNavigateToColorPalette = onNavigateToColorPalette,
            amoledTheme = amoledTheme,
            onAmoledThemeToggle = onAmoledThemeToggle,
            onBack = { savedPage = SettingsPage.CUSTOMIZATION }
        )

        SettingsPage.HOME_NAVIGATION -> HomeNavigationSettingsPage(
            nonExpressiveNavigationBar = nonExpressiveNavigationBar,
            onNonExpressiveNavigationBarToggle =
                onNonExpressiveNavigationBarToggle,
            rotateWithDevice = rotateWithDevice,
            onRotateWithDeviceToggle = onRotateWithDeviceToggle,
            onBack = { savedPage = SettingsPage.CUSTOMIZATION }
        )

        SettingsPage.GESTURES -> GesturesSettingsPage(
            hapticsLevel = hapticsLevel,
            onHapticsLevelChange = onHapticsLevelChange,
            playlistSwipeEnabled = playlistSwipeEnabled,
            onPlaylistSwipeEnabledToggle = onPlaylistSwipeEnabledToggle,
            playlistSwipeStartAction = playlistSwipeStartAction,
            onPlaylistSwipeStartActionChange = onPlaylistSwipeStartActionChange,
            playlistSwipeEndAction = playlistSwipeEndAction,
            onPlaylistSwipeEndActionChange = onPlaylistSwipeEndActionChange,
            onBack = { savedPage = SettingsPage.CUSTOMIZATION }
        )

        SettingsPage.LYRICS_APPEARANCE -> LyricsAppearancePage(
            onBack = { savedPage = SettingsPage.LYRICS_APPEARANCE.parent }
        )

        SettingsPage.LYRICS -> LyricsSettingsPage(
            onOpenAppearance = { savedPage = SettingsPage.LYRICS_APPEARANCE },
            onBack = { savedPage = SettingsPage.HUB }
        )
        // Back lands on Customization rather than the hub: this page is
        // opened from there, and the scale is usually adjusted more
        // than once before it is right.
        SettingsPage.DISPLAY_SIZE -> DisplaySizeSettingsPage(
            uiScale = uiScale,
            onUiScaleChange = onUiScaleChange,
            onBack = { savedPage = SettingsPage.CUSTOMIZATION }
        )

        SettingsPage.APP_ICON -> AppIconSettingsPage(
            onBack = { savedPage = SettingsPage.CUSTOMIZATION }
        )

        SettingsPage.PLAYER -> PlayerSettingsPage(
            playerStyle = playerStyle,
            onPlayerStyleChange = onPlayerStyleChange,
            playerArtworkColors = playerArtworkColors,
            onPlayerArtworkColorsToggle = onPlayerArtworkColorsToggle,
            waveformSeekBar = waveformSeekBar,
            onWaveformSeekBarToggle = onWaveformSeekBarToggle,
            ambientBackground = ambientBackground,
            onAmbientBackgroundToggle = onAmbientBackgroundToggle,
            onBack = { savedPage = SettingsPage.CUSTOMIZATION }
        )

        SettingsPage.STANDBY -> StandbySettingsPage(
            onBack = { savedPage = SettingsPage.STANDBY.parent }
        )

        SettingsPage.MINI_PLAYER -> MiniPlayerSettingsPage(
            onBack = { savedPage = SettingsPage.MINI_PLAYER.parent }
        )

        SettingsPage.PLAYBACK -> PlaybackSettingsPage(
            crossfadeEnabled = crossfadeEnabled,
            onCrossfadeEnabledToggle = onCrossfadeEnabledToggle,
            crossfadeAuto = crossfadeAuto,
            onCrossfadeAutoChange = onCrossfadeAutoChange,
            crossfadeDurationMs = crossfadeDurationMs,
            onCrossfadeDurationChange = onCrossfadeDurationChange,
            saveMusicHistory = saveMusicHistory,
            onSaveMusicHistoryToggle = onSaveMusicHistoryToggle,
            onBack = { savedPage = SettingsPage.HUB }
        )

        SettingsPage.NOTIFICATIONS -> NotificationsSettingsPage(
            livePlaybackUpdates = livePlaybackUpdates,
            onLivePlaybackUpdatesToggle = onLivePlaybackUpdatesToggle,
            canPostPromoted = canPostPromoted,
            onOpenSystemSettings = {
                val intent = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                runCatching { context.startActivity(intent) }
            },
            onBack = { savedPage = SettingsPage.HUB }
        )

        SettingsPage.LOCAL_LIBRARY -> LocalLibrarySettingsPage(
            excludedFolderCount = excludedFolders.size,
            onOpenFolderExclusion = openFolderExclusion,
            onBack = { savedPage = SettingsPage.HUB }
        )

            SettingsPage.ADVANCED -> AdvancedSettingsPage(
                manualScanEnabled = manualScanEnabled,
                onManualScanEnabledToggle = onManualScanEnabledToggle,
                onReportBug = onNavigateToReportBug,
                onOpenTimeLimit = onNavigateToTimeLimit,
                onOpenAutoHelp = { showAutoHelpDialog = true },
                onBack = { savedPage = SettingsPage.HUB }
            )

            SettingsPage.ACCOUNT -> LocalProfilesSettingsPage(onBack = { savedPage = SettingsPage.HUB })

            SettingsPage.BACKUP -> {
                // Leaving composition mid-work must not leave the hub locked.
                DisposableEffect(Unit) { onDispose { backupBusy = false } }
                BackupScreen(
                    onBack = { savedPage = SettingsPage.HUB },
                    contentPadding = PaddingValues(bottom = SettingsMiniPlayerClearance),
                    onBusyChange = { backupBusy = it }
                )
            }

            // Keep measuring this layer while the hub is open underneath.
            else -> Spacer(Modifier.fillMaxSize())
        }
    }

    val hubContent: @Composable (selectedPage: SettingsPage?) -> Unit = { selectedPage ->
        SettingsHub(
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            searchEntries = searchEntries,
            currentThemeMode = currentThemeMode,
            colorPalette = colorPalette,
            uiScale = uiScale,
            playerStyle = playerStyle,
            livePlaybackUpdates = livePlaybackUpdates,
            canPostPromoted = canPostPromoted,
            excludedFolderCount = excludedFolders.size,
            onOpenPage = openPage,
            onNavigateToBackup = { openPage(SettingsPage.BACKUP) },
            onShowAbout = { showAboutDialog = true },
            onBackClick = onBackClick,
            selectedPage = selectedPage
        )
    }

    CompositionLocalProvider(
        LocalSettingsInfoSink provides { settingsInfo = it },
        LocalSettingsJump provides settingsJump
    ) {
    if (twoPane) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(contentPadding)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                )
        ) {
            Box(
                modifier = Modifier
                    .width((settingsWindow.width * 0.38f).coerceIn(320.dp, 420.dp))
                    .fillMaxHeight()
                    // Its rows also lead out of Settings altogether, which
                    // would end a backup or restore in progress the same way.
                    .coveredBy(backupBusy)
            ) {
                hubContent(detailPage)
            }
            // The page sits on a raised pane of the same palette, so the two
            // read as list and detail rather than two screens pushed together.
            // Consuming the status-bar inset here keeps each page's own top
            // bar from padding for it a second time inside the pane.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 8.dp, end = 12.dp, bottom = 12.dp)
                    .clip(RoundedCornerShape(28.dp))
            ) {
                MaterialTheme(
                    colorScheme = MaterialTheme.colorScheme.copy(
                        background = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    CompositionLocalProvider(LocalSettingsDetailShowsBack provides nestedPage) {
                        AnimatedContent(
                            targetState = detailPage,
                            transitionSpec = {
                                (fadeIn(tween(220)) + slideInVertically(
                                    spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { it / 24 }) togetherWith fadeOut(tween(120))
                            },
                            label = "settingsDetailPane"
                        ) { shown ->
                            pageContent(shown)
                        }
                    }
                }
            }
        }
    } else
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(contentPadding)
            .onSizeChanged { containerWidth = it.width.toFloat() }
    ) {
        val dragFraction = peel.value.coerceIn(0f, 1f)
        val leavingFraction = (peel.value - 1f).coerceIn(0f, 1f)

        // The hub is composed underneath whatever page is open, rather than
        // being one branch of the AnimatedContent below. That is what makes a
        // preview possible at all - a page cannot peel away to reveal
        // something that is not composed - and it settles a smaller annoyance
        // on the way past: the hub's scroll position used to be discarded
        // every time a page was opened, because the hub left composition.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isPeeling) {
                        Modifier.graphicsLayer {
                            // Comes forward as the page leaves, so the two read
                            // as one stack rather than two slides.
                            val scale = lerp(0.94f, 1f, dragFraction)
                            scaleX = scale
                            scaleY = scale
                            translationX =
                                -peelSign * containerWidth * 0.08f * (1f - dragFraction)
                            // Two layers down while a nested page peels: the
                            // page above shrinks a little as it comes forward,
                            // and the hub would show round its edges.
                            alpha = if (peelNested) 0f else 1f
                        }
                    } else {
                        Modifier
                    }
                )
                // A composed hub behind a page is one whose rows are still
                // tappable through it and still read out by TalkBack.
                .coveredBy(page != SettingsPage.HUB)
        ) {
            hubContent(null)

        }

        // The layer a back gesture is carrying away.
        val leavingLayer = Modifier.graphicsLayer {
            val scale = lerp(1f, 0.90f, dragFraction)
            scaleX = scale
            scaleY = scale
            translationX = peelSign * containerWidth *
                (0.10f * dragFraction + 0.95f * leavingFraction)
            alpha = 1f - leavingFraction
            // Lifts off what is under it as a card rather than a slab.
            // Driven by a value the system clamps to 0..1, so it cannot
            // undershoot into a negative corner.
            shape = RoundedCornerShape(lerp(0f, 28f, dragFraction).dp)
            clip = true
        }
        // The page under it, coming forward the way the hub does.
        val revealedLayer = Modifier.graphicsLayer {
            val scale = lerp(0.94f, 1f, dragFraction)
            scaleX = scale
            scaleY = scale
            translationX = -peelSign * containerWidth * 0.08f * (1f - dragFraction)
        }

        // Pages stack the way back unwinds them [scar November 2026]: the hub,
        // then a page opened from it, then a page opened from that one (what
        // Customization and Content lead to). A page with a parent used to
        // share one layer with it, and three things went wrong at once. Back
        // from it replayed the "going deeper" slide, because the only question
        // asked was whether the target was the hub. A back gesture peeled it
        // away to show the hub, then put Customization there when the finger
        // lifted. And Customization was composed afresh on every return, at
        // the top of its list instead of on the row just adjusted. Kept
        // composed underneath, the parent is what the gesture reveals, it
        // never moves, and its scroll position is simply still there.
        val pageLayer: @Composable (SettingsPage, String) -> Unit = { shown, label ->
            AnimatedContent(
                targetState = shown,
                transitionSpec = {
                    val slide = spring<IntOffset>(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                    val content = when {
                        // The finger already performed this exit. Animating it
                        // again would snap the page back to full size to replay
                        // the move it just made.
                        peelCommitted -> EnterTransition.None togetherWith ExitTransition.None
                        // Going deeper slides in from the trailing edge; coming
                        // back reverses it, so the hierarchy stays legible.
                        targetState != SettingsPage.HUB ->
                            (slideInHorizontally(slide) { it / 5 } + fadeIn(tween(200))) togetherWith
                                (fadeOut(tween(130)) + slideOutHorizontally(slide) { -it / 12 })
                        // Returning by button. The page now carries the whole
                        // movement, where it used to share it with a hub that
                        // slid in from the leading edge - the hub is underneath
                        // and staying put, so a token 1/12 nudge would read as
                        // the page dissolving rather than leaving.
                        else -> fadeIn(tween(200)) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally(slide) { it / 3 })
                    }
                    // No size animation, and no clipping to one. The hub state
                    // of this layer is empty, so the default SizeTransform
                    // animates the container between nothing and full screen
                    // and clips the page to it on the way - which is a page
                    // unfolding out of a growing rectangle rather than sliding
                    // in, and a clipped snap on the way out.
                    content using SizeTransform(clip = false) { _, _ -> snap() }
                },
                label = label
            ) { currentPage ->
                pageContent(currentPage)
            }
        }

        // A page opened from the hub: on top of it, and under any page it
        // opened in turn. Which part a gesture gives it is decided by where
        // the gesture began (peelNested), not by the page now showing - the
        // page changes when the finger lifts, a frame before the peel is put
        // away, and a layer that switched parts in that frame would draw its
        // new page with the departed one's transparency.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    when {
                        !isPeeling -> Modifier
                        peelNested -> revealedLayer
                        else -> leavingLayer
                    }
                )
                .coveredBy(nestedPage)
        ) {
            pageLayer(if (nestedPage) page.parent else page, "settingsPage")
        }

        // A page opened from another page, riding on top of that one.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isPeeling && peelNested) leavingLayer else Modifier)
        ) {
            pageLayer(if (nestedPage) page else SettingsPage.HUB, "settingsNestedPage")
        }
    }
    }

    // Hold-to-explain host, one for every row on every page.
    settingsInfo?.let { info ->
        SettingsInfoDialog(info = info, onDismiss = { settingsInfo = null })
    }

    // About Dialog with expressive styling
    if (showAboutDialog) {
        ExpressiveAboutDialog(
            onDismiss = { showAboutDialog = false },
            onNavigateToLicenses = onNavigateToLicenses
        )
    }

    // Folder Exclusion Dialog
    if (showFolderExclusionDialog) {
        FolderExclusionDialog(
            availableFolders = availableFolders,
            excludedFolders = excludedFolders,
            isLoading = isFoldersLoading,
            onAddExcludedFolder = onAddExcludedFolder,
            onRemoveExcludedFolder = onRemoveExcludedFolder,
            onDismiss = { showFolderExclusionDialog = false }
        )
    }

    // Android Auto help dialog
    if (showAutoHelpDialog) {
        AndroidAutoHelpDialog(
            onDismiss = { showAutoHelpDialog = false }
        )
    }
}

/**
 * The category list. Every row carries the live value of what is inside it, so
 * the common "what is this set to?" question is answered without opening
 * anything.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsHub(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchEntries: List<SettingsSearchEntry>,
    currentThemeMode: ThemeMode,
    colorPalette: String,
    uiScale: Float,
    playerStyle: PlayerStyle,
    livePlaybackUpdates: Boolean,
    canPostPromoted: Boolean,
    excludedFolderCount: Int,
    onOpenPage: (SettingsPage) -> Unit,
    onNavigateToBackup: () -> Unit,
    onShowAbout: () -> Unit,
    onBackClick: () -> Unit,
    /** The category shown beside the hub in two-pane mode; null on a phone. */
    selectedPage: SettingsPage? = null
) {
    // Animation states for staggered entry
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(100)
        isVisible = true
    }

    // Opening a result should put the keyboard away before the page slides in.
    val focusManager = LocalFocusManager.current

    val themeLabel = when (currentThemeMode) {
        ThemeMode.SYSTEM -> "System"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }
    val paletteName = if (colorPalette == ThemePreferences.DEFAULT_COLOR_PALETTE) {
        "Dynamic"
    } else {
        com.ivor.ivormusic.ui.theme.findPalette(colorPalette)?.name ?: "Dynamic"
    }
    val playerStyleLabel = com.ivor.ivormusic.ui.player.playerStyleInfo(playerStyle).label

    val notificationsValue = when {
        !canPostPromoted && livePlaybackUpdates -> "Blocked by system"
        livePlaybackUpdates -> "On"
        else -> "Off"
    }

    // Read on entry rather than held in a flow: Navigation Compose disposes
    // this destination while the backup screen is on top, so returning from
    // one re-runs this and the row is current without any plumbing.
    val backupContext = LocalContext.current
    val backupValue = remember { lastBackupLine(BackupRepository.lastBackupAt(backupContext)) }
    val switcher = remember(backupContext) { AccountSwitcher(backupContext) }
    val profiles by switcher.profiles.collectAsState()
    val activeProfileId by switcher.activeProfileId.collectAsState()
    val activeProfileName = profiles.firstOrNull { it.id == activeProfileId }?.name.orEmpty()

    val localLibraryValue = when {
        excludedFolderCount > 0 -> "On, $excludedFolderCount folder${if (excludedFolderCount == 1) "" else "s"} excluded"
        else -> "On"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                AnimatedVisibility(
                    visible = isVisible,
                    enter = fadeIn(tween(400)) + slideInVertically(
                        initialOffsetY = { -it / 2 },
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBackClick,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = SettingsMiniPlayerClearance
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                SettingsSearchField(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange
                )
            }

            // Teaches the hold-to-explain gesture once, where every row that
            // supports it lives. Quiet on purpose: a tip, not a banner.
            if (searchQuery.isBlank()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.settings_hold_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            val results = searchSettings(searchQuery, searchEntries)

            if (searchQuery.isNotBlank()) {
                if (results.isEmpty()) {
                    item { SettingsSearchEmptyState(query = searchQuery) }
                } else {
                    item {
                        val settingsJump = LocalSettingsJump.current
                        SettingsCard {
                            results.forEachIndexed { index, entry ->
                                if (index > 0) SettingsDivider()
                                SettingsSearchResultRow(
                                    entry = entry,
                                    onClick = {
                                        focusManager.clearFocus()
                                        settingsJump?.request(entry.title)
                                        entry.action()
                                    }
                                )
                            }
                        }
                    }
                }
            } else {

            item {
                SettingsSection(title = stringResource(R.string.settings_section_look_and_feel)) {
                    SettingsCard {
                        // One way in to everything about how Koda looks
                        // and behaves. The page behind it is categorised
                        // by surface; this row names the two choices most
                        // people make there.
                        SettingsHubRow(
                            icon = Icons.Rounded.Palette,
                            title = stringResource(R.string.settings_customization),
                            value = buildString {
                                append(themeLabel)
                                append(", ")
                                append(paletteName)
                                append(" \u00B7 ")
                                append(playerStyleLabel)
                                // Only when it is doing something: a "100%"
                                // on every install is noise, not a live value.
                                if (uiScale != UI_SCALE_DEFAULT) {
                                    append(", ${(uiScale * 100).roundToInt()}%")
                                }
                            },
                            onClick = { onOpenPage(SettingsPage.CUSTOMIZATION) },
                            selected = selectedPage?.root == SettingsPage.CUSTOMIZATION,
                            tint = MaterialTheme.colorScheme.tertiary,
                            iconShape = MaterialShapes.Cookie9Sided.toShape(),
                            explanation = stringResource(R.string.si_hub_customization)
                        )
                    }
                }
            }

            item {
                SettingsSection(title = stringResource(R.string.sp_playback)) {
                    SettingsCard {
                        SettingsHubRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = stringResource(R.string.sp_playback),
                            value = stringResource(R.string.sp_song_transitions),
                            onClick = { onOpenPage(SettingsPage.PLAYBACK) },
                            selected = selectedPage == SettingsPage.PLAYBACK,
                            tint = MaterialTheme.colorScheme.secondary,
                            iconShape = MaterialShapes.SoftBurst.toShape(),
                        )
                        SettingsDivider()
                        SettingsHubRow(
                            icon = Icons.Rounded.MusicNote,
                            title = stringResource(R.string.lyrics_settings_title),
                            value = stringResource(R.string.lyrics_local_only),
                            onClick = { onOpenPage(SettingsPage.LYRICS) },
                            selected = selectedPage == SettingsPage.LYRICS,
                            tint = MaterialTheme.colorScheme.tertiary,
                            iconShape = MaterialShapes.Cookie6Sided.toShape(),
                        )
                    }
                }
            }

            item {
                SettingsSection(title = stringResource(R.string.settings_section_system)) {
                    SettingsCard {
                        if (ThemePreferences.SUPPORTS_LIVE_UPDATES) {
                            SettingsHubRow(
                                icon = Icons.Rounded.Bolt,
                                title = stringResource(R.string.settings_notifications),
                                value = notificationsValue,
                                onClick = { onOpenPage(SettingsPage.NOTIFICATIONS) },
                                selected = selectedPage == SettingsPage.NOTIFICATIONS,
                                tint = if (!canPostPromoted && livePlaybackUpdates) {
                                    SettingsRowDefaults.destructiveTint
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                iconShape = MaterialShapes.Bun.toShape(),
                                explanation = stringResource(R.string.si_live_playback)
                            )
                            SettingsDivider()
                        }
                        SettingsHubRow(
                            icon = Icons.Rounded.MusicNote,
                            title = stringResource(R.string.settings_local_library),
                            value = localLibraryValue,
                            onClick = { onOpenPage(SettingsPage.LOCAL_LIBRARY) },
                            selected = selectedPage == SettingsPage.LOCAL_LIBRARY,
                            iconShape = MaterialShapes.Pentagon.toShape(),
                        )
                        SettingsDivider()
                        SettingsHubRow(
                            icon = Icons.Rounded.ManageAccounts,
                            title = stringResource(R.string.profiles_title),
                            value = activeProfileName,
                            onClick = { onOpenPage(SettingsPage.ACCOUNT) },
                            selected = selectedPage == SettingsPage.ACCOUNT,
                        )
                        SettingsDivider()
                        SettingsHubRow(
                            icon = Icons.Rounded.SettingsBackupRestore,
                            title = stringResource(R.string.settings_backup_and_restore),
                            value = backupValue,
                            onClick = onNavigateToBackup,
                            selected = selectedPage == SettingsPage.BACKUP,
                            iconShape = MaterialShapes.Clover8Leaf.toShape(),
                            explanation = stringResource(R.string.si_hub_backup)
                        )
                        SettingsDivider()
                        SettingsHubRow(
                            icon = Icons.Rounded.Security,
                            title = stringResource(R.string.settings_advanced),
                            value = if (isXiaomiDevice()) {
                                stringResource(R.string.settings_advanced_value_xiaomi)
                            } else {
                                stringResource(R.string.settings_advanced_value_other)
                            },
                            onClick = { onOpenPage(SettingsPage.ADVANCED) },
                            selected = selectedPage == SettingsPage.ADVANCED,
                            tint = if (isXiaomiDevice()) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            iconShape = MaterialShapes.Cookie12Sided.toShape(),
                            explanation = stringResource(R.string.si_hub_advanced)
                        )
                    }
                }
            }

            item {
                SettingsSection(title = stringResource(R.string.settings_section_about)) {
                    SettingsCard {
                        SettingsRow(
                            icon = Icons.Rounded.Info,
                            title = stringResource(R.string.local_app_name),
                            subtitle = stringResource(R.string.settings_version_subtitle, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                            onClick = onShowAbout,
                            showChevron = true
                        )
                    }
                }
            }

            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExpressiveThemeSelectGroup(
    currentMode: ThemeMode,
    onModeSelected: (ThemeMode) -> Unit,
    textColor: Color,
    accentColor: Color
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.sp_theme),
            color = textColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
        ) {
            val options = ThemeMode.values()
            
            options.forEachIndexed { index, mode ->
                // Determine shape based on position
                val shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
                
                ToggleButton(
                    checked = currentMode == mode,
                    onCheckedChange = { onModeSelected(mode) },
                    modifier = Modifier.weight(1f),
                    shapes = shapes,
                    colors = ToggleButtonDefaults.colors(
                        containerColor = accentColor.copy(alpha = 0.1f),
                        checkedContainerColor = accentColor,
                        contentColor = textColor,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    // Content
                    Text(
                        text = when(mode) {
                            ThemeMode.SYSTEM -> "System"
                            ThemeMode.LIGHT -> "Light"
                            ThemeMode.DARK -> "Dark"
                        },
                        fontSize = 14.sp,
                        fontWeight = if (currentMode == mode) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

/** One option of a single-choice picker, with the selected one filled and ticked. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SegmentedChoiceRow(
    selected: Boolean,
    onClick: () -> Unit,
    index: Int,
    count: Int,
    label: String,
    description: String? = null
) {
    SegmentedListItem(
        selected = selected,
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = com.ivor.ivormusic.ui.components.segmentedColorsOver(MaterialTheme.colorScheme.surfaceContainerHigh),
        supportingContent = description?.let { { Text(it) } },
        trailingContent = if (selected) {
            { Icon(Icons.Rounded.Check, contentDescription = null) }
        } else null
    ) {
        Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveAboutDialog(
    onDismiss: () -> Unit,
    onNavigateToLicenses: () -> Unit
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(36.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, top = 16.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.about_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(20.dp, 12.dp, 20.dp, 24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(112.dp)
                                    .clip(MaterialShapes.SoftBurst.toShape())
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                // A saved style has no drawable behind it -
                                // it is colours, not a resource - so the one
                                // place Koda draws its own mark at size gets
                                // the live renderer when one is active, and
                                // the preset's artwork otherwise. Without this
                                // a style someone saved would change nothing
                                // they could ever see.
                                val themePrefs = remember { ThemePreferences(context) }
                                val styleStore = remember {
                                    com.ivor.ivormusic.data.AppIconStyleStore(context)
                                }
                                val currentAppIconId by themePrefs.appIcon.collectAsState()
                                val activeStyleId by styleStore.activeStyleId.collectAsState()
                                val savedStyles by styleStore.styles.collectAsState()
                                val currentAppIcon = remember(currentAppIconId) {
                                    AppIcon.fromId(currentAppIconId)
                                }
                                val activeStyle = remember(activeStyleId, savedStyles) {
                                    savedStyles.firstOrNull { it.id == activeStyleId }
                                }
                                if (activeStyle != null) {
                                    KodaAppIcon(
                                        style = activeStyle.toIconStyle(),
                                        shape = androidx.compose.foundation.shape
                                            .RoundedCornerShape(20.dp),
                                        animateColors = false,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    androidx.compose.foundation.Image(
                                        painter = painterResource(
                                            currentAppIcon.previewForegroundRes
                                        ),
                                        contentDescription = stringResource(R.string.local_app_name),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.local_app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Surface(
                                shape = RoundedCornerShape(100),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(top = 12.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.settings_version_subtitle,
                                        BuildConfig.VERSION_NAME,
                                        BuildConfig.VERSION_CODE,
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }

                    item {
                        SettingsSection(title = stringResource(R.string.about_build_details)) {
                            SettingsCard {
                                AboutDetailRow(stringResource(R.string.about_version), BuildConfig.VERSION_NAME)
                                SettingsDivider()
                                AboutDetailRow(stringResource(R.string.about_build), BuildConfig.VERSION_CODE.toString())
                                SettingsDivider()
                                AboutDetailRow(
                                    stringResource(R.string.about_build_type),
                                    if (BuildConfig.DEBUG) stringResource(R.string.about_debug)
                                    else stringResource(R.string.about_release),
                                )
                                SettingsDivider()
                                AboutDetailRow(stringResource(R.string.about_package), BuildConfig.APPLICATION_ID)
                                SettingsDivider()
                                AboutDetailRow(
                                    stringResource(R.string.about_device),
                                    "Android ${android.os.Build.VERSION.RELEASE} · API ${android.os.Build.VERSION.SDK_INT}",
                                )
                            }
                        }
                    }

                    item {
                        SettingsSection(title = stringResource(R.string.about_project)) {
                            SettingsCard {
                                SettingsRow(
                                    icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                                    title = stringResource(R.string.about_licenses),
                                    subtitle = stringResource(R.string.about_licenses_subtitle),
                                    onClick = {
                                        onDismiss()
                                        onNavigateToLicenses()
                                    },
                                    showChevron = true,
                                )
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = null)
                                Text(
                                    text = stringResource(R.string.about_open_source_note),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutDetailRow(
    label: String,
    value: String,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (maxWidth < 300.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.4f),
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.6f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AndroidAutoHelpDialog(
    onDismiss: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    var dialogVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        dialogVisible = true
    }

    AnimatedVisibility(
        visible = dialogVisible,
        enter = scaleIn(
            initialScale = 0.8f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
        ) + fadeIn(tween(200)),
        exit = scaleOut(targetScale = 0.8f) + fadeOut(tween(150))
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = backgroundColor,
            shape = RoundedCornerShape(32.dp),
            icon = {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(primaryColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsCar,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(32.dp)
                    )
                }
            },
            title = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.sp_android_auto),
                        color = textColor,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.auto_help_subtitle),
                        color = secondaryTextColor,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.auto_help_intro),
                        color = textColor,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val steps = listOf(
                        stringResource(R.string.auto_help_step1),
                        stringResource(R.string.auto_help_step2),
                        stringResource(R.string.auto_help_step3),
                        stringResource(R.string.auto_help_step4)
                    )
                    steps.forEachIndexed { index, step ->
                        Row(verticalAlignment = Alignment.Top) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = primaryColor.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = primaryColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = step,
                                color = secondaryTextColor,
                                fontSize = 13.sp
                            )
                        }
                        if (index < steps.lastIndex) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.auto_help_note),
                        color = secondaryTextColor,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_got_it),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }
}

@Composable
private fun FolderExclusionDialog(
    availableFolders: List<FolderInfo>,
    excludedFolders: Set<String>,
    isLoading: Boolean,
    onAddExcludedFolder: (String) -> Unit,
    onRemoveExcludedFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val textColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    
    // Dialog entry animation
    var dialogVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        dialogVisible = true
    }
    
    AnimatedVisibility(
        visible = dialogVisible,
        enter = scaleIn(
            initialScale = 0.8f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
        ) + fadeIn(tween(200)),
        exit = scaleOut(targetScale = 0.8f) + fadeOut(tween(150))
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = backgroundColor,
            shape = RoundedCornerShape(32.dp),
            icon = {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(primaryColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOff,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(32.dp)
                    )
                }
            },
            title = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.sp_excluded_folders),
                        color = textColor,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.sp_excluded_folders_sub),
                        color = secondaryTextColor,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            },
            text = {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    when {
                        isLoading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(40.dp),
                                        color = primaryColor,
                                        strokeWidth = 3.dp
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = stringResource(R.string.sp_scanning_folders),
                                        color = secondaryTextColor,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                        availableFolders.isEmpty() -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = secondaryTextColor.copy(alpha = 0.5f),
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = stringResource(R.string.sp_no_music_folders),
                                        color = secondaryTextColor,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                itemsIndexed(availableFolders) { _, folder ->
                                    val isExcluded = excludedFolders.contains(folder.path)
                                    FolderItem(
                                        folder = folder,
                                        isExcluded = isExcluded,
                                        onToggle = {
                                            if (isExcluded) {
                                                onRemoveExcludedFolder(folder.path)
                                            } else {
                                                onAddExcludedFolder(folder.path)
                                            }
                                        },
                                        textColor = textColor,
                                        secondaryTextColor = secondaryTextColor,
                                        accentColor = primaryColor
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_done),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }
}

@Composable
private fun FolderItem(
    folder: FolderInfo,
    isExcluded: Boolean,
    onToggle: () -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color
) {
    val interactionSource = remember { MutableInteractionSource() }
    val excludedColor = MaterialTheme.colorScheme.error

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle
            ),
        shape = RoundedCornerShape(12.dp),
        color = if (isExcluded) excludedColor.copy(alpha = 0.08f) else Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox
            Checkbox(
                checked = isExcluded,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = excludedColor,
                    uncheckedColor = secondaryTextColor.copy(alpha = 0.5f),
                    checkmarkColor = MaterialTheme.colorScheme.onError
                )
            )
            
            Spacer(modifier = Modifier.width(8.dp))
            
            // Folder icon
            Icon(
                imageVector = if (isExcluded) Icons.Rounded.FolderOff else Icons.Rounded.Folder,
                contentDescription = null,
                tint = if (isExcluded) excludedColor else accentColor,
                modifier = Modifier.size(24.dp)
            )
            
            Spacer(modifier = Modifier.width(12.dp))
            
            // Folder info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.displayName,
                    color = if (isExcluded) excludedColor else textColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${folder.songCount} song${if (folder.songCount != 1) "s" else ""}",
                    color = secondaryTextColor,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
internal fun isXiaomiDevice(): Boolean {
    val manufacturer = android.os.Build.MANUFACTURER.lowercase()
    val brand = android.os.Build.BRAND.lowercase()
    return manufacturer.contains("xiaomi") || brand.contains("xiaomi") || 
           brand.contains("redmi") || brand.contains("poco")
}
