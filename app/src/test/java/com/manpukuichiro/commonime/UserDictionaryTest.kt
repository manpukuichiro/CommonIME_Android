package com.manpukuichiro.commonime

import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserDictionaryTest {
    @Test
    fun normalizesKatakanaAndFullWidthAscii() {
        assertEquals("めあど", UserDictionary.normalizeReading("  メアド "))
        assertEquals("abc123", UserDictionary.normalizeReading("ＡＢＣ１２３"))
        assertEquals("じゅうしょ", UserDictionary.normalizeReading("ジュウショ"))
    }

    @Test
    fun exactMatchPromotedToTopAndDeduplicated() {
        val entries = listOf(
            UserWord("めあど", "test@example.com"),
            UserWord("めあどしごと", "work@example.com"),
        )
        val base = listOf(
            Candidate("メアド", 0, ""),
            Candidate("test@example.com", 0, ""),
            Candidate("めあど", 0, ""),
        )
        val merged = UserDictionary.mergeCandidates("めあど", base, entries, allowPrefix = true)
        assertEquals(
            listOf("test@example.com", "work@example.com", "メアド", "めあど"),
            merged.map { it.text },
        )
        assertTrue(merged[0].flags and NativeEngine.FLAG_USER_DICT != 0)
        assertTrue(merged[1].flags and NativeEngine.FLAG_USER_DICT != 0)
    }

    @Test
    fun prefixMatchAppearsAfterTopChoice() {
        val entries = listOf(UserWord("めあど", "test@example.com"))
        val base = listOf(Candidate("目当て", 0, ""), Candidate("メア", 0, ""))
        val merged = UserDictionary.mergeCandidates("めあ", base, entries, allowPrefix = true)
        assertEquals(listOf("目当て", "test@example.com", "メア"), merged.map { it.text })
    }

    @Test
    fun singleCharReadingDoesNotTriggerPrefixMatch() {
        val entries = listOf(UserWord("めあど", "test@example.com"))
        val base = listOf(Candidate("目", 0, ""))
        val merged = UserDictionary.mergeCandidates("め", base, entries, allowPrefix = true)
        assertEquals(listOf("目"), merged.map { it.text })
    }

    @Test
    fun formatTsvRoundTripsCleanly() {
        val entries = listOf(
            UserWord("めあど", "test@example.com"),
            UserWord("じゅうしょ", "東京都千代田区1-1"),
        )
        val tsv = UserDictionary.formatTsv(entries)
        val parsed = UserDictionary.parseImportText(tsv)
        assertEquals(entries, parsed.words)
        assertEquals(0, parsed.skippedInvalid)
    }

    @Test
    fun parsesMsImeMozcAndGboardTsvCommentsAndDeduplicates() {
        val raw = "\uFEFF!Microsoft IME Dictionary Tool\r\n" +
            "# Gboard Dictionary version:1\r\n" +
            "メアド\ttest@example.com\t名詞\t仕事用\r\n" +
            "めあど\ttest@example.com\tja-JP\r\n" +
            "ＡＢＣ\tAlphaBeta\r\n" +
            "invalid-line-without-tab\r\n" +
            "\tmissing-reading\r\n"
        val parsed = UserDictionary.parseImportText(raw)
        assertEquals(
            listOf(
                UserWord("めあど", "test@example.com"),
                UserWord("abc", "AlphaBeta"),
            ),
            parsed.words,
        )
        assertEquals(2, parsed.skippedInvalid)
    }

    @Test
    fun decodesUtf16LeBomAndShiftJis() {
        val content = "めあど\tテスト@example.com\t名詞\r\n"
        val utf16Le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + content.toByteArray(Charsets.UTF_16LE)
        val parsedUtf16 = UserDictionary.parseImportBytes(utf16Le)
        assertEquals(listOf(UserWord("めあど", "テスト@example.com")), parsedUtf16.words)

        val sjisBytes = content.toByteArray(Charset.forName("MS932"))
        val parsedSjis = UserDictionary.parseImportBytes(sjisBytes)
        assertEquals(listOf(UserWord("めあど", "テスト@example.com")), parsedSjis.words)
    }

    @Test
    fun parsesGboardZipArchive() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("dictionary.txt"))
            zos.write("# Gboard Dictionary version:1\nじゅうしょ\t東京都渋谷区\tja-JP\n".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        val parsed = UserDictionary.parseImportBytes(baos.toByteArray())
        assertEquals(listOf(UserWord("じゅうしょ", "東京都渋谷区")), parsed.words)
        assertEquals(0, parsed.skippedInvalid)
    }

    @Test
    fun parsesJsonImport() {
        val raw = """[{"r":"メアド","s":"a@example.com"},{"reading":"でんわ","surface":"090-0000-0000"}]"""
        val parsed = UserDictionary.parseImportText(raw)
        assertEquals(
            listOf(
                UserWord("めあど", "a@example.com"),
                UserWord("でんわ", "090-0000-0000"),
            ),
            parsed.words,
        )
        assertEquals(0, parsed.skippedInvalid)
    }

    @Test
    fun mergeImportWordsHandlesMergeReplaceDuplicatesAndLimit() {
        val existing = listOf(UserWord("めあど", "a@example.com"))
        val incoming = listOf(
            UserWord("めあど", "a@example.com"),
            UserWord("じゅうしょ", "東京都"),
            UserWord("でんわ", "090"),
        )
        val (merged, result) = UserDictionary.mergeImportWords(existing, incoming, replaceExisting = false, maxEntries = 2)
        assertEquals(listOf(UserWord("めあど", "a@example.com"), UserWord("じゅうしょ", "東京都")), merged)
        assertEquals(1, result.added)
        assertEquals(1, result.skippedDuplicates)
        assertEquals(1, result.truncated)
        assertEquals(2, result.totalAfter)

        val (replaced, replaceResult) = UserDictionary.mergeImportWords(existing, incoming, replaceExisting = true, maxEntries = 10)
        assertEquals(3, replaced.size)
        assertEquals(3, replaceResult.added)
        assertEquals(0, replaceResult.skippedDuplicates)
    }
}
