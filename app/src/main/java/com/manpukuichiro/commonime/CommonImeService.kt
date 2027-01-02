package com.manpukuichiro.commonime

import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsetsController
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

class CommonImeService : InputMethodService() {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var engine: NativeEngine? = null
    @Volatile private var generation = 0
    private val composition = ComposingReading()
    private val reading get() = composition.text
    private var composingStart: Int? = null
    private var preceding = ""
    private var state: ConversionState? = null
    private var converting = false
    private var busy = false
    private var liveConversion = true
    private var liveAutoCommit = false
    private var liveSpeed = LiveSpeed.NORMAL
    private val liveActive get() = liveConversion && mode == "あ" && !password
    private var liveConvertedReading = ""
    private var livePreviewReading = ""
    private var livePreviewResult: ConversionState? = null
    private var liveEditing = false
    private var liveSegmented = false
    private var liveRunning = false
    private var livePending = false
    private var livePendingForce = false
    private var livePendingApply = false
    private var lastAutoCommitted: Pair<String, String>? = null
    private val liveTimer = Runnable {
        if (liveActive && reading.isNotEmpty()) applyOrRequestLive(forceFinalized = false)
    }
    private var privateMode = false
    private var password = false
    private var mode = "あ"
    private var languageMode = "あ"
    private val shift = ShiftState()
    private var shiftKey: OperationKey? = null
    private val letterKeys = mutableListOf<Pair<OperationKey, Char>>()
    private var japaneseLayout = "flick"
    private val japaneseQwerty get() = mode == "あ" && japaneseLayout == "qwerty" && !password
    private val readingHistory = ArrayDeque<Pair<String, Int>>()
    private var undoKey: OperationKey? = null
    private var spaceKey: OperationKey? = null
    private val enterKeys = mutableListOf<OperationKey>()
    /** Words that may follow the committed text, shown while nothing is being typed. */
    private var nextWords: List<Candidate> = emptyList()
    private var nextWordsAnchor: Int? = null
    private var root: LinearLayout? = null
    private var keyboardColumn: LinearLayout? = null
    private var oneHandGutter: LinearLayout? = null
    private var forgetPopup: PopupWindow? = null
    private var candidates: CandidateStrip? = null
    private var expandCandidatesKey: OperationKey? = null
    private var expandedCandidatesView: CandidateExpandedView? = null
    private var candidatesExpanded = false
    private var fullWidthSymbols = false
    private var keys: LinearLayout? = null
    private var status: TextView? = null
    private var idleBrandBar: View? = null
    private var idleLangLabel: TextView? = null
    private var idleModeTag: TextView? = null
    private var idleLayoutChip: TextView? = null
    private var idleOneHandChip: TextView? = null
    private var lastHeaderLiveAccent: Boolean? = null
    private var keyboardHeader: View? = null
    private var boundaryControls: View? = null
    private var scriptControls: View? = null
    private var hwModeBadge: TextView? = null
    private var hardwareTypingActive = false
    private var lastCompactBarMode = false
    private val consumedHardwareKeys = HashSet<Int>()
    @Volatile private var emojiPicker: EmojiPickerView? = null
    private var palette: KeyboardPalette = KeyboardStyle.Light
    private var lastDark: Boolean? = null
    private var keyboardHeight = KeyboardHeight.NORMAL
    private var oneHandedMode = OneHandedMode.OFF
    private var hapticEnabled = true
    private var qwertyNumberRow = true
    private var idleBrandBarEnabled = true
    private var flickSensitivity = FlickSensitivity.NORMAL
    private var lastResetEpoch = 0L
    // At most one preview runs; keys typed meanwhile collapse into one follow-up.
    private var previewRunning = false
    private var previewPending = false
    private data class DisplayedCandidate(val candidate: Candidate, val nativeIndex: Int)
    /** What the strip shows; stays until the next result so that typing does not blank it. */
    private var shownCandidates: List<DisplayedCandidate> = emptyList()
    private var shownConverting = false
    private var shownSelected = -1
    /** Leading-part conversions for the current preview, shown among its candidates. */
    private var prefixCandidates: List<Candidate> = emptyList()
    /** After a leading part is committed: its reading and text, and the reading left over. */
    private var joinedPart: Pair<String, String>? = null
    private var joinedRest = ""
    private val preferences by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    private val userDictionary by lazy { UserDictionary(getSharedPreferences(UserDictionary.PREFS_NAME, MODE_PRIVATE)) }
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key == "japanese_layout") {
            commit()
            japaneseLayout = prefs.getString(key, "flick") ?: "flick"
            syncKeyboardSubtype()
            applyOneHandedLayout()
            renderKeys()
            renderState()
        } else if (key == "flick_guide" && mode == "あ" && !japaneseQwerty) {
            renderKeys()
        } else if (key == "candidate_rows") {
            renderCandidateHeader()
        } else if (key == KeyboardStyle.PREF_THEME_MODE) {
            refreshTheme(force = true)
        } else if (key == AppLanguage.PREF_KEY) {
            applyOneHandedLayout()
            renderCandidateHeader()
            renderKeys()
            renderState()
        } else if (key == "live_conversion") {
            commit()
            liveConversion = prefs.getBoolean(key, true)
            renderState()
        } else if (key == "live_auto_commit") {
            liveAutoCommit = prefs.getBoolean(key, false)
        } else if (key == LiveSpeed.PREF_KEY) {
            liveSpeed = LiveSpeed.fromPref(prefs.getString(key, LiveSpeed.NORMAL.prefValue))
        } else if (key == KeyboardLayoutPrefs.PREF_HEIGHT) {
            keyboardHeight = KeyboardLayoutPrefs.height(prefs)
            renderCandidateHeader()
            renderKeys()
            renderState()
        } else if (key == KeyboardLayoutPrefs.PREF_ONE_HANDED) {
            oneHandedMode = KeyboardLayoutPrefs.oneHanded(prefs)
            applyOneHandedLayout()
            renderState()
        } else if (key == KeyboardLayoutPrefs.PREF_HAPTIC) {
            hapticEnabled = KeyboardLayoutPrefs.hapticEnabled(prefs)
            applyOneHandedLayout()
            renderCandidateHeader()
            renderKeys()
            renderState()
        } else if (key == KeyboardLayoutPrefs.PREF_QWERTY_NUMBER_ROW) {
            qwertyNumberRow = KeyboardLayoutPrefs.qwertyNumberRow(prefs)
            if (mode == "ABC" || japaneseQwerty) {
                renderKeys()
                renderState()
            }
        } else if (key == KeyboardLayoutPrefs.PREF_IDLE_BRAND_BAR) {
            idleBrandBarEnabled = KeyboardLayoutPrefs.idleBrandBarEnabled(prefs)
            renderState()
        } else if (key == FlickSensitivity.PREF_KEY) {
            flickSensitivity = KeyboardLayoutPrefs.flickSensitivity(prefs)
            if ((mode == "あ" && !japaneseQwerty) || mode == "絵文字") {
                renderKeys()
            }
        } else if (key == KeyboardLayoutPrefs.PREF_LEARNING_RESET_EPOCH) {
            syncLearningReset()
        } else if (key == "early_corrections") {
            val slot = correctionSlot()
            worker.execute { engine?.run(NativeEngine.CORRECTION_SLOT, value = slot) }
        }
    }

    private fun screenGeometry(): KeyboardGeometry {
        val cfg = resources.configuration
        val wideKeyLayout = mode == "ABC" || japaneseQwerty || mode == "絵文字" || mode == "記号一覧"
        return KeyboardScreenLayout.compute(
            screenWidthDp = cfg.screenWidthDp,
            screenHeightDp = cfg.screenHeightDp,
            landscapeOrientation = cfg.orientation == Configuration.ORIENTATION_LANDSCAPE,
            oneHandedPref = oneHandedMode,
            compactHardwareBar = compactHardwareBar,
            isWideKeyLayout = wideKeyLayout,
        )
    }

    private fun isCompactVertical(): Boolean = screenGeometry().compactVertical

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun keyDp(baseDp: Int) = dp(KeyboardLayoutPrefs.scaledDp(baseDp, keyboardHeight, isCompactVertical()))
    private fun keyFloatPx(baseDp: Float) = Math.round(
        KeyboardLayoutPrefs.scaledFloat(baseDp, keyboardHeight, isCompactVertical()) *
            resources.displayMetrics.density,
    )

    companion object {
        /** Repairs follow the top candidate (and the literal katakana) on the first page. */
        private const val EARLY_CORRECTION_SLOT = 1
        /** Right after the top candidate and the literal katakana, so it is never scrolled off. */
        private const val PREFIX_SLOT = 2
        /** Cap F6/F7 and あ/ア script-commit learning to 2..16 kana characters (no punctuation/symbols). */
        private const val MIN_SCRIPT_LEARN_LENGTH = 2
        private const val MAX_SCRIPT_LEARN_LENGTH = 16

        internal fun isLearnableScriptReading(reading: String): Boolean =
            reading.length in MIN_SCRIPT_LEARN_LENGTH..MAX_SCRIPT_LEARN_LENGTH &&
                reading.all { it in 'ぁ'..'ゖ' || it in 'ァ'..'ヶ' || it == 'ー' }
    }

    override fun onCreate() {
        super.onCreate()
        palette = KeyboardStyle.palette(this)
        lastDark = palette.isDark
        liveConversion = preferences.getBoolean("live_conversion", true)
        liveAutoCommit = preferences.getBoolean("live_auto_commit", false)
        liveSpeed = LiveSpeed.fromPref(preferences.getString(LiveSpeed.PREF_KEY, LiveSpeed.NORMAL.prefValue))
        keyboardHeight = KeyboardLayoutPrefs.height(preferences)
        oneHandedMode = KeyboardLayoutPrefs.oneHanded(preferences)
        hapticEnabled = KeyboardLayoutPrefs.hapticEnabled(preferences)
        qwertyNumberRow = KeyboardLayoutPrefs.qwertyNumberRow(preferences)
        idleBrandBarEnabled = KeyboardLayoutPrefs.idleBrandBarEnabled(preferences)
        flickSensitivity = KeyboardLayoutPrefs.flickSensitivity(preferences)
        lastResetEpoch = preferences.getLong(KeyboardLayoutPrefs.PREF_LEARNING_RESET_EPOCH, 0L)
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
        preloadEngine()
    }

    private fun syncLearningReset() {
        val epoch = preferences.getLong(KeyboardLayoutPrefs.PREF_LEARNING_RESET_EPOCH, 0L)
        if (epoch == lastResetEpoch) return
        lastResetEpoch = epoch
        nextWords = emptyList()
        nextWordsAnchor = null
        if (!worker.isShutdown) worker.execute { engine?.run(NativeEngine.CLEAR_LEARNING) }
        renderState()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        dismissForgetPopup()
        candidatesExpanded = false
        hardwareTypingActive = false
        refreshTheme(force = false)
        syncHardwareCompactLayout(force = true)
        renderKeys()
        renderState()
    }

    private fun refreshTheme(force: Boolean) {
        val next = KeyboardStyle.palette(this)
        if (!force && lastDark == next.isDark) return
        palette = next
        lastDark = next.isDark
        root?.setBackgroundColor(palette.background)
        expandedCandidatesView?.setBackgroundColor(palette.background)
        applyWindowTheme()
        applyOneHandedLayout()
        renderCandidateHeader()
        renderKeys()
        renderState()
    }

    private fun applyWindowTheme() {
        val imeWindow = window?.window ?: return
        imeWindow.decorView.setBackgroundColor(palette.background)
        imeWindow.isNavigationBarContrastEnforced = false
        val mask = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        val appearance = if (palette.isDark) 0 else mask
        imeWindow.insetsController?.setSystemBarsAppearance(appearance, mask)
    }

    private fun correctionSlot() = if (preferences.getBoolean("early_corrections", true)) EARLY_CORRECTION_SLOT else 0

    /** Worker thread only. */
    private fun nativeEngine(): NativeEngine = engine ?: NativeEngine(this).also {
        engine = it
        it.run(NativeEngine.CORRECTION_SLOT, value = correctionSlot())
    }

    /** Load the dictionary and fault in its hot pages before the first key, off the main thread. */
    private fun preloadEngine() {
        worker.execute {
            if (engine != null) return@execute
            runCatching {
                val started = android.os.SystemClock.elapsedRealtime()
                nativeEngine().apply { run(NativeEngine.PREVIEW, "にほんご", privateMode = true); run(NativeEngine.CLEAR) }
                android.util.Log.i("CommonIME", "Engine preloaded in ${android.os.SystemClock.elapsedRealtime() - started} ms")
            }
        }
    }

    override fun onEvaluateFullscreenMode() = false

    private fun isHardwareKeyboardOnly(): Boolean {
        val hasHard = resources.configuration.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
        if (!hasHard) return false
        val showSoft = runCatching {
            android.provider.Settings.Secure.getInt(contentResolver, "show_ime_with_hard_keyboard", 0) != 0
        }.getOrDefault(false)
        return !showSoft
    }

    private val compactHardwareBar: Boolean
        get() = isHardwareKeyboardOnly() || hardwareTypingActive

    override fun onEvaluateInputViewShown(): Boolean {
        val superShown = super.onEvaluateInputViewShown()
        return superShown || compactHardwareBar
    }

    private fun syncHardwareCompactLayout(force: Boolean = false) {
        val compact = compactHardwareBar
        val changed = force || compact != lastCompactBarMode
        lastCompactBarMode = compact
        if (compact) candidatesExpanded = false
        val hideSoftKeys = (compact && mode != "絵文字" && mode != "記号一覧") || candidatesExpanded
        keys?.visibility = if (hideSoftKeys) View.GONE else View.VISIBLE
        expandedCandidatesView?.visibility = if (candidatesExpanded && !compact) View.VISIBLE else View.GONE
        if (changed) {
            applyOneHandedLayout()
            renderCandidateHeader()
        } else {
            updateHardwareModeBadge()
        }
    }

    private fun updateHardwareModeBadge() {
        val badge = hwModeBadge ?: return
        badge.visibility = if (compactHardwareBar && mode != "絵文字" && mode != "記号一覧") View.VISIBLE else View.GONE
        val isJp = mode == "あ" && !password
        badge.text = if (isJp) "あ" else "ABC"
        badge.setTextColor(if (isJp) palette.accentText else palette.ink)
        badge.background = KeyboardStyle.rippleRounded(
            if (isJp) palette.accentContainer else palette.operation,
            palette.pressed,
            8f * resources.displayMetrics.density,
            palette.divider,
            maxOf(1, (0.75f * resources.displayMetrics.density).toInt()),
        )
    }

    override fun onCreateInputView(): View {
        palette = KeyboardStyle.palette(this)
        lastDark = palette.isDark
        keyboardHeight = KeyboardLayoutPrefs.height(preferences)
        oneHandedMode = KeyboardLayoutPrefs.oneHanded(preferences)
        hapticEnabled = KeyboardLayoutPrefs.hapticEnabled(preferences)
        qwertyNumberRow = KeyboardLayoutPrefs.qwertyNumberRow(preferences)
        applyWindowTheme()
        root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(palette.background)
            // Keys draw their own gaps, so the screen edges stay touchable.
            setPadding(0, 0, 0, dp(3))
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(android.view.WindowInsets.Type.navigationBars())
                val cutouts = insets.getInsets(android.view.WindowInsets.Type.displayCutout())
                view.setPadding(
                    maxOf(bars.left, cutouts.left),
                    0,
                    maxOf(bars.right, cutouts.right),
                    dp(3) + bars.bottom,
                )
                insets
            }
        }
        keyboardColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root!!.addView(keyboardColumn, LinearLayout.LayoutParams(-1, -2))
        renderCandidateHeader()
        keys = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, 0)
        }
        keyboardColumn!!.addView(keys)
        expandedCandidatesView = CandidateExpandedView(this, dp(44)).apply {
            visibility = View.GONE
            setBackgroundColor(palette.background)
        }
        keyboardColumn!!.addView(expandedCandidatesView, LinearLayout.LayoutParams(-1, keyDp(280)))
        applyOneHandedLayout()
        renderKeys()
        renderState()
        return root!!
    }

    private fun applyOneHandedLayout() {
        val container = root ?: return
        val column = keyboardColumn ?: return
        oneHandGutter?.let { container.removeView(it) }
        oneHandGutter = null
        val geometry = screenGeometry()
        val active = geometry.effectiveOneHanded
        if (active == OneHandedMode.OFF) {
            container.gravity = Gravity.CENTER_HORIZONTAL
            val targetWidth = geometry.columnWidthDp?.let { dp(it) } ?: LinearLayout.LayoutParams.MATCH_PARENT
            column.layoutParams = LinearLayout.LayoutParams(
                targetWidth,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            return
        }
        container.gravity = if (active == OneHandedMode.RIGHT) Gravity.END else Gravity.START
        val cappedWidth = geometry.columnWidthDp?.let { dp(it) }
        if (cappedWidth != null) {
            column.layoutParams = LinearLayout.LayoutParams(
                cappedWidth,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        } else {
            column.layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                KeyboardLayoutPrefs.ONE_HANDED_WIDTH_RATIO,
            )
        }
        val gutter = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(8), dp(2), dp(8))
        }
        val expand = OperationKey(
            context = this,
            symbol = "one_hand_expand",
            description = localizedString(R.string.cd_one_hand_expand),
            round = false,
            action = {
                preferences.edit().putString(KeyboardLayoutPrefs.PREF_ONE_HANDED, OneHandedMode.OFF.prefValue).apply()
            },
            palette = palette,
            flat = true,
            hapticEnabled = hapticEnabled,
        )
        val flipTarget = if (active == OneHandedMode.LEFT) OneHandedMode.RIGHT else OneHandedMode.LEFT
        val flip = OperationKey(
            context = this,
            symbol = if (active == OneHandedMode.LEFT) "one_hand_right" else "one_hand_left",
            description = localizedString(if (active == OneHandedMode.LEFT) R.string.cd_one_hand_switch_right else R.string.cd_one_hand_switch_left),
            round = false,
            action = {
                preferences.edit().putString(KeyboardLayoutPrefs.PREF_ONE_HANDED, flipTarget.prefValue).apply()
            },
            palette = palette,
            flat = true,
            hapticEnabled = hapticEnabled,
        )
        gutter.addView(expand, LinearLayout.LayoutParams(dp(44), dp(52)).apply { bottomMargin = dp(12) })
        gutter.addView(flip, LinearLayout.LayoutParams(dp(44), dp(52)))
        oneHandGutter = gutter
        val gutterParams = if (cappedWidth != null) {
            LinearLayout.LayoutParams(dp(56), LinearLayout.LayoutParams.MATCH_PARENT)
        } else {
            LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.MATCH_PARENT,
                1f - KeyboardLayoutPrefs.ONE_HANDED_WIDTH_RATIO,
            )
        }
        if (active == OneHandedMode.RIGHT) container.addView(gutter, 0, gutterParams)
        else container.addView(gutter, gutterParams)
    }

    private fun headerBackground(liveAccent: Boolean = false): LayerDrawable {
        val density = resources.displayMetrics.density
        val bottomLine = maxOf(1, (0.75f * density).toInt())
        val topLine = if (liveAccent) maxOf(2, (2f * density).toInt()) else bottomLine
        val bottomDivider = KeyboardStyle.rounded(palette.divider, 0f)
        val topBar = KeyboardStyle.rounded(if (liveAccent) palette.accent else palette.divider, 0f)
        val fill = KeyboardStyle.rounded(palette.header, 0f)
        return LayerDrawable(arrayOf(bottomDivider, topBar, fill)).apply {
            setLayerInset(1, 0, 0, 0, bottomLine)
            setLayerInset(2, 0, topLine, 0, bottomLine)
        }
    }

    private fun buildIdleBrandBar(): View {
        val density = resources.displayMetrics.density
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(8), 0)
        }
        val ciBadge = TextView(this).apply {
            text = "CI"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(palette.onAccent)
            background = KeyboardStyle.rounded(palette.accent, 6f * density)
            setPadding(dp(6), dp(2), dp(6), dp(2))
        }
        row.addView(ciBadge, LinearLayout.LayoutParams(-2, dp(22)).apply { marginEnd = dp(6) })

        val langLabel = TextView(this).apply {
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            includeFontPadding = false
            setTextColor(palette.ink)
        }
        idleLangLabel = langLabel
        row.addView(langLabel, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(4) })

        val modeTag = TextView(this).apply {
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.06f
            includeFontPadding = false
            setTextColor(palette.accentText)
            background = KeyboardStyle.rounded(palette.accentContainer, 5f * density)
            setPadding(dp(5), dp(2), dp(5), dp(2))
        }
        idleModeTag = modeTag
        row.addView(modeTag, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })

        fun quickChip(onClick: () -> Unit): TextView = TextView(this).apply {
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isSingleLine = true
            isClickable = true
            isFocusable = true
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener {
                if (hapticEnabled) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
        }

        val layoutChip = quickChip {
            val next = if (japaneseLayout == "qwerty") "flick" else "qwerty"
            preferences.edit().putString("japanese_layout", next).apply()
            KeyboardSubtype.sync(this)
        }
        idleLayoutChip = layoutChip
        row.addView(layoutChip, LinearLayout.LayoutParams(-2, dp(28)).apply { marginEnd = dp(6) })

        val oneHandChip = quickChip {
            val next = when (oneHandedMode) {
                OneHandedMode.OFF -> OneHandedMode.RIGHT
                OneHandedMode.RIGHT -> OneHandedMode.LEFT
                OneHandedMode.LEFT -> OneHandedMode.OFF
            }
            preferences.edit().putString(KeyboardLayoutPrefs.PREF_ONE_HANDED, next.prefValue).apply()
        }
        idleOneHandChip = oneHandChip
        row.addView(oneHandChip, LinearLayout.LayoutParams(-2, dp(28)))

        return android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row, FrameLayout.LayoutParams(-2, -1))
        }
    }

    private fun updateIdleBrandBar() {
        val density = resources.displayMetrics.density
        val isJapanese = mode == "あ" && !password
        val isSymbols = mode == "123" || mode == "記号" || mode == "記号一覧" || mode == "テンキー"
        idleLangLabel?.text = when {
            isJapanese -> localizedString(R.string.idle_lang_japanese)
            isSymbols -> localizedString(R.string.idle_lang_symbols)
            else -> localizedString(R.string.idle_lang_english)
        }
        idleModeTag?.apply {
            visibility = if (isJapanese && liveConversion) View.VISIBLE else View.GONE
            text = "LIVE"
        }
        idleLayoutChip?.apply {
            visibility = if (isJapanese) View.VISIBLE else View.GONE
            text = localizedString(if (japaneseLayout == "qwerty") R.string.idle_switch_to_flick else R.string.idle_switch_to_qwerty)
            setTextColor(palette.ink)
            background = KeyboardStyle.rippleRounded(
                fillColor = palette.candidateSurface,
                rippleColor = palette.pressed,
                radiusPx = 14f * density,
                strokeColor = palette.candidateBorder,
                strokeWidthPx = maxOf(1, (0.75f * density).toInt()),
            )
        }
        val portrait = !isCompactVertical()
        idleOneHandChip?.apply {
            visibility = if (portrait) View.VISIBLE else View.GONE
            val active = oneHandedMode != OneHandedMode.OFF
            text = when (oneHandedMode) {
                OneHandedMode.OFF -> localizedString(R.string.idle_one_handed_off)
                OneHandedMode.LEFT -> localizedString(R.string.idle_one_handed_left)
                OneHandedMode.RIGHT -> localizedString(R.string.idle_one_handed_right)
            }
            setTextColor(if (active) palette.accentText else palette.muted)
            background = KeyboardStyle.rippleRounded(
                fillColor = if (active) palette.accentContainer else palette.candidateSurface,
                rippleColor = palette.pressed,
                radiusPx = 14f * density,
                strokeColor = if (active) palette.languageBorder else palette.candidateBorder,
                strokeWidthPx = maxOf(1, (0.75f * density).toInt()),
            )
        }
    }

    private fun renderCandidateHeader() {
        val container = keyboardColumn ?: return
        keyboardHeader?.let { container.removeView(it) }
        val compactVertical = isCompactVertical()
        val compact = compactHardwareBar
        val rows = if (compact) 1 else preferences.getInt("candidate_rows", 2).coerceIn(1, 2)
        shownCandidates = emptyList()
        shownSelected = -1
        lastHeaderLiveAccent = null
        val header = LinearLayout(this).apply {
            background = headerBackground(liveAccent = false)
            gravity = Gravity.CENTER_VERTICAL
        }
        keyboardHeader = header
        val candidateHeight = dp(if (compactVertical || compact) 40 else 44)
        val badge = TextView(this).apply {
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minWidth = dp(40)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            setOnClickListener {
                changeMode(if (mode == "あ") "ABC" else "あ")
            }
        }
        hwModeBadge = badge
        header.addView(badge, LinearLayout.LayoutParams(-2, dp(30)).apply { setMargins(dp(6), 0, dp(4), 0) })
        updateHardwareModeBadge()
        val boundaryGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        val boundaryButtons = LinearLayout(this).apply {
            orientation = if (rows == 2) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        }
        val shorten = OperationKey(this, "shorten", localizedString(R.string.cd_segment_shorten), false, { adjustSegmentBoundary(-1) }, palette = palette, flat = true, hapticEnabled = hapticEnabled)
        val lengthen = OperationKey(this, "lengthen", localizedString(R.string.cd_segment_lengthen), false, { adjustSegmentBoundary(1) }, palette = palette, flat = true, hapticEnabled = hapticEnabled)
        listOf(shorten, lengthen).forEach {
            boundaryButtons.addView(it, LinearLayout.LayoutParams(dp(38), candidateHeight))
        }
        boundaryGroup.addView(boundaryButtons, LinearLayout.LayoutParams(dp(if (rows == 2) 38 else 76), -1))
        val leftSep = View(this).apply { setBackgroundColor(palette.divider) }
        boundaryGroup.addView(
            leftSep,
            LinearLayout.LayoutParams(maxOf(1, (0.75f * resources.displayMetrics.density).toInt()), -1).apply {
                setMargins(0, dp(8), 0, dp(8))
            },
        )
        boundaryControls = boundaryGroup
        header.addView(boundaryGroup, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, -1))
        val scriptGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        val scriptButtons = LinearLayout(this).apply {
            orientation = if (rows == 2) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        }
        val toHira = OperationKey(
            context = this,
            symbol = "あ",
            description = localizedString(R.string.cd_commit_hiragana),
            round = false,
            action = { commitAsScript(katakana = false) },
            character = true,
            fontSize = 15.5f,
            palette = palette,
            flat = true,
            hapticEnabled = hapticEnabled,
        )
        val toKata = OperationKey(
            context = this,
            symbol = "ア",
            description = localizedString(R.string.cd_commit_katakana),
            round = false,
            action = { commitAsScript(katakana = true) },
            character = true,
            fontSize = 15.5f,
            palette = palette,
            flat = true,
            hapticEnabled = hapticEnabled,
        )
        listOf(toHira, toKata).forEach {
            scriptButtons.addView(it, LinearLayout.LayoutParams(dp(38), candidateHeight))
        }
        scriptGroup.addView(scriptButtons, LinearLayout.LayoutParams(dp(if (rows == 2) 38 else 76), -1))
        val scriptSep = View(this).apply { setBackgroundColor(palette.divider) }
        scriptGroup.addView(
            scriptSep,
            LinearLayout.LayoutParams(maxOf(1, (0.75f * resources.displayMetrics.density).toInt()), -1).apply {
                setMargins(0, dp(8), 0, dp(8))
            },
        )
        scriptControls = scriptGroup
        header.addView(scriptGroup, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, -1))
        val content = FrameLayout(this)
        status = TextView(this).apply {
            textSize = 13.5f
            gravity = android.view.Gravity.CENTER_VERTICAL
            setTextColor(palette.muted)
            setPadding(dp(12), 0, 0, 0)
        }
        content.addView(status, FrameLayout.LayoutParams(-1, -1))
        val brandBar = buildIdleBrandBar()
        idleBrandBar = brandBar
        content.addView(brandBar, FrameLayout.LayoutParams(-1, -1))
        candidates = CandidateStrip(this, candidateHeight, rows, fadeColor = palette.header).apply {
            setPadding(dp(4), 0, dp(2), 0)
            clipToPadding = false
        }
        content.addView(candidates, FrameLayout.LayoutParams(-1, -1))
        header.addView(content, LinearLayout.LayoutParams(0, -1, 1f))

        val expandBtn = OperationKey(
            context = this,
            symbol = if (candidatesExpanded) "expand_up" else "expand_down",
            description = localizedString(if (candidatesExpanded) R.string.cd_collapse_candidates else R.string.cd_expand_candidates),
            round = false,
            action = { setCandidatesExpanded(!candidatesExpanded) },
            palette = palette,
            flat = true,
            hapticEnabled = hapticEnabled,
        ).apply {
            visibility = View.GONE
        }
        expandCandidatesKey = expandBtn
        header.addView(expandBtn, LinearLayout.LayoutParams(dp(36), -1))

        val sep = View(this).apply { setBackgroundColor(palette.divider) }
        header.addView(
            sep,
            LinearLayout.LayoutParams(maxOf(1, (0.75f * resources.displayMetrics.density).toInt()), -1).apply {
                setMargins(0, dp(8), 0, dp(8))
            },
        )

        val controls = LinearLayout(this).apply {
            orientation = if (rows == 2) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        }
        val settings = OperationKey(this, "settings", localizedString(R.string.cd_open_settings), false, ::openSettings, palette = palette, flat = true, hapticEnabled = hapticEnabled)
        val emoji = OperationKey(this, "emoji", localizedString(R.string.cd_open_emoji), false, { changeMode("絵文字") }, palette = palette, flat = true, hapticEnabled = hapticEnabled)
        val buttons = if (rows == 2) listOf(settings, emoji) else listOf(emoji, settings)
        buttons.forEach { controls.addView(it, LinearLayout.LayoutParams(dp(44), candidateHeight)) }
        header.addView(controls, LinearLayout.LayoutParams(dp(if (rows == 2) 44 else 88), -1))
        container.addView(header, 0, LinearLayout.LayoutParams(-1, candidateHeight * rows))
        header.visibility = if (mode == "絵文字" || mode == "記号一覧") View.GONE else View.VISIBLE
        renderState()
        root?.requestApplyInsets()
    }

    private fun setCandidatesExpanded(expanded: Boolean) {
        val target = expanded && !compactHardwareBar && shownCandidates.isNotEmpty()
        if (candidatesExpanded == target) return
        candidatesExpanded = target
        expandCandidatesKey?.apply {
            symbol = if (target) "expand_up" else "expand_down"
            contentDescription = localizedString(if (target) R.string.cd_collapse_candidates else R.string.cd_expand_candidates)
        }
        val expandedView = expandedCandidatesView
        if (expandedView != null) {
            if (target) {
                val measuredKeysHeight = keys?.height?.takeIf { it > 0 }
                    ?: keyDp(if (isCompactVertical()) 184 else 280)
                if (expandedView.layoutParams?.height != measuredKeysHeight) {
                    expandedView.layoutParams = LinearLayout.LayoutParams(-1, measuredKeysHeight)
                }
                expandedView.setBackgroundColor(palette.background)
                populateExpandedCandidates()
                keys?.visibility = View.GONE
                expandedView.visibility = View.VISIBLE
            } else {
                expandedView.visibility = View.GONE
                keys?.visibility = if (compactHardwareBar && mode != "絵文字" && mode != "記号一覧") View.GONE else View.VISIBLE
            }
        }
    }

    private fun populateExpandedCandidates() {
        val expandedView = expandedCandidatesView ?: return
        val showingNext = reading.isEmpty() && nextWords.isNotEmpty()
        expandedView.showCandidates(buildCandidateButtons(shownCandidates, shownSelected, showingNext))
    }

    override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        preloadEngine()
        syncLearningReset()
        consumedHardwareKeys.clear()
        hardwareTypingActive = false
        reset()
        password = InputModePolicy.isPassword(attribute.inputType)
        privateMode = password || attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0 || !preferences.getBoolean("learning", true)
        val savedMode = preferences.getString("mode", "あ") ?: "あ"
        mode = InputModePolicy.initialMode(attribute.inputType, savedMode)
        languageMode = if (mode == "あ" || mode == "ABC") mode
        else if (password) "ABC" else savedMode
        shift.reset()
        japaneseLayout = preferences.getString("japanese_layout", "flick") ?: "flick"
        liveConversion = preferences.getBoolean("live_conversion", true)
        liveAutoCommit = preferences.getBoolean("live_auto_commit", false)
        liveSpeed = LiveSpeed.fromPref(preferences.getString(LiveSpeed.PREF_KEY, LiveSpeed.NORMAL.prefValue))
        renderKeys()
        renderState()
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        preloadEngine()
        syncKeyboardSubtype()
        val layout = preferences.getString("japanese_layout", "flick") ?: "flick"
        if (layout != japaneseLayout) {
            commit()
            japaneseLayout = layout
        }
        val live = preferences.getBoolean("live_conversion", true)
        if (live != liveConversion) {
            commit()
            liveConversion = live
        }
        liveAutoCommit = preferences.getBoolean("live_auto_commit", false)
        liveSpeed = LiveSpeed.fromPref(preferences.getString(LiveSpeed.PREF_KEY, LiveSpeed.NORMAL.prefValue))
        keyboardHeight = KeyboardLayoutPrefs.height(preferences)
        val nextOneHanded = KeyboardLayoutPrefs.oneHanded(preferences)
        val nextHaptic = KeyboardLayoutPrefs.hapticEnabled(preferences)
        val layoutChanged = nextOneHanded != oneHandedMode || nextHaptic != hapticEnabled
        oneHandedMode = nextOneHanded
        hapticEnabled = nextHaptic
        qwertyNumberRow = KeyboardLayoutPrefs.qwertyNumberRow(preferences)
        idleBrandBarEnabled = KeyboardLayoutPrefs.idleBrandBarEnabled(preferences)
        flickSensitivity = KeyboardLayoutPrefs.flickSensitivity(preferences)
        syncLearningReset()
        val next = KeyboardStyle.palette(this)
        if (lastDark != next.isDark) {
            refreshTheme(force = true)
        } else {
            applyWindowTheme()
            if (layoutChanged) {
                applyOneHandedLayout()
                renderCandidateHeader()
            }
            syncHardwareCompactLayout()
            renderKeys()
            renderState()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        if (finishingInput) hardwareTypingActive = false
    }

    private fun syncKeyboardSubtype() {
        val subtype = KeyboardSubtype.sync(this) ?: return
        if (android.provider.Settings.Secure.getString(
                contentResolver,
                android.provider.Settings.Secure.DEFAULT_INPUT_METHOD,
            ) != KeyboardSubtype.imeId(this)
        ) return
        if (getSystemService(InputMethodManager::class.java).currentInputMethodSubtype != subtype) {
            switchInputMethod(KeyboardSubtype.imeId(this), subtype)
        }
    }

    override fun onFinishInput() {
        consumedHardwareKeys.clear()
        hardwareTypingActive = false
        reset()
        super.onFinishInput()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.isSystem) return super.onKeyDown(keyCode, event)
        val selecting = converting || (liveActive && liveEditing)
        val action = HardwareKeyHandler.resolve(
            keyCode = keyCode,
            unicodeChar = event.unicodeChar,
            ctrl = event.isCtrlPressed,
            alt = event.isAltPressed,
            meta = event.isMetaPressed,
            shift = event.isShiftPressed,
            japaneseMode = mode == "あ",
            password = password,
            hasComposing = reading.isNotEmpty(),
            selectingCandidate = selecting,
        )
        if (action == HardwareKeyAction.PassThrough) {
            return super.onKeyDown(keyCode, event)
        }
        consumedHardwareKeys.add(keyCode)
        if (!isInputViewShown) {
            hardwareTypingActive = true
            syncHardwareCompactLayout()
            requestShowSelf(0)
        }
        when (action) {
            HardwareKeyAction.ToggleLanguage -> changeMode(if (mode == "あ") "ABC" else "あ")
            HardwareKeyAction.SwitchToJapanese -> if (mode != "あ") changeMode("あ")
            HardwareKeyAction.SwitchToEnglish -> if (mode != "ABC") changeMode("ABC")
            is HardwareKeyAction.InputText -> append(action.text, forceRomaji = true)
            HardwareKeyAction.CommitFullWidthSpace -> spaceOrConvert()
            HardwareKeyAction.CommitHalfWidthSpace -> {
                lastAutoCommitted = null
                clearNextWords()
                currentInputConnection?.commitText(" ", 1)
            }
            is HardwareKeyAction.StepCandidate -> stepCandidate(action.direction)
            is HardwareKeyAction.SelectCandidate -> selectDisplayedCandidate(action.index)
            HardwareKeyAction.Commit -> enter()
            HardwareKeyAction.Backspace -> delete()
            HardwareKeyAction.Cancel -> cancelComposition()
            is HardwareKeyAction.MoveSegment -> moveCursor(action.direction)
            is HardwareKeyAction.ResizeSegment -> adjustSegmentBoundary(action.direction)
            HardwareKeyAction.CommitHiragana -> commitAsScript(katakana = false)
            HardwareKeyAction.CommitKatakana -> commitAsScript(katakana = true)
            HardwareKeyAction.PassThrough -> return false
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (consumedHardwareKeys.remove(keyCode)) return true
        return super.onKeyUp(keyCode, event)
    }

    override fun onDestroy() {
        dismissForgetPopup()
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        generation++
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
        if (!worker.isShutdown) {
            worker.execute { engine?.close(); engine = null }
            worker.shutdown()
        }
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (reading.isNotEmpty() && (candidatesStart < 0 ||
                newSelStart !in candidatesStart..candidatesEnd || newSelEnd !in candidatesStart..candidatesEnd)
        ) {
            currentInputConnection?.finishComposingText()
            reset()
        } else if (reading.isEmpty()) {
            if (newSelStart != newSelEnd) lastAutoCommitted = null
            if (nextWords.isNotEmpty() &&
                (newSelStart != newSelEnd || nextWordsAnchor?.let { it != newSelStart } == true)
            ) {
                // The caret moved away from the committed text the suggestions continue.
                clearNextWords()
            }
        }
    }

    private fun clearNextWords() {
        if (nextWords.isEmpty() && nextWordsAnchor == null) return
        generation++
        nextWords = emptyList()
        nextWordsAnchor = null
        renderState()
    }

    private fun currentLineBeforeCursor(
        ic: android.view.inputmethod.InputConnection? = currentInputConnection,
        maxChars: Int = 128,
        privacy: Boolean = privateMode,
    ): String = if (privacy) "" else ic?.getTextBeforeCursor(maxChars, 0)
        ?.toString()
        ?.substringAfterLast('\n')
        ?.substringAfterLast('\r')
        .orEmpty()

    /** Suggest likely next words for the text just committed; only ranks, never stores it. */
    private fun suggestNext() {
        nextWords = emptyList()
        nextWordsAnchor = null
        if (mode != "あ" || password || privateMode || reading.isNotEmpty() ||
            !preferences.getBoolean("next_word", true)
        ) return
        val ic = currentInputConnection ?: return
        val context = currentLineBeforeCursor(ic, maxChars = 64)
        if (context.isBlank()) return
        val token = ++generation
        val anchor = ic.getExtractedText(ExtractedTextRequest().apply { hintMaxChars = 1 }, 0)
            ?.takeIf { it.selectionStart == it.selectionEnd }?.let { it.startOffset + it.selectionStart }
        worker.execute {
            if (token != generation) return@execute
            val words = runCatching { nativeEngine().run(NativeEngine.NEXT_WORD, context = context).candidates }
                .getOrDefault(emptyList())
            main.post {
                if (token != generation || reading.isNotEmpty() || ic !== currentInputConnection) return@post
                nextWords = words
                nextWordsAnchor = anchor
                renderState()
            }
        }
    }

    private fun commitNextWord(index: Int) {
        val word = nextWords.getOrNull(index) ?: return
        val ic = currentInputConnection ?: return
        lastAutoCommitted = null
        nextWords = emptyList()
        if (ic.commitText(word.text, 1)) suggestNext() else renderState()
    }

    private fun dismissForgetPopup() {
        forgetPopup?.dismiss()
        forgetPopup = null
    }

    private fun reset() {
        dismissForgetPopup()
        if (candidatesExpanded) setCandidatesExpanded(false)
        generation++
        main.removeCallbacks(liveTimer)
        previewPending = false
        livePending = false
        livePendingForce = false
        livePendingApply = false
        liveConvertedReading = ""
        livePreviewReading = ""
        livePreviewResult = null
        liveEditing = false
        liveSegmented = false
        lastAutoCommitted = null
        readingHistory.clear()
        composition.clear()
        composingStart = null
        preceding = ""
        state = null
        converting = false
        busy = false
        prefixCandidates = emptyList()
        joinedPart = null
        nextWords = emptyList()
        nextWordsAnchor = null
        if (!worker.isShutdown) worker.execute { engine?.run(NativeEngine.CLEAR) }
        renderState()
    }

    private fun letterLabel(ch: Char) =
        if (ch == '-' && japaneseQwerty) "ー" else if (shift.capital) ch.uppercase() else ch.toString()

    private fun refreshShift() {
        shiftKey?.let {
            it.symbol = shift.symbol
            it.contentDescription = shift.description
        }
        letterKeys.forEach { (key, ch) ->
            key.symbol = letterLabel(ch)
            key.contentDescription = key.symbol
        }
    }

    private fun consumeShift() {
        if (shift.consume()) refreshShift()
    }

    private fun append(text: String, forceRomaji: Boolean = false) {
        consumeShift()
        if (candidatesExpanded) setCandidatesExpanded(false)
        lastAutoCommitted = null
        val ic = currentInputConnection ?: return
        if (!liveActive && converting) commit(partial = true)
        if (mode != "あ" || password) {
            ic.commitText(text, 1)
            return
        }
        val useRomaji = forceRomaji || japaneseQwerty
        if (reading.isEmpty()) preceding = currentLineBeforeCursor(ic)
        // Keep conversion work bounded, committing the existing reading before continuing.
        if (reading.length >= 96) {
            commit(suggestAfter = false)
            preceding = currentLineBeforeCursor(ic)
        }
        if (liveActive) {
            liveEditing = false
            if (liveSegmented && state?.segments?.any { it.locked } != true) {
                liveSegmented = false
            }
            rememberReading()
            composition.append(text, useRomaji)
            updateLiveReading(forceConvert = false)
            return
        }
        rememberReading()
        composition.append(text, useRomaji)
        updateReading()
    }

    private fun publishLiveComposition() {
        val currentState = state
        val finalized = composition.finalized
        val committedPrefix = LiveTrigger.splitCommittedPrefix(reading).first
        val display = if (currentState != null && liveConvertedReading.isNotEmpty() && liveConvertedReading == finalized) {
            currentState.text
        } else {
            LiveTrigger.buildDisplayText(
                reading,
                liveConvertedReading,
                currentState?.text,
                currentState?.segments.orEmpty(),
            )
        }
        val marked = SpannableString(display)
        val matchesLive = liveConvertedReading.isNotEmpty() &&
            (liveConvertedReading == finalized || committedPrefix.startsWith(liveConvertedReading))
        if (currentState != null && matchesLive && liveSegmented &&
            (currentState.segmentCount > 1 || liveEditing) &&
            currentState.end > currentState.start && currentState.end <= marked.length
        ) {
            marked.setSpan(
                BackgroundColorSpan(palette.composingHighlight),
                currentState.start,
                currentState.end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
        publishComposition(marked, marked.length)
    }

    private fun hasMatchingLeadingSegment(
        committedPrefix: String,
        convertedReading: String,
        segments: List<LiveSegment>,
    ): Boolean {
        val first = segments.firstOrNull() ?: return false
        return first.readingStart == 0 &&
            first.readingEnd in 1..committedPrefix.length &&
            first.readingEnd <= convertedReading.length &&
            committedPrefix.substring(0, first.readingEnd) == convertedReading.substring(0, first.readingEnd)
    }

    private fun updateLiveReading(forceConvert: Boolean, fromDelete: Boolean = false) {
        main.removeCallbacks(liveTimer)
        busy = false
        converting = false
        nextWords = emptyList()
        nextWordsAnchor = null
        if (reading.isEmpty()) {
            generation++
            livePending = false
            livePendingForce = false
            livePendingApply = false
            liveConvertedReading = ""
            livePreviewReading = ""
            livePreviewResult = null
            liveEditing = false
            liveSegmented = false
            prefixCandidates = emptyList()
            state = null
            publishComposition("", 0)
            currentInputConnection?.finishComposingText()
            composingStart = null
            worker.execute { engine?.run(NativeEngine.CLEAR) }
            renderState()
            return
        }
        val (committedPrefix, _) = LiveTrigger.splitCommittedPrefix(reading)
        if (committedPrefix.isEmpty()) {
            generation++
            livePending = false
            livePendingForce = false
            livePendingApply = false
            liveConvertedReading = ""
            livePreviewReading = ""
            livePreviewResult = null
            prefixCandidates = emptyList()
            state = null
            publishLiveComposition()
            renderState()
            return
        }
        val keepLeading = liveConvertedReading.isNotEmpty() &&
            hasMatchingLeadingSegment(committedPrefix, liveConvertedReading, state?.segments.orEmpty())
        if (liveConvertedReading.isNotEmpty() &&
            !committedPrefix.startsWith(liveConvertedReading) &&
            !keepLeading
        ) {
            liveConvertedReading = ""
            prefixCandidates = emptyList()
            state = null
        }
        if (livePreviewReading != committedPrefix) {
            prefixCandidates = emptyList()
        }
        publishLiveComposition()
        renderState()
        if (forceConvert || LiveTrigger.shouldTriggerNow(liveConvertedReading, committedPrefix, fromDelete, liveSpeed)) {
            applyOrRequestLive(forceFinalized = forceConvert)
        } else if (committedPrefix != liveConvertedReading) {
            main.postDelayed(liveTimer, LiveTrigger.delayFor(committedPrefix, fromDelete, liveSpeed))
            if (!liveSegmented && livePreviewReading != committedPrefix) {
                requestLive(forceFinalized = false, applyToComposition = false)
            }
        }
    }

    /** Applies an already-computed preview result in 0ms if ready, otherwise runs live conversion. */
    private fun applyOrRequestLive(forceFinalized: Boolean) {
        if (!liveActive || reading.isEmpty()) return
        val targetReading = if (forceFinalized) composition.finalized
        else LiveTrigger.splitCommittedPrefix(reading).first
        if (targetReading.isEmpty()) return
        val cached = livePreviewResult
        if (!liveSegmented && cached != null && livePreviewReading == targetReading) {
            main.removeCallbacks(liveTimer)
            state = cached
            liveConvertedReading = targetReading
            publishLiveComposition()
            renderState()
            if (!liveRunning && !livePending && !busy) {
                maybeAutoCommitLive(cached, targetReading)
            }
            return
        }
        requestLive(forceFinalized = forceFinalized, applyToComposition = true)
    }

    private fun maybeAutoCommitLive(result: ConversionState, targetReading: String) {
        if (!liveActive || !liveAutoCommit || liveEditing || liveRunning || livePending || busy) return
        if (reading.isEmpty()) return
        // Case 1: sentence-ending punctuation (。！？．) commits the whole sentence once converted.
        if (targetReading == composition.finalized &&
            targetReading.isNotEmpty() &&
            LiveTrigger.isSentenceEndPunctuation(targetReading.last())
        ) {
            val undoEntry = targetReading to result.text
            commitLive(asyncFinalize = false, suggestAfter = false)
            if (reading.isEmpty()) {
                lastAutoCommitted = undoEntry
                renderState()
            }
            return
        }
        // Case 2: long clause (>6 segments) commits leading segments and keeps the tail live.
        if (result.segments.size <= LiveTrigger.AUTO_COMMIT_MAX_SEGMENTS) return
        val commitCount = result.segments.size - LiveTrigger.AUTO_COMMIT_KEEP_SEGMENTS
        val leading = result.segments.take(commitCount)
        val prefixText = leading.joinToString("") { it.text }
        val prefixReadingLen = leading.lastOrNull()?.readingEnd ?: return
        if (prefixText.isEmpty() ||
            prefixReadingLen !in 1 until targetReading.length ||
            !reading.startsWith(targetReading)
        ) return
        val remainder = reading.substring(prefixReadingLen)
        val nextConvertedReading = targetReading.substring(prefixReadingLen)
        val trailingSegments = result.segments.drop(commitCount)
        val nextConvertedText = trailingSegments.joinToString("") { it.text }
        val nextSegments = trailingSegments.map {
            LiveSegment(it.readingStart - prefixReadingLen, it.readingEnd - prefixReadingLen, it.text, it.locked)
        }
        val ic = currentInputConnection ?: return
        val privacy = privateMode
        val wasSegmented = liveSegmented
        ic.beginBatchEdit()
        if (!ic.commitText(prefixText, 1)) {
            ic.endBatchEdit()
            return
        }
        generation++
        main.removeCallbacks(liveTimer)
        livePending = false
        livePendingForce = false
        livePendingApply = false
        liveEditing = false
        liveSegmented = false
        lastAutoCommitted = null
        prefixCandidates = emptyList()
        livePreviewReading = ""
        livePreviewResult = null
        readingHistory.clear()
        composingStart = null
        preceding = if (privacy) "" else (preceding + prefixText).takeLast(128).substringAfterLast('\n').substringAfterLast('\r')
        composition.restore(remainder)
        liveConvertedReading = nextConvertedReading
        state = ConversionState(
            text = nextConvertedText,
            segment = 0,
            segmentCount = 1,
            start = 0,
            end = 0,
            selected = -1,
            filter = 0,
            candidates = result.candidates,
            segments = nextSegments,
        )
        publishLiveComposition()
        ic.endBatchEdit()
        renderState()
        worker.execute {
            if (wasSegmented && !privacy) engine?.run(NativeEngine.LIVE_LEARN_LEADING, value = commitCount, privateMode = false)
            engine?.run(NativeEngine.CLEAR)
        }
        requestLive(forceFinalized = false)
    }

    private fun requestLive(
        forceFinalized: Boolean,
        afterAction: Int = -1,
        afterValue: Int = -1,
        enterSegmented: Boolean = false,
        enterWholeSession: Boolean = false,
        applyToComposition: Boolean = true,
    ) {
        if (!liveActive || reading.isEmpty()) return
        val isBackgroundLive = afterAction < 0 && !enterSegmented && !enterWholeSession
        if (isBackgroundLive && liveRunning) {
            livePending = true
            livePendingForce = livePendingForce || forceFinalized
            livePendingApply = livePendingApply || applyToComposition
            return
        }
        if (!isBackgroundLive && busy) return
        if (applyToComposition) main.removeCallbacks(liveTimer)
        livePending = false
        livePendingForce = false
        livePendingApply = false
        val targetReading = if (forceFinalized) composition.finalized
        else LiveTrigger.splitCommittedPrefix(reading).first
        if (targetReading.isEmpty()) return
        val connection = currentInputConnection ?: return
        val context = preceding
        val privacy = privateMode
        val raw = composition.raw
        val useWhole = !liveSegmented && !enterSegmented && !enterWholeSession && afterAction < 0
        val needUpdate = enterSegmented || afterAction < 0 || liveConvertedReading != targetReading || state == null
        val token = ++generation
        if (isBackgroundLive) liveRunning = true else busy = true
        val liveDone = {
            if (isBackgroundLive) {
                liveRunning = false
                if (livePending) {
                    val nextForce = livePendingForce
                    val nextApply = livePendingApply
                    livePending = false
                    livePendingForce = false
                    livePendingApply = false
                    requestLive(forceFinalized = nextForce, applyToComposition = nextApply)
                }
            }
        }
        worker.execute {
            if (token != generation) {
                main.post(liveDone)
                return@execute
            }
            try {
                val native = nativeEngine()
                var result: ConversionState? = null
                if (useWhole) {
                    result = native.run(NativeEngine.LIVE_WHOLE, targetReading, context, privateMode = privacy, romaji = raw)
                } else if (enterWholeSession) {
                    result = native.run(NativeEngine.BEGIN, targetReading, context, value = 0, privateMode = privacy, romaji = raw)
                    if (afterAction >= 0) {
                        result = native.run(afterAction, targetReading, context, value = afterValue, privateMode = privacy, romaji = raw)
                    }
                } else {
                    if (needUpdate) {
                        result = native.run(NativeEngine.LIVE_UPDATE, targetReading, context, value = 1, privateMode = privacy)
                    }
                    if (afterAction >= 0) {
                        result = native.run(afterAction, targetReading, context, value = afterValue, privateMode = privacy)
                    }
                }
                val rawResult = result
                val finalResult = if (useWhole && rawResult != null) {
                    val exactUser = UserDictionary.exactMatches(userDictionary.entries(), targetReading).firstOrNull()
                    if (exactUser != null) {
                        rawResult.copy(
                            text = exactUser.text,
                            start = 0,
                            end = exactUser.text.length,
                            segments = listOf(LiveSegment(0, targetReading.length, exactUser.text, false)),
                        )
                    } else rawResult
                } else rawResult
                main.post {
                    if (token != generation || connection !== currentInputConnection || finalResult == null) {
                        if (!isBackgroundLive) busy = false
                        liveDone()
                        return@post
                    }
                    busy = false
                    if (useWhole) {
                        livePreviewResult = finalResult
                        livePreviewReading = targetReading
                    } else {
                        livePreviewResult = null
                        livePreviewReading = ""
                    }
                    prefixCandidates = emptyList()
                    if (applyToComposition || !useWhole) {
                        state = finalResult
                        liveConvertedReading = targetReading
                        publishLiveComposition()
                    }
                    renderState()
                    val shouldCheckAutoCommit = isBackgroundLive && applyToComposition && !livePending
                    liveDone()
                    if (shouldCheckAutoCommit) maybeAutoCommitLive(finalResult, targetReading)
                }
                if (useWhole && token == generation && finalResult != null) {
                    val prefixes = native.run(NativeEngine.PREFIXES, targetReading, context, privateMode = privacy).candidates
                    if (prefixes.isNotEmpty() && token == generation) {
                        main.post {
                            if (token == generation && connection === currentInputConnection &&
                                livePreviewReading == targetReading
                            ) {
                                prefixCandidates = prefixes
                                renderState()
                            }
                        }
                    }
                }
            } catch (error: Exception) {
                main.post {
                    if (token == generation) {
                        busy = false
                        status?.text = localizedString(R.string.status_engine_error)
                    }
                    liveDone()
                }
            }
        }
    }

    /** Commits a tapped whole-reading candidate in live mode, learning the explicit choice. */
    private fun commitLiveCandidate(ordinaryIndex: Int, candidate: Candidate, targetOverride: String = liveConvertedReading) {
        val ic = currentInputConnection ?: return
        val target = targetOverride
        if (target.isEmpty() || busy) return
        val remainder = if (reading.startsWith(target)) reading.substring(target.length) else ""
        val privacy = privateMode
        val context = preceding
        val raw = composition.raw
        val joined = joinedPart?.takeIf { remainder.isEmpty() && target == joinedRest }
        ic.beginBatchEdit()
        if (!ic.commitText(candidate.text, 1)) {
            ic.endBatchEdit()
            return
        }
        if (!privacy) {
            worker.execute {
                val native = nativeEngine()
                native.run(NativeEngine.BEGIN, target, context, value = ordinaryIndex, privateMode = false, romaji = raw)
                native.run(NativeEngine.LEARN, privateMode = false)
                if (joined != null) {
                    val (partReading, partText) = joined
                    native.run(NativeEngine.LEARN_JOINED, partReading + target, partText + candidate.text)
                }
                native.run(NativeEngine.CLEAR)
            }
        }
        reset()
        if (remainder.isNotEmpty()) {
            preceding = currentLineBeforeCursor(ic, privacy = privacy)
            composition.restore(remainder)
            updateLiveReading(forceConvert = false)
        }
        ic.endBatchEdit()
        if (remainder.isEmpty()) suggestNext()
    }

    /** Commits a leading-part candidate (e.g. 日高… for ひだかや) and keeps the rest live. */
    private fun commitPrefixLive(candidate: Candidate) {
        val ic = currentInputConnection ?: return
        val part = candidate.correctedReading
        if (busy || part.isEmpty() || !composition.finalized.startsWith(part)) return
        val rest = if (reading.startsWith(part)) reading.substring(part.length) else composition.finalized.substring(part.length)
        ic.beginBatchEdit()
        if (!ic.commitText(candidate.text, 1)) {
            ic.endBatchEdit()
            return
        }
        reset()
        val endsWithClauseParticle = candidate.text.lastOrNull()?.let { it in "はがをにでとものへて" } == true
        preceding = if (endsWithClauseParticle) "" else currentLineBeforeCursor(ic)
        composition.restore(rest)
        updateLiveReading(forceConvert = true)
        ic.endBatchEdit()
        joinedPart = part to candidate.text
        joinedRest = rest
    }

    private fun commitLive(asyncFinalize: Boolean, suggestAfter: Boolean = true) {
        if (reading.isEmpty()) return
        val ic = currentInputConnection ?: return
        main.removeCallbacks(liveTimer)
        livePending = false
        livePendingForce = false
        val finalized = composition.finalized
        if (finalized.isEmpty()) {
            reset()
            return
        }
        val segmented = liveSegmented
        val cachedPreview = if (!segmented && livePreviewReading == finalized) livePreviewResult else null
        if (!asyncFinalize || cachedPreview != null || (!liveRunning && !busy && liveConvertedReading == finalized && state != null)) {
            val exactUser = if (!segmented) UserDictionary.exactMatches(userDictionary.entries(), finalized).firstOrNull()?.text else null
            val text = exactUser ?: cachedPreview?.text ?: LiveTrigger.buildDisplayText(
                finalized,
                liveConvertedReading,
                state?.text,
                state?.segments.orEmpty(),
            )
            val privacy = privateMode
            val hadSession = state != null || cachedPreview != null
            val joined = joinedPart?.takeIf { !segmented && finalized == joinedRest }
            ic.beginBatchEdit()
            if (!ic.commitText(text, 1)) {
                ic.endBatchEdit()
                return
            }
            if (hadSession && !privacy) {
                worker.execute {
                    if (segmented) engine?.run(NativeEngine.LEARN, privateMode = false)
                    if (joined != null) {
                        val (partReading, partText) = joined
                        engine?.run(NativeEngine.LEARN_JOINED, partReading + finalized, partText + text)
                    }
                }
            }
            reset()
            ic.endBatchEdit()
            if (suggestAfter) suggestNext()
            return
        }
        busy = true
        val token = ++generation
        val context = preceding
        val privacy = privateMode
        val raw = composition.raw
        val joined = joinedPart?.takeIf { !segmented && finalized == joinedRest }
        worker.execute {
            if (token != generation) return@execute
            val result = runCatching {
                if (segmented) {
                    nativeEngine().run(NativeEngine.LIVE_COMMIT, finalized, context, privateMode = privacy)
                } else {
                    nativeEngine().run(NativeEngine.LIVE_WHOLE, finalized, context, privateMode = privacy, romaji = raw)
                }
            }.getOrNull()
            main.post {
                if (token != generation || ic !== currentInputConnection) {
                    busy = false
                    return@post
                }
                busy = false
                val exactUser = if (!segmented) UserDictionary.exactMatches(userDictionary.entries(), finalized).firstOrNull()?.text else null
                val text = exactUser ?: result?.text?.ifEmpty { finalized } ?: finalized
                ic.beginBatchEdit()
                if (ic.commitText(text, 1)) {
                    if (joined != null && !privacy) {
                        val (partReading, partText) = joined
                        worker.execute { engine?.run(NativeEngine.LEARN_JOINED, partReading + finalized, partText + text) }
                    }
                    reset()
                    ic.endBatchEdit()
                    if (suggestAfter) suggestNext()
                } else {
                    ic.endBatchEdit()
                }
            }
        }
    }

    private fun publishComposition(text: CharSequence, cursor: Int) {
        val ic = currentInputConnection ?: return
        if (composingStart == null) {
            val extracted = ic.getExtractedText(ExtractedTextRequest().apply { hintMaxChars = 1 }, 0)
            composingStart = extracted?.let { it.startOffset + minOf(it.selectionStart, it.selectionEnd) }
        }
        ic.beginBatchEdit()
        ic.setComposingText(text, 1)
        // setComposingText already leaves the caret at the end.
        if (cursor != text.length) composingStart?.let { ic.setSelection(it + cursor, it + cursor) }
        ic.endBatchEdit()
    }

    private fun updateReading() {
        generation++
        busy = false
        converting = false
        state = null
        nextWords = emptyList()
        nextWordsAnchor = null
        val marked = SpannableString(reading)
        if (composition.cursor in 1 until reading.length) {
            marked.setSpan(BackgroundColorSpan(palette.composingHighlight), 0, composition.cursor, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        publishComposition(marked, composition.cursor)
        renderState()
        previewPending = false
        if (composition.target.isNotEmpty() && !password) {
            request(NativeEngine.PREVIEW)
        } else if (reading.isEmpty()) {
            currentInputConnection?.finishComposingText()
            composingStart = null
            worker.execute { engine?.run(NativeEngine.CLEAR) }
        }
    }

    private fun request(action: Int, value: Int = -1, commitResult: Boolean = false) {
        if (composition.target.isEmpty() || busy) return
        val preview = action == NativeEngine.PREVIEW
        if (preview && previewRunning) {
            previewPending = true
            return
        }
        previewPending = false
        if (preview) previewRunning = true
        val token = ++generation
        // Finalize a trailing n for candidates while retaining the typed composition for cancellation.
        val source = composition.target
        val raw = composition.raw
        val context = preceding
        val privacy = privateMode
        val connection = currentInputConnection
        if (connection == null) {
            if (preview) previewRunning = false
            return
        }
        if (!preview) busy = true
        val previewDone = {
            if (preview) {
                previewRunning = false
                if (previewPending) request(NativeEngine.PREVIEW)
            }
        }
        worker.execute {
            if (token != generation) {
                main.post(previewDone)
                return@execute
            }
            try {
                val native = nativeEngine()
                if (action == NativeEngine.PREVIEW) native.run(NativeEngine.CLEAR)
                val result = native.run(action, source, context, value, privacy, raw)
                main.post {
                    if (token != generation || connection !== currentInputConnection) {
                        previewDone()
                        return@post
                    }
                    busy = false
                    state = result
                    prefixCandidates = emptyList()
                    converting = action != NativeEngine.PREVIEW && result.segmentCount > 0
                    if (converting) {
                        val marked = SpannableString(result.text + composition.suffix)
                        if (result.end > result.start && result.end <= marked.length) {
                            marked.setSpan(BackgroundColorSpan(palette.composingHighlight), result.start, result.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        publishComposition(marked, result.text.length)
                    }
                    renderState()
                    if (commitResult && converting) commit(partial = true)
                    previewDone()
                }
                if (preview && token == generation) {
                    val prefixes = native.run(NativeEngine.PREFIXES, source, context, privateMode = privacy).candidates
                    if (prefixes.isNotEmpty() && token == generation) {
                        main.post {
                            if (token == generation && connection === currentInputConnection && !converting) {
                                prefixCandidates = prefixes
                                renderState()
                            }
                        }
                    }
                }
            } catch (error: Exception) {
                main.post {
                    if (token == generation) {
                        busy = false
                        status?.text = localizedString(R.string.status_engine_error)
                    }
                    previewDone()
                }
            }
        }
    }

    private fun commit(partial: Boolean = false, suggestAfter: Boolean = true) {
        if (reading.isEmpty()) return
        if (liveActive) {
            commitLive(asyncFinalize = false, suggestAfter = suggestAfter)
            return
        }
        val ic = currentInputConnection ?: return
        val privacy = privateMode
        val prefix = if (converting) state?.text ?: composition.target else composition.target
        val remainder = if (partial) composition.suffix else ""
        val text = prefix + if (partial) "" else composition.suffix
        if (text.isEmpty()) return
        val committedReading = if (partial) composition.target else composition.finalized
        val joined = joinedPart?.takeIf { converting && remainder.isEmpty() && committedReading == joinedRest }
        ic.beginBatchEdit()
        if (!ic.commitText(text, 1)) {
            ic.endBatchEdit()
            return
        }
        if (converting) {
            worker.execute { engine?.run(NativeEngine.LEARN, privateMode = privacy) }
        }
        if (joined != null && !privacy) {
            // 日高 then 屋: next time ひだかや offers 日高屋 directly.
            val (partReading, partText) = joined
            worker.execute { engine?.run(NativeEngine.LEARN_JOINED, partReading + committedReading, partText + text) }
        }
        reset()
        if (remainder.isNotEmpty()) {
            preceding = currentLineBeforeCursor(ic)
            composition.restore(remainder)
            updateReading()
        }
        ic.endBatchEdit()
        if (remainder.isEmpty() && suggestAfter) suggestNext()
    }

    /** Commits a leading-part candidate and leaves the rest of the reading to convert. */
    private fun commitPrefix(candidate: Candidate) {
        val ic = currentInputConnection ?: return
        val part = candidate.correctedReading
        if (converting || busy || part.isEmpty() || !composition.target.startsWith(part)) return
        val rest = composition.finalized.substring(part.length)
        val restCursor = composition.target.length - part.length
        ic.beginBatchEdit()
        if (!ic.commitText(candidate.text, 1)) {
            ic.endBatchEdit()
            return
        }
        reset()
        val endsWithClauseParticle = candidate.text.lastOrNull()?.let { it in "はがをにでとものへて" } == true
        preceding = if (endsWithClauseParticle) "" else currentLineBeforeCursor(ic)
        composition.restore(rest, restCursor)
        updateReading()
        ic.endBatchEdit()
        joinedPart = part to candidate.text
        joinedRest = rest
    }

    private fun delete() {
        if (liveActive && reading.isNotEmpty()) {
            liveEditing = false
            liveSegmented = false
            rememberReading()
            composition.delete()
            updateLiveReading(forceConvert = false, fromDelete = true)
            return
        }
        if (converting || busy) {
            converting = false
            updateReading()
            return
        }
        if (reading.isNotEmpty()) {
            rememberReading()
            composition.delete()
            updateReading()
        } else {
            lastAutoCommitted = null
            clearNextWords()
            val ic = currentInputConnection ?: return
            if (!ic.getSelectedText(0).isNullOrEmpty()) ic.commitText("", 1)
            else {
                val before = ic.getTextBeforeCursor(256, 0)
                if (KeyEventPolicy.backspaceAsKey(before, currentInputEditorInfo?.inputType ?: InputType.TYPE_NULL)) {
                    // Like Gboard: the app sees Backspace and can join lines at a line start.
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                } else {
                    ic.deleteSurroundingText(EmojiText.lastCharacterLength(before.toString()), 0)
                }
            }
        }
    }

    private fun rememberReading() {
        if (readingHistory.size >= 64) readingHistory.removeFirst()
        readingHistory.addLast(composition.finalized to composition.target.length)
    }

    private fun undoReading() {
        if (liveActive) {
            if (reading.isEmpty()) {
                val saved = lastAutoCommitted
                if (saved != null) {
                    lastAutoCommitted = null
                    val ic = currentInputConnection ?: return
                    val (savedReading, committedText) = saved
                    if (ic.getTextBeforeCursor(committedText.length, 0)?.toString() == committedText) {
                        ic.beginBatchEdit()
                        ic.deleteSurroundingText(committedText.length, 0)
                        preceding = currentLineBeforeCursor(ic)
                        composition.restore(savedReading)
                        liveEditing = true
                        liveSegmented = true
                        composingStart = null
                        ic.endBatchEdit()
                        updateLiveReading(forceConvert = true)
                    }
                    return
                }
            }
            if (readingHistory.isNotEmpty()) {
                liveEditing = false
                liveSegmented = false
                val (text, cursor) = readingHistory.removeLast()
                composition.restore(text, cursor)
                updateLiveReading(forceConvert = false)
            }
            return
        }
        if (converting || busy) {
            updateReading()
            return
        }
        if (readingHistory.isNotEmpty()) {
            val (text, cursor) = readingHistory.removeLast()
            composition.restore(text, cursor)
            updateReading()
        }
    }

    private fun modifyKana() {
        if (reading.isEmpty()) return
        rememberReading()
        composition.modify()
        if (liveActive) {
            liveEditing = false
            liveSegmented = false
            updateLiveReading(forceConvert = false)
        } else {
            updateReading()
        }
    }

    private fun moveCursor(direction: Int) {
        if (reading.isNotEmpty()) {
            if (liveActive) {
                liveEditing = true
                val entering = !liveSegmented
                liveSegmented = true
                val action = if (direction < 0) NativeEngine.PREVIOUS_SEGMENT else NativeEngine.NEXT_SEGMENT
                requestLive(forceFinalized = true, afterAction = action, enterSegmented = entering)
                return
            }
            composition.move(direction)
            updateReading()
        } else sendDownUpKeyEvents(if (direction < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT)
    }

    /** Immediately commits the entire composing input in all-hiragana or all-katakana. */
    private fun commitAsScript(katakana: Boolean) {
        if (reading.isEmpty() || busy) return
        val ic = currentInputConnection ?: return
        val finalized = composition.finalized
        if (finalized.isEmpty()) return
        val converted = if (katakana) KanaInput.toKatakana(finalized) else KanaInput.toHiragana(finalized)
        val privacy = privateMode
        val joined = joinedPart?.takeIf { finalized == joinedRest }
        ic.beginBatchEdit()
        if (!ic.commitText(converted, 1)) {
            ic.endBatchEdit()
            return
        }
        if (!privacy && isLearnableScriptReading(finalized)) {
            worker.execute {
                val native = nativeEngine()
                native.run(NativeEngine.LEARN_JOINED, finalized, converted, privateMode = false)
                if (joined != null) {
                    val (partReading, partText) = joined
                    native.run(NativeEngine.LEARN_JOINED, partReading + finalized, partText + converted, privateMode = false)
                }
            }
        }
        reset()
        ic.endBatchEdit()
        suggestNext()
    }

    private fun adjustSegmentBoundary(direction: Int) {
        if (reading.isEmpty()) return
        val action = if (direction < 0) NativeEngine.SHORTEN else NativeEngine.LENGTHEN
        if (liveActive) {
            liveEditing = true
            val entering = !liveSegmented
            liveSegmented = true
            requestLive(forceFinalized = true, afterAction = action, enterSegmented = entering)
        } else if (converting) {
            request(action)
        }
    }

    private fun spaceOrConvert() {
        if (reading.isEmpty()) {
            lastAutoCommitted = null
            clearNextWords()
            currentInputConnection?.commitText("　", 1)
        } else {
            stepCandidate(1)
        }
    }

    private fun stepCandidate(direction: Int) {
        if (reading.isEmpty()) return
        if (liveActive) {
            liveEditing = true
            if (!liveSegmented) {
                liveSegmented = true
                requestLive(forceFinalized = true, afterAction = NativeEngine.NEXT, afterValue = direction, enterWholeSession = true)
            } else {
                val alreadyConverted = state != null && liveConvertedReading == composition.finalized
                if (alreadyConverted) {
                    requestLive(forceFinalized = true, afterAction = NativeEngine.NEXT, afterValue = direction)
                } else {
                    requestLive(forceFinalized = true)
                }
            }
        } else if (converting) {
            request(NativeEngine.NEXT, value = direction)
        } else {
            request(NativeEngine.BEGIN)
        }
    }

    private fun cancelComposition() {
        if (reading.isEmpty()) return
        if (converting) {
            converting = false
            state = null
            publishComposition(reading, composition.cursor)
            updateReading()
            return
        }
        currentInputConnection?.setComposingText("", 1)
        reset()
    }

    private fun selectDisplayedCandidate(index: Int) {
        val entry = shownCandidates.getOrNull(index) ?: return
        val candidate = entry.candidate
        val isExternal = candidate.flags and (NativeEngine.FLAG_USER_DICT or NativeEngine.FLAG_DYNAMIC) != 0
        val liveWholePrefix = if (liveActive && !liveSegmented) LiveTrigger.splitCommittedPrefix(reading).first else ""
        val liveWholeState = if (liveActive && !liveSegmented) {
            if (livePreviewResult != null && livePreviewReading == liveWholePrefix) livePreviewResult else state
        } else state
        val liveWholeReading = if (liveActive && !liveSegmented) {
            if (livePreviewResult != null && livePreviewReading == liveWholePrefix) livePreviewReading
            else liveConvertedReading.ifEmpty { liveWholePrefix }
        } else ""
        dismissForgetPopup()
        if (candidatesExpanded) setCandidatesExpanded(false)
        when {
            reading.isEmpty() -> commitNextWord(index)
            liveWholeState == null && !isExternal -> {}
            isExternal -> commitExternalCandidate(
                candidate,
                targetOverride = if (liveActive && !liveSegmented) liveWholeReading else liveConvertedReading,
            )
            liveActive && !liveSegmented -> {
                val committedPrefix = LiveTrigger.splitCommittedPrefix(reading).first
                val synced = liveWholeState != null && liveWholeReading.isNotEmpty() &&
                    (liveWholeReading == committedPrefix || liveWholeReading == composition.finalized)
                if (synced) {
                    if (candidate.flags and NativeEngine.FLAG_PREFIX != 0) {
                        commitPrefixLive(candidate)
                    } else if (entry.nativeIndex >= 0) {
                        commitLiveCandidate(entry.nativeIndex, candidate, targetOverride = liveWholeReading)
                    }
                }
            }
            liveActive -> {
                val committedPrefix = LiveTrigger.splitCommittedPrefix(reading).first
                val synced = !liveRunning && liveConvertedReading.isNotEmpty() &&
                    (liveConvertedReading == committedPrefix || liveConvertedReading == composition.finalized)
                if (synced && entry.nativeIndex >= 0) {
                    liveEditing = false
                    val useFinalized = liveConvertedReading == composition.finalized
                    requestLive(forceFinalized = useFinalized, afterAction = NativeEngine.SELECT, afterValue = entry.nativeIndex)
                }
            }
            converting -> if (entry.nativeIndex >= 0) request(NativeEngine.SELECT, entry.nativeIndex)
            candidate.flags and NativeEngine.FLAG_PREFIX != 0 -> commitPrefix(candidate)
            entry.nativeIndex >= 0 -> request(NativeEngine.BEGIN, entry.nativeIndex, true)
        }
    }

    private fun enter() {
        if (busy) return
        if (reading.isNotEmpty()) {
            if (liveActive) commitLive(asyncFinalize = true) else commit(partial = true)
            return
        }
        lastAutoCommitted = null
        clearNextWords()
        val info = currentInputEditorInfo ?: return
        EnterKeyLabel.customAction(info)?.let { currentInputConnection?.performEditorAction(it); return }
        if (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION == 0 && sendDefaultEditorAction(true)) return
        currentInputConnection?.commitText("\n", 1)
    }

    private fun candidateRole(candidate: Candidate, showingNext: Boolean): CandidateRole = when {
        showingNext -> CandidateRole.NORMAL
        candidate.flags and NativeEngine.FLAG_USER_DICT != 0 -> CandidateRole.USER_DICT
        candidate.flags and NativeEngine.FLAG_DYNAMIC != 0 -> CandidateRole.DYNAMIC
        candidate.flags and NativeEngine.FLAG_LEARNED != 0 &&
            candidate.flags and NativeEngine.FLAG_PREFIX == 0 -> CandidateRole.LEARNED
        else -> CandidateRole.NORMAL
    }

    private fun styleCandidate(button: Button, selected: Boolean, role: CandidateRole = CandidateRole.NORMAL) {
        button.setTextColor(if (selected) palette.accentText else palette.ink)
        button.typeface = if (selected || role == CandidateRole.USER_DICT) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        button.background = KeyboardStyle.candidateChip(resources.displayMetrics.density, palette, selected, role)
    }

    private fun localizedCandidateLabel(candidate: Candidate): String = when {
        candidate.flags and 128 != 0 -> candidate.text + localizedString(R.string.candidate_typo_suffix, candidate.correctedReading)
        candidate.flags and 1 != 0 -> candidate.text + localizedString(R.string.candidate_pred_suffix)
        candidate.flags and NativeEngine.FLAG_PREFIX != 0 -> "${candidate.text}…"
        else -> candidate.text
    }

    private fun formatCandidateLabel(candidate: Candidate, showingNext: Boolean): CharSequence {
        if (showingNext) return candidate.text
        val full = localizedCandidateLabel(candidate)
        val suffixStart = candidate.text.length
        if (full.length <= suffixStart || !full.startsWith(candidate.text)) return full
        val subtleColor = (palette.muted and 0x00FFFFFF) or (if (palette.isDark) 0xA8000000.toInt() else 0x99000000.toInt())
        return SpannableString(full).apply {
            setSpan(ForegroundColorSpan(subtleColor), suffixStart, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (candidate.flags and NativeEngine.FLAG_PREFIX == 0) {
                setSpan(RelativeSizeSpan(0.76f), suffixStart, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            setSpan(StyleSpan(Typeface.NORMAL), suffixStart, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun candidateButton(
        label: CharSequence,
        selected: Boolean,
        role: CandidateRole = CandidateRole.NORMAL,
        action: () -> Unit,
    ): Button = Button(this).apply {
        text = label
        textSize = 15.5f
        isAllCaps = false
        backgroundTintList = null
        stateListAnimator = null
        elevation = 0f
        minWidth = dp(48)
        minimumWidth = dp(48)
        setPadding(dp(12), 0, dp(12), 0)
        setSingleLine(true)
        ellipsize = android.text.TextUtils.TruncateAt.END
        styleCandidate(this, selected, role)
        setOnClickListener { action() }
    }

    private fun changeMode(newMode: String) {
        commit()
        if (candidatesExpanded) setCandidatesExpanded(false)
        lastAutoCommitted = null
        mode = newMode
        shift.reset()
        if (newMode == "ABC" || newMode == "あ") {
            languageMode = newMode
            preferences.edit().putString("mode", newMode).apply()
        }
        applyOneHandedLayout()
        renderKeys()
        renderState()
    }

    private fun showInputMethodPicker() {
        if (hapticEnabled) root?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        getSystemService(InputMethodManager::class.java).showInputMethodPicker()
    }

    private fun LinearLayout.languageToggle(weight: Float = 1f) {
        val english = languageMode == "ABC"
        val returning = mode == "123" || mode == "記号" || mode == "記号一覧" || mode == "テンキー"
        val key = OperationKey(
            context = this@CommonImeService,
            symbol = if (english) "ぁA" else "あa",
            description = localizedString(
                if (returning) {
                    if (english) R.string.cd_switch_lang_back_en else R.string.cd_switch_lang_back_ja
                } else if (english) R.string.cd_switch_lang_to_ja else R.string.cd_switch_lang_to_en,
            ),
            round = true,
            action = { changeMode(if (returning) languageMode else if (english) "あ" else "ABC") },
            palette = palette,
            hapticEnabled = hapticEnabled,
        )
        addView(key, LinearLayout.LayoutParams(0, -1, weight))
    }

    private fun renderKeys() {
        val container = keys ?: return
        emojiPicker = null
        val fullPanel = mode == "絵文字" || mode == "記号一覧"
        keyboardHeader?.visibility = if (fullPanel) View.GONE else View.VISIBLE
        container.setPadding(0, if (fullPanel) 0 else dp(4), 0, 0)
        container.removeAllViews()
        val compactVertical = isCompactVertical()
        val height = if (compactVertical) 42 else 62
        fun row(): LinearLayout = LinearLayout(this).also { container.addView(it, LinearLayout.LayoutParams(-1, keyDp(height))) }
        fun LinearLayout.cursorKey(direction: Int, weight: Float = 1f): OperationKey {
            val left = direction < 0
            return OperationKey(
                this@CommonImeService,
                if (left) "left" else "right",
                localizedString(if (left) R.string.cd_cursor_left else R.string.cd_cursor_right),
                false,
                { moveCursor(direction) },
                palette = palette,
                hapticEnabled = hapticEnabled,
            ).apply {
                setOnLongClickListener {
                    if (reading.isNotEmpty() && (liveActive || converting)) {
                        if (hapticEnabled) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        adjustSegmentBoundary(direction)
                        true
                    } else false
                }
            }.also { addView(it, LinearLayout.LayoutParams(0, -1, weight)) }
        }
        undoKey = null
        spaceKey = null
        enterKeys.clear()
        shiftKey = null
        letterKeys.clear()
        if (mode == "あ" && !japaneseQwerty) {
            fun LinearLayout.operation(symbol: String, description: String, round: Boolean = false, action: () -> Unit): OperationKey {
                val key = OperationKey(this@CommonImeService, symbol, description, round, action, palette = palette, hapticEnabled = hapticEnabled)
                addView(key, LinearLayout.LayoutParams(0, -1, 1f))
                return key
            }
            for (r in 0..3) {
                val line = row().apply { layoutParams.height = keyDp(if (compactVertical) 46 else 70) }
                when (r) {
                    0 -> undoKey = line.operation("undo", localizedString(R.string.cd_undo), action = ::undoReading)
                    1 -> line.cursorKey(-1)
                    2 -> line.operation("?123", localizedString(R.string.cd_symbols)) { changeMode("123") }
                    3 -> line.languageToggle()
                }
                val groups = when (r) {
                    0 -> listOf("あいうえお", "かきくけこ", "さしすせそ")
                    1 -> listOf("たちつてと", "なにぬねの", "はひふへほ")
                    2 -> listOf("まみむめも", "や（ゆ）よ", "らりるれろ")
                    else -> listOf("", "わをんー〜", "、。？！…")
                }
                groups.forEach { group ->
                    if (group.isEmpty()) line.operation("゛゜", localizedString(R.string.cd_modify_kana), action = ::modifyKana)
                    else line.addView(
                        FlickKey(this, group, ::append, preferences.getBoolean("flick_guide", true), palette, hapticEnabled, flickSensitivity),
                        LinearLayout.LayoutParams(0, -1, 1f),
                    )
                }
                when (r) {
                    0 -> line.operation("delete", localizedString(R.string.cd_delete), action = ::delete)
                    1 -> line.cursorKey(1)
                    2 -> spaceKey = line.operation("space", localizedString(R.string.cd_space_convert), action = ::spaceOrConvert).apply {
                        setOnLongClickListener {
                            showInputMethodPicker()
                            true
                        }
                    }
                    3 -> enterKeys += line.operation("enter", localizedString(R.string.cd_enter_commit_newline), true, ::enter)
                }
            }
        } else if (mode == "ABC" || japaneseQwerty) {
            fun LinearLayout.operation(
                symbol: String,
                description: String,
                weight: Float = 1f,
                round: Boolean = false,
                action: () -> Unit,
            ): OperationKey {
                return OperationKey(this@CommonImeService, symbol, description, round, action, palette = palette, hapticEnabled = hapticEnabled).also {
                    addView(it, LinearLayout.LayoutParams(0, -1, weight))
                }
            }

            fun LinearLayout.character(
                label: String,
                weight: Float = 1f,
                size: Float = 26f,
                action: () -> Unit,
            ): OperationKey {
                return OperationKey(this@CommonImeService, label, label, false, action, true, size, palette = palette, hapticEnabled = hapticEnabled).also {
                    addView(it, LinearLayout.LayoutParams(0, -1, weight))
                }
            }

            fun qwertyRow() = row().apply {
                val baseHeight = if (compactVertical) 38 else 56
                layoutParams.height = keyFloatPx(baseHeight * 1.2f)
            }
            if (qwertyNumberRow) {
                qwertyRow().apply { "1234567890".forEach { ch -> character(ch.toString()) { append(ch.toString()) } } }
            }
            listOf("qwertyuiop", "asdfghjkl-", "zxcvbnm").forEachIndexed { index, letters ->
                qwertyRow().apply {
                    if (index == 2) shiftKey = operation(shift.symbol, shift.description, 1.4f) { shift.tap(); refreshShift() }
                    letters.forEach { ch ->
                        letterKeys += character(letterLabel(ch)) { append(if (ch == '-') "-" else letterLabel(ch)) } to ch
                    }
                    if (index == 2) operation("delete", localizedString(R.string.cd_delete), 1.4f, action = ::delete)
                }
            }
            qwertyRow().apply {
                languageToggle(1.4f)
                operation("?123", localizedString(R.string.cd_symbols), 1f) { changeMode("123") }
                operation(if (japaneseQwerty) "、" else ",", localizedString(if (japaneseQwerty) R.string.cd_touten else R.string.cd_comma), 0.85f) { append(",") }
                cursorKey(-1, 0.95f)
                spaceKey = character(if (japaneseQwerty) "日本語" else "English", 2.7f, 14f) {
                    if (japaneseQwerty) {
                        consumeShift()
                        spaceOrConvert()
                    } else append(" ")
                }.also { it.enableCursorSwipe(::moveCursor, ::showInputMethodPicker) }
                cursorKey(1, 0.95f)
                character(if (japaneseQwerty) "。" else ".", 0.85f, if (japaneseQwerty) 24f else 26f) { append(".") }
                enterKeys += operation("enter", localizedString(R.string.cd_enter_commit_newline), 1.4f, true, ::enter)
            }
        } else if (mode == "絵文字") {
            lateinit var picker: EmojiPickerView
            picker = EmojiPickerView(
                context = AppLanguage.wrap(this),
                history = EmojiHistory(getSharedPreferences("emoji_history", MODE_PRIVATE)),
                privateMode = privateMode,
                english = languageMode == "ABC",
                japaneseQwerty = japaneseLayout == "qwerty",
                guideEnabled = preferences.getBoolean("flick_guide", true),
                pick = { currentInputConnection?.commitText(it, 1) == true },
                back = { changeMode(languageMode) },
                toggle = { changeMode(if (languageMode == "ABC") "あ" else "ABC") },
                symbols = { changeMode("123") },
                delete = ::delete,
                enter = ::enter,
                openSettings = ::openSettings,
                expandQuery = { raw, kana, callback ->
                    worker.execute {
                        if (emojiPicker !== picker) return@execute
                        val forms = runCatching {
                            val native = nativeEngine()
                            native.run(NativeEngine.PREVIEW, kana, privateMode = true, romaji = raw)
                                .candidates.filter { it.flags and 128 == 0 }.take(4).map { it.text }
                        }.getOrDefault(emptyList())
                        main.post { if (emojiPicker === picker) callback(forms) }
                    }
                },
                palette = palette,
                hapticEnabled = hapticEnabled,
                flickSensitivity = flickSensitivity,
            )
            emojiPicker = picker
            container.addView(picker, LinearLayout.LayoutParams(-1, keyDp(if (compactVertical) 280 else 420)))
            worker.execute {
                val result = runCatching { EmojiCatalog.load(this) }
                main.post {
                    if (emojiPicker === picker) result.fold(picker::showCatalog) { picker.showError() }
                }
            }
        } else if (mode == "記号一覧") {
            val picker = SymbolPickerView(
                context = AppLanguage.wrap(this),
                english = languageMode == "ABC",
                pick = { currentInputConnection?.commitText(it, 1) },
                back = { changeMode(languageMode) },
                toggle = { changeMode(if (languageMode == "ABC") "あ" else "ABC") },
                toKeypad = { changeMode("123") },
                delete = ::delete,
                enter = ::enter,
                palette = palette,
                hapticEnabled = hapticEnabled,
            )
            container.addView(picker, LinearLayout.LayoutParams(-1, keyDp(if (compactVertical) 240 else 360)))
        } else {
            fun symbolRow() = row().apply { layoutParams.height = keyDp(if (compactVertical) 46 else 70) }
            fun displaySymbol(s: String): String = if (fullWidthSymbols) SymbolCatalog.toFullWidth(s) else s
            fun LinearLayout.symbol(value: String, weight: Float = 1f, size: Float = 26f, action: () -> Unit = { append(value) }): OperationKey {
                return OperationKey(this@CommonImeService, value, value, false, action, true, size, palette = palette, hapticEnabled = hapticEnabled).also {
                    addView(it, LinearLayout.LayoutParams(0, -1, weight))
                }
            }

            fun LinearLayout.operation(
                symbol: String,
                description: String,
                weight: Float = 1f,
                round: Boolean = false,
                white: Boolean = false,
                active: Boolean = false,
                action: () -> Unit,
            ): OperationKey {
                return OperationKey(
                    this@CommonImeService,
                    symbol,
                    description,
                    round,
                    action,
                    whiteBackground = white,
                    palette = palette,
                    hapticEnabled = hapticEnabled,
                    active = active,
                ).also {
                    addView(it, LinearLayout.LayoutParams(0, -1, weight))
                }
            }

            val numeric = mode == "テンキー"
            val rows = when (mode) {
                "テンキー" -> listOf("123", "456", "789")
                else -> listOf("1234567890", "@#¥%&-+()/", "*\"':;!?")
            }
            rows.forEachIndexed { index, symbols ->
                symbolRow().apply {
                    if (index == 2 && !numeric) {
                        operation(
                            symbol = "symbol_list",
                            description = localizedString(R.string.cd_symbol_list),
                            weight = 1.6f,
                        ) { changeMode("記号一覧") }.apply {
                            caption = localizedString(R.string.key_symbol_list)
                        }
                    }
                    symbols.forEach {
                        val out = displaySymbol(it.toString())
                        symbol(out) { append(out) }
                    }
                    if (numeric) {
                        if (index == 0) operation("delete", localizedString(R.string.cd_delete), action = ::delete)
                        else {
                            val out = displaySymbol(if (index == 1) "-" else "+")
                            symbol(out) { append(out) }
                        }
                    } else if (index == 2) operation("delete", localizedString(R.string.cd_delete), 1.4f, action = ::delete)
                }
            }
            symbolRow().apply {
                languageToggle(1.3f)
                operation(
                    symbol = "width_toggle",
                    description = localizedString(if (fullWidthSymbols) R.string.cd_toggle_width_to_half else R.string.cd_toggle_width_to_full),
                    weight = 1.15f,
                    active = fullWidthSymbols,
                ) {
                    fullWidthSymbols = !fullWidthSymbols
                    renderKeys()
                }.apply {
                    caption = localizedString(if (fullWidthSymbols) R.string.key_full_width else R.string.key_half_width)
                }
                if (numeric) {
                    operation("?123", localizedString(R.string.cd_back_to_symbols), 1.0f, white = true) { changeMode("123") }
                    val zero = displaySymbol("0")
                    symbol(zero, 2.85f) { append(zero) }
                } else {
                    operation("numpad", localizedString(R.string.cd_numpad), 0.95f, white = true) { changeMode("テンキー") }
                    val comma = displaySymbol(",")
                    operation(comma, localizedString(R.string.cd_comma), 0.8f) { append(comma) }.apply { caption = comma }
                    val spaceText = if (fullWidthSymbols) "\u3000" else " "
                    symbol(if (languageMode == "ABC") "English" else "日本語", 2.6f, 14f) { append(spaceText) }.apply {
                        contentDescription = localizedString(R.string.cd_space_switch_keyboard, contentDescription)
                        setOnLongClickListener {
                            showInputMethodPicker()
                            true
                        }
                    }
                }
                val period = displaySymbol(".")
                operation(period, localizedString(R.string.cd_period), if (numeric) 0.9f else 0.8f) { append(period) }.apply { caption = period }
                enterKeys += operation("enter", localizedString(R.string.cd_enter_commit_newline), 1.35f, true, action = ::enter)
            }
        }
        root?.requestApplyInsets()
    }

    private fun openSettings() {
        commit()
        runCatching {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
        requestHideSelf(0)
    }

    private fun activeSegmentReading(): String {
        val current = state
        val whole = if (liveActive) {
            if (!liveSegmented && livePreviewReading.isNotEmpty()) livePreviewReading else liveConvertedReading
        } else composition.target
        if (current == null || whole.isEmpty()) return whole
        val seg = current.segments.getOrNull(current.segment) ?: return whole
        return if (seg.readingStart in 0..seg.readingEnd && seg.readingEnd <= whole.length) {
            whole.substring(seg.readingStart, seg.readingEnd)
        } else whole
    }

    /**
     * Merges user-dictionary hits, dynamic date/time candidates, and leading-part
     * prefixes while retaining each native candidate's exact C++ index.
     */
    private fun buildDisplayedCandidates(
        sourceReading: String,
        base: List<Candidate>,
        includePrefixes: Boolean,
        allowUserPrefix: Boolean,
    ): List<DisplayedCandidate> {
        val indexedBase = base.mapIndexed { idx, c -> DisplayedCandidate(c, idx) }
        val entries = userDictionary.entries()
        val exactUser = UserDictionary.exactMatches(entries, sourceReading)
        val exactTexts = exactUser.mapTo(HashSet()) { it.text }
        val prefixUser = if (allowUserPrefix) {
            UserDictionary.prefixMatches(entries, sourceReading).filterNot { it.text in exactTexts }
        } else emptyList()
        val userTexts = HashSet<String>(exactTexts).apply { prefixUser.forEach { add(it.text) } }
        val baseWithoutUser = indexedBase.filterNot { it.candidate.text in userTexts }
        val numericDates = DateTimeCandidates.numericCandidatesFor(sourceReading).filterNot { it.text in userTexts }
        val numericTexts = numericDates.mapTo(HashSet()) { it.text }
        val baseWithoutDynamic = if (numericTexts.isEmpty()) baseWithoutUser else baseWithoutUser.filterNot { it.candidate.text in numericTexts }
        val existingTexts = HashSet<String>(userTexts).apply {
            numericTexts.forEach { add(it) }
            baseWithoutDynamic.forEach { add(it.candidate.text) }
        }
        val dynamicDates = (DateTimeCandidates.candidatesFor(sourceReading) +
            DateTimeCandidates.fullWidthNumericCandidatesFor(sourceReading) +
            SymbolCatalog.candidatesForReading(sourceReading))
            .filterNot { it.text in existingTexts }
        dynamicDates.forEach { existingTexts.add(it.text) }
        val phrasePreds = if (allowUserPrefix) {
            CommonPhrasePredictions.predictionsFor(sourceReading, 2).filterNot { it.text in existingTexts }
        } else emptyList()

        val merged = ArrayList<DisplayedCandidate>(
            exactUser.size + prefixUser.size + numericDates.size + dynamicDates.size + phrasePreds.size + baseWithoutDynamic.size,
        )
        if (exactUser.isNotEmpty()) {
            exactUser.forEach { merged.add(DisplayedCandidate(it, -1)) }
            prefixUser.forEach { merged.add(DisplayedCandidate(it, -1)) }
            numericDates.forEach { merged.add(DisplayedCandidate(it, -1)) }
            dynamicDates.forEach { merged.add(DisplayedCandidate(it, -1)) }
            phrasePreds.forEach { merged.add(DisplayedCandidate(it, -1)) }
            merged.addAll(baseWithoutDynamic)
        } else if (numericDates.isNotEmpty()) {
            numericDates.forEach { merged.add(DisplayedCandidate(it, -1)) }
            prefixUser.forEach { merged.add(DisplayedCandidate(it, -1)) }
            dynamicDates.forEach { merged.add(DisplayedCandidate(it, -1)) }
            phrasePreds.forEach { merged.add(DisplayedCandidate(it, -1)) }
            merged.addAll(baseWithoutDynamic)
        } else if (baseWithoutDynamic.isNotEmpty()) {
            merged.add(baseWithoutDynamic.first())
            prefixUser.forEach { merged.add(DisplayedCandidate(it, -1)) }
            dynamicDates.forEach { merged.add(DisplayedCandidate(it, -1)) }
            phrasePreds.forEach { merged.add(DisplayedCandidate(it, -1)) }
            for (i in 1 until baseWithoutDynamic.size) merged.add(baseWithoutDynamic[i])
        } else {
            prefixUser.forEach { merged.add(DisplayedCandidate(it, -1)) }
            dynamicDates.forEach { merged.add(DisplayedCandidate(it, -1)) }
            phrasePreds.forEach { merged.add(DisplayedCandidate(it, -1)) }
        }

        if (!includePrefixes || prefixCandidates.isEmpty()) return merged
        val first = merged.firstOrNull()?.candidate ?: return merged
        if (first.flags and (NativeEngine.FLAG_LEARNED or NativeEngine.FLAG_USER_DICT) != 0) return merged
        val top = first.text
        val firstSeg = state?.segments?.firstOrNull()
        val extra = prefixCandidates.filter { part ->
            val sameFirstClause = if (firstSeg != null && (state?.segments?.size ?: 0) >= 2) {
                part.text == firstSeg.text && part.correctedReading.length == firstSeg.readingEnd - firstSeg.readingStart
            } else {
                top.startsWith(part.text)
            }
            !sameFirstClause && merged.none { it.candidate.text == part.text && it.candidate.flags and 128 == 0 }
        }
        if (extra.isEmpty()) return merged
        val at = minOf(PREFIX_SLOT, merged.size)
        return merged.take(at) + extra.map { DisplayedCandidate(it, -1) } + merged.drop(at)
    }

    /** Commits a user-dictionary or dynamic date/time candidate without polluting learning. */
    private fun commitExternalCandidate(candidate: Candidate, targetOverride: String = liveConvertedReading) {
        val ic = currentInputConnection ?: return
        if (busy) return
        val privacy = privateMode
        if (liveActive) {
            val target = targetOverride
            val remainder = if (target.isNotEmpty() && reading.startsWith(target)) reading.substring(target.length) else ""
            val current = state
            val textToCommit = if (liveSegmented && current != null && current.segmentCount > 1 &&
                current.start in 0..current.end && current.end <= current.text.length
            ) {
                current.text.replaceRange(current.start, current.end, candidate.text)
            } else {
                candidate.text
            }
            ic.beginBatchEdit()
            if (!ic.commitText(textToCommit, 1)) {
                ic.endBatchEdit()
                return
            }
            reset()
            if (remainder.isNotEmpty()) {
                preceding = currentLineBeforeCursor(ic, privacy = privacy)
                composition.restore(remainder)
                updateLiveReading(forceConvert = false)
            }
            ic.endBatchEdit()
            if (remainder.isEmpty()) suggestNext()
            return
        }
        val remainder = composition.suffix
        val current = state
        val textToCommit = if (converting && current != null && current.segmentCount > 1 &&
            current.start in 0..current.end && current.end <= current.text.length
        ) {
            current.text.replaceRange(current.start, current.end, candidate.text)
        } else {
            candidate.text
        }
        ic.beginBatchEdit()
        if (!ic.commitText(textToCommit, 1)) {
            ic.endBatchEdit()
            return
        }
        reset()
        if (remainder.isNotEmpty()) {
            preceding = currentLineBeforeCursor(ic, privacy = privacy)
            composition.restore(remainder)
            updateReading()
        }
        ic.endBatchEdit()
        if (remainder.isEmpty()) suggestNext()
    }

    private fun showForgetPopup(anchor: View, candidate: Candidate) {
        dismissForgetPopup()
        if (!anchor.isAttachedToWindow || anchor.windowToken == null) return
        val density = resources.displayMetrics.density
        val actionView = TextView(this).apply {
            text = localizedString(R.string.candidate_forget_action, candidate.text)
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.ink)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            isClickable = true
            isFocusable = true
            background = KeyboardStyle.rippleRounded(
                fillColor = palette.popupSurface,
                rippleColor = palette.pressed,
                radiusPx = 14f * density,
                strokeColor = palette.cardBorder,
                strokeWidthPx = maxOf(1, density.toInt()),
            )
            setOnClickListener {
                dismissForgetPopup()
                forgetLearnedCandidate(candidate.text)
            }
        }
        actionView.measure(
            View.MeasureSpec.makeMeasureSpec(resources.displayMetrics.widthPixels - dp(24), View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val popup = PopupWindow(
            actionView,
            actionView.measuredWidth,
            actionView.measuredHeight,
            false,
        ).apply {
            isOutsideTouchable = true
            isClippingEnabled = true
            inputMethodMode = PopupWindow.INPUT_METHOD_NOT_NEEDED
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            elevation = dp(10).toFloat()
        }
        val location = IntArray(2)
        anchor.getLocationInWindow(location)
        val x = (location[0] + anchor.width / 2 - actionView.measuredWidth / 2)
            .coerceIn(dp(8), (resources.displayMetrics.widthPixels - actionView.measuredWidth - dp(8)).coerceAtLeast(dp(8)))
        val y = (location[1] - actionView.measuredHeight - dp(6)).coerceAtLeast(dp(4))
        forgetPopup = popup
        runCatching {
            popup.showAtLocation(anchor, Gravity.TOP or Gravity.LEFT, x, y)
        }.onFailure {
            forgetPopup = null
        }
    }

    private fun forgetLearnedCandidate(surface: String) {
        val targetReading = activeSegmentReading()
        if (targetReading.isEmpty()) return
        val token = ++generation
        worker.execute {
            runCatching { nativeEngine().run(NativeEngine.FORGET, reading = targetReading, context = surface) }
            main.post {
                Toast.makeText(this, localizedString(R.string.toast_candidate_forgotten, surface), Toast.LENGTH_SHORT).show()
                if (token != generation || reading.isEmpty()) return@post
                if (liveActive) {
                    if (liveSegmented) {
                        requestLive(forceFinalized = liveConvertedReading == composition.finalized, enterSegmented = true)
                    } else {
                        requestLive(forceFinalized = false)
                    }
                } else if (converting) {
                    request(NativeEngine.BEGIN)
                } else {
                    request(NativeEngine.PREVIEW)
                }
            }
        }
    }

    private fun renderState() {
        val showingNext = reading.isEmpty() && nextWords.isNotEmpty()
        val liveAccent = liveActive && reading.isNotEmpty()
        if (lastHeaderLiveAccent != liveAccent) {
            lastHeaderLiveAccent = liveAccent
            keyboardHeader?.background = headerBackground(liveAccent = liveAccent)
        }
        val showCandidates = mode == "あ" && !password && (reading.isNotEmpty() || showingNext)
        val showIdleBrand = idleBrandBarEnabled && reading.isEmpty() && !showingNext && !compactHardwareBar && mode != "絵文字" && mode != "記号一覧"
        candidates?.visibility = if (showCandidates) View.VISIBLE else View.GONE
        idleBrandBar?.visibility = if (showIdleBrand) View.VISIBLE else View.GONE
        if (showIdleBrand) updateIdleBrandBar()
        status?.visibility = if (!showCandidates && !showIdleBrand) View.VISIBLE else View.GONE
        val showBoundary = liveActive && liveEditing && reading.isNotEmpty() && state != null
        val showScript = mode == "あ" && !password && reading.isNotEmpty() && !showBoundary
        boundaryControls?.visibility = if (showBoundary) View.VISIBLE else View.GONE
        scriptControls?.visibility = if (showScript) View.VISIBLE else View.GONE
        undoKey?.isEnabled = if (liveActive) {
            (reading.isEmpty() && lastAutoCommitted != null) || readingHistory.isNotEmpty()
        } else {
            converting || busy || readingHistory.isNotEmpty()
        }
        spaceKey?.caption = if (reading.isNotEmpty()) "変換" else null
        val enterLabel = EnterKeyLabel.of(currentInputEditorInfo, reading.isNotEmpty() && mode == "あ", AppLanguage.wrap(this))
        enterKeys.forEach {
            it.caption = enterLabel
            it.contentDescription = enterLabel ?: localizedString(R.string.cd_enter_newline)
        }
        status?.text = when {
            reading.isEmpty() -> ""
            converting -> localizedString(R.string.status_segment, (state?.segment ?: 0) + 1, state?.segmentCount ?: 1, reading)
            else -> reading
        }
        val liveWholePrefix = if (liveActive && !liveSegmented) LiveTrigger.splitCommittedPrefix(reading).first else ""
        val liveWholeState = if (liveActive && !liveSegmented) {
            if (livePreviewResult != null && livePreviewReading == liveWholePrefix) livePreviewResult else state
        } else state
        val liveWholeReading = if (liveActive && !liveSegmented) {
            if (livePreviewResult != null && livePreviewReading == liveWholePrefix) livePreviewReading
            else liveConvertedReading.ifEmpty { liveWholePrefix }
        } else ""
        val list: List<DisplayedCandidate> = when {
            showingNext -> nextWords.mapIndexed { idx, c -> DisplayedCandidate(c, idx) }
            reading.isEmpty() || composition.target.isEmpty() -> emptyList()
            liveActive && !liveSegmented -> buildDisplayedCandidates(
                sourceReading = liveWholeReading,
                base = liveWholeState?.candidates.orEmpty(),
                includePrefixes = true,
                allowUserPrefix = true,
            )
            liveActive -> buildDisplayedCandidates(
                sourceReading = activeSegmentReading(),
                base = state?.candidates.orEmpty(),
                includePrefixes = false,
                allowUserPrefix = false,
            )
            state == null -> shownCandidates
            converting -> buildDisplayedCandidates(
                sourceReading = activeSegmentReading(),
                base = state?.candidates.orEmpty(),
                includePrefixes = false,
                allowUserPrefix = false,
            )
            else -> buildDisplayedCandidates(
                sourceReading = composition.target,
                base = state?.candidates.orEmpty(),
                includePrefixes = true,
                allowUserPrefix = true,
            )
        }
        val rawSelected = when {
            converting -> state?.selected ?: -1
            liveActive && liveSegmented && state != null -> state?.selected ?: -1
            liveActive && !liveSegmented && state != null && liveConvertedReading == liveWholeReading -> state?.selected ?: -1
            else -> -1
        }
        val selected = if (rawSelected >= 0) {
            if (liveActive && !liveSegmented && list.firstOrNull()?.candidate?.flags?.and(NativeEngine.FLAG_USER_DICT) != 0) 0
            else list.indexOfFirst { it.nativeIndex == rawSelected }
        } else -1
        updateHardwareModeBadge()
        if (candidatesExpanded && (!showCandidates || list.isEmpty() || compactHardwareBar)) {
            setCandidatesExpanded(false)
        }
        expandCandidatesKey?.apply {
            val canExpand = showCandidates && list.size > 1 && !compactHardwareBar
            visibility = if (canExpand) View.VISIBLE else View.GONE
            symbol = if (candidatesExpanded) "expand_up" else "expand_down"
            contentDescription = localizedString(if (candidatesExpanded) R.string.cd_collapse_candidates else R.string.cd_expand_candidates)
        }
        val hideSoftKeys = (compactHardwareBar && mode != "絵文字" && mode != "記号一覧") || candidatesExpanded
        keys?.visibility = if (hideSoftKeys) View.GONE else View.VISIBLE
        expandedCandidatesView?.visibility = if (candidatesExpanded && !compactHardwareBar) View.VISIBLE else View.GONE
        if (reading.isEmpty() && !showingNext && compactHardwareBar) {
            status?.text = localizedString(if (mode == "あ") R.string.hw_status_japanese else R.string.hw_status_english)
        }

        val strip = candidates
        val modeConverting = converting || (liveActive && liveSegmented)
        if (strip == null) {
            shownCandidates = list
            shownConverting = modeConverting
            shownSelected = selected
            return
        }
        // Rebuilding on every state change would reset the scroll and waste the frame.
        if (list == shownCandidates && modeConverting == shownConverting && strip.candidateCount == list.size) {
            if (selected != shownSelected) {
                if (shownSelected in 0 until strip.candidateCount) {
                    styleCandidate(
                        strip.candidateAt(shownSelected) as Button,
                        false,
                        candidateRole(list[shownSelected].candidate, showingNext),
                    )
                }
                if (selected in 0 until strip.candidateCount) {
                    styleCandidate(
                        strip.candidateAt(selected) as Button,
                        true,
                        candidateRole(list[selected].candidate, showingNext),
                    )
                }
                shownSelected = selected
                if (candidatesExpanded) populateExpandedCandidates()
            }
            if (selected >= 0) strip.reveal(selected)
            return
        }
        shownCandidates = list
        shownConverting = modeConverting
        shownSelected = selected
        strip.showCandidates(buildCandidateButtons(list, selected, showingNext), selected)
        if (candidatesExpanded) populateExpandedCandidates()
    }

    private fun buildCandidateButtons(
        list: List<DisplayedCandidate>,
        selected: Int,
        showingNext: Boolean,
    ): List<Button> = list.mapIndexed { index, entry ->
        val candidate = entry.candidate
        val role = candidateRole(candidate, showingNext)
        val isExternal = candidate.flags and (NativeEngine.FLAG_USER_DICT or NativeEngine.FLAG_DYNAMIC) != 0
        val canForget = !showingNext && !privateMode &&
            candidate.flags and NativeEngine.FLAG_LEARNED != 0 &&
            !isExternal &&
            candidate.flags and NativeEngine.FLAG_PREFIX == 0
        candidateButton(formatCandidateLabel(candidate, showingNext), index == selected, role) {
            selectDisplayedCandidate(index)
        }.apply {
            if (canForget) {
                setOnLongClickListener { view ->
                    if (hapticEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    showForgetPopup(view, candidate)
                    true
                }
            }
            val spokenLabel = localizedCandidateLabel(candidate)
            contentDescription = when {
                showingNext -> localizedString(R.string.cd_candidate_next, candidate.text)
                candidate.flags and NativeEngine.FLAG_PREFIX != 0 -> localizedString(R.string.cd_candidate_prefix, candidate.text)
                canForget -> localizedString(R.string.cd_candidate_forget, spokenLabel)
                else -> spokenLabel
            }
        }
    }

    private fun localizedString(@androidx.annotation.StringRes resId: Int, vararg args: Any): String =
        AppLanguage.wrap(this).getString(resId, *args)
}
