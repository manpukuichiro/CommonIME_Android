package com.manpukuichiro.commonime

import android.content.Context
import android.text.Layout
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.TextView
import kotlin.math.abs

/** A continuous single row, or two rows filled in ranking order that scroll and snap by page. */
class CandidateStrip(
    context: Context,
    private val rowHeight: Int,
    private val rowCount: Int = 2,
    private val fadeColor: Int = 0,
) : HorizontalScrollView(context) {
    private var pageWidth = 1
    private val positions = ArrayList<Pair<Int, Int>>()
    private var pendingReveal = -1
    private var flung = false
    private val content = object : ViewGroup(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            positions.clear()
            var page = 0
            var row = 0
            var x = 0
            var right = pageWidth
            for(i in 0 until childCount) {
                val child = getChildAt(i)
                if (child is TextView && pageWidth > 1) {
                    val available = (pageWidth - child.paddingLeft - child.paddingRight).toFloat()
                    if (available > 0f) {
                        val basePx = TypedValue.applyDimension(
                            TypedValue.COMPLEX_UNIT_SP,
                            BASE_TEXT_SP,
                            resources.displayMetrics,
                        )
                        if (abs(child.textSize - basePx) > 0.1f) {
                            child.setTextSize(TypedValue.COMPLEX_UNIT_SP, BASE_TEXT_SP)
                        }
                        val desired = Layout.getDesiredWidth(child.text, child.paint)
                        val fittedSp = fittedTextSp(desired, available)
                        if (fittedSp < BASE_TEXT_SP) {
                            child.setTextSize(TypedValue.COMPLEX_UNIT_SP, fittedSp)
                        }
                    }
                }
                child.measure(MeasureSpec.makeMeasureSpec(pageWidth, MeasureSpec.AT_MOST),
                    MeasureSpec.makeMeasureSpec(rowHeight, MeasureSpec.EXACTLY))
                if(rowCount == 2 && x > 0 && x + child.measuredWidth > pageWidth) {
                    x = 0
                    if(row == 0) row = 1 else { row = 0; page++ }
                }
                val left = page * pageWidth + x
                positions.add(left to row * rowHeight)
                x += child.measuredWidth
                right = maxOf(right, left + child.measuredWidth)
            }
            // Full pages, so that the last page can also snap into place.
            setMeasuredDimension(if(rowCount == 2) (page + 1) * pageWidth else right, rowHeight * rowCount)
        }
        override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
            for(i in 0 until childCount) {
                val child = getChildAt(i)
                val (x, y) = positions[i]
                child.layout(x, y, x + child.measuredWidth, y + rowHeight)
            }
        }
    }
    init {
        isHorizontalScrollBarEnabled = true
        if (fadeColor != 0) {
            isHorizontalFadingEdgeEnabled = true
            setFadingEdgeLength((24f * context.resources.displayMetrics.density).toInt())
        }
        require(rowCount in 1..2)
        addView(content, LayoutParams(LayoutParams.WRAP_CONTENT, rowHeight * rowCount))
    }
    override fun getSolidColor(): Int = if (fadeColor != 0) fadeColor else super.getSolidColor()
    override fun getLeftFadingEdgeStrength(): Float = super.getLeftFadingEdgeStrength() * 0.45f
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        pageWidth = (MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight).coerceAtLeast(1)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
    fun showCandidates(buttons: List<View>, selected: Int = -1) {
        content.removeAllViews()
        buttons.forEach { content.addView(it) }
        scrollTo(0, 0)
        pendingReveal = selected
    }
    /** Where the strip must scroll to show a candidate, keeping the current view if it is visible. */
    private fun revealTarget(index: Int): Int {
        val left = positions[index].first
        if(rowCount == 2) return left / pageWidth * pageWidth
        val right = left + content.getChildAt(index).measuredWidth
        return when {
            left < scrollX -> left
            right > scrollX + pageWidth -> right - pageWidth
            else -> scrollX
        }
    }
    fun reveal(index: Int) {
        if(index in positions.indices && index < content.childCount) smoothScrollTo(revealTarget(index), 0)
    }
    val candidateCount get() = content.childCount
    fun candidateAt(index: Int): View = content.getChildAt(index)
    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if(pendingReveal >= 0) {
            if(pendingReveal in positions.indices && pendingReveal < content.childCount) scrollTo(revealTarget(pendingReveal), 0)
            pendingReveal = -1
        }
    }
    override fun fling(velocityX: Int) {
        if(rowCount != 2) { super.fling(velocityX); return }
        flung = true
        val page = scrollX / pageWidth
        smoothScrollTo((if(velocityX > 0) page + 1 else page) * pageWidth, 0)
    }
    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        val handled = super.onTouchEvent(event)
        val ended = event.actionMasked == android.view.MotionEvent.ACTION_UP || event.actionMasked == android.view.MotionEvent.ACTION_CANCEL
        if(ended) {
            if(rowCount == 2 && !flung) smoothScrollTo((scrollX + pageWidth / 2) / pageWidth * pageWidth, 0)
            flung = false
        }
        return handled
    }

    companion object {
        const val BASE_TEXT_SP = 15.5f
        const val MIN_TEXT_SP = 11.5f

        /** Shrinks oversized single-line candidate labels smoothly down to [minSp] to fit [availableWidthPx]. */
        fun fittedTextSp(
            desiredWidthPx: Float,
            availableWidthPx: Float,
            baseSp: Float = BASE_TEXT_SP,
            minSp: Float = MIN_TEXT_SP,
        ): Float {
            if (availableWidthPx <= 0f || desiredWidthPx <= availableWidthPx) return baseSp
            return (baseSp * (availableWidthPx / desiredWidthPx)).coerceIn(minSp, baseSp)
        }
    }
}

