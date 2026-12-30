package com.nexohub.bicha.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder

class SupabaseAuthAndChat(private val context: Context) {

    companion object {
        const val SUPABASE_URL = "https://ojttfxslwwmpzmcwgdhs.supabase.co"
        const val SUPABASE_PUBLISHABLE_KEY = "sb_publishable_FR99op2zK6fGvUySW2UOOg_-AWWrtCF"
        const val REDIRECT_URI = "com.nexohub.bicha://auth/callback"

        private const val PREFS = "bicha_supabase_auth_v2"
        private const val KEY_ACCESS = "access_token"
        private const val KEY_REFRESH = "refresh_token"
        private const val KEY_EXPIRES = "expires_at_ms"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_EMAIL = "email"
        private const val KEY_NAME = "display_name"
        private const val KEY_AVATAR = "avatar_url"
    }

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadSession(): UserSession {
        return UserSession(
            userId = prefs.getString(KEY_USER_ID, "") ?: "",
            email = prefs.getString(KEY_EMAIL, "") ?: "",
            displayName = prefs.getString(KEY_NAME, "") ?: "",
            avatarUrl = prefs.getString(KEY_AVATAR, "") ?: "",
            expiresAtMs = prefs.getLong(KEY_EXPIRES, 0L)
        )
    }

    fun signOut() {
        prefs.edit().clear().apply()
    }

    fun buildGoogleSignInUrl(): String {
        val encodedRedirect = URLEncoder.encode(REDIRECT_URI, "UTF-8")
        return "$SUPABASE_URL/auth/v1/authorize?provider=google&redirect_to=$encodedRedirect"
    }

