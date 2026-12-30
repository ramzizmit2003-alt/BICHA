package com.nexohub.bicha.data

enum class ThemeMode { SYSTEM, DARK, AMOLED, LIGHT }
enum class AppLanguage { AR, EN }
enum class AppTab { CHATS, CHAT, SETTINGS }

data class UserSession(
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val expiresAtMs: Long = 0L
) {
    val isSignedIn: Boolean get() = userId.isNotBlank() && email.isNotBlank()
}

data class FriendProfile(
    val id: String,
    val email: String,
    val displayName: String,
    val avatarUrl: String = ""
)

data class DirectConversation(
    val id: String,
    val peerId: String,
    val peerName: String,
    val peerEmail: String,
    val lastMessage: String = "",
    val lastMessageAt: String = ""
)

data class DirectMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val content: String,
    val createdAt: String = "",
    val likes: Int = 0,
    val likedByMe: Boolean = false
)

sealed class CloudResult<out T> {
    data class Ok<T>(val value: T) : CloudResult<T>()
    data class Err(val message: String) : CloudResult<Nothing>()
}

object ConversationIds {
    fun pairFor(userId1: String, userId2: String): Pair<String, String> {
        return if (userId1 <= userId2) userId1 to userId2 else userId2 to userId1
    }

    fun dmIdFor(userId1: String, userId2: String): String {
        val (a, b) = pairFor(userId1, userId2)
        return "dm_${a}_$b"
    }
}
