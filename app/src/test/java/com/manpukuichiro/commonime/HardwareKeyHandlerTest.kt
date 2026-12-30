package com.manpukuichiro.commonime

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class HardwareKeyHandlerTest {
    private fun resolve(
        keyCode: Int,
        unicodeChar: Int = 0,
        ctrl: Boolean = false,
        alt: Boolean = false,
        meta: Boolean = false,
        shift: Boolean = false,
        japaneseMode: Boolean = true,
        password: Boolean = false,
        hasComposing: Boolean = false,
        selectingCandidate: Boolean = false,
    ) = HardwareKeyHandler.resolve(
        keyCode = keyCode,
        unicodeChar = unicodeChar,
        ctrl = ctrl,
        alt = alt,
        meta = meta,
        shift = shift,
        japaneseMode = japaneseMode,
        password = password,
        hasComposing = hasComposing,
        selectingCandidate = selectingCandidate,
    )

    @Test
    fun languageToggleShortcutsWorkInJapaneseAndEnglishModes() {
        for (jp in listOf(true, false)) {
            assertEquals(HardwareKeyAction.ToggleLanguage, resolve(KeyEvent.KEYCODE_ZENKAKU_HANKAKU, japaneseMode = jp))
            assertEquals(HardwareKeyAction.ToggleLanguage, resolve(KeyEvent.KEYCODE_SPACE, ctrl = true, japaneseMode = jp))
            assertEquals(HardwareKeyAction.ToggleLanguage, resolve(KeyEvent.KEYCODE_GRAVE, alt = true, japaneseMode = jp))
            assertEquals(HardwareKeyAction.ToggleLanguage, resolve(KeyEvent.KEYCODE_LANGUAGE_SWITCH, japaneseMode = jp))
            assertEquals(HardwareKeyAction.SwitchToJapanese, resolve(KeyEvent.KEYCODE_KANA, japaneseMode = jp))
            assertEquals(HardwareKeyAction.SwitchToEnglish, resolve(KeyEvent.KEYCODE_EISU, japaneseMode = jp))
        }
        assertEquals(HardwareKeyAction.SwitchToJapanese, resolve(KeyEvent.KEYCODE_HENKAN, japaneseMode = false))
        assertEquals(HardwareKeyAction.SwitchToEnglish, resolve(KeyEvent.KEYCODE_MUHENKAN, japaneseMode = true))
    }

    @Test
    fun passwordAndEnglishAndAppShortcutsAlwaysPassThrough() {
        assertEquals(HardwareKeyAction.PassThrough, resolve(KeyEvent.KEYCODE_A, 'a'.code, password = true))
        assertEquals(HardwareKeyAction.PassThrough, resolve(KeyEvent.KEYCODE_ZENKAKU_HANKAKU, password = true))
        assertEquals(HardwareKeyAction.PassThrough, resolve(KeyEvent.KEYCODE_A, 'a'.code, japaneseMode = false))
        assertEquals(HardwareKeyAction.PassThrough, resolve(KeyEvent.KEYCODE_C, 'c'.code, ctrl = true, hasComposing = true))
        assertEquals(HardwareKeyAction.PassThrough, resolve(KeyEvent.KEYCODE_V, 'v'.code, ctrl = true))
        assertEquals(HardwareKeyAction.PassThrough, resolve(KeyEvent.KEYCODE_TAB, alt = true, hasComposing = true))
        assertEquals(HardwareKeyAction.PassThrough, resolve(KeyEvent.KEYCODE_A, 'a'.code, meta = true))
    }

    @Test
    fun printableRomajiAndPunctuationInputInJapaneseMode() {
        assertEquals(HardwareKeyAction.InputText("a"), resolve(KeyEvent.KEYCODE_A, 'a'.code))
        assertEquals(HardwareKeyAction.InputText("."), resolve(KeyEvent.KEYCODE_PERIOD, '.'.code, hasComposing = true))
        assertEquals(HardwareKeyAction.InputText("-"), resolve(KeyEvent.KEYCODE_MINUS, '-'.code, hasComposing = true))
        assertEquals(HardwareKeyAction.InputText("1"), resolve(KeyEvent.KEYCODE_1, '1'.code, hasComposing = false))
        assertEquals(HardwareKeyAction.InputText("1"), resolve(KeyEvent.KEYCODE_1, '1'.code, hasComposing = true, selectingCandidate = false))
    }

    @Test
    fun composingNavigationConversionAndScriptCommitKeys() {
        assertEquals(HardwareKeyAction.Commit, resolve(KeyEvent.KEYCODE_ENTER, hasComposing = true))
        assertEquals(HardwareKeyAction.PassThrough, resolve(KeyEvent.KEYCODE_ENTER, hasComposing = false))
        assertEquals(HardwareKeyAction.Backspace, resolve(KeyEvent.KEYCODE_DEL, hasComposing = true))
        assertEquals(HardwareKeyAction.PassThrough, resolve(KeyEvent.KEYCODE_DEL, hasComposing = false))
        assertEquals(HardwareKeyAction.Cancel, resolve(KeyEvent.KEYCODE_ESCAPE, hasComposing = true))
        assertEquals(HardwareKeyAction.PassThrough, resolve(KeyEvent.KEYCODE_ESCAPE, hasComposing = false))

        assertEquals(HardwareKeyAction.StepCandidate(1), resolve(KeyEvent.KEYCODE_SPACE, hasComposing = true))
        assertEquals(HardwareKeyAction.StepCandidate(-1), resolve(KeyEvent.KEYCODE_SPACE, shift = true, hasComposing = true))
        assertEquals(HardwareKeyAction.StepCandidate(1), resolve(KeyEvent.KEYCODE_DPAD_DOWN, hasComposing = true))
        assertEquals(HardwareKeyAction.StepCandidate(-1), resolve(KeyEvent.KEYCODE_DPAD_UP, hasComposing = true))
        assertEquals(HardwareKeyAction.StepCandidate(1), resolve(KeyEvent.KEYCODE_TAB, hasComposing = true))
        assertEquals(HardwareKeyAction.StepCandidate(-1), resolve(KeyEvent.KEYCODE_TAB, shift = true, hasComposing = true))

        assertEquals(HardwareKeyAction.MoveSegment(-1), resolve(KeyEvent.KEYCODE_DPAD_LEFT, hasComposing = true))
        assertEquals(HardwareKeyAction.MoveSegment(1), resolve(KeyEvent.KEYCODE_DPAD_RIGHT, hasComposing = true))
        assertEquals(HardwareKeyAction.ResizeSegment(-1), resolve(KeyEvent.KEYCODE_DPAD_LEFT, shift = true, hasComposing = true))
        assertEquals(HardwareKeyAction.ResizeSegment(1), resolve(KeyEvent.KEYCODE_DPAD_RIGHT, shift = true, hasComposing = true))

        assertEquals(HardwareKeyAction.CommitHiragana, resolve(KeyEvent.KEYCODE_F6, hasComposing = true))
        assertEquals(HardwareKeyAction.CommitKatakana, resolve(KeyEvent.KEYCODE_F7, hasComposing = true))
        assertEquals(HardwareKeyAction.SelectCandidate(2), resolve(KeyEvent.KEYCODE_3, '3'.code, hasComposing = true, selectingCandidate = true))
        assertEquals(HardwareKeyAction.InputText("#"), resolve(KeyEvent.KEYCODE_3, '#'.code, shift = true, hasComposing = true, selectingCandidate = true))
    }

    @Test
    fun idleSpaceCommitsFullOrHalfWidthSpace() {
        assertEquals(HardwareKeyAction.CommitFullWidthSpace, resolve(KeyEvent.KEYCODE_SPACE, hasComposing = false))
        assertEquals(HardwareKeyAction.CommitHalfWidthSpace, resolve(KeyEvent.KEYCODE_SPACE, shift = true, hasComposing = false))
    }
}
