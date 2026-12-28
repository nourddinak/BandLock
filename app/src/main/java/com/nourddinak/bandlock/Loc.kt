package com.nourddinak.bandlock

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.nourddinak.bandlock.core.Status

/** The app's languages. Tag "" = follow the phone. Names are shown in their own language. */
object Loc {
    val languages = listOf(
        "en" to "English", "ar" to "العربية", "fr" to "Français", "es" to "Español", "pt-BR" to "Português (Brasil)",
        "de" to "Deutsch", "it" to "Italiano", "nl" to "Nederlands", "pl" to "Polski", "tr" to "Türkçe",
        "ru" to "Русский", "uk" to "Українська", "fa" to "فارسی", "ur" to "اردو", "hi" to "हिन्दी",
        "bn" to "বাংলা", "in" to "Bahasa Indonesia", "vi" to "Tiếng Việt", "th" to "ไทย",
        "zh-CN" to "简体中文", "zh-TW" to "繁體中文", "ja" to "日本語", "ko" to "한국어",
    )

    /** The picked tag, or "" for system. */
    fun current(): String = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore(',').let { t ->
        languages.firstOrNull { it.first.equals(t, true) }?.first
            ?: languages.firstOrNull { it.first.substringBefore('-').equals(t.substringBefore('-'), true) }?.first ?: ""
    }

    fun set(tag: String) = AppCompatDelegate.setApplicationLocales(
        if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
    )

    /** Below Android 13 only activities follow the picked language; this gives services the same strings. */
    fun ctx(c: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return c
        val l = AppCompatDelegate.getApplicationLocales()
        if (l.isEmpty) return c
        val conf = Configuration(c.resources.configuration)
        conf.setLocales(android.os.LocaleList.forLanguageTags(l.toLanguageTags()))
        return c.createConfigurationContext(conf)
    }
}

val Status.res: Int get() = when (this) {
    Status.OFF -> R.string.st_off
    Status.LOCKED -> R.string.locked
    Status.SWITCHING -> R.string.st_switching
    Status.WAITING -> R.string.st_waiting
    Status.FALLBACK -> R.string.st_fallback
    Status.AWAY -> R.string.not_nearby
    Status.STARTING -> R.string.st_starting
    Status.WRONG_PASSWORD -> R.string.wrong_password
}
