package com.pokerlanka.mixora.recognition

import com.pokerlanka.innertube.models.Artist
import com.pokerlanka.innertube.models.SongItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecognizedSongFinderTest {
    private fun song(
        id: String,
        title: String,
        vararg artists: String,
    ) = SongItem(
        id = id,
        title = title,
        artists = artists.map { Artist(name = it, id = null) },
        thumbnail = "",
    )

    @Test
    fun `the exact title wins over longer titles that come first`() {
        val best =
            RecognizedSongFinder.pickBest(
                title = "Ape Pothe",
                artist = "Rookantha Goonatillake",
                candidates =
                    listOf(
                        song("a", "Ape Pothe Liya Athi (Version 02)", "Rookantha Goonathillake", "Hemasiri Halpita"),
                        song("b", "Ape Pothe Liya Athi", "Rookantha Goonathillake", "Hemasiri Halpita"),
                        song("c", "Ape Pothe (Version 02)", "Rookantha Goonathillake"),
                        song("d", "Ape Pothe", "Rookantha Gunathilake", "Chandralekha"),
                    ),
            )
        assertEquals("d", best?.id)
    }

    @Test
    fun `the same title by another artist is not played`() {
        assertNull(
            RecognizedSongFinder.pickBest("Hello", "Adele", listOf(song("a", "Hello", "Lionel Richie"))),
        )
    }

    @Test
    fun `another song by the same artist is not played`() {
        assertNull(
            RecognizedSongFinder.pickBest("Hello", "Adele", listOf(song("a", "Skyfall", "Adele"))),
        )
    }

    @Test
    fun `a featured artist in the title does not hide the song`() {
        val best =
            RecognizedSongFinder.pickBest(
                title = "Stay (feat. Justin Bieber)",
                artist = "The Kid LAROI",
                candidates = listOf(song("a", "STAY", "The Kid LAROI", "Justin Bieber")),
            )
        assertEquals("a", best?.id)
    }

    @Test
    fun `a joining word is not enough to call it the same artist`() {
        assertNull(
            RecognizedSongFinder.pickBest("Home", "Tom and Ann", listOf(song("a", "Home", "Sam and Lee"))),
        )
    }
}
