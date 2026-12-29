package com.manpukuichiro.commonime

import android.text.InputType
import org.junit.Assert.*
import org.junit.Test

class KeyEventPolicyTest {
    private val text = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
    @Test fun lineStartsAndUnknownTextSendTheKey() {
        assertTrue(KeyEventPolicy.backspaceAsKey("", text))
        assertTrue(KeyEventPolicy.backspaceAsKey(null, text))
        assertTrue(KeyEventPolicy.backspaceAsKey("上の行\n", text))
        assertTrue(KeyEventPolicy.backspaceAsKey("\n", text))
    }
    @Test fun charactersBeforeTheCaretAreDeletedDirectly() {
        assertFalse(KeyEventPolicy.backspaceAsKey("あいう", text))
        assertFalse(KeyEventPolicy.backspaceAsKey("行1\n行", text))
        assertFalse(KeyEventPolicy.backspaceAsKey("😀", InputType.TYPE_CLASS_TEXT))
    }
    @Test fun typeNullFieldsAlwaysSendTheKey() {
        assertTrue(KeyEventPolicy.backspaceAsKey("あいう", InputType.TYPE_NULL))
    }
}
