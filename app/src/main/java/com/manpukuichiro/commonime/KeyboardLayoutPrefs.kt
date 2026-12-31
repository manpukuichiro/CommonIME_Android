package com.manpukuichiro.commonime

import android.content.SharedPreferences
import androidx.annotation.StringRes
import kotlin.math.roundToInt

enum class KeyboardHeight(
    val prefValue: String,
    val label: String,
    @get:StringRes val labelRes: Int,
    val portraitScale: Float,
    val landscapeScale: Float,
) {
    COMPACT("compact", "小", R.string.keyboard_height_compact, 0.86f, 0.92f),
    NORMAL("normal", "標準", R.string.keyboard_height_normal, 1.0f, 1.0f),
    TALL("tall", "大", R.string.keyboard_height_tall, 1.14f, 1.06f);

    companion object {
        fun fromPref(value: String?): KeyboardHeight = entries.firstOrNull { it.prefValue == value } ?: NORMAL
    }
}

enum class OneHandedMode(
    val prefValue: String,
    val label: String,
    @get:StringRes val labelRes: Int,
) {
    OFF("off", "オフ", R.string.one_handed_off),
    LEFT("left", "左寄せ", R.string.one_handed_left),
    RIGHT("right", "右寄せ", R.string.one_handed_right);

    companion object {
        fun fromPref(value: String?): OneHandedMode = entries.firstOrNull { it.prefValue == value } ?: OFF
    }
}

object KeyboardLayoutPrefs {
    const val PREF_HEIGHT = "keyboard_height"
    const val PREF_ONE_HANDED = "one_handed_mode"
    const val PREF_HAPTIC = "haptic_feedback"
    const val PREF_QWERTY_NUMBER_ROW = "qwerty_number_row"
    const val PREF_IDLE_BRAND_BAR = "idle_brand_bar"
    const val PREF_LEARNING_RESET_EPOCH = "learning_reset_epoch"
    const val ONE_HANDED_WIDTH_RATIO = 0.84f

    fun height(prefs: SharedPreferences): KeyboardHeight =
        KeyboardHeight.fromPref(prefs.getString(PREF_HEIGHT, KeyboardHeight.NORMAL.prefValue))

    fun oneHanded(prefs: SharedPreferences): OneHandedMode =
        OneHandedMode.fromPref(prefs.getString(PREF_ONE_HANDED, OneHandedMode.OFF.prefValue))

    fun hapticEnabled(prefs: SharedPreferences): Boolean = prefs.getBoolean(PREF_HAPTIC, true)

    fun qwertyNumberRow(prefs: SharedPreferences): Boolean = prefs.getBoolean(PREF_QWERTY_NUMBER_ROW, true)

    fun idleBrandBarEnabled(prefs: SharedPreferences): Boolean = prefs.getBoolean(PREF_IDLE_BRAND_BAR, true)

    fun scaledDp(baseDp: Int, height: KeyboardHeight, landscape: Boolean): Int {
        val scale = if (landscape) height.landscapeScale else height.portraitScale
        return (baseDp * scale).roundToInt()
    }

    fun scaledFloat(baseDp: Float, height: KeyboardHeight, landscape: Boolean): Float {
        val scale = if (landscape) height.landscapeScale else height.portraitScale
        return baseDp * scale
    }
}
