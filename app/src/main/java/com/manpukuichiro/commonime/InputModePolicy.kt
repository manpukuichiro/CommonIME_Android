package com.manpukuichiro.commonime

import android.text.InputType

/** Decides initial keyboard mode and password classification from EditorInfo.inputType. */
object InputModePolicy {
    fun isPassword(inputType: Int): Boolean {
        val type = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        return (type == InputType.TYPE_CLASS_TEXT && variation in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        )) || (type == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
    }

    /**
     * Browser address/search bars use TYPE_TEXT_VARIATION_URI; preserve the user's saved
     * language mode there so Japanese searches do not unexpectedly reset to English.
     */
    fun initialMode(inputType: Int, savedMode: String): String {
        val type = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        return when {
            type == InputType.TYPE_CLASS_NUMBER ||
                type == InputType.TYPE_CLASS_PHONE ||
                type == InputType.TYPE_CLASS_DATETIME -> "123"
            isPassword(inputType) -> "ABC"
            type == InputType.TYPE_CLASS_TEXT && (
                variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                ) -> "ABC"
            else -> savedMode
        }
    }
}
