package com.manpukuichiro.commonime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardStyleTest {
    @Test
    fun themeModeParsesKnownAndFallbackKeys() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("unknown"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("system"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("dark"))
    }

    @Test
    fun lightAndDarkPalettesAreDistinctAndConsistent() {
        assertFalse(KeyboardStyle.Light.isDark)
        assertTrue(KeyboardStyle.Dark.isDark)
        assertNotEquals(KeyboardStyle.Light.background, KeyboardStyle.Dark.background)
        assertNotEquals(KeyboardStyle.Light.paper, KeyboardStyle.Dark.paper)
        assertNotEquals(KeyboardStyle.Light.ink, KeyboardStyle.Dark.ink)
        assertNotEquals(KeyboardStyle.Light.pageBg, KeyboardStyle.Dark.pageBg)
        assertNotEquals(KeyboardStyle.Light.cardBg, KeyboardStyle.Dark.cardBg)
        // Composing highlight must be translucent so text remains legible in both light and dark host apps.
        val lightAlpha = (KeyboardStyle.Light.composingHighlight ushr 24) and 0xFF
        val darkAlpha = (KeyboardStyle.Dark.composingHighlight ushr 24) and 0xFF
        assertTrue(lightAlpha in 0x20..0x80)
        assertTrue(darkAlpha in 0x20..0x80)
    }

    @Test
    fun sculptedKeyFaceCenterTravelsDownOnPress() {
        val restY = KeyboardStyle.keyFaceCenterY(height = 180, density = 3f, pressed = false)
        val pressedY = KeyboardStyle.keyFaceCenterY(height = 180, density = 3f, pressed = true)
        val flatY = KeyboardStyle.keyFaceCenterY(height = 180, density = 3f, pressed = true, flat = true)
        assertTrue(restY < 90f)
        assertTrue(pressedY > restY)
        assertEquals(90f, flatY, 0.01f)
    }
}
