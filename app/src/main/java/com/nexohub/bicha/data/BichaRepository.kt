package com.nexohub.bicha.data

import android.content.Context

class BichaRepository(context: Context) {
    private val prefs = context.getSharedPreferences("bicha_prefs_v3", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_LIKED_IDS = "liked_ids"
        private const val KEY_PETALS_ENABLED = "petals_enabled"
        private const val KEY_APP_PIN = "app_pin"
        private const val KEY_REACTIONS_PREFIX = "rx_"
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

    fun isPetalsEnabled(): Boolean = prefs.getBoolean(KEY_PETALS_ENABLED, true)

    fun setPetalsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PETALS_ENABLED, enabled).apply()
    }

    fun getAppPin(): String = prefs.getString(KEY_APP_PIN, "") ?: ""

    fun setAppPin(pin: String) {
        prefs.edit().putString(KEY_APP_PIN, pin.trim()).apply()
    }

    fun getReactionEmoji(messageId: String): String =
        prefs.getString("$KEY_REACTIONS_PREFIX$messageId", "") ?: ""

    fun setReactionEmoji(messageId: String, emoji: String) {
        prefs.edit().putString("$KEY_REACTIONS_PREFIX$messageId", emoji).apply()
    }
}
