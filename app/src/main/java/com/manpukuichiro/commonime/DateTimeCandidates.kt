package com.manpukuichiro.commonime

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/** Generates dynamic local date and time candidates for common Japanese readings. */
object DateTimeCandidates {
    private fun dynamic(text: String) = Candidate(text, NativeEngine.FLAG_DYNAMIC, "")

    private fun dayOfWeekJa(dow: DayOfWeek): Pair<String, String> = when (dow) {
        DayOfWeek.MONDAY -> "月曜日" to "月"
        DayOfWeek.TUESDAY -> "火曜日" to "火"
        DayOfWeek.WEDNESDAY -> "水曜日" to "水"
        DayOfWeek.THURSDAY -> "木曜日" to "木"
        DayOfWeek.FRIDAY -> "金曜日" to "金"
        DayOfWeek.SATURDAY -> "土曜日" to "土"
        DayOfWeek.SUNDAY -> "日曜日" to "日"
    }

    private fun japaneseEraYear(year: Int): String? = when {
        year == 2019 -> "令和元年"
        year > 2019 -> "令和${year - 2018}年"
        else -> null
    }

    private fun japaneseEraDate(date: LocalDate): String? {
        val era = when {
            date.isBefore(LocalDate.of(2019, 5, 1)) -> null
            date.year == 2019 -> "令和元年"
            else -> "令和${date.year - 2018}年"
        } ?: return null
        return "${era}${date.monthValue}月${date.dayOfMonth}日"
    }

    private fun formatDate(date: LocalDate): List<Candidate> {
        val y = date.year
        val m = date.monthValue
        val d = date.dayOfMonth
        val (_, dowShort) = dayOfWeekJa(date.dayOfWeek)
        val out = mutableListOf(
            dynamic("${y}年${m}月${d}日"),
            dynamic(String.format(Locale.ROOT, "%04d/%02d/%02d", y, m, d)),
            dynamic("${m}月${d}日"),
            dynamic("${m}月${d}日($dowShort)"),
            dynamic("${m}/${d}"),
            dynamic(String.format(Locale.ROOT, "%04d-%02d-%02d", y, m, d)),
        )
        japaneseEraDate(date)?.let { out.add(dynamic(it)) }
        return out
    }

    private fun formatTime(now: LocalDateTime): List<Candidate> {
        val h = now.hour
        val min = now.minute
        return listOf(
            dynamic(String.format(Locale.ROOT, "%02d:%02d", h, min)),
            dynamic(String.format(Locale.ROOT, "%d時%02d分", h, min)),
        )
    }

    private fun formatYear(year: Int): List<Candidate> = buildList {
        add(dynamic("${year}年"))
        japaneseEraYear(year)?.let { add(dynamic(it)) }
    }

    private fun formatMonth(date: LocalDate): List<Candidate> = listOf(
        dynamic("${date.monthValue}月"),
        dynamic("${date.year}年${date.monthValue}月"),
    )

    fun candidatesFor(reading: String, now: LocalDateTime = LocalDateTime.now()): List<Candidate> {
        val today = now.toLocalDate()
        return when (reading) {
            "きょう", "ほんじつ", "ひづけ" -> formatDate(today)
            "きのう", "さくじつ" -> formatDate(today.minusDays(1))
            "おととい", "いっさくじつ" -> formatDate(today.minusDays(2))
            "あした", "あす", "みょうにち" -> formatDate(today.plusDays(1))
            "あさって", "みょうごにち" -> formatDate(today.plusDays(2))
            "いま", "じかん", "じこく" -> formatTime(now)
            "にちじ" -> {
                val y = today.year
                val m = today.monthValue
                val d = today.dayOfMonth
                val h = now.hour
                val min = now.minute
                listOf(
                    dynamic(String.format(Locale.ROOT, "%04d/%02d/%02d %02d:%02d", y, m, d, h, min)),
                    dynamic(String.format(Locale.ROOT, "%d年%d月%d日 %02d:%02d", y, m, d, h, min)),
                    dynamic(String.format(Locale.ROOT, "%04d-%02d-%02d %02d:%02d", y, m, d, h, min)),
                )
            }
            "ことし", "こんねん" -> formatYear(today.year)
            "らいねん", "みょうねん" -> formatYear(today.year + 1)
            "きょねん", "さくねん" -> formatYear(today.year - 1)
            "こんげつ" -> formatMonth(today)
            "らいげつ" -> formatMonth(today.plusMonths(1))
            "せんげつ" -> formatMonth(today.minusMonths(1))
            "ようび" -> {
                val (full, short) = dayOfWeekJa(today.dayOfWeek)
                listOf(dynamic(full), dynamic("($short)"))
            }
            else -> emptyList()
        }
    }

    /**
     * Inserts dynamic date/time candidates right after the top choice so normal
     * top-1 words (e.g. 今日, 今) stay intact while dates remain immediately tappable.
     */
    fun mergeCandidates(
        reading: String,
        base: List<Candidate>,
        now: LocalDateTime = LocalDateTime.now(),
    ): List<Candidate> {
        val dynamicList = candidatesFor(reading, now)
        if (dynamicList.isEmpty()) return base
        val existing = base.mapTo(HashSet()) { it.text }
        val fresh = dynamicList.filterNot { it.text in existing }
        if (fresh.isEmpty()) return base
        if (base.isEmpty()) return fresh
        return listOf(base.first()) + fresh + base.drop(1)
    }
}
