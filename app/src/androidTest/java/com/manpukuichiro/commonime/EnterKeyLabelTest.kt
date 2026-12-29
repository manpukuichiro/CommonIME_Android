package com.manpukuichiro.commonime

import android.view.inputmethod.EditorInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EnterKeyLabelTest {
    private fun info(options: Int, label: String? = null, id: Int = 0) =
        EditorInfo().apply { imeOptions = options; actionLabel = label; actionId = id }
    @Test fun labelsFollowTheFieldAction() {
        assertEquals("検索", EnterKeyLabel.of(info(EditorInfo.IME_ACTION_SEARCH), false))
        assertEquals("送信", EnterKeyLabel.of(info(EditorInfo.IME_ACTION_SEND), false))
        assertEquals("次へ", EnterKeyLabel.of(info(EditorInfo.IME_ACTION_NEXT), false))
        assertEquals("完了", EnterKeyLabel.of(info(EditorInfo.IME_ACTION_DONE), false))
        assertEquals("移動", EnterKeyLabel.of(info(EditorInfo.IME_ACTION_GO), false))
        assertEquals("前へ", EnterKeyLabel.of(info(EditorInfo.IME_ACTION_PREVIOUS), false))
        // Newline fields and NO_ENTER_ACTION keep the return arrow.
        assertNull(EnterKeyLabel.of(info(EditorInfo.IME_ACTION_UNSPECIFIED), false))
        assertNull(EnterKeyLabel.of(info(EditorInfo.IME_ACTION_NONE), false))
        assertNull(EnterKeyLabel.of(info(EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_ENTER_ACTION), false))
        assertNull(EnterKeyLabel.of(null, false))
        // A reading in progress is committed first, whatever the field action.
        assertEquals("確定", EnterKeyLabel.of(info(EditorInfo.IME_ACTION_SEARCH), true))
        // App-defined labels apply only with their action id.
        assertEquals("投稿", EnterKeyLabel.of(info(EditorInfo.IME_ACTION_DONE, "投稿", 42), false))
        assertEquals(42, EnterKeyLabel.customAction(info(EditorInfo.IME_ACTION_DONE, "投稿", 42)))
        assertEquals("完了", EnterKeyLabel.of(info(EditorInfo.IME_ACTION_DONE, "投稿"), false))
        assertNull(EnterKeyLabel.customAction(info(EditorInfo.IME_ACTION_DONE, "投稿")))
    }
}
