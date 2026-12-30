package com.nexohub.bicha.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class SupabaseChatClient {

    companion object {
        const val DEFAULT_SUPABASE_URL = "https://ojttfxslwwmpzmcwgdhs.supabase.co"
        const val DEFAULT_SUPABASE_PUBLISHABLE_KEY = "sb_publishable_FR99op2zK6fGvUySW2UOOg_-AWWrtCF"
    }

    private fun openConnection(
        config: SupabaseConfig,
        path: String,
        method: String,
        prefer: String? = null
    ): HttpURLConnection {
        val url = URL("${config.cleanUrl}$path")
        return (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12000
            readTimeout = 12000
            setRequestProperty("apikey", config.anonKey.trim())
            setRequestProperty("Authorization", "Bearer ${config.anonKey.trim()}")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            if (prefer != null) {
                setRequestProperty("Prefer", prefer)
            }
            if (method == "POST" || method == "PATCH") {
                doOutput = true
            }
        }
    }

    private fun readBody(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        return stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
    }

    suspend fun testConnection(config: SupabaseConfig): CloudResult<String> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext CloudResult.Err("Missing Supabase URL or Key")
        }
        var conn: HttpURLConnection? = null
        try {
            conn = openConnection(config, "/rest/v1/bicha_rooms?select=id&limit=1", "GET")
            val code = conn.responseCode
            val body = readBody(conn)
            if (code in 200..299) {
                CloudResult.Ok("Connected")
            } else {
                CloudResult.Err("HTTP $code: ${body.take(180)}")
            }
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Network error")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun fetchRooms(config: SupabaseConfig): CloudResult<List<ChatRoom>> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext CloudResult.Err("Supabase not configured")
        var conn: HttpURLConnection? = null
        try {
            conn = openConnection(config, "/rest/v1/bicha_rooms?select=*&order=created_at.desc", "GET")
            val code = conn.responseCode
            val body = readBody(conn)
            if (code !in 200..299) {
                return@withContext CloudResult.Err("HTTP $code: ${body.take(160)}")
            }
            val arr = JSONArray(body)
            val rooms = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ChatRoom(
                            id = obj.optString("id"),
                            name = obj.optString("name", "Room"),
                            createdAt = obj.optString("created_at", "")
                        )
                    )
                }
            }
            CloudResult.Ok(rooms)
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Failed to load rooms")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun createRoom(config: SupabaseConfig, room: ChatRoom): CloudResult<ChatRoom> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext CloudResult.Err("Supabase not configured")
        var conn: HttpURLConnection? = null
        try {
            conn = openConnection(config, "/rest/v1/bicha_rooms", "POST", prefer = "return=representation")
            val payload = JSONObject().apply {
                put("id", room.id)
                put("name", room.name)
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = readBody(conn)
            if (code !in 200..299) {
                return@withContext CloudResult.Err("HTTP $code: ${body.take(160)}")
            }
            CloudResult.Ok(room)
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Failed to create room")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun deleteRoom(config: SupabaseConfig, roomId: String): CloudResult<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext CloudResult.Err("Supabase not configured")
        var conn: HttpURLConnection? = null
        try {
            val encoded = URLEncoder.encode(roomId, "UTF-8")
            conn = openConnection(config, "/rest/v1/bicha_rooms?id=eq.$encoded", "DELETE")
            val code = conn.responseCode
            if (code in 200..299) CloudResult.Ok(Unit)
            else CloudResult.Err("HTTP $code: ${readBody(conn).take(160)}")
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Failed to delete room")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun fetchMessages(config: SupabaseConfig, roomId: String): CloudResult<List<ChatMessage>> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext CloudResult.Err("Supabase not configured")
        var conn: HttpURLConnection? = null
        try {
            val encoded = URLEncoder.encode(roomId, "UTF-8")
            conn = openConnection(
                config,
                "/rest/v1/bicha_messages?room_id=eq.$encoded&select=*&order=created_at.asc&limit=200",
                "GET"
            )
            val code = conn.responseCode
            val body = readBody(conn)
            if (code !in 200..299) {
                return@withContext CloudResult.Err("HTTP $code: ${body.take(160)}")
            }
            val arr = JSONArray(body)
            val msgs = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ChatMessage(
                            id = obj.optString("id"),
                            roomId = obj.optString("room_id"),
                            senderName = obj.optString("sender_name", "User"),
                            senderId = obj.optString("sender_id", ""),
                            content = obj.optString("content", ""),
                            createdAt = obj.optString("created_at", ""),
                            likes = obj.optInt("likes", 0)
                        )
                    )
                }
            }
            CloudResult.Ok(msgs)
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Failed to load messages")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun sendMessage(config: SupabaseConfig, message: ChatMessage): CloudResult<ChatMessage> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext CloudResult.Err("Supabase not configured")
        var conn: HttpURLConnection? = null
        try {
            conn = openConnection(config, "/rest/v1/bicha_messages", "POST", prefer = "return=representation")
            val payload = JSONObject().apply {
                put("id", message.id)
                put("room_id", message.roomId)
                put("sender_name", message.senderName)
                put("sender_id", message.senderId)
                put("content", message.content)
                put("likes", message.likes)
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = readBody(conn)
            if (code !in 200..299) {
                return@withContext CloudResult.Err("HTTP $code: ${body.take(160)}")
            }
            CloudResult.Ok(message)
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Failed to send message")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun updateLikes(config: SupabaseConfig, messageId: String, likes: Int): CloudResult<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext CloudResult.Err("Supabase not configured")
        var conn: HttpURLConnection? = null
        try {
            val encoded = URLEncoder.encode(messageId, "UTF-8")
            conn = openConnection(config, "/rest/v1/bicha_messages?id=eq.$encoded", "PATCH")
            val payload = JSONObject().apply { put("likes", likes) }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code in 200..299) CloudResult.Ok(Unit)
            else CloudResult.Err("HTTP $code")
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Failed to update likes")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun deleteMessage(config: SupabaseConfig, messageId: String): CloudResult<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext CloudResult.Err("Supabase not configured")
        var conn: HttpURLConnection? = null
        try {
            val encoded = URLEncoder.encode(messageId, "UTF-8")
            conn = openConnection(config, "/rest/v1/bicha_messages?id=eq.$encoded", "DELETE")
            val code = conn.responseCode
            if (code in 200..299) CloudResult.Ok(Unit)
            else CloudResult.Err("HTTP $code")
        } catch (e: Exception) {
            CloudResult.Err(e.message ?: "Failed to delete message")
        } finally {
            conn?.disconnect()
        }
    }
}
