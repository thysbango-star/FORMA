package com.rovian.bootup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupGuardTest {
    @Test fun offNeverPlays() {
        val d = StartupGuard.onBoot(StartupState.OFF, 0, lastAttemptOpen = true)
        assertFalse(d.play); assertEquals(StartupState.OFF, d.state)
    }

    @Test fun onPlaysAfterAFinishedStart() {
        val d = StartupGuard.onBoot(StartupState.ON, 1, lastAttemptOpen = false)
        assertTrue(d.play); assertEquals(0, d.unfinished)
    }

    @Test fun oneUnfinishedStartStillPlays() {
        val d = StartupGuard.onBoot(StartupState.ON, 0, lastAttemptOpen = true)
        assertTrue(d.play); assertEquals(1, d.unfinished); assertFalse(d.notifyPaused)
    }

    @Test fun twoUnfinishedStartsInARowPause() {
        val d = StartupGuard.onBoot(StartupState.ON, 1, lastAttemptOpen = true)
        assertFalse(d.play); assertEquals(StartupState.PAUSED, d.state); assertTrue(d.notifyPaused)
    }

    @Test fun pausedStaysPausedUntilTurnedBackOn() {
        val d = StartupGuard.onBoot(StartupState.PAUSED, 2, lastAttemptOpen = false)
        assertFalse(d.play); assertEquals(StartupState.PAUSED, d.state); assertFalse(d.notifyPaused)
    }

    @Test fun gbFormatsTenths() = assertEquals("1.5 GB", Checks.gb(1610612736L))
}
