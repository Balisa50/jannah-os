package com.jannahos

import org.junit.Assert.assertEquals
import org.junit.Test

class QiblaTest {
    @Test
    fun bearingMatchesKnownCities() {
        // Reference values from an independent great-circle calculation.
        assertEquals(63.8, Qibla.bearing(5.6037, -0.1870), 0.5)    // Accra
        assertEquals(73.1, Qibla.bearing(13.4549, -16.5790), 0.5)  // Banjul
        assertEquals(119.0, Qibla.bearing(51.5074, -0.1278), 0.5)  // London
        assertEquals(295.2, Qibla.bearing(-6.2088, 106.8456), 0.5) // Jakarta
    }

    @Test
    fun distanceIsPlausible() {
        assertEquals(4794.0, Qibla.distanceKm(51.5074, -0.1278), 5.0)
    }

    @Test
    fun turnIsShortestSignedAngle() {
        assertEquals(-20.0, Qibla.turn(40.0, 60.0), 0.001)
        assertEquals(20.0, Qibla.turn(350.0, 330.0), 0.001)
        assertEquals(-20.0, Qibla.turn(350.0, 10.0), 0.001)
        assertEquals("You are facing the Qibla", Qibla.hint(3.0))
        assertEquals("Turn left 20°", Qibla.hint(-20.0))
    }
}
