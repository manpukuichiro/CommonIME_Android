package com.manpukuichiro.commonime

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(value: String?): ThemeMode = entries.firstOrNull { it.key == value } ?: SYSTEM
    }
}

/** Tonal palette for CommonIME's ink-and-paper identity in light and dark modes. */
data class KeyboardPalette(
    val isDark: Boolean,
    val background: Int,
    val header: Int,
    val divider: Int,
    val paper: Int,
    val operation: Int,
    val operationActive: Int,
    val languageSurface: Int,
    val languageBorder: Int,
    val keyShadow: Int,
    val border: Int,
    val pressed: Int,
    val accent: Int,
    val accentPressed: Int,
    val onAccent: Int,
    val accentText: Int,
    val accentContainer: Int,
    val ink: Int,
    val muted: Int,
    val composingHighlight: Int,
    val candidateSurface: Int,
    val candidateBorder: Int,
    val guideSurface: Int,
    val guideBorder: Int,
    val searchFieldBg: Int,
    val popupSurface: Int,
    // Settings screen surfaces
    val pageBg: Int,
    val cardBg: Int,
    val cardBorder: Int,
    val tonalCardBg: Int,
    val tonalWarningBg: Int,
    val tonalWarningInk: Int,
    val segmentTrackBg: Int,
    val inputBg: Int,
    val switchTrackOff: Int,
    val switchThumbOff: Int,
)

/** CommonIME's refined ink-and-paper palette, shared across keyboard, emoji picker, and settings. */
object KeyboardStyle {
    const val PREF_THEME_MODE = "theme_mode"

    val Light = KeyboardPalette(
        isDark = false,
        background = 0xFFE7ECE4.toInt(),
        header = 0xFFF2F5F0.toInt(),
        divider = 0xFFD2DCD0.toInt(),
        paper = 0xFFFFFDF8.toInt(),
        operation = 0xFFD5E1D7.toInt(),
        operationActive = 0xFFB8D6C3.toInt(),
        languageSurface = 0xFFCEE0D3.toInt(),
        languageBorder = 0x591F5D47,
        keyShadow = 0x261A3129,
        border = 0x1C1E392F,
        pressed = 0xFFBCD6C6.toInt(),
        accent = 0xFF1F5D47.toInt(),
        accentPressed = 0xFF164736.toInt(),
        onAccent = 0xFFFAFDF9.toInt(),
        accentText = 0xFF1C5943.toInt(),
        accentContainer = 0xFFD0E7D9.toInt(),
        ink = 0xFF1A3129.toInt(),
        muted = 0xFF5A6E64.toInt(),
        composingHighlight = 0x422B8062,
        candidateSurface = 0xFFFFFDF8.toInt(),
        candidateBorder = 0x1A1E392F,
        guideSurface = 0xFFFFFDF8.toInt(),
        guideBorder = 0x291A3129,
        searchFieldBg = 0xFFE3EAE1.toInt(),
        popupSurface = 0xFFFFFDF8.toInt(),
        pageBg = 0xFFF1F5EF.toInt(),
        cardBg = 0xFFFFFDF9.toInt(),
        cardBorder = 0x171E392F,
        tonalCardBg = 0xFFDFECE3.toInt(),
        tonalWarningBg = 0xFFF5EFE2.toInt(),
        tonalWarningInk = 0xFF6B4C1D.toInt(),
        segmentTrackBg = 0xFFE3EAE0.toInt(),
        inputBg = 0xFFF6F8F4.toInt(),
        switchTrackOff = 0xFFC5D0C7.toInt(),
        switchThumbOff = 0xFFFFFDF9.toInt(),
    )

