package com.manpukuichiro.commonime

import android.view.View
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TwoRowCandidatesTest {
    @Test fun wrapsInRankingOrderAndKeepsSecondRowSelection() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = instrumentation.targetContext
            val strip = CandidateStrip(context, 44)
            var selected = -1
            val buttons = List(5) { index ->
                object : View(context) {
                    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                        setMeasuredDimension(resolveSize(150, widthMeasureSpec), resolveSize(44, heightMeasureSpec))
                    }
                }.apply { setOnClickListener { selected = index } }
            }
            strip.showCandidates(buttons)
            fun layout(width: Int) {
                strip.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(88, View.MeasureSpec.EXACTLY))
                strip.layout(0, 0, width, 88)
            }
            layout(320)
            assertEquals(listOf(0, 0, 44, 44, 0), buttons.map { it.top })
            assertEquals(listOf(0, 150, 0, 150, 320), buttons.map { it.left })
            // Whole pages, so the last page can snap; a selection on it is scrolled into view.
            assertEquals(640, strip.getChildAt(0).width)
            strip.showCandidates(buttons, 4)
            layout(320)
            assertEquals(320, strip.scrollX)
            strip.showCandidates(buttons)
            layout(320)
            assertEquals(0, strip.scrollX)
            buttons[3].performClick()
            assertEquals(3, selected)
            // A narrower viewport reflows candidates without clipping an oversized item.
            layout(100)
            assertTrue(buttons.all { it.width == 100 && it.bottom <= 88 })
            strip.scrollTo(100, 0)
            strip.showCandidates(emptyList())
            layout(100)
            assertEquals(0, strip.scrollX)
            assertEquals(100, strip.getChildAt(0).width)
            val single = CandidateStrip(context, 44, 1)
            single.showCandidates(buttons)
            single.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(44, View.MeasureSpec.EXACTLY))
            single.layout(0, 0, 320, 44)
            assertTrue(buttons.all { it.top == 0 && it.bottom == 44 })
            assertEquals(listOf(0, 150, 300, 450, 600), buttons.map { it.left })
            buttons[4].performClick()
            assertEquals(4, selected)
        }
    }
}
