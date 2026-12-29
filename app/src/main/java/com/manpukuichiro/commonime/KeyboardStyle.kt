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
    val keyBevel: Int,
    val operationBevel: Int,
    val accentBevel: Int,
    val keyHighlight: Int,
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
        background = 0xFFDFE5DE.toInt(),
        header = 0xFFF2F5F1.toInt(),
        divider = 0xFFCBD5CB.toInt(),
        paper = 0xFFFFFFFF.toInt(),
        operation = 0xFFE3EAE3.toInt(),
        operationActive = 0xFFC5DDCE.toInt(),
        languageSurface = 0xFFD9E6DD.toInt(),
        languageBorder = 0x591F5D47,
        keyBevel = 0xFFB8C2BB.toInt(),
        operationBevel = 0xFFAAB8AE.toInt(),
        accentBevel = 0xFF103A2B.toInt(),
        keyHighlight = 0xD9FFFFFF.toInt(),
        keyShadow = 0x1F12231C,
        border = 0x261A3129,
        pressed = 0xFFCBDFD2.toInt(),
        accent = 0xFF1F5D47.toInt(),
        accentPressed = 0xFF174937.toInt(),
        onAccent = 0xFFFAFDF9.toInt(),
        accentText = 0xFF1C5943.toInt(),
        accentContainer = 0xFFD0E7D9.toInt(),
        ink = 0xFF15251F.toInt(),
        muted = 0xFF56685F.toInt(),
        composingHighlight = 0x422B8062,
        candidateSurface = 0xFFFFFFFF.toInt(),
        candidateBorder = 0x221A3129,
        guideSurface = 0xFFFFFFFF.toInt(),
        guideBorder = 0x2E1A3129,
        searchFieldBg = 0xFFE3EAE1.toInt(),
        popupSurface = 0xFFFFFFFF.toInt(),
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
        background = 0xFF0F1312.toInt(),
        header = 0xFF181E1C.toInt(),
        divider = 0xFF28322E.toInt(),
        paper = 0xFF2B3430.toInt(),
        operation = 0xFF1F2724.toInt(),
        operationActive = 0xFF2E5947.toInt(),
        languageSurface = 0xFF21362D.toInt(),
        languageBorder = 0x805BB893.toInt(),
        keyBevel = 0xFF151C19.toInt(),
        operationBevel = 0xFF101513.toInt(),
        accentBevel = 0xFF153E2F.toInt(),
        keyHighlight = 0x24FFFFFF,
        keyShadow = 0x5A000000,
        border = 0x24FFFFFF,
        pressed = 0xFF3C5046.toInt(),
        accent = 0xFF2B7559.toInt(),
        accentPressed = 0xFF215D46.toInt(),
        onAccent = 0xFFF4FBF7.toInt(),
        accentText = 0xFF7FD9B3.toInt(),
        accentContainer = 0xFF204335.toInt(),
        ink = 0xFFEBF2ED.toInt(),
        muted = 0xFF93A59C.toInt(),
        composingHighlight = 0x5245AD85,
        candidateSurface = 0xFF242D29.toInt(),
        candidateBorder = 0x20FFFFFF,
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
            rounded(fill, 8.5f * density, stroke, strokeWidth),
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

    /** Geometric center Y of the physical top keycap face, accounting for bevel height and key travel. */
    fun keyFaceCenterY(height: Int, density: Float, pressed: Boolean, flat: Boolean = false): Float {
        if (flat) return height / 2f
        val maxLip = minOf(2.8f * density, height * 0.07f)
        val travel = if (pressed) maxLip * 0.72f else 0f
        return height / 2f - maxLip / 2f + travel
    }

    /**
     * Draws a sculpted mechanical keycap echoing the app's 3D keycap icon:
     * solid lower bevel skirt, crisp matte top face, subtle upper rim highlight,
     * harmonized non-circular corner radius for action keys, and physical key travel on press.
     */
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
        borderWidth: Float = 0.85f * density,
        bevelColor: Int = shadowColor,
        highlightColor: Int = 0,
    ) {
        val gapH = 2.4f * density
        val gapV = minOf(2.8f * density, height * 0.055f)
        val maxLip = minOf(2.8f * density, height * 0.07f)
        val travel = if (pressed) maxLip * 0.72f else 0f
        val faceTop = gapV + travel
        val faceBottom = height - gapV - maxLip + travel
        val faceHeight = (faceBottom - faceTop).coerceAtLeast(1f)
        // Corner action keys use a slightly softer sculpted keycap radius rather than a full circle.
        val radius = if (round) {
            minOf(12f * density, faceHeight * 0.30f)
        } else {
            minOf(8.5f * density, faceHeight * 0.24f)
        }

        // 1) Soft ambient floor shadow beneath the keycap base
        if (!pressed && shadowColor != 0) {
            val shadowDrop = 0.9f * density
            rect.set(gapH, gapV + maxLip * 0.55f + shadowDrop, width - gapH, height - gapV + shadowDrop)
            paint.style = Paint.Style.FILL
            paint.color = shadowColor
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        // 2) Solid sculpted lower bevel skirt (remains anchored while top face travels into it)
        if (bevelColor != 0) {
            rect.set(gapH, gapV + maxLip * 0.55f, width - gapH, height - gapV)
            paint.style = Paint.Style.FILL
            paint.color = bevelColor
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        // 3) Matte keycap top face
        rect.set(gapH, faceTop, width - gapH, faceBottom)
        paint.style = Paint.Style.FILL
        paint.color = fillColor
        canvas.drawRoundRect(rect, radius, radius, paint)

        // 4) Delicate upper rim highlight catching light on the unpressed bevel edge
        if (!pressed && highlightColor != 0 && rect.width() > radius * 2.2f) {
            val prevCap = paint.strokeCap
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.0f * density
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = highlightColor
            val y = rect.top + 0.95f * density
            canvas.drawLine(rect.left + radius * 0.8f, y, rect.right - radius * 0.8f, y, paint)
            paint.strokeCap = prevCap
        }

        // 5) Crisp outer contour around the top face
        if (borderColor != 0 && borderWidth > 0f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = borderWidth
            paint.color = borderColor
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
        paint.style = Paint.Style.FILL
    }
}
