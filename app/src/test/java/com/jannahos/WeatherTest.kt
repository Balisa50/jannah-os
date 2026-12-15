package com.jannahos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherTest {
    private val json = """{"latitude":13.5,"hourly_units":{"time":"unixtime"},"hourly":{"time":[1765800000,1765803600,1765807200],"precipitation_probability":[10,75,null]}}"""

    @Test
    fun readsOpenMeteoHourlyRain() {
        assertEquals(mapOf(1765800000L to 10, 1765803600L to 75), Weather.parse(json))
        assertEquals(emptyMap<Long, Int>(), Weather.parse("{}"))
    }

    @Test
    fun rainIsLikelyOnlyAroundAWetHour() {
        val hours = Weather.parse(json)
        assertTrue(Weather.likely(hours, 1765803600L * 1000 + 10 * 60_000L))
        assertFalse(Weather.likely(hours, 1765800000L * 1000 + 10 * 60_000L))
        // Late in a dry hour, with a wet hour next: worth a word.
        assertTrue(Weather.likely(hours, 1765800000L * 1000 + 45 * 60_000L))
    }
}
