package com.ivor.ivormusic.data

import com.ivor.ivormusic.util.KLog

import android.content.Context
import android.net.Uri
import android.os.Build
import com.ivor.ivormusic.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Collects this install into a backup, and puts one back.
 *
 * The device half of [BackupTransfer]. Everything about *what* is in a backup
 * lives here as two allowlists - preference files and stored files - because
 * the alternative, a hand-written serializer per store, is the same failure
 * `buildSettingsSearchIndex` has: a new setting is added, nobody remembers the
 * second place, and the omission is silent until someone restores a backup and
 * finds it missing. A preference file is copied key by key, so **every setting
 * added from now on rides along for free**, including ones nobody thought
 * about here.
 *
 * The cost of that choice is that the exclusions have to be deliberate, and
 * each one below is a thing that would be actively wrong to carry rather than
 * merely useless.
 *
 * ## Restore replaces; it does not merge
 *
 * A backup exists to move an install or recover one, so applying one makes
 * this install *become* that one: every store in the allowlist is cleared
 * before the backup's copy is written. The profile roster is merged by ID.
 *
 * ## Applying a backup ends with a process restart
 *
 * There is no DI here, so a restore cannot reach the state it has just
 * invalidated: every ViewModel holds its own [ThemePreferences] whose
 * StateFlows do not cross instances, some stores hold process-wide companion
 * caches seeded once, `MusicService` holds a repository and a media session of
 * its own, and `SharedPreferences` itself serves reads from an in-memory map
 * that a raw file write would not disturb. Hot-reloading all of that is a
 * long list with no compiler behind it and one omission means a restored
 * install that is half the old one. Restarting is one line and correct by
 * construction. Writes therefore use `commit()`, not `apply()`, because the
 * process is about to be killed.
 */
class BackupRepository(context: Context) {

    private val appContext = context.applicationContext

    // ---------------- What is in a backup ----------------

