package com.ivor.ivormusic.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.ivor.ivormusic.ui.theme.ThemeMode
import com.ivor.ivormusic.ui.theme.PaletteStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages app preferences.
 */
class ThemePreferences(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(
        PREFS_NAME, Context.MODE_PRIVATE
    )

    private val _themeMode = MutableStateFlow(getThemeModePreference())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _amoledTheme = MutableStateFlow(getAmoledThemePreference())
    val amoledTheme: StateFlow<Boolean> = _amoledTheme.asStateFlow()

    private val _colorPalette = MutableStateFlow(getColorPalettePreference())
    val colorPalette: StateFlow<String> = _colorPalette.asStateFlow()

    private val _paletteStyle = MutableStateFlow(getPaletteStylePreference())
    val paletteStyle: StateFlow<PaletteStyle> = _paletteStyle.asStateFlow()

    private val _appIcon = MutableStateFlow(getAppIconPreference())
    val appIcon: StateFlow<String> = _appIcon.asStateFlow()

    private val _ambientBackground = MutableStateFlow(getAmbientBackgroundPreference())
    val ambientBackground: StateFlow<Boolean> = _ambientBackground.asStateFlow()

    private val _waveformSeekBar = MutableStateFlow(getWaveformSeekBarPreference())
    val waveformSeekBar: StateFlow<Boolean> = _waveformSeekBar.asStateFlow()

    private val _playerArtworkColors = MutableStateFlow(getPlayerArtworkColorsPreference())
    val playerArtworkColors: StateFlow<Boolean> = _playerArtworkColors.asStateFlow()

    private val _artworkColorsWholeApp = MutableStateFlow(getArtworkColorsWholeAppPreference())
    val artworkColorsWholeApp: StateFlow<Boolean> = _artworkColorsWholeApp.asStateFlow()

    private val _miniPlayerProgress = MutableStateFlow(getMiniPlayerProgressPreference())
    val miniPlayerProgress: StateFlow<MiniPlayerProgress> = _miniPlayerProgress.asStateFlow()

    private val _homeNavigation = MutableStateFlow(readHomeNavigation())
    val homeNavigation: StateFlow<HomeNavigationCustomization> = _homeNavigation.asStateFlow()

    private val _miniPlayerCustomization = MutableStateFlow(readMiniPlayerCustomization())
    val miniPlayerCustomization: StateFlow<MiniPlayerCustomization> =
        _miniPlayerCustomization.asStateFlow()

    /**
     * A double tap on the left or right of the music player's cover jumps back
     * or forward ten seconds (#381). On by default; off gives a single tap on
     * the cover its answer at once, without waiting to see if a second follows.
     */
    private val _coverDoubleTapSeek = MutableStateFlow(prefs.getBoolean(KEY_COVER_DOUBLE_TAP_SEEK, true))
    val coverDoubleTapSeek: StateFlow<Boolean> = _coverDoubleTapSeek.asStateFlow()

    fun setCoverDoubleTapSeek(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_COVER_DOUBLE_TAP_SEEK, enabled).apply()
        _coverDoubleTapSeek.value = enabled
    }

    /**
     * The Editorial player keeps Previous, Play and Next on one row however
     * much room it has. Off (the default), it uses its original two-row
     * layout, with Previous beside the progress line, and moves to one row
     * only where the screen is wide enough for that to look right.
     */
    private val _editorialOneRow = MutableStateFlow(prefs.getBoolean(KEY_EDITORIAL_ONE_ROW, false))
    val editorialOneRow: StateFlow<Boolean> = _editorialOneRow.asStateFlow()

    fun setEditorialOneRow(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_EDITORIAL_ONE_ROW, enabled).apply()
        _editorialOneRow.value = enabled
    }
    
    private val _playerStyle = MutableStateFlow(getPlayerStylePreference())
    val playerStyle: StateFlow<PlayerStyle> = _playerStyle.asStateFlow()
    
    private val _saveMusicHistory = MutableStateFlow(getSaveMusicHistoryPreference())
    val saveMusicHistory: StateFlow<Boolean> = _saveMusicHistory.asStateFlow()

    private val _livePlaybackUpdates = MutableStateFlow(getLivePlaybackUpdatesPreference())
    val livePlaybackUpdates: StateFlow<Boolean> = _livePlaybackUpdates.asStateFlow()

    private val _uiScale = MutableStateFlow(getUiScalePreference())
    val uiScale: StateFlow<Float> = _uiScale.asStateFlow()

    private val _nonExpressiveNavigationBar =
        MutableStateFlow(getNonExpressiveNavigationBarPreference())
    val nonExpressiveNavigationBar: StateFlow<Boolean> =
        _nonExpressiveNavigationBar.asStateFlow()

    private val _rotateWithDevice = MutableStateFlow(getRotateWithDevicePreference())
    val rotateWithDevice: StateFlow<Boolean> = _rotateWithDevice.asStateFlow()

    /**
     * Whether pages may draw beside the camera cutout when the window is on
     * its side. Off keeps them clear of it; see MainActivity, where turning it
     * on takes the cutout out of the insets every page pads for.
     */
    private val _drawBesideCutout = MutableStateFlow(prefs.getBoolean(KEY_DRAW_BESIDE_CUTOUT, false))
    val drawBesideCutout: StateFlow<Boolean> = _drawBesideCutout.asStateFlow()

    fun setDrawBesideCutout(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DRAW_BESIDE_CUTOUT, enabled).apply()
        _drawBesideCutout.value = enabled
    }

    private val _excludedFolders = MutableStateFlow(getExcludedFoldersPreference())
    val excludedFolders: StateFlow<Set<String>> = _excludedFolders.asStateFlow()
    
    // Pitch: a control offered in the player's menu only when this is on.
    private val _pitchControlEnabled = MutableStateFlow(prefs.getBoolean(KEY_PITCH_CONTROL, false))
    val pitchControlEnabled: StateFlow<Boolean> = _pitchControlEnabled.asStateFlow()

    // Crossfade Settings
    private val _crossfadeEnabled = MutableStateFlow(getCrossfadeEnabledPreference())
    val crossfadeEnabled: StateFlow<Boolean> = _crossfadeEnabled.asStateFlow()

    private val _crossfadeAuto = MutableStateFlow(getCrossfadeAutoPreference())
    val crossfadeAuto: StateFlow<Boolean> = _crossfadeAuto.asStateFlow()
    
    private val _crossfadeDurationMs = MutableStateFlow(getCrossfadeDurationPreference())
    val crossfadeDurationMs: StateFlow<Int> = _crossfadeDurationMs.asStateFlow()

    private val _hapticsLevel = MutableStateFlow(getHapticsLevelPreference())
    val hapticsLevel: StateFlow<String> = _hapticsLevel.asStateFlow()

    private val _oemFixEnabled = MutableStateFlow(getOemFixEnabledPreference())
    val oemFixEnabled: StateFlow<Boolean> = _oemFixEnabled.asStateFlow()

    private val _manualScanEnabled = MutableStateFlow(getManualScanEnabledPreference())
    val manualScanEnabled: StateFlow<Boolean> = _manualScanEnabled.asStateFlow()

    private val _timeLimitEnabled = MutableStateFlow(getTimeLimitEnabledPreference())
    val timeLimitEnabled: StateFlow<Boolean> = _timeLimitEnabled.asStateFlow()

    private val _timeLimitBudgets = MutableStateFlow(getTimeLimitBudgetsPreference())
    val timeLimitBudgets: StateFlow<Set<String>> = _timeLimitBudgets.asStateFlow()

    private val _librarySortOption = MutableStateFlow(getLibrarySortOptionPreference())
    val librarySortOption: StateFlow<String> = _librarySortOption.asStateFlow()

    private val _libraryTab = MutableStateFlow(getLibraryTabPreference())
    val libraryTab: StateFlow<String> = _libraryTab.asStateFlow()

    // The Artists and Albums tabs' own sort orders, LibraryGroupSort names.
    private val _libraryArtistSort = MutableStateFlow(prefs.getString(KEY_LIBRARY_ARTIST_SORT, null))
    val libraryArtistSort: StateFlow<String?> = _libraryArtistSort.asStateFlow()
    private val _libraryAlbumSort = MutableStateFlow(prefs.getString(KEY_LIBRARY_ALBUM_SORT, null))
    val libraryAlbumSort: StateFlow<String?> = _libraryAlbumSort.asStateFlow()
    // The Playlists tab's, a LibraryPlaylistSort name.
    private val _libraryPlaylistSort = MutableStateFlow(prefs.getString(KEY_LIBRARY_PLAYLIST_SORT, null))
    val libraryPlaylistSort: StateFlow<String?> = _libraryPlaylistSort.asStateFlow()
    // Playlist ids in the listener's own order, for the Custom sort.
    private val _libraryPlaylistOrder = MutableStateFlow(readLibraryPlaylistOrder())
    val libraryPlaylistOrder: StateFlow<List<String>> = _libraryPlaylistOrder.asStateFlow()

    // Standby: whether Koda offers it when the phone is set down charging, and
    // whether it dims itself when left alone.
    private val _standbySuggest = MutableStateFlow(getStandbySuggestPreference())
    val standbySuggest: StateFlow<Boolean> = _standbySuggest.asStateFlow()

    private val _standbyDim = MutableStateFlow(getStandbyDimPreference())
    val standbyDim: StateFlow<Boolean> = _standbyDim.asStateFlow()

    // Lyrics are set from the start edge by default, as most music apps set
    // them; centred is the choice. Stored as "centred" so the default is false.
    private val _lyricsCentered = MutableStateFlow(getLyricsCenteredPreference())
    val lyricsCentered: StateFlow<Boolean> = _lyricsCentered.asStateFlow()
    private val _lyricsRomanized = MutableStateFlow(getLyricsRomanizedPreference())
    val lyricsRomanized: StateFlow<Boolean> = _lyricsRomanized.asStateFlow()
    private val _lyricsLook = MutableStateFlow(readLyricsLook())
    /** How synced lyrics look and move; see [LyricsCustomization]. */
    val lyricsLook: StateFlow<LyricsCustomization> = _lyricsLook.asStateFlow()

    private val _showRecentSearches = MutableStateFlow(getShowRecentSearchesPreference())
    val showRecentSearches: StateFlow<Boolean> = _showRecentSearches.asStateFlow()

    // Swipe actions on playlist song rows. Each direction names its own
    // action so a right swipe can play while a left swipe removes - or
    // either can be off. "remove" only arms where the playlist is editable.
    private val _playlistSwipeEnabled = MutableStateFlow(getPlaylistSwipeEnabledPreference())
    val playlistSwipeEnabled: StateFlow<Boolean> = _playlistSwipeEnabled.asStateFlow()

    private val _playlistSwipeStartAction = MutableStateFlow(getPlaylistSwipeStartActionPreference())
    val playlistSwipeStartAction: StateFlow<String> = _playlistSwipeStartAction.asStateFlow()

    private val _playlistSwipeEndAction = MutableStateFlow(getPlaylistSwipeEndActionPreference())
    val playlistSwipeEndAction: StateFlow<String> = _playlistSwipeEndAction.asStateFlow()

    // Every screen/service news up its own ThemePreferences (no DI), so a setter
    // called on one instance must still reach the flows of every other instance.
    // All instances share the same process-wide SharedPreferences object, so a
    // change listener gives us that propagation. Must be a field: SharedPreferences
    // only holds listeners weakly and would otherwise garbage-collect it.
    private val prefChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            KEY_THEME_MODE -> _themeMode.value = getThemeModePreference()
            KEY_AMOLED_THEME -> _amoledTheme.value = getAmoledThemePreference()
            KEY_COLOR_PALETTE -> _colorPalette.value = getColorPalettePreference()
            KEY_APP_ICON -> _appIcon.value = getAppIconPreference()
            KEY_PALETTE_STYLE -> _paletteStyle.value = getPaletteStylePreference()
            KEY_AMBIENT_BACKGROUND -> _ambientBackground.value = getAmbientBackgroundPreference()
            KEY_WAVEFORM_SEEK_BAR -> _waveformSeekBar.value = getWaveformSeekBarPreference()
            KEY_PLAYER_ARTWORK_COLORS -> _playerArtworkColors.value = getPlayerArtworkColorsPreference()
            KEY_ARTWORK_COLORS_WHOLE_APP ->
                _artworkColorsWholeApp.value = getArtworkColorsWholeAppPreference()
            KEY_MINI_PLAYER_PROGRESS -> _miniPlayerProgress.value = getMiniPlayerProgressPreference()
            KEY_COVER_DOUBLE_TAP_SEEK ->
                _coverDoubleTapSeek.value = prefs.getBoolean(KEY_COVER_DOUBLE_TAP_SEEK, true)
            KEY_EDITORIAL_ONE_ROW ->
                _editorialOneRow.value = prefs.getBoolean(KEY_EDITORIAL_ONE_ROW, false)
            KEY_MINI_PLAYER_BUTTONS, KEY_MINI_PLAYER_COVER_TAP, KEY_MINI_PLAYER_COVER_MOTION,
            KEY_MINI_PLAYER_SWIPE_SKIP, KEY_MINI_PLAYER_SWIPE_DISMISS, KEY_MINI_PLAYER_SHRINK,
            KEY_MINI_PLAYER_COLOR, KEY_MINI_PLAYER_SECOND_LINE, KEY_MINI_PLAYER_LONG_PRESS ->
                _miniPlayerCustomization.value = readMiniPlayerCustomization()
            KEY_NAV_TAB_LABELS, KEY_NAV_BAR_HIDES_ON_SCROLL, KEY_HOME_GREETING,
            KEY_SEARCH_OPENS_KEYBOARD, KEY_LIBRARY_HIDDEN_TABS ->
                _homeNavigation.value = readHomeNavigation()
            KEY_PLAYER_STYLE -> _playerStyle.value = getPlayerStylePreference()
            KEY_SAVE_MUSIC_HISTORY -> _saveMusicHistory.value = getSaveMusicHistoryPreference()
            KEY_LIVE_PLAYBACK_UPDATES -> _livePlaybackUpdates.value = getLivePlaybackUpdatesPreference()
            KEY_UI_SCALE -> _uiScale.value = getUiScalePreference()
            KEY_NON_EXPRESSIVE_NAVIGATION_BAR ->
                _nonExpressiveNavigationBar.value = getNonExpressiveNavigationBarPreference()
            KEY_ROTATE_WITH_DEVICE -> _rotateWithDevice.value = getRotateWithDevicePreference()
            KEY_DRAW_BESIDE_CUTOUT ->
                _drawBesideCutout.value = prefs.getBoolean(KEY_DRAW_BESIDE_CUTOUT, false)
            KEY_EXCLUDED_FOLDERS -> _excludedFolders.value = getExcludedFoldersPreference()
            KEY_PITCH_CONTROL -> _pitchControlEnabled.value = prefs.getBoolean(KEY_PITCH_CONTROL, false)
            KEY_CROSSFADE_ENABLED -> _crossfadeEnabled.value = getCrossfadeEnabledPreference()
            KEY_CROSSFADE_AUTO -> _crossfadeAuto.value = getCrossfadeAutoPreference()
            KEY_CROSSFADE_DURATION -> _crossfadeDurationMs.value = getCrossfadeDurationPreference()
            KEY_HAPTICS_LEVEL -> _hapticsLevel.value = getHapticsLevelPreference()
            KEY_OEM_FIX_ENABLED -> _oemFixEnabled.value = getOemFixEnabledPreference()
            KEY_MANUAL_SCAN_ENABLED -> _manualScanEnabled.value = getManualScanEnabledPreference()
            KEY_TIME_LIMIT_ENABLED -> _timeLimitEnabled.value = getTimeLimitEnabledPreference()
            KEY_TIME_LIMIT_BUDGETS -> _timeLimitBudgets.value = getTimeLimitBudgetsPreference()
            KEY_LIBRARY_SORT_OPTION -> _librarySortOption.value = getLibrarySortOptionPreference()
            KEY_LIBRARY_TAB -> _libraryTab.value = getLibraryTabPreference()
            KEY_LIBRARY_ARTIST_SORT -> _libraryArtistSort.value = prefs.getString(KEY_LIBRARY_ARTIST_SORT, null)
            KEY_LIBRARY_ALBUM_SORT -> _libraryAlbumSort.value = prefs.getString(KEY_LIBRARY_ALBUM_SORT, null)
            KEY_LIBRARY_PLAYLIST_SORT -> _libraryPlaylistSort.value = prefs.getString(KEY_LIBRARY_PLAYLIST_SORT, null)
            KEY_STANDBY_SUGGEST -> _standbySuggest.value = getStandbySuggestPreference()
            KEY_STANDBY_DIM -> _standbyDim.value = getStandbyDimPreference()
            KEY_LYRICS_CENTERED -> _lyricsCentered.value = getLyricsCenteredPreference()
            KEY_LYRICS_ROMANIZED -> _lyricsRomanized.value = getLyricsRomanizedPreference()
            in LYRICS_LOOK_KEYS -> _lyricsLook.value = readLyricsLook()
            KEY_SHOW_RECENT_SEARCHES -> _showRecentSearches.value = getShowRecentSearchesPreference()
            KEY_PLAYLIST_SWIPE_ENABLED -> _playlistSwipeEnabled.value = getPlaylistSwipeEnabledPreference()
            KEY_PLAYLIST_SWIPE_START_ACTION -> _playlistSwipeStartAction.value = getPlaylistSwipeStartActionPreference()
            KEY_PLAYLIST_SWIPE_END_ACTION -> _playlistSwipeEndAction.value = getPlaylistSwipeEndActionPreference()
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefChangeListener)
    }

    companion object {
        private const val PREFS_NAME = "ivor_music_theme_prefs"
        private const val KEY_THEME_MODE = "theme_mode_enum"
        private const val KEY_OLD_DARK_MODE = "dark_mode" // For migration
        private const val KEY_AMOLED_THEME = "amoled_theme"
        private const val KEY_COLOR_PALETTE = "color_palette"
        const val KEY_APP_ICON = "app_icon"
        const val DEFAULT_APP_ICON = "default"
        private const val KEY_PALETTE_STYLE = "palette_style"
        /** Default palette id: wallpaper-based dynamic color (Android 12+). */
        const val DEFAULT_COLOR_PALETTE = "dynamic"
        private const val KEY_AMBIENT_BACKGROUND = "ambient_background"
        private const val KEY_WAVEFORM_SEEK_BAR = "waveform_seek_bar"
        private const val KEY_PLAYER_ARTWORK_COLORS = "player_artwork_colors"
        private const val KEY_ARTWORK_COLORS_WHOLE_APP = "artwork_colors_whole_app"
        private const val KEY_MINI_PLAYER_PROGRESS = "mini_player_progress"
        private const val KEY_NAV_TAB_LABELS = "nav_tab_labels"
        private const val KEY_NAV_BAR_HIDES_ON_SCROLL = "nav_bar_hides_on_scroll"
        private const val KEY_HOME_GREETING = "home_top_bar_greeting"
        private const val KEY_SEARCH_OPENS_KEYBOARD = "search_opens_keyboard"
        private const val KEY_LIBRARY_HIDDEN_TABS = "library_hidden_tabs"
        private const val KEY_COVER_DOUBLE_TAP_SEEK = "cover_double_tap_seek"
        private const val KEY_EDITORIAL_ONE_ROW = "editorial_one_row"

        private const val KEY_MINI_PLAYER_BUTTONS = "mini_player_buttons"
        private const val KEY_MINI_PLAYER_COVER_TAP = "mini_player_cover_tap"
        private const val KEY_MINI_PLAYER_COVER_MOTION = "mini_player_cover_motion"
        private const val KEY_MINI_PLAYER_SWIPE_SKIP = "mini_player_swipe_skip"
        private const val KEY_MINI_PLAYER_SWIPE_DISMISS = "mini_player_swipe_dismiss"
        private const val KEY_MINI_PLAYER_SHRINK = "mini_player_shrink"
        private const val KEY_MINI_PLAYER_COLOR = "mini_player_color"
        private const val KEY_MINI_PLAYER_SECOND_LINE = "mini_player_second_line"
        private const val KEY_MINI_PLAYER_LONG_PRESS = "mini_player_long_press"
        private const val KEY_PLAYER_STYLE = "player_style"
        private const val KEY_SAVE_MUSIC_HISTORY = "save_music_history"

        /**
         * Live Updates (promoted ongoing notifications) are an Android 16 / API 36
         * feature. Below that the setting is meaningless and should not be shown.
         */
        val SUPPORTS_LIVE_UPDATES: Boolean =
            android.os.Build.VERSION.SDK_INT >= 36

        private const val KEY_LIVE_PLAYBACK_UPDATES = "live_playback_updates"

        /**
         * Fresh read for the media button receiver: whether a last-played song
         * is stored, which playback resumption falls back to when no queue was
         * saved.
         */
        fun hasLastPlayedSong(context: Context): Boolean =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LAST_SONG_URI, null)?.let(::deviceUri) != null

        private fun deviceUri(value: String): Uri? =
            Uri.parse(value).takeIf { it.scheme == "file" || it.scheme == "content" }

        /**
         * Fresh read for the playback service and its notification provider,
         * which run off a plain Context. This defaults to OFF because a Live
         * Update for playback is a persistent status bar chip for
         * the whole song, which is a lot of chrome to hand someone who did not
         * ask for it.
         */
        fun isLivePlaybackUpdatesEnabled(context: Context): Boolean =
            SUPPORTS_LIVE_UPDATES &&
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getBoolean(KEY_LIVE_PLAYBACK_UPDATES, false)
        private const val KEY_UI_SCALE = "ui_scale"
        private const val KEY_NON_EXPRESSIVE_NAVIGATION_BAR =
            "non_expressive_navigation_bar"
        private const val KEY_ROTATE_WITH_DEVICE = "rotate_with_device"
        private const val KEY_DRAW_BESIDE_CUTOUT = "draw_beside_cutout"

        /**
         * Static fresh read of the active palette id, for the playlist cover
         * generator. It runs when a playlist is created or renamed, long after
         * the Settings screen changed the palette through its own
         * ThemePreferences instance, and instance StateFlows do not cross.
         */
        fun currentColorPalette(context: Context): String =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_COLOR_PALETTE, DEFAULT_COLOR_PALETTE)
                ?: DEFAULT_COLOR_PALETTE

        private const val KEY_EXCLUDED_FOLDERS = "excluded_folders"
        private const val KEY_CROSSFADE_ENABLED = "crossfade_enabled"
        private const val KEY_CROSSFADE_AUTO = "crossfade_auto"
        private const val KEY_CROSSFADE_DURATION = "crossfade_duration"
        private const val KEY_PLAYBACK_SHUFFLE = "playback_shuffle"
        private const val KEY_PLAYBACK_REPEAT_MODE = "playback_repeat_mode"
        private const val KEY_PLAYBACK_SPEED = "playback_speed"
        private const val KEY_PITCH_CONTROL = "pitch_control_enabled"
        private const val KEY_PLAYBACK_PITCH = "playback_pitch_semitones"

        /** An octave either way: past that a voice is a cartoon, not a key change. */
        const val MIN_PITCH_SEMITONES = -12
        const val MAX_PITCH_SEMITONES = 12

        /** The pitch factor for a shift of [semitones], equal-tempered. */
        fun pitchFactor(semitones: Int): Float =
            Math.pow(2.0, semitones / 12.0).toFloat()
        private const val KEY_SLEEP_TIMER_ENDS_AT = "sleep_timer_ends_at"
        private const val KEY_SLEEP_TIMER_END_OF_TRACK = "sleep_timer_end_of_track"

        /**
         * Playback speed bounds for music, as a rate where 1f is the recorded
         * speed. The floor is Media3's, not a taste call: DefaultAudioSink
         * constrains PlaybackParameters to 0.1f..8f, so a smaller rate is
         * clamped by the sink while the player keeps reporting the value it
         * was given - the audio would run at 10% while the position clock
         * extrapolated at 5%, drifting the seek bar away from what is
         * audible. [verified September 2026 against media3 1.11.0 bytecode:
         * DefaultAudioSink.MIN_PLAYBACK_SPEED = 0.1f, applied through
         * Util.constrainValue in setPlaybackParameters.]
         */
        const val MIN_PLAYBACK_SPEED = 0.1f
        /** Media3's ceiling, from the same constrainValue call as the floor. */
        const val MAX_PLAYBACK_SPEED = 8f
        const val DEFAULT_PLAYBACK_SPEED = 1f

        private const val MIN_CROSSFADE_DURATION_MS = 1_000
        private const val MAX_CROSSFADE_DURATION_MS = 15_000
        private const val KEY_HAPTICS_LEVEL = "haptics_level"
        private const val KEY_OEM_FIX_ENABLED = "oem_fix_enabled"
        private const val KEY_MANUAL_SCAN_ENABLED = "manual_scan_enabled"
        private const val KEY_TIME_LIMIT_ENABLED = "time_limit_enabled"
        private const val KEY_TIME_LIMIT_BUDGETS = "time_limit_budgets"

        /** 5 hours a day, every day - the seed when the limiter is first enabled. */
        val DEFAULT_TIME_LIMIT_BUDGETS: Set<String> =
            (0..6).map { "$it=${AppTimeLimit.DEFAULT_DAILY_MINUTES}" }.toSet()

        private const val KEY_REPORT_VERBOSE_LOGS = "report_verbose_logs"

        private const val KEY_LIBRARY_SORT_OPTION = "library_sort_option"
        private const val KEY_LIBRARY_TAB = "library_tab"
        private const val KEY_LIBRARY_ARTIST_SORT = "library_artist_sort"
        private const val KEY_PLAYLIST_TRACK_SORT_PREFIX = "playlist_track_sort_"
        private const val KEY_LIBRARY_PLAYLIST_SORT = "library_playlist_sort"
        private const val KEY_LIBRARY_PLAYLIST_ORDER = "library_playlist_order"
        private const val KEY_LIBRARY_ALBUM_SORT = "library_album_sort"
        private const val KEY_STANDBY_SUGGEST = "standby_suggest_charging"
        private const val KEY_STANDBY_DIM = "standby_dim_idle"
        private const val KEY_STANDBY_FACE = "standby_face"
        private const val KEY_STANDBY_STACK_PREFIX = "standby_stack_"
        private const val KEY_STANDBY_LOOK_PREFIX = "standby_look_"
        private const val KEY_LYRICS_CENTERED = "lyrics_centered"
        private const val KEY_LYRICS_ROMANIZED = "lyrics_romanized"
        // The lyrics look (LyricsCustomization); stored values are the enums' ids.
        private const val KEY_LYRICS_LOOK_FONT = "lyrics_look_font"
        private const val KEY_LYRICS_LOOK_WEIGHT = "lyrics_look_weight"
        private const val KEY_LYRICS_LOOK_SIZE = "lyrics_look_size"
        private const val KEY_LYRICS_LOOK_SPACING = "lyrics_look_spacing"
        private const val KEY_LYRICS_LOOK_HIGHLIGHT = "lyrics_look_highlight"
        private const val KEY_LYRICS_LOOK_DIM = "lyrics_look_dim"
        private const val KEY_LYRICS_LOOK_BLUR = "lyrics_look_blur"
        private const val KEY_LYRICS_LOOK_WORD_MOTION = "lyrics_look_word_motion"
        private const val KEY_LYRICS_LOOK_GLOW = "lyrics_look_glow"
        private const val KEY_LYRICS_LOOK_SCROLL = "lyrics_look_scroll"
        private const val KEY_LYRICS_LOOK_REST = "lyrics_look_rest"
        private const val KEY_LYRICS_LOOK_DOTS = "lyrics_look_interlude_dots"
        private const val KEY_LYRICS_LOOK_DEPTH = "lyrics_look_depth_scale"
        private const val KEY_LYRICS_LOOK_UPPERCASE = "lyrics_look_uppercase"
        private const val KEY_LYRICS_LOOK_DUET = "lyrics_look_duet_sides"
        private val LYRICS_LOOK_KEYS = setOf(
            KEY_LYRICS_LOOK_FONT, KEY_LYRICS_LOOK_WEIGHT, KEY_LYRICS_LOOK_SIZE,
            KEY_LYRICS_LOOK_SPACING, KEY_LYRICS_LOOK_HIGHLIGHT, KEY_LYRICS_LOOK_DIM,
            KEY_LYRICS_LOOK_BLUR, KEY_LYRICS_LOOK_WORD_MOTION, KEY_LYRICS_LOOK_GLOW,
            KEY_LYRICS_LOOK_SCROLL, KEY_LYRICS_LOOK_REST, KEY_LYRICS_LOOK_DOTS,
            KEY_LYRICS_LOOK_DEPTH, KEY_LYRICS_LOOK_UPPERCASE, KEY_LYRICS_LOOK_DUET,
        )
        private const val KEY_SHOW_RECENT_SEARCHES = "show_recent_searches"
        private const val KEY_PLAYLIST_SWIPE_ENABLED = "playlist_swipe_enabled"
        private const val KEY_PLAYLIST_SWIPE_START_ACTION = "playlist_swipe_start_action"
        private const val KEY_PLAYLIST_SWIPE_END_ACTION = "playlist_swipe_end_action"

        /** Swipe actions a playlist row direction can take. "off" arms nothing. */
        const val PLAYLIST_SWIPE_ACTION_OFF = "off"
        const val PLAYLIST_SWIPE_ACTION_REMOVE = "remove"
        const val PLAYLIST_SWIPE_ACTION_PLAY = "play"
        const val PLAYLIST_SWIPE_ACTION_QUEUE = "queue"
        const val PLAYLIST_SWIPE_ACTION_OPTIONS = "options"

        /**
         * Fallback sort order for the Library's All tab. Mirrors the name of
         * LibrarySortOption.Title, which lives in the UI layer because it
         * carries an icon.
         */
        private const val LIBRARY_SORT_DEFAULT = "Title"

        /**
         * Fallback tab for the Library. Mirrors the name of LibraryTab.All,
         * which lives in the UI layer because it carries a label.
         */
        private const val LIBRARY_TAB_DEFAULT = "All"

        /**
         * Static fresh read for the orientation policy, which is applied from
         * MainActivity and must not trust a flow held by some other instance.
         */
        fun isRotateWithDevice(context: Context): Boolean =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_ROTATE_WITH_DEVICE, false)

        private const val KEY_LAST_SONG_ID = "last_song_id"
        private const val KEY_LAST_SONG_TITLE = "last_song_title"
        private const val KEY_LAST_SONG_ARTIST = "last_song_artist"
        private const val KEY_LAST_SONG_ALBUM = "last_song_album"
        private const val KEY_LAST_SONG_ARTWORK = "last_song_artwork"
        private const val KEY_LAST_SONG_DURATION = "last_song_duration"
        private const val KEY_LAST_SONG_URI = "last_song_uri"
        private const val KEY_LAST_SONG_ALBUM_ID = "last_song_album_id"
        private const val KEY_LAST_SONG_RELEASE_YEAR = "last_song_release_year"
        private const val KEY_LAST_SONG_RELEASE_TYPE = "last_song_release_type"
    }
    
    // --- Last Played Song ---
    
    /**
     * Save the last played song for restoration.
     */
    fun saveLastPlayedSong(song: Song) {
        val uri = song.uri ?: return
        if (song.source != SongSource.LOCAL || deviceUri(uri.toString()) == null) return
        prefs.edit()
            .putString(KEY_LAST_SONG_ID, song.id)
            .putString(KEY_LAST_SONG_TITLE, song.title)
            .putString(KEY_LAST_SONG_ARTIST, song.artist)
            .putString(KEY_LAST_SONG_ALBUM, song.album)
            .putString(KEY_LAST_SONG_ARTWORK, song.albumArtUri?.toString())
            .putLong(KEY_LAST_SONG_DURATION, song.duration)
            .putString(KEY_LAST_SONG_URI, uri.toString())
            .putString(KEY_LAST_SONG_ALBUM_ID, song.albumId)
            .putInt(KEY_LAST_SONG_RELEASE_YEAR, song.releaseYear ?: 0)
            .putString(KEY_LAST_SONG_RELEASE_TYPE, song.releaseType?.name)
            .apply()
    }
    
    /**
     * Get the last played song, or null if none.
     */
    fun getLastPlayedSong(): Song? {
        val id = prefs.getString(KEY_LAST_SONG_ID, null) ?: return null
        val uri = prefs.getString(KEY_LAST_SONG_URI, null)?.let(::deviceUri) ?: return null
        return Song(
            id = id,
            title = prefs.getString(KEY_LAST_SONG_TITLE, "Unknown") ?: "Unknown",
            artist = prefs.getString(KEY_LAST_SONG_ARTIST, "Unknown Artist") ?: "Unknown Artist",
            album = prefs.getString(KEY_LAST_SONG_ALBUM, "") ?: "",
            uri = uri,
            albumArtUri = prefs.getString(KEY_LAST_SONG_ARTWORK, null)?.let(::deviceUri),
            duration = prefs.getLong(KEY_LAST_SONG_DURATION, 0L),
            albumId = prefs.getString(KEY_LAST_SONG_ALBUM_ID, null),
            releaseYear = prefs.getInt(KEY_LAST_SONG_RELEASE_YEAR, 0).takeIf { it in 1900..2099 },
            releaseType = MusicReleaseType.entries.firstOrNull { it.name == prefs.getString(KEY_LAST_SONG_RELEASE_TYPE, null) },
            source = SongSource.LOCAL
        )
    }
    
    /**
     * Clear the last played song.
     */
    fun clearLastPlayedSong() {
        prefs.edit()
            .remove(KEY_LAST_SONG_ID)
            .remove(KEY_LAST_SONG_TITLE)
            .remove(KEY_LAST_SONG_ARTIST)
            .remove(KEY_LAST_SONG_ALBUM)
            .remove(KEY_LAST_SONG_ARTWORK)
            .remove(KEY_LAST_SONG_DURATION)
            .remove(KEY_LAST_SONG_URI)
            .remove(KEY_LAST_SONG_ALBUM_ID)
            .remove(KEY_LAST_SONG_RELEASE_YEAR)
            .remove(KEY_LAST_SONG_RELEASE_TYPE)
            .apply()
    }

    private fun getThemeModePreference(): ThemeMode {
        if (prefs.contains(KEY_THEME_MODE)) {
            val modeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
            return try {
                ThemeMode.valueOf(modeName ?: ThemeMode.SYSTEM.name)
            } catch (e: IllegalArgumentException) {
                ThemeMode.SYSTEM
            }
        }
        
        if (prefs.contains(KEY_OLD_DARK_MODE)) {
            val oldDarkMode = prefs.getBoolean(KEY_OLD_DARK_MODE, true)
            return if (oldDarkMode) ThemeMode.DARK else ThemeMode.LIGHT
        }
        
        return ThemeMode.SYSTEM
    }

    /**
     * Get the stored AMOLED theme preference. Defaults to false.
     */
    private fun getAmoledThemePreference(): Boolean {
        return prefs.getBoolean(KEY_AMOLED_THEME, false)
    }

    /**
     * Save AMOLED theme preference and update the flow.
     */
    fun setAmoledTheme(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AMOLED_THEME, enabled).apply()
        _amoledTheme.value = enabled
    }

    /**
     * Get the stored color palette id. Defaults to "dynamic" (wallpaper color)
     * to preserve the app's historical dynamic-color behavior.
     */
    private fun getColorPalettePreference(): String {
        return prefs.getString(KEY_COLOR_PALETTE, DEFAULT_COLOR_PALETTE) ?: DEFAULT_COLOR_PALETTE
    }

    private fun getPaletteStylePreference(): PaletteStyle =
        PaletteStyle.fromStorageId(prefs.getString(KEY_PALETTE_STYLE, null))

    fun setPaletteStyle(style: PaletteStyle) {
        prefs.edit().putString(KEY_PALETTE_STYLE, style.storageId).apply()
        _paletteStyle.value = style
    }

    fun setColorPalette(paletteId: String) {
        prefs.edit().putString(KEY_COLOR_PALETTE, paletteId).apply()
        _colorPalette.value = paletteId
    }

    fun getAppIconPreference(): String {
        return prefs.getString(KEY_APP_ICON, DEFAULT_APP_ICON) ?: DEFAULT_APP_ICON
    }

    fun setAppIcon(iconId: String) {
        prefs.edit().putString(KEY_APP_ICON, iconId).apply()
        _appIcon.value = iconId
    }

    /**
     * Get the stored ambient background preference. Defaults to true.
     */
    private fun getAmbientBackgroundPreference(): Boolean {
        return prefs.getBoolean(KEY_AMBIENT_BACKGROUND, true)
    }

    /**
     * Save theme mode preference and update the flow.
     */
    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    /**
     * Save ambient background preference and update the flow.
     */
    fun setAmbientBackground(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AMBIENT_BACKGROUND, enabled).apply()
        _ambientBackground.value = enabled
    }

    /**
     * Off by default: it changes the shape of the seek bar in every player style, and the
     * envelope behind it is only measured while it is on, so leaving it off costs nothing.
     */
    private fun getWaveformSeekBarPreference(): Boolean = prefs.getBoolean(KEY_WAVEFORM_SEEK_BAR, false)

    fun setWaveformSeekBar(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WAVEFORM_SEEK_BAR, enabled).apply()
        _waveformSeekBar.value = enabled
    }

    /** Expanded player buttons take their colors from the cover by default. */
    private fun getPlayerArtworkColorsPreference(): Boolean {
        return prefs.getBoolean(KEY_PLAYER_ARTWORK_COLORS, true)
    }

    /**
     * Save the album-art player colors preference and update the flow.
     */
    fun setPlayerArtworkColors(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PLAYER_ARTWORK_COLORS, enabled).apply()
        _playerArtworkColors.value = enabled
    }

    /**
     * How far album colours reach while they are on: the whole app in music
     * mode (the default), or the player and album pages only.
     *
     * The second half of a three-way choice whose first half is the switch
     * above (Off / Player / Whole app). Two booleans rather than one new
     * value so that everyone who had album colours off keeps them off, and
     * every existing reader of that switch still means what it meant.
     */
    private fun getArtworkColorsWholeAppPreference(): Boolean =
        prefs.getBoolean(KEY_ARTWORK_COLORS_WHOLE_APP, true)

    fun setArtworkColorsWholeApp(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ARTWORK_COLORS_WHOLE_APP, enabled).apply()
        _artworkColorsWholeApp.value = enabled
    }

    /**
     * Which of the mini player's two progress readouts are drawn. Read by the
     * pill and written by its Settings row through their own instances; the
     * flow follows the stored value across them.
     */
    private fun getMiniPlayerProgressPreference(): MiniPlayerProgress =
        MiniPlayerProgress.fromId(prefs.getString(KEY_MINI_PLAYER_PROGRESS, null))

    fun setMiniPlayerProgress(progress: MiniPlayerProgress) {
        prefs.edit().putString(KEY_MINI_PLAYER_PROGRESS, progress.id).apply()
        _miniPlayerProgress.value = progress
    }

    /**
     * The mini player's buttons, gestures and look, as one snapshot. Read by
     * the pill and by Home (which owns the bubble) and written by the Settings
     * page, each through its own instance.
     *
     * The buttons are a comma-separated list of ids. Nothing stored is the
     * default pair; an empty string is a deliberate choice of no buttons.
     */
    private fun readMiniPlayerCustomization(): MiniPlayerCustomization {
        val storedButtons = prefs.getString(KEY_MINI_PLAYER_BUTTONS, null)
        return MiniPlayerCustomization(
            buttons = storedButtons
                ?.split(',')
                ?.mapNotNull { MiniPlayerButton.fromId(it.trim()) }
                ?.distinct()
                ?: MiniPlayerCustomization.DEFAULT_BUTTONS,
            coverTap = MiniCoverTap.fromId(prefs.getString(KEY_MINI_PLAYER_COVER_TAP, null)),
            coverMotion = MiniCoverMotion.fromId(prefs.getString(KEY_MINI_PLAYER_COVER_MOTION, null)),
            swipeToSkip = prefs.getBoolean(KEY_MINI_PLAYER_SWIPE_SKIP, true),
            swipeToDismiss = prefs.getBoolean(KEY_MINI_PLAYER_SWIPE_DISMISS, true),
            shrink = MiniPlayerShrink.fromId(prefs.getString(KEY_MINI_PLAYER_SHRINK, null)),
            color = MiniPlayerColor.fromId(prefs.getString(KEY_MINI_PLAYER_COLOR, null)),
            secondLine = MiniSecondLine.fromId(prefs.getString(KEY_MINI_PLAYER_SECOND_LINE, null)),
            longPress = MiniLongPress.fromId(prefs.getString(KEY_MINI_PLAYER_LONG_PRESS, null)),
        )
    }

    fun setMiniPlayerCustomization(customization: MiniPlayerCustomization) {
        prefs.edit()
            .putString(KEY_MINI_PLAYER_BUTTONS, customization.orderedButtons.joinToString(",") { it.id })
            .putString(KEY_MINI_PLAYER_COVER_TAP, customization.coverTap.id)
            .putString(KEY_MINI_PLAYER_COVER_MOTION, customization.coverMotion.id)
            .putBoolean(KEY_MINI_PLAYER_SWIPE_SKIP, customization.swipeToSkip)
            .putBoolean(KEY_MINI_PLAYER_SWIPE_DISMISS, customization.swipeToDismiss)
            .putString(KEY_MINI_PLAYER_SHRINK, customization.shrink.id)
            .putString(KEY_MINI_PLAYER_COLOR, customization.color.id)
            .putString(KEY_MINI_PLAYER_SECOND_LINE, customization.secondLine.id)
            .putString(KEY_MINI_PLAYER_LONG_PRESS, customization.longPress.id)
            .apply()
        _miniPlayerCustomization.value = customization
    }
    
    /**
     * Toggle ambient background setting.
     */
    fun toggleAmbientBackground() {
        setAmbientBackground(!_ambientBackground.value)
    }
    
    /**
     * How Koda’s navigation bar behaves. Read by Home and
     * written by the Settings page, each through its own instance.
     */
    private fun readHomeNavigation(): HomeNavigationCustomization = HomeNavigationCustomization(
        tabLabels = NavTabLabels.fromId(prefs.getString(KEY_NAV_TAB_LABELS, null)),
        barHidesOnScroll = prefs.getBoolean(KEY_NAV_BAR_HIDES_ON_SCROLL, true),
        showGreeting = prefs.getBoolean(KEY_HOME_GREETING, true),
        searchOpensKeyboard = prefs.getBoolean(KEY_SEARCH_OPENS_KEYBOARD, true),
        hiddenLibraryTabs = prefs.getString(KEY_LIBRARY_HIDDEN_TABS, null).orEmpty()
            .split(',').filterTo(LinkedHashSet()) { it.isNotBlank() },
    )

    fun setHomeNavigation(customization: HomeNavigationCustomization) {
        prefs.edit()
            .putString(KEY_NAV_TAB_LABELS, customization.tabLabels.id)
            .putBoolean(KEY_NAV_BAR_HIDES_ON_SCROLL, customization.barHidesOnScroll)
            .putBoolean(KEY_HOME_GREETING, customization.showGreeting)
            .putBoolean(KEY_SEARCH_OPENS_KEYBOARD, customization.searchOpensKeyboard)
            .putString(KEY_LIBRARY_HIDDEN_TABS, customization.hiddenLibraryTabs.joinToString(","))
            .apply()
        _homeNavigation.value = customization
    }

    /**
     * Get the stored player style preference. Defaults to EDITORIAL.
     *
     * The fallback in the catch is the same constant as the default on purpose:
     * an unreadable stored value should land where a fresh install does, not on
     * a different style than the one someone who never chose would get.
     */
    private fun getPlayerStylePreference(): PlayerStyle {
        val styleName = prefs.getString(KEY_PLAYER_STYLE, PlayerStyle.EDITORIAL.name)
        return try {
            PlayerStyle.valueOf(styleName ?: PlayerStyle.EDITORIAL.name)
        } catch (e: IllegalArgumentException) {
            PlayerStyle.EDITORIAL
        }
    }
    
    /**
     * Save player style preference and update the flow.
     */
    fun setPlayerStyle(style: PlayerStyle) {
        prefs.edit().putString(KEY_PLAYER_STYLE, style.name).apply()
        _playerStyle.value = style
    }
    
    /**
     * Whether songs that play are written to the local listening history.
     *
     * Used by the listening history screen and the Library’s "Most played" sort.
     */
    private fun getSaveMusicHistoryPreference(): Boolean {
        return prefs.getBoolean(KEY_SAVE_MUSIC_HISTORY, true)
    }

    /**
     * Fresh read for playback, which uses a different instance from Settings.
     */
    fun isSaveMusicHistoryEnabled(): Boolean = getSaveMusicHistoryPreference()

    fun setSaveMusicHistory(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SAVE_MUSIC_HISTORY, enabled).apply()
        _saveMusicHistory.value = enabled
    }

    /**
     * Whether music playback may ask to be promoted to a Live Update. Off by
     * default - see [isLivePlaybackUpdatesEnabled] - and inert below API 36.
     */
    private fun getLivePlaybackUpdatesPreference(): Boolean {
        return SUPPORTS_LIVE_UPDATES && prefs.getBoolean(KEY_LIVE_PLAYBACK_UPDATES, false)
    }

    fun setLivePlaybackUpdates(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LIVE_PLAYBACK_UPDATES, enabled).apply()
        _livePlaybackUpdates.value = enabled && SUPPORTS_LIVE_UPDATES
    }

    // ---------------- Bug reporting ----------------

    /**
     * Whether the bug reporter's log filter offers "everything" (debug-level
     * lines) or stops at warnings.
     */
    fun getReportVerboseLogs(): Boolean = prefs.getBoolean(KEY_REPORT_VERBOSE_LOGS, false)

    fun setReportVerboseLogs(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REPORT_VERBOSE_LOGS, enabled).apply()
    }

    private fun getUiScalePreference(): Float =
        uiScaleFromStored(prefs.all[KEY_UI_SCALE])

    /**
     * Save the interface scale and update the flow.
     *
     * Coerced on the way in as well as on the way out: the slider is the only
     * writer today, but a restored backup carries whatever the device that
     * wrote it allowed, and a value outside the range would reach
     * [androidx.compose.ui.unit.Density] unchecked.
     */
    fun setUiScale(scale: Float) {
        val safeScale = scale.coerceIn(UI_SCALE_MIN, UI_SCALE_MAX)
        prefs.edit().putFloat(KEY_UI_SCALE, safeScale).apply()
        _uiScale.value = safeScale
    }

    private fun getNonExpressiveNavigationBarPreference(): Boolean {
        return prefs.getBoolean(KEY_NON_EXPRESSIVE_NAVIGATION_BAR, false)
    }

    /**
     * Opt into Material 3's standard non-expressive navigation bar. The existing
     * expressive floating toolbar remains the default for new and upgrading
     * users, and this preference intentionally is not part of onboarding.
     */
    fun setNonExpressiveNavigationBar(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NON_EXPRESSIVE_NAVIGATION_BAR, enabled).apply()
        _nonExpressiveNavigationBar.value = enabled
    }

    /**
     * Whether a phone turns the app with the device. Off by default so an
     * upgrading install stays portrait as it always was; large screens rotate
     * regardless (see `ui/theme/WindowLayout.kt`), because Android 16 ignores
     * orientation locks there anyway and a tablet held sideways is its normal
     * posture rather than an accident. The system rotation lock still wins.
     */
    private fun getRotateWithDevicePreference(): Boolean =
        prefs.getBoolean(KEY_ROTATE_WITH_DEVICE, false)

    fun setRotateWithDevice(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ROTATE_WITH_DEVICE, enabled).apply()
        _rotateWithDevice.value = enabled
    }

    /**
     * Touch feedback intensity for the whole app - one of the values
     * [com.ivor.ivormusic.util.HapticsLevel] writes via [toPref]. Every
     * haptic in the app routes through it, so this is the single switch.
     */
    private fun getHapticsLevelPreference(): String =
        prefs.getString(KEY_HAPTICS_LEVEL, com.ivor.ivormusic.util.HapticsLevel.DEFAULT)
            ?: com.ivor.ivormusic.util.HapticsLevel.DEFAULT

    fun setHapticsLevel(value: String) {
        prefs.edit().putString(KEY_HAPTICS_LEVEL, value).apply()
        _hapticsLevel.value = value
    }

    /**
     * Get the stored excluded folders preference. Defaults to empty set.
     */
    private fun getExcludedFoldersPreference(): Set<String> {
        return prefs.getStringSet(KEY_EXCLUDED_FOLDERS, emptySet()) ?: emptySet()
    }
    
    /**
     * Save excluded folders preference and update the flow.
     */
    fun setExcludedFolders(folders: Set<String>) {
        prefs.edit().putStringSet(KEY_EXCLUDED_FOLDERS, folders).apply()
        _excludedFolders.value = folders
    }
    
    /**
     * Add a folder to the excluded list.
     */
    fun addExcludedFolder(folderPath: String) {
        val current = _excludedFolders.value.toMutableSet()
        current.add(folderPath)
        setExcludedFolders(current)
    }
    
    fun removeExcludedFolder(folderPath: String) {
        val current = _excludedFolders.value.toMutableSet()
        current.remove(folderPath)
        setExcludedFolders(current)
    }
    
    // --- Pitch ---

    /** Fresh read: whether the pitch control is offered, and so whether a stored pitch applies. */
    fun isPitchControlEnabled(): Boolean = prefs.getBoolean(KEY_PITCH_CONTROL, false)

    /**
     * Turning the control off also puts the pitch back to normal: a shift the
     * listener can no longer see or undo would sound like a broken song.
     */
    fun setPitchControlEnabled(enabled: Boolean) {
        prefs.edit().apply {
            putBoolean(KEY_PITCH_CONTROL, enabled)
            if (!enabled) putInt(KEY_PLAYBACK_PITCH, 0)
        }.apply()
        _pitchControlEnabled.value = enabled
    }

    /** The stored pitch shift in semitones, whether or not the control is on. */
    fun getPlaybackPitchSemitones(): Int =
        prefs.getInt(KEY_PLAYBACK_PITCH, 0).coerceIn(MIN_PITCH_SEMITONES, MAX_PITCH_SEMITONES)

    fun setPlaybackPitchSemitones(semitones: Int) {
        prefs.edit()
            .putInt(KEY_PLAYBACK_PITCH, semitones.coerceIn(MIN_PITCH_SEMITONES, MAX_PITCH_SEMITONES))
            .apply()
    }

    // --- Crossfade Settings ---

    private fun getCrossfadeEnabledPreference(): Boolean {
        return prefs.getBoolean(KEY_CROSSFADE_ENABLED, true)
    }
    
    fun setCrossfadeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CROSSFADE_ENABLED, enabled).apply()
        _crossfadeEnabled.value = enabled
    }
    
    fun toggleCrossfadeEnabled() {
        setCrossfadeEnabled(!_crossfadeEnabled.value)
    }

    private fun getCrossfadeAutoPreference(): Boolean {
        return prefs.getBoolean(KEY_CROSSFADE_AUTO, true)
    }

    fun setCrossfadeAuto(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CROSSFADE_AUTO, enabled).apply()
        _crossfadeAuto.value = enabled
    }
    
    private fun getCrossfadeDurationPreference(): Int {
        return prefs.getInt(KEY_CROSSFADE_DURATION, 3000)
            .coerceIn(MIN_CROSSFADE_DURATION_MS, MAX_CROSSFADE_DURATION_MS)
    }
    
    fun setCrossfadeDuration(durationMs: Int) {
        val bounded = durationMs.coerceIn(MIN_CROSSFADE_DURATION_MS, MAX_CROSSFADE_DURATION_MS)
        prefs.edit().putInt(KEY_CROSSFADE_DURATION, bounded).apply()
        _crossfadeDurationMs.value = bounded
    }

    // --- Durable playback modes ---

    fun isPlaybackShuffleEnabled(): Boolean = prefs.getBoolean(KEY_PLAYBACK_SHUFFLE, false)

    fun setPlaybackShuffle(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PLAYBACK_SHUFFLE, enabled).apply()
    }

    fun getPlaybackRepeatMode(): Int = prefs.getInt(
        KEY_PLAYBACK_REPEAT_MODE,
        androidx.media3.common.Player.REPEAT_MODE_OFF
    ).takeIf {
        it == androidx.media3.common.Player.REPEAT_MODE_OFF ||
            it == androidx.media3.common.Player.REPEAT_MODE_ONE ||
            it == androidx.media3.common.Player.REPEAT_MODE_ALL
    } ?: androidx.media3.common.Player.REPEAT_MODE_OFF

    fun setPlaybackRepeatMode(mode: Int) {
        prefs.edit().putInt(KEY_PLAYBACK_REPEAT_MODE, mode).apply()
    }

    /**
     * The music playback rate, shared by both crossfade engines. Read fresh by
     * MusicService rather than collected: it is written from the player's
     * overflow sheet through the UI's own ThemePreferences instance, and the
     * service applies the live value from the session command that carries it.
     */
    fun getPlaybackSpeed(): Float =
        prefs.getFloat(KEY_PLAYBACK_SPEED, DEFAULT_PLAYBACK_SPEED)
            .coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)

    fun setPlaybackSpeed(speed: Float) {
        prefs.edit()
            .putFloat(
                KEY_PLAYBACK_SPEED,
                speed.coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)
            )
            .apply()
    }

    fun getSleepTimerEndsAt(): Long = prefs.getLong(KEY_SLEEP_TIMER_ENDS_AT, 0L)

    fun isSleepTimerEndOfTrack(): Boolean =
        prefs.getBoolean(KEY_SLEEP_TIMER_END_OF_TRACK, false)

    fun saveSleepTimer(endsAt: Long, endOfTrack: Boolean) {
        prefs.edit()
            .putLong(KEY_SLEEP_TIMER_ENDS_AT, endsAt)
            .putBoolean(KEY_SLEEP_TIMER_END_OF_TRACK, endOfTrack)
            .apply()
    }

    fun clearSleepTimer() {
        prefs.edit()
            .remove(KEY_SLEEP_TIMER_ENDS_AT)
            .remove(KEY_SLEEP_TIMER_END_OF_TRACK)
            .apply()
    }

    private fun getOemFixEnabledPreference(): Boolean {
        return prefs.getBoolean(KEY_OEM_FIX_ENABLED, false)
    }

    fun setOemFixEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OEM_FIX_ENABLED, enabled).apply()
        _oemFixEnabled.value = enabled
    }

    private fun getManualScanEnabledPreference(): Boolean {
        return prefs.getBoolean(KEY_MANUAL_SCAN_ENABLED, false)
    }

    fun setManualScanEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MANUAL_SCAN_ENABLED, enabled).apply()
        _manualScanEnabled.value = enabled
    }

    // ---------------- Daily time limit ----------------
    //
    // The enforcement side (usage accrual, lock evaluation) lives in
    // [AppTimeLimit]; this is only where the user's choices are kept.

    private fun getTimeLimitEnabledPreference(): Boolean =
        prefs.getBoolean(KEY_TIME_LIMIT_ENABLED, false)

    /** Fresh read for the activity's lock ticker deciding at tick time. */
    fun isTimeLimitEnabled(): Boolean = getTimeLimitEnabledPreference()

    fun setTimeLimitEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TIME_LIMIT_ENABLED, enabled).apply()
        _timeLimitEnabled.value = enabled
    }

    /**
     * Per-weekday budgets as "day=minutes" entries, day 0 = Monday .. 6 =
     * Sunday. A day absent from the set, or stored 0, means unlimited.
     */
    private fun getTimeLimitBudgetsPreference(): Set<String> {
        val stored = prefs.getStringSet(KEY_TIME_LIMIT_BUDGETS, null)
        return stored ?: DEFAULT_TIME_LIMIT_BUDGETS
    }

    fun getTimeLimitBudgets(): Set<String> = getTimeLimitBudgetsPreference()

    fun setTimeLimitBudgets(budgets: Set<String>) {
        val canonical = AppTimeLimit.parseBudgets(budgets)
            .map { (day, minutes) -> "$day=$minutes" }
            .toSet()
        prefs.edit().putStringSet(KEY_TIME_LIMIT_BUDGETS, canonical).apply()
        _timeLimitBudgets.value = canonical
    }

    /** Replace one weekday's value without leaving an ambiguous duplicate entry. */
    fun setTimeLimitBudget(day: Int, minutes: Int) {
        require(day in 0..6) { "Weekday must be in 0..6" }
        require(minutes >= 0) { "Budget cannot be negative" }
        val updated = AppTimeLimit.parseBudgets(getTimeLimitBudgetsPreference()).toMutableMap()
        updated[day] = minutes
        setTimeLimitBudgets(updated.map { (storedDay, storedMinutes) ->
            "$storedDay=$storedMinutes"
        }.toSet())
    }

    /** One budget applied to all seven days - the onboarding preset path. */
    fun setAllTimeLimitBudgets(minutesPerDay: Int) {
        setTimeLimitBudgets((0..6).map { "$it=$minutesPerDay" }.toSet())
    }

    /**
     * Get the stored Library sort order, held as a LibrarySortOption name.
     * The caller maps it back to the enum and is responsible for the unknown
     * case, so a sort option dropped in a later version degrades to the
     * default instead of throwing on launch.
     */
    private fun getLibrarySortOptionPreference(): String {
        return prefs.getString(KEY_LIBRARY_SORT_OPTION, LIBRARY_SORT_DEFAULT)
            ?: LIBRARY_SORT_DEFAULT
    }

    /**
     * Save the Library sort order and update the flow. Pass a
     * LibrarySortOption name; existing constants are frozen, since renaming
     * one would silently reset every user's stored choice.
     */
    fun setLibrarySortOption(optionName: String) {
        prefs.edit().putString(KEY_LIBRARY_SORT_OPTION, optionName).apply()
        _librarySortOption.value = optionName
    }

    /**
     * Get the open Library tab, held as a LibraryTab name. Same contract as
     * the sort order: the caller maps it back to the enum and owns the unknown
     * case, so a tab dropped in a later version degrades to All rather than
     * throwing on launch.
     */
    private fun getLibraryTabPreference(): String {
        return prefs.getString(KEY_LIBRARY_TAB, LIBRARY_TAB_DEFAULT) ?: LIBRARY_TAB_DEFAULT
    }

    /**
     * Save the open Library tab and update the flow. Pass a LibraryTab name;
     * existing constants are frozen, since renaming one would silently reset
     * every user's stored choice.
     */
    fun setLibraryTab(tabName: String) {
        prefs.edit().putString(KEY_LIBRARY_TAB, tabName).apply()
        _libraryTab.value = tabName
    }

    /** Pass a LibraryGroupSort name; the constants are frozen like the other sorts. */
    fun setLibraryArtistSort(sortName: String) {
        prefs.edit().putString(KEY_LIBRARY_ARTIST_SORT, sortName).apply()
        _libraryArtistSort.value = sortName
    }

    fun setLibraryAlbumSort(sortName: String) {
        prefs.edit().putString(KEY_LIBRARY_ALBUM_SORT, sortName).apply()
        _libraryAlbumSort.value = sortName
    }

    fun setLibraryPlaylistSort(sortName: String) {
        prefs.edit().putString(KEY_LIBRARY_PLAYLIST_SORT, sortName).apply()
        _libraryPlaylistSort.value = sortName
    }

    private fun readLibraryPlaylistOrder(): List<String> {
        val stored = prefs.getString(KEY_LIBRARY_PLAYLIST_ORDER, null) ?: return emptyList()
        return try {
            val ids = org.json.JSONArray(stored)
            List(ids.length()) { ids.getString(it) }
        } catch (e: org.json.JSONException) {
            emptyList()
        }
    }

    /** Puts [ids] first, in that order, and keeps every id not listed after them. */
    fun setLibraryPlaylistOrder(ids: List<String>) {
        val order = (ids + _libraryPlaylistOrder.value).distinct()
        prefs.edit().putString(KEY_LIBRARY_PLAYLIST_ORDER, org.json.JSONArray(order).toString()).apply()
        _libraryPlaylistOrder.value = order
    }

    /**
     * How one playlist's tracks are shown, kept per playlist the way other
     * players keep it: "Name:asc" or "Name:desc", a PlaylistTrackSort name and
     * a direction, both frozen. Null for a playlist never sorted, which shows
     * its own order. Read once when the page opens, so no flow; in this store
     * so backups carry it with the other sorts.
     */
    fun getPlaylistTrackSort(playlistId: String): String? =
        prefs.getString(KEY_PLAYLIST_TRACK_SORT_PREFIX + playlistId, null)

    /** Null clears it, so a playlist put back in its own order leaves no key. */
    fun setPlaylistTrackSort(playlistId: String, value: String?) {
        prefs.edit().apply {
            if (value == null) remove(KEY_PLAYLIST_TRACK_SORT_PREFIX + playlistId)
            else putString(KEY_PLAYLIST_TRACK_SORT_PREFIX + playlistId, value)
        }.apply()
    }

    private fun getStandbySuggestPreference(): Boolean =
        prefs.getBoolean(KEY_STANDBY_SUGGEST, true)

    fun setStandbySuggest(suggest: Boolean) {
        prefs.edit().putBoolean(KEY_STANDBY_SUGGEST, suggest).apply()
        _standbySuggest.value = suggest
    }

    private fun getStandbyDimPreference(): Boolean =
        prefs.getBoolean(KEY_STANDBY_DIM, true)

    fun setStandbyDim(dim: Boolean) {
        prefs.edit().putBoolean(KEY_STANDBY_DIM, dim).apply()
        _standbyDim.value = dim
    }

    /**
     * Standby's chosen face and what each widget stack was last left on, by
     * stored id (`StandbyFace.id`, `StandbyWidget.id`: frozen). Read once
     * when Standby opens and written as the listener swipes, so no flow.
     */
    fun getStandbyFace(): String? = prefs.getString(KEY_STANDBY_FACE, null)

    fun setStandbyFace(id: String) {
        prefs.edit().putString(KEY_STANDBY_FACE, id).apply()
    }

    /** One of Standby's look choices (clock style, colour, background), by frozen id. */
    fun getStandbyLook(key: String): String? = prefs.getString("$KEY_STANDBY_LOOK_PREFIX$key", null)

    fun setStandbyLook(key: String, id: String) {
        prefs.edit().putString("$KEY_STANDBY_LOOK_PREFIX$key", id).apply()
    }

    fun getStandbyStackWidget(stack: Int): String? = prefs.getString("$KEY_STANDBY_STACK_PREFIX$stack", null)

    fun setStandbyStackWidget(stack: Int, id: String) {
        prefs.edit().putString("$KEY_STANDBY_STACK_PREFIX$stack", id).apply()
    }

    private fun getLyricsCenteredPreference(): Boolean =
        prefs.getBoolean(KEY_LYRICS_CENTERED, false)

    fun setLyricsCentered(centered: Boolean) {
        prefs.edit().putBoolean(KEY_LYRICS_CENTERED, centered).apply()
        _lyricsCentered.value = centered
    }

    private fun getLyricsRomanizedPreference(): Boolean =
        prefs.getBoolean(KEY_LYRICS_ROMANIZED, false)

    fun setLyricsRomanized(romanized: Boolean) {
        prefs.edit().putBoolean(KEY_LYRICS_ROMANIZED, romanized).apply()
        _lyricsRomanized.value = romanized
    }

    private fun readLyricsLook(): LyricsCustomization {
        val defaults = LyricsCustomization.Default
        return LyricsCustomization(
            font = LyricsFont.fromId(prefs.getString(KEY_LYRICS_LOOK_FONT, null)),
            weight = LyricsWeight.fromId(prefs.getString(KEY_LYRICS_LOOK_WEIGHT, null)),
            size = LyricsTextSize.fromId(prefs.getString(KEY_LYRICS_LOOK_SIZE, null)),
            spacing = LyricsLineSpacing.fromId(prefs.getString(KEY_LYRICS_LOOK_SPACING, null)),
            highlight = LyricsHighlight.fromId(prefs.getString(KEY_LYRICS_LOOK_HIGHLIGHT, null)),
            dim = LyricsDim.fromId(prefs.getString(KEY_LYRICS_LOOK_DIM, null)),
            blur = prefs.getBoolean(KEY_LYRICS_LOOK_BLUR, defaults.blur),
            wordMotion = prefs.getBoolean(KEY_LYRICS_LOOK_WORD_MOTION, defaults.wordMotion),
            glow = prefs.getBoolean(KEY_LYRICS_LOOK_GLOW, defaults.glow),
            scroll = LyricsScroll.fromId(prefs.getString(KEY_LYRICS_LOOK_SCROLL, null)),
            rest = LyricsRestPosition.fromId(prefs.getString(KEY_LYRICS_LOOK_REST, null)),
            interludeDots = prefs.getBoolean(KEY_LYRICS_LOOK_DOTS, defaults.interludeDots),
            depthScale = prefs.getBoolean(KEY_LYRICS_LOOK_DEPTH, defaults.depthScale),
            uppercase = prefs.getBoolean(KEY_LYRICS_LOOK_UPPERCASE, defaults.uppercase),
            duetSides = prefs.getBoolean(KEY_LYRICS_LOOK_DUET, defaults.duetSides),
        )
    }

    fun setLyricsLook(look: LyricsCustomization) {
        prefs.edit()
            .putString(KEY_LYRICS_LOOK_FONT, look.font.id)
            .putString(KEY_LYRICS_LOOK_WEIGHT, look.weight.id)
            .putString(KEY_LYRICS_LOOK_SIZE, look.size.id)
            .putString(KEY_LYRICS_LOOK_SPACING, look.spacing.id)
            .putString(KEY_LYRICS_LOOK_HIGHLIGHT, look.highlight.id)
            .putString(KEY_LYRICS_LOOK_DIM, look.dim.id)
            .putBoolean(KEY_LYRICS_LOOK_BLUR, look.blur)
            .putBoolean(KEY_LYRICS_LOOK_WORD_MOTION, look.wordMotion)
            .putBoolean(KEY_LYRICS_LOOK_GLOW, look.glow)
            .putString(KEY_LYRICS_LOOK_SCROLL, look.scroll.id)
            .putString(KEY_LYRICS_LOOK_REST, look.rest.id)
            .putBoolean(KEY_LYRICS_LOOK_DOTS, look.interludeDots)
            .putBoolean(KEY_LYRICS_LOOK_DEPTH, look.depthScale)
            .putBoolean(KEY_LYRICS_LOOK_UPPERCASE, look.uppercase)
            .putBoolean(KEY_LYRICS_LOOK_DUET, look.duetSides)
            .apply()
        _lyricsLook.value = look
    }

    private fun getShowRecentSearchesPreference(): Boolean =
        prefs.getBoolean(KEY_SHOW_RECENT_SEARCHES, true)

    fun setShowRecentSearches(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_RECENT_SEARCHES, show).apply()
        _showRecentSearches.value = show
    }

    private fun getPlaylistSwipeEnabledPreference(): Boolean =
        prefs.getBoolean(KEY_PLAYLIST_SWIPE_ENABLED, true)

    fun setPlaylistSwipeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PLAYLIST_SWIPE_ENABLED, enabled).apply()
        _playlistSwipeEnabled.value = enabled
    }

    private fun getPlaylistSwipeStartActionPreference(): String =
        prefs.getString(KEY_PLAYLIST_SWIPE_START_ACTION, PLAYLIST_SWIPE_ACTION_PLAY)
            ?: PLAYLIST_SWIPE_ACTION_PLAY

    fun setPlaylistSwipeStartAction(action: String) {
        prefs.edit().putString(KEY_PLAYLIST_SWIPE_START_ACTION, action).apply()
        _playlistSwipeStartAction.value = action
    }

    private fun getPlaylistSwipeEndActionPreference(): String =
        prefs.getString(KEY_PLAYLIST_SWIPE_END_ACTION, PLAYLIST_SWIPE_ACTION_REMOVE)
            ?: PLAYLIST_SWIPE_ACTION_REMOVE

    fun setPlaylistSwipeEndAction(action: String) {
        prefs.edit().putString(KEY_PLAYLIST_SWIPE_END_ACTION, action).apply()
        _playlistSwipeEndAction.value = action
    }
}