/**
 * Vertically scrollable wrapped-grid view showing all conversion candidates at once
 * when the user expands the candidate bar.
 */
class CandidateExpandedView(
    context: Context,
    private val rowHeight: Int,
) : android.widget.ScrollView(context) {
    private val positions = ArrayList<Pair<Int, Int>>()
    private val density = context.resources.displayMetrics.density
    private val hGap = (4f * density).toInt()
    private val vGap = (4f * density).toInt()

    private val content = object : ViewGroup(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val availableWidth = (MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight).coerceAtLeast(1)
            positions.clear()
            var x = 0
            var y = 0
            for (i in 0 until childCount) {
                val child = getChildAt(i)
                if (child is TextView && availableWidth > 1) {
                    val innerWidth = (availableWidth - child.paddingLeft - child.paddingRight).toFloat()
                    if (innerWidth > 0f) {
                        val basePx = TypedValue.applyDimension(
                            TypedValue.COMPLEX_UNIT_SP,
                            CandidateStrip.BASE_TEXT_SP,
                            resources.displayMetrics,
                        )
                        if (abs(child.textSize - basePx) > 0.1f) {
                            child.setTextSize(TypedValue.COMPLEX_UNIT_SP, CandidateStrip.BASE_TEXT_SP)
                        }
                        val desired = Layout.getDesiredWidth(child.text, child.paint)
                        val fittedSp = CandidateStrip.fittedTextSp(desired, innerWidth)
                        if (fittedSp < CandidateStrip.BASE_TEXT_SP) {
                            child.setTextSize(TypedValue.COMPLEX_UNIT_SP, fittedSp)
                        }
                    }
                }
                child.measure(
                    MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.AT_MOST),
                    MeasureSpec.makeMeasureSpec(rowHeight, MeasureSpec.EXACTLY),
                )
                if (x > 0 && x + child.measuredWidth > availableWidth) {
                    x = 0
                    y += rowHeight + vGap
                }
                positions.add((paddingLeft + x) to (paddingTop + y))
                x += child.measuredWidth + hGap
            }
            val totalHeight = if (childCount == 0) {
                paddingTop + paddingBottom
            } else {
                paddingTop + y + rowHeight + paddingBottom
            }
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), totalHeight)
        }

        override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
            for (i in 0 until childCount) {
                val child = getChildAt(i)
                val (x, y) = positions[i]
                child.layout(x, y, x + child.measuredWidth, y + rowHeight)
            }
        }
    }

    init {
        isVerticalScrollBarEnabled = true
        isFillViewport = false
        val pad = (6f * density).toInt()
        content.setPadding(pad, pad, pad, pad)
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    fun showCandidates(buttons: List<View>) {
        content.removeAllViews()
        buttons.forEach { content.addView(it) }
        scrollTo(0, 0)
    }

    val candidateCount get() = content.childCount
    fun candidateAt(index: Int): View = content.getChildAt(index)
}
