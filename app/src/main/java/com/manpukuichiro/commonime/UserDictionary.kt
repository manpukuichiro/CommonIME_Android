package com.manpukuichiro.commonime

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class UserWord(val reading: String, val surface: String)

/** Offline per-device user dictionary persisted in app-private SharedPreferences. */
class UserDictionary(private val preferences: SharedPreferences) {
    private var cachedRaw: String? = null
    private var cachedEntries: List<UserWord> = emptyList()

    @Synchronized
    fun entries(): List<UserWord> {
        val raw = preferences.getString(KEY_ENTRIES, "[]") ?: "[]"
        if (raw != cachedRaw) {
            cachedEntries = parseJson(raw)
            cachedRaw = raw
        }
        return cachedEntries
    }

    @Synchronized
    fun addOrUpdate(reading: String, surface: String): Boolean {
        val normalizedReading = normalizeReading(reading)
        val trimmedSurface = surface.trim()
        if (normalizedReading.isEmpty() || trimmedSurface.isEmpty()) return false
        if (normalizedReading.length > MAX_FIELD_LENGTH || trimmedSurface.length > MAX_FIELD_LENGTH) return false
        val current = entries().filterNot { it.reading == normalizedReading && it.surface == trimmedSurface }
        val updated = (listOf(UserWord(normalizedReading, trimmedSurface)) + current).take(MAX_ENTRIES)
        save(updated)
        return true
    }

    @Synchronized
    fun remove(reading: String, surface: String): Boolean {
        val normalizedReading = normalizeReading(reading)
        val current = entries()
        val updated = current.filterNot { it.reading == normalizedReading && it.surface == surface }
        if (updated.size == current.size) return false
        save(updated)
        return true
    }

    @Synchronized
    fun replace(oldWord: UserWord, newReading: String, newSurface: String): Boolean {
        val normalizedReading = normalizeReading(newReading)
        val trimmedSurface = newSurface.trim()
        if (normalizedReading.isEmpty() || trimmedSurface.isEmpty()) return false
        if (normalizedReading.length > MAX_FIELD_LENGTH || trimmedSurface.length > MAX_FIELD_LENGTH) return false
        val current = entries().filterNot {
            (it.reading == oldWord.reading && it.surface == oldWord.surface) ||
                (it.reading == normalizedReading && it.surface == trimmedSurface)
        }
        val updated = (listOf(UserWord(normalizedReading, trimmedSurface)) + current).take(MAX_ENTRIES)
        save(updated)
        return true
    }

    @Synchronized
    fun clear() {
        save(emptyList())
    }

    private fun save(list: List<UserWord>) {
        val raw = toJson(list)
        cachedRaw = raw
        cachedEntries = list
        preferences.edit().putString(KEY_ENTRIES, raw).apply()
    }

    companion object {
        const val PREFS_NAME = "user_dictionary"
        private const val KEY_ENTRIES = "entries"
        const val MAX_ENTRIES = 500
        const val MAX_FIELD_LENGTH = 200
        private const val MAX_PREFIX_MATCHES = 3

        fun normalizeReading(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            val sb = StringBuilder(trimmed.length)
            for (ch in trimmed) {
                when {
                    ch in 'ァ'..'ヶ' -> sb.append((ch.code - 0x60).toChar())
                    ch in 'Ａ'..'Ｚ' -> sb.append((ch.code - 0xFEE0 + 0x20).toChar())
                    ch in 'ａ'..'ｚ' -> sb.append((ch.code - 0xFEE0).toChar())
                    ch in '０'..'９' -> sb.append((ch.code - 0xFEE0).toChar())
                    ch in 'A'..'Z' -> sb.append(ch.lowercaseChar())
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        fun parseJson(raw: String): List<UserWord> = runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val r = normalizeReading(obj.optString("r", ""))
                    val s = obj.optString("s", "").trim()
                    if (r.isNotEmpty() && s.isNotEmpty()) add(UserWord(r, s))
                }
            }.take(MAX_ENTRIES)
        }.getOrDefault(emptyList())

        fun toJson(entries: List<UserWord>): String {
            val array = JSONArray()
            for (entry in entries) {
                array.put(JSONObject().apply {
                    put("r", entry.reading)
                    put("s", entry.surface)
                })
            }
            return array.toString()
        }

        fun exactMatches(entries: List<UserWord>, reading: String): List<Candidate> {
            val normalized = normalizeReading(reading)
            if (normalized.isEmpty()) return emptyList()
            return entries.asSequence()
                .filter { it.reading == normalized }
                .map { Candidate(it.surface, NativeEngine.FLAG_USER_DICT, "") }
                .distinctBy { it.text }
                .toList()
        }

        fun prefixMatches(entries: List<UserWord>, reading: String): List<Candidate> {
            val normalized = normalizeReading(reading)
            if (normalized.length < 2) return emptyList()
            return entries.asSequence()
                .filter { it.reading.length > normalized.length && it.reading.startsWith(normalized) }
                .map { Candidate(it.surface, NativeEngine.FLAG_USER_DICT, "") }
                .distinctBy { it.text }
                .take(MAX_PREFIX_MATCHES)
                .toList()
        }

        /**
         * Places exact user-dictionary hits at the very top and optional prefix hits
         * right after the primary candidate, removing duplicate texts from base candidates.
         */
        fun mergeCandidates(
            reading: String,
            base: List<Candidate>,
            entries: List<UserWord>,
            allowPrefix: Boolean = true,
        ): List<Candidate> {
            if (entries.isEmpty() || reading.isEmpty()) return base
            val exact = exactMatches(entries, reading)
            val exactTexts = exact.mapTo(HashSet()) { it.text }
            val prefixes = if (allowPrefix) {
                prefixMatches(entries, reading).filterNot { it.text in exactTexts }
            } else emptyList()
            if (exact.isEmpty() && prefixes.isEmpty()) return base
            val addedTexts = HashSet<String>(exactTexts).apply {
                prefixes.forEach { add(it.text) }
            }
            val remaining = base.filterNot { it.text in addedTexts }
            if (prefixes.isEmpty()) return exact + remaining
            val result = ArrayList<Candidate>(exact.size + prefixes.size + remaining.size)
            if (exact.isNotEmpty()) {
                result.addAll(exact)
                result.addAll(prefixes)
                result.addAll(remaining)
            } else if (remaining.isNotEmpty()) {
                result.add(remaining.first())
                result.addAll(prefixes)
                result.addAll(remaining.drop(1))
            } else {
                result.addAll(prefixes)
            }
            return result
        }
    }
}
