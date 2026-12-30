package com.manpukuichiro.commonime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardScreenLayoutTest {
    @Test
    fun normalPortraitPhoneUnchanged() {
        val g = KeyboardScreenLayout.compute(
            screenWidthDp = 411,
            screenHeightDp = 890,
            landscapeOrientation = false,
            oneHandedPref = OneHandedMode.OFF,
            compactHardwareBar = false,
            isWideKeyLayout = false,
        )
        assertFalse(g.compactVertical)
        assertFalse(g.wideScreen)
        assertEquals(OneHandedMode.OFF, g.effectiveOneHanded)
        assertNull(g.columnWidthDp)
    }

    @Test
    fun normalLandscapePhoneUsesCompactVerticalAndDisablesOneHanded() {
        val g = KeyboardScreenLayout.compute(
            screenWidthDp = 890,
            screenHeightDp = 411,
            landscapeOrientation = true,
            oneHandedPref = OneHandedMode.RIGHT,
            compactHardwareBar = false,
            isWideKeyLayout = true,
        )
        assertTrue(g.compactVertical)
        assertTrue(g.wideScreen)
        assertEquals(OneHandedMode.OFF, g.effectiveOneHanded)
        assertEquals(KeyboardScreenLayout.MAX_QWERTY_WIDTH_DP, g.columnWidthDp)
    }

    @Test
    fun unfoldedPixelFoldKeepsComfortableHeightAndCapsFlickWidth() {
        val flick = KeyboardScreenLayout.compute(
            screenWidthDp = 841,
            screenHeightDp = 701,
            landscapeOrientation = true,
            oneHandedPref = OneHandedMode.OFF,
            compactHardwareBar = false,
            isWideKeyLayout = false,
        )
        assertFalse(flick.compactVertical)
        assertTrue(flick.wideScreen)
        assertEquals(KeyboardScreenLayout.MAX_FLICK_WIDTH_DP, flick.columnWidthDp)

        val qwerty = KeyboardScreenLayout.compute(
            screenWidthDp = 841,
            screenHeightDp = 701,
            landscapeOrientation = true,
            oneHandedPref = OneHandedMode.OFF,
            compactHardwareBar = false,
            isWideKeyLayout = true,
        )
        assertFalse(qwerty.compactVertical)
        assertEquals(KeyboardScreenLayout.MAX_QWERTY_WIDTH_DP, qwerty.columnWidthDp)
    }

    @Test
    fun unfoldedFoldableSupportsOneHandedModeAtErgonomicWidth() {
        val oneHand = KeyboardScreenLayout.compute(
            screenWidthDp = 720,
            screenHeightDp = 820,
            landscapeOrientation = false,
            oneHandedPref = OneHandedMode.RIGHT,
            compactHardwareBar = false,
            isWideKeyLayout = false,
        )
        assertFalse(oneHand.compactVertical)
        assertEquals(OneHandedMode.RIGHT, oneHand.effectiveOneHanded)
        assertEquals(KeyboardScreenLayout.MAX_ONE_HANDED_WIDTH_DP, oneHand.columnWidthDp)
    }

    @Test
    fun foldedCoverScreenAndSplitScreenAdaptGracefully() {
        val cover = KeyboardScreenLayout.compute(
            screenWidthDp = 340,
            screenHeightDp = 840,
            landscapeOrientation = false,
            oneHandedPref = OneHandedMode.LEFT,
            compactHardwareBar = false,
            isWideKeyLayout = false,
        )
        assertFalse(cover.compactVertical)
        assertFalse(cover.wideScreen)
        assertEquals(OneHandedMode.LEFT, cover.effectiveOneHanded)
        assertNull(cover.columnWidthDp)

        val split = KeyboardScreenLayout.compute(
            screenWidthDp = 411,
            screenHeightDp = 440,
            landscapeOrientation = false,
            oneHandedPref = OneHandedMode.LEFT,
            compactHardwareBar = false,
            isWideKeyLayout = false,
        )
        assertTrue(split.compactVertical)
        assertEquals(OneHandedMode.OFF, split.effectiveOneHanded)
    }

    @Test
    fun hardwareCompactBarAlwaysUsesFullWidth() {
        val hw = KeyboardScreenLayout.compute(
            screenWidthDp = 841,
            screenHeightDp = 701,
            landscapeOrientation = true,
            oneHandedPref = OneHandedMode.LEFT,
            compactHardwareBar = true,
            isWideKeyLayout = false,
        )
        assertEquals(OneHandedMode.OFF, hw.effectiveOneHanded)
        assertNull(hw.columnWidthDp)
    }

    @Test
    fun settingsSideInsetCentersOnlyOnWideScreens() {
        assertEquals(18, KeyboardScreenLayout.settingsSideInsetDp(411, 18))
        assertEquals(18, KeyboardScreenLayout.settingsSideInsetDp(676, 18))
        assertEquals(100, KeyboardScreenLayout.settingsSideInsetDp(840, 18))
    }
}
