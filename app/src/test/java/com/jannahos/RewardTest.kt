package com.jannahos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RewardTest {
    @Test
    fun versesFadeAsTheHabitSettlesAndNeverRepeatInARow() {
        assertTrue(Reward.chance(PrayerLog.Level.STRONG) > Reward.chance(PrayerLog.Level.STEADY))
        assertTrue(Reward.chance(PrayerLog.Level.STEADY) > Reward.chance(PrayerLog.Level.SETTLED))
        val rnd = Random(9); var last = -1
        repeat(500) { val i = Reward.pick(Verses.ALL.size, last, rnd); assertNotEquals(last, i); assertTrue(i in Verses.ALL.indices); last = i }
    }

    @Test
    fun calmIsMeasuredAgainstThePersonsOwnUsual() {
        val past = listOf(300L, 310L, 290L, 305L, 295L)
        assertTrue(Reward.isCalmer(past, 360L))
        assertFalse(Reward.isCalmer(past, 310L))
        assertFalse("too little to compare", Reward.isCalmer(past.take(4), 900L))
    }

    @Test
    fun everyVerseIsWhole() {
        assertEquals(Verses.ALL.size, Verses.ALL.distinctBy { it.surah to it.ayah }.size)
        Verses.ALL.forEach { assertTrue(it.arabic.length > 10 && it.english.length > 10) }
    }
}
