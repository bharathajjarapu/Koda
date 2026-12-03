package com.ivor.ivormusic.ui.settings
import com.ivor.ivormusic.R

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivor.ivormusic.ui.components.SearchEmptyState
import com.ivor.ivormusic.ui.components.SearchField
import com.ivor.ivormusic.util.MatchField
import com.ivor.ivormusic.util.fuzzyScore

/**
 * Settings search.
 *
 * The screen carries about fifty individual settings, and people do not know
 * what they are called - they know what they want. So the index carries
 * synonyms alongside each title ("offline" finds Local Only, "battery" finds
 * the OEM fix, "data saver" finds music quality), and the matcher tolerates
 * partial words, transposed words and typos rather than demanding the exact
 * string.
 *
 * Each entry owns an [action] instead of just a destination, so results that
 * are really a picker (music quality, subscribe target) can open that picker
 * directly rather than dropping you on a page to hunt for the row.
 */
internal data class SettingsSearchEntry(
    val id: String,
    val title: String,
    /** Where it lives, shown under the result so the location is learnable. */
    val category: String,
    val icon: ImageVector,
    /** Extra words people actually type. Never shown. */
    val keywords: List<String> = emptyList(),
    val action: () -> Unit
)

/* ------------------------------------------------------------------ */
/* Matching                                                            */
/* ------------------------------------------------------------------ */

/**
 * Scores a whole query against an entry, or null when it does not match.
 *
 * The matcher itself lives in [com.ivor.ivormusic.util.fuzzyScore], shared
 * with channel search. All that belongs here is the weighting: a title hit is
 * worth far more than the same hit in a synonym, and a synonym more than the
 * page it happens to sit on.
 */
internal fun scoreSettingsEntry(query: String, entry: SettingsSearchEntry): Int? =
    fuzzyScore(
        query,
        MatchField(entry.title, weight = 3),
        MatchField(entry.keywords.joinToString(" "), weight = 2),
        MatchField(entry.category, weight = 1)
    )

/** Best matches first, capped so the list stays scannable. */
internal fun searchSettings(
    query: String,
    entries: List<SettingsSearchEntry>,
    limit: Int = 12
): List<SettingsSearchEntry> {
    if (query.isBlank()) return emptyList()
    return entries
        .mapNotNull { entry -> scoreSettingsEntry(query, entry)?.let { entry to it } }
        .sortedByDescending { it.second }
        .take(limit)
        .map { it.first }
}

/* ------------------------------------------------------------------ */
/* The index                                                           */
/* ------------------------------------------------------------------ */

/**
 * Every setting the screen owns, with the words people reach for.
 *
 * The synonym lists are the working part. "Battery" is the word for the OEM
 * fix, "offline" is the word for Local Only, "bitrate" is the word for music
 * quality - none of those appear in the titles.
 */
