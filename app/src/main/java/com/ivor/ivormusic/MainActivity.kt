package com.ivor.ivormusic

import com.ivor.ivormusic.ui.components.DismissibleSnackbarHost
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.ivor.ivormusic.ui.home.HomeScreen
import com.ivor.ivormusic.ui.home.HomeViewModel
import com.ivor.ivormusic.ui.player.PlayerViewModel
import kotlinx.coroutines.flow.collectLatest
import com.ivor.ivormusic.ui.theme.IvorMusicTheme
import com.ivor.ivormusic.ui.theme.PaletteStyle
import com.ivor.ivormusic.ui.theme.ThemeViewModel
import com.ivor.ivormusic.data.PlayerStyle
import androidx.compose.ui.unit.dp


import androidx.compose.foundation.isSystemInDarkTheme
import com.ivor.ivormusic.ui.theme.ThemeMode

import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.ivor.ivormusic.ui.player.externalAudioUri

class MainActivity : ComponentActivity() {

    private var externalAudioCounter = 0L

    private var pendingExternalAudio by androidx.compose.runtime.mutableStateOf<com.ivor.ivormusic.ui.player.PendingExternalAudio?>(null)

    /**
     * The daily time limit's lock state, evaluated by [tickAppTime] every 30
     * seconds while foregrounded (and once at start). Snapshot state so the
     * overlay in MusicApp reacts without any flow plumbing; the underlying
     * decision always fresh-reads preferences, so budget changes apply on the
     * next tick.
     */
    private var appTimeLocked by androidx.compose.runtime.mutableStateOf(false)
    private var foregroundedAtMs = 0L
    private var appTimeTicker: kotlinx.coroutines.Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // No exit-animation listener, on purpose [scar]. Setting one asks the
        // system to hand the splash view over to the app, and on Android 12
        // and 13 that hand-over (ActivityThread.syncTransferSplashscreenView-
        // Transaction) dereferences the starting window's surface without
        // checking it: when the window is already gone - a slow start on a
        // low-memory phone - the app dies on its first frame with a
        // NullPointerException nothing in Koda can catch. Left alone, the
        // system removes the splash itself and that code never runs.
        installSplashScreen()
        super.onCreate(savedInstanceState)

        takeExternalAudio(intent)
        // Off the main thread: publishing is a binder call into the launcher.
        Thread { com.ivor.ivormusic.util.ModeShortcuts.publish(applicationContext) }.start()

        // Large screens follow the device; phones stay portrait unless
        // Settings, Appearance, "Rotate with device" is on (AppOrientation).
        com.ivor.ivormusic.ui.theme.AppOrientation.apply(this)

