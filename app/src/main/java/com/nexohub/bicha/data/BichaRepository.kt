package com.nexohub.bicha.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class BichaRepository(context: Context) {
    private val prefs = context.getSharedPreferences("bicha_prefs_v1", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_SUPABASE_URL = "supabase_url"
        private const val KEY_SUPABASE_KEY = "supabase_anon_key"
        private const val KEY_SUPABASE_ENABLED = "supabase_enabled"
        private const val KEY_ROOMS = "rooms_json"
        private const val KEY_MESSAGES = "messages_json"
        private const val KEY_LIKED_IDS = "liked_ids"
    }

    fun getDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = "u_" + UUID.randomUUID().toString().replace("-", "").take(12)
        prefs.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    fun getDisplayName(): String = prefs.getString(KEY_DISPLAY_NAME, "BICHA User") ?: "BICHA User"
    fun setDisplayName(name: String) {
        prefs.edit().putString(KEY_DISPLAY_NAME, name.trim().ifBlank { "BICHA User" }).apply()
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

    fun getSupabaseConfig(): SupabaseConfig {
        val savedUrl = prefs.getString(KEY_SUPABASE_URL, null)
        val savedKey = prefs.getString(KEY_SUPABASE_KEY, null)
        return SupabaseConfig(
            url = if (savedUrl.isNullOrBlank()) SupabaseChatClient.DEFAULT_SUPABASE_URL else savedUrl,
            anonKey = if (savedKey.isNullOrBlank()) SupabaseChatClient.DEFAULT_SUPABASE_PUBLISHABLE_KEY else savedKey,
            enabled = prefs.getBoolean(KEY_SUPABASE_ENABLED, true)
        )
    }

    fun saveSupabaseConfig(config: SupabaseConfig) {
        prefs.edit()
            .putString(KEY_SUPABASE_URL, config.url.trim())
            .putString(KEY_SUPABASE_KEY, config.anonKey.trim())
            .putBoolean(KEY_SUPABASE_ENABLED, config.enabled)
            .apply()
    }

    fun getLikedIds(): Set<String> = prefs.getStringSet(KEY_LIKED_IDS, emptySet())?.toSet() ?: emptySet()

    fun setLikedIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_LIKED_IDS, ids).apply()
    }

    fun loadRooms(): List<ChatRoom> {
        val raw = prefs.getString(KEY_ROOMS, null)
        if (raw.isNullOrBlank()) {
            return listOf(
                ChatRoom(id = "general", name = "General", createdAt = ""),
                ChatRoom(id = "supabase", name = "Supabase Cloud", createdAt = "")
            )
        }
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(ChatRoom(o.optString("id"), o.optString("name"), o.optString("createdAt")))
                }
            }
        }.getOrDefault(listOf(ChatRoom(id = "general", name = "General")))
    }

    fun saveRooms(rooms: List<ChatRoom>) {
        val arr = JSONArray()
        rooms.forEach {
            arr.put(
                JSONObject().apply {
                    put("id", it.id)
                    put("name", it.name)
                    put("createdAt", it.createdAt)
                }
            )
        }
        prefs.edit().putString(KEY_ROOMS, arr.toString()).apply()
    }

    fun loadMessages(): List<ChatMessage> {
        val raw = prefs.getString(KEY_MESSAGES, null)
        if (raw.isNullOrBlank()) {
            return listOf(
                ChatMessage(
                    id = "welcome_1",
                    roomId = "general",
                    senderName = "BICHA",
                    senderId = "system",
                    content = "أهلاً بك في BICHA! يمكنك إرسال واستقبال الرسائل مباشرة عبر Supabase.\nWelcome to BICHA! Live messaging via Supabase is ready.",
                    createdAt = "",
                    likes = 1
                )
            )
        }
        val liked = getLikedIds()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id")
                    add(
                        ChatMessage(
                            id = id,
                            roomId = o.optString("roomId"),
                            senderName = o.optString("senderName"),
                            senderId = o.optString("senderId"),
                            content = o.optString("content"),
                            createdAt = o.optString("createdAt"),
                            likes = o.optInt("likes", 0),
                            likedByMe = id in liked
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveMessages(messages: List<ChatMessage>) {
        val arr = JSONArray()
        messages.forEach {
            arr.put(
                JSONObject().apply {
                    put("id", it.id)
                    put("roomId", it.roomId)
                    put("senderName", it.senderName)
                    put("senderId", it.senderId)
                    put("content", it.content)
                    put("createdAt", it.createdAt)
                    put("likes", it.likes)
                }
            )
        }
        prefs.edit().putString(KEY_MESSAGES, arr.toString()).apply()
    }
}
