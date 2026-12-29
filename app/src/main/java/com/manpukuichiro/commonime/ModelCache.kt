package com.manpukuichiro.commonime

import android.content.Context
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream

/** Extracts gzip-compressed model assets once into noBackupFilesDir for read-only mmap. */
object ModelCache {
    data class Paths(val dictionary: File, val languageModel: File)

    private const val DICTIONARY = "commonime-unidic.bin"
    private const val LANGUAGE_MODEL = "commonime-language-model.bin"

    @Synchronized
    fun ensureExtracted(context: Context): Paths {
        val dir = context.noBackupFilesDir.resolve("models")
        if (!dir.isDirectory && !dir.mkdirs()) {
            throw IllegalStateException("Failed to create model cache directory: $dir")
        }
        return Paths(
            dictionary = ensureOne(context, dir, DICTIONARY),
            languageModel = ensureOne(context, dir, LANGUAGE_MODEL),
        )
    }

    private fun ensureOne(context: Context, dir: File, name: String): File {
        val assetPath = "models/$name.z"
        val (stamp, expectedSize) = gzipStamp(context, assetPath)
        val target = dir.resolve(name)
        val stampFile = dir.resolve("$name.stamp")
        if (target.isFile && target.length() == expectedSize &&
            stampFile.isFile && stampFile.readText() == stamp
        ) {
            return target
        }

        val tmp = dir.resolve("$name.tmp")
        tmp.delete()
        try {
            context.assets.open(assetPath).use { raw ->
                GZIPInputStream(BufferedInputStream(raw, 65536), 65536).use { gzip ->
                    BufferedOutputStream(FileOutputStream(tmp), 65536).use { out ->
                        val buffer = ByteArray(65536)
                        while (true) {
                            val read = gzip.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                        }
                    }
                }
            }
            if (tmp.length() != expectedSize) {
                throw IllegalStateException("Extracted size mismatch for $name: ${tmp.length()} != $expectedSize")
            }
            if (target.exists() && !target.delete()) {
                throw IllegalStateException("Failed to replace cached model: $target")
            }
            if (!tmp.renameTo(target)) {
                throw IllegalStateException("Failed to move cached model into place: $target")
            }
            stampFile.writeText(stamp)
            return target
        } catch (error: Throwable) {
            tmp.delete()
            throw error
        }
    }

    /** Reads compressed length + 8-byte gzip trailer (CRC32, ISIZE) in O(1) via uncompressed APK fd. */
    private fun gzipStamp(context: Context, assetPath: String): Pair<String, Long> {
        context.assets.openFd(assetPath).use { afd ->
            val compressedLength = afd.length
            require(compressedLength >= 18L) { "Invalid gzip asset: $assetPath" }
            val trailer = ByteArray(8)
            afd.createInputStream().use { input ->
                input.channel.position(afd.startOffset + compressedLength - 8L)
                var offset = 0
                while (offset < 8) {
                    val read = input.read(trailer, offset, 8 - offset)
                    if (read <= 0) throw IllegalStateException("Truncated gzip trailer: $assetPath")
                    offset += read
                }
            }
            val buf = ByteBuffer.wrap(trailer).order(ByteOrder.LITTLE_ENDIAN)
            val crc32 = buf.int.toLong() and 0xFFFFFFFFL
            val isize = buf.int.toLong() and 0xFFFFFFFFL
            return "$compressedLength:$crc32:$isize" to isize
        }
    }
}
