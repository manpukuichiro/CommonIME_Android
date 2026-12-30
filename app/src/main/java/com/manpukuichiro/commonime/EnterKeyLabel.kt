package com.manpukuichiro.commonime

import android.content.Context
import android.view.inputmethod.EditorInfo

/** What the enter key does in the current field, shown on the key instead of the return arrow. */
object EnterKeyLabel {
    /** null keeps the return-arrow icon (newline or no specific action). */
    fun of(info: EditorInfo?, composing: Boolean, context: Context? = null): String? {
        if (composing) return "確定"
        info ?: return null
        if (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return null
        if (info.actionId != 0) info.actionLabel?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_GO -> context?.getString(R.string.enter_action_go) ?: "移動"
            EditorInfo.IME_ACTION_SEARCH -> context?.getString(R.string.enter_action_search) ?: "検索"
            EditorInfo.IME_ACTION_SEND -> context?.getString(R.string.enter_action_send) ?: "送信"
            EditorInfo.IME_ACTION_NEXT -> context?.getString(R.string.enter_action_next) ?: "次へ"
            EditorInfo.IME_ACTION_PREVIOUS -> context?.getString(R.string.enter_action_previous) ?: "前へ"
            EditorInfo.IME_ACTION_DONE -> context?.getString(R.string.enter_action_done) ?: "完了"
            else -> null
        }
    }
    /** The app-defined action for a custom label, if any; otherwise the default editor action applies. */
    fun customAction(info: EditorInfo?): Int? = info?.takeIf {
        it.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION == 0 && it.actionId != 0 && !it.actionLabel.isNullOrBlank()
    }?.actionId
}
