package com.jannahos

import com.jannahos.MasjidTracker.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MasjidTrackerTest {
    private val m = 60_000L
    private val adhan = 1_000 * m
    private val iqamah = adhan + 20 * m
    private fun tracker() = MasjidTracker(MasjidTracker.prayedAfter(adhan, iqamah, true))

    @Test
    fun walkingThereStayingAndLeavingCountsAsPrayed() {
        val t = tracker()
        assertEquals(State.GOING, t.fix(adhan + 5 * m, 600.0, 15.0))
        assertEquals(State.THERE, t.fix(adhan + 12 * m, 60.0, 15.0))
        // Indoors: poor fixes, then none at all until walking out.
        assertEquals(State.THERE, t.fix(adhan + 18 * m, 300.0, 400.0))
        assertEquals(State.THERE, t.fix(iqamah + 9 * m, 220.0, 20.0))
        assertEquals(State.PRAYED, t.fix(iqamah + 10 * m, 260.0, 20.0))
    }

    @Test
    fun passingByOrStandingOutsideDoesNotCount() {
        val t = tracker()
        t.fix(iqamah + 4 * m, 40.0, 10.0)
        t.fix(iqamah + 5 * m, 250.0, 10.0)
        assertEquals(State.GOING, t.fix(iqamah + 6 * m, 300.0, 10.0))
    }

    @Test
    fun leavingBeforeThePrayerDoesNotCount() {
        val t = tracker()
        t.fix(adhan + 2 * m, 30.0, 10.0)
        t.fix(adhan + 12 * m, 300.0, 10.0)
        assertEquals(State.GOING, t.fix(adhan + 13 * m, 300.0, 10.0))
        // Coming back for the prayer still works.
        t.fix(iqamah, 30.0, 10.0)
        t.fix(iqamah + 8 * m, 300.0, 10.0)
        assertEquals(State.PRAYED, t.fix(iqamah + 9 * m, 300.0, 10.0))
    }

    @Test
    fun oneStrayFixIsNotLeaving() {
        val t = tracker()
        t.fix(iqamah - m, 30.0, 10.0)
        t.fix(iqamah + 6 * m, 400.0, 20.0)
        assertEquals(State.THERE, t.fix(iqamah + 7 * m, 50.0, 20.0))
    }

    @Test
    fun placesRoundTripAndDistanceIsRight() {
        val banjul = Masjid.Place(13.4549, -16.5790); val serrekunda = Masjid.Place(13.4383, -16.6781)
        assertEquals(listOf(banjul, serrekunda), Masjid.decode(Masjid.encode(listOf(banjul, serrekunda))))
        assertEquals(emptyList<Masjid.Place>(), Masjid.decode(""))
        assertTrue(Masjid.metres(banjul, serrekunda) in 10_700.0..11_000.0)
    }
}
