package com.manpukuichiro.commonime

import org.junit.Assert.*
import org.junit.Test

class KanaInputTest {
    @Test fun flickDirectionsAndCenterDeadZone() {
        val directions = listOf(0f to 0f, -40f to 4f, 4f to -40f, 40f to 4f, 4f to 40f)
        directions.forEachIndexed { index, (x,y) ->
            assertEquals(index, KanaInput.direction(x,y,18f))
            assertEquals("あいうえお"[index], KanaInput.groups.first()[KanaInput.direction(x,y,18f)])
        }
        assertEquals(0, KanaInput.direction(17f,17f,18f))
    }
    @Test fun voicedSemiVoicedAndSmallKanaCycle() {
        assertEquals("かっぱ",KanaInput.modify("かっば"))
        assertEquals("は",KanaInput.modify("ぱ"))
        assertEquals("きゃ",KanaInput.modify("きや"))
        assertEquals("っ",KanaInput.modify("つ"))
        assertEquals("が",KanaInput.modify("か"))
    }
    @Test fun deletionPreservesSupplementaryUnicode() {
        assertEquals("日本",KanaInput.deleteLast("日本𠮷"))
        assertEquals("",KanaInput.deleteLast("😀"))
        assertEquals("",KanaInput.deleteLast(""))
    }
    @Test fun convertsBetweenHiraganaAndKatakanaPreservingOtherChars() {
        assertEquals("キョウハイイテンキ123ー！", KanaInput.toKatakana("きょうはいいてんき123ー！"))
        assertEquals("ヴぁいおりん", KanaInput.toHiragana("ヴァイオリン").replaceFirst("ゔ", "ヴ"))
        assertEquals("ゔぁいおりんー。", KanaInput.toHiragana("ヴァイオリンー。"))
        assertEquals("ヴァイオリンー。", KanaInput.toKatakana("ゔぁいおりんー。"))
    }
}
