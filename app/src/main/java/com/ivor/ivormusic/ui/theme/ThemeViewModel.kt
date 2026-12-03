package com.ivor.ivormusic.ui.theme

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.ivor.ivormusic.data.ThemePreferences
import com.ivor.ivormusic.data.PlayerStyle
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel for managing theme and app settings state across the app.
 */
class ThemeViewModel(application: Application) : AndroidViewModel(application) {

    private val themePreferences = ThemePreferences(application)

    val themeMode: StateFlow<ThemeMode> = themePreferences.themeMode
    val amoledTheme: StateFlow<Boolean> = themePreferences.amoledTheme
    val colorPalette: StateFlow<String> = themePreferences.colorPalette
    val paletteStyle: StateFlow<PaletteStyle> = themePreferences.paletteStyle
    val appIcon: StateFlow<String> = themePreferences.appIcon
    val ambientBackground: StateFlow<Boolean> = themePreferences.ambientBackground
    val waveformSeekBar: StateFlow<Boolean> = themePreferences.waveformSeekBar
    fun setWaveformSeekBar(enabled: Boolean) = themePreferences.setWaveformSeekBar(enabled)

    val playerArtworkColors: StateFlow<Boolean> = themePreferences.playerArtworkColors
    val artworkColorsWholeApp: StateFlow<Boolean> = themePreferences.artworkColorsWholeApp
    val playerStyle: StateFlow<PlayerStyle> = themePreferences.playerStyle
    val saveMusicHistory: StateFlow<Boolean> = themePreferences.saveMusicHistory

    val livePlaybackUpdates: StateFlow<Boolean> = themePreferences.livePlaybackUpdates
    val uiScale: StateFlow<Float> = themePreferences.uiScale
    val nonExpressiveNavigationBar: StateFlow<Boolean> =
        themePreferences.nonExpressiveNavigationBar
    val rotateWithDevice: StateFlow<Boolean> = themePreferences.rotateWithDevice
    val drawBesideCutout: StateFlow<Boolean> = themePreferences.drawBesideCutout
    val excludedFolders: StateFlow<Set<String>> = themePreferences.excludedFolders
    val playlistSwipeEnabled: StateFlow<Boolean> = themePreferences.playlistSwipeEnabled
    val playlistSwipeStartAction: StateFlow<String> = themePreferences.playlistSwipeStartAction
    val playlistSwipeEndAction: StateFlow<String> = themePreferences.playlistSwipeEndAction
    val crossfadeEnabled: StateFlow<Boolean> = themePreferences.crossfadeEnabled
    val crossfadeAuto: StateFlow<Boolean> = themePreferences.crossfadeAuto
    val crossfadeDurationMs: StateFlow<Int> = themePreferences.crossfadeDurationMs
    val hapticsLevel: StateFlow<String> = themePreferences.hapticsLevel

    val oemFixEnabled: StateFlow<Boolean> = themePreferences.oemFixEnabled
    val manualScanEnabled: StateFlow<Boolean> = themePreferences.manualScanEnabled

    fun setThemeMode(mode: ThemeMode) {
        themePreferences.setThemeMode(mode)
    }

    fun setAmoledTheme(enabled: Boolean) {
        themePreferences.setAmoledTheme(enabled)
    }

    fun setColorPalette(paletteId: String) {
        themePreferences.setColorPalette(paletteId)
    }

    fun setPaletteStyle(style: PaletteStyle) {
        themePreferences.setPaletteStyle(style)
    }

    fun setAmbientBackground(enabled: Boolean) {
        themePreferences.setAmbientBackground(enabled)
    }

    fun setPlayerArtworkColors(enabled: Boolean) {
        themePreferences.setPlayerArtworkColors(enabled)
    }
    
    fun toggleAmbientBackground() {
        themePreferences.toggleAmbientBackground()
    }
    
    fun setPlayerStyle(style: PlayerStyle) {
        themePreferences.setPlayerStyle(style)
    }
    
    fun setSaveMusicHistory(enabled: Boolean) {
        themePreferences.setSaveMusicHistory(enabled)
    }

    fun setLivePlaybackUpdates(enabled: Boolean) {
        themePreferences.setLivePlaybackUpdates(enabled)
    }

    fun setUiScale(scale: Float) {
        themePreferences.setUiScale(scale)
    }

    fun setRotateWithDevice(enabled: Boolean) = themePreferences.setRotateWithDevice(enabled)

    fun setNonExpressiveNavigationBar(enabled: Boolean) {
        themePreferences.setNonExpressiveNavigationBar(enabled)
    }

    fun addExcludedFolder(folderPath: String) {
        themePreferences.addExcludedFolder(folderPath)
    }
    
    fun removeExcludedFolder(folderPath: String) {
        themePreferences.removeExcludedFolder(folderPath)
    }
    
    fun setExcludedFolders(folders: Set<String>) {
        themePreferences.setExcludedFolders(folders)
    }

    fun setPlaylistSwipeEnabled(enabled: Boolean) = themePreferences.setPlaylistSwipeEnabled(enabled)
    fun setPlaylistSwipeStartAction(action: String) = themePreferences.setPlaylistSwipeStartAction(action)
    fun setPlaylistSwipeEndAction(action: String) = themePreferences.setPlaylistSwipeEndAction(action)

    // --- Crossfade Settings ---
    fun setCrossfadeEnabled(enabled: Boolean) {
        themePreferences.setCrossfadeEnabled(enabled)
    }
    
    fun toggleCrossfadeEnabled() {
        themePreferences.toggleCrossfadeEnabled()
    }

    fun setCrossfadeAuto(enabled: Boolean) {
        themePreferences.setCrossfadeAuto(enabled)
    }

    fun setHapticsLevel(value: String) {
        themePreferences.setHapticsLevel(value)
    }

    fun setCrossfadeDuration(durationMs: Int) {
        themePreferences.setCrossfadeDuration(durationMs)
    }

    fun setOemFixEnabled(enabled: Boolean) {
        themePreferences.setOemFixEnabled(enabled)
    }

    fun setManualScanEnabled(enabled: Boolean) {
        themePreferences.setManualScanEnabled(enabled)
    }
}
