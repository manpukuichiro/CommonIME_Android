package com.manpukuichiro.commonime

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

enum class AppLanguage(val key: String, val languageTag: String?) {
    SYSTEM("system", null),
    JAPANESE("ja", "ja"),
    ENGLISH("en", "en");

    companion object {
        const val PREF_KEY = "app_language"

        fun fromKey(value: String?): AppLanguage = entries.firstOrNull { it.key == value } ?: SYSTEM

        fun current(context: Context): AppLanguage {
            val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            return fromKey(prefs.getString(PREF_KEY, SYSTEM.key))
        }

        fun set(context: Context, language: AppLanguage) {
            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .edit()
                .putString(PREF_KEY, language.key)
                .apply()
        }

        fun wrap(base: Context): Context {
            val tag = current(base).languageTag ?: return base
            val config = Configuration(base.resources.configuration)
            config.setLocales(LocaleList(Locale.forLanguageTag(tag)))
            return base.createConfigurationContext(config)
        }
    }
}
