package com.nexohub.bicha.data

enum class ThemeMode { SYSTEM, DARK, AMOLED, LIGHT }
enum class AppLanguage { AR, EN }
enum class AppTab { CHATS, CHAT, SETTINGS }

data class ChatRoom(
    val id: String,
    val name: String,
    val createdAt: String = ""
)

data class ChatMessage(
    val id: String,
    val roomId: String,
    val senderName: String,
    val senderId: String,
    val content: String,
    val createdAt: String = "",
    val likes: Int = 0,
    val likedByMe: Boolean = false
)

data class SupabaseConfig(
    val url: String = "",
    val anonKey: String = "",
    val enabled: Boolean = false
) {
    val isConfigured: Boolean get() = url.isNotBlank() && anonKey.isNotBlank()
    val cleanUrl: String get() = url.trim().trimEnd('/')
}

sealed class CloudResult<out T> {
    data class Ok<T>(val value: T) : CloudResult<T>()
    data class Err(val message: String) : CloudResult<Nothing>()
}
