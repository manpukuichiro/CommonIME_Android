package com.manpukuichiro.commonime

import android.content.ContextWrapper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.*
import java.io.File

@RunWith(AndroidJUnit4::class)
class ConversionIntegrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private fun isolatedContext(): ContextWrapper {
        val base = instrumentation.targetContext
        val directory = File(base.cacheDir,"conversion-test-${System.nanoTime()}").apply { mkdirs() }
        return object : ContextWrapper(base) { override fun getFilesDir() = directory }
    }
    @Test fun invalidInflectionRankingAndNaturalContinuation() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            for ((reading, expected) in listOf("ていじゅんい" to "低順位", "きょういらして" to "今日いらして", "きいろい" to "黄色い")) {
                engine.run(NativeEngine.CLEAR)
                val preview = engine.run(NativeEngine.PREVIEW, reading)
                android.util.Log.i("RankingSync", "$reading: ${preview.candidates.map { it.text }}")
                assertEquals(reading, expected, preview.candidates.first().text)
                if (reading == "ていじゅんい") {
                    val texts = preview.candidates.map { it.text }
                    assertTrue("Invalid split remains available", "貞順い" in texts)
                    assertTrue("Natural compound outranks invalid split: $texts",
                        texts.indexOf("体順位") in 0 until texts.indexOf("貞順い"))
                }
                val formal = engine.run(NativeEngine.BEGIN, reading)
                assertEquals(preview.candidates, formal.candidates.take(preview.candidates.size))
            }
            engine.run(NativeEngine.CLEAR)
            val contextual = engine.run(NativeEngine.PREVIEW, "めいきいたし", context="お言葉を心に")
            assertEquals("銘記いたし", contextual.candidates.first().text)
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun romajiCompositionFinalizationAndDeletionMatchWindows() {
        val input = RomajiInput()
        for ((raw, kana) in listOf("nihongo" to "にほんご", "gakkou" to "がっこう",
            "kon'nichiha" to "こんにちは", "shinnyou" to "しんよう", "kya" to "きゃ")) {
            input.clear()
            raw.forEach { input.append(it.toString()) }
            assertEquals(raw, kana, input.text)
        }
        input.clear(); input.append("kan")
        assertEquals("かn", input.text); assertEquals("かん", input.finalized)
        input.delete(); assertEquals("か", input.text)
        input.clear(); input.append("kanta"); input.delete()
        assertEquals("かん", input.text)
        input.append("a"); assertEquals("かんあ", input.text)
        input.clear(); input.append("nihongo"); input.delete()
        assertEquals("にほん", input.text)
        input.append("go"); assertEquals("にほんご", input.text)
        input.clear(); assertEquals("", input.text); assertEquals("", input.raw)
    }
    @Test fun validWordsResistOvercorrectionWhileTyposRemainUseful() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            val input = RomajiInput()
            for ((raw, expected) in listOf("purojekuto" to "プロジェクト", "tekisetsusei" to "適切性",
                "kanousei" to "可能性", "hitsuyousei" to "必要性", "juuyousei" to "重要性",
                "nihongo" to "日本語")) {
                input.clear(); input.append(raw)
                val preview = engine.run(NativeEngine.PREVIEW, input.finalized, romaji=input.raw)
                assertEquals(raw, expected, preview.candidates.first().text)
                assertEquals(raw, 0, preview.candidates.first().flags and 128)
                val formal = engine.run(NativeEngine.BEGIN, input.finalized, romaji=input.raw)
                assertEquals(preview.candidates, formal.candidates.take(preview.candidates.size))
                // Flick input also benefits from the shared ranking fix.
                assertEquals(expected, engine.run(NativeEngine.PREVIEW, input.finalized).candidates.first().text)
            }
            // Leftover romaji (にhpんご) lets the repair lead; a valid kana reading
            // (にほんごお) keeps its own candidates first and the repair reachable.
            input.clear(); input.append("nihpngo")
            val candidate = engine.run(NativeEngine.PREVIEW, input.finalized, romaji=input.raw).candidates.first()
            assertEquals("日本語", candidate.text)
            assertEquals(128, candidate.flags and 128)
            input.clear(); input.append("nihongoo")
            val candidates = engine.run(NativeEngine.PREVIEW, input.finalized, romaji=input.raw).candidates
            assertEquals(0, candidates.first().flags and 128)
            assertTrue("$candidates", candidates.any { it.text == "日本語" && it.flags and 128 != 0 })
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun naturalHiraganaWordsRankFirstWithoutPromotingAllKana() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            for (raw in listOf("kon'nichiha", "konbanha", "arigatou", "arigatougozaimasu",
                "arigatougozaimashita", "sayounara", "sayonara", "ohayougozaimasu",
                "oyasuminasai", "gomen'nasai", "sumimasen", "douitashimashite",
                "itadakimasu", "gochisousamadeshita", "ittekimasu", "itterasshai",
                "tadaima", "okaerinasai", "omedetougozaimasu", "yoroshiku",
                "mochiron", "naruhodo", "totemo", "kitto", "motto", "zutto",
                "chotto", "chanto", "yukkuri", "sukkari", "tappuri", "yappari", "itsumo")) {
                val input = RomajiInput().apply { append(raw) }
                for (romaji in listOf("", raw)) {
                    engine.run(NativeEngine.CLEAR)
                    val preview = engine.run(NativeEngine.PREVIEW, input.finalized, romaji=romaji)
                    assertEquals(raw, input.finalized, preview.candidates.first().text)
                    assertEquals(raw, 1, preview.candidates.count { it.text == input.finalized })
                    assertEquals(raw, 0, preview.candidates.first().flags and 128)
                    val selected = engine.run(NativeEngine.BEGIN, input.finalized, value=0, romaji=romaji)
                    assertEquals(input.finalized, selected.text)
                    assertEquals(preview.candidates, selected.candidates.take(preview.candidates.size))
                }
            }
            for ((reading, expected) in listOf("にほんご" to "日本語", "かんしゃ" to "感謝",
                "がっこう" to "学校", "てきせつせい" to "適切性")) {
                engine.run(NativeEngine.CLEAR)
                assertEquals(reading, expected, engine.run(NativeEngine.PREVIEW, reading).candidates.first().text)
            }
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun parenthesesOfferMatchingBracketVariants() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            for ((reading, variants) in listOf(
                "（" to listOf("（", "「", "『", "【", "〈", "《", "〔", "［", "｛", "“", "‘", "〝"),
                "）" to listOf("）", "」", "』", "】", "〉", "》", "〕", "］", "｝", "”", "’", "〟"),
                "（）" to listOf("（）", "「」", "『』", "【】", "〈〉", "《》", "〔〕", "［］", "｛｝", "“”", "‘’", "〝〟")
            )) {
                for ((index, expected) in variants.withIndex()) {
                    engine.run(NativeEngine.CLEAR)
                    val preview = engine.run(NativeEngine.PREVIEW, reading)
                    assertEquals(variants, preview.candidates.map { it.text })
                    val selected = engine.run(NativeEngine.BEGIN, reading, value=index)
                    assertEquals(expected, selected.text)
                    assertEquals(preview.candidates, selected.candidates.take(preview.candidates.size))
                }
            }
            for (reading in listOf("「", "」", "「」")) {
                engine.run(NativeEngine.CLEAR)
                assertEquals(reading, engine.run(NativeEngine.PREVIEW, reading).candidates.first().text)
            }
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun trailingLongVowelsOfferWaveVariants() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            for ((raw, expected) in listOf("kon'nichiha-" to "こんにちわ～",
                "kon'nichiwa-" to "こんにちわ～", "arigatou-" to "ありがとう～",
                "konbanha-" to "こんばんわ～", "kon'nichiha--" to "こんにちわ～～")) {
                val input = RomajiInput().apply { append(raw) }
                for (romaji in listOf("", raw)) {
                    engine.run(NativeEngine.CLEAR)
                    val preview = engine.run(NativeEngine.PREVIEW, input.finalized, romaji=romaji)
                    val index = preview.candidates.indexOfFirst { it.text == expected }
                    assertTrue("$raw: ${preview.candidates}", index in 0..5)
                    assertEquals(1, preview.candidates.count { it.text == expected })
                    assertTrue(preview.candidates.any { it.text == input.finalized })
                    assertEquals(expected, engine.run(NativeEngine.BEGIN, input.finalized,
                        value=index, romaji=romaji).text)
                }
            }
            for (reading in listOf("こんにちは", "こーひ", "すーぱーまーけっと")) {
                engine.run(NativeEngine.CLEAR)
                assertFalse(engine.run(NativeEngine.PREVIEW, reading).candidates.any { it.text.contains("～") })
            }
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun literalKatakanaIsAlwaysNearTheTop() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            for ((raw, expected) in listOf("nihongo" to "ニホンゴ", "kon'nichiha" to "コンニチハ",
                "arigatou" to "アリガトウ", "purojekuto" to "プロジェクト",
                "a" to "ア", "kya" to "キャ", "ko-hi-" to "コーヒー",
                "nihongoo" to "ニホンゴオ", "kon'nichiha-" to "コンニチハー")) {
                val input = RomajiInput().apply { append(raw) }
                for (romaji in listOf("", raw)) {
                    engine.run(NativeEngine.CLEAR)
                    val preview = engine.run(NativeEngine.PREVIEW, input.finalized, romaji=romaji)
                    val index = preview.candidates.indexOfFirst { it.text == expected }
                    assertTrue("$raw: ${preview.candidates}", index in 0..1)
                    assertEquals(1, preview.candidates.count { it.text == expected })
                    assertEquals(0, preview.candidates[index].flags and 128)
                    val selected = engine.run(NativeEngine.BEGIN, input.finalized, value=index, romaji=romaji)
                    assertEquals(expected, selected.text)
                    assertEquals(preview.candidates, selected.candidates.take(preview.candidates.size))
                }
            }
            engine.run(NativeEngine.CLEAR)
            val input = ComposingReading().apply { append("kyouhaiitenki", true); repeat(5) { move(-1) } }
            val preview = engine.run(NativeEngine.PREVIEW, input.target)
            assertEquals("キョウハ", preview.candidates[1].text)
            assertFalse(preview.candidates.any { it.text == "キョウハイイテンキ" })
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun windowsCommonWordsAndNominalCompoundsRankNaturally() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            for ((raw, expected) in listOf("teijun'i" to "低順位",
                "kiiroi" to "黄色い", "jouhou" to "情報", "settei" to "設定",
                "youjoufuuryokuhatsuden" to "洋上風力発電", "shizengengoshori" to "自然言語処理")) {
                val input = RomajiInput().apply { append(raw) }
                for (romaji in listOf("", raw)) {
                    engine.run(NativeEngine.CLEAR)
                    val preview = engine.run(NativeEngine.PREVIEW, input.finalized, romaji=romaji)
                    assertEquals(raw, expected, preview.candidates.first().text)
                    val selected = engine.run(NativeEngine.BEGIN, input.finalized, value=0, romaji=romaji)
                    assertEquals(expected, selected.text)
                    assertEquals(preview.candidates, selected.candidates.take(preview.candidates.size))
                }
            }
            for (romaji in listOf("", "kanji")) {
                engine.run(NativeEngine.CLEAR)
                val preview = engine.run(NativeEngine.PREVIEW, "かんじ", romaji=romaji)
                val top = preview.candidates.first().text
                assertTrue("kanji top=$top", top == "漢字" || top == "感じ")
                assertTrue(preview.candidates.take(3).any { it.text == "漢字" })
                assertTrue(preview.candidates.take(3).any { it.text == "感じ" })
                val selected = engine.run(NativeEngine.BEGIN, "かんじ", value=0, romaji=romaji)
                assertEquals(top, selected.text)
                assertEquals(preview.candidates, selected.candidates.take(preview.candidates.size))
            }
            engine.run(NativeEngine.CLEAR)
            assertTrue(engine.run(NativeEngine.PREVIEW, "いくかい").candidates.any { it.text == "行くかい" })
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun windowsCorrectedPrefixPredictionsStayReachable() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            for (raw in listOf("odaibakaihjnkou", "odaibakahinkou", "odaibakaiihinkou")) {
                engine.run(NativeEngine.CLEAR)
                val input = RomajiInput().apply { append(raw) }
                val preview = engine.run(NativeEngine.PREVIEW, input.finalized, romaji=raw)
                // A valid kana reading keeps its own candidates first (Windows eaf9954);
                // leftover romaji letters let the repair lead on Android.
                val reachable = if (input.finalized.any { it in 'a'..'z' }) preview.candidates.take(8) else preview.candidates
                assertTrue("$raw: ${preview.candidates}", reachable.any { it.text == "お台場海浜公園駅" })
            }
            engine.run(NativeEngine.CLEAR)
            val preview = engine.run(NativeEngine.PREVIEW, "こんにちは、にほんご。")
            assertTrue("${preview.candidates.map { it.text }}", preview.candidates.any { it.text == "こんにちは、日本語。" })
            assertEquals("コンニチハ、ニホンゴ。", preview.candidates[1].text)
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun windowsOctoberConversionImprovements() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            fun preview(reading: String, context: String = "", romaji: String = ""): List<Candidate> {
                engine.run(NativeEngine.CLEAR)
                return engine.run(NativeEngine.PREVIEW, reading, context, romaji = romaji).candidates
                    .also { android.util.Log.i("WindowsSync127", "$context|$reading: ${it.take(6).map { c -> c.text }}") }
            }
            // A particle continuing committed text stays a particle (not ヲ/野/二).
            for ((context, reading, expected) in listOf(
                Triple("本", "を", "を"), Triple("「日本」", "の", "の"), Triple("学校", "にいく", "に行く"))) {
                assertEquals("$context|$reading", expected, preview(reading, context).first().text)
            }
            // Brackets are their own segments and keep the clause inside visible.
            val quoted = preview("「にほんご」").first().text
            assertEquals("「日本語」", quoted)
            // Text before punctuation converts on the first preview, too.
            val punctuated = preview("きょうは、いいてんき").first().text
            assertTrue(punctuated, punctuated.startsWith("今日は、"))
            // Direction readings offer arrows on the first page without displacing the word.
            val arrows = preview("やじるし")
            assertTrue(arrows.map { it.text }.toString(), arrows.take(8).any { it.text == "→" })
            val right = preview("みぎ")
            assertEquals("右", right.first().text)
            assertTrue(right.map { it.text }.toString(), right.any { it.text == "→" })
            // Ligature kana are not offered as conversions.
            assertFalse(preview("こと").any { it.text == "ヿ" })
            assertFalse(preview("より").any { it.text == "ゟ" })
            // Unchanged readings always precede inferred corrections, in preview and conversion.
            for (raw in listOf("nihpngo", "odaibakaihjnkou", "kanousei")) {
                val input = RomajiInput().apply { append(raw) }
                val candidates = preview(input.finalized, romaji = raw)
                val leads = input.finalized.none { it in 'a'..'z' }
                val boundary = candidates.indexOfFirst { (it.flags and 128 != 0) == leads }
                if (boundary >= 0) {
                    assertTrue("$raw: $candidates", candidates.drop(boundary).all { (it.flags and 128 != 0) == leads })
                }
                val formal = engine.run(NativeEngine.BEGIN, input.finalized, romaji = raw).candidates
                assertEquals(candidates, formal.take(candidates.size))
            }
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun flickSlipsAreRepairedOnTheFirstPage() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            fun preview(reading: String, slot: Int): List<Candidate> {
                engine.run(NativeEngine.CORRECTION_SLOT, value = slot)
                engine.run(NativeEngine.CLEAR)
                return engine.run(NativeEngine.PREVIEW, reading).candidates
                    .also { android.util.Log.i("FlickSlip", "$slot|$reading: ${it.take(8).map { c -> c.label }}") }
            }
            // Same key, neighboring direction (う→え, ご→げ) and neighboring key (か→さ).
            for ((typed, expected) in listOf("ありがとえ" to "ありがとう", "にほんげ" to "日本語",
                "さいしゃ" to "会社")) {
                val early = preview(typed, 1)
                val index = early.indexOfFirst { it.text == expected && it.flags and 128 != 0 }
                assertTrue("$typed: ${early.map { it.label }}", index in 1..3)
                assertEquals(0, early.first().flags and 128)
                val formal = engine.run(NativeEngine.BEGIN, typed).candidates
                assertEquals(early, formal.take(early.size))
                // Windows order: every unchanged candidate first.
                val late = preview(typed, 0)
                val first = late.indexOfFirst { it.flags and 128 != 0 }
                assertTrue("$typed: $late", first < 0 || late.drop(first).all { it.flags and 128 != 0 })
            }
            // Exact readings are unaffected: literal katakana second, repairs (ありがと) not on the first page.
            for (word in listOf("ありがとう", "にほんご", "かいしゃ")) {
                val exact = preview(word, 1)
                assertEquals(0, exact.first().flags and 128)
                assertTrue("$word: ${exact.map { it.label }}", exact.take(8).none { it.flags and 128 != 0 })
            }
            assertEquals("ありがとう", preview("ありがとう", 1).first().text)
            assertEquals("アリガトウ", preview("ありがとう", 1)[1].text)
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun nextWordsFollowCommittedText() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            fun next(context: String) = engine.run(NativeEngine.NEXT_WORD, context = context).candidates
                .also { android.util.Log.i("NextWord", "$context: ${it.map { c -> c.text }}") }
            for ((context, expected) in listOf("ありがとう" to "ございます", "よろしくお願い" to "いたします",
                "今日は" to "", "お疲れ様" to "でした")) {
                val words = next(context)
                assertTrue("$context: $words", words.size in 1..8)
                assertTrue("$context: $words", words.all { it.text.isNotEmpty() && !it.text.startsWith(context) })
                if (expected.isNotEmpty()) assertTrue("$context: $words", words.take(4).any { it.text.startsWith(expected) })
            }
            // Only the current clause counts, and a finished sentence suggests nothing.
            assertEquals(next("ありがとう"), next("昨日は、ありがとう"))
            assertTrue(next("ありがとう。").isEmpty())
            assertTrue(next("").isEmpty())
            assertTrue(next("ありがとう ").isEmpty())
            // Sentence-ending expressions (polite, casual, past, symbols, emoji) also suggest nothing.
            for (finished in listOf(
                "ありがとうございました", "ありがとうございます", "よろしくお願いします",
                "お疲れ様でした", "確認しました", "大丈夫です", "いいですね", "行くよ",
                "そうだね", "分かりました", "食べました", "こんにちは", "確認した",
                "ありがとう…", "ありがとう😊",
            )) {
                val words = next(finished)
                assertTrue("Expected no next-word after '$finished', got $words", words.isEmpty())
            }
            // High-confidence phrases stay clean without low-confidence noise.
            val thanks = next("ありがとう").map { it.text }
            assertFalse("Unexpected noise after ありがとう: $thanks", "セール" in thanks || "浜村" in thanks)
            val apology = next("申し訳").map { it.text }
            assertTrue("Expected ありません/ございません after 申し訳: $apology", apology.any { it.startsWith("ありません") })
            // A later reading never reuses next-word suggestions as its preview.
            val preview = engine.run(NativeEngine.PREVIEW, "ございます")
            val formal = engine.run(NativeEngine.BEGIN, "ございます")
            assertEquals(preview.candidates, formal.candidates.take(preview.candidates.size))
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun leadingPartsAndAssembledWordsBecomeCandidates() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            fun prefixes(reading: String): List<Candidate> {
                val started = SystemClock.uptimeMillis()
                return engine.run(NativeEngine.PREFIXES, reading).candidates.also {
                    android.util.Log.i("PrefixProbe", "$reading ${SystemClock.uptimeMillis() - started}ms: ${it.map { c -> c.text + "/" + c.correctedReading }}")
                }
            }
            // ひだかや is not a word: its leading 日高 can be committed alone.
            val parts = prefixes("ひだかや")
            assertTrue("$parts", parts.size in 1..2)
            assertEquals("日高", parts.first().text)
            assertEquals("ひだか", parts.first().correctedReading)
            assertTrue(parts.all { it.flags and NativeEngine.FLAG_PREFIX != 0 })
            assertEquals("日高", prefixes("ひだかやで").first().text)
            // A reading that is a word, or too short, has none.
            for (reading in listOf("ありがとう", "にほんご", "かいしゃ", "あか")) assertTrue(reading, prefixes(reading).isEmpty())
            // 日高 + 屋 assembled once is offered for the whole reading next time, first even with context.
            fun preview(context: String = "", private: Boolean = false) = engine.run(NativeEngine.CLEAR).let {
                engine.run(NativeEngine.PREVIEW, "ひだかや", context, privateMode = private).candidates
            }
            assertFalse(preview().any { it.text == "日高屋" })
            engine.run(NativeEngine.LEARN_JOINED, "ひだかや", "日高屋")
            assertEquals("日高屋", preview().first().text)
            assertEquals("日高屋", preview("今日は").first().text)
            // The keyboard hides leading-part candidates behind a learned top choice.
            assertTrue(preview().first().flags and NativeEngine.FLAG_LEARNED != 0)
            assertFalse(preview(private = true).any { it.text == "日高屋" })
            val shown = preview()
            val formal = engine.run(NativeEngine.BEGIN, "ひだかや")
            assertEquals("日高屋", formal.text)
            assertEquals(shown, formal.candidates.take(shown.size))
            // Learning stays with the reading.
            engine.run(NativeEngine.CLEAR)
            assertFalse(engine.run(NativeEngine.PREVIEW, "ひだか").candidates.any { it.text == "日高屋" })
            // Private input never learns.
            engine.run(NativeEngine.LEARN_JOINED, "よしのや", "吉野屋", privateMode = true)
            engine.run(NativeEngine.CLEAR)
            assertFalse(engine.run(NativeEngine.PREVIEW, "よしのや").candidates.any { it.text == "吉野屋" })
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun singleKanjiAreCompleteAndCommonFirst() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            fun singles(reading: String): List<String> {
                engine.run(NativeEngine.CLEAR)
                return engine.run(NativeEngine.PREVIEW, reading).candidates
                    .map { it.text }.filter { it.length == 1 && it[0] in '一'..'鿿' }
            }
            // Every UniDic single kanji of the busiest reading, past the former 32 limit.
            val kou = singles("こう")
            assertEquals(81, kou.size)
            for (common in "港効候稿郊鉱康厚") assertTrue("$common: $kou", common.toString() in kou)
            // 常用漢字 before uncommon ones, whatever their model order.
            fun before(list: List<String>, common: String, rare: String) =
                assertTrue("$common before $rare: $list", list.indexOf(common) in 0 until list.indexOf(rare))
            before(kou, "効", "劫"); before(kou, "康", "羹")
            val shou = singles("しょう")
            before(shou, "勝", "妾"); before(shou, "正", "頌")
            val ka = singles("か")
            before(ka, "花", "戈"); before(ka, "家", "歟")
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun windowsNovemberCoreChanges() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            // 99a5785: a long name whose reading cannot spell it (鹿児島市立吉野小学校 read よしの) is gone.
            engine.run(NativeEngine.CLEAR)
            val yoshinoya = engine.run(NativeEngine.PREVIEW, "よしのや").candidates.map { it.text }
            assertTrue("$yoshinoya", yoshinoya.none { it.startsWith("鹿児島市立吉野小学校") })
            // 63d20a0: moving a boundary (ひだか|や), choosing 日高 + 屋 and committing learns ひだかや → 日高屋.
            engine.run(NativeEngine.CLEAR)
            engine.run(NativeEngine.SEGMENT, "ひだかや")
            var state = engine.run(NativeEngine.SHORTEN)
            assertEquals(2, state.segmentCount)
            state = engine.run(NativeEngine.SELECT, value = state.candidates.indexOfFirst { it.text == "日高" })
            state = engine.run(NativeEngine.NEXT_SEGMENT)
            state = engine.run(NativeEngine.SELECT, value = state.candidates.indexOfFirst { it.text == "屋" })
            assertEquals("日高屋", state.text)
            engine.run(NativeEngine.LEARN)
            engine.run(NativeEngine.CLEAR)
            assertEquals("日高屋", engine.run(NativeEngine.PREVIEW, "ひだかや").candidates.first().text)
            // The full-analysis Begin keeps the restored word first, too.
            engine.run(NativeEngine.CLEAR)
            assertEquals("日高屋", engine.run(NativeEngine.SEGMENT, "ひだかや").text)
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun windowsDecemberCoreChanges() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            // ccd9279 + 4d5a971: corpus-frequency-prioritized dictionary + Neural Reranker v7 + LM v4
            // + distilled int8 Transformer 2nd-stage reranker (matches Windows CoreTests 4d5a971).
            engine.run(NativeEngine.CLEAR)
            val kitai = engine.run(NativeEngine.PREVIEW, "きたい").candidates
            assertTrue("きたい top 3 should include 期待: ${kitai.take(5).map { it.text }}",
                kitai.take(3).any { it.text == "期待" })
            for ((reading, expected) in listOf(
                "きたいする" to "期待する",
                "しじょうさいだい" to "史上最大",
                "しんしふく" to "紳士服",
                "しかごにうつった" to "シカゴに移った",
            )) {
                engine.run(NativeEngine.CLEAR)
                val candidates = engine.run(NativeEngine.PREVIEW, reading).candidates
                assertEquals("$reading: ${candidates.take(5).map { it.text }}", expected, candidates.first().text)
            }
            // a9ff973: incremental beam-cache reuse matches a cold converter identically.
            val full = "きょうはいいてんき"
            for (len in 1..full.length) {
                engine.run(NativeEngine.CLEAR)
                engine.run(NativeEngine.PREVIEW, full.substring(0, len))
            }
            engine.run(NativeEngine.CLEAR)
            val warm = engine.run(NativeEngine.PREVIEW, full).candidates
            NativeEngine(ctx).use { coldEngine ->
                val cold = coldEngine.run(NativeEngine.PREVIEW, full).candidates
                assertEquals(cold, warm)
            }
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun liveConversionAndStemContinuation() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            // Live conversion converts incrementally, focuses the trailing segment, and locks edited segments.
            var state = engine.run(NativeEngine.LIVE_UPDATE, "きょうは", value = 1)
            assertEquals("今日は", state.text)
            assertEquals(state.segmentCount - 1, state.segment)

            state = engine.run(NativeEngine.LIVE_UPDATE, "きょうはあめです", value = 1)
            assertEquals("今日は雨です", state.text)
            assertTrue(state.segmentCount >= 2)

            // Move to an earlier segment, pick an alternate candidate, and verify it stays locked on further typing.
            state = engine.run(NativeEngine.PREVIOUS_SEGMENT)
            val prevSegment = state.segment
            val altIndex = state.candidates.indexOfFirst { it.text != state.candidates[state.selected].text }
            assertTrue(altIndex >= 0)
            state = engine.run(NativeEngine.SELECT, value = altIndex)
            val lockedPrefix = state.text.substring(0, state.end)
            assertEquals(prevSegment, state.segment)

            state = engine.run(NativeEngine.LIVE_UPDATE, "きょうはあめですあした", value = 1)
            assertTrue("Locked prefix lost: expected start=$lockedPrefix actual=${state.text}",
                state.text.startsWith(lockedPrefix))
            assertTrue("Tail should convert: ${state.text}", state.text.endsWith("明日"))
            assertEquals(state.segmentCount - 1, state.segment)

            // Shrinking past locked segments unlocks cleanly and reconverts.
            state = engine.run(NativeEngine.LIVE_UPDATE, "きょう", value = 1)
            assertEquals("今日", state.text)

            // LIVE_COMMIT finalizes an unconverted tail cleanly.
            val committed = engine.run(NativeEngine.LIVE_COMMIT, "きょうはいいてんき")
            assertEquals("今日はいい天気", committed.text)

            // Trailing isolated punctuation skips back to the preceding meaningful segment.
            engine.run(NativeEngine.CLEAR)
            state = engine.run(NativeEngine.LIVE_UPDATE, "きょうはあめです", value = 1)
            // Lock trailing segment so appending 。 creates a standalone trailing 。 segment.
            state = engine.run(NativeEngine.SELECT, value = state.selected)
            state = engine.run(NativeEngine.LIVE_UPDATE, "きょうはあめです。", value = 1)
            assertTrue("Expected non-punctuation segment focused: ${state.candidates.map { it.text }}",
                state.candidates.size >= 2 && state.candidates.first().text != "。")

            // Boundary resize (SHORTEN) works inside live conversion and locks the resized segment.
            engine.run(NativeEngine.CLEAR)
            engine.run(NativeEngine.LIVE_UPDATE, "ひだかや", value = 1)
            state = engine.run(NativeEngine.SHORTEN)
            assertEquals(2, state.segmentCount)
            assertTrue("Shortened segment should offer 日高: ${state.candidates.map { it.text }}",
                state.candidates.any { it.text == "日高" })

            // Flick-slip early correction also appears on the first page in live conversion.
            engine.run(NativeEngine.CORRECTION_SLOT, value = 1)
            engine.run(NativeEngine.CLEAR)
            val slipLive = engine.run(NativeEngine.LIVE_UPDATE, "ありがとえ", value = 1).candidates
            val repairIdx = slipLive.indexOfFirst { it.text == "ありがとう" && it.flags and 128 != 0 }
            assertTrue("Live slip repair should be on first page: ${slipLive.take(6).map { it.label }}", repairIdx in 1..3)
            engine.run(NativeEngine.CORRECTION_SLOT, value = 0)

            // Same-line stem continuation (すご+く → く, たのし+い → い) vs noun (渋谷+く → 区).
            for ((reading, context, expected) in listOf(
                Triple("く", "すご", "く"),
                Triple("く", "今日はすご", "く"),
                Triple("く", "凄", "く"),
                Triple("く", "渋谷", "区"),
                Triple("い", "たのし", "い"),
            )) {
                engine.run(NativeEngine.CLEAR)
                assertEquals("$context+$reading", expected, engine.run(NativeEngine.PREVIEW, reading, context).candidates.first().text)
            }
            engine.run(NativeEngine.CLEAR)
            assertEquals("く", engine.run(NativeEngine.LIVE_UPDATE, "く", "すご", value = 1).text)

            // Short-katakana neural override guard regressions.
            for ((reading, expected) in listOf(
                "へるかも" to "減るかも",
                "へる" to "減る",
                "ねる" to "寝る",
                "ほる" to "掘る",
                "ばす" to "バス",
            )) {
                engine.run(NativeEngine.CLEAR)
                assertEquals(reading, expected, engine.run(NativeEngine.PREVIEW, reading).candidates.first().text)
            }

            // Low-confidence live kana hold: unseen ateji & mid-typing fragments stay hiragana in live display
            // while keeping kanji/katakana candidates selectable if the user opens them.
            for (reading in listOf("りょうまく", "ひだかや", "ぷろぐら", "いんすとー", "きーぼー", "ぷるりくえ")) {
                engine.run(NativeEngine.CLEAR)
                val held = engine.run(NativeEngine.LIVE_UPDATE, reading, value = 1)
                assertEquals("Should hold low-confidence live kana for $reading", reading, held.text)
                assertTrue("Candidates should still be populated for $reading", held.candidates.size >= 2)
                assertEquals(reading, held.candidates[held.selected].text)
            }
            // Prolonged unknown 3-char katakana stem synthesizes clean katakana (not kanji ateji ラー目).
            engine.run(NativeEngine.CLEAR)
            assertEquals("ラーメ", engine.run(NativeEngine.LIVE_UPDATE, "らーめ", value = 1).text)
            // Normal phrases must NOT be falsely held in hiragana.
            for ((reading, expected) in listOf(
                "にほんご" to "日本語",
                "きょうはあめです" to "今日は雨です",
                "あしたははれです" to "明日は晴れです",
                "かいぎにしゅっせきします" to "会議に出席します",
            )) {
                engine.run(NativeEngine.CLEAR)
                assertEquals("Normal phrase must convert in live mode: $reading", expected, engine.run(NativeEngine.LIVE_UPDATE, reading, value = 1).text)
            }

            // Segment summaries expose valid reading ranges for delete prefix preservation & long-clause auto-commit.
            engine.run(NativeEngine.CLEAR)
            val segmented = engine.run(NativeEngine.LIVE_UPDATE, "きょうはあめです", value = 1)
            assertEquals(segmented.segmentCount, segmented.segments.size)
            assertEquals(0, segmented.segments.first().readingStart)
            assertEquals("きょうはあめです".length, segmented.segments.last().readingEnd)
            assertEquals(segmented.text, segmented.segments.joinToString("") { it.text })

            // Whole-reading live mode (LIVE_WHOLE): treats the entire reading as one unit so unknown
            // words like いすますぱーか are never split into 伊住 | スパーか, holding hiragana first
            // and offering the full-reading katakana イスマスパーカ right next to it.
            engine.run(NativeEngine.CLEAR)
            val isuma = engine.run(NativeEngine.LIVE_WHOLE, "いすますぱーか")
            assertEquals("いすますぱーか", isuma.text)
            assertEquals(1, isuma.segmentCount)
            assertEquals(0, isuma.selected)
            assertEquals("いすますぱーか", isuma.candidates[0].text)
            assertEquals("イスマスパーカ", isuma.candidates[1].text)
            // Selecting the 2nd candidate via BEGIN reuses LIVE_WHOLE's preview ordering cleanly.
            val pickedIsuma = engine.run(NativeEngine.BEGIN, "いすますぱーか", value = 1)
            assertEquals("イスマスパーカ", pickedIsuma.text)

            // Valid compounds & sentences still convert cleanly in LIVE_WHOLE and expose segment summaries.
            engine.run(NativeEngine.CLEAR)
            val parka = engine.run(NativeEngine.LIVE_WHOLE, "くりすますぱーかー")
            assertEquals("クリスマスパーカー", parka.text)
            engine.run(NativeEngine.CLEAR)
            val wholeSentence = engine.run(NativeEngine.LIVE_WHOLE, "きょうはあめです")
            assertEquals("今日は雨です", wholeSentence.text)
            assertEquals(1, wholeSentence.segmentCount)
            assertTrue("Whole live sentence should expose segment summaries for delete/auto-commit", wholeSentence.segments.size >= 2)
            assertEquals("今日は雨です", wholeSentence.segments.joinToString("") { it.text })

            // LIVE_LEARN_LEADING learns only the committed leading segments without disturbing unedited tail.
            engine.run(NativeEngine.CLEAR)
            var leadState = engine.run(NativeEngine.LIVE_UPDATE, "かんじをかきます", value = 1)
            assertTrue(leadState.segmentCount >= 2)
            leadState = engine.run(NativeEngine.PREVIOUS_SEGMENT)
            val firstSeg = leadState.segments[leadState.segment]
            val firstReading = "かんじをかきます".substring(firstSeg.readingStart, firstSeg.readingEnd)
            val originalFirst = leadState.candidates[leadState.selected].text
            val altFirstIdx = leadState.candidates.indexOfFirst { it.text != originalFirst && it.text != firstReading }
            assertTrue(altFirstIdx >= 0)
            val chosenFirst = leadState.candidates[altFirstIdx].text
            engine.run(NativeEngine.SELECT, value = altFirstIdx)
            engine.run(NativeEngine.LIVE_LEARN_LEADING, value = 1)
            engine.run(NativeEngine.CLEAR)
            assertEquals(chosenFirst, engine.run(NativeEngine.PREVIEW, firstReading).candidates.first().text)
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun sentenceInitialParticlesAndEverydayTop1() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            // Standalone & sentence-initial particles/function words must not become ヲ/二/デス/宝 in live or formal conversion.
            for ((reading, expected) in listOf(
                "を" to "を", "に" to "に", "か" to "か", "ね" to "ね",
                "よ" to "よ", "な" to "な", "さ" to "さ", "ぞ" to "ぞ", "わ" to "わ",
                "まで" to "まで", "って" to "って", "など" to "など", "とか" to "とか",
                "です" to "です", "だから" to "だから", "のに" to "のに",
                "をたべる" to "を食べる", "にいく" to "に行く",
                "でみる" to "で見る", "までいく" to "まで行く",
                "をとおる" to "を通る", "をちかって" to "を誓って",
                "のおすすめ" to "のおすすめ", "たいどな" to "態度な",
                "のてんきずをひょうじするには" to "の天気図を表示するには",
                "こんにちは" to "こんにちは", "さっき" to "さっき", "しょうがない" to "しょうがない",
                "かいてます" to "書いてます",
            )) {
                engine.run(NativeEngine.CLEAR)
                assertEquals("PREVIEW $reading", expected, engine.run(NativeEngine.PREVIEW, reading).candidates.first().text)
                engine.run(NativeEngine.CLEAR)
                assertEquals("SEGMENT $reading", expected, engine.run(NativeEngine.SEGMENT, reading).text)
                engine.run(NativeEngine.CLEAR)
                assertEquals("LIVE $reading", expected, engine.run(NativeEngine.LIVE_UPDATE, reading, value = 1).text)
            }
            // Common single-kanji phrases (気/木/歯/葉/火), predicate stems + た, invalid auxiliary guards,
            // and Noun + な (adjectival nouns & なのに/なので/なんです/なの).
            for ((reading, accepted) in listOf(
                "きになる" to setOf("気になる"),
                "きをつける" to setOf("気をつける", "気を付ける"),
                "きをつけて" to setOf("気をつけて", "気を付けて"),
                "きをきる" to setOf("木を切る"),
                "はをみがく" to setOf("歯を磨く"),
                "はがおちる" to setOf("葉が落ちる"),
                "ひをつける" to setOf("火をつける", "火を付ける"),
                "つかれた" to setOf("疲れた"),
                "はれた" to setOf("晴れた"),
                "ぬれた" to setOf("濡れた"),
                "まけた" to setOf("負けた"),
                "よごれた" to setOf("汚れた"),
                "われた" to setOf("割れた"),
                "おおいましょう" to setOf("覆いましょう"),
                "くぎれるげんしょうでは" to setOf("区切れる現象では"),
                "こんなんな" to setOf("困難な"),
                "あめなのに" to setOf("雨なのに"),
                "きょうはあめなので" to setOf("今日は雨なので"),
                "がくせいなのに" to setOf("学生なのに"),
                "しごとなんです" to setOf("仕事なんです"),
                "にちようびなのに" to setOf("日曜日なのに"),
                "じかんなのに" to setOf("時間なのに"),
                "かぞくなのに" to setOf("家族なのに"),
                "おんな" to setOf("女"),
                "しずかなへやです" to setOf("静かな部屋です"),
                "かぜをひいたかも" to setOf("風邪を引いたかも"),
            )) {
                engine.run(NativeEngine.CLEAR)
                val previewTop = engine.run(NativeEngine.PREVIEW, reading).candidates.first().text
                assertTrue("PREVIEW $reading: $previewTop not in $accepted", previewTop in accepted)
                engine.run(NativeEngine.CLEAR)
                val segText = engine.run(NativeEngine.SEGMENT, reading).text
                assertTrue("SEGMENT $reading: $segText not in $accepted", segText in accepted)
            }
            // Windows 241df38 + 4d5a971: mid-sentence prefixes, unknown prolonged katakana,
            // long-clause local refinement, and llm-jp-3-1.8b distilled int8 Transformer 2nd-stage reranker.
            assertEquals("議員の不逮捕特権", engine.run(NativeEngine.PREVIEW, "ぎいんのふたいほとっけん").candidates.first().text)
            engine.run(NativeEngine.CLEAR)
            assertEquals("合併後は副市長", engine.run(NativeEngine.PREVIEW, "がっぺいごはふくしちょう").candidates.first().text)
            engine.run(NativeEngine.CLEAR)
            assertEquals("ハーゾグ監督が", engine.run(NativeEngine.PREVIEW, "はーぞぐかんとくが").candidates.first().text)
            engine.run(NativeEngine.CLEAR)
            assertEquals("弾く", engine.run(NativeEngine.PREVIEW, "ひく", "ギターを").candidates.first().text)
            engine.run(NativeEngine.CLEAR)
            assertEquals("ハーゾグ監督が", engine.run(NativeEngine.LIVE_WHOLE, "はーぞぐかんとくが").text)

            // Mixed digits + kana (e.g. QWERTY digit row "1ねんかん", dates, times, currency, decimals, counters).
            for ((reading, expected) in listOf(
                "1ねんかん" to "1年間",
                "１ねんかん" to "１年間",
                "2026ねん12がつ29にち" to "2026年12月29日",
                "10じ" to "10時",
                "100えん" to "100円",
                "5ふんご" to "5分後",
                "5ばんめ" to "5番目",
                "3.5じかん" to "3.5時間",
                "10:30かいし" to "10:30開始",
                "3ぼん" to "3本",
                "4まい" to "4枚",
                "1000にん" to "1000人",
                "きょうは1ねんかん" to "今日は1年間",
                "1" to "1",
                "2026" to "2026",
            )) {
                engine.run(NativeEngine.CLEAR)
                assertEquals("PREVIEW $reading", expected, engine.run(NativeEngine.PREVIEW, reading).candidates.first().text)
                engine.run(NativeEngine.CLEAR)
                assertEquals("SEGMENT $reading", expected, engine.run(NativeEngine.SEGMENT, reading).text)
                engine.run(NativeEngine.CLEAR)
                assertEquals("LIVE_WHOLE $reading", expected, engine.run(NativeEngine.LIVE_WHOLE, reading).text)
            }
            engine.run(NativeEngine.CLEAR)
            assertTrue("2こ should offer 2個", engine.run(NativeEngine.PREVIEW, "2こ").candidates.any { it.text == "2個" })
            // Preceding committed digit (e.g. Flick ?123 -> 1 then ねんかん).
            engine.run(NativeEngine.CLEAR)
            assertEquals("年間", engine.run(NativeEngine.PREVIEW, "ねんかん", "1").candidates.first().text)
            // Incremental beam cache on growing numeric prefix ("2" -> "20" -> "202" -> "2026" -> "2026ねん") matches cold.
            val numFull = "2026ねん"
            for (len in 1..numFull.length) {
                engine.run(NativeEngine.CLEAR)
                engine.run(NativeEngine.PREVIEW, numFull.substring(0, len))
            }
            engine.run(NativeEngine.CLEAR)
            val numWarm = engine.run(NativeEngine.PREVIEW, numFull).candidates
            NativeEngine(ctx).use { coldEngine ->
                val numCold = coldEngine.run(NativeEngine.PREVIEW, numFull).candidates
                assertEquals(numCold, numWarm)
            }

            // Mid-word edit (あめなに -> あめなのに) must stay identical to a cold converter despite beam cache lookahead.
            engine.run(NativeEngine.CLEAR)
            engine.run(NativeEngine.PREVIEW, "あめなに")
            engine.run(NativeEngine.CLEAR)
            val warm = engine.run(NativeEngine.PREVIEW, "あめなのに").candidates
            NativeEngine(ctx).use { coldEngine ->
                val cold = coldEngine.run(NativeEngine.PREVIEW, "あめなのに").candidates
                assertEquals(cold, warm)
            }
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun learningAffectsPreviewAndPrivateInputIgnoresIt() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            val before = engine.run(NativeEngine.PREVIEW, "かんじ")
            val original = before.candidates.first().text
            val target = if (original == "漢字") "感じ" else "漢字"
            val index = before.candidates.indexOfFirst { it.text == target }
            assertTrue(index > 0)
            engine.run(NativeEngine.BEGIN, "かんじ", value=index)
            engine.run(NativeEngine.LEARN)
            engine.run(NativeEngine.CLEAR)
            assertEquals(target, engine.run(NativeEngine.PREVIEW, "かんじ").candidates.first().text)
            engine.run(NativeEngine.CLEAR)
            assertEquals(original, engine.run(NativeEngine.PREVIEW, "かんじ", privateMode=true).candidates.first().text)
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun prolongedSoundMarkOffersFullwidthTilde() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            for(raw in listOf("", "-")) {
                engine.run(NativeEngine.CLEAR)
                val preview = engine.run(NativeEngine.PREVIEW, "ー", romaji=raw)
                assertTrue(preview.candidates.any { it.text == "ー" })
                assertEquals(1, preview.candidates.count { it.text == "\uFF5E" })
                val index = preview.candidates.indexOfFirst { it.text == "\uFF5E" }
                val selected = engine.run(NativeEngine.BEGIN, "ー", value=index, romaji=raw)
                assertEquals(preview.candidates, selected.candidates.take(preview.candidates.size))
                assertEquals("\uFF5E", selected.text)
                engine.run(NativeEngine.CLEAR)
                val liveWave = engine.run(NativeEngine.LIVE_WHOLE, "ー", romaji=raw)
                assertTrue("LIVE_WHOLE ー ($raw) should offer ～", liveWave.candidates.any { it.text == "\uFF5E" })
            }
            engine.run(NativeEngine.CLEAR)
            assertTrue(engine.run(NativeEngine.BEGIN, "ー").candidates.any { it.text == "\uFF5E" })
            engine.run(NativeEngine.CLEAR)
            assertTrue(engine.run(NativeEngine.PREVIEW, "ーー", romaji="--").candidates.any { it.text == "\uFF5E\uFF5E" })
            engine.run(NativeEngine.CLEAR)
            assertEquals("1\uFF5E2", engine.run(NativeEngine.PREVIEW, "1ー2", romaji="1-2").candidates.first().text)
            engine.run(NativeEngine.CLEAR)
            assertTrue("10じー should offer 10時～", engine.run(NativeEngine.PREVIEW, "10じー", romaji="10ji-").candidates.any { it.text == "10時\uFF5E" })
            engine.run(NativeEngine.CLEAR)
            assertTrue("10じー12じ should include ～ in top candidate", engine.run(NativeEngine.PREVIEW, "10じー12じ", romaji="10ji-12ji").candidates.first().text.contains("\uFF5E"))
            assertFalse(engine.run(NativeEngine.PREVIEW, "こーひー").candidates.any { it.text == "\uFF5E" })
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun dictionaryAndPrecedingContextMatchWindowsExamples() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            assertTrue(engine.run(NativeEngine.PREVIEW,"にほんご").candidates.any { it.text == "日本語" })
            assertEquals("弾く",engine.run(NativeEngine.PREVIEW,"ひく","ギターを").candidates.first().text)
            assertEquals("引く",engine.run(NativeEngine.PREVIEW,"ひく","辞書を").candidates.first().text)
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun visiblePreviewOrderSurvivesConversionAndCancel() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            val preview = engine.run(NativeEngine.PREVIEW,"とうきょお")
            assertTrue(preview.candidates.any { it.text == "東京" && it.flags and 128 != 0 })
            val formal = engine.run(NativeEngine.BEGIN,"とうきょお")
            assertEquals(preview.candidates,formal.candidates.take(preview.candidates.size))
            assertEquals(preview.candidates.first().text,formal.text)
            engine.run(NativeEngine.CLEAR)
            assertEquals("とうきょお",engine.run(NativeEngine.PREVIEW,"とうきょお").text)
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun segmentMovementAndBoundaryKeepWholeReading() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            val initial = engine.run(NativeEngine.SEGMENT,"きょうはてんきです")
            assertTrue(initial.segmentCount >= 2)
            assertTrue(initial.end > initial.start)
            val next = engine.run(NativeEngine.NEXT_SEGMENT)
            assertEquals(1,next.segment)
            assertTrue(next.start > 0)
            assertTrue(next.end <= next.text.length)
            engine.run(NativeEngine.PREVIOUS_SEGMENT)
            assertTrue(engine.run(NativeEngine.SHORTEN).text.isNotEmpty())
            assertTrue(engine.run(NativeEngine.LENGTHEN).text.isNotEmpty())
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun explicitLearningPersistsAndPrivateModeDoesNotWrite() {
        val ctx = isolatedContext()
        try {
            NativeEngine(ctx).use { engine ->
                val state = engine.run(NativeEngine.BEGIN,"はし")
                val index = state.candidates.indexOfFirst { it.text == "箸" }
                assertTrue(index >= 0)
                engine.run(NativeEngine.SELECT,value=index)
                engine.run(NativeEngine.LEARN)
            }
            val file = File(ctx.filesDir,"learning.bin")
            assertTrue(file.exists())
            val before = file.readBytes()
            NativeEngine(ctx).use { engine ->
                assertEquals("箸",engine.run(NativeEngine.BEGIN,"はし").candidates.first().text)
                val state = engine.run(NativeEngine.BEGIN,"はし",privateMode=true)
                engine.run(NativeEngine.SELECT,value=state.candidates.indexOfFirst { it.text == "橋" },privateMode=true)
                engine.run(NativeEngine.LEARN,privateMode=true)
            }
            assertArrayEquals(before,file.readBytes())
        } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun correctionDoesNotBecomeAnOrdinaryLearnedReading() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            val state = engine.run(NativeEngine.BEGIN,"とうきょお")
            val index = state.candidates.indexOfFirst { it.text == "東京" && it.flags and 128 != 0 }
            assertTrue(index >= 0)
            engine.run(NativeEngine.SELECT,value=index); engine.run(NativeEngine.LEARN)
            assertFalse(File(ctx.filesDir,"learning.bin").exists())
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun predictionAndSupplementaryCharacterRoundTrip() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            assertTrue(engine.run(NativeEngine.PREDICT,"おだいばかいひん").candidates.any { "お台場海浜公園" in it.text })
            assertEquals("𠮷😀",engine.run(NativeEngine.PREVIEW,"𠮷😀").text)
        } } finally { ctx.filesDir.deleteRecursively() }
    }
    @Test fun actualTouchGesturesAndCancel() {
        instrumentation.runOnMainSync {
            val emitted = mutableListOf<String>()
            val key = FlickKey(instrumentation.targetContext,"あいうえお",emitted::add)
            // Supply a parent, as touch handling intentionally prevents parent interception.
            android.widget.LinearLayout(instrumentation.targetContext).addView(key)
            key.layout(0,0,300,300)
            val distance = 50*instrumentation.targetContext.resources.displayMetrics.density
            fun event(action: Int, x: Float, y: Float) {
                MotionEvent.obtain(SystemClock.uptimeMillis(),SystemClock.uptimeMillis(),action,x,y,0).also {
                    key.dispatchTouchEvent(it); it.recycle()
                }
            }
            listOf(0f to 0f, -distance to 0f, 0f to -distance, distance to 0f, 0f to distance).forEach { (dx,dy) ->
                event(MotionEvent.ACTION_DOWN,150f,150f); event(MotionEvent.ACTION_UP,150f+dx,150f+dy)
            }
            event(MotionEvent.ACTION_DOWN,150f,150f); event(MotionEvent.ACTION_CANCEL,150f,150f)
            assertEquals(listOf("あ","い","う","え","お"),emitted)
        }
    }
    @Test fun characterKeysForgiveDriftButNotLongSlides() {
        instrumentation.runOnMainSync {
            var clicks = 0
            val context = instrumentation.targetContext
            val key = OperationKey(context, "a", "a", false, { clicks++ }, true)
            android.widget.LinearLayout(context).addView(key)
            key.layout(0, 0, 100, 100)
            fun event(action: Int, x: Float, y: Float) {
                MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), action, x, y, 0).also {
                    key.dispatchTouchEvent(it); it.recycle()
                }
            }
            event(MotionEvent.ACTION_DOWN, 50f, 50f); event(MotionEvent.ACTION_UP, 50f, 50f)
            assertEquals(1, clicks)
            event(MotionEvent.ACTION_DOWN, 90f, 50f); event(MotionEvent.ACTION_MOVE, 130f, 50f); event(MotionEvent.ACTION_UP, 130f, 50f)
            assertEquals(2, clicks)
            assertFalse(key.isPressed)
            event(MotionEvent.ACTION_DOWN, 50f, 50f); event(MotionEvent.ACTION_UP, 350f, 50f)
            assertEquals(2, clicks)
            event(MotionEvent.ACTION_DOWN, 50f, 50f); event(MotionEvent.ACTION_CANCEL, 50f, 50f)
            assertEquals(2, clicks)
        }
    }
    @Test fun deleteHoldRepeatsAndStopsOnReleaseCancelOutsideAndDetach() {
        val activity = instrumentation.startActivitySync(android.content.Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        val count = java.util.concurrent.atomic.AtomicInteger()
        lateinit var key: OperationKey
        lateinit var parent: android.widget.LinearLayout
        fun touch(action: Int, x: Float = 60f, y: Float = 60f) = instrumentation.runOnMainSync {
            MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), action, x, y, 0).also {
                key.dispatchTouchEvent(it); it.recycle()
            }
        }
        try {
            instrumentation.runOnMainSync {
                key = OperationKey(activity, "delete", "削除", false, { count.incrementAndGet() })
                parent = android.widget.LinearLayout(activity).apply { addView(key, android.widget.LinearLayout.LayoutParams(180, 180)) }
                activity.setContentView(parent)
            }
            instrumentation.waitForIdleSync()
            touch(MotionEvent.ACTION_DOWN); touch(MotionEvent.ACTION_UP)
            instrumentation.waitForIdleSync()
            assertEquals(1, count.get())
            for(end in listOf(MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL)) {
                val before = count.get()
                touch(MotionEvent.ACTION_DOWN); SystemClock.sleep(650)
                assertTrue("Long press must repeat", count.get() >= before + 2)
                touch(end); instrumentation.waitForIdleSync()
                val stopped = count.get(); SystemClock.sleep(180)
                assertEquals("Release/cancel stops immediately", stopped, count.get())
            }
            touch(MotionEvent.ACTION_DOWN); touch(MotionEvent.ACTION_MOVE, -100f, 60f)
            val outside = count.get(); SystemClock.sleep(550)
            assertEquals(outside, count.get()); touch(MotionEvent.ACTION_CANCEL)
            touch(MotionEvent.ACTION_DOWN); SystemClock.sleep(500)
            instrumentation.runOnMainSync { parent.removeView(key) }
            val detached = count.get(); SystemClock.sleep(180)
            assertEquals(detached, count.get())
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }

    @Test fun topicEmbeddingsAndPunctuatedLiveWhole() {
        val ctx = isolatedContext()
        try { NativeEngine(ctx).use { engine ->
            // 1) Unknown katakana synthesis must not swallow preceding particle の.
            engine.run(NativeEngine.CLEAR)
            assertEquals("友人のデニース", engine.run(NativeEngine.LIVE_WHOLE, "ゆうじんのでにーす").text)
            engine.run(NativeEngine.CLEAR)
            assertEquals("友達のデニース", engine.run(NativeEngine.LIVE_WHOLE, "ともだちのでにーす").text)

            // 2) Punctuated live sentence converts cleanly via clause splitting.
            engine.run(NativeEngine.CLEAR)
            val punct = engine.run(NativeEngine.LIVE_WHOLE, "きょうは、いいてんきです。")
            assertTrue("Expected converted punctuated sentence, got: ${punct.text}", punct.text != "きょうは、いいてんきです。" && punct.text.endsWith("。"))

            // 3) Preceding-sentence topic disambiguates across 。 in LIVE_WHOLE (committed context).
            engine.run(NativeEngine.CLEAR)
            val acrossCommitted = engine.run(
                NativeEngine.LIVE_WHOLE,
                "しこうがかわった。",
                context = "年を取って甘いものより辛いものを好むようになった。",
            )
            assertEquals("嗜好が変わった。", acrossCommitted.text)

            // 4) Uncommitted multi-sentence LIVE_WHOLE carries topic across 。 internally.
            engine.run(NativeEngine.CLEAR)
            val acrossUncommitted = engine.run(
                NativeEngine.LIVE_WHOLE,
                "あまいりょうりよりからいりょうりをこのむようになった。しこうがかわった。",
            )
            assertTrue(
                "Expected uncommitted 。-spanning live conversion to end with 嗜好が変わった。, got: ${acrossUncommitted.text}",
                acrossUncommitted.text.endsWith("嗜好が変わった。"),
            )
        } } finally { ctx.filesDir.deleteRecursively() }
    }
}
