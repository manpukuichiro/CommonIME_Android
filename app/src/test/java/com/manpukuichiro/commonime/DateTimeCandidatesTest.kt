package com.manpukuichiro.commonime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class DateTimeCandidatesTest {
    private val fixedNow = LocalDateTime.of(2026, 12, 29, 20, 23)

    @Test
    fun generatesTodayDateFormatsAndReiwaEra() {
        val list = DateTimeCandidates.candidatesFor("きょう", fixedNow)
        val texts = list.map { it.text }
        assertTrue("2026年12月29日" in texts)
        assertTrue("2026/12/29" in texts)
        assertTrue("12月29日" in texts)
        assertTrue("12月29日(火)" in texts)
        assertTrue("12/29" in texts)
        assertTrue("2026-12-29" in texts)
        assertTrue("令和8年12月29日" in texts)
        assertTrue(list.all { it.flags and NativeEngine.FLAG_DYNAMIC != 0 })
    }

    @Test
    fun generatesRelativeDatesAndTime() {
        assertTrue("2026年12月28日" in DateTimeCandidates.candidatesFor("きのう", fixedNow).map { it.text })
        assertTrue("2026年12月30日" in DateTimeCandidates.candidatesFor("あした", fixedNow).map { it.text })
        assertEquals(listOf("20:23", "20時23分"), DateTimeCandidates.candidatesFor("いま", fixedNow).map { it.text })
        assertTrue("2026/12/29 20:23" in DateTimeCandidates.candidatesFor("にちじ", fixedNow).map { it.text })
        assertEquals(listOf("2026年", "令和8年"), DateTimeCandidates.candidatesFor("ことし", fixedNow).map { it.text })
        assertEquals(listOf("1月", "2027年1月"), DateTimeCandidates.candidatesFor("らいげつ", fixedNow).map { it.text })
        assertEquals(listOf("火曜日", "(火)"), DateTimeCandidates.candidatesFor("ようび", fixedNow).map { it.text })
    }

    @Test
    fun mergesAfterTopCandidateWithoutDisplacingTop1() {
        val base = listOf(Candidate("今日", 0, ""), Candidate("キョウ", 0, ""))
        val merged = DateTimeCandidates.mergeCandidates("きょう", base, fixedNow)
        assertEquals("今日", merged[0].text)
        assertEquals("2026年12月29日", merged[1].text)
        assertTrue("キョウ" in merged.map { it.text })
    }
}
