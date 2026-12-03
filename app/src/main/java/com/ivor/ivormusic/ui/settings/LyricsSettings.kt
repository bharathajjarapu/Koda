package com.ivor.ivormusic.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivor.ivormusic.R

@Composable
internal fun LyricsSettingsPage(
    onOpenAppearance: () -> Unit,
    onBack: () -> Unit
) {
    SettingsDetailScaffold(
        title = stringResource(R.string.lyrics_settings_title),
        onBack = onBack
    ) {
        item {
            SettingsCard {
                SettingsRow(
                    icon = Icons.Rounded.MusicNote,
                    title = stringResource(R.string.lyrics_look_title),
                    subtitle = lyricsAppearanceSummary(),
                    onClick = onOpenAppearance,
                    showChevron = true
                )
            }
            if (com.ivor.ivormusic.util.LyricFileAccess.missing()) {
                val context = androidx.compose.ui.platform.LocalContext.current
                Spacer(Modifier.height(12.dp))
                SettingsCard {
                    SettingsRow(
                        icon = Icons.AutoMirrored.Rounded.Notes,
                        title = stringResource(R.string.local_lyric_access_title),
                        subtitle = stringResource(R.string.local_lyric_access_body),
                        onClick = { com.ivor.ivormusic.util.LyricFileAccess.request(context) },
                        showChevron = true
                    )
                }
            }
        }
    }
}
