package com.manpukuichiro.commonime

import android.content.Intent
import android.os.SystemClock
import android.view.MotionEvent
import android.widget.LinearLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class SpaceCursorGestureTest {
    @Test fun immediateFlickTapVerticalAndCancelStayDistinct() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val taps = AtomicInteger()
        val movement = AtomicInteger()
        lateinit var key: OperationKey
        lateinit var parent: LinearLayout
        val step = 18f * activity.resources.displayMetrics.density
        fun touch(action: Int, x: Float = 150f, y: Float = 60f) = instrumentation.runOnMainSync {
            MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), action, x, y, 0).also {
                key.dispatchTouchEvent(it); it.recycle()
            }
        }
        try {
            instrumentation.runOnMainSync {
                key = OperationKey(activity, "English", "スペース", false, { taps.incrementAndGet() })
                key.enableCursorSwipe(move = { movement.addAndGet(it) })
                parent = LinearLayout(activity).apply { addView(key, LinearLayout.LayoutParams(300, 150)) }
                activity.setContentView(parent)
            }
            instrumentation.waitForIdleSync()
            touch(MotionEvent.ACTION_DOWN); touch(MotionEvent.ACTION_UP)
            assertEquals(1, taps.get())
            touch(MotionEvent.ACTION_DOWN); touch(MotionEvent.ACTION_MOVE, 150f+step*3)
            touch(MotionEvent.ACTION_UP, 150f+step*3)
            assertEquals(1, movement.get()); assertEquals(1, taps.get())
            touch(MotionEvent.ACTION_DOWN); touch(MotionEvent.ACTION_UP, 150f-step*2)
            assertEquals(0, movement.get()); assertEquals(1, taps.get())
            touch(MotionEvent.ACTION_DOWN); touch(MotionEvent.ACTION_UP, -100f)
            assertEquals(-1, movement.get()); assertEquals(1, taps.get())
            touch(MotionEvent.ACTION_DOWN); touch(MotionEvent.ACTION_UP, 150f, 300f)
            assertEquals(-1, movement.get()); assertEquals(1, taps.get())
            touch(MotionEvent.ACTION_DOWN); touch(MotionEvent.ACTION_CANCEL)
            touch(MotionEvent.ACTION_UP, 600f)
            assertEquals(-1, movement.get()); assertEquals(1, taps.get())
            touch(MotionEvent.ACTION_DOWN)
            instrumentation.runOnMainSync { parent.removeView(key) }
            touch(MotionEvent.ACTION_MOVE, 600f); touch(MotionEvent.ACTION_UP)
            assertEquals(-1, movement.get()); assertEquals(1, taps.get())
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }

    @Test fun holdTriggersLongPressWithoutTapOrMove() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val taps = AtomicInteger()
        val movement = AtomicInteger()
        val longPresses = AtomicInteger()
        lateinit var key: OperationKey
        fun touch(action: Int, x: Float = 150f, y: Float = 60f) = instrumentation.runOnMainSync {
            MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), action, x, y, 0).also {
                key.dispatchTouchEvent(it); it.recycle()
            }
        }
        try {
            instrumentation.runOnMainSync {
                key = OperationKey(activity, "日本語", "スペース", false, { taps.incrementAndGet() })
                key.enableCursorSwipe({ movement.addAndGet(it) }, { longPresses.incrementAndGet() })
                val parent = LinearLayout(activity).apply { addView(key, LinearLayout.LayoutParams(300, 150)) }
                activity.setContentView(parent)
            }
            instrumentation.waitForIdleSync()
            touch(MotionEvent.ACTION_DOWN)
            Thread.sleep(android.view.ViewConfiguration.getLongPressTimeout() + 150L)
            instrumentation.waitForIdleSync()
            touch(MotionEvent.ACTION_UP)
            assertEquals(1, longPresses.get())
            assertEquals(0, taps.get())
            assertEquals(0, movement.get())
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }
}