/* ------------------------------------------------------------------ */
/* Interface scale                                                     */
/* ------------------------------------------------------------------ */

/**
 * How far the whole interface may shrink, matching the smallest stop on the
 * platform's own Display size control. It is a floor rather than a preference:
 * the scale multiplies every dp in the app, so 0.85 already takes a 48dp touch
 * target down to the physical size of 40.8dp, and going further would put the
 * app's controls under the minimum a finger can reliably hit. Someone who
 * needs smaller still can stack the system Display size setting underneath,
 * which is their explicit choice rather than one Koda made for them.
 */
const val UI_SCALE_MIN = 0.85f

const val UI_SCALE_DEFAULT = 1f

/**
 * The ceiling is deliberately nearer the default than the floor is. Growing
 * the interface is what the system font and display size settings already do
 * well, and Koda's layouts have far less slack upward.
 */
const val UI_SCALE_MAX = 1.15f

/** The stops the slider snaps to, and the only values ever written. */
val UI_SCALE_STEPS: List<Float> =
    listOf(0.85f, 0.90f, 0.95f, 1.00f, 1.05f, 1.10f, 1.15f)

/**
 * Read the stored scale, tolerating anything. Kept outside SharedPreferences
 * so it is deterministic and unit-testable without an Android Context.
 */
