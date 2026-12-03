package com.ivor.ivormusic.service

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import com.ivor.ivormusic.data.Song
import com.ivor.ivormusic.data.SongSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.mockito.Mockito.*

/** The real callback with cached data; using device-library fixtures. */
class MusicServiceBrowserTest {
    private class Fixture(scope: CoroutineScope) : AutoCloseable {
        val service = MusicService()
        private val ownedScope = CoroutineScope(scope.coroutineContext + SupervisorJob())
        val songs = MediaBrowseCache<String, List<Song>>(ownedScope)
        val session = mock(MediaLibrarySession::class.java)
        val browser = mock(MediaSession.ControllerInfo::class.java)
        val callback: MediaLibrarySession.Callback
        init {
            set("serviceScope", ownedScope)
            // Nothing these tests reach loads from a repository: every answer is in the caches.
            val unused: () -> Nothing = { error("not reached in these tests") }
            set("browseTree", MusicBrowseTree(
                context = service,
                mainScope = ownedScope,
                ioScope = ownedScope,
                likedSongs = unused,
                statsRepository = unused,
                songRepository = unused,
                preferences = unused,
                notifyChildrenChanged = { _, _ -> },
                localSongCache = songs,
            ))
            val type = MusicService::class.java.declaredClasses.single { it.simpleName == "LibrarySessionCallback" }
            callback = type.getDeclaredConstructor(MusicService::class.java).apply { isAccessible = true }
                .newInstance(service) as MediaLibrarySession.Callback
        }
        private fun set(name: String, value: Any) {
            MusicService::class.java.getDeclaredField(name).apply { isAccessible = true }.set(service, value)
        }
        override fun close() {
            ownedScope.cancel()
            val field = MusicService::class.java.getDeclaredField("resolveScope").apply { isAccessible = true }
            (field.get(service) as CoroutineScope).cancel()
        }
    }

    @Test fun `connection grants browse and search commands`() = runBlocking {
        // The default-returning Android test jar leaves static constants null.
        // Supply the real platform invariant while testing the actual callback.
        val unsafeField = sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        val unsafe = unsafeField.get(null) as sun.misc.Unsafe
        val emptyField = Bundle::class.java.getField("EMPTY")
        val base = unsafe.staticFieldBase(emptyField)
        val offset = unsafe.staticFieldOffset(emptyField)
        val previous = unsafe.getObject(base, offset)
        if (previous == null) unsafe.putObject(base, offset, Bundle())
        try { Fixture(this).use { f ->
            val result = f.callback.onConnect(f.session, f.browser)
            assertTrue(result.isAccepted)
            for (command in listOf(
                SessionCommand.COMMAND_CODE_LIBRARY_GET_LIBRARY_ROOT,
                SessionCommand.COMMAND_CODE_LIBRARY_GET_CHILDREN,
                SessionCommand.COMMAND_CODE_LIBRARY_GET_ITEM,
                SessionCommand.COMMAND_CODE_LIBRARY_SUBSCRIBE,
                SessionCommand.COMMAND_CODE_LIBRARY_SEARCH,
                SessionCommand.COMMAND_CODE_LIBRARY_GET_SEARCH_RESULT,
            )) assertTrue("missing command $command", result.availableSessionCommands.contains(command))
        } } finally { if (previous == null) unsafe.putObject(base, offset, null) }
    }

    @Test fun `search signals legacy completion and retains results per query`() = runBlocking {
        Fixture(this).use { f ->
            val uri = mock(Uri::class.java)
            `when`(uri.scheme).thenReturn("file")
            f.songs.get("LOCAL_SONGS") {
                listOf(
                    Song("a", "First", "Artist", "Album", 1000, uri = uri),
                    Song("b", "Second", "Artist", "Album", 1000, source = SongSource.YOUTUBE),
                )
            }
            assertEquals(LibraryResult.RESULT_SUCCESS, f.callback.onSearch(f.session, f.browser, "first", null).await().resultCode)
            f.callback.onSearch(f.session, f.browser, "second", null).await()
            verify(f.session).notifySearchResultChanged(f.browser, "first", 1, null)
            verify(f.session).notifySearchResultChanged(f.browser, "second", 0, null)
            val result = f.callback.onGetSearchResult(f.session, f.browser, "first", 0, Int.MAX_VALUE, null).await()
            assertEquals(listOf("a"), result.value!!.map { it.mediaId })
        }
    }

    @Test fun `ID-only device playback reconstructs its content URI`() = runBlocking {
        Fixture(this).use { f ->
            val uri = mock(Uri::class.java)
            `when`(uri.scheme).thenReturn("content")
            `when`(uri.toString()).thenReturn("content://media/external/audio/media/42")
            f.songs.get("LOCAL_SONGS") { listOf(Song("42", "Local", "Artist", "Album", 1000, uri = uri)) }
            val rows = f.callback.onAddMediaItems(f.session, f.browser,
                mutableListOf(MediaItem.Builder().setMediaId("42").build())).await()
            assertEquals(uri, rows.single().localConfiguration!!.uri)
            assertEquals("Local", rows.single().mediaMetadata.title)
        }
    }

    @Test fun `voice playback uses the matching device file`() = runBlocking {
        Fixture(this).use { f ->
            val uri = mock(Uri::class.java)
            `when`(uri.scheme).thenReturn("file")
            f.songs.get("LOCAL_SONGS") { listOf(Song("42", "Local", "Artist", "Album", 1000, uri = uri)) }
            val request = MediaItem.Builder()
                .setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery("artist local").build())
                .build()
            val row = f.callback.onAddMediaItems(f.session, f.browser, mutableListOf(request)).await().single()
            assertEquals("42", row.mediaId)
            assertEquals(uri, row.localConfiguration?.uri)
        }
    }

    @Test fun `set media items filters remote rows and remaps the selected position`() = runBlocking {
        Fixture(this).use { f ->
            val localUri = mock(Uri::class.java)
            `when`(localUri.scheme).thenReturn("content")
            val remoteUri = mock(Uri::class.java)
            `when`(remoteUri.scheme).thenReturn("https")
            val remote = MediaItem.Builder().setMediaId("remote").setUri(remoteUri).build()
            val local = MediaItem.Builder().setMediaId("local").setUri(localUri)
                .setMediaMetadata(androidx.media3.common.MediaMetadata.Builder().setArtworkUri(remoteUri).build())
                .build()
            val preserved = f.callback.onSetMediaItems(
                f.session, f.browser, mutableListOf(remote, local), 1, 2_000L,
            ).await()
            assertEquals("local", preserved.mediaItems.single().mediaId)
            assertNull(preserved.mediaItems.single().mediaMetadata.artworkUri)
            assertEquals(0, preserved.startIndex)
            assertEquals(2_000L, preserved.startPositionMs)

            val remapped = f.callback.onSetMediaItems(
                f.session, f.browser, mutableListOf(remote, local), 0, 2_000L,
            ).await()
            assertEquals(0, remapped.startIndex)
            assertEquals(C.TIME_UNSET, remapped.startPositionMs)
        }
    }
}
