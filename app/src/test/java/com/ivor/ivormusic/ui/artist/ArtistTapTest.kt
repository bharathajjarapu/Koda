package com.ivor.ivormusic.ui.artist

import com.ivor.ivormusic.data.ArtistCredit
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistTapTest {

    private val calvin = ArtistCredit("Calvin Harris", "calvin")
    private val dua = ArtistCredit("Dua Lipa", "dua")

    @Test
    fun `the joined line of a collaboration asks which artist`() {
        assertEquals(
            ArtistTap.Choose(listOf(calvin, dua)),
            resolveArtistTap("Calvin Harris, Dua Lipa", listOf(calvin, dua)),
        )
    }

    @Test
    fun `one credited name opens that artist`() {
        assertEquals(ArtistTap.Open("Dua Lipa"), resolveArtistTap("dua lipa ", listOf(calvin, dua)))
    }

    @Test
    fun `a single credit opens by its credited name`() {
        assertEquals(ArtistTap.Open("Calvin Harris"), resolveArtistTap("CALVIN HARRIS", listOf(calvin)))
        assertEquals(ArtistTap.Open("Calvin Harris"), resolveArtistTap("Calvin Harris - Topic", listOf(calvin)))
    }

    @Test
    fun `a song without credits opens by name`() {
        assertEquals(ArtistTap.Open("Tyler, The Creator"), resolveArtistTap("Tyler, The Creator", emptyList()))
    }

    @Test
    fun `menus list each artist of a collaboration`() {
        assertEquals(listOf("Calvin Harris", "Dua Lipa"), artistMenuNames("Calvin Harris, Dua Lipa", listOf(calvin, dua)))
        assertEquals(listOf("Calvin Harris"), artistMenuNames("Calvin Harris", listOf(calvin)))
        assertEquals(emptyList<String>(), artistMenuNames(null, emptyList()))
    }
}