internal fun uiScaleFromStored(stored: Any?): Float = when (stored) {
    is Number -> stored.toFloat()
    else -> UI_SCALE_DEFAULT
}.coerceIn(UI_SCALE_MIN, UI_SCALE_MAX)

/** Snaps an arbitrary slider position onto the nearest stop. */
fun nearestUiScaleStep(value: Float): Float =
    UI_SCALE_STEPS.minByOrNull { kotlin.math.abs(it - value) } ?: UI_SCALE_DEFAULT

/**
 * Player UI Style options
 */
enum class PlayerStyle {
    /** Classic button-based player with play/pause/next/previous controls */
    CLASSIC,
    /** Gesture-based carousel player with swipe navigation */
    GESTURE,
    /** Two-tone magazine player with die-cut art and a word-pill transport */
    EDITORIAL,
    /** Kinetic type player where the title itself is the progress display */
    POSTER,
    /** Squish grid of flat tonal tiles with press physics */
    BENTO,
    /** Die-cut sticker with drag, peel and squash-and-stretch physics */
    STICKER,
    /** Living hero shape that cycles organic cuts while playing */
    MORPH,
    /** Rotary instrument: a tick-ring dial spun to scrub */
    DIAL,
    /** Full-bleed artwork over a tonal deck with an oversized play disc */
    HERO,
    /** A layout the user built themselves (`data/playerlayout/`) */
    CUSTOM
}
