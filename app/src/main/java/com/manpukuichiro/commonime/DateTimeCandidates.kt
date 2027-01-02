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

    private val fullYearMonthDayRegex = Regex("^([0-9]{4})ねん([0-9]{1,2})がつ([0-9]{1,2})(?:にち|か)$")
    private val fullYearMonthRegex = Regex("^([0-9]{4})ねん([0-9]{1,2})がつ$")
    private val monthDayNumRegex = Regex("^([0-9]{1,2})がつ([0-9]{1,2})(?:にち|か)$")
    private val monthDayWordRegex = Regex("^([0-9]{1,2})がつ(ついたち|ふつか|みっか|よっか|いつか|むいか|なのか|ようか|ここのか|とおか|はつか)$")
    private val hourHalfRegex = Regex("^([0-9]{1,2})じはん$")
    private val hourMinuteRegex = Regex("^([0-9]{1,2})じ([0-9]{1,2})(?:ふん|ぷん)$")
    private val hourOnlyRegex = Regex("^([0-9]{1,2})じ$")
    private val numericCounterRegex = Regex("^([0-9]+(?:\\.[0-9]+)?)([ぁ-ゖー]+)$")

    private val namedDays = mapOf(
        "ついたち" to 1,
        "ふつか" to 2,
        "みっか" to 3,
        "よっか" to 4,
        "いつか" to 5,
        "むいか" to 6,
        "なのか" to 7,
        "ようか" to 8,
        "ここのか" to 9,
        "とおか" to 10,
        "はつか" to 20,
    )

    private val counterSuffixes: Map<String, List<String>> = mapOf(
        "ねん" to listOf("年"),
        "ねんかん" to listOf("年間"),
        "かげつ" to listOf("ヶ月", "か月"),
        "げつ" to listOf("ヶ月", "月"),
        "しゅうかん" to listOf("週間"),
        "にち" to listOf("日"),
        "にちかん" to listOf("日間"),
        "じかん" to listOf("時間"),
        "ふん" to listOf("分"),
        "ぷん" to listOf("分"),
        "ふんかん" to listOf("分間"),
        "ぷんかん" to listOf("分間"),
        "びょう" to listOf("秒"),
        "びょうかん" to listOf("秒間"),
        "えん" to listOf("円"),
        "まんえん" to listOf("万円"),
        "どる" to listOf("ドル"),
        "にん" to listOf("人"),
        "めい" to listOf("名"),
        "こ" to listOf("個"),
        "ほん" to listOf("本"),
        "ぽん" to listOf("本"),
        "ぼん" to listOf("本"),
        "まい" to listOf("枚"),
        "さつ" to listOf("冊"),
        "だい" to listOf("台"),
        "かい" to listOf("回", "階"),
        "がい" to listOf("階"),
        "ばん" to listOf("番"),
        "ぱーせんと" to listOf("%"),
        "きろ" to listOf("km", "kg"),
        "せんち" to listOf("cm"),
        "みり" to listOf("mm"),
        "めーとる" to listOf("m"),
        "ぐらむ" to listOf("g"),
        "りっとる" to listOf("L"),
        "さい" to listOf("歳"),
    )

    private fun normalizeDigits(reading: String): String {
        var changed = false
        val sb = StringBuilder(reading.length)
        for (ch in reading) {
            if (ch in '０'..'９') {
                sb.append(('0'.code + (ch.code - '０'.code)).toChar())
                changed = true
            } else if (ch == '．') {
                sb.append('.')
                changed = true
            } else {
                sb.append(ch)
            }
        }
        return if (changed) sb.toString() else reading
    }

    /**
     * Generates direct top-1 candidates for explicit numeric date, time, and counter readings
     * such as `3がつ5か → 3月5日`, `15じはん → 15時半`, `30ぷん → 30分`, `500えん → 500円`.
     */
    fun numericCandidatesFor(reading: String): List<Candidate> {
        if (reading.length < 2) return emptyList()
        val first = reading[0]
        if (first !in '0'..'9' && first !in '０'..'９') return emptyList()
        val normalized = normalizeDigits(reading)

        fullYearMonthDayRegex.matchEntire(normalized)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return emptyList()
            val mo = m.groupValues[2].toIntOrNull() ?: return emptyList()
            val d = m.groupValues[3].toIntOrNull() ?: return emptyList()
            if (mo in 1..12 && d in 1..31) {
                return listOf(
                    dynamic("${y}年${mo}月${d}日"),
                    dynamic(String.format(Locale.ROOT, "%04d/%02d/%02d", y, mo, d)),
                )
            }
        }
        fullYearMonthRegex.matchEntire(normalized)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return emptyList()
            val mo = m.groupValues[2].toIntOrNull() ?: return emptyList()
            if (mo in 1..12) {
                return listOf(
                    dynamic("${y}年${mo}月"),
                    dynamic(String.format(Locale.ROOT, "%04d/%02d", y, mo)),
                )
            }
        }
        monthDayNumRegex.matchEntire(normalized)?.let { m ->
            val mo = m.groupValues[1].toIntOrNull() ?: return emptyList()
            val d = m.groupValues[2].toIntOrNull() ?: return emptyList()
            if (mo in 1..12 && d in 1..31) {
                return listOf(dynamic("${mo}月${d}日"), dynamic("${mo}/${d}"))
            }
        }
        monthDayWordRegex.matchEntire(normalized)?.let { m ->
            val mo = m.groupValues[1].toIntOrNull() ?: return emptyList()
            val d = namedDays[m.groupValues[2]] ?: return emptyList()
            if (mo in 1..12) {
                return listOf(dynamic("${mo}月${d}日"), dynamic("${mo}/${d}"))
            }
        }
        hourHalfRegex.matchEntire(normalized)?.let { m ->
            val h = m.groupValues[1].toIntOrNull() ?: return emptyList()
            if (h in 0..29) {
                return listOf(
                    dynamic("${h}時半"),
                    dynamic(String.format(Locale.ROOT, "%d:30", h)),
                )
            }
        }
        hourMinuteRegex.matchEntire(normalized)?.let { m ->
            val h = m.groupValues[1].toIntOrNull() ?: return emptyList()
            val min = m.groupValues[2].toIntOrNull() ?: return emptyList()
            if (h in 0..29 && min in 0..59) {
                return listOf(
                    dynamic("${h}時${min}分"),
                    dynamic(String.format(Locale.ROOT, "%d:%02d", h, min)),
                )
            }
        }
        hourOnlyRegex.matchEntire(normalized)?.let { m ->
            val h = m.groupValues[1].toIntOrNull() ?: return emptyList()
            if (h in 0..29) {
                return listOf(
                    dynamic("${h}時"),
                    dynamic(String.format(Locale.ROOT, "%d:00", h)),
                )
            }
        }
        numericCounterRegex.matchEntire(normalized)?.let { m ->
            val number = m.groupValues[1]
            val suffix = m.groupValues[2]
            if (suffix == "がつ") {
                val mo = number.toIntOrNull()
                if (mo != null && mo in 1..12) return listOf(dynamic("${mo}月"))
                return emptyList()
            }
            val units = counterSuffixes[suffix] ?: return emptyList()
            return units.map { unit -> dynamic("$number$unit") }
        }
        return emptyList()
    }

    private val pureAsciiDigitsRegex = Regex("^[0-9]+(?:\\.[0-9]+)?$")
    private val pureFullWidthDigitsRegex = Regex("^[０-９]+(?:．[０-９]+)?$")

    /**
     * Offers the opposite-width form (e.g. `123 → １２３`, `１２３ → 123`) when the user types
     * pure numbers in Japanese mode.
     */
    fun fullWidthNumericCandidatesFor(reading: String): List<Candidate> {
        if (reading.isEmpty()) return emptyList()
        if (pureAsciiDigitsRegex.matches(reading)) {
            return listOf(dynamic(SymbolCatalog.toFullWidth(reading)))
        }
        if (pureFullWidthDigitsRegex.matches(reading)) {
            return listOf(dynamic(SymbolCatalog.toHalfWidth(reading)))
        }
        return emptyList()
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
        val numericList = numericCandidatesFor(reading)
        if (numericList.isNotEmpty()) {
            val numericTexts = numericList.mapTo(HashSet()) { it.text }
            return numericList + base.filterNot { it.text in numericTexts }
        }
        val dynamicList = candidatesFor(reading, now)
        if (dynamicList.isEmpty()) return base
        val existing = base.mapTo(HashSet()) { it.text }
        val fresh = dynamicList.filterNot { it.text in existing }
        if (fresh.isEmpty()) return base
        if (base.isEmpty()) return fresh
        return listOf(base.first()) + fresh + base.drop(1)
    }
}
