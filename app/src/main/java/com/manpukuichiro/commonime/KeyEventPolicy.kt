package com.manpukuichiro.commonime

import android.text.InputType

/**
 * When the keyboard sends a real key event instead of editing text through the
 * InputConnection. Gboard does so, and apps that join lines on Backspace (memo
 * apps with one element per line) only learn about the key from the event.
 */
object KeyEventPolicy {
    /**
     * Backspace without a reading or selection: a key event where there is no
     * character to delete (line start, empty field), after a line break, where the
     * app does not expose its text, and in TYPE_NULL fields. Elsewhere the text
     * is deleted directly, a whole emoji or surrogate pair at a time.
     */
    fun backspaceAsKey(before: CharSequence?, inputType: Int): Boolean =
        inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_NULL ||
            before.isNullOrEmpty() || before.last() == '\n'
}
