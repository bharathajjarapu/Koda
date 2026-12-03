package com.ivor.ivormusic.service

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

/** Moves past an unreadable device track on the player's application thread. */
@UnstableApi
internal class PlaybackRecovery(
    private val player: () -> Player,
    private val announce: (failed: MediaItem, outcome: String) -> Unit,
) {
    // Failures since a song last played: Repeat All wraps, so a queue where
    // nothing is readable must still stop after one pass.
    private var failedInARow = 0

    fun onPlayed() {
        failedInARow = 0
    }

    fun onError() {
        val player = player()
        val failed = player.currentMediaItem ?: return
        failedInARow++
        if (player.hasNextMediaItem() && failedInARow < player.mediaItemCount) {
            player.seekToNextMediaItem()
            player.prepare()
            announce(failed, MusicService.FAILURE_SKIPPED)
        } else {
            failedInARow = 0
            player.stop()
            announce(failed, MusicService.FAILURE_STOPPED)
        }
    }
}
