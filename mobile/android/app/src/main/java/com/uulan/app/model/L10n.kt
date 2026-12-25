package com.uulan.app.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * User-selectable app language. Codes match Rust's `uulan_core::i18n::Language`
 * (0 = System, 1 = Zh, 2 = En).
 */
enum class AppLanguage(val id: String, val code: Int) {
    System("System", 0),
    Zh("Zh", 1),
    En("En", 2);

    val label: String
        get() = when (this) {
            System -> L10n.tr("跟随系统", "System")
            Zh -> "简体中文"
            En -> "English"
        }

    companion object {
        fun fromId(id: String?): AppLanguage =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: System
    }
}

/**
 * Lightweight Compose-reactive localization helper for Android.
 * Reading `isEn` or calling `tr(...)` inside a `@Composable` automatically
 * subscribes to language changes via Snapshot state.
 */
object L10n {
    var preference by mutableStateOf(AppLanguage.System)
        private set

    private var systemIsEn: Boolean = detectSystemIsEn()

    fun detectSystemIsEn(): Boolean {
        val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
        return !lang.startsWith("zh")
    }

    fun setSystemIsEn(isEn: Boolean) {
        systemIsEn = isEn
    }

    fun setLanguage(lang: AppLanguage) {
        preference = lang
    }

    val isEn: Boolean
        get() = when (preference) {
            AppLanguage.System -> systemIsEn
            AppLanguage.Zh -> false
            AppLanguage.En -> true
        }

    fun tr(zh: String, en: String): String = if (isEn) en else zh
}
