package com.manpukuichiro.commonime

import android.content.Context
import android.content.res.AssetManager

data class Candidate(val text: String, val flags: Int, val correctedReading: String) {
    val label: String get() = when {
        flags and 128 != 0 -> "$text（補正：$correctedReading）"
        flags and 1 != 0 -> "$text（予測）"
        flags and NativeEngine.FLAG_PREFIX != 0 -> "$text…"
        else -> text
    }
}
data class LiveSegment(val readingStart: Int, val readingEnd: Int, val text: String, val locked: Boolean)
data class ConversionState(val text: String, val start: Int, val end: Int,
    val segment: Int, val segmentCount: Int, val selected: Int, val filter: Int,
    val candidates: List<Candidate>, val segments: List<LiveSegment> = emptyList())

/** Access only from the single IME worker. */
class NativeEngine(context: Context) : AutoCloseable {
    private var handle = ModelCache.ensureExtracted(context).let { models ->
        create(
            context.assets,
            context.filesDir.resolve("learning.bin").absolutePath,
            models.dictionary.absolutePath,
            models.languageModel.absolutePath,
        )
    }
    fun run(action: Int, reading: String = "", context: String = "", value: Int = -1,
            privateMode: Boolean = false, romaji: String = ""): ConversionState {
        check(handle != 0L)
        val p = execute(handle, action, reading, context, value, privateMode, romaji)
        val segs = if (p[7].isEmpty()) emptyList() else p[7].split('\u001f').mapNotNull { entry ->
            val parts = entry.split('\t')
            if (parts.size >= 4) LiveSegment(parts[0].toInt(), parts[1].toInt(), parts[2], parts[3] == "1") else null
        }
        return ConversionState(p[0], p[1].toInt(), p[2].toInt(), p[3].toInt(), p[4].toInt(),
            p[5].toInt(), p[6].toInt(), p.drop(8).chunked(3).map { Candidate(it[0], it[1].toInt(), it[2]) }, segs)
    }
    override fun close() { if (handle != 0L) { destroy(handle); handle = 0 } }
    private external fun create(
        assets: AssetManager,
        learningPath: String,
        dictionaryPath: String,
        languageModelPath: String,
    ): Long
    private external fun execute(handle: Long, action: Int, reading: String, context: String,
                                 value: Int, privateMode: Boolean, romaji: String): Array<String>
    private external fun destroy(handle: Long)
    companion object {
        init { System.loadLibrary("commonime") }
        const val PREVIEW = 0
        const val BEGIN = 1
        const val NEXT = 2
        const val SELECT = 3
        const val PREVIOUS_SEGMENT = 4
        const val NEXT_SEGMENT = 5
        const val SHORTEN = 6
        const val LENGTHEN = 7
        const val FILTER = 8
        const val PREDICT = 9
        const val CLEAR = 10
        const val LEARN = 11
        const val SEGMENT = 12
        /** value: slot where flick/kana corrections may appear (0 = after every unchanged candidate). */
        const val CORRECTION_SLOT = 13
        /** context: committed text before the cursor; candidates are words that may follow it. */
        const val NEXT_WORD = 14
        /** Conversions of the leading part only; correctedReading is that part's reading. */
        const val PREFIXES = 15
        /** reading: the whole reading; context: the assembled surface to learn for it. */
        const val LEARN_JOINED = 16
        /** Live conversion update; value != 0 focuses the trailing segment. */
        const val LIVE_UPDATE = 17
        /** Ensure live conversion covers reading and learn edited segments before commit. */
        const val LIVE_COMMIT = 18
        /** Learn explicitly edited leading segments (value = count) before auto-committing them. */
        const val LIVE_LEARN_LEADING = 19
        /** Whole-reading live conversion: treats the entire reading as one unit until commit or segment editing. */
        const val LIVE_WHOLE = 20
        /** Forget learned entries for (reading, surface in context). */
        const val FORGET = 21
        /** Clear all learned entries from memory and disk. */
        const val CLEAR_LEARNING = 22
        /** Reload learned entries from disk. */
        const val REFRESH_LEARNING = 23
        const val FLAG_PREFIX = 256
        const val FLAG_LEARNED = 16
        const val FLAG_USER_DICT = 512
        const val FLAG_DYNAMIC = 1024
    }
}
