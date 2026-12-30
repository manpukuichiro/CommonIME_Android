package com.manpukuichiro.commonime

import android.text.InputType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputModePolicyTest {
    @Test
    fun browserUriBarPreservesSavedLanguageMode() {
        val uriField = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        assertEquals("あ", InputModePolicy.initialMode(uriField, "あ"))
        assertEquals("ABC", InputModePolicy.initialMode(uriField, "ABC"))
        assertFalse(InputModePolicy.isPassword(uriField))
    }

    @Test
    fun passwordAndEmailFieldsStartInAscii() {
        val textPassword = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val webPassword = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        val visiblePassword = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        val email = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        val webEmail = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS

        assertTrue(InputModePolicy.isPassword(textPassword))
        assertTrue(InputModePolicy.isPassword(webPassword))
        assertTrue(InputModePolicy.isPassword(visiblePassword))
        assertEquals("ABC", InputModePolicy.initialMode(textPassword, "あ"))
        assertEquals("ABC", InputModePolicy.initialMode(webPassword, "あ"))
        assertEquals("ABC", InputModePolicy.initialMode(visiblePassword, "あ"))
        assertEquals("ABC", InputModePolicy.initialMode(email, "あ"))
        assertEquals("ABC", InputModePolicy.initialMode(webEmail, "あ"))
    }

    @Test
    fun numericAndNormalFieldsBehaveExpectedly() {
        val numberPassword = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        assertTrue(InputModePolicy.isPassword(numberPassword))
        assertEquals("123", InputModePolicy.initialMode(numberPassword, "あ"))
        assertEquals("123", InputModePolicy.initialMode(InputType.TYPE_CLASS_PHONE, "あ"))
        assertEquals("123", InputModePolicy.initialMode(InputType.TYPE_CLASS_DATETIME, "あ"))

        val normal = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_NORMAL
        assertEquals("あ", InputModePolicy.initialMode(normal, "あ"))
        assertEquals("ABC", InputModePolicy.initialMode(normal, "ABC"))
    }
}
