package com.manpukuichiro.commonime

import org.junit.Assert.*
import org.junit.Test

class FlickTrackerTest {
    private val tracker = FlickTracker().apply { start(0f, 0f, 0L, 20f) }
    @Test fun tapStaysCenterAndFlicksFollowDirections() {
        assertEquals(0, tracker.release(5f, 5f, 80L))
        listOf(-30f to 0f, 0f to -30f, 30f to 0f, 0f to 30f).forEachIndexed { index, (x, y) ->
            tracker.start(0f, 0f, 0L, 20f)
            assertEquals(index + 1, tracker.release(x, y, 300L))
        }
    }
    @Test fun returningPastTheInnerRadiusCancelsTheFlick() {
        assertEquals(3, tracker.move(25f, 0f))
        // Between the return radius (13) and the threshold the flick is kept.
        assertEquals(3, tracker.move(15f, 0f))
        assertEquals(0, tracker.move(10f, 0f))
        assertEquals(0, tracker.move(15f, 0f))
        assertEquals(3, tracker.move(21f, 0f))
    }
    @Test fun diagonalKeepsTheDirectionAlreadyShown() {
        assertEquals(3, tracker.move(30f, 0f))
        assertEquals(3, tracker.move(30f, 34f))
        assertEquals(4, tracker.move(30f, 40f))
        assertEquals(4, tracker.move(34f, 30f))
        assertEquals(3, tracker.move(40f, 30f))
    }
    @Test fun oppositeDirectionOnTheSameAxisSwitchesAtOnce() {
        assertEquals(1, tracker.move(-30f, 0f))
        assertEquals(3, tracker.move(30f, 0f))
    }
    @Test fun fastShortFlickCountsButASlowOneIsATap() {
        assertEquals(3, tracker.release(13f, 0f, 100L))
        tracker.start(0f, 0f, 0L, 20f)
        assertEquals(0, tracker.release(13f, 0f, 300L))
        tracker.start(0f, 0f, 0L, 20f)
        assertEquals(0, tracker.release(8f, 0f, 50L))
    }
}
