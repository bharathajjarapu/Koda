package com.ivor.ivormusic.ui.settings
import androidx.compose.ui.res.stringResource
import com.ivor.ivormusic.R

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivor.ivormusic.data.PlayerStyle
import com.ivor.ivormusic.data.ThemePreferences
import com.ivor.ivormusic.ui.player.PlayerStylePicker
import com.ivor.ivormusic.ui.player.VisualizerSettingsSection
import com.ivor.ivormusic.ui.theme.ThemeMode

/* ------------------------------------------------------------------ */
/* Appearance                                                          */
/* ------------------------------------------------------------------ */

@Composable
internal fun AppearanceSettingsPage(
    paletteStyle: com.ivor.ivormusic.ui.theme.PaletteStyle,
    currentThemeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    colorPalette: String,
    onNavigateToColorPalette: () -> Unit,
    amoledTheme: Boolean,
    onAmoledThemeToggle: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val paletteName = if (colorPalette == ThemePreferences.DEFAULT_COLOR_PALETTE) {
        "Dynamic (from wallpaper)"
    } else {
        com.ivor.ivormusic.ui.theme.findPalette(colorPalette)?.name ?: "Dynamic"
    }

    // Colours only. The app icon, display size, Home layout and touch
    // feedback that used to share this page each have a row of their own on
    // the Customization page.
    SettingsDetailScaffold(title = stringResource(R.string.settings_theme_and_colors), onBack = onBack) {
        item {
            SettingsSection(title = stringResource(R.string.sp_theme)) {
                SettingsCard {
                    ExpressiveThemeSelectGroup(
                        currentMode = currentThemeMode,
                        onModeSelected = onThemeModeChange,
                        textColor = MaterialTheme.colorScheme.onBackground,
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Rounded.Palette,
                        title = stringResource(R.string.sp_color_palette),
                        subtitle = if (colorPalette == ThemePreferences.DEFAULT_COLOR_PALETTE ||
                            colorPalette == "black" || colorPalette == "white") paletteName
                        else "$paletteName · ${stringResource(paletteStyle.labelRes)}",
                        onClick = onNavigateToColorPalette,
                        showChevron = true
                    )
                    SettingsDivider()
                    SettingsToggleRow(
                        icon = Icons.Rounded.Contrast,
                        title = stringResource(R.string.sp_amoled_black),
                        subtitle = if (amoledTheme) {
                            "Pure black backgrounds in dark theme"
                        } else {
                            "Standard dark backgrounds"
                        },
                        enabled = amoledTheme,
                        onToggle = onAmoledThemeToggle,
                        explanation = stringResource(R.string.si_amoled)
                    )
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Home and navigation                                                 */
/* ------------------------------------------------------------------ */

@Composable
internal fun HomeNavigationSettingsPage(
    nonExpressiveNavigationBar: Boolean,
    onNonExpressiveNavigationBarToggle: (Boolean) -> Unit,
    rotateWithDevice: Boolean,
    onRotateWithDeviceToggle: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    // Read and written through the page's own preferences, as the mini
    // player's page does: Home holds an instance of its own and follows the
    // stored value.
    val navContext = androidx.compose.ui.platform.LocalContext.current
    val navPrefs = remember(navContext) { ThemePreferences(navContext) }
    val navigation = navPrefs.homeNavigation.collectAsState().value
    SettingsDetailScaffold(title = stringResource(R.string.sp_home_and_navigation), onBack = onBack) {
        item {
            SettingsSection(title = stringResource(R.string.cz_section_opening)) {
                SettingsCard {
                    SettingsToggleRow(
                        icon = Icons.Rounded.Keyboard,
                        title = stringResource(R.string.cz_search_keyboard),
                        subtitle = stringResource(R.string.cz_search_keyboard_sub),
                        enabled = navigation.searchOpensKeyboard,
                        onToggle = {
                            navPrefs.setHomeNavigation(navigation.copy(searchOpensKeyboard = it))
                        }
                    )
                }
            }
        }

        item {
            SettingsSection(title = stringResource(R.string.cz_section_library_tabs)) {
                SettingsCard {
                    val tabs = com.ivor.ivormusic.ui.library.LibraryTab.entries
                    val shown = tabs.count { it.name !in navigation.hiddenLibraryTabs }
                    tabs.forEach { tab ->
                        val visible = tab.name !in navigation.hiddenLibraryTabs
                        SettingsToggleRow(
                            icon = Icons.Rounded.LibraryMusic,
                            title = stringResource(tab.labelRes),
                            subtitle = stringResource(R.string.cz_library_tab_sub),
                            enabled = visible,
                            // The last tab showing stays on.
                            available = !(visible && shown == 1),
                            onToggle = { show ->
                                val hidden = navigation.hiddenLibraryTabs.toMutableSet()
                                if (show) hidden.remove(tab.name) else hidden.add(tab.name)
                                if (hidden.size < tabs.size) {
                                    navPrefs.setHomeNavigation(navigation.copy(hiddenLibraryTabs = hidden))
                                }
                            }
                        )
                    }
                }
            }
        }

        item {
            SettingsSection(title = stringResource(R.string.cz_section_home_layout)) {
                SettingsCard {
                    SettingsToggleRow(
                        icon = Icons.Rounded.Dashboard,
                        title = stringResource(R.string.sp_non_expressive_nav),
                        subtitle = if (nonExpressiveNavigationBar) {
                            "Standard Material 3 bar with fixed labels"
                        } else {
                            "Expressive floating navigation"
                        },
                        enabled = nonExpressiveNavigationBar,
                        onToggle = onNonExpressiveNavigationBarToggle,
                        explanation = stringResource(R.string.si_nav_bar)
                    )
                    PreviewToggleCards(
                        leftLabel = stringResource(R.string.sp_nav_floating),
                        rightLabel = stringResource(R.string.sp_nav_standard),
                        rightSelected = nonExpressiveNavigationBar,
                        onSelect = onNonExpressiveNavigationBarToggle,
                        leftPreview = { NavFloatingPreview() },
                        rightPreview = { NavStandardPreview() }
                    )
                }
            }
        }

        item {
            SettingsSection(title = stringResource(R.string.cz_section_nav_bar)) {
                SettingsCard {
                    val labelChoices = com.ivor.ivormusic.data.NavTabLabels.entries
                    SettingsChoiceRow(
                        icon = Icons.Rounded.Dashboard,
                        title = stringResource(R.string.cz_tab_labels),
                        subtitle = stringResource(R.string.cz_tab_labels_sub),
                        labels = listOf(
                            stringResource(R.string.cz_tab_labels_auto),
                            stringResource(R.string.cz_tab_labels_always),
                            stringResource(R.string.cz_tab_labels_selected),
                            stringResource(R.string.cz_tab_labels_never)
                        ),
                        selectedIndex = labelChoices.indexOf(navigation.tabLabels),
                        onSelect = {
                            navPrefs.setHomeNavigation(navigation.copy(tabLabels = labelChoices[it]))
                        }
                    )
                    // Only the floating bar hides; the standard one is
                    // pinned, so the switch has nothing to do there.
                    SettingsToggleRow(
                        icon = Icons.Rounded.VerticalAlignBottom,
                        title = stringResource(R.string.cz_bar_hides),
                        subtitle = stringResource(
                            if (nonExpressiveNavigationBar) R.string.cz_bar_hides_unavailable
                            else R.string.cz_bar_hides_sub
                        ),
                        enabled = navigation.barHidesOnScroll && !nonExpressiveNavigationBar,
                        onToggle = { navPrefs.setHomeNavigation(navigation.copy(barHidesOnScroll = it)) },
                        available = !nonExpressiveNavigationBar
                    )
                }
            }
        }

        item {
            val context = androidx.compose.ui.platform.LocalContext.current
            val drawBesideCutout = navPrefs.drawBesideCutout.collectAsState().value
            SettingsSection(title = stringResource(R.string.sp_display_section)) {
                SettingsCard {
                    // Phones only. A large screen always follows the device
                    // (AppOrientation), so the switch would do nothing there.
                    if (!com.ivor.ivormusic.ui.theme.AppOrientation.isLargeScreen(context)) {
                        SettingsToggleRow(
                            icon = Icons.Rounded.ScreenRotation,
                            title = stringResource(R.string.sp_rotate_with_device),
                            subtitle = stringResource(
                                if (rotateWithDevice) R.string.sp_rotate_with_device_on
                                else R.string.sp_rotate_with_device_off
                            ),
                            enabled = rotateWithDevice,
                            onToggle = onRotateWithDeviceToggle,
                            explanation = stringResource(R.string.si_rotate_with_device)
                        )
                    }
                    SettingsToggleRow(
                        icon = Icons.Rounded.Fullscreen,
                        title = stringResource(R.string.sp_draw_beside_cutout),
                        subtitle = stringResource(
                            if (drawBesideCutout) R.string.sp_draw_beside_cutout_on
                            else R.string.sp_draw_beside_cutout_off
                        ),
                        enabled = drawBesideCutout,
                        onToggle = navPrefs::setDrawBesideCutout,
                        explanation = stringResource(R.string.si_draw_beside_cutout)
                    )
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Gestures and feedback                                               */
/* ------------------------------------------------------------------ */

@Composable
internal fun GesturesSettingsPage(
    hapticsLevel: String,
    onHapticsLevelChange: (String) -> Unit,
    playlistSwipeEnabled: Boolean,
    onPlaylistSwipeEnabledToggle: (Boolean) -> Unit,
    playlistSwipeStartAction: String,
    onPlaylistSwipeStartActionChange: (String) -> Unit,
    playlistSwipeEndAction: String,
    onPlaylistSwipeEndActionChange: (String) -> Unit,
    onBack: () -> Unit
) {
    SettingsDetailScaffold(title = stringResource(R.string.settings_gestures), onBack = onBack) {
        // Haptics respond to every touch in the app - drags, toggles, the nav
        // bar - so they sit with the gestures rather than with playback.
        item {
            SettingsSection(title = stringResource(R.string.sp_touch_feedback)) {
                SettingsCard {
                    HapticsLevelSelector(
                        hapticsLevel = hapticsLevel,
                        onHapticsLevelChange = onHapticsLevelChange
                    )
                }
            }
        }

        // The music player's cover. Read and written here rather than
        // threaded through SettingsScreen, like the newer pages.
        item {
            val context = LocalContext.current
            val prefs = remember(context) { ThemePreferences(context) }
            val coverSeek by prefs.coverDoubleTapSeek.collectAsState()
            SettingsSection(title = stringResource(R.string.sp_music_player_gestures)) {
                SettingsCard {
                    SettingsToggleRow(
                        icon = Icons.Rounded.SwapHoriz,
                        title = stringResource(R.string.sp_cover_double_tap_seek),
                        subtitle = stringResource(R.string.sp_cover_double_tap_seek_sub),
                        enabled = coverSeek,
                        onToggle = prefs::setCoverDoubleTapSeek,
                    )
                }
            }
        }

        item {
            SettingsSection(title = stringResource(R.string.sp_playlist_songs)) {
                SettingsCard {
                    SettingsToggleRow(
                        icon = Icons.Rounded.SwapHoriz,
                        title = stringResource(R.string.sp_playlist_swipe),
                        subtitle = if (playlistSwipeEnabled) {
                            stringResource(R.string.sp_playlist_swipe_sub_on)
                        } else {
                            stringResource(R.string.sp_playlist_swipe_sub_off)
                        },
                        enabled = playlistSwipeEnabled,
                        onToggle = onPlaylistSwipeEnabledToggle,
                        explanation = stringResource(R.string.local_si_playlist_swipe)
                    )

                    AnimatedVisibility(
                        visible = playlistSwipeEnabled,
                        enter = fadeIn(tween(200)) + slideInVertically(
                            initialOffsetY = { -it / 4 },
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                        ),
                        exit = fadeOut(tween(150))
                    ) {
                        Column {
                            SettingsDivider()
                            PlaylistSwipeActionSelector(
                                title = stringResource(R.string.sp_playlist_swipe_right),
                                selected = playlistSwipeStartAction,
                                onSelect = onPlaylistSwipeStartActionChange
                            )
                            SettingsDivider()
                            PlaylistSwipeActionSelector(
                                title = stringResource(R.string.sp_playlist_swipe_left),
                                selected = playlistSwipeEndAction,
                                onSelect = onPlaylistSwipeEndActionChange
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Appearance previews                                                 */
/* ------------------------------------------------------------------ */

/**
 * Two schematic option cards under a layout toggle. Tapping a card commits the
 * choice, so the preview is a control rather than an illustration; the switch
 * above stays because a switch is what settings muscle memory reaches for.
 */
@Composable
private fun PreviewToggleCards(
    leftLabel: String,
    rightLabel: String,
    rightSelected: Boolean,
    onSelect: (Boolean) -> Unit,
    leftPreview: @Composable () -> Unit,
    rightPreview: @Composable () -> Unit,
) {
    val haptics = com.ivor.ivormusic.util.rememberKodaHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PreviewOptionCard(
            label = leftLabel,
            selected = !rightSelected,
            onClick = { if (rightSelected) { haptics.confirm(); onSelect(false) } },
            modifier = Modifier.weight(1f),
            preview = leftPreview
        )
        PreviewOptionCard(
            label = rightLabel,
            selected = rightSelected,
            onClick = { if (!rightSelected) { haptics.confirm(); onSelect(true) } },
            modifier = Modifier.weight(1f),
            preview = rightPreview
        )
    }
}

@Composable
private fun PreviewOptionCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit,
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        },
        label = "previewBorder"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(2.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.78f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            ) {
                preview()
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

/** A thin schematic text line for the preview cards. */
@Composable
private fun PreviewLine(widthFraction: Float, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(5.dp)
            .clip(RoundedCornerShape(2.5.dp))
            .background(color)
    )
}
@Composable
private fun NavPreviewContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val line = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
        PreviewLine(0.55f, line)
        PreviewLine(0.9f, line)
        PreviewLine(0.75f, line)
        PreviewLine(0.85f, line)
    }
}

@Composable
private fun NavDots(tint: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(4) { index ->
            Box(
                modifier = Modifier
                    .size(if (index == 0) 5.dp else 4.dp)
                    .clip(CircleShape)
                    .background(if (index == 0) tint else tint.copy(alpha = 0.45f))
            )
        }
    }
}

@Composable
private fun NavFloatingPreview() {
    Box(modifier = Modifier.fillMaxSize()) {
        NavPreviewContent()
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .fillMaxWidth(0.7f)
                .height(16.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            NavDots(MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun NavStandardPreview() {
    Box(modifier = Modifier.fillMaxSize()) {
        NavPreviewContent()
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(18.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            NavDots(MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The haptics dial, extracted so Appearance can host it. It lived on the
 * Playback page, but haptics answer every touch in the app - it was the one
 * setting there that had nothing to do with playback.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HapticsLevelSelector(
    hapticsLevel: String,
    onHapticsLevelChange: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = stringResource(R.string.sp_haptics),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(2.dp))
        val levelSubtitle = when (hapticsLevel) {
            "off" -> stringResource(R.string.sp_haptics_sub_off)
            "subtle" -> stringResource(R.string.sp_haptics_sub_subtle)
            "expressive" -> stringResource(R.string.sp_haptics_sub_expressive)
            else -> stringResource(R.string.sp_haptics_sub_balanced)
        }
        Text(
            text = levelSubtitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        val levels = listOf("off", "subtle", "balanced", "expressive")
        val labels = listOf(
            stringResource(R.string.haptic_level_off),
            stringResource(R.string.haptic_level_subtle),
            stringResource(R.string.haptic_level_balanced),
            stringResource(R.string.haptic_level_rich)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                ButtonGroupDefaults.ConnectedSpaceBetween
            ),
        ) {
            levels.forEachIndexed { index, value ->
                ToggleButton(
                    checked = hapticsLevel == value,
                    onCheckedChange = { onHapticsLevelChange(value) },
                    modifier = Modifier.weight(1f),
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        levels.lastIndex ->
                            ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    colors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text(labels[index], maxLines = 1)
                }
            }
        }
    }
}
/* ------------------------------------------------------------------ */
/* Player                                                              */
/* ------------------------------------------------------------------ */

@Composable
internal fun PlayerSettingsPage(
    playerStyle: PlayerStyle,
    onPlayerStyleChange: (PlayerStyle) -> Unit,
    playerArtworkColors: Boolean,
    onPlayerArtworkColorsToggle: (Boolean) -> Unit,
    waveformSeekBar: Boolean,
    onWaveformSeekBarToggle: (Boolean) -> Unit,
    ambientBackground: Boolean,
    onAmbientBackgroundToggle: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    SettingsDetailScaffold(title = stringResource(R.string.settings_player), onBack = onBack) {
        item {
            SettingsSection(title = stringResource(R.string.sp_style)) {
                SettingsCard {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = stringResource(R.string.sp_style_note),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                        PlayerStylePicker(
                            currentStyle = playerStyle,
                            onStyleSelected = onPlayerStyleChange
                        )
                    }
                }
            }
        }

        item {
            SettingsNotice(
                icon = Icons.Rounded.Info,
                text = stringResource(R.string.sp_style_switch_hint),
            )
        }
        item {
            SettingsSection(title = stringResource(R.string.sp_colors)) {
                SettingsCard {
                    AlbumColorsScopeRow(
                        albumColors = playerArtworkColors,
                        onAlbumColorsChange = onPlayerArtworkColorsToggle
                    )
                    SettingsDivider()
                    SettingsToggleRow(
                        icon = Icons.Rounded.Palette,
                        title = stringResource(R.string.sp_ambient_background),
                        subtitle = if (ambientBackground) {
                            "Dynamic colors from album art"
                        } else {
                            "Solid background"
                        },
                        enabled = ambientBackground,
                        onToggle = onAmbientBackgroundToggle,
                        explanation = stringResource(R.string.si_ambient)
                    )
                }
            }
        }

        item {
            SettingsSection(title = stringResource(R.string.sp_waveform)) {
                SettingsCard {
                    SettingsToggleRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = stringResource(R.string.sp_waveform),
                        subtitle = stringResource(R.string.sp_waveform_sub),
                        enabled = waveformSeekBar,
                        onToggle = onWaveformSeekBarToggle,
                        explanation = stringResource(R.string.local_si_waveform)
                    )
                }
            }
        }

        // Editorial only, so it is offered only while Editorial is the style.
        // Read and written here rather than threaded through SettingsScreen,
        // like the newer pages.
        if (playerStyle == PlayerStyle.EDITORIAL) {
            item {
                val context = LocalContext.current
                val prefs = remember(context) { ThemePreferences(context) }
                val oneRow by prefs.editorialOneRow.collectAsState()
                SettingsSection(title = stringResource(R.string.sp_style)) {
                    SettingsCard {
                        SettingsToggleRow(
                            icon = Icons.Rounded.SkipNext,
                            title = stringResource(R.string.sp_editorial_one_row),
                            subtitle = stringResource(R.string.sp_editorial_one_row_sub),
                            enabled = oneRow,
                            onToggle = prefs::setEditorialOneRow,
                        )
                    }
                }
            }
        }

        item {
            VisualizerSettingsSection()
        }
    }
}

/* ------------------------------------------------------------------ */
/* Playback and quality                                                */
/* ------------------------------------------------------------------ */

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaybackSettingsPage(
    crossfadeEnabled: Boolean,
    onCrossfadeEnabledToggle: (Boolean) -> Unit,
    crossfadeAuto: Boolean,
    onCrossfadeAutoChange: (Boolean) -> Unit,
    crossfadeDurationMs: Int,
    onCrossfadeDurationChange: (Int) -> Unit,
    saveMusicHistory: Boolean,
    onSaveMusicHistoryToggle: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    SettingsDetailScaffold(
        title = stringResource(R.string.sp_playback),
        onBack = onBack
    ) {
        item {
            SettingsSection(title = stringResource(R.string.sp_playback)) {
                SettingsCard {
                    SettingsRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = stringResource(R.string.sp_song_transitions),
                        subtitle = when {
                            !crossfadeEnabled -> "Songs change without an overlap"
                            crossfadeAuto -> "AutoMix adapts to each song, up to 15s"
                            else -> "Always overlap by ${crossfadeDurationMs / 1000}s"
                        },
                        onClick = {
                            if (crossfadeEnabled) {
                                onCrossfadeEnabledToggle(false)
                            } else {
                                onCrossfadeAutoChange(true)
                                onCrossfadeEnabledToggle(true)
                            }
                        },
                        explanation = stringResource(R.string.si_crossfade),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        val selectedIndex = when {
                            !crossfadeEnabled -> 0
                            crossfadeAuto -> 1
                            else -> 2
                        }
                        val labels = listOf(
                            stringResource(R.string.haptic_level_off),
                            stringResource(R.string.sp_crossfade_automix),
                            stringResource(R.string.sp_crossfade_manual)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(
                                ButtonGroupDefaults.ConnectedSpaceBetween
                            ),
                        ) {
                            labels.forEachIndexed { index, label ->
                                ToggleButton(
                                    checked = selectedIndex == index,
                                    onCheckedChange = {
                                        when (index) {
                                            0 -> onCrossfadeEnabledToggle(false)
                                            1 -> {
                                                onCrossfadeAutoChange(true)
                                                onCrossfadeEnabledToggle(true)
                                            }
                                            2 -> {
                                                onCrossfadeAutoChange(false)
                                                onCrossfadeEnabledToggle(true)
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shapes = when (index) {
                                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                        labels.lastIndex ->
                                            ButtonGroupDefaults.connectedTrailingButtonShapes()
                                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                    },
                                    colors = ToggleButtonDefaults.colors(
                                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                ) {
                                    Text(label)
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = crossfadeEnabled && !crossfadeAuto,
                            enter = fadeIn(tween(200)) + slideInVertically(
                                initialOffsetY = { -it / 4 },
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                            ),
                            exit = fadeOut(tween(150))
                        ) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                Text(
                                    text = "Duration: ${crossfadeDurationMs / 1000}s",
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Slider(
                                    value = crossfadeDurationMs.toFloat(),
                                    onValueChange = { onCrossfadeDurationChange(it.toInt()) },
                                    valueRange = 1000f..15000f,
                                    steps = 13,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }
                    }

                    SettingsDivider()

                    // Reads and writes its own snapshot, as the newer pages do,
                    // rather than threading through SettingsScreen: the player
                    // and the service follow the preference live.
                    val pitchContext = androidx.compose.ui.platform.LocalContext.current
                    val pitchPrefs = androidx.compose.runtime.remember(pitchContext) {
                        com.ivor.ivormusic.data.ThemePreferences(pitchContext)
                    }
                    val pitchControl by pitchPrefs.pitchControlEnabled.collectAsState()
                    SettingsToggleRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = stringResource(R.string.sp_pitch_control),
                        subtitle = stringResource(R.string.sp_pitch_control_sub),
                        enabled = pitchControl,
                        onToggle = pitchPrefs::setPitchControlEnabled,
                        explanation = stringResource(R.string.si_pitch_control)
                    )

                    SettingsDivider()

                    SettingsToggleRow(
                        icon = Icons.Rounded.History,
                        title = stringResource(R.string.sp_save_listening_history),
                        subtitle = if (saveMusicHistory) {
                            "Songs you play are logged on this device"
                        } else {
                            "Paused: new plays are not recorded"
                        },
                        enabled = saveMusicHistory,
                        onToggle = onSaveMusicHistoryToggle,
                        explanation = stringResource(R.string.local_si_music_history)
                    )
                }
            }
        }
    }
}
/**
 * Album colours as one three-way choice: Off, the player and album pages, or
 * the whole app.
 *
 * It is stored as the switch it used to be plus how far it reaches
 * (`ThemePreferences.artworkColorsWholeApp`), so an install that had it off
 * stays off. The reach is read and written here through a local
 * `ThemePreferences`: its flow follows the stored value across instances, and
 * the root theme reads the same key.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlbumColorsScopeRow(albumColors: Boolean, onAlbumColorsChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val prefs = androidx.compose.runtime.remember(context) { ThemePreferences(context) }
    val wholeApp = prefs.artworkColorsWholeApp.collectAsState().value
    val selected = when {
        !albumColors -> 0
        wholeApp -> 2
        else -> 1
    }
    val labels = listOf(
        stringResource(R.string.sp_album_colors_off),
        stringResource(R.string.sp_album_colors_player),
        stringResource(R.string.sp_album_colors_app)
    )
    androidx.compose.foundation.layout.Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            androidx.compose.foundation.layout.Spacer(Modifier.width(16.dp))
            androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sp_album_art_colors),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.sp_album_art_colors_scope_sub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(
                androidx.compose.material3.ButtonGroupDefaults.ConnectedSpaceBetween
            )
        ) {
            labels.forEachIndexed { index, label ->
                androidx.compose.material3.ToggleButton(
                    checked = selected == index,
                    onCheckedChange = {
                        when (index) {
                            0 -> onAlbumColorsChange(false)
                            1 -> {
                                prefs.setArtworkColorsWholeApp(false)
                                onAlbumColorsChange(true)
                            }
                            else -> {
                                prefs.setArtworkColorsWholeApp(true)
                                onAlbumColorsChange(true)
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = settingsChoiceButtonColors(),
                    shapes = when (index) {
                        0 -> androidx.compose.material3.ButtonGroupDefaults.connectedLeadingButtonShapes()
                        labels.lastIndex -> androidx.compose.material3.ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> androidx.compose.material3.ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                ) {
                    Text(text = label, maxLines = 1)
                }
            }
        }
    }
}
/* ------------------------------------------------------------------ */
/* Notifications                                                       */
/* ------------------------------------------------------------------ */

@Composable
internal fun NotificationsSettingsPage(
    livePlaybackUpdates: Boolean,
    onLivePlaybackUpdatesToggle: (Boolean) -> Unit,
    canPostPromoted: Boolean,
    onOpenSystemSettings: () -> Unit,
    onBack: () -> Unit
) {
    SettingsDetailScaffold(title = stringResource(R.string.settings_notifications), onBack = onBack) {
        item {
            SettingsSection(title = stringResource(R.string.sp_live_updates)) {
                SettingsCard {
                    SettingsToggleRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = stringResource(R.string.sp_live_playback_updates),
                        subtitle = stringResource(R.string.sp_live_playback_updates_sub),
                        enabled = livePlaybackUpdates,
                        onToggle = onLivePlaybackUpdatesToggle,
                        explanation = stringResource(R.string.si_live_playback)
                    )

                    // Promotion is a request the system can refuse. When the
                    // user has revoked it at the OS level the toggles above are
                    // a lie, so surface the way to fix it.
                    if (livePlaybackUpdates && !canPostPromoted) {
                        SettingsDivider()
                        SettingsRow(
                            icon = Icons.Rounded.Security,
                            title = stringResource(R.string.sp_blocked_by_system),
                            subtitle = stringResource(R.string.sp_blocked_by_system_sub),
                            onClick = onOpenSystemSettings,
                            tint = SettingsRowDefaults.destructiveTint,
                            titleColor = SettingsRowDefaults.destructiveTint,
                            showChevron = true
                        )
                    }
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Local library                                                       */
/* ------------------------------------------------------------------ */

@Composable
internal fun LocalLibrarySettingsPage(
    excludedFolderCount: Int,
    onOpenFolderExclusion: () -> Unit,
    onBack: () -> Unit
) {
    SettingsDetailScaffold(title = stringResource(R.string.settings_local_library), onBack = onBack) {
        item {
            SettingsSection(title = stringResource(R.string.sp_device_music)) {
                SettingsCard {
                    SettingsRow(
                        icon = Icons.Rounded.FolderOff,
                        title = stringResource(R.string.sp_excluded_folders),
                        subtitle = if (excludedFolderCount == 0) {
                            "All folders included"
                        } else {
                            "$excludedFolderCount folder" +
                                "${if (excludedFolderCount == 1) "" else "s"} excluded"
                        },
                        onClick = onOpenFolderExclusion,
                        showChevron = true
                    )
                }
            }
        }
    }
}

/**
 * One swipe direction's action, as a connected button group - the same
 * control the haptics level uses, so the choice reads as a setting rather
 * than a navigation.
 */
@Composable
private fun PlaylistSwipeActionSelector(
    title: String,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(12.dp))
        val actions = listOf(
            com.ivor.ivormusic.data.ThemePreferences.PLAYLIST_SWIPE_ACTION_OFF,
            com.ivor.ivormusic.data.ThemePreferences.PLAYLIST_SWIPE_ACTION_REMOVE,
            com.ivor.ivormusic.data.ThemePreferences.PLAYLIST_SWIPE_ACTION_PLAY,
            com.ivor.ivormusic.data.ThemePreferences.PLAYLIST_SWIPE_ACTION_QUEUE,
            com.ivor.ivormusic.data.ThemePreferences.PLAYLIST_SWIPE_ACTION_OPTIONS,
        )
        val labels = listOf(
            stringResource(R.string.swipe_action_off),
            stringResource(R.string.swipe_action_remove),
            stringResource(R.string.swipe_action_play),
            stringResource(R.string.swipe_action_queue),
            stringResource(R.string.swipe_action_options),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                ButtonGroupDefaults.ConnectedSpaceBetween
            ),
        ) {
            actions.forEachIndexed { index, value ->
                ToggleButton(
                    checked = selected == value,
                    onCheckedChange = { onSelect(value) },
                    modifier = Modifier.weight(1f),
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        actions.lastIndex ->
                            ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    colors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text(labels[index], maxLines = 1)
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Advanced                                                            */
/* ------------------------------------------------------------------ */

@Composable
internal fun AdvancedSettingsPage(
    manualScanEnabled: Boolean,
    onManualScanEnabledToggle: (Boolean) -> Unit,
    onReportBug: () -> Unit,
    onOpenTimeLimit: () -> Unit,
    onOpenAutoHelp: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    SettingsDetailScaffold(title = stringResource(R.string.settings_advanced), onBack = onBack) {
        // The old screen showed this section to everyone. It only means
        // anything on the OEMs that break background playback and MediaStore,
        // so lead with why it is here.
        if (isXiaomiDevice()) {
            item {
                SettingsNotice(
                    icon = Icons.Rounded.Info,
                    text = stringResource(R.string.sp_xiaomi_notice),
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }
        }

        item {
            SettingsSection(title = stringResource(R.string.sp_wellbeing)) {
                SettingsCard {
                    SettingsRow(
                        icon = Icons.Rounded.Bedtime,
                        title = stringResource(R.string.sp_daily_time_limit),
                        subtitle = stringResource(R.string.sp_daily_time_limit_sub),
                        onClick = onOpenTimeLimit,
                        showChevron = true,
                        explanation = stringResource(R.string.si_time_limit)
                    )
                }
            }
        }

        item {
            SettingsSection(title = stringResource(R.string.sp_feedback)) {
                SettingsCard {
                    SettingsRow(
                        icon = Icons.Rounded.BugReport,
                        title = stringResource(R.string.sp_report_bug),
                        subtitle = stringResource(R.string.sp_report_bug_sub),
                        onClick = onReportBug,
                        tint = MaterialTheme.colorScheme.primary,
                        showChevron = true
                    )
                }
            }
        }

        item {
            SettingsSection(title = stringResource(R.string.sp_compatibility)) {
                SettingsCard {
                    SettingsToggleRow(
                        icon = Icons.Rounded.Security,
                        title = stringResource(R.string.sp_high_compat_scanning),
                        subtitle = stringResource(R.string.sp_high_compat_scanning_sub),
                        explanation = stringResource(R.string.si_compat_scan),
                        enabled = manualScanEnabled,
                        onToggle = { enabled ->
                            if (enabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                if (!android.os.Environment.isExternalStorageManager()) {
                                    val intent = Intent(
                                        android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION
                                    ).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    context.startActivity(intent)
                                }
                            }
                            onManualScanEnabledToggle(enabled)
                        }
                    )

                    SettingsDivider()

                    SettingsRow(
                        icon = Icons.Rounded.FlashOn,
                        title = stringResource(R.string.sp_ignore_battery),
                        subtitle = stringResource(R.string.sp_ignore_battery_sub),
                        explanation = stringResource(R.string.si_battery),
                        onClick = {
                            val packageName = context.packageName
                            val intent = Intent(
                                android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
                            ).apply {
                                data = Uri.parse("package:$packageName")
                            }
                            try {
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                // Fallback for HyperOS/Restrictive OEMs: Open App Info
                                // From here user can manually set "No restrictions" in Battery saver
                                try {
                                    val appInfoIntent = Intent(
                                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                                    ).apply {
                                        data = Uri.parse("package:$packageName")
                                    }
                                    context.startActivity(appInfoIntent)
                                } catch (e2: Exception) {
                                    // Absolute fallback
                                    context.startActivity(
                                        Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    )
                                }
                            }
                        },
                        tint = MaterialTheme.colorScheme.tertiary,
                        showChevron = true
                    )

                    SettingsDivider()

                    // The Auto sideload wall is the one Auto problem no code
                    // can fix, and it fails silently: Auto simply never lists
                    // Koda. Saying so converts a "the app is broken" into a
                    // solvable toggle.
                    SettingsRow(
                        icon = Icons.Rounded.DirectionsCar,
                        title = "Android Auto",
                        subtitle = "Koda missing from your car? Start here",
                        onClick = onOpenAutoHelp,
                        showChevron = true
                    )
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Shared bits                                                         */
/* ------------------------------------------------------------------ */

/** Inline explanatory banner - used for empty states and device-specific advice. */
@Composable
internal fun SettingsNotice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = tint.copy(alpha = 0.1f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                color = tint,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/** Quiet supporting copy that belongs to the setting above it, not a separate alert. */
@Composable
internal fun SettingsFootnote(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, top = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            lineHeight = 17.sp
        )
    }
}
