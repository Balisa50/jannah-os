package com.jannahos.ui.screens

import com.jannahos.siraj.actions.SirajDeviceAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SirajDeviceActionSequenceTest {
    @Test fun parsesSupportedStepsInOrder() {
        val sequence = parseDeviceActionSequence(
            "enable salah shield then turn on do not disturb"
        )
        assertEquals(2, sequence?.size)
        assertEquals(SirajDeviceAction.SetSalahShield(true), sequence?.get(0)?.first)
        assertEquals(SirajDeviceAction.SetDoNotDisturb(true), sequence?.get(1)?.first)
    }

    @Test fun rejectsSequenceIfAnyStepIsUnsupported() {
        assertNull(
            parseDeviceActionSequence("enable salah shield then launch arbitrary shell command")
        )
    }

    @Test fun doesNotTreatSingleActionAsASequence() {
        assertNull(parseDeviceActionSequence("enable salah shield"))
    }
}