    companion object {
        private const val TAG = "BackupRepository"

        /** Where the last-backup timestamp lives, for the Settings hub row. */
        private const val STATE_PREFS = "koda_backup_state"
        private const val KEY_LAST_BACKUP_AT = "last_backup_at"

        /**
         * Device-wide preference files carried verbatim, key by key.
         *
         * Profile history and likes travel by profile ID. The roster is
         * carried separately, and incognito describes the current session.
         */
        private val PREFERENCE_FILES = listOf(
            "ivor_music_theme_prefs",   // every setting, palette and player style
            "koda_icon_styles",         // icon looks the user mixed themselves
            "koda_player_layouts"       // custom player layouts (PlayerLayoutStore)
        )

        /**
         * Keys skipped inside an otherwise-copied preference file.
         *
         * The last-played snapshot describes a playback session rather than a
         * preference. Restoring one points the resume UI at a song this
         * install has no queue for, on a device that was never playing it.
         */
        private val EXCLUDED_PREFERENCE_KEYS: Map<String, Set<String>> = mapOf(
            "ivor_music_theme_prefs" to setOf(
                // Retired keys can still be present on disk or in older archives.
                "auto_load_queue",
                "cache_enabled",
                "caption_background",
                "caption_language_code",
                "caption_text_color",
                "caption_text_size",
                "captions_enabled",
                "compact_video_home",
                "content_region",
                "default_video_quality",
                "discord_presence",
                "download_music_lyrics",
                "download_music_quality",
                "download_video_quality",
                "fast_subscription_feed",
                "hide_watched_in_feed",
                "home_hidden_sections",
                "home_mode_toggle_enabled",
                "home_top_bar_always_downloads",
                "inline_previews",
                "last_music_tab",
                "last_video_tab",
                "live_download_updates",
                "load_local_songs",
                "load_local_songs_default_migrated",
                "local_only_mode",
                "lyrics_allow_plain_text",
                "lyrics_disabled_providers",
                "lyrics_prefer_synced",
                "lyrics_provider_order",
                "lyrics_remote_enabled",
                "max_cache_size_mb",
                "motion_artwork",
                "motion_artwork_quality",
                "motion_artwork_wifi_only",
                "music_quality_mobile",
                "music_quality_wifi",
                "normalize_volume",
                "onboarding_completed",
                "pip_buttons",
                "playback_preload_enabled",
                "prefer_hdr_video",
                "private_downloads",
                "queue_skip_recently_played",
                "remember_video_brightness",
                "return_dislike",
                "save_video_history",
                "shorts_auto_advance",
                "shorts_cache_enabled",
                "shorts_enabled",
                "shorts_hard_block",
                "shorts_hidden_actions",
                "show_related_videos",
                "sponsorblock_actions",
                "sponsorblock_enabled",
                "sponsorblock_min_duration",
                "sponsorblock_notice",
                "sponsorblock_seekbar",
                "spotlight_home",
                "start_mode",
                "start_tab",
                "subscribe_target",
                "subscription_feed_order",
                "subscription_feed_period",
                "subscription_refresh_minutes",
                "subscription_source",
                "timed_comments_enabled",
                "upload_notifications_enabled",
                "video_autoplay",
                "video_brightness",
                "video_cache_enabled",
                "video_centre_buttons",
                "video_controls_hide_seconds",
                "video_double_tap_middle_pause",
                "video_feed_explore",
                "video_feed_hide_restricted",
                "video_feed_hide_watched_home",
                "video_feed_live",
                "video_feed_posts",
                "video_frame_interpolation",
                "video_frame_interpolation_max_fps",
                "video_frame_interpolation_player_on",
                "video_gesture_brightness",
                "video_gesture_hold_speed",
                "video_gesture_hold_speed_rate",
                "video_gesture_volume",
                "video_home_destination_order",
                "video_home_visible_destinations",
                "video_list_layout",
                "video_mode",
                "video_playback_speed",
                "video_quality_mobile",
                "video_quality_wifi",
                "video_recommendations_enabled",
                "video_repeat",
                "video_shader_preset",
                "video_shaders_brightness",
                "video_shaders_contrast",
                "video_shaders_custom_code",
                "video_shaders_enabled",
                "video_shaders_saturation",
                "video_shaders_sharpness",
                "video_show_captions",
                "video_show_fullscreen",
                "video_show_pip_button",
                "video_show_screen_lock",
                "video_show_speed_shortcut",
                "video_skip_seconds",
                "video_time_display",
                "last_song_id",
                "last_song_title",
                "last_song_artist",
                "last_song_album",
                "last_song_artwork",
                "last_song_duration",
                "last_song_uri",
                "last_song_album_id",
                "last_song_release_year",
                "last_song_release_type",
            )
        )

        /**
         * Directories under `filesDir` copied whole.
         *
         * `playlist_covers` is the reason the file is a zip: a chosen cover is
         * a photo the user cropped, and unlike a generated one there is
         * nothing to regenerate it from.
         */
        private val BACKED_UP_DIRECTORIES = listOf(
            "playlists",        // local music playlists, songs embedded
            "playlist_covers"   // generated and chosen artwork
        )

        /**
         * Individual files under `filesDir`.
         *
         * Playback position belongs to a session. Listening history and
         * likes travel by profile ID in [collectProfileData].
         */
        private val BACKED_UP_FILES = listOf(
            "audio_profiles.json"     // measured envelopes, for AutoMix
        )

        // The three allowlists above restate names that are private constants
        // in the stores that own them, and no compiler checks that. Renaming a
        // preference file or a stored file therefore silently drops it from
        // every backup taken afterwards, with no error anywhere - the same
        // failure mode buildSettingsSearchIndex has. If you rename one, rename
        // it here. Worth the trade: opening nine private constants up so this
        // file could reference them would put the coupling in nine places
        // instead of one.

        /** Names used by the restore preview and the manifest. */
        const val COUNT_PLAYLISTS = "playlists"
        const val COUNT_LIKED_SONGS = "likedSongs"
        const val COUNT_PLAY_HISTORY = "playHistory"
        const val COUNT_PROFILES = "profiles"
        const val COUNT_SETTINGS = "settings"

        /**
         * A name that sorts and reads well in a file manager a year from now,
         * which is where these are actually found again.
         */
        fun suggestedFileName(): String {
            val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date())
            return "koda-backup-$stamp.zip"
        }

