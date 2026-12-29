package com.manpukuichiro.commonime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveTriggerTest {
    @Test
    fun splitsPendingRomajiSuffixFromCommittedKana() {
        assertEquals("きょうは" to "", LiveTrigger.splitCommittedPrefix("きょうは"))
        assertEquals("きょうは" to "k", LiveTrigger.splitCommittedPrefix("きょうはk"))
        assertEquals("" to "sh", LiveTrigger.splitCommittedPrefix("sh"))
        assertEquals("" to "", LiveTrigger.splitCommittedPrefix(""))
    }

    @Test
    fun triggersOnBoundariesPunctuationStrideShrinkAndInPlaceEdit() {
        assertFalse(LiveTrigger.shouldTriggerNow("", ""))
        assertFalse(LiveTrigger.shouldTriggerNow("きょうは", "きょうは"))
        assertFalse(LiveTrigger.shouldTriggerNow("", "き"))
        assertFalse(LiveTrigger.shouldTriggerNow("", "きょう"))
        // Boundary kana triggers once length >= 2.
        assertFalse(LiveTrigger.shouldTriggerNow("", "は"))
        assertTrue(LiveTrigger.shouldTriggerNow("", "きょうは"))
        // Punctuation and standalone prolonged sound mark (ー) trigger immediately.
        assertTrue(LiveTrigger.shouldTriggerNow("今日は", "きょうは、"))
        assertTrue(LiveTrigger.shouldTriggerNow("", "。"))
        assertTrue(LiveTrigger.shouldTriggerNow("", "ー"))
        assertTrue(LiveTrigger.shouldTriggerNow("ー", "ーー"))
        // 6-character stride without boundary kana.
        assertFalse(LiveTrigger.shouldTriggerNow("", "あいうえお"))
        assertTrue(LiveTrigger.shouldTriggerNow("", "あいうえおか"))
        // Shrink (non-delete) and in-place kana modification (゛゜) trigger immediately,
        // while Backspace waits for DELETE_DELAY_MS so continuous deletion never flickers.
        assertTrue(LiveTrigger.shouldTriggerNow("きょうは", "きょう"))
        assertFalse(LiveTrigger.shouldTriggerNow("きょうは", "きょう", fromDelete = true))
        assertFalse(LiveTrigger.shouldTriggerNow("きょうは、", "きょうは", fromDelete = true))
        assertTrue(LiveTrigger.shouldTriggerNow("か", "が"))
        // Single-char debounce is longer than multi-char; delete uses 350ms for multi-char.
        assertEquals(600L, LiveTrigger.delayFor("き"))
        assertEquals(600L, LiveTrigger.delayFor("き", fromDelete = true))
        assertEquals(300L, LiveTrigger.delayFor("きょ"))
        assertEquals(350L, LiveTrigger.delayFor("きょ", fromDelete = true))
        // Sentence-ending punctuation helper for auto-commit.
        assertTrue(LiveTrigger.isSentenceEndPunctuation('。'))
        assertTrue(LiveTrigger.isSentenceEndPunctuation('！'))
        assertTrue(LiveTrigger.isSentenceEndPunctuation('？'))
        assertTrue(LiveTrigger.isSentenceEndPunctuation('．'))
        assertFalse(LiveTrigger.isSentenceEndPunctuation('、'))
        assertFalse(LiveTrigger.isSentenceEndPunctuation('あ'))
    }

    @Test
    fun buildsDisplayTextKeepingConvertedPrefixAndUnconvertedTail() {
        assertEquals("今日はあk", LiveTrigger.buildDisplayText("きょうはあk", "きょうは", "今日は"))
        assertEquals("今日は", LiveTrigger.buildDisplayText("きょうは", "きょうは", "今日は"))
        assertEquals("が", LiveTrigger.buildDisplayText("が", "か", "蚊"))
        assertEquals("k", LiveTrigger.buildDisplayText("k", "", null))
        // During deletion, intact earlier segments stay in kanji while the shortened tail reverts to kana.
        val segments = listOf(
            LiveSegment(0, 4, "今日は", false),
            LiveSegment(4, 8, "雨です", false),
        )
        assertEquals(
            "今日はあめで",
            LiveTrigger.buildDisplayText("きょうはあめで", "きょうはあめです", "今日は雨です", segments),
        )
        assertEquals(
            "今日はあk",
            LiveTrigger.buildDisplayText("きょうはあk", "きょうはあめです", "今日は雨です", segments),
        )
        assertEquals(
            "きょう",
            LiveTrigger.buildDisplayText("きょう", "きょうはあめです", "今日は雨です", segments),
        )
    }

    @Test
    fun supportsFiveStageLiveConversionSpeeds() {
        assertEquals(LiveSpeed.NORMAL, LiveSpeed.fromPref(null))
        assertEquals(LiveSpeed.NORMAL, LiveSpeed.fromPref("unknown"))
        assertEquals(LiveSpeed.FASTEST, LiveSpeed.fromPref("fastest"))
        assertEquals(LiveSpeed.CAUTIOUS, LiveSpeed.fromPref("cautious"))

        // Fastest triggers immediately on 2+ chars (non-delete), while keeping a short 1-char & delete debounce.
        assertFalse(LiveTrigger.shouldTriggerNow("", "き", speed = LiveSpeed.FASTEST))
        assertTrue(LiveTrigger.shouldTriggerNow("", "きょ", speed = LiveSpeed.FASTEST))
        assertFalse(LiveTrigger.shouldTriggerNow("きょう", "きょ", fromDelete = true, speed = LiveSpeed.FASTEST))
        assertEquals(200L, LiveTrigger.delayFor("き", speed = LiveSpeed.FASTEST))
        assertEquals(0L, LiveTrigger.delayFor("きょ", speed = LiveSpeed.FASTEST))
        assertEquals(150L, LiveTrigger.delayFor("きょ", fromDelete = true, speed = LiveSpeed.FASTEST))

        // Left-to-right order runs from CAUTIOUS (slowest) to FASTEST (fastest).
        val ordered = LiveSpeed.entries
        assertEquals(LiveSpeed.CAUTIOUS, ordered.first())
        assertEquals(LiveSpeed.FASTEST, ordered.last())
        for (i in 0 until ordered.lastIndex) {
            assertTrue(ordered[i].delayMs > ordered[i + 1].delayMs)
            assertTrue(ordered[i].singleCharDelayMs > ordered[i + 1].singleCharDelayMs)
            assertTrue(ordered[i].deleteDelayMs > ordered[i + 1].deleteDelayMs)
            assertTrue(ordered[i].autoConvertStride > ordered[i + 1].autoConvertStride)
        }
    }
}
