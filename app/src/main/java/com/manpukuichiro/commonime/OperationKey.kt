package com.manpukuichiro.commonime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** CommonIME operation keys; drawing never changes the touch bounds. */
class OperationKey(
    context: Context,
    symbol: String,
    description: String,
    private val round: Boolean = false,
    private val action: () -> Unit,
    private val character: Boolean = false,
    private val fontSize: Float = 26f,
    private val whiteBackground: Boolean = false,
    private val palette: KeyboardPalette = KeyboardStyle.palette(context),
    private val flat: Boolean = false,
    private val hapticEnabled: Boolean = true,
    private val active: Boolean = false,
) : View(context) {
    /** Replaced in place so that a key held by another finger is not lost. */
    var symbol: String = symbol
        set(value) {
            field = value
            invalidate()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val path = Path()
    private val density = resources.displayMetrics.density
    private var heldPointer = -1
    private var repeated = false
    private var cursorGesture: SpaceCursorGesture? = null

    fun enableCursorSwipe(move: (Int) -> Unit, onLongPress: (() -> Unit)? = null) {
        cursorGesture = SpaceCursorGesture(this, move, onLongPress)
        contentDescription = buildString {
            append(contentDescription)
            append("。左右フリックでカーソル移動")
            if (onLongPress != null) append("、長押しでキーボード切替")
        }
    }

    private val repeatDelete = object : Runnable {
        override fun run() {
            if (heldPointer < 0 || !isPressed || !isEnabled || !isAttachedToWindow) return
            repeated = true
            action()
            postDelayed(this, 65)
        }
    }

    var caption: String? = null
        set(value) {
            field = value
            invalidate()
        }

    init {
        isClickable = true
        isFocusable = true
        contentDescription = description
        setOnClickListener { action() }
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
    }

    private fun stopRepeat() {
        removeCallbacks(repeatDelete)
        heldPointer = -1
    }

    override fun onDetachedFromWindow() {
        stopRepeat()
        cursorGesture?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        if (!hasWindowFocus) {
            stopRepeat()
            cursorGesture?.cancel()
            isPressed = false
        }
        super.onWindowFocusChanged(hasWindowFocus)
    }

    /** A finger drifting off the key while typing still types it; only a long slide cancels. */
    private fun forgivingTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                heldPointer = event.getPointerId(0)
                isPressed = true
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> if (event.getPointerId(event.actionIndex) == heldPointer) {
                val x = event.getX(event.actionIndex)
                val y = event.getY(event.actionIndex)
                heldPointer = -1
                isPressed = false
                if (x >= -width && x <= 2f * width && y >= -height && y <= 2f * height) performClick()
            }
            MotionEvent.ACTION_CANCEL -> {
                heldPointer = -1
                isPressed = false
            }
        }
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && isEnabled && hapticEnabled) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        cursorGesture?.let { return it.onTouch(event) }
        if (!isEnabled || isLongClickable) return super.onTouchEvent(event)
        if (symbol != "delete") return forgivingTouch(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                stopRepeat()
                repeated = false
                heldPointer = event.getPointerId(0)
                val handled = super.onTouchEvent(event)
                postDelayed(repeatDelete, 400)
                return handled
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(heldPointer)
                if (index < 0 || event.getX(index) !in 0f..width.toFloat() || event.getY(index) !in 0f..height.toFloat()) {
                    stopRepeat()
                }
            }
            MotionEvent.ACTION_UP -> {
                stopRepeat()
                if (repeated) {
                    // A held key has already deleted; release must not add another deletion.
                    val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
                    super.onTouchEvent(cancel)
                    cancel.recycle()
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL -> stopRepeat()
            MotionEvent.ACTION_POINTER_UP -> if (event.getPointerId(event.actionIndex) == heldPointer) {
                stopRepeat()
                val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
                super.onTouchEvent(cancel)
                cancel.recycle()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        val accent = symbol == "enter"
        val language = symbol == "あa" || symbol == "ぁA"
        val shiftActive = active || symbol == "shift_on" || symbol == "shift_lock"

        if (flat) {
            if (isPressed) {
                val pad = 3.5f * density
                rect.set(pad, pad, width - pad, height - pad)
                paint.style = Paint.Style.FILL
                paint.color = palette.pressed
                val r = minOf(10f * density, rect.height() / 2f)
                canvas.drawRoundRect(rect, r, r, paint)
            }
        } else {
            val isPaperFace = character || whiteBackground || symbol == "゛゜"
            val fill = when {
                accent && isPressed -> palette.accentPressed
                accent -> palette.accent
                isPressed -> palette.pressed
                shiftActive -> palette.operationActive
                language -> palette.languageSurface
                isPaperFace -> palette.paper
                else -> palette.operation
            }
            val bevel = when {
                accent -> palette.accentBevel
                isPaperFace -> palette.keyBevel
                else -> palette.operationBevel
            }
            val highlight = if (accent) 0x33FFFFFF else palette.keyHighlight
            val border = when {
                accent -> 0
                language -> palette.languageBorder
                shiftActive -> palette.languageBorder
                else -> palette.border
            }
            val borderWidth = if (language || shiftActive) 1.25f * density else 0.85f * density
            KeyboardStyle.drawKeyCap(
                canvas = canvas,
                rect = rect,
                paint = paint,
                width = width,
                height = height,
                density = density,
                round = round,
                pressed = isPressed,
                fillColor = fill,
                shadowColor = palette.keyShadow,
                borderColor = border,
                borderWidth = borderWidth,
                bevelColor = bevel,
                highlightColor = highlight,
            )
        }

        paint.style = Paint.Style.FILL
        paint.typeface = Typeface.DEFAULT
        val foreground = when {
            !isEnabled -> (palette.muted and 0x00FFFFFF) or (if (palette.isDark) 0x60000000 else 0x58000000)
            accent -> palette.onAccent
            shiftActive -> palette.accentText
            cursorGesture?.active == true -> palette.accentText
            else -> palette.ink
        }
        paint.color = foreground
        val cx = width / 2f
        val cy = KeyboardStyle.keyFaceCenterY(height, density, isPressed, flat)
        val unit = minOf(width / density, height / density, 68f) * density / 2.8f
        val label = if (cursorGesture?.active == true) "↔" else caption

        if ((symbol == "あa" || symbol == "ぁA") && label == null) {
            paint.textAlign = Paint.Align.LEFT
            if (symbol == "ぁA") {
                paint.textSize = 27f * density
                paint.typeface = Typeface.DEFAULT_BOLD
                val baseline = cy - (paint.ascent() + paint.descent()) / 2f
                val latinWidth = paint.measureText("A")
                paint.typeface = Typeface.DEFAULT
                paint.textSize = 19f * density
                val kanaWidth = paint.measureText("ぁ")
                val left = cx - (kanaWidth + latinWidth) / 2f
                paint.color = palette.muted
                canvas.drawText("ぁ", left, baseline, paint)
                paint.color = palette.ink
                paint.typeface = Typeface.DEFAULT_BOLD
                paint.textSize = 27f * density
                canvas.drawText("A", left + kanaWidth, baseline, paint)
            } else {
                paint.textSize = 24f * density
                paint.typeface = Typeface.DEFAULT_BOLD
                val baseline = cy - (paint.ascent() + paint.descent()) / 2f
                val kanaWidth = paint.measureText("あ")
                paint.typeface = Typeface.DEFAULT
                paint.textSize = 20f * density
                val latinWidth = paint.measureText("a")
                val left = cx - (kanaWidth + latinWidth) / 2f
                paint.color = palette.ink
                paint.typeface = Typeface.DEFAULT_BOLD
                paint.textSize = 24f * density
                canvas.drawText("あ", left, baseline, paint)
                paint.color = palette.muted
                paint.typeface = Typeface.DEFAULT
                paint.textSize = 20f * density
                canvas.drawText("a", left + kanaWidth, baseline, paint)
            }
            return
        }

        if (symbol == "numpad") {
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 12f * density
            paint.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText("1 2", cx, cy - 2f * density, paint)
            canvas.drawText("3 4", cx, cy + 12f * density, paint)
            return
        }

        if (character || label != null || symbol in listOf("?123", "=\\<", "゛゜", "、", ",", ".")) {
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = when (symbol) {
                "?123", "=\\<" -> 14.5f
                "゛゜", "、" -> 24f
                else -> 28f
            } * density
            if (label != null) {
                // App-defined enter labels can be long; shrink to fit inside the key.
                paint.typeface = if (accent) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                paint.textSize = (if (accent) 16.5f else 17f) * density
                val room = width - 12f * density
                val measured = paint.measureText(label)
                if (measured > room && room > 0) paint.textSize = maxOf(10f * density, paint.textSize * room / measured)
            } else if (character) {
                paint.textSize = fontSize * density
                if (flat) {
                    paint.typeface = Typeface.DEFAULT_BOLD
                    paint.color = palette.accentText
                } else if (fontSize <= 15f) {
                    paint.color = palette.muted
                }
            } else if (symbol == "?123" || symbol == "=\\<") {
                paint.typeface = Typeface.DEFAULT_BOLD
            }
            val y = if (symbol == "゛゜" && label == null) cy - 5.5f * density else cy
            canvas.drawText(label ?: symbol, cx, y - (paint.ascent() + paint.descent()) / 2f, paint)
            if (symbol == "゛゜" && label == null) {
                paint.color = palette.muted
                paint.textSize = 9.5f * density
                canvas.drawText("大 ⇔ 小", cx, cy + 15f * density, paint)
            } else if (character && !flat && label == null && symbol in listOf("f", "j", "F", "J")) {
                val barHalfW = minOf(5f * density, width * 0.16f)
                val barH = 1.5f * density
                val barY = cy + minOf(height * 0.30f, 16f * density)
                rect.set(cx - barHalfW, barY - barH / 2f, cx + barHalfW, barY + barH / 2f)
                paint.color = (palette.muted and 0x00FFFFFF) or 0x66000000
                canvas.drawRoundRect(rect, barH, barH, paint)
            }
            return
        }

        canvas.save()
        canvas.translate(cx, cy)
        paint.strokeWidth = 2.1f * density
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        when (symbol) {
            "shift", "shift_on", "shift_lock" -> {
                paint.style = if (symbol == "shift") Paint.Style.STROKE else Paint.Style.FILL
                if (symbol == "shift_lock") {
                    rect.set(-unit * 0.42f, unit * 0.76f, unit * 0.42f, unit * 0.94f)
                    canvas.drawRoundRect(rect, unit * 0.09f, unit * 0.09f, paint)
                }
                path.reset()
                path.moveTo(0f, -unit * 0.65f)
                path.lineTo(unit * 0.64f, 0f)
                path.lineTo(unit * 0.27f, 0f)
                path.lineTo(unit * 0.27f, unit * 0.58f)
                path.lineTo(-unit * 0.27f, unit * 0.58f)
                path.lineTo(-unit * 0.27f, 0f)
                path.lineTo(-unit * 0.64f, 0f)
                path.close()
                canvas.drawPath(path, paint)
            }
            "left", "right" -> {
                paint.style = Paint.Style.STROKE
                val direction = if (symbol == "left") -1f else 1f
                path.reset()
                path.moveTo(-direction * unit * 0.16f, -unit * 0.36f)
                path.lineTo(direction * unit * 0.22f, 0f)
                path.lineTo(-direction * unit * 0.16f, unit * 0.36f)
                canvas.drawPath(path, paint)
            }
            "expand_down", "expand_up" -> {
                paint.style = Paint.Style.STROKE
                val dir = if (symbol == "expand_down") 1f else -1f
                path.reset()
                path.moveTo(-unit * 0.36f, -dir * unit * 0.16f)
                path.lineTo(0f, dir * unit * 0.22f)
                path.lineTo(unit * 0.36f, -dir * unit * 0.16f)
                canvas.drawPath(path, paint)
            }
            "delete" -> {
                paint.style = Paint.Style.STROKE
                path.reset()
                path.moveTo(-unit * 0.64f, 0f)
                path.lineTo(-unit * 0.24f, -unit * 0.46f)
                path.lineTo(unit * 0.58f, -unit * 0.46f)
                path.lineTo(unit * 0.58f, unit * 0.46f)
                path.lineTo(-unit * 0.24f, unit * 0.46f)
                path.close()
                canvas.drawPath(path, paint)
                canvas.drawLine(-unit * 0.04f, -unit * 0.18f, unit * 0.32f, unit * 0.18f, paint)
                canvas.drawLine(-unit * 0.04f, unit * 0.18f, unit * 0.32f, -unit * 0.18f, paint)
            }
            "undo" -> {
                paint.style = Paint.Style.STROKE
                path.reset()
                path.moveTo(-unit * 0.42f, -unit * 0.14f)
                path.lineTo(unit * 0.14f, -unit * 0.14f)
                path.cubicTo(unit * 0.78f, -unit * 0.14f, unit * 0.78f, unit * 0.54f, unit * 0.12f, unit * 0.54f)
                path.lineTo(-unit * 0.14f, unit * 0.54f)
                canvas.drawPath(path, paint)
                canvas.drawLine(-unit * 0.42f, -unit * 0.14f, -unit * 0.14f, -unit * 0.42f, paint)
                canvas.drawLine(-unit * 0.42f, -unit * 0.14f, -unit * 0.14f, unit * 0.14f, paint)
            }
            "space" -> {
                paint.style = Paint.Style.STROKE
                path.reset()
                path.moveTo(-unit * 0.42f, -unit * 0.02f)
                path.lineTo(-unit * 0.42f, unit * 0.22f)
                path.lineTo(unit * 0.42f, unit * 0.22f)
                path.lineTo(unit * 0.42f, -unit * 0.02f)
                canvas.drawPath(path, paint)
            }
            "enter" -> {
                paint.style = Paint.Style.STROKE
                path.reset()
                path.moveTo(unit * 0.5f, -unit * 0.28f)
                path.lineTo(unit * 0.5f, unit * 0.12f)
                path.lineTo(-unit * 0.48f, unit * 0.12f)
                canvas.drawPath(path, paint)
                canvas.drawLine(-unit * 0.48f, unit * 0.12f, -unit * 0.16f, -unit * 0.2f, paint)
                canvas.drawLine(-unit * 0.48f, unit * 0.12f, -unit * 0.16f, unit * 0.44f, paint)
            }
            "emoji" -> {
                paint.style = Paint.Style.STROKE
                val r = unit * 0.58f
                canvas.drawCircle(0f, 0f, r, paint)
                rect.set(-unit * 0.32f, -unit * 0.18f, unit * 0.32f, unit * 0.34f)
                canvas.drawArc(rect, 15f, 150f, false, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(-unit * 0.2f, -unit * 0.16f, 1.6f * density, paint)
                canvas.drawCircle(unit * 0.2f, -unit * 0.16f, 1.6f * density, paint)
            }
            "settings" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.85f * density
                val outerR = unit * 0.62f
                val innerR = unit * 0.44f
                val holeR = unit * 0.21f
                path.reset()
                for (i in 0 until 6) {
                    val base = i * (PI / 3.0) - PI / 2.0
                    val a0 = base - 0.27
                    val a1 = base - 0.16
                    val a2 = base + 0.16
                    val a3 = base + 0.27
                    val x0 = (cos(a0) * innerR).toFloat()
                    val y0 = (sin(a0) * innerR).toFloat()
                    if (i == 0) path.moveTo(x0, y0) else path.lineTo(x0, y0)
                    path.lineTo((cos(a1) * outerR).toFloat(), (sin(a1) * outerR).toFloat())
                    path.lineTo((cos(a2) * outerR).toFloat(), (sin(a2) * outerR).toFloat())
                    path.lineTo((cos(a3) * innerR).toFloat(), (sin(a3) * innerR).toFloat())
                }
                path.close()
                canvas.drawPath(path, paint)
                canvas.drawCircle(0f, 0f, holeR, paint)
            }
            "back" -> {
                paint.style = Paint.Style.STROKE
                canvas.drawLine(-unit * 0.44f, 0f, unit * 0.46f, 0f, paint)
                canvas.drawLine(-unit * 0.44f, 0f, -unit * 0.06f, -unit * 0.38f, paint)
                canvas.drawLine(-unit * 0.44f, 0f, -unit * 0.06f, unit * 0.38f, paint)
            }
            "clear" -> {
                paint.style = Paint.Style.STROKE
                val d = unit * 0.34f
                canvas.drawLine(-d, -d, d, d, paint)
                canvas.drawLine(-d, d, d, -d, paint)
            }
            "shorten", "lengthen" -> {
                paint.style = Paint.Style.STROKE
                val dir = if (symbol == "shorten") -1f else 1f
                val barX = -dir * unit * 0.34f
                canvas.drawLine(barX, -unit * 0.34f, barX, unit * 0.34f, paint)
                path.reset()
                path.moveTo(dir * unit * 0.04f, -unit * 0.28f)
                path.lineTo(dir * unit * 0.36f, 0f)
                path.lineTo(dir * unit * 0.04f, unit * 0.28f)
                canvas.drawPath(path, paint)
            }
            "one_hand_left", "one_hand_right" -> {
                paint.style = Paint.Style.STROKE
                val dir = if (symbol == "one_hand_left") -1f else 1f
                val barX = dir * unit * 0.44f
                canvas.drawLine(barX, -unit * 0.36f, barX, unit * 0.36f, paint)
                canvas.drawLine(-dir * unit * 0.42f, 0f, dir * unit * 0.20f, 0f, paint)
                path.reset()
                path.moveTo(-dir * unit * 0.06f, -unit * 0.28f)
                path.lineTo(dir * unit * 0.22f, 0f)
                path.lineTo(-dir * unit * 0.06f, unit * 0.28f)
                canvas.drawPath(path, paint)
            }
            "one_hand_expand" -> {
                paint.style = Paint.Style.STROKE
                canvas.drawLine(-unit * 0.46f, 0f, unit * 0.46f, 0f, paint)
                path.reset()
                path.moveTo(-unit * 0.20f, -unit * 0.26f)
                path.lineTo(-unit * 0.46f, 0f)
                path.lineTo(-unit * 0.20f, unit * 0.26f)
                canvas.drawPath(path, paint)
                path.reset()
                path.moveTo(unit * 0.20f, -unit * 0.26f)
                path.lineTo(unit * 0.46f, 0f)
                path.lineTo(unit * 0.20f, unit * 0.26f)
                canvas.drawPath(path, paint)
            }
        }
        canvas.restore()
    }
}
