package com.ivor.ivormusic.service

import android.net.Uri
import android.os.Bundle
import androidx.media3.session.MediaSession
import com.ivor.ivormusic.data.MusicQueueItem
import com.ivor.ivormusic.data.PlaybackSession
import com.ivor.ivormusic.data.PlaybackSessionRepository
import com.ivor.ivormusic.data.ThemePreferences
import com.ivor.ivormusic.data.Song
import com.ivor.ivormusic.data.SongSource
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.ExecutionException
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.ivor.ivormusic.data.AudioProfileStore
import java.lang.reflect.Proxy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.mockito.Mockito.*

/** Real service methods with controllable players. */
class MusicServiceOccurrenceTest {
    private fun deviceUri(id: String): Uri = mock(Uri::class.java).also { uri ->
        `when`(uri.toString()).thenReturn("content://media/external/audio/media/$id")
        `when`(uri.scheme).thenReturn("content")
    }

    private fun item(id: String, occurrence: String): MediaItem {
        val extras = mock(Bundle::class.java)
        `when`(extras.getString(EXTRA_QUEUE_ITEM_ID)).thenReturn(occurrence)
        return MediaItem.Builder().setMediaId(id).setUri(deviceUri(id))
            .setMediaMetadata(MediaMetadata.Builder().setTitle(id).setExtras(extras).build()).build()
    }

    private class TestPlayer {
        val items = mutableListOf<MediaItem>()
        var index = 0
        var position = 0L
        var volume = 1f
        var playing = false
        var parameters = PlaybackParameters.DEFAULT
        var nextIndex: Int? = null
        var previousIndex: Int? = null
        var repeatMode = Player.REPEAT_MODE_OFF
        var onSeek: (() -> Unit)? = null
        val seeks = mutableListOf<Pair<Int, Long>>()
        var prepares = 0
        val player = Proxy.newProxyInstance(ExoPlayer::class.java.classLoader, arrayOf(ExoPlayer::class.java)) { _, method, args ->
            when (method.name) {
                "getMediaItemCount" -> items.size
                "getCurrentMediaItemIndex" -> index
                "getCurrentMediaItem" -> items.getOrNull(index)
                "getMediaItemAt" -> items[args!![0] as Int]
                "getNextMediaItemIndex" -> nextIndex ?: if (index + 1 < items.size) index + 1 else -1
                "getPreviousMediaItemIndex" -> previousIndex ?: index - 1
                "hasNextMediaItem" -> index + 1 < items.size || (repeatMode == Player.REPEAT_MODE_ALL && items.isNotEmpty())
                "seekToNextMediaItem" -> {
                    index = (index + 1) % items.size
                    position = C.TIME_UNSET
                    seeks += index to position
                    null
                }
                "getRepeatMode" -> repeatMode
                "getShuffleModeEnabled" -> false
                "getCurrentPosition" -> position
                "getDuration" -> 10_000L
                "getPlaybackState" -> Player.STATE_READY
                "getPlayerError" -> null
                "getPlayWhenReady", "isPlaying" -> playing
                "getPlaybackParameters" -> parameters
                "setPlaybackParameters" -> { parameters = args!![0] as PlaybackParameters; null }
                "getVolume" -> volume
                "setVolume" -> { volume = args!![0] as Float; null }
                "seekTo" -> {
                    if (args!!.size == 1) position = args[0] as Long
                    else { index = args[0] as Int; position = args[1] as Long }
                    seeks += index to position
                    onSeek?.invoke()
                    null
                }
                "setMediaItem" -> {
                    items.clear()
                    items += args!![0] as MediaItem
                    index = 0
                    position = args[1] as Long
                    null
                }
                "setPlayWhenReady" -> { playing = args!![0] as Boolean; null }
                "play" -> { playing = true; null }
                "pause", "stop" -> { playing = false; null }
                "clearMediaItems" -> { items.clear(); null }
                "prepare" -> { prepares++; null }
                "release", "setShuffleOrder" -> null
                "getShuffleOrder" -> androidx.media3.exoplayer.source.ShuffleOrder.UnshuffledShuffleOrder(items.size)
                else -> error("Unexpected player call: ${method.name}")
            }
        } as ExoPlayer
    }

