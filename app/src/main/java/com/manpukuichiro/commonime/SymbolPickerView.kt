package com.manpukuichiro.commonime

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Categorized Japanese & general symbol picker panel with quick return to 123 and main keyboard.
 */
class SymbolPickerView(
    context: Context,
    private val english: Boolean,
    private val pick: (String) -> Unit,
    private val back: () -> Unit,
    private val toggle: () -> Unit,
    private val toKeypad: () -> Unit,
    private val delete: () -> Unit,
    private val enter: () -> Unit,
    private val palette: KeyboardPalette = KeyboardStyle.palette(context),
    private val hapticEnabled: Boolean = true,
) : LinearLayout(context) {
    private val landscape = KeyboardScreenLayout.isCompactHeight(
        resources.configuration.screenHeightDp,
        resources.configuration.orientation == 2,
    )
    private val density = resources.displayMetrics.density
    private fun dp(n: Int) = (n * density).toInt()

    private var selectedCategory = 0
    private val categoryButtons = LinearLayout(context)
    private val grid = GridView(context)
    private val adapter = SymbolAdapter()

    init {
        orientation = VERTICAL
        setBackgroundColor(palette.background)

        val topSection = LinearLayout(context).apply {
            orientation = VERTICAL
            setBackgroundColor(palette.header)
        }
        topSection.addView(hairline())

        val topBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(2), dp(4), dp(2))
        }
        topBar.addView(
            OperationKey(
                context = context,
                symbol = "back",
                description = context.getString(R.string.cd_symbol_back_to_keyboard),
                round = false,
                action = back,
                palette = palette,
                flat = true,
                hapticEnabled = hapticEnabled,
            ),
            LayoutParams(dp(42), -1),
        )

        categoryButtons.apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(2), dp(6), dp(2))
        }
        val categoryScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(categoryButtons, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        }
        topBar.addView(categoryScroll, LayoutParams(0, -1, 1f))
        topSection.addView(topBar, LayoutParams(-1, dp(if (landscape) 38 else 44)))
        topSection.addView(hairline())
        addView(topSection, LayoutParams(-1, LayoutParams.WRAP_CONTENT))

        grid.apply {
            numColumns = GridView.AUTO_FIT
            columnWidth = dp(52)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            horizontalSpacing = dp(3)
            verticalSpacing = dp(3)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            clipToPadding = false
            isVerticalScrollBarEnabled = true
            adapter = this@SymbolPickerView.adapter
            setSelector(ColorDrawable(Color.TRANSPARENT))
            setOnItemClickListener { _, view, position, _ ->
                if (hapticEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                pick(this@SymbolPickerView.adapter.items[position])
            }
        }
        addView(grid, LayoutParams(-1, 0, 1f))

        val footerContainer = LinearLayout(context).apply {
            orientation = VERTICAL
            setBackgroundColor(palette.background)
            addView(hairline())
        }
        val footer = LinearLayout(context).apply {
            orientation = HORIZONTAL
            setPadding(0, dp(3), 0, 0)
        }
        fun operation(
            symbol: String,
            description: String,
            weight: Float,
            round: Boolean = false,
            white: Boolean = false,
            action: () -> Unit,
        ) {
            footer.addView(
                OperationKey(
                    context = context,
                    symbol = symbol,
                    description = description,
                    round = round,
                    action = action,
                    whiteBackground = white,
                    palette = palette,
                    hapticEnabled = hapticEnabled,
                ),
                LayoutParams(0, -1, weight),
            )
        }
        operation(if (english) "ぁA" else "あa", context.getString(R.string.cd_toggle_lang), 1.3f, round = true, action = toggle)
        operation("?123", context.getString(R.string.cd_back_to_symbols), 1.1f, action = toKeypad)
        val backKey = OperationKey(
            context = context,
            symbol = "back_label",
            description = context.getString(R.string.cd_symbol_back_to_keyboard),
            round = false,
            action = back,
            whiteBackground = true,
            palette = palette,
            hapticEnabled = hapticEnabled,
        ).apply {
            caption = context.getString(if (english) R.string.emoji_back_to_english else R.string.emoji_back_to_japanese)
        }
        footer.addView(backKey, LayoutParams(0, -1, 2.4f))
        operation("delete", context.getString(R.string.cd_delete), 1.3f, action = delete)
        operation("enter", context.getString(R.string.cd_enter_commit_newline), 1.3f, round = true, action = enter)
        footerContainer.addView(footer, LayoutParams(-1, dp(if (landscape) 42 else 52)))
        addView(footerContainer)

        buildCategoryTabs()
        selectCategory(0)
    }

    private fun hairline() = View(context).apply {
        setBackgroundColor(palette.divider)
        layoutParams = LayoutParams(-1, maxOf(1, (0.75f * density).toInt()))
    }

    private fun buildCategoryTabs() {
        categoryButtons.removeAllViews()
        SymbolCatalog.categories.forEachIndexed { index, cat ->
            val tab = TextView(context).apply {
                text = context.getString(cat.titleRes)
                textSize = 12.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                isSingleLine = true
                isClickable = true
                isFocusable = true
                setPadding(dp(11), dp(5), dp(11), dp(5))
                setOnClickListener {
                    if (hapticEnabled) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    selectCategory(index)
                }
            }
            categoryButtons.addView(
                tab,
                LayoutParams(LayoutParams.WRAP_CONTENT, dp(32)).apply { marginEnd = dp(5) },
            )
        }
    }

    private fun selectCategory(index: Int) {
        selectedCategory = index.coerceIn(0, SymbolCatalog.categories.lastIndex)
        for (i in 0 until categoryButtons.childCount) {
            val tab = categoryButtons.getChildAt(i) as TextView
            val active = i == selectedCategory
            tab.setTextColor(if (active) palette.accentText else palette.muted)
            tab.background = KeyboardStyle.rippleRounded(
                fillColor = if (active) palette.accentContainer else palette.candidateSurface,
                rippleColor = palette.pressed,
                radiusPx = 14f * density,
                strokeColor = if (active) palette.languageBorder else palette.candidateBorder,
                strokeWidthPx = maxOf(1, (0.75f * density).toInt()),
            )
        }
        adapter.items = SymbolCatalog.categories[selectedCategory].symbols
        adapter.notifyDataSetChanged()
        grid.setSelection(0)
    }

    private inner class SymbolAdapter : BaseAdapter() {
        var items: List<String> = emptyList()
        override fun getCount(): Int = items.size
        override fun getItem(position: Int): String = items[position]
        override fun getItemId(position: Int): Long = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = (convertView as? TextView) ?: TextView(context).apply {
                gravity = Gravity.CENTER
                textSize = 20f
                setTextColor(palette.ink)
                layoutParams = AbsListView.LayoutParams(
                    AbsListView.LayoutParams.MATCH_PARENT,
                    dp(if (landscape) 40 else 48),
                )
                background = KeyboardStyle.rippleRounded(
                    fillColor = palette.paper,
                    rippleColor = palette.pressed,
                    radiusPx = 8f * density,
                    strokeColor = palette.border,
                    strokeWidthPx = maxOf(1, (0.75f * density).toInt()),
                )
            }
            view.text = items[position]
            view.contentDescription = items[position]
            return view
        }
    }
}
