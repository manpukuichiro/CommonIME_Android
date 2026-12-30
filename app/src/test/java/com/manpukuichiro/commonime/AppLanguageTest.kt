package com.manpukuichiro.commonime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLanguageTest {
    @Test
    fun parsesUnknownValuesToSystemDefault() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromKey(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromKey("fr"))
        assertEquals(AppLanguage.JAPANESE, AppLanguage.fromKey("ja"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromKey("en"))
    }

    @Test
    fun mapsLanguageTags() {
        assertNull(AppLanguage.SYSTEM.languageTag)
        assertEquals("ja", AppLanguage.JAPANESE.languageTag)
        assertEquals("en", AppLanguage.ENGLISH.languageTag)
    }
}