    private class Fixture(scope: CoroutineScope) : AutoCloseable {
        private val ownedScope = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
        val service = MusicService()
        val outgoing = TestPlayer()
        val incoming = TestPlayer()
        private var built = 0
        val engine = CrossfadeEngine(ownedScope, { if (built++ == 0) outgoing.player else incoming.player }, {}, { 1f })
        init {
            set("engine", engine)
            set("serviceScope", ownedScope)
            set("isAutoMixEnabled", false)
            set("audioProfileStore", mock(AudioProfileStore::class.java))
        }
        fun set(name: String, value: Any) {
            MusicService::class.java.getDeclaredField(name).apply { isAccessible = true }.set(service, value)
        }
        fun get(name: String): Any? = MusicService::class.java.getDeclaredField(name).apply { isAccessible = true }.get(service)
        /** A property built on first use, which has a getter rather than a field. */
        @Suppress("UNCHECKED_CAST")
        fun <T> property(name: String): T =
            MusicService::class.java.getDeclaredMethod("get" + name.replaceFirstChar { it.uppercase() })
                .apply { isAccessible = true }.invoke(service) as T
        fun call(name: String, vararg args: Any) {
            MusicService::class.java.declaredMethods.single { it.name == name }.apply { isAccessible = true }.invoke(service, *args)
        }
        override fun close() {
            ownedScope.cancel()
            (get("fadeVolumeJob") as? Job)?.cancel()
            (get("resolveScope") as CoroutineScope).cancel()
            engine.release()
        }
    }

    @Test fun `repeated intercepted Next presses advance immediately`() = runBlocking {
        Fixture(this).use { f ->
            f.outgoing.items += listOf(item("a", "a1"), item("b", "b1"), item("c", "c1"), item("d", "d1"))
            val callbackClass = MusicService::class.java.declaredClasses.single { it.simpleName == "LibrarySessionCallback" }
            val callback = callbackClass.getDeclaredConstructor(MusicService::class.java)
                .apply { isAccessible = true }.newInstance(f.service) as MediaSession.Callback
            val indices = mutableListOf<Int>()
            repeat(3) {
                assertEquals(androidx.media3.session.SessionResult.RESULT_ERROR_NOT_SUPPORTED,
                    callback.onPlayerCommandRequest(mock(MediaSession::class.java), mock(MediaSession.ControllerInfo::class.java), Player.COMMAND_SEEK_TO_NEXT))
                indices += f.outgoing.index
            }
            assertEquals(listOf(1, 2, 3), indices)
        }
    }

    @Test fun `repeated Previous presses advance backwards immediately`() = runBlocking {
        Fixture(this).use { f ->
            f.outgoing.items += listOf(item("a", "a1"), item("b", "b1"), item("c", "c1"))
            f.outgoing.index = 2
            f.call("requestManualSkip", false, false)
            f.call("requestManualSkip", false, false)
            assertEquals(listOf(1 to 0L, 0 to 0L), f.outgoing.seeks)
        }
    }

    @Test fun `manual fallback restores ducked gain without any media transition callback`() = runBlocking {
        Fixture(this).use { f ->
            f.outgoing.items += listOf(item("a", "a1"), item("b", "b1"))
            f.engine.duckGain = 0.4f
            f.call("requestManualTransition", 1)
            delay(30L)
            assertEquals(1, f.outgoing.index)
            assertTrue(f.outgoing.playing)
            assertFalse(f.engine.isFading)
            assertTrue((f.get("fadeVolumeJob") as? Job)?.isActive != true)
            assertEquals(0.4f, f.outgoing.volume, 0.001f)
        }
    }

    @Test fun `next at the end of a nonempty queue restarts instead of disappearing`() = runBlocking {
        Fixture(this).use { f ->
            f.outgoing.items += item("only", "only1")
            f.outgoing.position = 5_000L
            f.call("requestManualSkip", true, true)
            assertEquals(listOf(0 to 0L), f.outgoing.seeks)
            assertTrue(f.outgoing.playing)
        }
    }

    @Test fun `cancelled fade-in restores live gain when no other writer owns playback`() = runBlocking {
        Fixture(this).use { f ->
            f.outgoing.items += item("a", "a1")
            f.outgoing.playing = true
            f.engine.duckGain = 0.4f
            f.call("performSkipFadeIn")
            delay(35L)
            (f.get("fadeVolumeJob") as Job).cancel()
            delay(30L)
            assertEquals(0.4f, f.outgoing.volume, 0.001f)
        }
    }

