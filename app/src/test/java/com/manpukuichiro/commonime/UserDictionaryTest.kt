package com.manpukuichiro.commonime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserDictionaryTest {
    @Test
    fun normalizesKatakanaAndFullWidthAscii() {
        assertEquals("めあど", UserDictionary.normalizeReading("  メアド "))
        assertEquals("abc123", UserDictionary.normalizeReading("ＡＢＣ１２３"))
        assertEquals("じゅうしょ", UserDictionary.normalizeReading("ジュウショ"))
    }

    @Test
    fun exactMatchPromotedToTopAndDeduplicated() {
        val entries = listOf(
            UserWord("めあど", "test@example.com"),
            UserWord("めあどしごと", "work@example.com"),
        )
        val base = listOf(
            Candidate("メアド", 0, ""),
            Candidate("test@example.com", 0, ""),
            Candidate("めあど", 0, ""),
        )
        val merged = UserDictionary.mergeCandidates("めあど", base, entries, allowPrefix = true)
        assertEquals(
            listOf("test@example.com", "work@example.com", "メアド", "めあど"),
            merged.map { it.text },
        )
        assertTrue(merged[0].flags and NativeEngine.FLAG_USER_DICT != 0)
        assertTrue(merged[1].flags and NativeEngine.FLAG_USER_DICT != 0)
    }

    @Test
    fun prefixMatchAppearsAfterTopChoice() {
        val entries = listOf(UserWord("めあど", "test@example.com"))
        val base = listOf(Candidate("目当て", 0, ""), Candidate("メア", 0, ""))
        val merged = UserDictionary.mergeCandidates("めあ", base, entries, allowPrefix = true)
        assertEquals(listOf("目当て", "test@example.com", "メア"), merged.map { it.text })
    }

    @Test
    fun singleCharReadingDoesNotTriggerPrefixMatch() {
        val entries = listOf(UserWord("めあど", "test@example.com"))
        val base = listOf(Candidate("目", 0, ""))
        val merged = UserDictionary.mergeCandidates("め", base, entries, allowPrefix = true)
        assertEquals(listOf("目"), merged.map { it.text })
    }
}
