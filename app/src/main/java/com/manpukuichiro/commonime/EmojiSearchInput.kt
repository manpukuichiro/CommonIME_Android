package com.manpukuichiro.commonime

/** Local search composition; it never writes to the application's input connection. */
class EmojiSearchInput(english: Boolean, private val japaneseQwerty: Boolean) {
    var english = english
        private set
    private var prefix = ""
    private val romaji = RomajiInput()
    val useRomaji get() = !english && japaneseQwerty
    val useFlick get() = !english && !japaneseQwerty
    val raw get() = prefix + romaji.raw
    val text get() = prefix + romaji.text
    val finalized get() = prefix + romaji.finalized
    fun clear() { prefix = ""; romaji.clear() }
    fun append(value: String) {
        if(raw.length + value.length > 48) return
        if(useRomaji) romaji.append(value) else prefix += value
    }
    fun delete() {
        if(romaji.raw.isNotEmpty()) romaji.delete()
        else prefix = KanaInput.deleteLast(prefix)
    }
    fun modifyKana() { if(useFlick) prefix = KanaInput.modify(prefix) }
    fun toggleLanguage() {
        prefix = finalized; romaji.clear(); english = !english
    }
}
