package com.manpukuichiro.commonime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardLayoutPrefsTest {
    @Test
    fun parsesUnknownPreferencesToDefaults() {
        assertEquals(KeyboardHeight.NORMAL, KeyboardHeight.fromPref(null))
        assertEquals(KeyboardHeight.NORMAL, KeyboardHeight.fromPref("invalid"))
        assertEquals(KeyboardHeight.COMPACT, KeyboardHeight.fromPref("compact"))
        assertEquals(KeyboardHeight.TALL, KeyboardHeight.fromPref("tall"))
        assertEquals(OneHandedMode.OFF, OneHandedMode.fromPref(null))
        assertEquals(OneHandedMode.LEFT, OneHandedMode.fromPref("left"))
        assertEquals(OneHandedMode.RIGHT, OneHandedMode.fromPref("right"))
    }

    @Test
    fun heightScalingOrdersCompactNormalTall() {
        val compact = KeyboardLayoutPrefs.scaledDp(70, KeyboardHeight.COMPACT, landscape = false)
        val normal = KeyboardLayoutPrefs.scaledDp(70, KeyboardHeight.NORMAL, landscape = false)
        val tall = KeyboardLayoutPrefs.scaledDp(70, KeyboardHeight.TALL, landscape = false)
        assertEquals(70, normal)
        assertTrue(compact < normal)
        assertTrue(normal < tall)
    }
}
