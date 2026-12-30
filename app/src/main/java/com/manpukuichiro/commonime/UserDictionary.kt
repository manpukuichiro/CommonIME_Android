package com.manpukuichiro.commonime

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream

data class UserWord(val reading: String, val surface: String)
data class UserDictionaryParseResult(val words: List<UserWord>, val skippedInvalid: Int)
data class UserDictionaryImportResult(
    val added: Int,
    val skippedDuplicates: Int,
    val truncated: Int,
    val totalAfter: Int,
)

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

    @Synchronized
    fun importWords(words: List<UserWord>, replaceExisting: Boolean = false): UserDictionaryImportResult {
        val (merged, result) = mergeImportWords(entries(), words, replaceExisting)
        save(merged)
        return result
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
        const val MAX_IMPORT_BYTES = 2 * 1024 * 1024
        const val DEFAULT_EXPORT_FILENAME = "commonime-user-dictionary.txt"
        private const val MAX_PREFIX_MATCHES = 3

        private fun sanitizeField(raw: String): String =
            raw.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ').trim()

        fun formatTsv(entries: List<UserWord>): String = buildString {
            append("# CommonIME User Dictionary (UTF-8 TSV)\n")
            for (entry in entries) {
                val r = sanitizeField(entry.reading)
                val s = sanitizeField(entry.surface)
                if (r.isNotEmpty() && s.isNotEmpty()) {
                    append(r).append('\t').append(s).append("\t名詞\n")
                }
            }
        }

        fun parseImportBytes(bytes: ByteArray): UserDictionaryParseResult {
            if (bytes.isEmpty()) return UserDictionaryParseResult(emptyList(), 0)
            val textBytes = if (isZipHeader(bytes)) {
                extractTextBytesFromZip(bytes, MAX_IMPORT_BYTES) ?: return UserDictionaryParseResult(emptyList(), 0)
            } else {
                bytes
            }
            return parseImportText(decodeText(textBytes))
        }

        fun decodeText(bytes: ByteArray): String {
            if (bytes.isEmpty()) return ""
            if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
                return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            }
            if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            }
            if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            }
            val utf8 = runCatching {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString()
            }.getOrNull()
            if (utf8 != null) return utf8
            val ms932 = runCatching { Charset.forName("MS932") }.getOrNull()
            return if (ms932 != null) String(bytes, ms932) else String(bytes, Charsets.UTF_8)
        }

        fun parseImportText(raw: String): UserDictionaryParseResult {
            val cleaned = raw.removePrefix("\uFEFF")
            val trimmed = cleaned.trim()
            if (trimmed.isEmpty()) return UserDictionaryParseResult(emptyList(), 0)
            if (trimmed.startsWith("[")) {
                parseImportJson(trimmed)?.let { return it }
            }
            val words = ArrayList<UserWord>()
            val seen = HashSet<Pair<String, String>>()
            var skippedInvalid = 0
            for (line in cleaned.lineSequence()) {
                val stripped = line.trimStart()
                if (stripped.isEmpty() || stripped.startsWith("#") || stripped.startsWith("!")) continue
                val cols = line.split('\t')
                if (cols.size < 2) {
                    skippedInvalid++
                    continue
                }
                val reading = normalizeReading(sanitizeField(cols[0]))
                val surface = sanitizeField(cols[1])
                if (reading.isEmpty() || surface.isEmpty() ||
                    reading.length > MAX_FIELD_LENGTH || surface.length > MAX_FIELD_LENGTH ||
                    reading.any { it.code < 0x20 } || surface.any { it.code < 0x20 }
                ) {
                    skippedInvalid++
                    continue
                }
                if (seen.add(reading to surface)) {
                    words.add(UserWord(reading, surface))
                }
            }
            return UserDictionaryParseResult(words, skippedInvalid)
        }

        fun mergeImportWords(
            existing: List<UserWord>,
            incoming: List<UserWord>,
            replaceExisting: Boolean = false,
            maxEntries: Int = MAX_ENTRIES,
        ): Pair<List<UserWord>, UserDictionaryImportResult> {
            val current = if (replaceExisting) emptyList() else existing
            val seen = current.mapTo(HashSet()) { it.reading to it.surface }
            val merged = ArrayList<UserWord>(current.size + incoming.size)
            merged.addAll(current)
            var added = 0
            var skippedDuplicates = 0
            var truncated = 0
            for (raw in incoming) {
                val reading = normalizeReading(raw.reading)
                val surface = sanitizeField(raw.surface)
                if (reading.isEmpty() || surface.isEmpty()) continue
                if (reading.length > MAX_FIELD_LENGTH || surface.length > MAX_FIELD_LENGTH) continue
                val key = reading to surface
                if (!seen.add(key)) {
                    skippedDuplicates++
                    continue
                }
                if (merged.size >= maxEntries) {
                    truncated++
                    continue
                }
                merged.add(UserWord(reading, surface))
                added++
            }
            return merged to UserDictionaryImportResult(
                added = added,
                skippedDuplicates = skippedDuplicates,
                truncated = truncated,
                totalAfter = merged.size,
            )
        }

        private fun parseImportJson(trimmed: String): UserDictionaryParseResult? {
            var pos = 0
            val len = trimmed.length
            fun skipWs() {
                while (pos < len && trimmed[pos].isWhitespace()) pos++
            }
            fun parseString(): String? {
                skipWs()
                if (pos >= len || trimmed[pos] != '"') return null
                pos++
                val sb = StringBuilder()
                while (pos < len) {
                    val ch = trimmed[pos++]
                    when (ch) {
                        '"' -> return sb.toString()
                        '\\' -> {
                            if (pos >= len) return null
                            when (val esc = trimmed[pos++]) {
                                '"', '\\', '/' -> sb.append(esc)
                                'b' -> sb.append('\b')
                                'f' -> sb.append('\u000C')
                                'n' -> sb.append('\n')
                                'r' -> sb.append('\r')
                                't' -> sb.append('\t')
                                'u' -> {
                                    if (pos + 4 > len) return null
                                    val code = trimmed.substring(pos, pos + 4).toIntOrNull(16) ?: return null
                                    sb.append(code.toChar())
                                    pos += 4
                                }
                                else -> return null
                            }
                        }
                        else -> sb.append(ch)
                    }
                }
                return null
            }
            fun skipValue(): Boolean {
                skipWs()
                if (pos >= len) return false
                return when (trimmed[pos]) {
                    '"' -> parseString() != null
                    '{' -> {
                        pos++
                        skipWs()
                        if (pos < len && trimmed[pos] == '}') { pos++; return true }
                        while (pos < len) {
                            if (parseString() == null) return false
                            skipWs()
                            if (pos >= len || trimmed[pos] != ':') return false
                            pos++
                            if (!skipValue()) return false
                            skipWs()
                            if (pos < len && trimmed[pos] == ',') { pos++; continue }
                            if (pos < len && trimmed[pos] == '}') { pos++; return true }
                            return false
                        }
                        false
                    }
                    '[' -> {
                        pos++
                        skipWs()
                        if (pos < len && trimmed[pos] == ']') { pos++; return true }
                        while (pos < len) {
                            if (!skipValue()) return false
                            skipWs()
                            if (pos < len && trimmed[pos] == ',') { pos++; continue }
                            if (pos < len && trimmed[pos] == ']') { pos++; return true }
                            return false
                        }
                        false
                    }
                    else -> {
                        val start = pos
                        while (pos < len && trimmed[pos] !in ",]} \t\r\n") pos++
                        pos > start
                    }
                }
            }
            fun parseObject(): Map<String, String>? {
                skipWs()
                if (pos >= len || trimmed[pos] != '{') return null
                pos++
                val map = HashMap<String, String>()
                skipWs()
                if (pos < len && trimmed[pos] == '}') { pos++; return map }
                while (pos < len) {
                    val key = parseString() ?: return null
                    skipWs()
                    if (pos >= len || trimmed[pos] != ':') return null
                    pos++
                    skipWs()
                    if (pos < len && trimmed[pos] == '"') {
                        val value = parseString() ?: return null
                        map[key] = value
                    } else if (!skipValue()) {
                        return null
                    }
                    skipWs()
                    if (pos < len && trimmed[pos] == ',') { pos++; continue }
                    if (pos < len && trimmed[pos] == '}') { pos++; return map }
                    return null
                }
                return null
            }

            skipWs()
            if (pos >= len || trimmed[pos] != '[') return null
            pos++
            val words = ArrayList<UserWord>()
            val seen = HashSet<Pair<String, String>>()
            var skippedInvalid = 0
            skipWs()
            if (pos < len && trimmed[pos] == ']') {
                pos++
                return UserDictionaryParseResult(words, 0)
            }
            while (pos < len) {
                skipWs()
                if (pos < len && trimmed[pos] == '{') {
                    val obj = parseObject() ?: return null
                    val rawReading = obj["r"].orEmpty().ifEmpty { obj["reading"].orEmpty() }
                    val rawSurface = obj["s"].orEmpty().ifEmpty { obj["surface"].orEmpty() }
                    val reading = normalizeReading(sanitizeField(rawReading))
                    val surface = sanitizeField(rawSurface)
                    if (reading.isEmpty() || surface.isEmpty() ||
                        reading.length > MAX_FIELD_LENGTH || surface.length > MAX_FIELD_LENGTH
                    ) {
                        skippedInvalid++
                    } else if (seen.add(reading to surface)) {
                        words.add(UserWord(reading, surface))
                    }
                } else if (skipValue()) {
                    skippedInvalid++
                } else {
                    return null
                }
                skipWs()
                if (pos < len && trimmed[pos] == ',') { pos++; continue }
                if (pos < len && trimmed[pos] == ']') {
                    pos++
                    return UserDictionaryParseResult(words, skippedInvalid)
                }
                return null
            }
            return null
        }

        private fun isZipHeader(bytes: ByteArray): Boolean =
            bytes.size >= 4 &&
                bytes[0] == 0x50.toByte() &&
                bytes[1] == 0x4B.toByte() &&
                bytes[2] == 0x03.toByte() &&
                bytes[3] == 0x04.toByte()

        private fun extractTextBytesFromZip(bytes: ByteArray, maxBytes: Int): ByteArray? = runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val lower = entry.name.lowercase()
                    if (lower.endsWith(".txt") || lower.endsWith(".tsv") || lower.endsWith(".json") || !lower.contains('.')) {
                        if (out.size() > 0) out.write('\n'.code)
                        while (true) {
                            val n = zis.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > maxBytes) return null
                            out.write(buf, 0, n)
                        }
                    }
                    zis.closeEntry()
                }
                out.toByteArray().takeIf { it.isNotEmpty() }
            }
        }.getOrNull()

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
