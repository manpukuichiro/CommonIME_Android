package com.manpukuichiro.commonime

import android.graphics.Paint
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EmojiIntegrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun everyUnicode17EmojiIsReachableAndRenderable() {
        val catalog = EmojiCatalog.load(context)
        if (Build.VERSION.SDK_INT >= 35) {
            assertEquals(3953, catalog.entries.size)
        } else {
            assertTrue("Expected at least 3000 renderable emojis on API ${Build.VERSION.SDK_INT}, got ${catalog.entries.size}",
                catalog.entries.size >= 3000)
        }
        val reachable = catalog.primary.flatMap(catalog::variants).map { it.text }.toSet()
        assertEquals(catalog.entries.map { it.text }.toSet(), reachable)
        val paint = Paint().apply { typeface = catalog.font; textSize = 48f }
        val missing = catalog.entries.filterNot { paint.hasGlyph(it.text) }
        assertTrue("System font missing: ${missing.take(20).map { it.name }} (total ${missing.size})", missing.isEmpty())
    }
    @Test fun japaneseEnglishSearchAndSkinVariants() {
        val catalog = EmojiCatalog.load(context)
        for(query in listOf("ねこ", "ネコ", "cat")) assertTrue(query, catalog.search(listOf(query)).any { it.text == "🐈" })
        assertTrue(catalog.search(listOf("国旗 日本", "flag japan")).any { it.text == "🇯🇵" })
        val thumbs = catalog.byText.getValue("👍")
        assertEquals(setOf("👍", "👍🏻", "👍🏼", "👍🏽", "👍🏾", "👍🏿"), catalog.variants(thumbs).map { it.text }.toSet())
        assertTrue(catalog.search(listOf("dark skin tone")).any { it.text == "👍🏿" })
    }
    @Test fun recentEmojiPersistDeduplicateAndRespectPrivacy() {
        val name = "emoji-test-${System.nanoTime()}"
        val prefs = context.getSharedPreferences(name, 0)
        try {
            EmojiHistory(prefs).apply { record("🇯🇵", false); record("👍🏽", false); record("🇯🇵", false) }
            val reloaded = EmojiHistory(prefs)
            assertEquals(listOf("🇯🇵", "👍🏽"), reloaded.recent(false))
            val before = prefs.all
            reloaded.record("👨‍👩‍👧‍👦", true)
            assertTrue(reloaded.recent(true).isEmpty())
            assertEquals(before, prefs.all)
        } finally { context.deleteSharedPreferences(name) }
    }
    @Test fun combinedEmojiDeleteAsOneCharacter() {
        for(emoji in listOf("👨‍👩‍👧‍👦", "👍🏽", "🇯🇵", "1️⃣", "🏴\uDB40\uDC67\uDB40\uDC62\uDB40\uDC65\uDB40\uDC6E\uDB40\uDC67\uDB40\uDC7F", "🙂‍↔️")) {
            assertEquals(emoji, emoji.length, EmojiText.lastCharacterLength("前$emoji"))
            assertEquals("前", "前$emoji".dropLast(EmojiText.lastCharacterLength("前$emoji")))
        }
        assertEquals(1, EmojiText.lastCharacterLength("あ"))
        assertEquals(0, EmojiText.lastCharacterLength(""))
    }
    @Test fun emojiSearchUsesTheSelectedInputMode() {
        val catalog = EmojiCatalog.load(context)
        val flick = EmojiSearchInput(false, false)
        flick.append("ね"); flick.append("こ")
        assertTrue(flick.useFlick)
        assertEquals("ねこ", flick.text)
        assertTrue(catalog.search(listOf(flick.finalized)).any { it.text == "🐈" })
        flick.clear(); flick.append("は"); flick.modifyKana()
        assertEquals("ば", flick.text)
        flick.modifyKana(); assertEquals("ぱ", flick.text)
        flick.delete(); assertEquals("", flick.text)

        val japanese = EmojiSearchInput(false, true)
        "neko".forEach { japanese.append(it.toString()) }
        assertEquals("ねこ", japanese.text)
        japanese.delete(); assertEquals("ね", japanese.text)
        japanese.clear(); japanese.append("kin")
        assertEquals("きん", japanese.finalized)
        japanese.toggleLanguage(); japanese.append("cat")
        assertEquals("きんcat", japanese.text)
        japanese.delete(); assertEquals("きんca", japanese.text)

        val english = EmojiSearchInput(true, false)
        english.append("cat")
        assertEquals("cat", english.text)
        assertEquals("cat", english.finalized)
        assertTrue(catalog.search(listOf(english.finalized)).any { it.text == "🐈" })
        english.toggleLanguage(); assertTrue(english.useFlick)
        english.append("ねこ"); assertEquals("catねこ", english.text)
        english.clear(); english.delete(); assertEquals("", english.text)
    }
}
