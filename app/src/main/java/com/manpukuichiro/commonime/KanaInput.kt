package com.manpukuichiro.commonime

import kotlin.math.abs

/** Follows one flick: hysteresis keeps the shown direction stable, and a fast short flick still counts. */
class FlickTracker {
    private var originX = 0f
    private var originY = 0f
    private var startedAt = 0L
    private var enter = 0f
    var direction = 0
        private set
    fun start(x: Float, y: Float, time: Long, threshold: Float) {
        originX = x; originY = y; startedAt = time; enter = threshold; direction = 0
    }
    fun move(x: Float, y: Float): Int {
        val dx = x - originX
        val dy = y - originY
        val distance = maxOf(abs(dx), abs(dy))
        val horizontal = direction == 1 || direction == 3
        val along = if (horizontal) abs(dx) else abs(dy)
        val across = if (horizontal) abs(dy) else abs(dx)
        direction = when {
            direction == 0 -> KanaInput.direction(dx, dy, enter)
            distance < enter * RETURN_RATIO -> 0
            // Near a diagonal, keep the direction already shown under the finger.
            (across > along * SWITCH_RATIO) != horizontal -> if (dx < 0) 1 else 3
            else -> if (dy < 0) 2 else 4
        }
        return direction
    }
    fun release(x: Float, y: Float, time: Long): Int {
        move(x, y)
        if (direction == 0 && time - startedAt <= QUICK_FLICK_MS) {
            direction = KanaInput.direction(x - originX, y - originY, enter * QUICK_RATIO)
        }
        return direction
    }
    private companion object {
        const val RETURN_RATIO = 0.65f
        const val SWITCH_RATIO = 1.25f
        const val QUICK_RATIO = 0.6f
        const val QUICK_FLICK_MS = 120L
    }
}

object KanaInput {
    // Center, left, up, right, down. Repeated taps always repeat the center kana.
    val groups = listOf("あいうえお", "かきくけこ", "さしすせそ", "たちつてと", "なにぬねの",
        "はひふへほ", "まみむめも", "や（ゆ）よ", "らりるれろ", "わをんー〜", "、。？！…")
    fun direction(dx: Float, dy: Float, threshold: Float): Int = when {
        maxOf(abs(dx), abs(dy)) < threshold -> 0
        abs(dx) >= abs(dy) -> if (dx < 0) 1 else 3
        else -> if (dy < 0) 2 else 4
    }
    fun modify(text: String): String {
        if (text.isEmpty()) return text
        val cycles = listOf("あぁ", "いぃ", "うぅゔ", "えぇ", "おぉ", "かが", "きぎ", "くぐ", "けげ", "こご",
            "さざ", "しじ", "すず", "せぜ", "そぞ", "ただ", "ちぢ", "つっづ", "てで", "とど",
            "はばぱ", "ひびぴ", "ふぶぷ", "へべぺ", "ほぼぽ", "やゃ", "ゆゅ", "よょ", "わゎ")
        val last = text.last()
        val cycle = cycles.firstOrNull { last in it } ?: return text
        return text.dropLast(1) + cycle[(cycle.indexOf(last) + 1) % cycle.length]
    }
    fun deleteLast(text: String): String = if (text.isEmpty()) text else text.substring(0, text.offsetByCodePoints(text.length, -1))
    fun toHiragana(text: String): String = buildString(text.length) {
        for (ch in text) append(if (ch in 'ァ'..'ヶ') (ch.code - 0x60).toChar() else ch)
    }
    fun toKatakana(text: String): String = buildString(text.length) {
        for (ch in text) append(if (ch in 'ぁ'..'ゖ') (ch.code + 0x60).toChar() else ch)
    }
}
