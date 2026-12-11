package com.jannahos

import org.junit.Assert.assertEquals
import org.junit.Test

class SalahLockTest {
    @Test
    fun lockRunsForTheChosenMinutesFromAdhan() {
        val adhan = 1_000_000L
        assertEquals(adhan + 20 * 60_000L, SalahLock.endsAt(adhan, 20))
        assertEquals(adhan + 60 * 60_000L, SalahLock.endsAt(adhan, 500))
        assertEquals(adhan + 60_000L, SalahLock.endsAt(adhan, 0))
    }
}
