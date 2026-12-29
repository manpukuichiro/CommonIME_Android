package com.manpukuichiro.commonime

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Paint
import android.graphics.Typeface
import android.icu.text.BreakIterator
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

data class EmojiEntry(val text: String, val group: Int, val name: String, val keywords: String) {
    val family: String = buildString {
        text.codePoints().forEach { cp -> if(cp !in 0x1f3fb..0x1f3ff && cp != 0xfe0f) appendCodePoint(cp) }
    }
    val searchText = EmojiCatalog.normalize("$name $keywords $text")
}

/** Unicode sequences are kept intact, including variation selectors, ZWJ and flag tags. */
class EmojiCatalog private constructor(val entries: List<EmojiEntry>, val groups: List<Pair<String, String>>, val font: Typeface) {
    val byText = entries.associateBy { it.text }
    private val families = entries.groupBy { it.family }
    val primary = families.values.map { family -> family.firstOrNull { entry ->
        entry.text.codePoints().noneMatch { it in 0x1f3fb..0x1f3ff }
    } ?: family.first() }
    fun variants(entry: EmojiEntry): List<EmojiEntry> = families.getValue(entry.family)
    fun search(forms: List<String>): List<EmojiEntry> {
        val queries = forms.map(::normalize).distinct().filter { it.isNotBlank() }
            .map { it.split(Regex("\\s+")).filter(String::isNotEmpty) }
        if(queries.isEmpty()) return primary
        return entries.filter { entry -> queries.any { terms -> terms.all(entry.searchText::contains) } }
    }
    companion object {
        @Volatile private var cached: EmojiCatalog? = null
        @Synchronized fun load(context: Context): EmojiCatalog {
            cached?.let { return it }
            val json = JSONObject(context.assets.open("emoji/catalog.json").bufferedReader().use { it.readText() })
            val data = json.getJSONArray("entries")
            val paint = Paint().apply { typeface = Typeface.DEFAULT; textSize = 48f }
            val entries = (0 until data.length()).mapNotNull { i ->
                data.getJSONArray(i).let {
                    val text = it.getString(0)
                    if (paint.hasGlyph(text)) EmojiEntry(text, it.getInt(1), it.getString(2), it.getString(3))
                    else null
                }
            }
            val categories = json.getJSONArray("groups")
            val groups = (0 until categories.length()).map { i -> categories.getJSONArray(i).let { it.getString(0) to it.getString(1) } }
            return EmojiCatalog(entries, groups, Typeface.DEFAULT)
                .also { cached = it }
        }
        fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
            .map { if(it in 'ァ'..'ヶ') (it.code - 0x60).toChar() else it }.joinToString("")
    }
}

class EmojiHistory(private val preferences: SharedPreferences) {
    fun recent(privateMode: Boolean): List<String> {
        if(privateMode) return emptyList()
        return runCatching {
            val data = JSONArray(preferences.getString("recent", "[]"))
            (0 until data.length()).map(data::getString).take(64)
        }.getOrDefault(emptyList())
    }
    fun record(text: String, privateMode: Boolean) {
        if(privateMode) return
        preferences.edit().putString("recent", JSONArray((listOf(text) + recent(false).filterNot { it == text }).take(64)).toString()).apply()
    }
    fun clear() {
        preferences.edit().remove("recent").apply()
    }
}

object EmojiText {
    fun lastCharacterLength(text: String): Int {
        if(text.isEmpty()) return 0
        val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
        iterator.setText(text)
        return text.length - iterator.preceding(text.length).coerceAtLeast(0)
    }
}