    val Dark = KeyboardPalette(
        isDark = true,
        background = 0xFF131816.toInt(),
        header = 0xFF1A211E.toInt(),
        divider = 0xFF2B3530.toInt(),
        paper = 0xFF2B3430.toInt(),
        operation = 0xFF202824.toInt(),
        operationActive = 0xFF2E5947.toInt(),
        languageSurface = 0xFF21372E.toInt(),
        languageBorder = 0x805BB893.toInt(),
        keyShadow = 0x66000000,
        border = 0x1EFFFFFF,
        pressed = 0xFF3E5449.toInt(),
        accent = 0xFF2B7559.toInt(),
        accentPressed = 0xFF215D46.toInt(),
        onAccent = 0xFFF4FBF7.toInt(),
        accentText = 0xFF7FD9B3.toInt(),
        accentContainer = 0xFF204335.toInt(),
        ink = 0xFFE8EFEA.toInt(),
        muted = 0xFF93A59C.toInt(),
        composingHighlight = 0x5245AD85,
        candidateSurface = 0xFF242D29.toInt(),
        candidateBorder = 0x1AFFFFFF,
        guideSurface = 0xFF2E3934.toInt(),
        guideBorder = 0x2EFFFFFF,
        searchFieldBg = 0xFF252F2A.toInt(),
        popupSurface = 0xFF232C28.toInt(),
        pageBg = 0xFF0F1412.toInt(),
        cardBg = 0xFF18201D.toInt(),
        cardBorder = 0x17FFFFFF,
        tonalCardBg = 0xFF1C3028.toInt(),
        tonalWarningBg = 0xFF2C251B.toInt(),
        tonalWarningInk = 0xFFE8C891.toInt(),
        segmentTrackBg = 0xFF222B27.toInt(),
        inputBg = 0xFF121815.toInt(),
        switchTrackOff = 0xFF38453F.toInt(),
        switchThumbOff = 0xFFA7B8AF.toInt(),
    )

    fun themeMode(context: Context): ThemeMode =
        ThemeMode.fromKey(context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString(PREF_THEME_MODE, ThemeMode.SYSTEM.key))

    fun setThemeMode(context: Context, mode: ThemeMode) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString(PREF_THEME_MODE, mode.key).apply()
    }

    fun isDark(context: Context): Boolean = when (themeMode(context)) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    fun palette(context: Context): KeyboardPalette = if (isDark(context)) Dark else Light

    fun rounded(fillColor: Int, radiusPx: Float, strokeColor: Int = 0, strokeWidthPx: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = radiusPx
            if (strokeColor != 0 && strokeWidthPx > 0) setStroke(strokeWidthPx, strokeColor)
        }

    fun rippleRounded(
        fillColor: Int,
        rippleColor: Int,
        radiusPx: Float,
        strokeColor: Int = 0,
        strokeWidthPx: Int = 0,
    ): Drawable = RippleDrawable(
        ColorStateList.valueOf(rippleColor),
        rounded(fillColor, radiusPx, strokeColor, strokeWidthPx),
        null,
    )

    fun candidateChip(density: Float, palette: KeyboardPalette, selected: Boolean): Drawable {
        val fill = if (selected) palette.accentContainer else palette.candidateSurface
        val stroke = if (selected) palette.accentText else palette.candidateBorder
        val strokeWidth = if (selected) maxOf(1, (1.25f * density).toInt()) else maxOf(1, (0.75f * density).toInt())
        val content = RippleDrawable(
            ColorStateList.valueOf(palette.pressed),
            rounded(fill, 10f * density, stroke, strokeWidth),
            null,
        )
        val insetH = (2.5f * density).toInt()
        val insetV = (3.5f * density).toInt()
        return InsetDrawable(content, insetH, insetV, insetH, insetV)
    }

    fun headerAction(density: Float, palette: KeyboardPalette): Drawable {
        val mask = rounded(0xFFFFFFFF.toInt(), 10f * density)
        val ripple = RippleDrawable(ColorStateList.valueOf(palette.pressed), null, mask)
        val inset = (3f * density).toInt()
        return InsetDrawable(ripple, inset, inset, inset, inset)
    }

    /** Draws a tactile keycap with soft rounded corners, subtle bottom lip, and press depression. */
    fun drawKeyCap(
        canvas: Canvas,
        rect: RectF,
        paint: Paint,
        width: Int,
        height: Int,
        density: Float,
        round: Boolean,
        pressed: Boolean,
        fillColor: Int,
        shadowColor: Int,
        borderColor: Int,
        borderWidth: Float = 0.75f * density,
    ) {
        val gapH = 2.5f * density
        val gapV = minOf(3f * density, height * 0.06f)
        val pressOffset = if (pressed) 0.5f * density else 0f
        rect.set(gapH, gapV + pressOffset, width - gapH, height - gapV + pressOffset)
        val radius = if (round) minOf(rect.width(), rect.height()) / 2f else minOf(9f * density, rect.height() * 0.28f)

        if (!pressed && shadowColor != 0) {
            val lip = 1.15f * density
            rect.offset(0f, lip)
            paint.style = Paint.Style.FILL
            paint.color = shadowColor
            canvas.drawRoundRect(rect, radius, radius, paint)
            rect.offset(0f, -lip)
        }

        paint.style = Paint.Style.FILL
        paint.color = fillColor
        canvas.drawRoundRect(rect, radius, radius, paint)

        if (borderColor != 0 && borderWidth > 0f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = borderWidth
            paint.color = borderColor
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
        paint.style = Paint.Style.FILL
    }
}
