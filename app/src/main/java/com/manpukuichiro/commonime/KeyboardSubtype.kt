package com.manpukuichiro.commonime

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype

object KeyboardSubtype {
    fun imeId(context: Context) = ComponentName(context, CommonImeService::class.java).flattenToShortString()
    fun sync(context: Context): InputMethodSubtype? {
        val manager = context.getSystemService(InputMethodManager::class.java)
        val id = imeId(context)
        val info = manager.inputMethodList.firstOrNull { it.id == id } ?: return null
        val layout = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getString("japanese_layout", "flick")
        val selectedId = if (layout == "qwerty") 102 else 101
        val subtype = (0 until info.subtypeCount).map(info::getSubtypeAt)
            .firstOrNull { it.hashCode() == selectedId } ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            manager.setExplicitlyEnabledInputMethodSubtypes(id, intArrayOf(selectedId))
        }
        return subtype
    }
}
