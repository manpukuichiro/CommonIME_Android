package com.manpukuichiro.commonime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SymbolCatalogTest {
    @Test
    fun halfWidthAndFullWidthConversion() {
        assertEquals("１２３４５６７８９０", SymbolCatalog.toFullWidth("1234567890"))
        assertEquals("＠＃￥％＆－＋（）／", SymbolCatalog.toFullWidth("@#¥%&-+()/"))
        assertEquals("＊＂＇：；！？，．", SymbolCatalog.toFullWidth("*\"':;!?,." ))
        assertEquals("\u3000", SymbolCatalog.toFullWidth(" "))
        assertEquals("1234567890", SymbolCatalog.toHalfWidth("１２３４５６７８９０"))
        assertEquals("@#¥%&-+()/", SymbolCatalog.toHalfWidth("＠＃￥％＆－＋（）／"))
        assertEquals(" ", SymbolCatalog.toHalfWidth("\u3000"))
    }

    @Test
    fun symbolCategoriesContainCommonJapaneseSymbols() {
        val all = SymbolCatalog.categories.flatMap { it.symbols }.toSet()
        assertEquals(6, SymbolCatalog.categories.size)
        assertTrue(SymbolCatalog.categories.all { it.symbols.isNotEmpty() })
        listOf("・", "【", "】", "『", "』", "※", "→", "☆", "○", "℃", "１", "０").forEach { sym ->
            assertTrue("Expected symbol $sym in catalog", sym in all)
        }
    }

    @Test
    fun fullWidthNumericCandidatesForPureNumbers() {
        assertEquals(listOf("１２３"), DateTimeCandidates.fullWidthNumericCandidatesFor("123").map { it.text })
        assertEquals(listOf("１２．５"), DateTimeCandidates.fullWidthNumericCandidatesFor("12.5").map { it.text })
        assertEquals(listOf("123"), DateTimeCandidates.fullWidthNumericCandidatesFor("１２３").map { it.text })
        assertTrue(DateTimeCandidates.fullWidthNumericCandidatesFor("123えん").isEmpty())
        assertTrue(DateTimeCandidates.fullWidthNumericCandidatesFor("あいう").isEmpty())
    }

    @Test
    fun readingToSymbolCandidates() {
        assertEquals(listOf("※"), SymbolCatalog.candidatesForReading("こめ").map { it.text })
        assertEquals(listOf("※"), SymbolCatalog.candidatesForReading("こめじるし").map { it.text })
        assertTrue("→" in SymbolCatalog.candidatesForReading("やじるし").map { it.text })
        assertTrue("☆" in SymbolCatalog.candidatesForReading("ほし").map { it.text })
        assertTrue("【】" in SymbolCatalog.candidatesForReading("かっこ").map { it.text })
        assertTrue("〒" in SymbolCatalog.candidatesForReading("ゆうびん").map { it.text })
        assertTrue("※" in SymbolCatalog.candidatesForReading("きごう").map { it.text })
        assertTrue(SymbolCatalog.candidatesForReading("そんざいしないよみ").isEmpty())
    }
}