    @Test fun `missing current item cannot strand a cancelled fade at partial volume`() = runBlocking {
        Fixture(this).use { f ->
            f.outgoing.playing = true
            f.outgoing.volume = 0f
            f.call("performSkipFadeIn")
            assertEquals(1f, f.outgoing.volume, 0.001f)
        }
    }

    @Test fun `manual selection uses playback order and distinct duplicate rows`() = runBlocking {
        Fixture(this).use { f ->
            f.outgoing.items += listOf(item("a", "a1"), item("b", "b1"), item("a", "a2"))
            f.outgoing.nextIndex = 2 // The player's shuffle successor, not index + 1.
            f.call("requestManualSkip", true, true)
            assertEquals(2, f.outgoing.index)
            assertEquals("a2", f.outgoing.player.currentMediaItem!!.queueItemId)
            f.outgoing.previousIndex = 1
            f.call("requestManualSkip", false, false)
            assertEquals(1, f.outgoing.index)
        }
    }

    @Test fun `manual Next overrides repeat one and Previous restart still takes effect`() = runBlocking {
        Fixture(this).use { f ->
            f.outgoing.items += listOf(item("a", "a1"), item("b", "b1"))
            f.outgoing.repeatMode = Player.REPEAT_MODE_ONE
            f.outgoing.nextIndex = 0
            f.call("requestManualSkip", true, true)
            assertEquals(1, f.outgoing.index)
            f.outgoing.position = 5_000L
            f.call("requestManualSkip", false, true)
            assertEquals(listOf(1 to 0L, 1 to 0L), f.outgoing.seeks)
            assertEquals(1f, f.outgoing.volume, 0.001f)
        }
    }

