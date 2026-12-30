package com.nexohub.bicha.data

import android.content.Context

class BichaRepository(context: Context) {
    private val prefs = context.getSharedPreferences("bicha_prefs_v2", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_LIKED_IDS = "liked_ids"
    }

    fun getLanguage(): AppLanguage {
        val raw = prefs.getString(KEY_LANGUAGE, AppLanguage.AR.name)
        return runCatching { AppLanguage.valueOf(raw ?: AppLanguage.AR.name) }.getOrDefault(AppLanguage.AR)
    }

    fun setLanguage(lang: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, lang.name).apply()
    }

    fun getThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME, ThemeMode.DARK.name)
        return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.DARK.name) }.getOrDefault(ThemeMode.DARK)
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun getLikedIds(): Set<String> = prefs.getStringSet(KEY_LIKED_IDS, emptySet())?.toSet() ?: emptySet()

    fun setLikedIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_LIKED_IDS, ids).apply()
    }
}
