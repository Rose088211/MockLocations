package com.mockloc.util

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * 应用内语言切换（AppCompat per-app language）。
 *
 * 语言选择由 AppCompatDelegate 持久化（API 32 及以下依赖 AndroidManifest 中的
 * autoStoreLocales 声明），无需自行保存。
 */
object LocaleHelper {

    const val TAG_SYSTEM = "system"
    const val TAG_CHINESE = "zh"
    const val TAG_ENGLISH = "en"

    /** 当前选择的语言：system / zh / en */
    fun currentLanguageTag(): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (locales.isEmpty) return TAG_SYSTEM
        val tag = locales.toLanguageTags()
        return when {
            tag.startsWith(TAG_ENGLISH, ignoreCase = true) -> TAG_ENGLISH
            tag.startsWith(TAG_CHINESE, ignoreCase = true) -> TAG_CHINESE
            else -> TAG_SYSTEM
        }
    }

    /** 切换语言，传入 system / zh / en */
    fun applyLanguage(tag: String) {
        val locales = when (tag) {
            TAG_ENGLISH, TAG_CHINESE -> LocaleListCompat.forLanguageTags(tag)
            else -> LocaleListCompat.getEmptyLocaleList()
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    /** 当前是否使用英文（跟随系统时读取系统语言） */
    fun isEnglish(context: Context): Boolean {
        return when (currentLanguageTag()) {
            TAG_ENGLISH -> true
            TAG_CHINESE -> false
            else -> context.resources.configuration.locales[0].language
                .startsWith(TAG_ENGLISH, ignoreCase = true)
        }
    }
}
