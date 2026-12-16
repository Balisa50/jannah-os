package com.jannahos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CitiesTest {
    private val all by lazy { File("src/main/assets/cities.txt").reader().use { Cities.parse(it) } }
    private fun first(q: String) = all.search(q).first().let { "${it.city.name}, ${it.country.name}" }

    @Test
    fun everyCountryIsThereInOrderWithItsCities() {
        assertTrue("${all.countries.size}", all.countries.size > 230)
        assertTrue(all.countries.all { it.cities.isNotEmpty() })
        assertEquals(all.countries.map { it.name }.sorted(), all.countries.map { it.name })
        for (c in listOf("Gambia", "Ghana", "Senegal", "Nigeria", "Palestine", "Saudi Arabia", "United Kingdom", "Brazil", "Japan"))
            assertTrue(c, all.countries.any { it.name == c })
    }

    @Test
    fun coordinatesAreRealPlaces() {
        for (c in all.countries) for (x in c.cities) assertTrue(x.name, x.lat in -90.0..90.0 && x.lon in -180.0..180.0 && x.name.isNotBlank())
        val banjul = all.search("banjul").first().city
        assertEquals(13.45, banjul.lat, 0.05); assertEquals(-16.58, banjul.lon, 0.05)
    }

    @Test
    fun searchIgnoresAccentsAndPutsTheLikelyOneFirst() {
        assertEquals("London, United Kingdom", first("london"))
        assertEquals("S\u00e3o Paulo, Brazil", first("sao paulo"))
        assertEquals("Makkah (Mecca), Saudi Arabia", first("makkah"))
        assertEquals("Makkah (Mecca), Saudi Arabia", first("mecca"))
        assertEquals("Kumasi, Ghana", first("kumasi"))
        assertTrue(all.countriesMatching("arab").any { it.name == "United Arab Emirates" })
    }

    /** The names in the list must be the ones the official prayer method is looked up by. */
    @Test
    fun countriesKeepTheirOfficialMethod() {
        val expected = mapOf("Saudi Arabia" to "UMM_AL_QURA", "United Arab Emirates" to "DUBAI", "Kuwait" to "KUWAIT", "Qatar" to "QATAR",
            "Oman" to "GULF", "Egypt" to "EGYPT", "Malaysia" to "JAKIM", "Brunei" to "JAKIM", "Indonesia" to "KEMENAG", "Singapore" to "SINGAPORE",
            "Morocco" to "MOROCCO", "Algeria" to "ALGERIA", "Tunisia" to "TUNISIA", "Jordan" to "JORDAN", "Russia" to "RUSSIA", "Portugal" to "PORTUGAL",
            "Pakistan" to "KARACHI", "India" to "KARACHI", "Bangladesh" to "KARACHI", "United States" to "NORTH_AMERICA", "Canada" to "NORTH_AMERICA")
        for ((c, m) in expected) { assertTrue(c, all.countries.any { it.name == c }); assertEquals(c, m, CountryMethodMapper.methodNameFor(c)) }
        assertEquals("TURKEY", CountryMethodMapper.methodNameFor(all.countries.first { it.name.startsWith("T") && it.cities[0].name.contains("stanbul") }.name))
    }
}
