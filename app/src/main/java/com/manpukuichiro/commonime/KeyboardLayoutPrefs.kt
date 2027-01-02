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

enum class FlickSensitivity(
    val prefValue: String,
    val label: String,
    @get:StringRes val labelRes: Int,
    /** Multiplier on the base flick distance threshold (lower = more sensitive). */
    val thresholdScale: Float,
) {
    LOWEST("lowest", "低い", R.string.flick_sensitivity_lowest, 1.45f),
    LOW("low", "やや低", R.string.flick_sensitivity_low, 1.20f),
    NORMAL("normal", "標準", R.string.flick_sensitivity_normal, 1.00f),
    HIGH("high", "やや高", R.string.flick_sensitivity_high, 0.80f),
    HIGHEST("highest", "高い", R.string.flick_sensitivity_highest, 0.62f);

    fun thresholdPx(keyWidthPx: Int, keyHeightPx: Int, density: Float): Float {
        val shortSide = minOf(keyWidthPx, keyHeightPx)
        val base = (if (shortSide > 0) shortSide * 0.26f else 18f * density)
            .coerceIn(14f * density, 20f * density)
        return (base * thresholdScale).coerceIn(8f * density, 32f * density)
    }

    companion object {
        const val PREF_KEY = "flick_sensitivity"
        fun fromPref(value: String?): FlickSensitivity = entries.firstOrNull { it.prefValue == value } ?: NORMAL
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

    fun flickSensitivity(prefs: SharedPreferences): FlickSensitivity =
        FlickSensitivity.fromPref(prefs.getString(FlickSensitivity.PREF_KEY, FlickSensitivity.NORMAL.prefValue))

    fun scaledDp(baseDp: Int, height: KeyboardHeight, landscape: Boolean): Int {
        val scale = if (landscape) height.landscapeScale else height.portraitScale
        return (baseDp * scale).roundToInt()
    }

    fun scaledFloat(baseDp: Float, height: KeyboardHeight, landscape: Boolean): Float {
        val scale = if (landscape) height.landscapeScale else height.portraitScale
        return baseDp * scale
    }
}
