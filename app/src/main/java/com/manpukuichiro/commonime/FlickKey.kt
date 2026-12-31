package com.manpukuichiro.commonime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.PopupWindow

/** Center kana at rest; a non-touchable cross guide appears for the active pointer. */
class FlickKey(
    context: Context,
    private val kana: String,
    private val emit: (String) -> Unit,
    private val guideEnabled: Boolean = true,
    private val palette: KeyboardPalette = KeyboardStyle.palette(context),
    private val hapticEnabled: Boolean = true,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var pointer = -1
    private val tracker = FlickTracker()
    private val direction get() = tracker.direction
    private val density = resources.displayMetrics.density
    private var popup: PopupWindow? = null
    private var guide: View? = null
    // Plain taps finish before this, so they never pay for creating the guide window.
    private val showGuideLater = Runnable { if (pointer >= 0) showGuide() }

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "${kana[0]}行：左${kana[1]}、上${kana[2]}、右${kana[3]}、下${kana[4]}"
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        kana.forEachIndexed { index, ch ->
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(0x01000000 + index, ch.toString()))
        }
    }

    override fun performAccessibilityAction(action: Int, args: android.os.Bundle?): Boolean {
        if (action in 0x01000000..0x01000004) {
            emit(kana[action - 0x01000000].toString())
            return true
        }
        return super.performAccessibilityAction(action, args)
    }

    override fun performClick(): Boolean {
        super.performClick()
        emit(kana[direction].toString())
        return true
    }

    private fun showGuide() {
        if (!guideEnabled || windowToken == null || popup != null) return
        val cell = 44 * density
        val pad = 6 * density
        val size = (cell * 3 + pad * 2).toInt()
        guide = object : View(context) {
            private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
            private val bounds = RectF()
            private val positions = arrayOf(1 to 1, 0 to 1, 1 to 0, 2 to 1, 1 to 2)
            override fun onDraw(canvas: Canvas) {
                val inset = 2.5f * density
                val baseRadius = 11f * density
                // Draw inactive petals first, then the active petal on top so its pop overlaps cleanly.
                for (pass in 0..1) {
                    positions.forEachIndexed { index, (x, y) ->
                        val active = index == direction
                        if ((pass == 0) == active) return@forEachIndexed
                        val expand = if (active) 1.5f * density else 0f
                        bounds.set(
                            pad + x * cell + inset - expand,
                            pad + y * cell + inset - expand,
                            pad + (x + 1) * cell - inset + expand,
                            pad + (y + 1) * cell - inset + expand,
                        )
                        // Soft layered drop shadow for crisp floating depth in both light and dark modes.
                        brush.style = Paint.Style.FILL
                        brush.color = if (palette.isDark) 0x4A000000 else 0x22000000
                        bounds.offset(0f, 2.2f * density)
                        canvas.drawRoundRect(bounds, baseRadius, baseRadius, brush)
                        bounds.offset(0f, -1.2f * density)
                        brush.color = if (palette.isDark) 0x33000000 else 0x16000000
                        canvas.drawRoundRect(bounds, baseRadius, baseRadius, brush)
                        bounds.offset(0f, -1.0f * density)

                        brush.color = if (active) palette.accent else palette.guideSurface
                        canvas.drawRoundRect(bounds, baseRadius, baseRadius, brush)
                        if (!active) {
                            brush.style = Paint.Style.STROKE
                            brush.strokeWidth = density
                            brush.color = palette.guideBorder
                            canvas.drawRoundRect(bounds, baseRadius, baseRadius, brush)
                        }
                        brush.style = Paint.Style.FILL
                        brush.color = if (active) palette.onAccent else palette.ink
                        brush.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                        brush.textSize = (if (active) 25.5f else 23.5f) * density
                        brush.textAlign = Paint.Align.CENTER
                        canvas.drawText(
                            kana[index].toString(),
                            bounds.centerX(),
                            bounds.centerY() - (brush.ascent() + brush.descent()) / 2f,
                            brush,
                        )
                    }
                }
            }
        }
        popup = PopupWindow(guide, size, size, false).apply {
            isTouchable = false
            isFocusable = false
            isClippingEnabled = true
            inputMethodMode = PopupWindow.INPUT_METHOD_NOT_NEEDED
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
        val location = IntArray(2)
        getLocationInWindow(location)
        popup?.showAtLocation(
            this,
            Gravity.TOP or Gravity.LEFT,
            location[0] + width / 2 - size / 2,
            location[1] + height / 2 - size / 2,
        )
    }

    /** Scales with the key so that short landscape keys still have room to flick. */
    private fun flickThreshold(): Float {
        val shortSide = minOf(width, height)
        val scaled = if (shortSide > 0) shortSide * 0.26f else 18 * density
        return scaled.coerceIn(14 * density, 20 * density)
    }

    private fun finishFlick(x: Float, y: Float, time: Long) {
        tracker.release(x, y, time)
        performClick()
    }

    private fun endGesture() {
        removeCallbacks(showGuideLater)
        pointer = -1
        tracker.start(0f, 0f, 0L, 0f)
        isPressed = false
        popup?.dismiss()
        popup = null
        guide = null
        invalidate()
    }

    override fun onDetachedFromWindow() {
        endGesture()
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pointer = event.getPointerId(0)
                tracker.start(event.x, event.y, event.eventTime, flickThreshold())
                if (hapticEnabled) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                isPressed = true
                parent.requestDisallowInterceptTouchEvent(true)
                postDelayed(showGuideLater, GUIDE_DELAY_MS)
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(pointer)
                if (index >= 0 && tracker.move(event.getX(index), event.getY(index)) != 0) {
                    removeCallbacks(showGuideLater)
                    showGuide()
                }
                guide?.invalidate()
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                if (pointer == event.getPointerId(event.actionIndex)) finishFlick(event.x, event.y, event.eventTime)
                endGesture()
            }
            // Another finger on this key must not swallow the character being flicked.
            MotionEvent.ACTION_POINTER_UP -> if (event.getPointerId(event.actionIndex) == pointer) {
                finishFlick(event.getX(event.actionIndex), event.getY(event.actionIndex), event.eventTime)
                endGesture()
            }
            MotionEvent.ACTION_CANCEL -> endGesture()
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        KeyboardStyle.drawKeyCap(
            canvas = canvas,
            rect = rect,
            paint = paint,
            width = width,
            height = height,
            density = density,
            round = false,
            pressed = isPressed,
            fillColor = if (isPressed) palette.pressed else palette.paper,
            shadowColor = palette.keyShadow,
            borderColor = palette.border,
            bevelColor = palette.keyBevel,
            highlightColor = palette.keyHighlight,
        )
        val faceCenterY = KeyboardStyle.keyFaceCenterY(height, density, isPressed)
        paint.typeface = Typeface.DEFAULT
        paint.textAlign = Paint.Align.CENTER
        val compact = height / density < 55
        if (kana[0] == '、' && !isPressed) {
            val sideSize = (if (compact) 12.5f else 14f) * density
            val centerSize = (if (compact) 15f else 17f) * density
            val cx = width * 0.5f
            val cy = faceCenterY + height * 0.02f
            val spreadX = minOf(width * 0.27f, 18f * density)
            val spreadY = minOf(height * 0.25f, 16f * density)

            paint.textSize = sideSize
            paint.color = palette.muted
            val sideOffset = (paint.ascent() + paint.descent()) / 2f
            canvas.drawText("？", cx, cy - spreadY - sideOffset, paint)
            canvas.drawText("。", cx - spreadX, cy - sideOffset, paint)
            canvas.drawText("！", cx + spreadX, cy - sideOffset, paint)
            canvas.drawText("…", cx, cy + spreadY - sideOffset, paint)

            paint.textSize = centerSize
            paint.color = palette.ink
            val centerOffset = (paint.ascent() + paint.descent()) / 2f
            canvas.drawText("、", cx, cy - centerOffset, paint)
        } else {
            paint.color = palette.ink
            paint.textSize = (if (kana[0] == '、') {
                if (compact) 26f else 32f
            } else {
                if (compact) 21.6f else 26.1f
            }) * density
            canvas.drawText(
                kana[if (isPressed) direction else 0].toString(),
                width / 2f,
                faceCenterY - (paint.ascent() + paint.descent()) / 2f,
                paint,
            )
            // Subtle tactile homing ridge on the center 'な' key, like a physical keypad.
            if (kana[0] == 'な') {
                val barHalfW = 6f * density
                val barH = 1.6f * density
                val barY = faceCenterY + minOf(height * 0.30f, 19f * density)
                rect.set(width / 2f - barHalfW, barY - barH / 2f, width / 2f + barHalfW, barY + barH / 2f)
                paint.color = (palette.muted and 0x00FFFFFF) or 0x66000000
                canvas.drawRoundRect(rect, barH, barH, paint)
            }
        }
    }

    private companion object {
        const val GUIDE_DELAY_MS = 60L
    }
}
