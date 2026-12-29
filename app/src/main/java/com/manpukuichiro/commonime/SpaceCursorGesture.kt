package com.manpukuichiro.commonime

import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs

/** A horizontal flick moves one character; holding still triggers long-press; a tap keeps space/convert. */
class SpaceCursorGesture(
    private val view: View,
    private val move: (Int) -> Unit,
    private val onLongPress: (() -> Unit)? = null,
) {
    private val slop = ViewConfiguration.get(view.context).scaledTouchSlop
    private val threshold = maxOf(slop.toFloat(), 18f * view.resources.displayMetrics.density)
    private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
    private var pointer = -1
    private var startX = 0f
    private var startY = 0f
    private var longPressed = false
    var active = false
        private set

    private val triggerLongPress = Runnable {
        if (pointer >= 0 && !active) {
            longPressed = true
            pointer = -1
            view.isPressed = false
            view.parent?.requestDisallowInterceptTouchEvent(false)
            view.invalidate()
            onLongPress?.invoke()
        }
    }

    fun cancel() {
        view.removeCallbacks(triggerLongPress)
        pointer = -1; active = false; longPressed = false; view.isPressed = false
        view.parent?.requestDisallowInterceptTouchEvent(false)
        view.invalidate()
    }

    fun onTouch(event: MotionEvent): Boolean {
        if (!view.isEnabled) { cancel(); return false }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancel()
                pointer = event.getPointerId(0)
                startX = event.x; startY = event.y
                view.isPressed = true
                view.parent?.requestDisallowInterceptTouchEvent(true)
                if (onLongPress != null) view.postDelayed(triggerLongPress, longPressTimeout)
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(pointer)
                if (index < 0) return true
                val dx = event.getX(index) - startX
                val dy = event.getY(index) - startY
                if (abs(dx) > slop || abs(dy) > slop) view.removeCallbacks(triggerLongPress)
                active = abs(dx) >= threshold && abs(dx) > abs(dy)
                view.invalidate()
            }
            MotionEvent.ACTION_UP -> {
                if (longPressed) {
                    cancel()
                    return true
                }
                val dx = event.x - startX
                val dy = event.y - startY
                val flick = pointer >= 0 && abs(dx) >= threshold && abs(dx) > abs(dy)
                val tap = pointer >= 0 && abs(dx) <= slop && abs(dy) <= slop && event.x in 0f..view.width.toFloat() &&
                    event.y in 0f..view.height.toFloat()
                cancel()
                if (flick) move(if (dx < 0) -1 else 1)
                else if (tap) view.performClick()
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> cancel()
            MotionEvent.ACTION_POINTER_UP -> if (event.getPointerId(event.actionIndex) == pointer) cancel()
        }
        return true
    }
}
