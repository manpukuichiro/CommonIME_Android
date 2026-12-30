package com.manpukuichiro.commonime

import kotlin.math.roundToInt

/**
 * Pure screen-geometry policy for normal phones, foldables (folded / unfolded),
 * multi-window split-screen, and tablets using standard Android dp size classes.
 */
data class KeyboardGeometry(
    val compactVertical: Boolean,
    val wideScreen: Boolean,
    val effectiveOneHanded: OneHandedMode,
    /** Target keyboard column width in dp, or null to fill available width. */
    val columnWidthDp: Int?,
)

object KeyboardScreenLayout {
    const val WIDE_SCREEN_WIDTH_DP = 600
    const val COMPACT_HEIGHT_THRESHOLD_DP = 520
    const val MAX_FLICK_WIDTH_DP = 520
    const val MAX_QWERTY_WIDTH_DP = 760
    const val MAX_ONE_HANDED_WIDTH_DP = 420
    const val MAX_SETTINGS_WIDTH_DP = 640

    fun isCompactHeight(screenHeightDp: Int, landscapeOrientation: Boolean): Boolean =
        if (screenHeightDp > 0) screenHeightDp < COMPACT_HEIGHT_THRESHOLD_DP else landscapeOrientation

    fun compute(
        screenWidthDp: Int,
        screenHeightDp: Int,
        landscapeOrientation: Boolean,
        oneHandedPref: OneHandedMode,
        compactHardwareBar: Boolean,
        isWideKeyLayout: Boolean,
    ): KeyboardGeometry {
        val compactVertical = isCompactHeight(screenHeightDp, landscapeOrientation)
        val wideScreen = screenWidthDp >= WIDE_SCREEN_WIDTH_DP
        val effectiveOneHanded = if (compactVertical || compactHardwareBar) {
            OneHandedMode.OFF
        } else {
            oneHandedPref
        }
        val columnWidthDp: Int? = when {
            compactHardwareBar -> null
            effectiveOneHanded != OneHandedMode.OFF -> {
                if (wideScreen) {
                    val scaled = (screenWidthDp * KeyboardLayoutPrefs.ONE_HANDED_WIDTH_RATIO).roundToInt()
                    minOf(scaled, MAX_ONE_HANDED_WIDTH_DP)
                } else {
                    null
                }
            }
            wideScreen -> {
                val cap = if (isWideKeyLayout) MAX_QWERTY_WIDTH_DP else MAX_FLICK_WIDTH_DP
                if (screenWidthDp > cap) cap else null
            }
            else -> null
        }
        return KeyboardGeometry(
            compactVertical = compactVertical,
            wideScreen = wideScreen,
            effectiveOneHanded = effectiveOneHanded,
            columnWidthDp = columnWidthDp,
        )
    }

    /** Horizontal side padding in dp to keep settings centered and readable on foldables/tablets. */
    fun settingsSideInsetDp(screenWidthDp: Int, baseHorizontalDp: Int): Int {
        if (screenWidthDp <= MAX_SETTINGS_WIDTH_DP + baseHorizontalDp * 2) return baseHorizontalDp
        return (screenWidthDp - MAX_SETTINGS_WIDTH_DP) / 2
    }
}