        enableEdgeToEdge()
        // Treat camera cutouts as usable edge-to-edge space everywhere.
        // Controls still handle status/navigation bars independently; only
        // the notch-specific exclusion is deliberately ignored.
        // The field is API 28 and ALWAYS is API 30; 28-29 get SHORT_EDGES,
        // which covers the notch in portrait and landscape alike.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.also {
                it.layoutInDisplayCutoutMode =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
            }
        }

        setContent {
            val themeViewModel: ThemeViewModel = viewModel()
            val themeMode by themeViewModel.themeMode.collectAsState()
            val amoledTheme by themeViewModel.amoledTheme.collectAsState()
            val colorPalette by themeViewModel.colorPalette.collectAsState()
            val paletteStyle by themeViewModel.paletteStyle.collectAsState()
            val appIcon by themeViewModel.appIcon.collectAsState()
            val ambientBackground by themeViewModel.ambientBackground.collectAsState()
            val waveformSeekBar by themeViewModel.waveformSeekBar.collectAsState()
            val playerArtworkColors by themeViewModel.playerArtworkColors.collectAsState()
            val playerStyle by themeViewModel.playerStyle.collectAsState()
            val saveMusicHistory by themeViewModel.saveMusicHistory.collectAsState()
            val livePlaybackUpdates by themeViewModel.livePlaybackUpdates.collectAsState()
            val playlistSwipeEnabled by themeViewModel.playlistSwipeEnabled.collectAsState()
            val playlistSwipeStartAction by themeViewModel.playlistSwipeStartAction.collectAsState()
            val playlistSwipeEndAction by themeViewModel.playlistSwipeEndAction.collectAsState()
            val uiScale by themeViewModel.uiScale.collectAsState()
            val nonExpressiveNavigationBar by
                themeViewModel.nonExpressiveNavigationBar.collectAsState()
            val rotateWithDevice by themeViewModel.rotateWithDevice.collectAsState()
            // Re-applied when the switch moves and when the device changes
            // class under the activity (a foldable opening), which does not
            // recreate it because smallestScreenSize is in configChanges.
            val smallestWidthDp = androidx.compose.ui.platform.LocalConfiguration.current
                .smallestScreenWidthDp
            LaunchedEffect(rotateWithDevice, smallestWidthDp) {
                com.ivor.ivormusic.ui.theme.AppOrientation.apply(this@MainActivity)
            }
            val excludedFolders by themeViewModel.excludedFolders.collectAsState()
            val oemFixEnabled by themeViewModel.oemFixEnabled.collectAsState()
            val manualScanEnabled by themeViewModel.manualScanEnabled.collectAsState()
            val crossfadeEnabled by themeViewModel.crossfadeEnabled.collectAsState()
            val crossfadeAuto by themeViewModel.crossfadeAuto.collectAsState()
            val crossfadeDurationMs by themeViewModel.crossfadeDurationMs.collectAsState()
            val hapticsLevel by themeViewModel.hapticsLevel.collectAsState()
            
            val isSystemDark = isSystemInDarkTheme()
            val isDarkTheme = remember(themeMode, isSystemDark) {
                when (themeMode) {
                    ThemeMode.SYSTEM -> isSystemDark
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
            }
            
            // Album colours across the app: the playing song's
            // cover colour becomes the seed of the whole scheme. The player
            // ViewModel is the activity's own, the same instance MusicApp
            // asks for below, read here because the theme sits above it.
            val artworkColorsWholeApp by themeViewModel.artworkColorsWholeApp.collectAsState()
            val albumThemeWholeApp = playerArtworkColors && artworkColorsWholeApp
            val themePlayerViewModel: PlayerViewModel = viewModel {
                PlayerViewModel(applicationContext)
            }
            val themeSong by themePlayerViewModel.currentSong.collectAsState()
            val albumSeed = com.ivor.ivormusic.ui.player.rememberArtworkSeed(
                enabled = albumThemeWholeApp,
                albumArtUri = themeSong?.let { it.albumArtUri?.toString() ?: it.thumbnailUrl }
            )

            IvorMusicTheme(
                darkTheme = isDarkTheme,
                colorPalette = colorPalette,
                amoledDark = amoledTheme,
                uiScale = uiScale,
                paletteStyle = paletteStyle,
                artworkSeed = albumSeed,
                artworkWholeApp = albumThemeWholeApp
            ) {
                // One holder for every song row. MusicApp writes it
                // in place; the instance never changes, so a new song does not
                // invalidate lists that only derive a boolean per row.
                val nowPlayingState = androidx.compose.runtime.remember {
                    com.ivor.ivormusic.ui.components.NowPlayingState()
                }
                // Off, every page keeps clear of the camera cutout at its sides.
                // On, the cutout is consumed here, above all of them, so the
                // padding they already apply for it comes to nothing and the
                // rail, the pages and the players run beside it. Sides only:
                // upright the cutout is under the status bar, which pages
                // must stay clear of whatever this says.
                val drawBesideCutout by themeViewModel.drawBesideCutout.collectAsState()
                androidx.compose.runtime.CompositionLocalProvider(
                    com.ivor.ivormusic.ui.theme.LocalDrawBesideCutout provides drawBesideCutout,
                    com.ivor.ivormusic.ui.components.LocalNowPlaying provides nowPlayingState
                ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (drawBesideCutout) {
                                Modifier.consumeWindowInsets(
                                    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                                )
                            } else {
                                Modifier
                            }
                        )
                ) {
                    MusicApp(
                        pendingExternalAudio = pendingExternalAudio,
                        appTimeLocked = appTimeLocked,
                        currentThemeMode = themeMode,
                        onThemeModeChange = { themeViewModel.setThemeMode(it) },
                        amoledTheme = amoledTheme,
                        onAmoledThemeToggle = { themeViewModel.setAmoledTheme(it) },
                        colorPalette = colorPalette,
                        onColorPaletteChange = { themeViewModel.setColorPalette(it) },
                        paletteStyle = paletteStyle,
                        onPaletteStyleChange = { themeViewModel.setPaletteStyle(it) },
                        appIcon = appIcon,
                        isDarkMode = isDarkTheme, // Derived for compatibility
                        ambientBackground = ambientBackground,
                        onAmbientBackgroundToggle = { themeViewModel.setAmbientBackground(it) },
                        playerArtworkColors = playerArtworkColors,
                        onPlayerArtworkColorsToggle = { themeViewModel.setPlayerArtworkColors(it) },
                        waveformSeekBar = waveformSeekBar,
                        onWaveformSeekBarToggle = themeViewModel::setWaveformSeekBar,
                        uiScale = uiScale,
                        onUiScaleChange = { themeViewModel.setUiScale(it) },
                        nonExpressiveNavigationBar = nonExpressiveNavigationBar,
                        onNonExpressiveNavigationBarToggle = {
                            themeViewModel.setNonExpressiveNavigationBar(it)
                        },
                        rotateWithDevice = rotateWithDevice,
                        onRotateWithDeviceToggle = themeViewModel::setRotateWithDevice,
                        playerStyle = playerStyle,
                        onPlayerStyleChange = { themeViewModel.setPlayerStyle(it) },
                        saveMusicHistory = saveMusicHistory,
                        onSaveMusicHistoryToggle = { themeViewModel.setSaveMusicHistory(it) },
                        livePlaybackUpdates = livePlaybackUpdates,
                        onLivePlaybackUpdatesToggle = { themeViewModel.setLivePlaybackUpdates(it) },
                        playlistSwipeEnabled = playlistSwipeEnabled,
                        onPlaylistSwipeEnabledToggle = { themeViewModel.setPlaylistSwipeEnabled(it) },
                        playlistSwipeStartAction = playlistSwipeStartAction,
                        onPlaylistSwipeStartActionChange = { themeViewModel.setPlaylistSwipeStartAction(it) },
                        playlistSwipeEndAction = playlistSwipeEndAction,
                        onPlaylistSwipeEndActionChange = { themeViewModel.setPlaylistSwipeEndAction(it) },
                        excludedFolders = excludedFolders,
                        onAddExcludedFolder = { themeViewModel.addExcludedFolder(it) },
                        onRemoveExcludedFolder = { themeViewModel.removeExcludedFolder(it) },
                        oemFixEnabled = oemFixEnabled,
                        onOemFixEnabledToggle = { themeViewModel.setOemFixEnabled(it) },
                        manualScanEnabled = manualScanEnabled,
                        onManualScanEnabledToggle = { themeViewModel.setManualScanEnabled(it) },
                        crossfadeEnabled = crossfadeEnabled,
                        onCrossfadeEnabledToggle = { themeViewModel.setCrossfadeEnabled(it) },
                        crossfadeAuto = crossfadeAuto,
                        onCrossfadeAutoChange = { themeViewModel.setCrossfadeAuto(it) },
                        crossfadeDurationMs = crossfadeDurationMs,
                        onCrossfadeDurationChange = { themeViewModel.setCrossfadeDuration(it) },
                        hapticsLevel = hapticsLevel,
                        onHapticsLevelChange = { themeViewModel.setHapticsLevel(it) },
                    )
                }
                }
            }
        }
    }

    /**
     * Daily time limit bookkeeping. STARTED is the whole definition of
     * "using Koda" here: foregrounded, on screen, in front of the user.
     */
    override fun onStart() {
        super.onStart()
        foregroundedAtMs = android.os.SystemClock.elapsedRealtime()
        tickAppTime()
        appTimeTicker = lifecycleScope.launch {
            while (isActive) {
                delay(30_000L)
                chargeForegroundTime()
                tickAppTime()
            }
        }
    }

    override fun onStop() {
        appTimeTicker?.cancel()
        appTimeTicker = null
        chargeForegroundTime()
        super.onStop()
    }

    /** Flush the time since the last marker into today's total. */
    private fun chargeForegroundTime() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (foregroundedAtMs == 0L || appTimeLocked) {
            // Locked sessions are deliberately uncounted: sitting on the lock
            // screen must not eat the budget, and the marker still moves so a
            // midnight rollover or budget raise resumes cleanly.
            foregroundedAtMs = now
            return
        }
        val prefs = com.ivor.ivormusic.data.ThemePreferences(applicationContext)
        val shouldTrack = prefs.isTimeLimitEnabled() &&
            com.ivor.ivormusic.data.AppTimeLimit.budgetMinutesForToday(
                com.ivor.ivormusic.data.AppTimeLimit.parseBudgets(
                    prefs.getTimeLimitBudgets()
                )
            ) > 0
        if (shouldTrack) {
            com.ivor.ivormusic.data.AppTimeLimit.addForegroundMillis(
                this,
                now - foregroundedAtMs
            )
        }
        foregroundedAtMs = now
    }

    private fun tickAppTime() {
        val prefs = com.ivor.ivormusic.data.ThemePreferences(applicationContext)
        appTimeLocked = com.ivor.ivormusic.data.AppTimeLimit.isLocked(
            this,
            prefs.isTimeLimitEnabled(),
            prefs.getTimeLimitBudgets()
        )
    }

    /** Receives file handoffs while the activity is already running via singleTop. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takeExternalAudio(intent)
    }

    private fun takeExternalAudio(intent: Intent?) {
        if (intent == null) return
        val navTarget = intent.getStringExtra("navigate_to")
        if (navTarget != null) {
            neutralize(intent)
            pendingNavigation.value = navTarget
            return
        }
        val audioUri = intent.externalAudioUri()
        if (audioUri != null) {
            // The music service may read this URI after the sending activity exits.
            if (intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0) {
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        audioUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            neutralize(intent)
            pendingExternalAudio = com.ivor.ivormusic.ui.player.PendingExternalAudio(audioUri, ++externalAudioCounter)
            return
        }
        if (intent.action == Intent.ACTION_VIEW || intent.action == Intent.ACTION_SEND) {
            neutralize(intent)
        }
    }

    /**
     * Strip an intent of what made it actionable, so it cannot fire twice. The
     * activity is recreated on theme and locale changes and would otherwise
     * replay the same hand-off each time.
     */
    private fun neutralize(intent: Intent) {
        intent.action = Intent.ACTION_MAIN
        intent.data = null
        intent.type = null
        intent.removeExtra(Intent.EXTRA_TEXT)
        intent.removeExtra(Intent.EXTRA_STREAM)
        intent.removeExtra("navigate_to")
    }

    companion object {
        var pendingNavigation = androidx.compose.runtime.mutableStateOf<String?>(null)
    }
}

