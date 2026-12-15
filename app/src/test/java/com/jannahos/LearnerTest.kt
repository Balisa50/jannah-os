package com.jannahos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LearnerTest {
    @Test
    fun betaDrawsStayBetweenZeroAndOneAndFollowTheEvidence() {
        val rnd = Random(7)
        val draws = List(2000) { Learner.beta(20.0, 2.0, rnd) }
        assertTrue(draws.all { it in 0.0..1.0 })
        assertEquals(20.0 / 22.0, draws.average(), 0.03)
    }

    @Test
    fun theTimeThatWorksGetsChosenMost() {
        val rnd = Random(42)
        // 45 minutes before has worked 18 of 20 times; the others rarely.
        val arms = listOf(Learner.Arm(3.0, 17.0), Learner.Arm(18.0, 2.0), Learner.Arm(5.0, 15.0))
        val picks = List(500) { Learner.choose(arms, rnd) }
        assertTrue(picks.count { it == 1 } > 450)
    }

    @Test
    fun withNoEvidenceEveryTimeGetsTried() {
        val rnd = Random(1)
        val arms = List(3) { Learner.Arm(0.0, 0.0) }
        val picks = List(300) { Learner.choose(arms, rnd) }.toSet()
        assertEquals(setOf(0, 1, 2), picks)
    }

    @Test
    fun easesOffOnlyWhenThePersonIsFightingTheLock() {
        assertFalse(Learner.fighting(Learner.Signals(1, 2, false)))
        assertTrue(Learner.fighting(Learner.Signals(2, 0, false)))
        assertTrue(Learner.fighting(Learner.Signals(0, 3, false)))
        assertTrue(Learner.fighting(Learner.Signals(0, 0, true)))
    }
}
