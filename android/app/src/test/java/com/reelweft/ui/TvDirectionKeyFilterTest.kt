package com.reelweft.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvDirectionKeyFilterTest {
    private val right = TvDirectionKeyFilter.KEY_DPAD_RIGHT
    private val down = TvDirectionKeyFilter.ACTION_DOWN
    private val up = TvDirectionKeyFilter.ACTION_UP

    @Test
    fun firstPressIsAcceptedAndBurstRepeatsAreConsumed() {
        val filter = TvDirectionKeyFilter(holdDelayMs = 450L, repeatIntervalMs = 220L)
        assertFalse(filter.shouldConsume(right, down, 0, 1_000L))
        assertTrue(filter.shouldConsume(right, down, 1, 1_020L))
        assertTrue(filter.shouldConsume(right, down, 2, 1_040L))
        assertTrue(filter.shouldConsume(right, down, 0, 1_100L))
        assertFalse(filter.shouldConsume(right, up, 0, 1_160L))
    }

    @Test
    fun heldDirectionRepeatsSlowlyThenStopsAfterRelease() {
        val filter = TvDirectionKeyFilter(holdDelayMs = 450L, repeatIntervalMs = 220L)
        assertFalse(filter.shouldConsume(right, down, 0, 1_000L))
        assertTrue(filter.shouldConsume(right, down, 1, 1_200L))
        assertTrue(filter.shouldConsume(right, down, 2, 1_440L))
        assertFalse(filter.shouldConsume(right, down, 3, 1_460L))
        assertTrue(filter.shouldConsume(right, down, 4, 1_500L))
        assertFalse(filter.shouldConsume(right, down, 5, 1_700L))
        assertFalse(filter.shouldConsume(right, up, 0, 1_720L))
        // A fresh press after release must move immediately again.
        assertFalse(filter.shouldConsume(right, down, 0, 1_760L))
    }

    @Test
    fun missedKeyUpIsForgottenAfterStaleTimeout() {
        val filter = TvDirectionKeyFilter(holdDelayMs = 450L, repeatIntervalMs = 220L, staleAfterMs = 1_200L)
        assertFalse(filter.shouldConsume(right, down, 0, 1_000L))
        assertTrue(filter.shouldConsume(right, down, 1, 1_020L))
        // A later press with no ACTION_UP in between starts fresh instead of repeat-bursting.
        assertFalse(filter.shouldConsume(right, down, 0, 2_300L))
        assertTrue(filter.shouldConsume(right, down, 1, 2_320L))
    }

    @Test
    fun nonDirectionKeysPassThroughAndResetClearsHeldState() {
        val filter = TvDirectionKeyFilter()
        assertFalse(filter.shouldConsume(66, down, 0, 1_000L))
        assertFalse(filter.shouldConsume(TvDirectionKeyFilter.KEY_DPAD_LEFT, down, 0, 1_000L))
        assertTrue(filter.shouldConsume(TvDirectionKeyFilter.KEY_DPAD_LEFT, down, 1, 1_020L))
        filter.reset()
        assertFalse(filter.shouldConsume(TvDirectionKeyFilter.KEY_DPAD_LEFT, down, 2, 1_030L))
    }
}
