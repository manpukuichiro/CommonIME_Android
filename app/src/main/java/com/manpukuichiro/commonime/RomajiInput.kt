package com.manpukuichiro.commonime

/** Small, dictionary-free adapter to the Windows romaji composer. Confined to the UI thread. */
class RomajiInput {
    var raw = ""
        private set
    var text = ""
        private set
    var finalized = ""
        private set
    fun clear() { raw = ""; text = ""; finalized = "" }
    fun append(value: String) = update(value, false)
    fun delete() = update("", true)
    private fun update(value: String, deleting: Boolean) {
        val result = compose(raw, value, deleting)
        raw = result[0]; text = result[1]; finalized = result[2]
    }
    private external fun compose(raw: String, value: String, deleting: Boolean): Array<String>
    companion object { init { System.loadLibrary("commonime") } }
}