@Composable
internal fun buildSettingsSearchIndex(
    onOpenPage: (SettingsPage) -> Unit,
    onShowAbout: () -> Unit,
    onOpenFolderExclusion: () -> Unit,
    onNavigateToColorPalette: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onNavigateToReportBug: () -> Unit,
    onNavigateToTimeLimit: () -> Unit,
    supportsLiveUpdates: Boolean
): List<SettingsSearchEntry> = buildList {
    fun entry(
        id: String,
        title: String,
        category: String,
        icon: ImageVector,
        keywords: List<String>,
        action: () -> Unit
    ) = add(SettingsSearchEntry(id, title, category, icon, keywords, action))

    val playbackCategory = stringResource(R.string.sp_playback)
    val profilesCategory = stringResource(R.string.profiles_title)

    entry(
        "profiles", profilesCategory, stringResource(R.string.settings_title), Icons.Rounded.ManageAccounts,
        listOf("profile", "switch profile", "rename profile", "remove profile", "delete profile")
    ) { onOpenPage(SettingsPage.ACCOUNT) }
    entry(
        "add_device_profile", stringResource(R.string.add_device_profile), profilesCategory, Icons.Rounded.ManageAccounts,
        listOf("new profile", "local profile", "create profile")
    ) { onOpenPage(SettingsPage.ACCOUNT) }
    entry(
        "incognito", stringResource(R.string.incognito_title), profilesCategory, Icons.Rounded.VisibilityOff,
        listOf("privacy", "private session", "pause history", "listening history", "search history")
    ) { onOpenPage(SettingsPage.ACCOUNT) }

    entry(
        "lyrics_appearance", stringResource(R.string.lyrics_look_title), stringResource(R.string.settings_customization), Icons.Rounded.MusicNote,
        listOf("lyric font", "weight", "text size", "line spacing", "case", "karaoke", "accent", "dim", "blur", "glow", "cascade", "scroll", "instrumental", "duet")
    ) { onOpenPage(SettingsPage.LYRICS_APPEARANCE) }
    entry(
        "lyrics_alignment", stringResource(R.string.lyrics_alignment), stringResource(R.string.lyrics_settings_title), Icons.Rounded.MusicNote,
        listOf("lyrics", "align", "alignment", "left", "centre", "center", "centered", "justify", "layout")
    ) { onOpenPage(SettingsPage.LYRICS_APPEARANCE) }
    entry(
        "lyrics_romanized", stringResource(R.string.lyrics_romanized), stringResource(R.string.lyrics_settings_title), Icons.Rounded.MusicNote,
        listOf("lyrics", "romanized", "romanised", "romaji", "pinyin", "phonetic", "transliterate", "japanese", "korean", "chinese", "hindi")
    ) { onOpenPage(SettingsPage.LYRICS_APPEARANCE) }
    entry(
        "standby", stringResource(R.string.standby_title), stringResource(R.string.settings_customization), Icons.Rounded.Bedtime,
        listOf(
            "standby", "stand by", "bedside", "nightstand", "clock", "desk", "dock", "charging",
            "full screen", "fullscreen", "lyrics", "screensaver", "night", "dim", "always on"
        )
    ) { onOpenPage(SettingsPage.STANDBY) }
    entry(
        "standby_suggest", stringResource(R.string.cz_standby_suggest), stringResource(R.string.standby_title), Icons.Rounded.BatteryChargingFull,
        listOf("charging", "charger", "suggest", "offer", "sideways", "landscape", "set down")
    ) { onOpenPage(SettingsPage.STANDBY) }
    entry(
        "search_keyboard", stringResource(R.string.cz_search_keyboard), stringResource(R.string.sp_home_and_navigation), Icons.Rounded.Dashboard,
        listOf("keyboard", "search keyboard", "auto focus", "autofocus", "keyboard pops up", "search opens")
    ) { onOpenPage(SettingsPage.HOME_NAVIGATION) }
    entry(
        "library_tabs", stringResource(R.string.cz_section_library_tabs), stringResource(R.string.sp_home_and_navigation), Icons.Rounded.Dashboard,
        listOf("library tabs", "hide artists", "hide albums", "only playlists", "library sections")
    ) { onOpenPage(SettingsPage.HOME_NAVIGATION) }
    entry(
        "nav_tab_labels", stringResource(R.string.cz_tab_labels), stringResource(R.string.sp_home_and_navigation), Icons.Rounded.Dashboard,
        listOf("labels", "tab names", "text", "icons only", "navigation bar", "nav bar", "hide on scroll", "always show", "pinned")
    ) { onOpenPage(SettingsPage.HOME_NAVIGATION) }
    entry(
        "customization", stringResource(R.string.settings_customization), stringResource(R.string.settings_title), Icons.Rounded.Palette,
        listOf(
            "customize", "customise", "customization", "customisation", "personalize", "personalise",
            "look", "feel", "appearance", "style", "layout", "design"
        )
    ) { onOpenPage(SettingsPage.CUSTOMIZATION) }
    entry(
        "theme", stringResource(R.string.sp_theme), stringResource(R.string.settings_appearance), Icons.Rounded.Contrast,
        listOf("dark", "light", "system", "night", "day", "mode")
    ) { onOpenPage(SettingsPage.APPEARANCE) }
    entry(
        "palette", stringResource(R.string.sp_color_palette), stringResource(R.string.settings_appearance), Icons.Rounded.Palette,
        listOf("colour", "accent", "dynamic", "material you", "monet", "wallpaper", "scheme")
    ) { onNavigateToColorPalette() }
    entry(
        "palette_style", stringResource(R.string.palette_style_title),
        stringResource(R.string.settings_appearance), Icons.Rounded.Palette,
        listOf("vibrant", "vibrancy", "expressive", "tonal spot", "fruit salad", "monochrome", "color", "colour", "saturation")
    ) { onNavigateToColorPalette() }
    // "Too big" and "too small" are the words people actually arrive with,
    // and neither appears in the title - the whole reason the synonym list
    // exists. "Font size" and "zoom" are here because they are what the
    // setting is called on other platforms.
    entry(
        "app_icon", stringResource(R.string.sp_app_icon), stringResource(R.string.settings_appearance), Icons.Rounded.AutoAwesome,
        listOf(
            "icon", "app icon", "launcher icon", "home screen icon", "logo",
            "shortcut icon", "alternate icon", "icon color", "icon colour",
            "icon style", "custom icon", "change icon", "app logo"
        )
    ) { onOpenPage(SettingsPage.APP_ICON) }
    entry(
        "display_size", stringResource(R.string.sp_display_size), stringResource(R.string.settings_appearance), Icons.Rounded.FormatSize,
        listOf(
            "ui scale", "scale", "zoom", "font size", "text size", "bigger",
            "smaller", "too big", "too small", "density", "dpi", "compact",
            "shrink", "enlarge", "layout size", "interface size"
        )
    ) { onOpenPage(SettingsPage.DISPLAY_SIZE) }
    entry(
        "amoled", stringResource(R.string.sp_amoled_black), stringResource(R.string.settings_appearance), Icons.Rounded.Contrast,
        listOf("oled", "pure black", "true black", "battery saving", "deep dark")
    ) { onOpenPage(SettingsPage.APPEARANCE) }
    entry(
        "ambient", stringResource(R.string.sp_ambient_background), stringResource(R.string.settings_appearance), Icons.Rounded.Palette,
        listOf("album art", "artwork", "background", "blur", "glow")
    ) { onOpenPage(SettingsPage.PLAYER) }
    entry(
        "non_expressive_navigation_bar",
        stringResource(R.string.sp_non_expressive_nav),
        stringResource(R.string.settings_appearance),
        Icons.Rounded.Dashboard,
        listOf(
            "navigation", "navbar", "nav bar", "short navigation bar", "compact",
            "classic", "floating", "expressive"
        )
    ) { onOpenPage(SettingsPage.HOME_NAVIGATION) }
    entry(
        "rotate_with_device",
        stringResource(R.string.sp_rotate_with_device),
        stringResource(R.string.settings_appearance),
        Icons.Rounded.ScreenRotation,
        listOf(
            "rotate", "rotation", "landscape", "portrait", "orientation",
            "sideways", "turn", "auto rotate", "lock"
        )
    ) { onOpenPage(SettingsPage.HOME_NAVIGATION) }
    entry(
        "draw_beside_cutout",
        stringResource(R.string.sp_draw_beside_cutout),
        stringResource(R.string.settings_appearance),
        Icons.Rounded.Fullscreen,
        listOf(
            "notch", "cutout", "camera", "punch hole", "safe area", "full screen",
            "fullscreen", "edge", "landscape", "overlap", "island"
        )
    ) { onOpenPage(SettingsPage.HOME_NAVIGATION) }

    // Player
    entry(
        "player_style", stringResource(R.string.settings_player), stringResource(R.string.settings_player), Icons.Rounded.PlayCircle,
        listOf(
            "layout", "skin", "look", "classic", "gesture", "editorial", "canvas",
            "poster", "bento", "sticker", "morph", "dial"
        )
    ) { onOpenPage(SettingsPage.PLAYER) }
    entry(
        "artwork_colors", stringResource(R.string.sp_album_art_colors), stringResource(R.string.settings_player), Icons.Rounded.Palette,
        listOf("artwork", "colour", "buttons", "tint", "cover")
    ) { onOpenPage(SettingsPage.PLAYER) }
    entry(
        "mini_player", stringResource(R.string.sp_mini_player), stringResource(R.string.settings_player), Icons.Rounded.PlayCircle,
        listOf(
            "mini player", "miniplayer", "pill", "bubble", "bar", "buttons", "previous", "next",
            "like", "shuffle", "repeat", "close", "swipe", "gesture", "skip", "dismiss",
            "cover", "spin", "morph", "color", "colour", "neutral", "accent", "shrink"
        )
    ) { onOpenPage(SettingsPage.MINI_PLAYER) }
    entry(
        "mini_player_progress", stringResource(R.string.sp_mini_progress), stringResource(R.string.sp_mini_player), Icons.Rounded.PlayCircle,
        listOf("mini player", "progress", "bar", "fill", "ring", "outline", "cover", "pill")
    ) { onOpenPage(SettingsPage.MINI_PLAYER) }

    entry(
        "waveform_seek_bar", stringResource(R.string.sp_waveform), stringResource(R.string.settings_player), Icons.Rounded.GraphicEq,
        listOf("waveform", "wave", "seek", "seekbar", "progress", "scrubber", "amplitude", "loudness", "bar")
    ) { onOpenPage(SettingsPage.PLAYER) }
    entry(
        "visualizer", stringResource(R.string.sp_visualizer), stringResource(R.string.settings_player), Icons.Rounded.GraphicEq,
        listOf(
            "visualizer", "visualiser", "bars", "wave", "spectrum", "fft",
            "dance", "animated", "reactive", "equalizer", "eq"
        )
    ) { onOpenPage(SettingsPage.PLAYER) }

    // Playback and quality
    entry(
        "crossfade", stringResource(R.string.ob_crossfade), playbackCategory, Icons.Rounded.GraphicEq,
        listOf(
            "fade", "blend", "transition", "overlap", "gapless", "automix",
            "automatic", "manual", "smart transition"
        )
    ) { onOpenPage(SettingsPage.PLAYBACK) }
    entry(
        "pitch_control", stringResource(R.string.sp_pitch_control), playbackCategory,
        Icons.Rounded.GraphicEq,
        listOf("pitch", "key", "semitone", "transpose", "karaoke", "tune", "lower", "higher")
    ) { onOpenPage(SettingsPage.PLAYBACK) }
    entry(
        "music_history", stringResource(R.string.sp_save_listening_history), playbackCategory,
        Icons.Rounded.History,
        listOf(
            "history", "listening", "recently played", "played", "log", "track",
            "incognito", "private", "pause history", "clear history", "stats"
        )
    ) { onOpenPage(SettingsPage.PLAYBACK) }
    // Lives on Appearance now: haptics answer every touch in the app, not
    // playback, so both the row and this entry moved.
    entry(
        "haptics", "Haptics", stringResource(R.string.settings_appearance),
        Icons.Rounded.Vibration,
        listOf(
            "haptics", "vibration", "vibrate", "feedback", "touch", "buzz",
            "rumble", "feel", "silent"
        )
    ) { onOpenPage(SettingsPage.GESTURES) }

    // Backup and restore. Three entries rather than one, because people arrive
    // at this from opposite directions - "back up" before a new phone, and
    // "restore" or "transfer" after one - and neither word finds the other.
    entry(
        "backup", stringResource(R.string.bk_create), stringResource(R.string.settings_backup_and_restore), Icons.Rounded.SettingsBackupRestore,
        listOf(
            "backup", "back up", "export", "save everything", "new phone",
            "transfer", "move", "migrate", "copy"
        )
    ) { onNavigateToBackup() }
    entry(
        "restore", stringResource(R.string.bk_restore), stringResource(R.string.settings_backup_and_restore), Icons.Rounded.Restore,
        listOf(
            "restore", "import", "recover", "reinstall", "lost", "bring back",
            "old phone", "transfer"
        )
    ) { onNavigateToBackup() }
    entry(
        "backup_playlists", stringResource(R.string.settings_backup_and_restore), stringResource(R.string.settings_backup_and_restore), Icons.Rounded.Save,
        listOf(
            "playlists", "liked songs", "stats", "history", "keep", "protect",
            "lose", "wipe", "uninstall"
        )
    ) { onNavigateToBackup() }
    entry(
        "scheduled_backup", stringResource(R.string.bk_scheduled_title), stringResource(R.string.settings_backup_and_restore), Icons.Rounded.Schedule,
        listOf(
            "scheduled", "automatic", "schedule", "daily", "auto backup", "timer",
            "recurring", "auto", "nightly", "retention"
        )
    ) { onNavigateToBackup() }

    // Notifications - only where the platform can promote an ongoing notification
    if (supportsLiveUpdates) {
        entry(
            "live_playback", stringResource(R.string.sp_live_playback_updates), "Notifications", Icons.Rounded.GraphicEq,
            listOf("notification", "now playing", "status bar", "chip", "live update")
        ) { onOpenPage(SettingsPage.NOTIFICATIONS) }
    }

    // Local library
    entry(
        "excluded_folders", stringResource(R.string.sp_excluded_folders), "Local library", Icons.Rounded.FolderOff,
        listOf("exclude", "ignore", "hide folder", "ringtones", "whatsapp", "recordings")
    ) { onOpenFolderExclusion() }
    entry(
        "playlist_swipe", stringResource(R.string.sp_playlist_swipe), "Local library", Icons.Rounded.SwapHoriz,
        listOf("swipe", "gesture", "dismiss", "remove song", "quick action", "playlist row", "swipe right", "swipe left", "play", "queue", "add to queue", "options")
    ) { onOpenPage(SettingsPage.GESTURES) }
    entry(
        "editorial_one_row", stringResource(R.string.sp_editorial_one_row), "Player", Icons.Rounded.SkipNext,
        listOf("editorial", "previous", "next", "play", "buttons", "one row", "single line", "controls", "layout")
    ) { onOpenPage(SettingsPage.PLAYER) }
    entry(
        "cover_double_tap_seek", stringResource(R.string.sp_cover_double_tap_seek), "Gestures", Icons.Rounded.SwapHoriz,
        listOf("seek", "skip ahead", "rewind", "fast forward", "10 seconds", "double tap", "cover", "artwork", "jump")
    ) { onOpenPage(SettingsPage.GESTURES) }

    // Advanced
    entry(
        "compat_scan", stringResource(R.string.sp_high_compat_scanning), "Advanced", Icons.Rounded.Security,
        listOf(
            "mediastore", "hyperos", "miui", "xiaomi", "redmi", "poco",
            "missing music", "songs not showing", "scan"
        )
    ) { onOpenPage(SettingsPage.ADVANCED) }
    entry(
        "battery", stringResource(R.string.sp_ignore_battery), "Advanced", Icons.Rounded.FlashOn,
        listOf(
            "battery", "background", "playback stops", "killed", "doze",
            "optimisation", "keep alive"
        )
    ) { onOpenPage(SettingsPage.ADVANCED) }
    entry(
        "android_auto", stringResource(R.string.sp_android_auto), "Advanced", Icons.Rounded.DirectionsCar,
        listOf(
            "auto", "car", "vehicle", "android auto", "sideload", "unknown sources",
            "not showing in car", "play store"
        )
    ) { onOpenPage(SettingsPage.ADVANCED) }
    entry(
        "report_bug", stringResource(R.string.sp_report_bug), "Advanced", Icons.Rounded.BugReport,
        listOf(
            "bug report", "crash", "logs", "logcat", "feedback", "problem",
            "not working", "broken", "error", "diagnostics"
        )
    ) { onNavigateToReportBug() }
    entry(
        "time_limit", stringResource(R.string.sp_daily_time_limit), "Advanced", Icons.Rounded.Bedtime,
        listOf(
            "screen time", "usage", "app lock", "lock", "limit", "focus",
            "digital wellbeing", "parental", "hours", "listening time"
        )
    ) { onNavigateToTimeLimit() }

    // About
    entry(
        "about", stringResource(R.string.settings_section_about), stringResource(R.string.settings_section_about), Icons.Rounded.Info,
        listOf("version", "licence", "build")
    ) { onShowAbout() }
}

/* ------------------------------------------------------------------ */
/* UI                                                                  */
/* ------------------------------------------------------------------ */

@Composable
internal fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    SearchField(
        query = query,
        onQueryChange = onQueryChange,
        placeholder = stringResource(R.string.ss_search_settings),
        modifier = modifier
    )
}

@Composable
internal fun SettingsSearchResultRow(
    entry: SettingsSearchEntry,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "resultScale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = entry.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = entry.category,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Shown when a query matches nothing - names the query so it reads as an answer. */
@Composable
internal fun SettingsSearchEmptyState(query: String) {
    SearchEmptyState(
        title = "No settings match \"$query\"",
        hint = "Try a shorter word, or what the setting does rather than its name."
    )
}
