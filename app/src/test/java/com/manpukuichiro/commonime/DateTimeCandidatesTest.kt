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

    @Test
    fun generatesNumericDateTimeAndCounterCandidates() {
        assertEquals(listOf("3月5日", "3/5"), DateTimeCandidates.numericCandidatesFor("3がつ5か").map { it.text })
        assertEquals(listOf("4月1日", "4/1"), DateTimeCandidates.numericCandidatesFor("4がつついたち").map { it.text })
        assertEquals(listOf("2026年12月31日", "2026/12/31"), DateTimeCandidates.numericCandidatesFor("2026ねん12がつ31にち").map { it.text })
        assertEquals(listOf("15時半", "15:30"), DateTimeCandidates.numericCandidatesFor("15じはん").map { it.text })
        assertEquals(listOf("12時30分", "12:30"), DateTimeCandidates.numericCandidatesFor("12じ30ぷん").map { it.text })
        assertEquals(listOf("9時5分", "9:05"), DateTimeCandidates.numericCandidatesFor("9じ5ふん").map { it.text })
        assertEquals(listOf("30分"), DateTimeCandidates.numericCandidatesFor("30ぷん").map { it.text })
        assertEquals(listOf("500円"), DateTimeCandidates.numericCandidatesFor("500えん").map { it.text })
        assertEquals(listOf("3ヶ月", "3か月"), DateTimeCandidates.numericCandidatesFor("３かげつ").map { it.text })
        assertEquals(listOf("1年間"), DateTimeCandidates.numericCandidatesFor("1ねんかん").map { it.text })
        assertTrue(DateTimeCandidates.numericCandidatesFor("13がつ").isEmpty())
        assertTrue(DateTimeCandidates.numericCandidatesFor("20じ75ふん").isEmpty())
    }

    @Test
    fun numericCandidatesTakeTopSlotAndDeduplicateBase() {
        val base = listOf(Candidate("15じはん", 0, ""), Candidate("15時半", 0, ""))
        val merged = DateTimeCandidates.mergeCandidates("15じはん", base, fixedNow)
        assertEquals(listOf("15時半", "15:30", "15じはん"), merged.map { it.text })
    }
}
