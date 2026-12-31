package com.manpukuichiro.commonime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommonPhrasePredictionsTest {
    @Test
    fun predictsCommonPhrasesFromTwoOrThreeKana() {
        assertEquals(
            listOf("よろしくお願いします", "よろしくお願いいたします"),
            CommonPhrasePredictions.predictionsFor("よろ").map { it.text },
        )
        assertEquals(
            listOf("お疲れ様です", "お疲れ様でした"),
            CommonPhrasePredictions.predictionsFor("おつ").map { it.text },
        )
        assertEquals(
            listOf("ありがとうございます", "ありがとうございました"),
            CommonPhrasePredictions.predictionsFor("あり").map { it.text },
        )
        assertEquals(
            listOf("申し訳ございません", "申し訳ありません"),
            CommonPhrasePredictions.predictionsFor("もうし").map { it.text },
        )
        assertEquals(
            listOf("おはようございます"),
            CommonPhrasePredictions.predictionsFor("おは").map { it.text },
        )
        assertEquals(
            listOf("あけましておめでとうございます"),
            CommonPhrasePredictions.predictionsFor("あけ").map { it.text },
        )
        assertEquals(
            listOf("今年もよろしくお願いします", "今年もよろしくお願いいたします"),
            CommonPhrasePredictions.predictionsFor("ことしも").map { it.text },
        )
    }

    @Test
    fun ignoresSingleCharExactFullMatchAndNonKana() {
        assertTrue(CommonPhrasePredictions.predictionsFor("あ").isEmpty())
        assertTrue(CommonPhrasePredictions.predictionsFor("こんにちは").isEmpty())
        assertTrue(CommonPhrasePredictions.predictionsFor("15じ").isEmpty())
        assertTrue(CommonPhrasePredictions.predictionsFor("abc").isEmpty())
    }
}