@Composable
fun MusicApp(
    /** An audio file handed in by another app, waiting to be played. */
    pendingExternalAudio: com.ivor.ivormusic.ui.player.PendingExternalAudio? = null,

    /**
     * The daily time limit's lock. Owned by the activity's ticker rather
     * than a flow: the decision fresh-reads preferences every tick, and the
     * only consumer is this overlay.
     */
    appTimeLocked: Boolean = false,
    currentThemeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    amoledTheme: Boolean,
    onAmoledThemeToggle: (Boolean) -> Unit,
    colorPalette: String,
    onColorPaletteChange: (String) -> Unit,
    paletteStyle: PaletteStyle,
    onPaletteStyleChange: (PaletteStyle) -> Unit,
    appIcon: String = com.ivor.ivormusic.data.ThemePreferences.DEFAULT_APP_ICON,
    isDarkMode: Boolean,
    ambientBackground: Boolean,
    onAmbientBackgroundToggle: (Boolean) -> Unit,
    playerArtworkColors: Boolean,
    onPlayerArtworkColorsToggle: (Boolean) -> Unit,
    waveformSeekBar: Boolean,
    onWaveformSeekBarToggle: (Boolean) -> Unit,
    uiScale: Float,
    onUiScaleChange: (Float) -> Unit,
    nonExpressiveNavigationBar: Boolean,
    onNonExpressiveNavigationBarToggle: (Boolean) -> Unit,
    rotateWithDevice: Boolean,
    onRotateWithDeviceToggle: (Boolean) -> Unit,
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
    excludedFolders: Set<String>,
    onAddExcludedFolder: (String) -> Unit,
    onRemoveExcludedFolder: (String) -> Unit,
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
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val navController = rememberNavController()
    val pendingNav by MainActivity.pendingNavigation
    LaunchedEffect(pendingNav) {
        val target = pendingNav
        if (target != null) {
            MainActivity.pendingNavigation.value = null
            if (target in setOf(
                    "home", "settings", "color_palette", "backup", "stats", "recap",
                    "licenses", "report", "app_time_limit"
                )
            ) {
                navController.navigate(target)
            }
        }
    }
    // Scope the player VM to the ViewModelStore so it survives configuration
    // changes and onCleared() actually runs (releasing the MediaController).
    // Application context is used so the Activity isn't retained.
    val playerViewModel: PlayerViewModel = viewModel {
        PlayerViewModel(context.applicationContext)
    }
    val homeViewModel: HomeViewModel = viewModel()
    // Recap's shelf is a route and its story an overlay above everything;
    // both read this one view model. Any screen opens the shelf through
    // LocalRecapLauncher, provided around the NavHost below.
    val recapViewModel: com.ivor.ivormusic.ui.recap.RecapViewModel = viewModel()
    val openRecap: () -> Unit = remember(navController) {
        { navController.navigate("recap") { launchSingleTop = true } }
    }

    val isMusicPlaying by playerViewModel.isPlaying.collectAsState()
    val playingSong by playerViewModel.currentSong.collectAsState()
    val nowPlayingState = com.ivor.ivormusic.ui.components.LocalNowPlaying.current
    androidx.compose.runtime.SideEffect {
        nowPlayingState.update(
            mediaId = playingSong?.id,
            playing = isMusicPlaying,
        )
    }

    com.ivor.ivormusic.ui.player.ExternalAudioHandler(
        pending = pendingExternalAudio.takeUnless { appTimeLocked },
        playerViewModel = playerViewModel,
        onNavigateHome = {
            navController.navigate("home") {
                popUpTo("home") { inclusive = false }
                launchSingleTop = true
            }
        }
    )

    androidx.compose.runtime.CompositionLocalProvider(
        com.ivor.ivormusic.ui.recap.LocalRecapLauncher provides openRecap
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavHost(
            navController = navController,
            startDestination = "home"
        ) {
            composable("home") {
                HomeScreen(
                    playerViewModel = playerViewModel,
                    viewModel = homeViewModel,
                    onNavigateToSettings = { navController.navigate("settings") },
                    excludedFolders = excludedFolders,
                    ambientBackground = ambientBackground,
                    playerArtworkColors = playerArtworkColors,
                    playerStyle = playerStyle,
                    onPlayerStyleChange = onPlayerStyleChange,
                    manualScan = manualScanEnabled,
                    nonExpressiveNavigationBar = nonExpressiveNavigationBar
                )
            }
            composable(
                route = "settings",
                enterTransition = { slideInHorizontally(initialOffsetX = { it }) + fadeIn() },
                exitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it / 3 }) + fadeIn() },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() }
            ) {
                com.ivor.ivormusic.ui.settings.SettingsScreen(
                    currentThemeMode = currentThemeMode,
                    onThemeModeChange = onThemeModeChange,
                    amoledTheme = amoledTheme,
                    onAmoledThemeToggle = onAmoledThemeToggle,
                    colorPalette = colorPalette,
                    onNavigateToColorPalette = { navController.navigate("color_palette") },
                    paletteStyle = paletteStyle,
                    onNavigateToBackup = { navController.navigate("backup") },
                    onNavigateToReportBug = { navController.navigate("report") },
                    onNavigateToTimeLimit = { navController.navigate("app_time_limit") },
                    ambientBackground = ambientBackground,
                    onAmbientBackgroundToggle = onAmbientBackgroundToggle,
                    playerArtworkColors = playerArtworkColors,
                    onPlayerArtworkColorsToggle = onPlayerArtworkColorsToggle,
                    waveformSeekBar = waveformSeekBar,
                    onWaveformSeekBarToggle = onWaveformSeekBarToggle,
                    nonExpressiveNavigationBar = nonExpressiveNavigationBar,
                    onNonExpressiveNavigationBarToggle =
                        onNonExpressiveNavigationBarToggle,
                    rotateWithDevice = rotateWithDevice,
                    onRotateWithDeviceToggle = onRotateWithDeviceToggle,
                    playerStyle = playerStyle,
                    onPlayerStyleChange = onPlayerStyleChange,
                    saveMusicHistory = saveMusicHistory,
                    onSaveMusicHistoryToggle = onSaveMusicHistoryToggle,
                    livePlaybackUpdates = livePlaybackUpdates,
                    onLivePlaybackUpdatesToggle = onLivePlaybackUpdatesToggle,
                    playlistSwipeEnabled = playlistSwipeEnabled,
                    onPlaylistSwipeEnabledToggle = onPlaylistSwipeEnabledToggle,
                    playlistSwipeStartAction = playlistSwipeStartAction,
                    onPlaylistSwipeStartActionChange = onPlaylistSwipeStartActionChange,
                    playlistSwipeEndAction = playlistSwipeEndAction,
                    onPlaylistSwipeEndActionChange = onPlaylistSwipeEndActionChange,
                    excludedFolders = excludedFolders,
                    onAddExcludedFolder = onAddExcludedFolder,
                    onRemoveExcludedFolder = onRemoveExcludedFolder,
                    homeViewModel = homeViewModel,
                    onBackClick = { navController.popBackStack() },
                    crossfadeEnabled = crossfadeEnabled,
                    onCrossfadeEnabledToggle = onCrossfadeEnabledToggle,
                    crossfadeAuto = crossfadeAuto,
                    onCrossfadeAutoChange = onCrossfadeAutoChange,
                    crossfadeDurationMs = crossfadeDurationMs,
                    onCrossfadeDurationChange = onCrossfadeDurationChange,
                    hapticsLevel = hapticsLevel,
                    onHapticsLevelChange = onHapticsLevelChange,
                    oemFixEnabled = oemFixEnabled,
                    onOemFixEnabledToggle = onOemFixEnabledToggle,
                    manualScanEnabled = manualScanEnabled,
                    onManualScanEnabledToggle = onManualScanEnabledToggle,
                    onNavigateToLicenses = { navController.navigate("licenses") },
                    uiScale = uiScale,
                    onUiScaleChange = onUiScaleChange,
                )
            }
            composable(
                route = "color_palette",
                enterTransition = { slideInHorizontally(initialOffsetX = { it }) + fadeIn() },
                exitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it / 3 }) + fadeIn() },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() }
            ) {
                com.ivor.ivormusic.ui.theme.ColorPaletteScreen(
                    currentPalette = colorPalette,
                    onPaletteSelected = onColorPaletteChange,
                    paletteStyle = paletteStyle,
                    onPaletteStyleSelected = onPaletteStyleChange,
                    amoledDark = amoledTheme,
                    isDarkMode = isDarkMode,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = "backup",
                enterTransition = { slideInHorizontally(initialOffsetX = { it }) + fadeIn() },
                exitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it / 3 }) + fadeIn() },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() }
            ) {
                com.ivor.ivormusic.ui.settings.BackupScreen(
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = "stats",
                enterTransition = { 
                    slideInHorizontally(
                        initialOffsetX = { it },
                        animationSpec = androidx.compose.animation.core.tween(500, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f))
                    ) + fadeIn(animationSpec = androidx.compose.animation.core.tween(400))
                },
                exitTransition = { 
                    slideOutHorizontally(
                        targetOffsetX = { it },
                        animationSpec = androidx.compose.animation.core.tween(500, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f))
                    ) + fadeOut(animationSpec = androidx.compose.animation.core.tween(400))
                },
                popEnterTransition = { 
                    slideInHorizontally(
                        initialOffsetX = { -it / 3 },
                        animationSpec = androidx.compose.animation.core.tween(500, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f))
                    ) + fadeIn(animationSpec = androidx.compose.animation.core.tween(400))
                },
                popExitTransition = { 
                    slideOutHorizontally(
                        targetOffsetX = { it },
                        animationSpec = androidx.compose.animation.core.tween(500, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f))
                    ) + fadeOut(animationSpec = androidx.compose.animation.core.tween(400))
                }
            ) {
                com.ivor.ivormusic.ui.library.StatsScreen(
                    onBack = { navController.popBackStack() },
                    viewModel = homeViewModel,
                    onPlayQueue = { songs, song -> playerViewModel.playQueue(songs, song) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 160.dp)
                )
            }
            composable(
                route = "recap",
                enterTransition = { slideInHorizontally(initialOffsetX = { it }) + fadeIn() },
                exitTransition = { slideOutHorizontally(targetOffsetX = { -it / 3 }) + fadeOut() },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it / 3 }) + fadeIn() },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() }
            ) {
                com.ivor.ivormusic.ui.recap.RecapShelfScreen(
                    viewModel = recapViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = "licenses",
                enterTransition = { slideInHorizontally(initialOffsetX = { it }) + fadeIn() },
                exitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it / 3 }) + fadeIn() },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() }
            ) {
                com.ivor.ivormusic.ui.settings.LicensesScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = "report",
                enterTransition = { slideInHorizontally(initialOffsetX = { it }) + fadeIn() },
                exitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it / 3 }) + fadeIn() },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() }
            ) {
                com.ivor.ivormusic.ui.report.ReportBugScreen(
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = "app_time_limit",
                enterTransition = { slideInHorizontally(initialOffsetX = { it }) + fadeIn() },
                exitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it / 3 }) + fadeIn() },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() }
            ) {
                com.ivor.ivormusic.ui.applock.AppTimeLimitScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }
        
        // Standby owns the whole window while it is open.
        com.ivor.ivormusic.ui.standby.StandbySuggestion(viewModel = playerViewModel)
        com.ivor.ivormusic.ui.standby.StandbyOverlay(viewModel = playerViewModel)
        // Opened from the player's menu or a lyric line in any player style,
        // and drawn the same whichever one it came from.
        com.ivor.ivormusic.ui.lyricsshare.LyricsShareOverlay(viewModel = playerViewModel)
        // The custom player layout editor, opened from the player's menu or
        // Settings; above the player so it can preview the layout.
        com.ivor.ivormusic.ui.playerlayout.PlayerLayoutEditorOverlay(viewModel = playerViewModel)
        // A recap's story owns the window while it is open, as Standby does.
        com.ivor.ivormusic.ui.recap.RecapStoryOverlay(
            viewModel = recapViewModel,
            localSongs = homeViewModel.songs.collectAsState().value,
            onPlay = { songs, song -> playerViewModel.playQueue(songs, song) }
        )

        AppSnackbarHost(
            playbackFailures = playerViewModel.playbackFailures,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (playingSong != null) 96.dp else 16.dp)
        )

        // Read once per composition of MusicApp, and again after recreation.
        var showCrashPrompt by remember {
            mutableStateOf(
                com.ivor.ivormusic.data.CrashReporter.shouldPromptForPendingCrash(context)
            )
        }
        if (showCrashPrompt) {
            CrashReportPrompt(
                onViewReport = {
                    showCrashPrompt = false
                    navController.navigate("report")
                },
                onDismiss = {
                    showCrashPrompt = false
                    com.ivor.ivormusic.data.CrashReporter.dismissPendingCrashPrompt(context)
                }
            )
        }

        // The daily time limit's enforcement surface, last in the stack so it
        // covers the NavHost, the player overlay and every prompt. Locking
        // also stands playback down: a limiter that locks the screen while
        // music keeps playing would be counting nothing and stopping nothing.
        androidx.compose.runtime.LaunchedEffect(appTimeLocked) {
            if (appTimeLocked) {
                playerViewModel.pause()
            }
        }
        if (appTimeLocked) {
            val limitPrefs = remember { com.ivor.ivormusic.data.ThemePreferences(context) }
            val usedSeconds = remember(appTimeLocked) {
                com.ivor.ivormusic.data.AppTimeLimit.usedSecondsToday(context)
            }
            val budgetMinutes = remember(appTimeLocked) {
                com.ivor.ivormusic.data.AppTimeLimit.budgetMinutesForToday(
                    com.ivor.ivormusic.data.AppTimeLimit.parseBudgets(
                        limitPrefs.getTimeLimitBudgets()
                    )
                )
            }
            com.ivor.ivormusic.ui.applock.AppLockOverlay(
                usedSecondsToday = usedSeconds,
                budgetMinutes = budgetMinutes
            )
        }
    }
    }
}

