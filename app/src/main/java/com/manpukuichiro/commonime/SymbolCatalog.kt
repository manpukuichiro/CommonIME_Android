package com.manpukuichiro.commonime

/**
 * Categorized Japanese & general symbol catalog plus half-width/full-width conversion helpers.
 */
object SymbolCatalog {
    data class Category(
        val id: String,
        val titleRes: Int,
        val symbols: List<String>,
    )

    val categories: List<Category> = listOf(
        Category(
            id = "common",
            titleRes = R.string.symbol_cat_common,
            symbols = listOf(
                "・", "ー", "〜", "…", "、", "。", "！", "？",
                "「", "」", "『", "』", "（", "）", "【", "】",
                "※", "〒", "￥", "＄", "％", "＆", "＠", "＃",
                "＊", "＋", "－", "＝", "／", "：", "；", "＿",
                "｜", "＼", "々", "〇",
            ),
        ),
        Category(
            id = "brackets",
            titleRes = R.string.symbol_cat_brackets,
            symbols = listOf(
                "「", "」", "『", "』", "（", "）", "【", "】",
                "［", "］", "｛", "｝", "〈", "〉", "《", "》",
                "〔", "〕", "＜", "＞", "“", "”", "‘", "’",
                "(", ")", "[", "]", "{", "}", "<", ">",
            ),
        ),
        Category(
            id = "arrows",
            titleRes = R.string.symbol_cat_arrows,
            symbols = listOf(
                "→", "←", "↑", "↓", "↔", "⇒", "⇐", "⇔",
                "↗", "↘", "↖", "↙", "○", "●", "◎", "△",
                "▲", "▽", "▼", "□", "■", "◇", "◆", "☆",
                "★", "♪", "♫", "♡", "♥", "♠", "♣", "♦",
                "✓", "✔", "✕", "✖",
            ),
        ),
        Category(
            id = "marks",
            titleRes = R.string.symbol_cat_marks,
            symbols = listOf(
                "※", "・", "…", "‥", "〜", "～", "ー", "―",
                "‐", "－", "〒", "々", "〆", "〇", "§", "¶",
                "†", "‡", "°", "′", "″", "℃", "℉", "№",
                "™", "©", "®", "♭", "♯", "♂", "♀", "•",
            ),
        ),
        Category(
            id = "math",
            titleRes = R.string.symbol_cat_math,
            symbols = listOf(
                "＋", "－", "×", "÷", "＝", "≠", "≒", "＜",
                "＞", "≦", "≧", "±", "∞", "√", "∴", "∵",
                "∠", "⊥", "∥", "π", "％", "‰", "℃", "㎡",
                "㎥", "㎞", "㎏", "㎝", "㎜", "ℓ", "€", "£",
                "¢", "∆",
            ),
        ),
        Category(
            id = "fullwidth",
            titleRes = R.string.symbol_cat_fullwidth,
            symbols = listOf(
                "１", "２", "３", "４", "５", "６", "７", "８", "９", "０",
                "＠", "＃", "￥", "＄", "％", "＆", "－", "＋", "（", "）",
                "／", "＊", "＂", "＇", "：", "；", "！", "？", "＝", "＿",
                "，", "．", "＜", "＞", "［", "］", "｛", "｝", "～", "｜",
                "＼", "＾", "｀",
            ),
        ),
    )

