package com.manpukuichiro.commonime

import android.os.SystemClock

/** Gboard-style shift: one tap capitalizes the next character, a quick second tap locks. */
class ShiftState(private val now: () -> Long = SystemClock::uptimeMillis) {
    private enum class Mode { OFF, ONCE, LOCKED }
    private var mode = Mode.OFF
    private var tappedAt = 0L
    val capital get() = mode != Mode.OFF
    val symbol get() = when(mode) { Mode.OFF -> "shift"; Mode.ONCE -> "shift_on"; Mode.LOCKED -> "shift_lock" }
    val description get() = when(mode) {
        Mode.OFF -> "大文字：オフ"
        Mode.ONCE -> "大文字：次の1文字"
        Mode.LOCKED -> "大文字：固定"
    }
    fun tap() {
        val time = now()
        mode = when(mode) {
            Mode.OFF -> Mode.ONCE
            Mode.ONCE -> if(time - tappedAt <= DOUBLE_TAP_MS) Mode.LOCKED else Mode.OFF
            Mode.LOCKED -> Mode.OFF
        }
        tappedAt = time
    }
    /** A character was typed; returns true when the key labels must change. */
    fun consume(): Boolean {
        if(mode != Mode.ONCE) return false
        mode = Mode.OFF
        return true
    }
    fun reset() { mode = Mode.OFF }
    private companion object { const val DOUBLE_TAP_MS = 300L }
}
