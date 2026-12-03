package com.ivor.ivormusic.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The profile-scoped section is the half of a backup no compiler checks: the
 * store names are restated here and in [BackupRepository], and a field left out
 * of the round trip is dropped silently by every backup taken afterwards.
 */
class BackupProfileDataTest {

    private fun manifest() = BackupManifest(
        formatVersion = BackupTransfer.FORMAT_VERSION,
        appVersionName = "test",
        appVersionCode = 1,
        createdAt = 0L,
        device = null,
    )

    private fun roundTrip(snapshot: BackupSnapshot): BackupSnapshot? {
        val out = ByteArrayOutputStream()
        BackupTransfer.write(snapshot, out)
        return BackupTransfer.read(ByteArrayInputStream(out.toByteArray()))
    }

    @Test
    fun `every profile-scoped store survives a round trip`() {
        val data = BackupProfileData(
            playHistory = """[{"songId":"s1","title":"T","artist":"A","album":"B","timestamp":1,"duration":2}]""",
            likedSongIds = setOf("s1", "s2"),
            likedSongs = """[{"id":"s1","title":"T"}]""",
            searchHistory = "first|second",
        )

        val restored = roundTrip(
            BackupSnapshot(manifest = manifest(), profileData = mapOf("p1" to data))
        )

        assertNotNull(restored)
        assertEquals(data, restored!!.profileData["p1"])
    }

    @Test
    fun `each per-profile history store alone makes a profile worth carrying`() {
        listOf(
            BackupProfileData(playHistory = "[]"),
            BackupProfileData(likedSongIds = setOf("s1")),
            BackupProfileData(likedSongs = "[]"),
            BackupProfileData(searchHistory = "q"),
        ).forEach { assertEquals(false, it.isEmpty) }
    }

    @Test
    fun `a version-1 backup still reads, and one from a newer format is refused`() {
        val old = roundTrip(
            BackupSnapshot(manifest = manifest().copy(formatVersion = 1))
        )
        assertNotNull(old)
        assertEquals(1, old!!.manifest.formatVersion)
        assertTrue(old.manifest.formatVersion < BackupTransfer.FORMAT_PROFILE_HISTORY)

        val newer = runCatching {
            roundTrip(BackupSnapshot(manifest = manifest().copy(formatVersion = BackupTransfer.FORMAT_VERSION + 1)))
        }
        assertTrue(newer.exceptionOrNull() is UnsupportedBackupException)
    }

    @Test
    fun `legacy accounts keep their profile ids and local history`() {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            val entries = mapOf(
                "manifest.json" to manifest().toJson().toString(),
                "profiles.json" to """{"activeProfileId":"p1","profiles":[
                    {"id":"p1","kind":"YOUTUBE","name":"Music","addedAt":7,
                     "datasyncId":"old-account","pageId":"old-channel","avatarUrl":"old-avatar"}]}""",
                "profile-data.json" to """{"p1":{"watchHistory":"[]","subscriptions":"[]",
                    "playHistory":"[]","likedSongIds":["s1"],"searchHistory":"test"},
                    "retired-only":{"uploadMutes":["old-channel"]}}""",
            )
            entries.forEach { (name, data) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(data.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }

        val restored = BackupTransfer.read(ByteArrayInputStream(bytes.toByteArray()))!!
        assertEquals("p1", restored.activeProfileId)
        assertEquals(listOf(BackupProfile("p1", "Music", 7L)), restored.profiles)
        assertEquals(BackupProfileData(playHistory = "[]", likedSongIds = setOf("s1"), searchHistory = "test"),
            restored.profileData["p1"])
        assertEquals(setOf("p1"), restored.profileData.keys)
    }
}