    /** Converts ASCII digits, letters, symbols, ¥, and space to full-width equivalents. */
    fun toFullWidth(text: String): String {
        if (text.isEmpty()) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(toFullWidthChar(ch))
        }
        return sb.toString()
    }

    fun toFullWidthChar(ch: Char): Char = when {
        ch == ' ' -> '\u3000'
        ch == '¥' -> '￥'
        ch in '!'..'~' -> (ch.code + 0xFEE0).toChar()
        else -> ch
    }

    /** Converts full-width ASCII variants and ￥/full-width space back to half-width. */
    fun toHalfWidth(text: String): String {
        if (text.isEmpty()) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(toHalfWidthChar(ch))
        }
        return sb.toString()
    }

    fun toHalfWidthChar(ch: Char): Char = when {
        ch == '\u3000' -> ' '
        ch == '￥' -> '¥'
        ch in '\uFF01'..'\uFF5E' -> (ch.code - 0xFEE0).toChar()
        else -> ch
    }

    /** Exact hiragana readings mapped to commonly used Japanese/general symbols. */
    val readingSymbols: Map<String, List<String>> = mapOf(
        // 注釈・反復・郵便
        "こめ" to listOf("※"),
        "こめじるし" to listOf("※"),
        "しめ" to listOf("〆"),
        "のま" to listOf("々"),
        "おなじ" to listOf("々", "〃"),
        "くりかえし" to listOf("々", "ゝ", "ゞ", "〃"),
        "ゆうびん" to listOf("〒"),
        "ゆうびんばんごう" to listOf("〒"),
        "せくしょん" to listOf("§"),
        "だんらく" to listOf("¶"),
        // 中黒・リーダー・波・区切り
        "てん" to listOf("・", "…", "‥", "•"),
        "なかぐろ" to listOf("・"),
        "ぽち" to listOf("・", "•"),
        "さんてん" to listOf("…", "‥"),
        "りーだー" to listOf("…", "‥"),
        "てんてん" to listOf("…", "‥"),
        "なみ" to listOf("〜", "～", "~"),
        "から" to listOf("〜", "～"),
        "ちるだ" to listOf("〜", "～", "~"),
        "だっしゅ" to listOf("―", "ー", "－"),
        "はいふん" to listOf("‐", "－", "-", "ー"),
        "あんだーばー" to listOf("＿", "_"),
        "かせん" to listOf("＿", "_"),
        "すらっしゅ" to listOf("／", "/"),
        "ばっくすらっしゅ" to listOf("＼", "\\"),
        "えんまーく" to listOf("￥", "¥"),
        // 感嘆符・疑問符・ASCII記号
        "びっくり" to listOf("！", "!", "！？"),
        "かんたんふ" to listOf("！", "!"),
        "はてな" to listOf("？", "?", "！？"),
        "ぎもんふ" to listOf("？", "?"),
        "ころん" to listOf("：", ":"),
        "せみころん" to listOf("；", ";"),
        "あっと" to listOf("＠", "@"),
        "あっとまーく" to listOf("＠", "@"),
        "しゃーぷ" to listOf("＃", "#", "♯"),
        "いげた" to listOf("＃", "#"),
        "はっしゅ" to listOf("＃", "#"),
        "あんど" to listOf("＆", "&"),
        "あすたりすく" to listOf("＊", "*"),
        "どる" to listOf("＄", "$"),
        "ゆーろ" to listOf("€"),
        "ぽんど" to listOf("£"),
        // 括弧類
        "かっこ" to listOf("（）", "「」", "『』", "【】", "［］", "〈〉", "《》", "〔〕", "｛｝", "()"),
        "かぎかっこ" to listOf("「」", "『』", "「", "」"),
        "すみつき" to listOf("【】", "【", "】"),
        "すみつきかっこ" to listOf("【】", "【", "】"),
        "まるかっこ" to listOf("（）", "()", "（", "）"),
        "かくかっこ" to listOf("［］", "[]", "［", "］"),
        "だいかっこ" to listOf("［］", "[]", "［", "］"),
        "なみかっこ" to listOf("｛｝", "{}", "｛", "｝"),
        "ちゅうかっこ" to listOf("｛｝", "{}", "｛", "｝"),
        "やまかっこ" to listOf("〈〉", "《》", "＜＞", "<>"),
        "いんよう" to listOf("“”", "\"\"", "‘’"),
        // 矢印
        "やじるし" to listOf("→", "←", "↑", "↓", "↔", "⇒", "⇐", "⇔", "↗", "↘"),
        "みぎ" to listOf("→", "⇒"),
        "みぎやじるし" to listOf("→", "⇒"),
        "ひだり" to listOf("←", "⇐"),
        "ひだりやじるし" to listOf("←", "⇐"),
        "うえ" to listOf("↑"),
        "うえやじるし" to listOf("↑"),
        "した" to listOf("↓"),
        "したやじるし" to listOf("↓"),
        "さゆう" to listOf("↔", "⇔"),
        // 図形・装飾
        "まる" to listOf("○", "●", "◎", "〇"),
        "にじゅうまる" to listOf("◎"),
        "くろまる" to listOf("●", "•"),
        "しろまる" to listOf("○", "〇"),
        "さんかく" to listOf("△", "▲", "▽", "▼"),
        "しかく" to listOf("□", "■", "◇", "◆"),
        "ひしがた" to listOf("◇", "◆"),
        "だいや" to listOf("◇", "◆", "♦"),
        "ほし" to listOf("☆", "★"),
        "おんぷ" to listOf("♪", "♫", "♭", "♯"),
        "はーと" to listOf("♡", "♥"),
        "ちぇっく" to listOf("✓", "✔"),
        "ばつ" to listOf("×", "✕", "✖"),
        "ぺけ" to listOf("×", "✕", "✖"),
        "すぺーど" to listOf("♠"),
        "くらぶ" to listOf("♣"),
        "おす" to listOf("♂"),
        "めす" to listOf("♀"),
        // 数学・単位・商業記号
        "ぷらす" to listOf("＋", "+"),
        "たす" to listOf("＋", "+"),
        "まいなす" to listOf("－", "-"),
        "かける" to listOf("×"),
        "わる" to listOf("÷"),
        "いこーる" to listOf("＝", "=", "≠", "≒"),
        "のっといこーる" to listOf("≠"),
        "にありーいこーる" to listOf("≒"),
        "ぷらまい" to listOf("±"),
        "ぷらすまいなす" to listOf("±"),
        "しょうなり" to listOf("＜", "<", "≦"),
        "だいなり" to listOf("＞", ">", "≧"),
        "むげん" to listOf("∞"),
        "むげんだい" to listOf("∞"),
        "るーと" to listOf("√"),
        "ぱい" to listOf("π"),
        "ゆえに" to listOf("∴"),
        "なぜなら" to listOf("∵"),
        "ぱーせんと" to listOf("％", "%"),
        "ぱーみる" to listOf("‰"),
        "ど" to listOf("℃", "°", "℉"),
        "せっし" to listOf("℃"),
        "へいほうめーとる" to listOf("㎡"),
        "りっぽうめーとる" to listOf("㎥"),
        "きろめーとる" to listOf("㎞"),
        "きろぐらむ" to listOf("㎏"),
        "せんちめーとる" to listOf("㎝"),
        "みりめーとる" to listOf("㎜"),
        "りっとる" to listOf("ℓ"),
        "なんばー" to listOf("№"),
        "こぴーらいと" to listOf("©"),
        "とれーどまーく" to listOf("™", "®"),
        // 汎用記号一覧
        "きごう" to listOf(
            "※", "・", "→", "←", "↑", "↓", "☆", "★",
            "○", "●", "◎", "△", "□", "♪", "〒", "〜",
            "…", "【】", "『』", "「」", "（）",
        ),
    )

    /** Returns dynamic symbol candidates for an exact hiragana reading (e.g. `こめ → ※`). */
    fun candidatesForReading(reading: String): List<Candidate> {
        val list = readingSymbols[reading] ?: return emptyList()
        return list.map { Candidate(it, NativeEngine.FLAG_DYNAMIC, "") }
    }
}
