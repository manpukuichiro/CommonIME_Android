package com.manpukuichiro.commonime

/** Editable kana prefix, pending romaji, and the unconverted suffix. */
class ComposingReading {
    private var prefix = ""
    private val romaji = RomajiInput()
    var suffix = ""
        private set
    val text get() = prefix + romaji.text + suffix
    val cursor get() = prefix.length + romaji.text.length
    val target get() = prefix + romaji.finalized
    val raw get() = if (prefix.isEmpty()) romaji.raw else ""
    val finalized get() = target + suffix

    fun clear() { prefix = ""; suffix = ""; romaji.clear() }
    fun restore(value: String, position: Int = value.length) {
        clear()
        val at = position.coerceIn(0, value.length)
        prefix = value.substring(0, at); suffix = value.substring(at)
    }
    private fun freeze() { prefix += romaji.finalized; romaji.clear() }
    fun move(direction: Int) {
        freeze()
        val all = prefix + suffix
        val at = prefix.length
        val next = when {
            direction < 0 && at > 0 -> all.offsetByCodePoints(at, -1)
            direction > 0 && at < all.length -> all.offsetByCodePoints(at, 1)
            else -> at
        }
        restore(all, next)
    }
    fun append(value: String, qwerty: Boolean) {
        if (qwerty) romaji.append(value)
        else { freeze(); prefix += value }
    }
    fun delete() {
        if (romaji.raw.isNotEmpty()) romaji.delete()
        else prefix = KanaInput.deleteLast(prefix)
    }
    fun modify() { freeze(); prefix = KanaInput.modify(prefix) }
}
