package com.manpukuichiro.commonime

import android.content.ClipData
import android.content.ClipboardManager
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
        root.addView(sectionTitle("外観"))
        root.addView(card {
            addView(buildSegmentedRow(
                title = "カラーテーマ",
                subtitle = "キーボードと設定画面の配色",
                options = listOf(
                    ThemeMode.SYSTEM to "自動",
                    ThemeMode.LIGHT to "ライト",
                    ThemeMode.DARK to "ダーク",
                ),
                selected = KeyboardStyle.themeMode(this@MainActivity),
            ) { mode ->
                if (KeyboardStyle.themeMode(this@MainActivity) != mode) {
                    KeyboardStyle.setThemeMode(this@MainActivity, mode)
                    recreate()
                }
            })
        }, cardParams())

        // Keyboard Section
        root.addView(sectionTitle("キーボード"))
        root.addView(card {
            addView(buildSegmentedRow(
                title = "日本語キーボード",
                subtitle = "英語入力は常にQWERTYを使用します",
                options = listOf(
                    "flick" to "フリック",
                    "qwerty" to "QWERTY",
                ),
                selected = prefs.getString("japanese_layout", "flick") ?: "flick",
            ) { layout ->
                prefs.edit().putString("japanese_layout", layout).apply()
                KeyboardSubtype.sync(this@MainActivity)
            })
            addView(cardDivider())
            addView(buildSegmentedRow(
                title = "候補の表示行数",
                subtitle = "入力中の文字を保ったまま切り替わります",
                options = listOf(
                    1 to "1行",
                    2 to "2行",
                ),
                selected = prefs.getInt("candidate_rows", 2).coerceIn(1, 2),
            ) { rows ->
                prefs.edit().putInt("candidate_rows", rows).apply()
            })
            addView(cardDivider())
            addView(buildSwitchRow(
                title = "フリックの十字ガイドを表示",
                subtitle = "押下中に入力方向のガイドを表示します",
                checked = prefs.getBoolean("flick_guide", true),
            ) { checked ->
                prefs.edit().putBoolean("flick_guide", checked).apply()
            })
            addView(cardDivider())
            addView(buildSwitchRow(
                title = "QWERTYに数字キー段を表示",
                subtitle = "QWERTY配列の最上段に 1〜0 の数字キーを表示します（オフにすると画面を広く使えます）",
                checked = KeyboardLayoutPrefs.qwertyNumberRow(prefs),
            ) { checked ->
                prefs.edit().putBoolean(KeyboardLayoutPrefs.PREF_QWERTY_NUMBER_ROW, checked).apply()
            })
            addView(cardDivider())
            addView(buildSegmentedRow(
                title = "キーボードの高さ",
                subtitle = "キーの高さを好みに合わせて調整します",
                options = KeyboardHeight.entries.map { it to it.label },
                selected = KeyboardLayoutPrefs.height(prefs),
            ) { height ->
                prefs.edit().putString(KeyboardLayoutPrefs.PREF_HEIGHT, height.prefValue).apply()
            })
            addView(cardDivider())
            addView(buildSegmentedRow(
                title = "片手モード",
                subtitle = "縦画面でキーボードを片側に寄せます（横のボタンで切替・解除可）",
                options = OneHandedMode.entries.map { it to it.label },
                selected = KeyboardLayoutPrefs.oneHanded(prefs),
            ) { mode ->
                prefs.edit().putString(KeyboardLayoutPrefs.PREF_ONE_HANDED, mode.prefValue).apply()
            })
            addView(cardDivider())
            addView(buildSwitchRow(
                title = "キー操作時の振動",
                subtitle = "キーを押したときに軽く振動します（端末のバイブ設定に従います）",
                checked = KeyboardLayoutPrefs.hapticEnabled(prefs),
            ) { checked ->
                prefs.edit().putBoolean(KeyboardLayoutPrefs.PREF_HAPTIC, checked).apply()
            })
        }, cardParams())

        // Conversion & Learning Section
        root.addView(sectionTitle("変換と学習"))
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
                title = "ライブ変換を使う",
                subtitle = "確定するまで全体を1つとして自動変換し、候補欄に全文候補（カタカナや先頭候補を含む）を表示します。候補タップや右下「確定」で確定、左右操作や長押しで文節編集・区切り伸縮に入れます。",
                checked = liveEnabled,
            ) { checked ->
                prefs.edit().putBoolean("live_conversion", checked).apply()
                syncLiveOptionsEnabled(checked)
            })
            addView(cardDivider())
            val (speedRow, speedTabs) = buildSegmentedRowWithTabs(
                title = "ライブ変換の反応速度",
                subtitle = "入力してから自動で変換が始まるまでの待ち時間（最速は2文字以上で即時変換）",
                options = LiveSpeed.entries.map { it to it.label },
                selected = LiveSpeed.fromPref(prefs.getString(LiveSpeed.PREF_KEY, LiveSpeed.NORMAL.prefValue)),
            ) { speed ->
                prefs.edit().putString(LiveSpeed.PREF_KEY, speed.prefValue).apply()
            }
            liveSpeedRow = speedRow
            liveSpeedTabs.addAll(speedTabs)
            addView(speedRow)
            addView(cardDivider())
            val (acRow, acSwitch) = buildSwitchRowWithToggle(
                title = "句点・長文で自動確定",
                subtitle = "ライブ変換中、句点（。！？）の入力後や長い文になったときに前半を自動で確定します。句点直後は「戻す」で未確定に戻せます。",
                checked = prefs.getBoolean("live_auto_commit", true),
            ) { checked ->
                prefs.edit().putBoolean("live_auto_commit", checked).apply()
            }
            autoCommitRow = acRow
            autoCommitSwitch = acSwitch
            syncLiveOptionsEnabled(liveEnabled)
            addView(acRow)
            addView(cardDivider())
            addView(buildSwitchRow(
                title = "選んだ候補をこの端末で学習する",
                subtitle = "辞書・変換・学習は端末の中だけで動きます",
                checked = prefs.getBoolean("learning", true),
            ) { checked ->
                prefs.edit().putBoolean("learning", checked).apply()
            })
            addView(cardDivider())
            addView(buildSwitchRow(
                title = "打ち間違いの補正候補を上位に表示",
                subtitle = "オン：フリックの打ち損じ（例：ありがとえ→ありがとう）の補正候補を、入力どおりの先頭候補とカタカナの次に最大2件表示します。入力どおりの読みで自然な語になる場合は上げません。オフ：入力どおりの候補をすべて表示した後に並べます。",
                checked = prefs.getBoolean("early_corrections", true),
            ) { checked ->
                prefs.edit().putBoolean("early_corrections", checked).apply()
            })
            addView(cardDivider())
            addView(buildSwitchRow(
                title = "確定後に次の語を予測",
                subtitle = "確定直後に続きそうな語（例：ありがとう→ございます）を候補欄に表示します。直前の文は順位付けにだけ使い、保存しません。パスワード欄・学習禁止の欄では表示しません。",
                checked = prefs.getBoolean("next_word", true),
            ) { checked ->
                prefs.edit().putBoolean("next_word", checked).apply()
            })
            addView(cardDivider())
            val (userDictRow, userDictSub) = buildActionRowWithSubtitle(
                title = "ユーザー辞書（単語登録）",
                subtitle = userDictionarySubtitle(),
            ) {
                showUserDictionaryDialog()
            }
            userDictSubtitle = userDictSub
            addView(userDictRow)
            addView(cardDivider())
            addView(buildActionRow(
                title = "学習データと絵文字履歴を消去",
                subtitle = "変換の学習結果と最近使った絵文字のみを削除します（設定・ユーザー辞書は残ります）",
            ) {
                showClearLearningDialog(prefs)
            })
        }, cardParams())

        // Try Typing Section
        root.addView(sectionTitle("入力を試す"))
        root.addView(card {
            val field = EditText(this@MainActivity).apply {
                id = android.R.id.edit
                hint = "ここをタップして入力を試す"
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
        root.addView(sectionTitle("操作ガイド・このアプリについて"))
        root.addView(card {
            addView(buildTipRow("あ・い・う・え・お", "フリックは中央・左・上・右・下で入力。QWERTYは nihongo → にほんご のようにローマ字入力します。"))
            addView(cardDivider())
            addView(buildTipRow("あa / ぁA", "左下のキーで日英を切り替え、スペースキーの長押しでキーボード一覧を開きます。歯車アイコンから設定、「?123」で数字・記号を開けます。"))
            addView(cardDivider())
            addView(buildTipRow("変換・確定", "候補をタップすると確定。「変換」で候補選択、変換中の削除は元の読みに戻します。学習した候補は長押しで削除でき、「きょう」「いま」などで日付・時刻も入力できます。"))
            addView(cardDivider())
            addView(buildTipRow("絵文字", "顔のキーからカテゴリ選択・検索が使えます。長押しで肌の色を選択。履歴はこの端末だけに保存し、学習オフやパスワード欄では記録しません。"))
            addView(cardDivider())
            addView(buildActionRow("Google Play でレビューを書く", "使い心地の感想や改善要望をストアからお寄せください") {
                openPlayStoreListing()
            })
            addView(cardDivider())
            addView(buildActionRow("プライバシーポリシー", "オフライン動作・データ取り扱いの方針") {
                showPrivacyPolicyDialog()
            })
            addView(cardDivider())
            addView(buildActionRow("ソースコード（GitHub）", REPO_URL) {
                showRepositoryDialog()
            })
            addView(cardDivider())
            addView(buildActionRow("OSS ライセンス・出典", "オープンソースライブラリ・辞書・言語モデルのライセンス情報") {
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
        titleRow.addView(TextView(this).apply {
            text = "日本語共通ライブ入力"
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
        titleColumn.addView(TextView(this).apply {
            text = "Japanese CommonIME"
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.muted)
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(1) })
        titleColumn.addView(TextView(this).apply {
            text = "日本語フリック / QWERTY · オフライン変換"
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
        enableButton = pillButton("1. ${getString(R.string.app_name)}を有効にする", primary = false) {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        pickerButton = pillButton("2. キーボードを選ぶ", primary = true) {
            getSystemService(InputMethodManager::class.java).showInputMethodPicker()
        }
        actions.addView(enableButton, LinearLayout.LayoutParams(-1, dp(46)).apply { bottomMargin = dp(8) })
        actions.addView(pickerButton, LinearLayout.LayoutParams(-1, dp(46)))
        actions.addView(TextView(this@MainActivity).apply {
            text = "※ 有効化時に OS の注意表示が出ますが、本アプリは通信権限を持たず完全オフラインで動作します。"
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
            statusText.text = "${getString(R.string.app_name)}は有効です"
            statusText.setTextColor(palette.accentText)
            stylePillButton(enableButton, primary = false)
            stylePillButton(pickerButton, primary = true)
        } else {
            statusBanner.background = KeyboardStyle.rounded(palette.tonalWarningBg, 14f * density)
            statusIcon.text = "!"
            statusIcon.setTextColor(palette.tonalWarningInk)
            statusIcon.background = KeyboardStyle.rounded(Color.TRANSPARENT, 12f * density, palette.tonalWarningInk, maxOf(1, (1.5f * density).toInt()))
            statusText.text = "最初に、次の2つを設定してください"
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
        return "メールアドレスや定型文などを登録（現在 ${count} 件）"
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
            ioButton("インポート") {
                dialogRef?.dismiss()
                runCatching {
                    importDictionaryLauncher.launch(arrayOf("text/*", "application/json", "application/zip", "*/*"))
                }.onFailure {
                    Toast.makeText(this, "ファイル選択を開けませんでした", Toast.LENGTH_SHORT).show()
                }
            },
            LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) },
        )
        ioRow.addView(
            ioButton("エクスポート", enabled = entries.isNotEmpty()) {
                dialogRef?.dismiss()
                runCatching {
                    exportDictionaryLauncher.launch(UserDictionary.DEFAULT_EXPORT_FILENAME)
                }.onFailure {
                    Toast.makeText(this, "保存先選択を開けませんでした", Toast.LENGTH_SHORT).show()
                }
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        container.addView(ioRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        container.addView(View(this).apply {
            setBackgroundColor(palette.divider)
        }, LinearLayout.LayoutParams(-1, maxOf(1, (0.75f * density).toInt())).apply { bottomMargin = dp(6) })

        if (entries.isEmpty()) {
            container.addView(TextView(this).apply {
                text = "まだ単語が登録されていません。\n「単語を追加」から読みと変換先（メールアドレス・名前・定型文など）を登録できます。"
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
                    text = "編集"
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
            .setTitle("ユーザー辞書（${entries.size} 件）")
            .setView(container)
            .setPositiveButton("単語を追加") { _, _ -> showEditUserWordDialog(null) }
            .setNegativeButton("閉じる", null)
            .show()
    }

    private fun exportUserDictionaryTo(uri: Uri) {
        val entries = userDictionary.entries()
        if (entries.isEmpty()) {
            Toast.makeText(this, "エクスポートする単語がありません", Toast.LENGTH_SHORT).show()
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
            if (ok) "ユーザー辞書をエクスポートしました（${entries.size} 件）"
            else "エクスポートに失敗しました",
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
            Toast.makeText(this, "ファイルを読み込めませんでした", Toast.LENGTH_SHORT).show()
            return
        }
        if (bytes == null) {
            Toast.makeText(this, "ファイルサイズが大きすぎます（最大 2MB）", Toast.LENGTH_SHORT).show()
            return
        }
        val parsed = UserDictionary.parseImportBytes(bytes)
        if (parsed.words.isEmpty()) {
            Toast.makeText(
                this,
                "取り込める単語が見つかりませんでした（TSV / Gboard ZIP / JSON に対応）",
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        showImportConfirmDialog(parsed)
    }

    private fun showImportConfirmDialog(parsed: UserDictionaryParseResult) {
        val existingCount = userDictionary.entries().size
        val preview = parsed.words.take(3).joinToString("\n") { "・${it.reading} → ${it.surface}" }
        val more = if (parsed.words.size > 3) "\n…ほか ${parsed.words.size - 3} 件" else ""
        val skippedNote = if (parsed.skippedInvalid > 0) "\n（読み込み対象外：${parsed.skippedInvalid} 行）" else ""
        val message = "${parsed.words.size} 件の単語が見つかりました。$skippedNote\n\n$preview$more"

        fun applyImport(replaceExisting: Boolean) {
            val result = userDictionary.importWords(parsed.words, replaceExisting = replaceExisting)
            userDictSubtitle?.text = userDictionarySubtitle()
            val summary = if (result.skippedDuplicates > 0 || result.truncated > 0) {
                val sub = buildList {
                    if (result.skippedDuplicates > 0) add("重複 ${result.skippedDuplicates} 件スキップ")
                    if (result.truncated > 0) add("上限 ${UserDictionary.MAX_ENTRIES} 件超過 ${result.truncated} 件")
                }.joinToString("・")
                "${result.added} 件を取り込みました（$sub）"
            } else {
                "${result.added} 件を取り込みました"
            }
            Toast.makeText(this, summary, Toast.LENGTH_LONG).show()
            showUserDictionaryDialog()
        }

        val builder = MaterialAlertDialogBuilder(dialogContext())
            .setTitle("ユーザー辞書のインポート")
            .setMessage(message)
            .setPositiveButton(if (existingCount > 0) "追加して取り込む" else "取り込む") { _, _ ->
                applyImport(replaceExisting = false)
            }
            .setNegativeButton("キャンセル") { _, _ -> showUserDictionaryDialog() }
        if (existingCount > 0) {
            builder.setNeutralButton("置き換える") { _, _ ->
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
        val readingInput = styledInput("例：めあど", existing?.reading.orEmpty())
        val surfaceInput = styledInput("例：example@gmail.com", existing?.surface.orEmpty())

        form.addView(fieldLabel("よみ（ひらがな・英数字）"))
        form.addView(readingInput, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4); bottomMargin = dp(12) })
        form.addView(fieldLabel("登録する単語・定型文"))
        form.addView(surfaceInput, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })

        val builder = MaterialAlertDialogBuilder(dialogContext())
            .setTitle(if (existing == null) "単語を追加" else "単語を編集")
            .setView(form)
            .setPositiveButton("保存") { _, _ ->
                val r = readingInput.text.toString()
                val s = surfaceInput.text.toString()
                val ok = if (existing == null) userDictionary.addOrUpdate(r, s)
                else userDictionary.replace(existing, r, s)
                if (ok) {
                    userDictSubtitle?.text = userDictionarySubtitle()
                    Toast.makeText(this, "ユーザー辞書に保存しました", Toast.LENGTH_SHORT).show()
                    showUserDictionaryDialog()
                } else {
                    Toast.makeText(this, "よみと単語の両方を入力してください", Toast.LENGTH_SHORT).show()
                    showEditUserWordDialog(existing)
                }
            }
            .setNegativeButton("キャンセル") { _, _ -> showUserDictionaryDialog() }
        if (existing != null) {
            builder.setNeutralButton("削除") { _, _ ->
                userDictionary.remove(existing.reading, existing.surface)
                userDictSubtitle?.text = userDictionarySubtitle()
                Toast.makeText(this, "「${existing.surface}」を削除しました", Toast.LENGTH_SHORT).show()
                showUserDictionaryDialog()
            }
        }
        builder.show()
    }

    private fun showClearLearningDialog(prefs: android.content.SharedPreferences) {
        MaterialAlertDialogBuilder(dialogContext())
            .setTitle("学習データと絵文字履歴を消去")
            .setMessage("変換の学習データと最近使った絵文字の履歴をすべて削除しますか？\nキーボード設定やユーザー辞書は残ります。")
            .setPositiveButton("消去") { _, _ ->
                runCatching { filesDir.resolve("learning.bin").delete() }
                EmojiHistory(getSharedPreferences("emoji_history", MODE_PRIVATE)).clear()
                prefs.edit().putLong(KeyboardLayoutPrefs.PREF_LEARNING_RESET_EPOCH, System.currentTimeMillis()).apply()
                Toast.makeText(this, "学習データと絵文字履歴を消去しました", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("キャンセル", null)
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
            Toast.makeText(this, "Google Play ストアを開けませんでした", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showPrivacyPolicyDialog() {
        val policy = assets.open("PRIVACY_POLICY.txt").bufferedReader().use { it.readText() }
        showTextDialog("プライバシーポリシー", policy)
    }

    private fun showRepositoryDialog() {
        MaterialAlertDialogBuilder(dialogContext())
            .setTitle("ソースコード（GitHub）")
            .setMessage("本アプリのソースコードは以下のGitHubリポジトリで公開しています。\n\n$REPO_URL")
            .setPositiveButton("ブラウザで開く") { _, _ ->
                runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL)))
                }.onFailure {
                    Toast.makeText(this, "ブラウザを開けませんでした", Toast.LENGTH_SHORT).show()
                }
            }
            .setNeutralButton("URLをコピー") { _, _ ->
                getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("Repository URL", REPO_URL))
                Toast.makeText(this, "リポジトリURLをコピーしました", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("閉じる", null)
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
        showTextDialog("出典とライセンス", combined)
    }

    private fun showTextDialog(title: String, message: String) {
        MaterialAlertDialogBuilder(dialogContext())
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("閉じる", null)
            .show()
    }

    private companion object {
        const val STATE_SCROLL_Y = "scroll_y"
        const val REPO_URL = "https://github.com/manpukuichiro/CommonIME_Android"
    }
}