@Composable
private fun AppSnackbarHost(
    playbackFailures: kotlinx.coroutines.flow.Flow<PlayerViewModel.PlaybackFailure>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Latest only: a newer failure replaces the one on screen, so a run of
    // them - a whole queue refusing - reads as one message
    // rather than a queue of snackbars to sit through.
    LaunchedEffect(playbackFailures) {
        playbackFailures.collectLatest { failure ->
            val title = failure.title?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.music_failed_untitled)
            val message = when (failure.outcome) {
                PlayerViewModel.PlaybackFailure.Outcome.SKIPPED ->
                    context.getString(R.string.music_failed_skipped, title)
                PlayerViewModel.PlaybackFailure.Outcome.STOPPED ->
                    context.getString(R.string.music_failed_stopped, title)
            }
            snackbarHostState.showSnackbar(
                message = message,
                withDismissAction = false,
                duration = SnackbarDuration.Short,
            )
        }
    }

    DismissibleSnackbarHost(hostState = snackbarHostState, modifier = modifier)
}

/**
 * One-time offer to report the crash the app died with on its previous run.
 *
 * A dialog at the MusicApp root rather than a card inside Home: it must be
 * answerable before any of the tab content, overlays or mini players settle,
 * and both answers are one tap - "Report" opens the reporter route (which
 * carries the crash file's contents), while "Not now" keeps it available from
 * the manual reporter and suppresses only this prompt. Either way it never
 * appears twice for the same crash.
 */
@Composable
private fun CrashReportPrompt(
    onViewReport: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(32.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.BugReport,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        title = {
            Text(
                text = stringResource(R.string.crash_dialog_title),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Text(
                text = stringResource(R.string.crash_dialog_message),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(onClick = onViewReport) {
                Text(stringResource(R.string.crash_dialog_view_report))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.crash_dialog_not_now))
            }
        }
    )
}
