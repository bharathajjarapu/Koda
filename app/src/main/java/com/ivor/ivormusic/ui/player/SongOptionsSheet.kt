package com.ivor.ivormusic.ui.player

import com.ivor.ivormusic.ui.components.AdaptiveModalSheet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivor.ivormusic.R
import com.ivor.ivormusic.data.Song
import com.ivor.ivormusic.data.isUnknownArtist

/**
 * What you get for long-pressing a song anywhere in music mode.
 *
 * Music mode had no such sheet. Songs could be tapped to play and nothing else,
 * which is why "add to queue" existed on `PlayerViewModel` and could not be
 * reached from anywhere in the app - the queue was something you could only
 * build by starting playback over from a new list, and adding one track to what
 * was already playing was impossible.
 *
 * **Play next and Add to queue lead**, because they are the two this sheet
 * exists for and they are the two with no other route. Adding to a playlist
 * hands off to [AddToPlaylistSheet] rather than reimplementing it; the two
 * sheets swap in place so it stays one gesture rather than a sheet on top of a
 * sheet.
 *
 * **The body scrolls, and that is not decoration.** A bottom sheet whose
 * content is a plain `Column` has a silent hard ceiling: rows past the sheet's
 * height are clipped with nothing logged, identically at every data size, which
 * makes the last rows unreachable. This sheet fits a Pixel-class phone upright today, but it does
 * not fit one at a large interface scale or system font size, and it does not
 * fit landscape at all - both of which grow the rows without growing the sheet.
 *
 * **The rows are grouped, not stacked.** They used to be standalone cards with
 * their own icon plate, press spring and 8dp gap, which is roughly 76dp per
 * action for a menu of six. Grouping the related ones into shared containers -
 * queue, library, creator - is both what this actually is and what keeps it a
 * screenful. A chevron means the row navigates somewhere; a row with no
 * trailing glyph acts and closes.
 *
 * **Like toggles in place.** Every other row here is terminal, but liking a
 * song is the one thing someone plausibly does *and then* queues it, and
 * closing the sheet under them made the second action a second long press.
 * [onArtistClick] is nullable because it is only honest where there is an
 * artist page to reach.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongOptionsSheet(
    song: Song,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
    /** Offered only where there is somewhere to go; null hides the row. */
    onArtistClick: ((String) -> Unit)? = null,
    /** Start picking songs with this one ticked. Null hides the row. */
    onSelect: (() -> Unit)? = null,
) {
    var showPlaylists by remember { mutableStateOf(false) }

    if (showPlaylists) {
        SongPlaylistPicker(song = song, viewModel = viewModel, onDismiss = onDismiss)
        return
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = com.ivor.ivormusic.util.rememberKodaHaptics()
    val likedIds by viewModel.likedSongIds.collectAsState()
    val isLiked = song.id in likedIds
    val artist = song.artist.takeIf { !isUnknownArtist(it) }

    AdaptiveModalSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Before the insets and the padding, so the last row can be
                // scrolled clear of the gesture bar rather than sitting under
                // it on a short window.
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SongOptionsHeader(song)

            // Queue. The two actions this sheet was built for, first and
            // together, because they are a pair: the only difference is where
            // in the queue the song lands.
            OptionGroup {
                OptionRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    title = stringResource(R.string.song_options_play_next),
                    subtitle = stringResource(R.string.song_options_play_next_subtitle),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        viewModel.playNext(song)
                        onDismiss()
                    }
                )
                OptionRowDivider()
                OptionRow(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = stringResource(R.string.song_options_add_to_queue),
                    subtitle = stringResource(R.string.song_options_add_to_queue_subtitle),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        viewModel.addToQueue(song)
                        onDismiss()
                    }
                )
            }

            // The way into acting on several songs at once: this one ticked,
            // and every song row a tap from joining it.
            if (onSelect != null) {
                OptionGroup {
                    OptionRow(
                        icon = Icons.Rounded.Checklist,
                        title = stringResource(R.string.sel_select),
                        subtitle = stringResource(R.string.local_sel_select_subtitle),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSelect()
                            onDismiss()
                        }
                    )
                }
            }

            // Library. What keeping this song looks like: a playlist, the liked
            // list, or the device.
            OptionGroup {
                OptionRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    title = stringResource(R.string.song_options_add_to_playlist),
                    trailing = OptionRowTrailing.CHEVRON,
                    onClick = { showPlaylists = true }
                )
                OptionRowDivider()
                OptionRow(
                    icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    title = if (isLiked) {
                        stringResource(R.string.song_options_remove_from_liked)
                    } else {
                        stringResource(R.string.song_options_like)
                    },
                    iconTint = if (isLiked) MaterialTheme.colorScheme.primary else null,
                    onClick = {
                        haptics.performHapticFeedback(
                            if (isLiked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
                        )
                        viewModel.toggleLike(song)
                    }
                )

            }

            // The creator, where the caller has a page to send them to.
            if (onArtistClick != null && artist != null) {
                OptionGroup {
                    // One row per artist of a collaboration, each opening
                    // its own page.
                    com.ivor.ivormusic.ui.artist.artistMenuNames(artist, song.artistCredits)
                        .forEachIndexed { index, name ->
                            if (index > 0) OptionRowDivider()
                            OptionRow(
                                icon = Icons.Rounded.AccountCircle,
                                title = stringResource(R.string.song_options_go_to_artist, name),
                                trailing = OptionRowTrailing.CHEVRON,
                                onClick = {
                                    // Terminal: the sheet is over a screen the artist
                                    // page is about to replace, and leaving it open
                                    // would put it on top of the destination.
                                    onDismiss()
                                    onArtistClick(name)
                                }
                            )
                        }
                }
            }
        }
    }
}
