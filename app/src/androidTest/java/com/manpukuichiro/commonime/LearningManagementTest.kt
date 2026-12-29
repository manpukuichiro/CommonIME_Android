package com.manpukuichiro.commonime

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LearningManagementTest {
    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun forgetRemovesSingleLearnedCandidate() {
        val engine = NativeEngine(context)
        try {
            val reading = "てすとごい"
            val surface = "試験語彙カスタム"
            engine.run(NativeEngine.LEARN_JOINED, reading = reading, context = surface)
            val afterLearn = engine.run(NativeEngine.PREVIEW, reading = reading)
            assertTrue(afterLearn.candidates.any { it.text == surface && it.flags and NativeEngine.FLAG_LEARNED != 0 })

            engine.run(NativeEngine.FORGET, reading = reading, context = surface)
            val afterForget = engine.run(NativeEngine.PREVIEW, reading = reading)
            assertFalse(afterForget.candidates.any { it.text == surface && it.flags and NativeEngine.FLAG_LEARNED != 0 })
        } finally {
            engine.close()
        }
    }

    @Test
    fun userDictionaryPersistsAddReplaceRemove() {
        val prefs = context.getSharedPreferences("user_dictionary_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        try {
            val dict = UserDictionary(prefs)
            assertTrue(dict.addOrUpdate("メアド", "test@example.com"))
            assertEquals(listOf(UserWord("めあど", "test@example.com")), dict.entries())

            assertTrue(dict.replace(UserWord("めあど", "test@example.com"), "めーる", "new@example.com"))
            assertEquals(listOf(UserWord("めーる", "new@example.com")), dict.entries())

            assertTrue(dict.remove("めーる", "new@example.com"))
            assertTrue(dict.entries().isEmpty())
        } finally {
            prefs.edit().clear().commit()
        }
    }
}
