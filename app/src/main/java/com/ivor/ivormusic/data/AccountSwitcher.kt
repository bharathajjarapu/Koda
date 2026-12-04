package com.ivor.ivormusic.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Re-points shared profile data before publishing the new active profile. */
class AccountSwitcher(context: Context) {

    private val appContext = context.applicationContext
    private val profileManager = ProfileManager(appContext)

    val profiles: StateFlow<List<Profile>> get() = profileManager.profiles

    /** The active profile id. Consumers use this to reset profile-specific data. */
    val activeProfileId: StateFlow<String> get() = profileManager.activeProfileId

    fun active(): Profile = profileManager.active()

    /**
     * True while a switch is settling, so the UI can show progress on the
     * avatar rather than blocking the whole app behind a spinner.
     */
    val switching: StateFlow<Boolean> get() = sharedSwitching.asStateFlow()

    /**
     * Move the app onto [profileId].
     *
     * Returns false when the profile is unknown or already active, so the
     * caller can skip the refresh work. Cheap and synchronous by design: no
     * network happens here, which is what lets a switch work offline and land
     * on the next frame.
     */
    fun switchTo(profileId: String): Boolean {
        val target = profileManager.get(profileId) ?: return false
        if (target.id == profileManager.activeProfileId.value) return false

        sharedSwitching.value = true
        try {
            profileManager.setActive(target.id) { prepareForActiveProfile(appContext) }
        } finally {
            sharedSwitching.value = false
        }
        return true
    }

    /** Create a device-only profile and switch to it. */
    fun addLocalProfileAndSwitch(name: String): Profile {
        val profile = profileManager.addLocalProfile(name)
        switchTo(profile.id)
        return profile
    }

    /** Remove a profile. Returns false when it is the only one left. */
    fun remove(profileId: String): Boolean =
        profileManager.remove(profileId) { prepareForActiveProfile(appContext) }

    fun rename(profileId: String, name: String) {
        profileManager.updateIdentity(profileId, name = name)
    }

    companion object {
        private val sharedSwitching = MutableStateFlow(false)

        /**
         * Re-point everything process-wide at the profile now stored as
         * active. Passed to [ProfileManager.setActive] as its `beforePublish`,
         * so it resolves the profile from the stored id and never from a
         * [ProfileManager] flow, which still names the profile being left.
         *
         * Likes are shared by the player, Library and Android Auto.
         */
        internal fun prepareForActiveProfile(context: Context) {
            LikedSongsRepository.reloadForActiveProfile(context.applicationContext)
        }

    }
}
