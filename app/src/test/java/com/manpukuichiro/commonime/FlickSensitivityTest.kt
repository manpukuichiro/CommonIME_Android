package com.manpukuichiro.commonime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlickSensitivityTest {
    @Test
    fun prefParsingFallsBackToNormal() {
        assertEquals(FlickSensitivity.LOWEST, FlickSensitivity.fromPref("lowest"))
        assertEquals(FlickSensitivity.LOW, FlickSensitivity.fromPref("low"))
        assertEquals(FlickSensitivity.NORMAL, FlickSensitivity.fromPref("normal"))
        assertEquals(FlickSensitivity.HIGH, FlickSensitivity.fromPref("high"))
        assertEquals(FlickSensitivity.HIGHEST, FlickSensitivity.fromPref("highest"))
        assertEquals(FlickSensitivity.NORMAL, FlickSensitivity.fromPref(null))
        assertEquals(FlickSensitivity.NORMAL, FlickSensitivity.fromPref("unknown"))
    }

    @Test
    fun higherSensitivityLowersSwipeThresholdMonotonically() {
        val density = 3f
        val thresholds = FlickSensitivity.entries.map { it.thresholdPx(210, 210, density) }
        for (i in 0 until thresholds.lastIndex) {
            assertTrue(
                "Expected ${FlickSensitivity.entries[i]} (${thresholds[i]}) > ${FlickSensitivity.entries[i + 1]} (${thresholds[i + 1]})",
                thresholds[i] > thresholds[i + 1],
            )
        }
        // Normal matches the original 0.26 * shortSide clamped to [14dp, 20dp].
        assertEquals(210 * 0.26f, FlickSensitivity.NORMAL.thresholdPx(210, 210, density), 0.01f)
    }
}
