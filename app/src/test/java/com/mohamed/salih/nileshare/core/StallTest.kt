package com.mohamed.salih.nileshare.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A transfer that stops moving must end in a sentence, not a frozen bar. */
class StallTest {

    private val limit = 45_000L

    @Test
    fun silenceDuringATransferIsAStall() {
        assertTrue(transferStalled("sending", false, 1_000L, 1_000L + limit + 1, limit))
        assertTrue(transferStalled("receiving", false, 1_000L, 1_000L + limit + 1, limit))
    }

    @Test
    fun movingBytesAreNotAStall() {
        assertFalse(transferStalled("sending", false, 1_000L, 1_000L + 500, limit))
        assertFalse(transferStalled("receiving", false, 1_000L, 1_000L + limit, limit))
    }

    @Test
    fun pausedIsNeverAStall() {
        assertFalse(transferStalled("sending", true, 1_000L, 1_000_000L, limit))
    }

    @Test
    fun waitingForAcceptIsNotAStall() {
        assertFalse(transferStalled("offering", false, 1_000L, 1_000_000L, limit))
        assertFalse(transferStalled("pulling", false, 1_000L, 1_000_000L, limit))
        assertFalse(transferStalled("done", false, 1_000L, 1_000_000L, limit))
    }
}