        /**
         * When this install last wrote a backup, or null.
         *
         * A static read rather than a flow: the Settings hub row asks once as
         * it composes, and returning from the backup screen recomposes it.
         */
        fun lastBackupAt(context: Context): Long? =
            context.applicationContext
                .getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                .getLong(KEY_LAST_BACKUP_AT, 0L)
                .takeIf { it > 0L }
    }

    private val filesDir: File get() = appContext.filesDir

    // ---------------- Collecting ----------------

    /** Everything this install would put in a backup. */
    suspend fun collect(): BackupSnapshot = withContext(Dispatchers.IO) {
        val preferences = collectPreferences()
        val profileManager = ProfileManager(appContext)
        val profiles = profileManager.profiles.value
        val profileData = collectProfileData(profiles)
        val files = collectFiles()

        BackupSnapshot(
            manifest = BackupManifest(
                formatVersion = BackupTransfer.FORMAT_VERSION,
                appVersionName = BuildConfig.VERSION_NAME,
                appVersionCode = BuildConfig.VERSION_CODE,
                createdAt = System.currentTimeMillis(),
                device = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                contents = countContents(preferences, profiles, profileData, files)
            ),
            preferences = preferences,
            profiles = profiles.map { profile ->
                BackupProfile(
                    id = profile.id,
                    name = profile.name,
                    addedAt = profile.addedAt
                )
            },
            activeProfileId = profileManager.activeProfileId.value.takeIf { it.isNotBlank() },
            profileData = profileData,
            files = files
        )
    }

    /**
     * Writes a backup of this install to [target].
     *
     * @return the manifest that was written, or null when the file could not
     * be written at all.
     */
    suspend fun writeTo(target: Uri): BackupManifest? = withContext(Dispatchers.IO) {
        try {
            val snapshot = collect()
            appContext.contentResolver.openOutputStream(target)?.use { out ->
                BackupTransfer.write(snapshot, out)
            } ?: return@withContext null
            appContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                .edit().putLong(KEY_LAST_BACKUP_AT, snapshot.manifest.createdAt).apply()
            snapshot.manifest
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            KLog.e(TAG, "Backup failed", e)
            null
        }
    }

    private fun collectPreferences(): Map<String, Map<String, PreferenceValue>> =
        PREFERENCE_FILES.associateWith { fileName ->
            val excluded = EXCLUDED_PREFERENCE_KEYS[fileName].orEmpty()
            val prefs = appContext.getSharedPreferences(fileName, Context.MODE_PRIVATE)
            prefs.all.mapNotNull { (key, value) ->
                if (key in excluded) return@mapNotNull null
                // A profile-scoped key would only land here if a store were
                // added to PREFERENCE_FILES by mistake; carrying it raw is the
                // flattening this whole structure exists to avoid.
                PreferenceValue.of(value)?.let { key to it }
            }.toMap()
        }.filterValues { it.isNotEmpty() }

    /**
     * The profile-scoped stores, read for every profile in the roster rather
     * than only the active one.
     *
     * The stores resolve their keys from the profile ID without switching.
     */
    private fun collectProfileData(profiles: List<Profile>): Map<String, BackupProfileData> {
        val liked = appContext.getSharedPreferences(LikedSongsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        val searches = appContext.getSharedPreferences(SearchHistoryRepository.PREFS_NAME, Context.MODE_PRIVATE)

        fun readText(file: File): String? =
            runCatching { file.takeIf { it.isFile }?.readText() }
                .onFailure { KLog.w(TAG, "Skipped ${file.name}", it) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }

        return profiles.associate { profile ->
            profile.id to BackupProfileData(
                // As the array every build reads, not the on-device line format.
                playHistory = StatsRepository.exportForBackup(StatsRepository.historyFileFor(appContext, profile.id)),
                likedSongIds = liked.getStringSet(
                    LikedSongsRepository.idsKeyFor(appContext, profile.id),
                    null
                )?.takeIf { it.isNotEmpty() }?.toSet(),
                likedSongs = readText(LikedSongsRepository.songsFileFor(appContext, profile.id)),
                searchHistory = searches.getString(
                    SearchHistoryRepository.keyFor(appContext, profile.id),
                    null
                )?.takeIf { it.isNotBlank() },
            )
        }.filterValues { !it.isEmpty }
    }

    private fun collectFiles(): List<BackupFile> {
        val files = mutableListOf<BackupFile>()
        for (name in BACKED_UP_FILES) {
            val file = File(filesDir, name)
            if (file.isFile) {
                runCatching { files.add(BackupFile(name, file.readBytes())) }
                    .onFailure { KLog.w(TAG, "Skipped $name", it) }
            }
        }
        for (dirName in BACKED_UP_DIRECTORIES) {
            val dir = File(filesDir, dirName)
            if (!dir.isDirectory) continue
            dir.listFiles()?.forEach { file ->
                if (!file.isFile) return@forEach
                runCatching { files.add(BackupFile("$dirName/${file.name}", file.readBytes())) }
                    .onFailure { KLog.w(TAG, "Skipped ${file.name}", it) }
            }
        }
        return files
    }

    /**
     * The counts the restore preview shows.
     *
     * Derived by counting entries in what was collected rather than by asking
     * the repositories, so a backup describes the file rather than the app
     * that happened to be running when it was opened.
     */
    private fun countContents(
        preferences: Map<String, Map<String, PreferenceValue>>,
        profiles: List<Profile>,
        profileData: Map<String, BackupProfileData>,
        files: List<BackupFile>
    ): Map<String, Int> {
        fun arrayLength(raw: String?): Int = raw?.let {
            runCatching { org.json.JSONArray(it).length() }.getOrDefault(0)
        } ?: 0

        return mapOf(
            COUNT_PLAYLISTS to files.count { it.path.startsWith("playlists/") },
            COUNT_LIKED_SONGS to profileData.values.sumOf { it.likedSongIds?.size ?: 0 },
            COUNT_PLAY_HISTORY to profileData.values.sumOf { arrayLength(it.playHistory) },
            COUNT_PROFILES to profiles.size,
            COUNT_SETTINGS to (preferences["ivor_music_theme_prefs"]?.size ?: 0)
        )
    }

    // ---------------- Reading a file back ----------------

    /**
     * Reads the backup at [source] without applying any of it, so the user can
     * be shown what is in the file before agreeing to replace what they have.
     *
     * @throws UnsupportedBackupException when the file is a Koda backup this
     * build is too old to read.
     */
    suspend fun peek(source: Uri): BackupSnapshot? = withContext(Dispatchers.IO) {
        appContext.contentResolver.openInputStream(source)?.use { input ->
            BackupTransfer.read(input)
        }
    }

    // ---------------- Applying ----------------

    /**
     * Replaces this install's data with [snapshot].
     *
     * Everything in the two allowlists is cleared first, so a restore does not
     * leave a playlist behind that the backup did not have. The caller is
     * expected to restart the process immediately
     * afterwards; see the class doc for why.
     */
    suspend fun apply(snapshot: BackupSnapshot): RestoreResult = withContext(Dispatchers.IO) {
        try {
            val profileMap = restoreProfiles(snapshot)
            restorePreferences(snapshot)
            restoreProfileHistory(snapshot, profileMap)
            restoreFiles(snapshot)
            RestoreResult(
                success = true,
                restoredProfiles = profileMap.size
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            KLog.e(TAG, "Restore failed", e)
            RestoreResult(success = false, error = "The restore could not be completed.")
        }
    }

    /**
     * Puts the roster back and works out which local profile each backup
     * profile's data belongs to.
     *
     * Profiles from older archives keep their IDs and names as local identities.
     *
     * @return backup profile id to the local profile id its data should be
     * written under.
     */
    private fun restoreProfiles(snapshot: BackupSnapshot): Map<String, String> {
        if (snapshot.profiles.isEmpty()) return emptyMap()
        val profileManager = ProfileManager(appContext)
        val existing = profileManager.profiles.value
        val mapping = mutableMapOf<String, String>()
        val additions = mutableListOf<Profile>()

        for (backup in snapshot.profiles) {
            val match = existing.firstOrNull { it.id == backup.id }
            if (match != null) {
                mapping[backup.id] = match.id
                continue
            }
            additions.add(
                Profile(
                    id = backup.id,
                    name = backup.name,
                    addedAt = backup.addedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                )
            )
            mapping[backup.id] = backup.id
        }

        // A fresh install has exactly one profile: the default local one, made
        // for it and never used. Restoring onto that is the common case - it is
        // what a new phone is - and leaving it behind puts an empty row beside
        // the restored one, usually under the identical name, since both are
        // called "No account" by default. So it is dropped, but only when it is
        // the sole default profile and the backup did not match it.
        val soleDefault = existing.singleOrNull()
            ?.takeIf { it.name == ProfileManager.DEFAULT_LOCAL_NAME }
            ?.takeIf { candidate -> mapping.values.none { it == candidate.id } }
        val dropping = setOfNotNull(soleDefault?.id.takeIf { additions.isNotEmpty() })

        if (additions.isNotEmpty() || dropping.isNotEmpty()) {
            profileManager.restoreProfiles(additions, dropping)
        }

        // Land on the identity the backup was being used under. Without this a
        // restore onto a fresh install leaves the data scoped to a profile
        // nothing is looking at. Fall back to any
        // restored profile rather than none, because the alternative is coming
        // back active on a profile that was just dropped.
        val landOn = snapshot.activeProfileId?.let { mapping[it] }
            ?: mapping.values.firstOrNull()
        landOn?.let { profileManager.setActive(it, commitNow = true) }

        return mapping
    }

    private fun restorePreferences(snapshot: BackupSnapshot) {
        for (fileName in PREFERENCE_FILES) {
            val prefs = appContext.getSharedPreferences(fileName, Context.MODE_PRIVATE)
            val editor = prefs.edit().clear()
            val excluded = EXCLUDED_PREFERENCE_KEYS[fileName].orEmpty()
            snapshot.preferences[fileName]?.forEach { (key, value) ->
                if (key in excluded) return@forEach
                when (value) {
                    is PreferenceValue.Text -> editor.putString(key, value.value)
                    is PreferenceValue.Integer -> editor.putInt(key, value.value)
                    is PreferenceValue.LongNumber -> editor.putLong(key, value.value)
                    is PreferenceValue.FloatNumber -> editor.putFloat(key, value.value)
                    is PreferenceValue.Flag -> editor.putBoolean(key, value.value)
                    is PreferenceValue.StringSet -> editor.putStringSet(key, value.value)
                }
            }
            // commit, not apply: the process is about to be killed, and an
            // apply() still queued when it dies takes the restore with it.
            editor.commit()
        }
    }

    /**
     * Replaces listening history, likes and searches. Version-1 archives
     * carry a single device-wide copy, restored onto the active profile.
     */
    private fun restoreProfileHistory(snapshot: BackupSnapshot, profileMap: Map<String, String>) {
        val perProfile = snapshot.manifest.formatVersion >= BackupTransfer.FORMAT_PROFILE_HISTORY
        val liked = appContext.getSharedPreferences(LikedSongsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        val searches = appContext.getSharedPreferences(SearchHistoryRepository.PREFS_NAME, Context.MODE_PRIVATE)

        val likedEditor = liked.edit().clear()
        val searchEditor = searches.edit().clear()
        filesDir.listFiles()?.forEach { file ->
            if (ProfileManager.isHistoryScopedFileName(file.name, StatsRepository.HISTORY_FILE_BASE, "json") ||
                ProfileManager.isHistoryScopedFileName(file.name, LikedSongsRepository.SONGS_FILE_BASE, "json")
            ) {
                file.delete()
            }
        }

        fun writeFile(target: File, text: String) {
            runCatching { target.writeText(text) }
                .onFailure { KLog.w(TAG, "Could not write ${target.name}", it) }
        }

        if (perProfile) {
            for ((backupId, data) in snapshot.profileData) {
                val localId = profileMap[backupId] ?: continue
                data.playHistory?.let { writeFile(StatsRepository.historyFileFor(appContext, localId), it) }
                data.likedSongs?.let { writeFile(LikedSongsRepository.songsFileFor(appContext, localId), it) }
                data.likedSongIds?.let {
                    likedEditor.putStringSet(LikedSongsRepository.idsKeyFor(appContext, localId), it)
                }
                data.searchHistory?.let {
                    searchEditor.putString(SearchHistoryRepository.keyFor(appContext, localId), it)
                }
            }
        } else {
            val landedOn = ProfileManager.requireActiveProfileId(appContext)
            fun legacyFile(name: String) =
                snapshot.files.firstOrNull { it.path == name }?.bytes?.toString(Charsets.UTF_8)
            legacyFile("play_history.json")?.let {
                writeFile(StatsRepository.historyFileFor(appContext, landedOn), it)
            }
            legacyFile("liked_songs_meta.json")?.let {
                writeFile(LikedSongsRepository.songsFileFor(appContext, landedOn), it)
            }
            (snapshot.preferences[LikedSongsRepository.PREFS_NAME]
                ?.get(LikedSongsRepository.KEY_LIKED_SONGS) as? PreferenceValue.StringSet)
                ?.let { likedEditor.putStringSet(LikedSongsRepository.idsKeyFor(appContext, landedOn), it.value) }
            (snapshot.preferences[SearchHistoryRepository.PREFS_NAME]
                ?.get(SearchHistoryRepository.KEY_HISTORY) as? PreferenceValue.Text)
                ?.let { searchEditor.putString(SearchHistoryRepository.keyFor(appContext, landedOn), it.value) }
        }

        likedEditor.commit()
        searchEditor.commit()
    }

    /**
     * Clears the backed-up directories and writes the file set back.
     *
     * Directories are emptied rather than deleted so a playlist the backup
     * does not contain is gone afterwards, which is what replacing means. Only
     * the directories in the allowlist are touched; nothing else under
     * `filesDir` is, and [BackupTransfer] has already refused any entry whose
     * path could climb out of it.
     */
    private fun restoreFiles(snapshot: BackupSnapshot) {
        for (dirName in BACKED_UP_DIRECTORIES) {
            val dir = File(filesDir, dirName)
            if (dir.isDirectory) dir.listFiles()?.forEach { it.delete() } else dir.mkdirs()
        }
        for (name in BACKED_UP_FILES) {
            File(filesDir, name).delete()
        }
        for (file in snapshot.files) {
            // Only what this build backs up. A version-1 file also holds the
            // listening history and like metadata, which are per-profile now
            // and restored by restoreProfileHistory; written here as well they
            // would land on whichever profile owns the un-suffixed names.
            val allowlisted = file.path in BACKED_UP_FILES ||
                BACKED_UP_DIRECTORIES.any { file.path.startsWith("$it/") }
            if (!allowlisted) continue
            val target = File(filesDir, file.path)
            // Second line of defence behind the path check in the reader: a
            // resolved path outside filesDir is never written, whatever the
            // entry name claimed.
            if (!target.canonicalPath.startsWith(filesDir.canonicalPath + File.separator)) {
                KLog.w(TAG, "Refused an entry outside filesDir: ${file.path}")
                continue
            }
            runCatching {
                target.parentFile?.mkdirs()
                if (file.path.startsWith("playlists/")) {
                    target.writeBytes(rehomeCoverPath(file.bytes))
                } else {
                    target.writeBytes(file.bytes)
                }
            }.onFailure { KLog.w(TAG, "Could not write ${file.path}", it) }
        }
    }

    /**
     * Point a restored playlist's `coverUri` at *this* install's covers
     * directory.
     *
     * [UserPlaylist.coverUri] is stored as an absolute `file://` path under
     * `filesDir`, and `filesDir` is not the same string everywhere: it
     * carries the Android user id, so `/data/user/0/...` on the phone the
     * backup came from is `/data/user/10/...` under a work profile or a
     * second user. The cover file itself is in the backup and lands
     * correctly; only the pointer to it is wrong, so every playlist would
     * come back with its artwork silently missing - and
     * `PlaylistRepository.deleteCoverFile` checks the parent directory
     * before deleting, so replacing one of those covers later would leave
     * the old file behind rather than removing it.
     *
     * Rewritten as targeted string surgery rather than by decoding the
     * playlist: this must not become the thing that drops a field a future
     * [UserPlaylist] gains. Only the segment *before* `/playlist_covers/`
     * is replaced, and only for a `file://` value, so a `content://` cover
     * from an old build is left alone - it was already broken across
     * devices and inventing a path for it would be worse.
     */
    private fun rehomeCoverPath(bytes: ByteArray): ByteArray {
        val text = bytes.toString(Charsets.UTF_8)
        if (!text.contains(COVERS_SEGMENT)) return bytes
        val home = "file://" + File(filesDir, "playlist_covers").absolutePath + "/"
        val rewritten = COVER_URI_PATTERN.replace(text) { match ->
            home + match.groupValues[1]
        }
        return if (rewritten == text) bytes else rewritten.toByteArray(Charsets.UTF_8)
    }
}

private const val COVERS_SEGMENT = "/playlist_covers/"

/**
 * A `file://` cover path, capturing the file name after the covers
 * directory. Anchored on `file://` so nothing else in the playlist JSON can
 * match, and neither group crosses a double quote, so a match cannot run
 * past the end of the JSON string it sits in.
 */
private val COVER_URI_PATTERN = Regex("file://[^\"]*/playlist_covers/([^\"/]+)")

/** What a restore did, for the message shown before the app restarts. */
data class RestoreResult(
    val success: Boolean,
    val restoredProfiles: Int = 0,
    val error: String? = null
)