    fun launchGoogleSignIn(activityContext: Context): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(buildGoogleSignInUrl())).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activityContext.startActivity(intent)
        }.isSuccess
    }

    private fun parseParams(raw: String, out: MutableMap<String, String>) {
        raw.split("&").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                out[k] = v
            }
        }
    }

    private fun readBody(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        return stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
    }

    private fun openRest(
        path: String,
        method: String,
        bearerToken: String,
        prefer: String? = null
    ): HttpURLConnection {
        val url = URL("$SUPABASE_URL$path")
        return (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12000
            readTimeout = 12000
            setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer $bearerToken")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            if (prefer != null) setRequestProperty("Prefer", prefer)
            if (method == "POST" || method == "PATCH") doOutput = true
        }
    }

    private suspend fun getValidToken(): CloudResult<String> = withContext(Dispatchers.IO) {
        val token = prefs.getString(KEY_ACCESS, "").orEmpty()
        val refresh = prefs.getString(KEY_REFRESH, "").orEmpty()
        val expires = prefs.getLong(KEY_EXPIRES, 0L)
        if (token.isNotBlank() && System.currentTimeMillis() < expires - 60_000L) {
            return@withContext CloudResult.Ok(token)
        }
        if (refresh.isBlank()) {
            return@withContext if (token.isNotBlank()) CloudResult.Ok(token)
            else CloudResult.Err("Please sign in with Google")
        }
        var conn: HttpURLConnection? = null
        try {
            val url = URL("$SUPABASE_URL/auth/v1/token?grant_type=refresh_token")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12000
                readTimeout = 12000
                setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                doOutput = true
            }
            val bodyJson = JSONObject().apply { put("refresh_token", refresh) }
            conn.outputStream.use { it.write(bodyJson.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val resp = readBody(conn)
            if (code !in 200..299) {
                return@withContext CloudResult.Err("Session expired. Please sign in again.")
            }
            val json = JSONObject(resp)
            val newAccess = json.optString("access_token")
            val newRefresh = json.optString("refresh_token", refresh)
            val expiresIn = json.optLong("expires_in", 3600L)
            if (newAccess.isBlank()) return@withContext CloudResult.Err("Invalid refresh response")
            prefs.edit()
                .putString(KEY_ACCESS, newAccess)
                .putString(KEY_REFRESH, newRefresh)
                .putLong(KEY_EXPIRES, System.currentTimeMillis() + expiresIn * 1000L)
                .apply()
            CloudResult.Ok(newAccess)
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Network error")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun handleAuthCallback(uri: Uri): CloudResult<UserSession> = withContext(Dispatchers.IO) {
        val params = linkedMapOf<String, String>()
        uri.fragment?.let { parseParams(it, params) }
        uri.query?.let { parseParams(it, params) }

        val err = params["error_description"] ?: params["error"]
        if (!err.isNullOrBlank()) return@withContext CloudResult.Err(err)

        val accessToken = params["access_token"].orEmpty()
        val refreshToken = params["refresh_token"].orEmpty()
        val expiresIn = params["expires_in"]?.toLongOrNull() ?: 3600L
        if (accessToken.isBlank()) {
            return@withContext CloudResult.Err("Missing access token in Google callback")
        }

        val userRes = fetchAuthUser(accessToken)
        if (userRes is CloudResult.Err) return@withContext userRes
        val session = (userRes as CloudResult.Ok).value.copy(
            expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L
        )
        prefs.edit()
            .putString(KEY_ACCESS, accessToken)
            .putString(KEY_REFRESH, refreshToken)
            .putLong(KEY_EXPIRES, session.expiresAtMs)
            .putString(KEY_USER_ID, session.userId)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_NAME, session.displayName)
            .putString(KEY_AVATAR, session.avatarUrl)
            .apply()

        upsertOwnProfile(accessToken, session)
        CloudResult.Ok(session)
    }

    private suspend fun fetchAuthUser(accessToken: String): CloudResult<UserSession> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = openRest("/auth/v1/user", "GET", accessToken)
            val code = conn.responseCode
            val resp = readBody(conn)
            if (code !in 200..299) return@withContext CloudResult.Err("Auth user HTTP $code")
            val obj = JSONObject(resp)
            val id = obj.optString("id")
            val email = obj.optString("email").lowercase()
            val meta = obj.optJSONObject("user_metadata")
            val name = meta?.optString("full_name")
                ?.takeIf { it.isNotBlank() }
                ?: meta?.optString("name")?.takeIf { it.isNotBlank() }
                ?: email.substringBefore("@")
            val avatar = meta?.optString("avatar_url").orEmpty()
            CloudResult.Ok(UserSession(userId = id, email = email, displayName = name, avatarUrl = avatar))
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Failed to read Google profile")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun updateOwnDisplayName(newName: String): CloudResult<UserSession> = withContext(Dispatchers.IO) {
        val clean = newName.trim().ifBlank { return@withContext CloudResult.Err("Name cannot be empty") }
        val tokenRes = getValidToken()
        if (tokenRes is CloudResult.Err) return@withContext tokenRes
        val updated = loadSession().copy(displayName = clean)
        prefs.edit().putString(KEY_NAME, clean).apply()
        upsertOwnProfile((tokenRes as CloudResult.Ok).value, updated)
        CloudResult.Ok(updated)
    }

    private fun upsertOwnProfile(accessToken: String, session: UserSession) {
        var conn: HttpURLConnection? = null
        try {
            conn = openRest("/rest/v1/bicha_profiles?on_conflict=id", "POST", accessToken, prefer = "resolution=merge-duplicates")
            val payload = JSONObject().apply {
                put("id", session.userId)
                put("email", session.email.lowercase())
                put("display_name", session.displayName)
                put("avatar_url", session.avatarUrl)
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            conn.responseCode
        } catch (_: Exception) {
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun findFriendByEmail(email: String): CloudResult<FriendProfile> = withContext(Dispatchers.IO) {
        val clean = email.trim().lowercase()
        if (clean.isBlank() || !clean.contains("@")) {
            return@withContext CloudResult.Err("Enter a valid email address")
        }
        val tokenRes = getValidToken()
        if (tokenRes is CloudResult.Err) return@withContext tokenRes
        val token = (tokenRes as CloudResult.Ok).value
        var conn: HttpURLConnection? = null
        try {
            val enc = URLEncoder.encode(clean, "UTF-8")
            conn = openRest("/rest/v1/bicha_profiles?email=eq.$enc&select=id,email,display_name,avatar_url&limit=1", "GET", token)
            val code = conn.responseCode
            val body = readBody(conn)
            if (code !in 200..299) return@withContext CloudResult.Err("HTTP $code: ${body.take(120)}")
            val arr = JSONArray(body)
            if (arr.length() == 0) return@withContext CloudResult.Err("User not found. Make sure they signed in with Google first.")
            val obj = arr.getJSONObject(0)
            CloudResult.Ok(
                FriendProfile(
                    id = obj.optString("id"),
                    email = obj.optString("email"),
                    displayName = obj.optString("display_name", clean.substringBefore("@")),
                    avatarUrl = obj.optString("avatar_url", "")
                )
            )
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Search failed")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun startOrGetConversation(friend: FriendProfile): CloudResult<DirectConversation> = withContext(Dispatchers.IO) {
        val me = loadSession()
        if (!me.isSignedIn) return@withContext CloudResult.Err("Please sign in with Google")
        if (friend.id == me.userId) return@withContext CloudResult.Err("Cannot chat with yourself")
        val tokenRes = getValidToken()
        if (tokenRes is CloudResult.Err) return@withContext tokenRes
        val token = (tokenRes as CloudResult.Ok).value
        val (userA, userB) = ConversationIds.pairFor(me.userId, friend.id)
        val dmId = ConversationIds.dmIdFor(me.userId, friend.id)
        var conn: HttpURLConnection? = null
        try {
            conn = openRest("/rest/v1/bicha_conversations?on_conflict=id", "POST", token, prefer = "resolution=merge-duplicates,return=representation")
            val payload = JSONObject().apply {
                put("id", dmId)
                put("user_a", userA)
                put("user_b", userB)
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = readBody(conn)
            if (code !in 200..299) return@withContext CloudResult.Err("HTTP $code: ${body.take(140)}")
            CloudResult.Ok(
                DirectConversation(
                    id = dmId,
                    peerId = friend.id,
                    peerName = friend.displayName,
                    peerEmail = friend.email
                )
            )
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Failed to start conversation")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun fetchConversations(): CloudResult<List<DirectConversation>> = withContext(Dispatchers.IO) {
        val me = loadSession()
        if (!me.isSignedIn) return@withContext CloudResult.Ok(emptyList())
        val tokenRes = getValidToken()
        if (tokenRes is CloudResult.Err) return@withContext tokenRes
        val token = (tokenRes as CloudResult.Ok).value
        var conn: HttpURLConnection? = null
        try {
            val path = "/rest/v1/bicha_conversations?or=(user_a.eq.${me.userId},user_b.eq.${me.userId})&select=id,user_a,user_b,last_message,last_message_at&order=last_message_at.desc"
            conn = openRest(path, "GET", token)
            val code = conn.responseCode
            val body = readBody(conn)
            if (code !in 200..299) return@withContext CloudResult.Err("HTTP $code: ${body.take(140)}")
            val arr = JSONArray(body)
            val peerIds = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val ua = o.optString("user_a")
                val ub = o.optString("user_b")
                peerIds.add(if (ua == me.userId) ub else ua)
            }
            val profilesMap = fetchProfilesByIds(token, peerIds)
            val result = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val ua = o.optString("user_a")
                    val ub = o.optString("user_b")
                    val peerId = if (ua == me.userId) ub else ua
                    val p = profilesMap[peerId]
                    add(
                        DirectConversation(
                            id = o.optString("id"),
                            peerId = peerId,
                            peerName = p?.displayName ?: "BICHA User",
                            peerEmail = p?.email ?: "",
                            lastMessage = o.optString("last_message", ""),
                            lastMessageAt = o.optString("last_message_at", "")
                        )
                    )
                }
            }
            CloudResult.Ok(result)
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Failed to load chats")
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchProfilesByIds(token: String, ids: Set<String>): Map<String, FriendProfile> {
        if (ids.isEmpty()) return emptyMap()
        var conn: HttpURLConnection? = null
        return try {
            val joined = ids.joinToString(",")
            conn = openRest("/rest/v1/bicha_profiles?id=in.($joined)&select=id,email,display_name,avatar_url", "GET", token)
            if (conn.responseCode !in 200..299) return emptyMap()
            val arr = JSONArray(readBody(conn))
            val map = mutableMapOf<String, FriendProfile>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id")
                map[id] = FriendProfile(
                    id = id,
                    email = o.optString("email"),
                    displayName = o.optString("display_name", "User"),
                    avatarUrl = o.optString("avatar_url", "")
                )
            }
            map
        } catch (_: Exception) {
            emptyMap()
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun fetchMessages(conversationId: String): CloudResult<List<DirectMessage>> = withContext(Dispatchers.IO) {
        val tokenRes = getValidToken()
        if (tokenRes is CloudResult.Err) return@withContext tokenRes
        val token = (tokenRes as CloudResult.Ok).value
        var conn: HttpURLConnection? = null
        try {
            val enc = URLEncoder.encode(conversationId, "UTF-8")
            conn = openRest("/rest/v1/bicha_dm_messages?conversation_id=eq.$enc&select=*&order=created_at.asc&limit=300", "GET", token)
            val code = conn.responseCode
            val body = readBody(conn)
            if (code !in 200..299) return@withContext CloudResult.Err("HTTP $code")
            val arr = JSONArray(body)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        DirectMessage(
                            id = o.optString("id"),
                            conversationId = o.optString("conversation_id"),
                            senderId = o.optString("sender_id"),
                            senderName = o.optString("sender_name"),
                            content = o.optString("content"),
                            createdAt = o.optString("created_at"),
                            likes = o.optInt("likes", 0)
                        )
                    )
                }
            }
            CloudResult.Ok(list)
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Failed to load messages")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun sendMessage(message: DirectMessage): CloudResult<DirectMessage> = withContext(Dispatchers.IO) {
        val tokenRes = getValidToken()
        if (tokenRes is CloudResult.Err) return@withContext tokenRes
        val token = (tokenRes as CloudResult.Ok).value
        var conn: HttpURLConnection? = null
        try {
            conn = openRest("/rest/v1/bicha_dm_messages", "POST", token, prefer = "return=representation")
            val payload = JSONObject().apply {
                put("id", message.id)
                put("conversation_id", message.conversationId)
                put("sender_id", message.senderId)
                put("sender_name", message.senderName)
                put("content", message.content)
                put("likes", message.likes)
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = readBody(conn)
            if (code !in 200..299) return@withContext CloudResult.Err("HTTP $code: ${body.take(140)}")
            updateConversationPreview(token, message.conversationId, message.content)
            CloudResult.Ok(message)
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Send failed")
        } finally {
            conn?.disconnect()
        }
    }

    private fun updateConversationPreview(token: String, conversationId: String, lastMessage: String) {
        var conn: HttpURLConnection? = null
        try {
            val enc = URLEncoder.encode(conversationId, "UTF-8")
            conn = openRest("/rest/v1/bicha_conversations?id=eq.$enc", "PATCH", token)
            val payload = JSONObject().apply {
                put("last_message", lastMessage.take(120))
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            conn.responseCode
        } catch (_: Exception) {
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun updateLikes(messageId: String, likes: Int): CloudResult<Unit> = withContext(Dispatchers.IO) {
        val tokenRes = getValidToken()
        if (tokenRes is CloudResult.Err) return@withContext tokenRes
        val token = (tokenRes as CloudResult.Ok).value
        var conn: HttpURLConnection? = null
        try {
            val enc = URLEncoder.encode(messageId, "UTF-8")
            conn = openRest("/rest/v1/bicha_dm_messages?id=eq.$enc", "PATCH", token)
            val payload = JSONObject().apply { put("likes", likes) }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode in 200..299) CloudResult.Ok(Unit) else CloudResult.Err("HTTP ${conn.responseCode}")
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Update failed")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun deleteMessage(messageId: String): CloudResult<Unit> = withContext(Dispatchers.IO) {
        val tokenRes = getValidToken()
        if (tokenRes is CloudResult.Err) return@withContext tokenRes
        val token = (tokenRes as CloudResult.Ok).value
        var conn: HttpURLConnection? = null
        try {
            val enc = URLEncoder.encode(messageId, "UTF-8")
            conn = openRest("/rest/v1/bicha_dm_messages?id=eq.$enc", "DELETE", token)
            if (conn.responseCode in 200..299) CloudResult.Ok(Unit) else CloudResult.Err("HTTP ${conn.responseCode}")
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Delete failed")
        } finally {
            conn?.disconnect()
        }
    }
}
