package com.manpukuichiro.commonime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast

/** The query keyboard edits only this palette, never the application's InputConnection. */
class EmojiPickerView(
    context: Context,
    private val history: EmojiHistory,
    private val privateMode: Boolean,
    private val english: Boolean,
    japaneseQwerty: Boolean,
    private val guideEnabled: Boolean,
    private val pick: (String) -> Boolean,
    private val back: () -> Unit,
    private val toggle: () -> Unit,
    private val symbols: () -> Unit,
    private val delete: () -> Unit,
    private val enter: () -> Unit,
    private val openSettings: () -> Unit,
    private val expandQuery: (String, String, (List<String>) -> Unit) -> Unit,
    private val palette: KeyboardPalette = KeyboardStyle.palette(context),
    private val hapticEnabled: Boolean = true,
    private val flickSensitivity: FlickSensitivity = FlickSensitivity.NORMAL,
) : LinearLayout(context) {
    private val landscape = KeyboardScreenLayout.isCompactHeight(
        resources.configuration.screenHeightDp,
        resources.configuration.orientation == 2,
    )
    private val density = resources.displayMetrics.density
    private fun dp(n: Int) = (n * density).toInt()
    private var catalog: EmojiCatalog? = null
    private var category = 0
    private var searching = false
    private var queryVersion = 0
    private val query = EmojiSearchInput(english, japaneseQwerty)
    private val shift = ShiftState()
    private var queryShiftKey: OperationKey? = null
    private val queryLetterKeys = mutableListOf<Pair<OperationKey, Char>>()
    private val searchBox = LinearLayout(context)
    private val searchIcon = SearchIconView(context)
    private val searchLabel = label(context.getString(R.string.emoji_search), 14.5f)
    private val clearButton = OperationKey(
        context = context,
        symbol = "clear",
        description = context.getString(R.string.emoji_clear_search),
        round = false,
        action = { query.clear(); updateQuery() },
        palette = palette,
        flat = true,
        hapticEnabled = hapticEnabled,
    )
    private val categoryButtons = LinearLayout(context)
    private val categoryScroll = HorizontalScrollView(context)
    private val heading = label(context.getString(R.string.emoji_loading), 12.5f)
    private val grid = GridView(context)
    private val empty = label("", 14f)
    private val queryContainer = LinearLayout(context)
    private val queryKeys = LinearLayout(context)
    private val footerContainer = LinearLayout(context)
    private val footer = LinearLayout(context)
    private val gridAdapter = PaletteAdapter()
    private var variantsPopup: PopupWindow? = null
    private val queryUpdate = Runnable { updateQuery() }

    init {
        orientation = VERTICAL
        setBackgroundColor(palette.background)

        val topSection = LinearLayout(context).apply {
            orientation = VERTICAL
            setBackgroundColor(palette.header)
        }
        topSection.addView(hairline())

        val toolbar = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        toolbar.addView(
            OperationKey(context, "back", context.getString(R.string.emoji_back_to_keyboard), false, back, palette = palette, flat = true, hapticEnabled = hapticEnabled),
            LayoutParams(dp(44), -1),
        )

        searchBox.apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            contentDescription = context.getString(R.string.emoji_search_prompt)
            setPadding(dp(10), 0, dp(2), 0)
            setOnClickListener { setSearching(!searching) }
        }
        searchBox.addView(searchIcon, LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(8) })
        searchLabel.apply {
            contentDescription = context.getString(R.string.emoji_search_prompt)
            gravity = Gravity.CENTER_VERTICAL
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(palette.muted)
        }
        searchBox.addView(searchLabel, LayoutParams(0, -1, 1f))
        searchBox.addView(clearButton, LayoutParams(dp(34), -1))
        updateSearchBoxStyle()

        toolbar.addView(
            searchBox,
            LayoutParams(0, -1, 1f).apply { setMargins(dp(4), dp(3), dp(4), dp(3)) },
        )

        val settings = OperationKey(context, "settings", context.getString(R.string.cd_open_settings), false, openSettings, palette = palette, flat = true, hapticEnabled = hapticEnabled)
        toolbar.addView(settings, LayoutParams(dp(44), -1))

        topSection.addView(toolbar, LayoutParams(-1, dp(if (landscape) 38 else 46)))

        categoryButtons.apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(2), dp(6), dp(4))
        }
        categoryScroll.apply {
            isHorizontalScrollBarEnabled = false
            addView(categoryButtons, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        }
        topSection.addView(categoryScroll, LayoutParams(-1, dp(if (landscape) 36 else 42)))
        topSection.addView(hairline())
        addView(topSection, LayoutParams(-1, LayoutParams.WRAP_CONTENT))

        heading.apply {
            setPadding(dp(12), dp(4), dp(12), dp(2))
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(palette.muted)
            typeface = Typeface.DEFAULT_BOLD
        }
        addView(heading, LayoutParams(-1, dp(26)))

        val body = FrameLayout(context)
        grid.apply {
            numColumns = GridView.AUTO_FIT
            columnWidth = dp(48)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            verticalSpacing = dp(2)
            setPadding(dp(4), 0, dp(4), dp(4))
            clipToPadding = false
            isVerticalScrollBarEnabled = true
            adapter = gridAdapter
            setSelector(ColorDrawable(Color.TRANSPARENT))
            setOnItemClickListener { _, _, position, _ -> insert(gridAdapter.items[position]) }
            setOnItemLongClickListener { _, view, position, _ -> showVariants(view, gridAdapter.items[position]); true }
        }
        body.addView(grid, FrameLayout.LayoutParams(-1, -1))
        empty.apply {
            gravity = Gravity.CENTER
            setTextColor(palette.muted)
        }
        body.addView(empty, FrameLayout.LayoutParams(-1, -1))
        grid.emptyView = empty
        addView(body, LayoutParams(-1, 0, 1f))

        queryContainer.apply {
            orientation = VERTICAL
            setBackgroundColor(palette.background)
            visibility = GONE
            addView(hairline())
            queryKeys.orientation = VERTICAL
            queryKeys.setPadding(0, dp(3), 0, 0)
            addView(queryKeys, LayoutParams(-1, LayoutParams.WRAP_CONTENT))
        }
        buildQueryKeys()
        addView(queryContainer)

        footerContainer.apply {
            orientation = VERTICAL
            setBackgroundColor(palette.background)
            addView(hairline())
        }
        footer.setPadding(0, dp(3), 0, 0)
        fun operation(
            symbol: String,
            description: String,
            weight: Float,
            round: Boolean = false,
            white: Boolean = false,
            fontSize: Float = 26f,
            action: () -> Unit,
        ) {
            footer.addView(
                OperationKey(context, symbol, description, round, action, white, fontSize, palette = palette, hapticEnabled = hapticEnabled),
                LayoutParams(0, -1, weight),
            )
        }
        operation(if (english) "ぁA" else "あa", context.getString(R.string.cd_toggle_lang), 1.3f, round = true, action = toggle)
        operation("?123", context.getString(R.string.cd_symbols), 1f, action = symbols)
        val backKey = OperationKey(
            context = context,
            symbol = "back_label",
            description = context.getString(R.string.emoji_back_to_keyboard),
            round = false,
            action = back,
            whiteBackground = true,
            palette = palette,
            hapticEnabled = hapticEnabled,
        ).apply {
            caption = context.getString(if (english) R.string.emoji_back_to_english else R.string.emoji_back_to_japanese)
        }
        footer.addView(backKey, LayoutParams(0, -1, 2.5f))
        operation("delete", context.getString(R.string.cd_delete), 1.3f, action = delete)
        operation("enter", context.getString(R.string.cd_enter_commit_newline), 1.3f, round = true, action = enter)
        footerContainer.addView(footer, LayoutParams(-1, dp(if (landscape) 42 else 52)))
        addView(footerContainer)
    }

    private fun hairline() = View(context).apply {
        setBackgroundColor(palette.divider)
        layoutParams = LayoutParams(-1, maxOf(1, (0.75f * density).toInt()))
    }

    private fun updateSearchBoxStyle() {
        searchBox.background = KeyboardStyle.rounded(
            fillColor = palette.searchFieldBg,
            radiusPx = 18f * density,
            strokeColor = if (searching) palette.accentText else palette.border,
            strokeWidthPx = maxOf(1, (if (searching) 1.5f else 0.75f).times(density).toInt()),
        )
        searchIcon.active = searching
        clearButton.visibility = if (query.raw.isNotEmpty()) VISIBLE else INVISIBLE
    }

    fun showCatalog(value: EmojiCatalog) {
        catalog = value
        category = if (history.recent(privateMode).isNotEmpty()) -1 else 0
        categoryButtons.removeAllViews()
        val categories = listOf(
            context.getString(R.string.emoji_category_recent) to "◷",
            context.getString(R.string.emoji_category_all) to context.getString(R.string.emoji_category_all_icon),
        ) + value.groups
        categories.forEachIndexed { index, (name, icon) ->
            categoryButtons.addView(
                control(icon, name) {
                    category = index - 2
                    query.clear()
                    setSearching(false)
                    showCategory()
                }.apply {
                    if (index >= 2) typeface = value.font
                    textSize = if (index == 1) 12.5f else 21f
                },
                LayoutParams(dp(42), -1).apply { setMargins(dp(2), 0, dp(2), 0) },
            )
        }
        // First two buttons map to recent (-1) and all (-2).
        categoryButtons.getChildAt(0).setOnClickListener { category = -1; query.clear(); setSearching(false); showCategory() }
        categoryButtons.getChildAt(1).setOnClickListener { category = -2; query.clear(); setSearching(false); showCategory() }
        updateQuery()
    }

    fun showError() {
        heading.text = context.getString(R.string.emoji_load_error)
    }

    private fun label(text: String, size: Float) = TextView(context).apply {
        this.text = text
        textSize = size
        setTextColor(palette.ink)
    }

    private fun control(text: String, description: String, action: () -> Unit) = label(text, 16f).apply {
        gravity = Gravity.CENTER
        contentDescription = description
        isClickable = true
        isFocusable = true
        setOnClickListener { action() }
    }

    private fun setSearching(value: Boolean) {
        searching = value
        queryContainer.visibility = if (value) VISIBLE else GONE
        footerContainer.visibility = if (value) GONE else VISIBLE
        categoryScroll.visibility = if (value) GONE else VISIBLE
        updateSearchBoxStyle()
        updateQuery()
    }

    private fun showCategory() {
        val data = catalog ?: return
        val items = when (category) {
            -1 -> history.recent(privateMode).mapNotNull(data.byText::get)
            -2 -> data.primary
            else -> data.primary.filter { it.group == category }
        }
        val title = when (category) {
            -1 -> context.getString(R.string.emoji_category_recent)
            -2 -> context.getString(R.string.emoji_category_all_title)
            else -> data.groups[category].first
        }
        showItems(items, title)
        val selected = when (category) {
            -1 -> 0
            -2 -> 1
            else -> category + 2
        }
        for (i in 0 until categoryButtons.childCount) {
            val child = categoryButtons.getChildAt(i) as TextView
            val isSelected = i == selected
            child.background = if (isSelected) {
                KeyboardStyle.rounded(palette.accentContainer, 12f * density, palette.languageBorder, maxOf(1, density.toInt()))
            } else {
                KeyboardStyle.headerAction(density, palette)
            }
            if (i < 2) {
                child.setTextColor(if (isSelected) palette.accentText else palette.muted)
                child.typeface = if (isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
        }
        searchLabel.setTextColor(palette.muted)
        searchLabel.text = if (!searching) context.getString(R.string.emoji_search_prompt)
        else if (query.english) context.getString(R.string.emoji_search_english)
        else if (query.useFlick) context.getString(R.string.emoji_search_flick)
        else context.getString(R.string.emoji_search_romaji)
        updateSearchBoxStyle()
    }

    private fun showItems(items: List<EmojiEntry>, title: String) {
        heading.text = title
        empty.text = if (category == -1 && query.raw.isEmpty()) {
            context.getString(R.string.emoji_empty_recent)
        } else {
            context.getString(R.string.emoji_empty_none)
        }
        gridAdapter.items = items
        gridAdapter.notifyDataSetChanged()
        grid.setSelection(0)
    }

    private fun insert(entry: EmojiEntry) {
        if (pick(entry.text)) {
            history.record(entry.text, privateMode)
            // Preserve the grid position during consecutive insertion.
        }
    }

    private fun updateQuery() {
        removeCallbacks(queryUpdate)
        val version = ++queryVersion
        val data = catalog ?: return
        if (query.raw.isEmpty()) {
            showCategory()
            return
        }
        searchLabel.setTextColor(palette.ink)
        searchLabel.text = query.text
        updateSearchBoxStyle()
        val raw = query.raw
        val kana = query.finalized
        showItems(data.search(listOf(raw, kana)), context.getString(R.string.emoji_search_results))
        if (query.english) return
        expandQuery(raw, kana) { forms ->
            if (isAttachedToWindow && version == queryVersion) {
                showItems(data.search(listOf(raw, kana) + forms), context.getString(R.string.emoji_search_results))
            }
        }
    }

    private fun appendQuery(text: String) {
        if (query.raw.length >= 48) return
        if (shift.consume()) refreshQueryShift()
        query.append(text)
        searchLabel.setTextColor(palette.ink)
        searchLabel.text = query.text
        updateSearchBoxStyle()
        queryVersion++
        removeCallbacks(queryUpdate)
        postDelayed(queryUpdate, 120)
    }

    private fun queryLetter(ch: Char) = if (shift.capital) ch.uppercase() else ch.toString()
    private fun queryLabel(ch: Char) = if (ch == '-' && !query.english) "ー" else queryLetter(ch)

    private fun refreshQueryShift() {
        queryShiftKey?.let {
            it.symbol = shift.symbol
            it.contentDescription = shift.description
        }
        queryLetterKeys.forEach { (key, ch) ->
            key.symbol = queryLabel(ch)
            key.contentDescription = key.symbol
        }
    }

    private fun buildQueryKeys() {
        queryKeys.removeAllViews()
        queryShiftKey = null
        queryLetterKeys.clear()
        fun row(height: Int) = LinearLayout(context).also { queryKeys.addView(it, LayoutParams(-1, dp(height))) }
        fun LinearLayout.key(
            symbol: String,
            description: String = symbol,
            weight: Float = 1f,
            white: Boolean = false,
            round: Boolean = false,
            fontSize: Float = 19f,
            action: () -> Unit,
        ): OperationKey {
            return OperationKey(context, symbol, description, round, action, white, fontSize, palette = palette, hapticEnabled = hapticEnabled).also {
                addView(it, LayoutParams(0, -1, weight))
            }
        }
        if (query.useFlick) {
            val groups = listOf(
                listOf("あいうえお", "かきくけこ", "さしすせそ"),
                listOf("たちつてと", "なにぬねの", "はひふへほ"),
                listOf("まみむめも", "や（ゆ）よ", "らりるれろ"),
                listOf("", "わをんー〜", "、。？！…"),
            )
            groups.forEachIndexed { index, kanaRow ->
                row(if (landscape) 30 else 44).apply {
                    kanaRow.forEach { kana ->
                        if (kana.isEmpty()) key("゛゜", "検索文字の濁点・半濁点・小文字") { query.modifyKana(); updateQuery() }
                        else addView(FlickKey(context, kana, ::appendQuery, guideEnabled, palette, hapticEnabled, flickSensitivity), LayoutParams(0, -1, 1f))
                    }
                    when (index) {
                        0 -> key("delete", "検索文字を削除") { query.delete(); updateQuery() }
                        1 -> key("×", "検索をクリア", white = true) { query.clear(); updateQuery() }
                        2 -> key("space", "検索語の区切り") { appendQuery(" ") }
                        else -> key("enter", "検索キーボードを閉じる") { setSearching(false) }
                    }
                }
            }
        } else {
            listOf("1234567890", "qwertyuiop", "asdfghjkl-", "zxcvbnm").forEachIndexed { index, chars ->
                row(if (landscape) 30 else 36).apply {
                    if (index == 3) queryShiftKey = key(shift.symbol, shift.description, 1.4f) {
                        shift.tap()
                        refreshQueryShift()
                    }
                    chars.forEach { ch ->
                        queryLetterKeys += key(queryLabel(ch), white = true) { appendQuery(queryLetter(ch)) } to ch
                    }
                    if (index == 3) key("delete", "検索文字を削除", 1.4f) { query.delete(); updateQuery() }
                }
            }
        }
        row(if (landscape) 32 else 42).apply {
            key(if (query.english) "ぁA" else "あa", "検索の日本語と英語を切り替え", round = true) {
                query.toggleLanguage()
                shift.reset()
                buildQueryKeys()
                updateQuery()
            }
            key(if (query.english) "," else "、", "読点") { appendQuery(if (query.english) "," else "、") }
            key(if (query.english) "English" else "日本語", "検索語の区切り", 2.5f, white = true, fontSize = 14f) {
                appendQuery(" ")
            }
            key(if (query.english) "." else "。", "句点", white = true) { appendQuery(if (query.english) "." else "。") }
            key("enter", "検索キーボードを閉じる", round = true) { setSearching(false) }
        }
    }

    private fun showVariants(anchor: View, entry: EmojiEntry) {
        val data = catalog ?: return
        val variants = data.variants(entry)
        if (variants.size <= 1) {
            Toast.makeText(context, entry.name, Toast.LENGTH_SHORT).show()
            return
        }
        variantsPopup?.dismiss()
        if (!isAttachedToWindow || windowToken == null) return
        val cardBg = KeyboardStyle.rounded(
            fillColor = palette.popupSurface,
            radiusPx = 16f * density,
            strokeColor = palette.cardBorder,
            strokeWidthPx = maxOf(1, density.toInt()),
        )
        val list = GridView(context).apply {
            numColumns = 5
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setSelector(ColorDrawable(Color.TRANSPARENT))
            background = cardBg
            adapter = PaletteAdapter().apply { items = variants }
        }
        list.setOnItemClickListener { _, _, position, _ ->
            insert(variants[position])
            variantsPopup?.dismiss()
        }
        val popup = PopupWindow(
            list,
            minOf(width - dp(16), dp(316)),
            dp(minOf(5, (variants.size + 4) / 5) * 50 + 16),
            false,
        ).apply {
            isOutsideTouchable = true
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            elevation = dp(12).toFloat()
        }
        variantsPopup = popup
        val shown = runCatching {
            popup.showAtLocation(this@EmojiPickerView, Gravity.CENTER, 0, 0)
        }.isSuccess
        if (!shown) {
            variantsPopup = null
            return
        }
        if (hapticEnabled) anchor.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
    }

    override fun onDetachedFromWindow() {
        queryVersion++
        removeCallbacks(queryUpdate)
        variantsPopup?.dismiss()
        super.onDetachedFromWindow()
    }

    private inner class SearchIconView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.8f * density
        }
        var active: Boolean = false
            set(value) {
                field = value
                invalidate()
            }

        override fun onDraw(canvas: Canvas) {
            paint.color = if (active) palette.accentText else palette.muted
            val r = minOf(width, height) * 0.30f
            val cx = width * 0.42f
            val cy = height * 0.42f
            canvas.drawCircle(cx, cy, r, paint)
            val d = r * 0.72f
            canvas.drawLine(cx + d, cy + d, width * 0.86f, height * 0.86f, paint)
        }
    }

    private inner class PaletteAdapter : BaseAdapter() {
        var items = emptyList<EmojiEntry>()
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val cell = (convertView as? TextView) ?: label("", 30f).apply {
                gravity = Gravity.CENTER
                includeFontPadding = false
                background = KeyboardStyle.headerAction(density, palette)
                layoutParams = AbsListView.LayoutParams(-1, dp(48))
            }
            val item = items[position]
            cell.typeface = catalog?.font
            cell.text = item.text
            cell.contentDescription = if ((catalog?.variants(item)?.size ?: 0) > 1) {
                context.getString(R.string.cd_emoji_skin_tone, item.name)
            } else {
                item.name
            }
            return cell
        }
    }
}
