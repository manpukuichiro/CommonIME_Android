package com.manpukuichiro.commonime

import android.view.KeyEvent

/** Pure decision logic for physical (Bluetooth / USB) keyboard events. */
sealed interface HardwareKeyAction {
    data object PassThrough : HardwareKeyAction
    data object ToggleLanguage : HardwareKeyAction
    data object SwitchToJapanese : HardwareKeyAction
    data object SwitchToEnglish : HardwareKeyAction
    data class InputText(val text: String) : HardwareKeyAction
    data object CommitFullWidthSpace : HardwareKeyAction
    data object CommitHalfWidthSpace : HardwareKeyAction
    data class StepCandidate(val direction: Int) : HardwareKeyAction
    data class SelectCandidate(val index: Int) : HardwareKeyAction
    data object Commit : HardwareKeyAction
    data object Backspace : HardwareKeyAction
    data object Cancel : HardwareKeyAction
    data class MoveSegment(val direction: Int) : HardwareKeyAction
    data class ResizeSegment(val direction: Int) : HardwareKeyAction
    data object CommitHiragana : HardwareKeyAction
    data object CommitKatakana : HardwareKeyAction
}

object HardwareKeyHandler {
    fun resolve(
        keyCode: Int,
        unicodeChar: Int,
        ctrl: Boolean,
        alt: Boolean,
        meta: Boolean,
        shift: Boolean,
        japaneseMode: Boolean,
        password: Boolean,
        hasComposing: Boolean,
        selectingCandidate: Boolean,
    ): HardwareKeyAction {
        if (password) return HardwareKeyAction.PassThrough

        // Language switch keys work in both Japanese and English modes.
        when (keyCode) {
            KeyEvent.KEYCODE_ZENKAKU_HANKAKU,
            KeyEvent.KEYCODE_SWITCH_CHARSET,
            KeyEvent.KEYCODE_LANGUAGE_SWITCH,
            -> return HardwareKeyAction.ToggleLanguage

            KeyEvent.KEYCODE_KANA,
            KeyEvent.KEYCODE_KATAKANA_HIRAGANA,
            -> return HardwareKeyAction.SwitchToJapanese

            KeyEvent.KEYCODE_EISU -> return HardwareKeyAction.SwitchToEnglish

            KeyEvent.KEYCODE_GRAVE -> if (alt && !ctrl && !meta) return HardwareKeyAction.ToggleLanguage
            KeyEvent.KEYCODE_SPACE -> if (ctrl && !alt && !meta) return HardwareKeyAction.ToggleLanguage
            KeyEvent.KEYCODE_HENKAN -> if (!hasComposing && !japaneseMode) return HardwareKeyAction.SwitchToJapanese
            KeyEvent.KEYCODE_MUHENKAN -> if (!hasComposing && japaneseMode) return HardwareKeyAction.SwitchToEnglish
        }

        if (!japaneseMode) return HardwareKeyAction.PassThrough

        // Never intercept system or application shortcuts (Ctrl+C/V/A/Z, Alt+Tab, Meta+*).
        if (ctrl || alt || meta) return HardwareKeyAction.PassThrough

        if (hasComposing) {
            when (keyCode) {
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> return HardwareKeyAction.Commit
                KeyEvent.KEYCODE_DEL -> return HardwareKeyAction.Backspace
                KeyEvent.KEYCODE_ESCAPE -> return HardwareKeyAction.Cancel
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_TAB -> {
                    return HardwareKeyAction.StepCandidate(if (shift) -1 else 1)
                }
                KeyEvent.KEYCODE_HENKAN -> return HardwareKeyAction.StepCandidate(1)
                KeyEvent.KEYCODE_MUHENKAN, KeyEvent.KEYCODE_F6 -> return HardwareKeyAction.CommitHiragana
                KeyEvent.KEYCODE_F7 -> return HardwareKeyAction.CommitKatakana
                KeyEvent.KEYCODE_DPAD_DOWN -> return HardwareKeyAction.StepCandidate(1)
                KeyEvent.KEYCODE_DPAD_UP -> return HardwareKeyAction.StepCandidate(-1)
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    return if (shift) HardwareKeyAction.ResizeSegment(-1) else HardwareKeyAction.MoveSegment(-1)
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    return if (shift) HardwareKeyAction.ResizeSegment(1) else HardwareKeyAction.MoveSegment(1)
                }
                in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> {
                    if (selectingCandidate && !shift) {
                        return HardwareKeyAction.SelectCandidate(keyCode - KeyEvent.KEYCODE_1)
                    }
                }
            }
        } else {
            if (keyCode == KeyEvent.KEYCODE_SPACE) {
                return if (shift) HardwareKeyAction.CommitHalfWidthSpace else HardwareKeyAction.CommitFullWidthSpace
            }
        }

        // Ignore dead-key accents and non-printable control characters.
        if (unicodeChar != 0 && (unicodeChar and KeyEvent.META_CTRL_MASK) == 0 && unicodeChar in 0x21..0x7E) {
            return HardwareKeyAction.InputText(unicodeChar.toChar().toString())
        }
        return HardwareKeyAction.PassThrough
    }
}
