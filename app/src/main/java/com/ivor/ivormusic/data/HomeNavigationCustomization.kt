package com.ivor.ivormusic.data

/**
 * When the navigation bar names its tabs. [AUTO] is each bar's own habit: the
 * floating bar names only the open tab and the standard bar names them all.
 * The [id]s are stored and frozen.
 */
enum class NavTabLabels(val id: String) {
    AUTO("auto"),
    ALWAYS("always"),
    SELECTED("selected"),
    NEVER("never");

    companion object {
        fun fromId(id: String?): NavTabLabels = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

/**
 * How Koda’s navigation bar and Library behave, as one snapshot.
 */
data class HomeNavigationCustomization(
    val tabLabels: NavTabLabels = NavTabLabels.AUTO,
    /** Whether the floating navigation bar slides away as a page scrolls. */
    val barHidesOnScroll: Boolean = true,
    /** The greeting beside the profile picture on the Home top bar. */
    val showGreeting: Boolean = true,
    /**
     * Focus the search field and raise the keyboard when the Search tab
     * opens. Off, the tab opens on its suggestions and history, and a tap on
     * the field brings the keyboard.
     */
    val searchOpensKeyboard: Boolean = true,
    /**
     * Library tabs switched off, by [com.ivor.ivormusic.ui.library.LibraryTab]
     * name. At least one always stays, and a single one leaves no tab strip.
     */
    val hiddenLibraryTabs: Set<String> = emptySet(),
)
