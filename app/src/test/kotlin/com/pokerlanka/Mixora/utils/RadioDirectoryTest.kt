/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioDirectoryTest {
    private val world = RadioQuery()

    private fun entry(
        name: String,
        url: String,
        homepage: String = "",
        favicon: String = "",
        language: String = "",
        countryCode: String = "GB",
    ) = DirectoryEntry(
        name = name,
        streamUrl = url,
        homepage = homepage,
        favicon = favicon,
        language = language,
        countryCode = countryCode,
    )

    @Test
    fun `entries of one stream become one station with the logo and language of both`() {
        val station =
            listOf(
                entry("Some FM", "https://a.example/live", language = "english"),
                entry("SOME RADIO", "http://a.example/live?1707015384", favicon = "https://a.example/logo.png"),
            ).toStations(world).single()

        assertEquals("Some FM", station.name)
        assertEquals("English", station.detail)
        assertEquals("https://a.example/logo.png", station.iconUrl)
    }

    @Test
    fun `the same name stays apart when the sites differ`() {
        val stations =
            listOf(
                entry("Gold FM", "https://a.example/live", homepage = "https://a.example"),
                entry("Gold FM", "https://b.example/live", homepage = "https://b.example"),
            ).toStations(world)

        assertEquals(2, stations.size)
    }

    @Test
    fun `a station without a logo gets the icon of its own site but not of a shared one`() {
        val (own, shared) =
            listOf(
                entry("One", "https://a.example/1", homepage = "https://www.one.example/listen"),
                entry("Two", "https://a.example/2", homepage = "https://www.facebook.com/two"),
            ).toStations(world)

        assertEquals("https://www.google.com/s2/favicons?domain=www.one.example&sz=128", own.iconUrl)
        assertEquals(null, shared.iconUrl)
    }

    @Test
    fun `the directory's Hiru FM entries give way to the known one`() {
        val near = RadioQuery(countryCode = "LK", language = "sinhala")
        val stations =
            listOf(
                entry("Hiru FM", "https://radio.lotustechnologieslk.net:2020/stream/hirufmgarden?1707015384", countryCode = "LK"),
                entry("HIRU FM 96.1", "https://elsewhere.example/hiru", countryCode = "LK"),
            ).toStations(near)

        val hiru = stations.single { "hiru" in it.name.lowercase() }
        assertEquals("MP3 128 kbps • Sri Lanka • Sinhala", hiru.detail)
        assertEquals("https://radio-ceylon.vercel.app/logos/hiru-fm.webp", hiru.iconUrl)
    }

    @Test
    fun `a Sri Lankan name in another country is not taken for the known station`() {
        val station = listOf(entry("Gold FM", "https://a.example/gold")).toStations(world).single()
        assertEquals("https://a.example/gold", station.streamUrl)
    }

    @Test
    fun `known stations are found by name in any script and left out of other questions`() {
        assertEquals("Hiru FM", LankanStations.find(RadioQuery(name = "හිරු")).single().name)
        assertEquals("Lakhanda", LankanStations.find(RadioQuery(name = "lakhada")).single().name)
        assertTrue(LankanStations.find(world).isEmpty())
        assertTrue(LankanStations.find(RadioQuery(name = "hiru", countryCode = "IN")).isEmpty())
        assertTrue(LankanStations.find(RadioQuery(countryCode = "LK", genre = "news")).isEmpty())
    }
}
