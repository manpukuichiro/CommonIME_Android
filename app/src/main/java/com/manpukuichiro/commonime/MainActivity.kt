package com.manpukuichiro.commonime

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.WindowInsetsController
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MainActivity : AppCompatActivity() {
    private lateinit var palette: KeyboardPalette
    private lateinit var scrollView: ScrollView
    private lateinit var statusBanner: LinearLayout
    private lateinit var statusIcon: TextView
    private lateinit var statusText: TextView
    private lateinit var enableButton: TextView
    private lateinit var pickerButton: TextView
    private var userDictSubtitle: TextView? = null
    private val userDictionary by lazy { UserDictionary(getSharedPreferences(UserDictionary.PREFS_NAME, MODE_PRIVATE)) }
    private var density = 1f

    private val exportDictionaryLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            if (uri != null) exportUserDictionaryTo(uri)
        }

    private val importDictionaryLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) importUserDictionaryFrom(uri)
        }

    private fun dp(n: Int) = (n * density).toInt()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        palette = KeyboardStyle.palette(this)
        setTheme(if (palette.isDark) R.style.Theme_CommonIME_Dark else R.style.Theme_CommonIME_Light)
        super.onCreate(savedInstanceState)
        density = resources.displayMetrics.density
        applySystemBars()

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val sidePad = dp(KeyboardScreenLayout.settingsSideInsetDp(resources.configuration.screenWidthDp, 18))
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sidePad, dp(20), sidePad, dp(28))
        }

        // Brand Header
        root.addView(buildHeader(), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) })

        // Setup & Status Card
        root.addView(buildSetupCard(), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(20) })

        // Appearance Section
        root.addView(sectionTitle(getString(R.string.section_appearance)))
        root.addView(card {
            addView(buildSegmentedRow(
                title = getString(R.string.setting_theme_title),
                subtitle = getString(R.string.setting_theme_subtitle),
                options = listOf(
                    ThemeMode.SYSTEM to getString(R.string.theme_system),
                    ThemeMode.LIGHT to getString(R.string.theme_light),
                    ThemeMode.DARK to getString(R.string.theme_dark),
                ),
                selected = KeyboardStyle.themeMode(this@MainActivity),
            ) { mode ->
                if (KeyboardStyle.themeMode(this@MainActivity) != mode) {
                    KeyboardStyle.setThemeMode(this@MainActivity, mode)
                    recreate()
                }
            })
            addView(cardDivider())
            addView(buildSegmentedRow(
                title = getString(R.string.setting_language_title),
                subtitle = getString(R.string.setting_language_subtitle),
                options = listOf(
                    AppLanguage.SYSTEM to getString(R.string.language_system),
                    AppLanguage.JAPANESE to "日本語",
                    AppLanguage.ENGLISH to "English",
                ),
                selected = AppLanguage.current(this@MainActivity),
            ) { language ->
                if (AppLanguage.current(this@MainActivity) != language) {
                    AppLanguage.set(this@MainActivity, language)
                    recreate()
                }
            })
        }, cardParams())

        // Keyboard Section
        root.addView(sectionTitle(getString(R.string.section_keyboard)))
        root.addView(card {
            addView(buildSegmentedRow(
                title = getString(R.string.setting_ja_layout_title),
                subtitle = getString(R.string.setting_ja_layout_subtitle),
                options = listOf(
                    "flick" to getString(R.string.layout_flick),
                    "qwerty" to getString(R.string.layout_qwerty),
                ),
                selected = prefs.getString("japanese_layout", "flick") ?: "flick",
            ) { layout ->
                prefs.edit().putString("japanese_layout", layout).apply()
                KeyboardSubtype.sync(this@MainActivity)
            })
            addView(cardDivider())
            addView(buildSegmentedRow(
                title = getString(R.string.setting_candidate_rows_title),
                subtitle = getString(R.string.setting_candidate_rows_subtitle),
                options = listOf(
                    1 to getString(R.string.candidate_rows_one),
                    2 to getString(R.string.candidate_rows_two),
                ),
                selected = prefs.getInt("candidate_rows", 2).coerceIn(1, 2),
            ) { rows ->
                prefs.edit().putInt("candidate_rows", rows).apply()
            })
            addView(cardDivider())
            addView(buildSwitchRow(
                title = getString(R.string.setting_idle_brand_bar_title),
                subtitle = getString(R.string.setting_idle_brand_bar_subtitle),
                checked = KeyboardLayoutPrefs.idleBrandBarEnabled(prefs),
            ) { checked ->
                prefs.edit().putBoolean(KeyboardLayoutPrefs.PREF_IDLE_BRAND_BAR, checked).apply()
            })
            addView(cardDivider())
            addView(buildSwitchRow(
                title = getString(R.string.setting_flick_guide_title),
                subtitle = getString(R.string.setting_flick_guide_subtitle),
                checked = prefs.getBoolean("flick_guide", true),
            ) { checked ->
                prefs.edit().putBoolean("flick_guide", checked).apply()
            })
            addView(cardDivider())
            addView(buildSegmentedRow(
                title = getString(R.string.setting_flick_sensitivity_title),
                subtitle = getString(R.string.setting_flick_sensitivity_subtitle),
                options = FlickSensitivity.entries.map { it to getString(it.labelRes) },
                selected = KeyboardLayoutPrefs.flickSensitivity(prefs),
            ) { sensitivity ->
                prefs.edit().putString(FlickSensitivity.PREF_KEY, sensitivity.prefValue).apply()
            })
            addView(cardDivider())
            addView(buildSwitchRow(
                title = getString(R.string.setting_qwerty_number_row_title),
                subtitle = getString(R.string.setting_qwerty_number_row_subtitle),
                checked = KeyboardLayoutPrefs.qwertyNumberRow(prefs),
            ) { checked ->
                prefs.edit().putBoolean(KeyboardLayoutPrefs.PREF_QWERTY_NUMBER_ROW, checked).apply()
            })
            addView(cardDivider())
            addView(buildSegmentedRow(
                title = getString(R.string.setting_keyboard_height_title),
                subtitle = getString(R.string.setting_keyboard_height_subtitle),
                options = KeyboardHeight.entries.map { it to getString(it.labelRes) },
                selected = KeyboardLayoutPrefs.height(prefs),
            ) { height ->
                prefs.edit().putString(KeyboardLayoutPrefs.PREF_HEIGHT, height.prefValue).apply()
            })
            addView(cardDivider())
            addView(buildSegmentedRow(
                title = getString(R.string.setting_one_handed_title),
                subtitle = getString(R.string.setting_one_handed_subtitle),
                options = OneHandedMode.entries.map { it to getString(it.labelRes) },
                selected = KeyboardLayoutPrefs.oneHanded(prefs),
            ) { mode ->
                prefs.edit().putString(KeyboardLayoutPrefs.PREF_ONE_HANDED, mode.prefValue).apply()
            })
            addView(cardDivider())
            addView(buildSwitchRow(
                title = getString(R.string.setting_haptic_title),
                subtitle = getString(R.string.setting_haptic_subtitle),
                checked = KeyboardLayoutPrefs.hapticEnabled(prefs),
            ) { checked ->
                prefs.edit().putBoolean(KeyboardLayoutPrefs.PREF_HAPTIC, checked).apply()
            })
        }, cardParams())

        // Conversion & Learning Section
        root.addView(sectionTitle(getString(R.string.section_conversion)))
        root.addView(card {
            val liveEnabled = prefs.getBoolean("live_conversion", true)
            var liveSpeedRow: View? = null
            val liveSpeedTabs = mutableListOf<View>()
            var autoCommitRow: View? = null
            var autoCommitSwitch: SwitchCompat? = null
            fun syncLiveOptionsEnabled(enabled: Boolean) {
                liveSpeedRow?.alpha = if (enabled) 1f else 0.45f
                liveSpeedTabs.forEach { tab ->
                    tab.isEnabled = enabled
                    tab.isClickable = enabled
                }
                autoCommitRow?.isEnabled = enabled
                autoCommitRow?.isClickable = enabled
                autoCommitRow?.alpha = if (enabled) 1f else 0.45f
                autoCommitSwitch?.isEnabled = enabled
            }
            addView(buildSwitchRow(
                title = getString(R.string.setting_live_conversion_title),
                subtitle = getString(R.string.setting_live_conversion_subtitle),
                checked = liveEnabled,
            ) { checked ->
                prefs.edit().putBoolean("live_conversion", checked).apply()
                syncLiveOptionsEnabled(checked)
            })
            addView(cardDivider())
            val (speedRow, speedTabs) = buildSegmentedRowWithTabs(
                title = getString(R.string.setting_live_speed_title),
                subtitle = getString(R.string.setting_live_speed_subtitle),
                options = LiveSpeed.entries.map { it to getString(it.labelRes) },
                selected = LiveSpeed.fromPref(prefs.getString(LiveSpeed.PREF_KEY, LiveSpeed.NORMAL.prefValue)),
            ) { speed ->
                prefs.edit().putString(LiveSpeed.PREF_KEY, speed.prefValue).apply()
            }
            liveSpeedRow = speedRow
            liveSpeedTabs.addAll(speedTabs)
            addView(speedRow)
            addView(cardDivider())
            val (acRow, acSwitch) = buildSwitchRowWithToggle(
                title = getString(R.string.setting_live_auto_commit_title),
                subtitle = getString(R.string.setting_live_auto_commit_subtitle),
                checked = prefs.getBoolean("live_auto_commit", false),
            ) { checked ->
                prefs.edit().putBoolean("live_auto_commit", checked).apply()
            }
            autoCommitRow = acRow
            autoCommitSwitch = acSwitch
            syncLiveOptionsEnabled(liveEnabled)
            addView(acRow)
            addView(cardDivider())
            addView(buildSwitchRow(
                title = getString(R.string.setting_learning_title),
                subtitle = getString(R.string.setting_learning_subtitle),
                checked = prefs.getBoolean("learning", true),
            ) { checked ->
                prefs.edit().putBoolean("learning", checked).apply()
            })
            addView(cardDivider())
            addView(buildSwitchRow(
                title = getString(R.string.setting_early_corrections_title),
                subtitle = getString(R.string.setting_early_corrections_subtitle),
                checked = prefs.getBoolean("early_corrections", true),
            ) { checked ->
                prefs.edit().putBoolean("early_corrections", checked).apply()
            })
            addView(cardDivider())
            addView(buildSwitchRow(
                title = getString(R.string.setting_next_word_title),
                subtitle = getString(R.string.setting_next_word_subtitle),
                checked = prefs.getBoolean("next_word", true),
            ) { checked ->
                prefs.edit().putBoolean("next_word", checked).apply()
            })
            addView(cardDivider())
            val (userDictRow, userDictSub) = buildActionRowWithSubtitle(
                title = getString(R.string.setting_user_dict_title),
                subtitle = userDictionarySubtitle(),
            ) {
                showUserDictionaryDialog()
            }
            userDictSubtitle = userDictSub
            addView(userDictRow)
            addView(cardDivider())
            addView(buildActionRow(
                title = getString(R.string.setting_clear_learning_title),
                subtitle = getString(R.string.setting_clear_learning_subtitle),
            ) {
                showClearLearningDialog(prefs)
            })
        }, cardParams())

        // Try Typing Section
        root.addView(sectionTitle(getString(R.string.section_try_typing)))
        root.addView(card {
            val field = EditText(this@MainActivity).apply {
                id = android.R.id.edit
                hint = getString(R.string.try_typing_hint)
                minLines = 3
                textSize = 16f
                setTextColor(palette.ink)
                setHintTextColor(palette.muted)
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = inputBoxBackground(focused = false)
                setOnFocusChangeListener { _, hasFocus ->
                    background = inputBoxBackground(focused = hasFocus)
                }
            }
            addView(field, LinearLayout.LayoutParams(-1, dp(136)).apply {
                setMargins(dp(14), dp(14), dp(14), dp(14))
            })
        }, cardParams())

        // Guide & About Section
        root.addView(sectionTitle(getString(R.string.section_guide_about)))
        root.addView(card {
            addView(buildTipRow(getString(R.string.tip_kana_badge), getString(R.string.tip_kana_desc)))
            addView(cardDivider())
            addView(buildTipRow(getString(R.string.tip_switch_badge), getString(R.string.tip_switch_desc)))
            addView(cardDivider())
            addView(buildTipRow(getString(R.string.tip_live_badge), getString(R.string.tip_live_desc)))
            addView(cardDivider())
            addView(buildTipRow(getString(R.string.tip_convert_badge), getString(R.string.tip_convert_desc)))
            addView(cardDivider())
            addView(buildTipRow(getString(R.string.tip_datetime_badge), getString(R.string.tip_datetime_desc)))
            addView(cardDivider())
            addView(buildTipRow(getString(R.string.tip_user_dict_badge), getString(R.string.tip_user_dict_desc)))
            addView(cardDivider())
            addView(buildTipRow(getString(R.string.tip_hardware_badge), getString(R.string.tip_hardware_desc)))
            addView(cardDivider())
            addView(buildTipRow(getString(R.string.tip_emoji_badge), getString(R.string.tip_emoji_desc)))
            addView(cardDivider())
            addView(buildActionRow(getString(R.string.about_review_title), getString(R.string.about_review_subtitle)) {
                openPlayStoreListing()
            })
            addView(cardDivider())
            addView(buildActionRow(getString(R.string.about_privacy_title), getString(R.string.about_privacy_subtitle)) {
                showPrivacyPolicyDialog()
            })
            addView(cardDivider())
            addView(buildActionRow(getString(R.string.about_github_title), REPO_URL) {
                showRepositoryDialog()
            })
            addView(cardDivider())
            addView(buildActionRow(getString(R.string.about_licenses_title), getString(R.string.about_licenses_subtitle)) {
                showLicensesDialog()
            })
        }, cardParams(bottom = 8))

        scrollView = ScrollView(this).apply {
            setBackgroundColor(palette.pageBg)
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            addView(root, LinearLayout.LayoutParams(-1, -2))
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars())
                val keyboard = insets.getInsets(android.view.WindowInsets.Type.ime())
                view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, keyboard.bottom))
                insets
            }
        }
        setContentView(scrollView)

        savedInstanceState?.getInt(STATE_SCROLL_Y, 0)?.takeIf { it > 0 }?.let { y ->
            scrollView.post { scrollView.scrollTo(0, y) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::scrollView.isInitialized) outState.putInt(STATE_SCROLL_Y, scrollView.scrollY)
    }

    override fun onResume() {
        super.onResume()
        KeyboardSubtype.sync(this)
        val enabled = getSystemService(InputMethodManager::class.java)
            .enabledInputMethodList.any { it.packageName == packageName }
        updateSetupState(enabled)
        userDictSubtitle?.text = userDictionarySubtitle()
    }

    private fun applySystemBars() {
        window.decorView.setBackgroundColor(palette.pageBg)
        val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        val appearance = if (palette.isDark) 0 else mask
        window.insetsController?.setSystemBarsAppearance(appearance, mask)
    }

    private fun buildHeader(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val mark = ImageView(this).apply {
            setImageResource(R.drawable.commonime_mark)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        row.addView(mark, LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginEnd = dp(14) })

        val titleColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val primaryTitle = getString(R.string.app_name)
        titleRow.addView(TextView(this).apply {
            text = primaryTitle
            textSize = 20.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.ink)
        })
        val versionName = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull()
        if (!versionName.isNullOrBlank()) {
            titleRow.addView(TextView(this).apply {
                text = "v$versionName"
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(palette.accentText)
                setPadding(dp(8), dp(2), dp(8), dp(2))
                background = KeyboardStyle.rounded(palette.accentContainer, 10f * density)
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(10) })
        }
        titleColumn.addView(titleRow)
        if (primaryTitle != "Japanese CommonIME") {
            titleColumn.addView(TextView(this).apply {
                text = "Japanese CommonIME"
                textSize = 13.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(palette.muted)
            }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(1) })
        }
        titleColumn.addView(TextView(this).apply {
            text = getString(R.string.header_subtitle)
            textSize = 12f
            setTextColor(palette.muted)
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(2) })
        row.addView(titleColumn, LinearLayout.LayoutParams(0, -2, 1f))
        return row
    }

    private fun buildSetupCard(): View = card {
        statusBanner = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        statusIcon = TextView(this@MainActivity).apply {
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            includeFontPadding = false
            gravity = Gravity.CENTER
        }
        statusBanner.addView(statusIcon, LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginEnd = dp(10) })
        statusText = TextView(this@MainActivity).apply {
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
        }
        statusBanner.addView(statusText, LinearLayout.LayoutParams(0, -2, 1f))
        addView(statusBanner, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(12), dp(12), dp(12), dp(10))
        })

        val actions = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(12), dp(12))
        }
        enableButton = pillButton(getString(R.string.setup_enable_button, getString(R.string.app_name)), primary = false) {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        pickerButton = pillButton(getString(R.string.setup_picker_button), primary = true) {
            getSystemService(InputMethodManager::class.java).showInputMethodPicker()
        }
        actions.addView(enableButton, LinearLayout.LayoutParams(-1, dp(46)).apply { bottomMargin = dp(8) })
        actions.addView(pickerButton, LinearLayout.LayoutParams(-1, dp(46)))
        actions.addView(TextView(this@MainActivity).apply {
            text = getString(R.string.setup_offline_note)
            textSize = 11.5f
            setLineSpacing(0f, 1.25f)
            setTextColor(palette.muted)
        }, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(10)
            marginStart = dp(4)
            marginEnd = dp(4)
        })
        addView(actions)
    }

    private fun updateSetupState(enabled: Boolean) {
        if (enabled) {
            statusBanner.background = KeyboardStyle.rounded(palette.tonalCardBg, 14f * density)
            statusIcon.text = "✓"
            statusIcon.setTextColor(palette.onAccent)
            statusIcon.background = KeyboardStyle.rounded(palette.accent, 12f * density)
            statusText.text = getString(R.string.setup_status_enabled, getString(R.string.app_name))
            statusText.setTextColor(palette.accentText)
            stylePillButton(enableButton, primary = false)
            stylePillButton(pickerButton, primary = true)
        } else {
            statusBanner.background = KeyboardStyle.rounded(palette.tonalWarningBg, 14f * density)
            statusIcon.text = "!"
            statusIcon.setTextColor(palette.tonalWarningInk)
            statusIcon.background = KeyboardStyle.rounded(Color.TRANSPARENT, 12f * density, palette.tonalWarningInk, maxOf(1, (1.5f * density).toInt()))
            statusText.text = getString(R.string.setup_status_needed)
            statusText.setTextColor(palette.tonalWarningInk)
            stylePillButton(enableButton, primary = true)
            stylePillButton(pickerButton, primary = false)
        }
    }

    private fun pillButton(label: String, primary: Boolean, action: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 14.5f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        setPadding(dp(16), 0, dp(16), 0)
        stylePillButton(this, primary)
        setOnClickListener { action() }
    }

    private fun stylePillButton(button: TextView, primary: Boolean) {
        if (primary) {
            button.setTextColor(palette.onAccent)
            button.background = KeyboardStyle.rippleRounded(
                fillColor = palette.accent,
                rippleColor = palette.accentPressed,
                radiusPx = 23f * density,
            )
        } else {
            button.setTextColor(palette.ink)
            button.background = KeyboardStyle.rippleRounded(
                fillColor = palette.segmentTrackBg,
                rippleColor = palette.pressed,
                radiusPx = 23f * density,
                strokeColor = palette.cardBorder,
                strokeWidthPx = maxOf(1, density.toInt()),
            )
        }
    }

    private fun sectionTitle(title: String): TextView = TextView(this).apply {
        text = title
        textSize = 12.5f
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.04f
        setTextColor(palette.accentText)
        setPadding(dp(6), dp(2), dp(6), dp(8))
    }

    private fun cardParams(bottom: Int = 18) = LinearLayout.LayoutParams(-1, -2).apply {
        bottomMargin = dp(bottom)
    }

    private fun card(content: LinearLayout.() -> Unit): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = KeyboardStyle.rounded(
            fillColor = palette.cardBg,
            radiusPx = 20f * density,
            strokeColor = palette.cardBorder,
            strokeWidthPx = maxOf(1, density.toInt()),
        )
        clipToOutline = true
        content()
    }

    private fun cardDivider(): View = View(this).apply {
        setBackgroundColor(palette.divider)
        layoutParams = LinearLayout.LayoutParams(-1, maxOf(1, (0.75f * density).toInt())).apply {
            marginStart = dp(16)
            marginEnd = dp(16)
        }
    }

    private fun <T> buildSegmentedRow(
        title: String,
        subtitle: String,
        options: List<Pair<T, String>>,
        selected: T,
        onSelect: (T) -> Unit,
    ): View = buildSegmentedRowWithTabs(title, subtitle, options, selected, onSelect).first

    private fun <T> buildSegmentedRowWithTabs(
        title: String,
        subtitle: String,
        options: List<Pair<T, String>>,
        selected: T,
        onSelect: (T) -> Unit,
    ): Pair<View, List<TextView>> {
        val block = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        block.addView(TextView(this).apply {
            text = title
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.ink)
        })
        block.addView(TextView(this).apply {
            text = subtitle
            textSize = 12.5f
            setTextColor(palette.muted)
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2); bottomMargin = dp(10) })

        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = KeyboardStyle.rounded(palette.segmentTrackBg, 14f * density)
        }
        var current = selected
        val items = mutableListOf<Pair<T, TextView>>()
        fun updateSelection() {
            items.forEach { (value, view) ->
                val active = value == current
                view.setTextColor(if (active) palette.onAccent else palette.ink)
                view.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                view.background = if (active) {
                    KeyboardStyle.rounded(palette.accent, 11f * density)
                } else {
                    KeyboardStyle.rippleRounded(Color.TRANSPARENT, palette.pressed, 11f * density)
                }
            }
        }
        val compact = options.size >= 4
        options.forEach { (value, label) ->
            val tab = TextView(this).apply {
                text = label
                textSize = if (compact) 12f else 13.5f
                isSingleLine = true
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                val hPad = dp(if (compact) 2 else 8)
                setPadding(hPad, dp(8), hPad, dp(8))
                setOnClickListener {
                    if (isEnabled && current != value) {
                        current = value
                        updateSelection()
                        onSelect(value)
                    }
                }
            }
            items += value to tab
            track.addView(tab, LinearLayout.LayoutParams(0, dp(38), 1f))
        }
        updateSelection()
        block.addView(track, LinearLayout.LayoutParams(-1, -2))
        return block to items.map { it.second }
    }

    private fun buildSwitchRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        onChanged: (Boolean) -> Unit,
    ): View = buildSwitchRowWithToggle(title, subtitle, checked, onChanged).first

    private fun buildSwitchRowWithToggle(
        title: String,
        subtitle: String,
        checked: Boolean,
        onChanged: (Boolean) -> Unit,
    ): Pair<View, SwitchCompat> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setPadding(dp(16), dp(14), dp(14), dp(14))
            background = KeyboardStyle.rippleRounded(Color.TRANSPARENT, palette.pressed, 0f)
        }
        val textCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        textCol.addView(TextView(this).apply {
            text = title
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.ink)
        })
        textCol.addView(TextView(this).apply {
            text = subtitle
            textSize = 12.5f
            setLineSpacing(0f, 1.2f)
            setTextColor(palette.muted)
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) })
        row.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(12) })

        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        val toggle = SwitchCompat(this).apply {
            isChecked = checked
            thumbTintList = ColorStateList(states, intArrayOf(palette.onAccent, palette.switchThumbOff))
            trackTintList = ColorStateList(states, intArrayOf(palette.accent, palette.switchTrackOff))
            setOnCheckedChangeListener { _, isChecked -> onChanged(isChecked) }
        }
        row.addView(toggle, LinearLayout.LayoutParams(-2, -2))
        row.setOnClickListener { if (toggle.isEnabled) toggle.toggle() }
        return row to toggle
    }

    private fun buildTipRow(badge: String, description: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        row.addView(TextView(this).apply {
            text = badge
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.accentText)
            setPadding(dp(8), dp(3), dp(8), dp(3))
            background = KeyboardStyle.rounded(palette.accentContainer, 8f * density)
        }, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(6) })
        row.addView(TextView(this).apply {
            text = description
            textSize = 13.5f
            setLineSpacing(0f, 1.25f)
            setTextColor(palette.ink)
        })
        return row
    }

    private fun buildActionRow(title: String, subtitle: String, action: () -> Unit): View =
        buildActionRowWithSubtitle(title, subtitle, action).first

    private fun buildActionRowWithSubtitle(
        title: String,
        subtitle: String,
        action: () -> Unit,
    ): Pair<View, TextView> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = KeyboardStyle.rippleRounded(Color.TRANSPARENT, palette.pressed, 0f)
            setOnClickListener { action() }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = title
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.ink)
        })
        val sub = TextView(this).apply {
            text = subtitle
            textSize = 12.5f
            setTextColor(palette.muted)
        }
        col.addView(sub, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) })
        row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply {
            text = "›"
            textSize = 22f
            setTextColor(palette.muted)
        })
        return row to sub
    }

    private fun userDictionarySubtitle(): String {
        val count = userDictionary.entries().size
        return getString(R.string.setting_user_dict_subtitle, count)
    }

    private fun dialogContext() = ContextThemeWrapper(
        this,
        if (palette.isDark) com.google.android.material.R.style.Theme_Material3_Dark_Dialog_Alert
        else com.google.android.material.R.style.Theme_Material3_Light_Dialog_Alert,
    )

    private fun showUserDictionaryDialog() {
        val entries = userDictionary.entries()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
        var dialogRef: androidx.appcompat.app.AlertDialog? = null

        val ioRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun ioButton(label: String, enabled: Boolean = true, onClick: () -> Unit) = TextView(this).apply {
            text = label
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isEnabled = enabled
            isClickable = enabled
            isFocusable = enabled
            setTextColor(if (enabled) palette.accentText else palette.muted)
            alpha = if (enabled) 1f else 0.45f
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = KeyboardStyle.rippleRounded(
                palette.cardBg,
                if (enabled) palette.pressed else palette.cardBg,
                10f * density,
                palette.divider,
                maxOf(1, (1f * density).toInt()),
            )
            if (enabled) setOnClickListener { onClick() }
        }
        ioRow.addView(
            ioButton(getString(R.string.action_import)) {
                dialogRef?.dismiss()
                runCatching {
                    importDictionaryLauncher.launch(arrayOf("text/*", "application/json", "application/zip", "*/*"))
                }.onFailure {
                    Toast.makeText(this, getString(R.string.toast_file_picker_failed), Toast.LENGTH_SHORT).show()
                }
            },
            LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) },
        )
        ioRow.addView(
            ioButton(getString(R.string.action_export), enabled = entries.isNotEmpty()) {
                dialogRef?.dismiss()
                runCatching {
                    exportDictionaryLauncher.launch(UserDictionary.DEFAULT_EXPORT_FILENAME)
                }.onFailure {
                    Toast.makeText(this, getString(R.string.toast_save_picker_failed), Toast.LENGTH_SHORT).show()
                }
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        container.addView(ioRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        container.addView(TextView(this).apply {
            text = getString(R.string.user_dict_format_note)
            textSize = 11.5f
            setLineSpacing(0f, 1.25f)
            setTextColor(palette.muted)
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        container.addView(View(this).apply {
            setBackgroundColor(palette.divider)
        }, LinearLayout.LayoutParams(-1, maxOf(1, (0.75f * density).toInt())).apply { bottomMargin = dp(6) })

        if (entries.isEmpty()) {
            container.addView(TextView(this).apply {
                text = getString(R.string.user_dict_empty)
                textSize = 13.5f
                setLineSpacing(0f, 1.3f)
                setTextColor(palette.muted)
                setPadding(dp(4), dp(8), dp(4), dp(8))
            })
        } else {
            val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            entries.forEachIndexed { idx, word ->
                if (idx > 0) {
                    listCol.addView(View(this).apply {
                        setBackgroundColor(palette.divider)
                        layoutParams = LinearLayout.LayoutParams(-1, maxOf(1, (0.75f * density).toInt()))
                    })
                }
                val itemRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    isClickable = true
                    isFocusable = true
                    setPadding(dp(6), dp(10), dp(6), dp(10))
                    background = KeyboardStyle.rippleRounded(Color.TRANSPARENT, palette.pressed, 10f * density)
                    setOnClickListener {
                        dialogRef?.dismiss()
                        showEditUserWordDialog(word)
                    }
                }
                val textCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                textCol.addView(TextView(this).apply {
                    text = word.surface
                    textSize = 15f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(palette.ink)
                })
                textCol.addView(TextView(this).apply {
                    text = word.reading
                    textSize = 12.5f
                    setTextColor(palette.muted)
                })
                itemRow.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f))
                itemRow.addView(TextView(this).apply {
                    text = getString(R.string.action_edit)
                    textSize = 12.5f
                    setTextColor(palette.accentText)
                    setPadding(dp(8), dp(4), dp(4), dp(4))
                })
                listCol.addView(itemRow, LinearLayout.LayoutParams(-1, -2))
            }
            val scroll = ScrollView(this).apply {
                addView(listCol, LinearLayout.LayoutParams(-1, -2))
            }
            val maxHeight = (resources.displayMetrics.heightPixels * 0.45f).toInt().coerceAtLeast(dp(180))
            container.addView(scroll, LinearLayout.LayoutParams(-1, minOf(maxHeight, dp(entries.size * 64 + 12))))
        }
        dialogRef = MaterialAlertDialogBuilder(dialogContext())
            .setTitle(getString(R.string.user_dict_dialog_title, entries.size))
            .setView(container)
            .setPositiveButton(getString(R.string.action_add_word)) { _, _ -> showEditUserWordDialog(null) }
            .setNegativeButton(getString(R.string.action_close), null)
            .show()
    }

    private fun exportUserDictionaryTo(uri: Uri) {
        val entries = userDictionary.entries()
        if (entries.isEmpty()) {
            Toast.makeText(this, getString(R.string.toast_export_empty), Toast.LENGTH_SHORT).show()
            return
        }
        val tsv = UserDictionary.formatTsv(entries)
        val ok = runCatching {
            contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(tsv.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("OutputStream unavailable")
        }.isSuccess
        Toast.makeText(
            this,
            if (ok) getString(R.string.toast_export_success, entries.size)
            else getString(R.string.toast_export_failed),
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun importUserDictionaryFrom(uri: Uri) {
        val bytes = runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > UserDictionary.MAX_IMPORT_BYTES) return@use null
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
        }.getOrElse {
            Toast.makeText(this, getString(R.string.toast_file_read_failed), Toast.LENGTH_SHORT).show()
            return
        }
        if (bytes == null) {
            Toast.makeText(this, getString(R.string.toast_file_too_large), Toast.LENGTH_SHORT).show()
            return
        }
        val parsed = UserDictionary.parseImportBytes(bytes)
        if (parsed.words.isEmpty()) {
            Toast.makeText(
                this,
                getString(R.string.toast_import_empty),
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        showImportConfirmDialog(parsed)
    }

    private fun showImportConfirmDialog(parsed: UserDictionaryParseResult) {
        val existingCount = userDictionary.entries().size
        val preview = parsed.words.take(3).joinToString("\n") { "・${it.reading} → ${it.surface}" }
        val more = if (parsed.words.size > 3) getString(R.string.import_confirm_more, parsed.words.size - 3) else ""
        val skippedNote = if (parsed.skippedInvalid > 0) getString(R.string.import_confirm_skipped, parsed.skippedInvalid) else ""
        val message = "${getString(R.string.import_confirm_found, parsed.words.size)}$skippedNote\n\n$preview$more"

        fun applyImport(replaceExisting: Boolean) {
            val result = userDictionary.importWords(parsed.words, replaceExisting = replaceExisting)
            userDictSubtitle?.text = userDictionarySubtitle()
            val summary = if (result.skippedDuplicates > 0 || result.truncated > 0) {
                val sub = buildList {
                    if (result.skippedDuplicates > 0) add(getString(R.string.import_result_dup, result.skippedDuplicates))
                    if (result.truncated > 0) add(getString(R.string.import_result_truncated, result.truncated, UserDictionary.MAX_ENTRIES))
                }.joinToString(" · ")
                getString(R.string.import_result_summary_with_notes, result.added, sub)
            } else {
                getString(R.string.import_result_summary, result.added)
            }
            Toast.makeText(this, summary, Toast.LENGTH_LONG).show()
            showUserDictionaryDialog()
        }

        val builder = MaterialAlertDialogBuilder(dialogContext())
            .setTitle(getString(R.string.import_confirm_title))
            .setMessage(message)
            .setPositiveButton(getString(if (existingCount > 0) R.string.import_action_append else R.string.import_action_import)) { _, _ ->
                applyImport(replaceExisting = false)
            }
            .setNegativeButton(getString(R.string.action_cancel)) { _, _ -> showUserDictionaryDialog() }
        if (existingCount > 0) {
            builder.setNeutralButton(getString(R.string.import_action_replace)) { _, _ ->
                applyImport(replaceExisting = true)
            }
        }
        builder.show()
    }

    private fun showEditUserWordDialog(existing: UserWord?) {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
        fun fieldLabel(text: String) = TextView(this).apply {
            this.text = text
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.muted)
        }
        fun styledInput(hintText: String, initial: String) = EditText(this).apply {
            hint = hintText
            setText(initial)
            textSize = 15.5f
            setTextColor(palette.ink)
            setHintTextColor(palette.muted)
            isSingleLine = true
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = inputBoxBackground(focused = false)
            setOnFocusChangeListener { _, hasFocus -> background = inputBoxBackground(focused = hasFocus) }
        }
        val readingInput = styledInput(getString(R.string.word_reading_hint), existing?.reading.orEmpty())
        val surfaceInput = styledInput(getString(R.string.word_surface_hint), existing?.surface.orEmpty())

        form.addView(fieldLabel(getString(R.string.word_reading_label)))
        form.addView(readingInput, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4); bottomMargin = dp(12) })
        form.addView(fieldLabel(getString(R.string.word_surface_label)))
        form.addView(surfaceInput, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })

        val builder = MaterialAlertDialogBuilder(dialogContext())
            .setTitle(getString(if (existing == null) R.string.word_dialog_add_title else R.string.word_dialog_edit_title))
            .setView(form)
            .setPositiveButton(getString(R.string.action_save)) { _, _ ->
                val r = readingInput.text.toString()
                val s = surfaceInput.text.toString()
                val ok = if (existing == null) userDictionary.addOrUpdate(r, s)
                else userDictionary.replace(existing, r, s)
                if (ok) {
                    userDictSubtitle?.text = userDictionarySubtitle()
                    Toast.makeText(this, getString(R.string.toast_word_saved), Toast.LENGTH_SHORT).show()
                    showUserDictionaryDialog()
                } else {
                    Toast.makeText(this, getString(R.string.toast_word_missing_fields), Toast.LENGTH_SHORT).show()
                    showEditUserWordDialog(existing)
                }
            }
            .setNegativeButton(getString(R.string.action_cancel)) { _, _ -> showUserDictionaryDialog() }
        if (existing != null) {
            builder.setNeutralButton(getString(R.string.action_delete)) { _, _ ->
                userDictionary.remove(existing.reading, existing.surface)
                userDictSubtitle?.text = userDictionarySubtitle()
                Toast.makeText(this, getString(R.string.toast_word_deleted, existing.surface), Toast.LENGTH_SHORT).show()
                showUserDictionaryDialog()
            }
        }
        builder.show()
    }

    private fun showClearLearningDialog(prefs: android.content.SharedPreferences) {
        MaterialAlertDialogBuilder(dialogContext())
            .setTitle(getString(R.string.clear_learning_dialog_title))
            .setMessage(getString(R.string.clear_learning_dialog_message))
            .setPositiveButton(getString(R.string.action_clear)) { _, _ ->
                runCatching { filesDir.resolve("learning.bin").delete() }
                EmojiHistory(getSharedPreferences("emoji_history", MODE_PRIVATE)).clear()
                prefs.edit().putLong(KeyboardLayoutPrefs.PREF_LEARNING_RESET_EPOCH, System.currentTimeMillis()).apply()
                Toast.makeText(this, getString(R.string.toast_learning_cleared), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun inputBoxBackground(focused: Boolean) = KeyboardStyle.rounded(
        fillColor = palette.inputBg,
        radiusPx = 14f * density,
        strokeColor = if (focused) palette.accentText else palette.cardBorder,
        strokeWidthPx = maxOf(1, (if (focused) 1.5f else 1f).times(density).toInt()),
    )

    private fun openPlayStoreListing() {
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
            .setPackage("com.android.vending")
        val openedMarket = runCatching { startActivity(marketIntent) }.isSuccess
        if (openedMarket) return
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
        runCatching { startActivity(webIntent) }.onFailure {
            Toast.makeText(this, getString(R.string.toast_play_store_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun showPrivacyPolicyDialog() {
        val isJapanese = resources.configuration.locales[0]?.language == "ja"
        val filename = if (isJapanese) "PRIVACY_POLICY.txt" else "PRIVACY_POLICY_en.txt"
        val policy = assets.open(filename).bufferedReader().use { it.readText() }
        showTextDialog(getString(R.string.about_privacy_title), policy)
    }

    private fun showRepositoryDialog() {
        MaterialAlertDialogBuilder(dialogContext())
            .setTitle(getString(R.string.about_github_title))
            .setMessage(getString(R.string.repo_dialog_message, REPO_URL))
            .setPositiveButton(getString(R.string.action_open_browser)) { _, _ ->
                runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL)))
                }.onFailure {
                    Toast.makeText(this, getString(R.string.toast_browser_failed), Toast.LENGTH_SHORT).show()
                }
            }
            .setNeutralButton(getString(R.string.action_copy_url)) { _, _ ->
                getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("Repository URL", REPO_URL))
                Toast.makeText(this, getString(R.string.toast_url_copied), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(getString(R.string.action_close), null)
            .show()
    }

    private fun showLicensesDialog() {
        val sections = listOf(
            null to "licenses/THIRD_PARTY_NOTICES.md",
            "Apache License, Version 2.0 (APACHE-2.0.txt)" to "licenses/APACHE-2.0.txt",
            "LLVM Exceptions to the Apache 2.0 License (LLVM-EXCEPTION.txt)" to "licenses/LLVM-EXCEPTION.txt",
            "UniDic (BSD License)" to "licenses/unidic/BSD.txt",
            "Unicode License V3 (UNICODE.txt)" to "licenses/UNICODE.txt",
            "Web NDL Authorities / NDLSH (NOTICE.txt)" to "licenses/ndlsh/NOTICE.txt",
            "Wikidata (NOTICE.txt)" to "licenses/wikidata/NOTICE.txt",
            "公共データ利用規約第1.0版 出典URL一覧 (pdl10/SOURCES.txt)" to "licenses/pdl10/SOURCES.txt",
        )
        val combined = sections.mapNotNull { (header, path) ->
            val body = runCatching { assets.open(path).bufferedReader().use { it.readText().trim() } }.getOrNull()
                ?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            if (header == null) body else "──── $header ────\n\n$body"
        }.joinToString("\n\n")
        showTextDialog(getString(R.string.licenses_dialog_title), combined)
    }

    private fun showTextDialog(title: String, message: String) {
        MaterialAlertDialogBuilder(dialogContext())
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(getString(R.string.action_close), null)
            .show()
    }

    private companion object {
        const val STATE_SCROLL_Y = "scroll_y"
        const val REPO_URL = "https://github.com/manpukuichiro/CommonIME_Android"
    }
}
