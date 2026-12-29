package com.manpukuichiro.commonime

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComposingReadingTest {
    @Test fun arrowsChoosePrefixAndSelectionRetainsSuffixInBothLayouts() {
        for (qwerty in listOf(false, true)) {
            val input = ComposingReading()
            input.append(if (qwerty) "kyouhaiitenki" else "きょうはいいてんき", qwerty)
            repeat(5) { input.move(-1) }
            assertEquals("きょうは", input.target)
            assertEquals("いいてんき", input.suffix)
            assertEquals("きょうはいいてんき", input.text)
            input.move(1)
            assertEquals("きょうはい", input.target)
            input.move(-1)
            NativeEngine(InstrumentationRegistry.getInstrumentation().targetContext).use { engine ->
                val preview = engine.run(NativeEngine.PREVIEW, input.target, privateMode=true)
                val index = preview.candidates.indexOfFirst { it.text == "今日は" }
                assertTrue(index >= 0)
                val selected = engine.run(NativeEngine.BEGIN, input.target, value=index, privateMode=true)
                assertEquals("今日は", selected.text)
                input.restore(input.suffix)
                assertEquals("いいてんき", input.text)
                assertEquals(input.text.length, input.cursor)
            }
        }
    }
    @Test fun editingAtBoundaryAndEdgesPreservesTheOtherText() {
        for (qwerty in listOf(false, true)) {
            val input = ComposingReading()
            input.append(if (qwerty) "kana" else "かな", qwerty)
            input.move(-1)
            input.append(if (qwerty) "ki" else "き", qwerty)
            assertEquals("かきな", input.text)
            assertEquals("かき", input.target)
            input.delete()
            assertEquals("かな", input.text)
            input.modify()
            assertEquals("がな", input.text)
            repeat(5) { input.move(-1) }
            assertEquals(0, input.cursor)
            assertEquals("", input.target)
            input.delete()
            assertEquals("がな", input.text)
            repeat(5) { input.move(1) }
            assertEquals("がな", input.target)
            assertEquals("", input.suffix)
        }
    }
    @Test fun pendingNAndSmallKanaRemainEditable() {
        val input = ComposingReading()
        input.append("kan", true)
        input.move(-1)
        assertEquals("か", input.target)
        assertEquals("ん", input.suffix)
        input.append("kya", true)
        assertEquals("かきゃん", input.text)
        input.move(-1)
        assertEquals("かき", input.target)
        assertEquals("ゃん", input.suffix)
        input.restore("あ😀い")
        input.move(-1); input.move(-1)
        assertEquals("あ", input.target)
        assertEquals("😀い", input.suffix)
    }
}