    @Test fun `manual selection fade preserves a later seek and pause`() = runBlocking {
        Fixture(this).use { f ->
            f.outgoing.items += listOf(item("a", "a1"), item("b", "b1"))
            val listenerClass = MusicService::class.java.declaredClasses.single { it.simpleName == "PlayerEventListener" }
            val listener = listenerClass.getDeclaredConstructor(MusicService::class.java)
                .apply { isAccessible = true }.newInstance(f.service) as Player.Listener
            f.outgoing.onSeek = {
                listener.onMediaItemTransition(f.outgoing.player.currentMediaItem, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
            }
            f.call("requestManualTransition", 1)
            assertEquals(1, f.outgoing.index)
            f.outgoing.onSeek = null
            f.outgoing.position = 7_000L
            f.outgoing.playing = false
            (f.get("fadeVolumeJob") as? Job)?.join()
            assertEquals("b1", f.outgoing.items[1].queueItemId)
            assertEquals(7_000L, f.outgoing.position)
            assertFalse(f.outgoing.playing)
            assertEquals(1f, f.outgoing.volume, 0.001f)
        }
    }

    @Test fun `old fade cleanup cannot overwrite a newer volume writer`() = runBlocking {
        Fixture(this).use { f ->
            f.outgoing.items += item("a", "a1")
            f.call("performSkipFadeIn")
            val old = f.get("fadeVolumeJob") as Job
            f.call("performSkipFadeIn")
            val next = f.get("fadeVolumeJob") as Job
            old.join()
            assertSame(next, f.get("fadeVolumeJob"))
            next.join()
            assertNull(f.get("fadeVolumeJob"))
            assertEquals(1f, f.outgoing.volume, 0.001f)
        }
    }

    @Test fun `fade cleanup leaves engine-owned overlap volumes alone`() = runBlocking {
        Fixture(this).use { f ->
            f.outgoing.items += listOf(item("a", "a1"), item("b", "b1"))
            f.outgoing.playing = true
            f.call("performSkipFadeIn")
            val fade = f.get("fadeVolumeJob") as Job
            assertTrue(f.engine.startTransition(f.outgoing.items[1], 500L, targetIndex = 1))
            f.outgoing.volume = 0.37f
            fade.join()
            assertTrue(f.engine.isFading)
            assertEquals(0.37f, f.outgoing.volume, 0.001f)
        }
    }

    @Test fun `manual skip with crossfade off remains immediate and at full gain`() = runBlocking {
        Fixture(this).use { f ->
            f.set("isCrossfadeEnabled", false)
            f.outgoing.items += listOf(item("a", "a1"), item("b", "b1"))
            f.call("requestManualTransition", 1)
            assertEquals(listOf(1 to 0L), f.outgoing.seeks)
            assertEquals(1f, f.outgoing.volume, 0.001f)
            assertNull(f.get("fadeVolumeJob"))
        }
    }

    @Test fun `external controller duplicate rows and repeated requests acquire distinct occurrences`() = runBlocking {
        Fixture(this).use { f ->
            mockConstruction(Bundle::class.java) { bundle, _ ->
                val strings = mutableMapOf<String, String>()
                doAnswer { call -> strings[call.arguments[0] as String] = call.arguments[1] as String; null }
                    .`when`(bundle).putString(anyString(), anyString())
                doAnswer { call -> strings[call.arguments[0] as String] }
                    .`when`(bundle).getString(anyString())
            }.use {
                val requested = f.property<RequestedMediaItems>("requestedItems")
                val external = MediaItem.Builder().setMediaId("same").setUri(deviceUri("same"))
                    .setMediaMetadata(MediaMetadata.Builder().setTitle("same").build()).build()
                val (first, duplicate) = requested.resolve(listOf(external, external)).await()
                val retapped = requested.resolve(listOf(external)).await().single()
                assertNotNull("external items need occurrence IDs too", first.queueItemId)
                assertFalse(first.isSameQueueItemAs(duplicate))
                assertFalse(first.isSameQueueItemAs(retapped))
            }
        }
    }

    @Test fun `queued playback resumption refuses a player that acquired a new queue`() = runBlocking {
        Fixture(this).use { f ->
            // Run the old IO future on this test dispatcher so the file read is
            // held until another controller has installed its queue.
            val originalScope = f.get("resolveScope")!!
            f.set("resolveScope", this)
            val preferences = mock(ThemePreferences::class.java)
            val saved = Song(id = "saved", title = "Saved", artist = "Artist", album = "", duration = 10_000L, uri = deviceUri("saved"))
            `when`(preferences.getLastPlayedSong()).thenReturn(saved)
            f.set("themePreferences", preferences)
            mockConstruction(PlaybackSessionRepository::class.java).use {
                val session = mock(MediaSession::class.java)
                `when`(session.player).thenReturn(f.outgoing.player)
                val callbackClass = MusicService::class.java.declaredClasses.single { it.simpleName == "LibrarySessionCallback" }
                val callback = callbackClass.getDeclaredConstructor(MusicService::class.java)
                    .apply { isAccessible = true }.newInstance(f.service)
                val resume = callbackClass.getDeclaredMethod("onPlaybackResumption", MediaSession::class.java, MediaSession.ControllerInfo::class.java, Boolean::class.javaPrimitiveType)
                    .apply { isAccessible = true }
                val future = resume.invoke(callback, session, mock(MediaSession.ControllerInfo::class.java), true) as ListenableFuture<*>
                f.set("resolveScope", originalScope)
                f.outgoing.items += item("chosen", "chosen1")
                delay(20)
                assertTrue(future.isDone)
                try {
                    future.get()
                    fail("Media3 would apply this stale saved queue over the new selection")
                } catch (_: ExecutionException) {
                    // Media3 only applies a resumption queue on success.
                }
            }
        }
    }

    @Test fun `metadata-only resumption still returns saved metadata with an occupied player`() = runBlocking {
        Fixture(this).use { f ->
            val originalScope = f.get("resolveScope")!!
            val preferences = mock(ThemePreferences::class.java)
            val saved = Song(id = "saved", title = "Saved", artist = "Artist", album = "", duration = 10_000L, uri = deviceUri("saved"))
            `when`(preferences.getLastPlayedSong()).thenReturn(saved)
            f.set("themePreferences", preferences)
            mockConstruction(PlaybackSessionRepository::class.java).use {
                val session = mock(MediaSession::class.java)
                `when`(session.player).thenReturn(f.outgoing.player)
                f.outgoing.items += item("chosen", "chosen1")
                val callbackClass = MusicService::class.java.declaredClasses.single { it.simpleName == "LibrarySessionCallback" }
                val callback = callbackClass.getDeclaredConstructor(MusicService::class.java)
                    .apply { isAccessible = true }.newInstance(f.service) as MediaSession.Callback
                f.set("resolveScope", this)
                val future = callback.onPlaybackResumption(session, mock(MediaSession.ControllerInfo::class.java), false)
                f.set("resolveScope", originalScope)
                delay(20)
                assertTrue(future.isDone)
                assertEquals("saved", future.get().mediaItems.single().mediaId)
                assertEquals("chosen1", f.outgoing.items.single().queueItemId)
            }
        }
    }

    @Test fun `restoration filters a legacy remote row and keeps the saved device shuffle order`() = runBlocking {
        Fixture(this).use { f ->
            val preferences = mock(ThemePreferences::class.java)
            `when`(preferences.isPlaybackShuffleEnabled()).thenReturn(true)
            f.set("themePreferences", preferences)
            val first = Song("first", "First", "Artist", "", 10_000L, uri = deviceUri("first"))
            val second = first.copy(id = "second", uri = deviceUri("second"))
            val remote = first.copy(id = "remote", uri = null, source = SongSource.YOUTUBE)
            val session = PlaybackSession(
                queue = listOf(MusicQueueItem("a", first), MusicQueueItem("b", remote), MusicQueueItem("c", second)),
                currentIndex = 1,
                positionMs = 3_000L,
                savedAt = 1L,
                playOrder = listOf(2, 1, 0),
            )
            mockConstruction(PlaybackSessionRepository::class.java) { repository, _ ->
                `when`(repository.load()).thenReturn(session)
            }.use {
                val restore = MusicService::class.java.getDeclaredMethod("loadPlaybackResumption")
                    .apply { isAccessible = true }
                val result = restore.invoke(f.service) as Pair<*, *>
                val playback = result.first as MediaSession.MediaItemsWithStartPosition
                assertEquals(listOf("second", "first"), playback.mediaItems.map { it.mediaId })
                assertEquals(1, playback.startIndex)
                assertEquals(0L, playback.startPositionMs)
                assertEquals(listOf("a", "c"), result.second)
            }
        }
    }

    @Test fun `failed device track prepares the next row and stops after one failed pass`() {
        val player = TestPlayer().apply {
            items += listOf(item("a", "a1"), item("b", "b1"))
            nextIndex = 0
            repeatMode = Player.REPEAT_MODE_ALL
            playing = true
        }
        val failures = mutableListOf<Pair<String, String>>()
        val recovery = PlaybackRecovery({ player.player }) { item, outcome ->
            failures += item.mediaId to outcome
        }
        recovery.onError()
        assertEquals(listOf(1 to C.TIME_UNSET), player.seeks)
        assertEquals(1, player.prepares)
        assertTrue(player.playing)
        recovery.onError()
        assertEquals(listOf(1 to C.TIME_UNSET), player.seeks)
        assertFalse(player.playing)
        assertEquals(listOf("a" to MusicService.FAILURE_SKIPPED, "b" to MusicService.FAILURE_STOPPED), failures)
    }

    @Test fun `Repeat All wraps past a failed last row once a song has played`() {
        val player = TestPlayer().apply {
            items += listOf(item("a", "a1"), item("b", "b1"))
            index = 1
            repeatMode = Player.REPEAT_MODE_ALL
            playing = true
        }
        val failures = mutableListOf<String>()
        val recovery = PlaybackRecovery({ player.player }) { _, outcome -> failures += outcome }
        recovery.onPlayed()
        recovery.onError()
        assertEquals(listOf(0 to C.TIME_UNSET), player.seeks)
        assertEquals(listOf(MusicService.FAILURE_SKIPPED), failures)
    }

    @Test fun `a stale fade restores the current ducked volume`() = runBlocking {
        Fixture(this).use { f ->
            f.outgoing.items += item("a", "a1")
            f.call("performSkipFadeIn")
            delay(35)
            f.outgoing.items[0] = item("b", "b1")
            f.outgoing.playing = true
            f.engine.duckGain = 0.4f
            f.outgoing.volume = 0.1f
            delay(350)
            assertEquals(0.4f, f.outgoing.volume, 0.001f)
            assertNull(f.get("fadeVolumeJob"))
        }
    }
}
