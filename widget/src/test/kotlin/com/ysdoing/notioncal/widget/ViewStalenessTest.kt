package com.ysdoing.notioncal.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ViewStalenessTest {
    @Test
    fun choosesTheFirstFutureStaleBoundary() {
        val now = 100_000_000L
        val times = listOf(0L, now - STALE_MILLIS - 1, now - 10_000L, now - 20_000L)
        assertEquals(now - 20_000L + STALE_MILLIS + 1, ViewStaleness.nextDeadline(times, now))
    }

    @Test
    fun noFutureBoundaryNeedsNoAlarm() {
        assertNull(ViewStaleness.nextDeadline(listOf(0L, 1L, Long.MAX_VALUE), STALE_MILLIS + 10))
    }
}
