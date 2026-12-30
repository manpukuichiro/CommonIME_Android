package com.manpukuichiro.commonime

import androidx.annotation.StringRes

enum class LiveSpeed(
    val prefValue: String,
    val label: String,
    @get:StringRes val labelRes: Int,
    val delayMs: Long,
    val singleCharDelayMs: Long,
    val deleteDelayMs: Long,
    val autoConvertStride: Int,
) {
    CAUTIOUS("cautious", "慎重", R.string.live_speed_cautious, 750L, 1000L, 650L, 10),
    SLOW("slow", "ゆっくり", R.string.live_speed_slow, 500L, 800L, 500L, 8),
    NORMAL("normal", "標準", R.string.live_speed_normal, 300L, 600L, 350L, 6),
    FAST("fast", "速め", R.string.live_speed_fast, 120L, 350L, 220L, 4),
    FASTEST("fastest", "最速", R.string.live_speed_fastest, 0L, 200L, 150L, 2);

    companion object {
        const val PREF_KEY = "live_speed"
        fun fromPref(value: String?): LiveSpeed = entries.firstOrNull { it.prefValue == value } ?: NORMAL
    }
}

/** Mirrors Windows TextService live-conversion trigger rules and display assembly. */
object LiveTrigger {
    const val DELAY_MS = 300L
    /** Slightly longer pause on a lone kana so flick typing does not flicker single-char kanji. */
    const val SINGLE_CHAR_DELAY_MS = 600L
    /** Wait after Backspace so continuous deletion never flickers half-converted kanji. */
    const val DELETE_DELAY_MS = 350L
    const val AUTO_CONVERT_STRIDE = 6
    /** Auto-commit leading segments once a live clause grows past this many segments. */
    const val AUTO_COMMIT_MAX_SEGMENTS = 6
    const val AUTO_COMMIT_KEEP_SEGMENTS = 2

    fun delayFor(
        committedPrefix: String,
        fromDelete: Boolean = false,
        speed: LiveSpeed = LiveSpeed.NORMAL,
    ): Long = when {
        committedPrefix.length <= 1 -> speed.singleCharDelayMs
        fromDelete -> speed.deleteDelayMs
        else -> speed.delayMs
    }

    fun splitCommittedPrefix(text: String): Pair<String, String> {
        var end = text.length
        while (end > 0) {
            val ch = text[end - 1]
            if (ch in 'a'..'z' || ch in 'A'..'Z') end-- else break
        }
        return text.substring(0, end) to text.substring(end)
    }

    fun isSentenceEndPunctuation(ch: Char): Boolean = when (ch) {
        '。', '！', '？', '．' -> true
        else -> false
    }

    fun isLivePunctuation(ch: Char): Boolean = when (ch) {
        '、', '。', '，', '．', '！', '？', '・', '「', '」', '（', '）' -> true
        else -> false
    }

    fun isLiveTriggerBoundary(ch: Char): Boolean = isLivePunctuation(ch) || when (ch) {
        'は', 'が', 'を', 'に', 'で', 'と', 'も', 'の',
        'へ', 'て', 'た', 'す', 'る', 'だ', 'ね', 'よ' -> true
        else -> false
    }

    fun shouldTriggerNow(
        previousConverted: String,
        committedPrefix: String,
        fromDelete: Boolean = false,
        speed: LiveSpeed = LiveSpeed.NORMAL,
    ): Boolean {
        if (committedPrefix.isEmpty() || committedPrefix == previousConverted) return false
        if (fromDelete) return false
        if (committedPrefix.length < previousConverted.length) return true
        if (previousConverted.isNotEmpty() && !committedPrefix.startsWith(previousConverted)) return true
        val last = committedPrefix.last()
        if (isLivePunctuation(last)) return true
        // Standalone prolonged sound mark (ー / ーー) immediately offers ～ without waiting 600ms.
        if (committedPrefix.all { it == 'ー' }) return true
        if (committedPrefix.length >= 2 && speed.delayMs == 0L) return true
        if (committedPrefix.length >= 2 && isLiveTriggerBoundary(last)) return true
        if (committedPrefix.length >= 2 && committedPrefix.length - previousConverted.length >= speed.autoConvertStride) return true
        return false
    }

    fun buildDisplayText(
        current: String,
        convertedReading: String,
        convertedText: String?,
        segments: List<LiveSegment> = emptyList(),
    ): String {
        val (committedPrefix, pendingSuffix) = splitCommittedPrefix(current)
        if (!convertedText.isNullOrEmpty() && convertedReading.isNotEmpty() &&
            committedPrefix.startsWith(convertedReading)
        ) {
            return convertedText + committedPrefix.substring(convertedReading.length) + pendingSuffix
        }
        // During deletion, preserve earlier intact segments in kanji while only the
        // shortened tail reverts to hiragana until the post-delete debounce fires.
        if (segments.isNotEmpty() && convertedReading.isNotEmpty() && committedPrefix.isNotEmpty()) {
            val prefix = StringBuilder()
            var covered = 0
            for (seg in segments) {
                if (seg.readingStart != covered || seg.readingEnd > committedPrefix.length ||
                    seg.readingEnd > convertedReading.length
                ) break
                if (committedPrefix.substring(seg.readingStart, seg.readingEnd) !=
                    convertedReading.substring(seg.readingStart, seg.readingEnd)
                ) break
                prefix.append(seg.text)
                covered = seg.readingEnd
            }
            if (covered > 0) {
                return prefix.toString() + committedPrefix.substring(covered) + pendingSuffix
            }
        }
        return current
    }
}
