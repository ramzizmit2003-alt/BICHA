package com.nexohub.bicha.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.max

const val REPLY_PREFIX = "[[R:"
const val REPLY_SEP = "]]\n"

const val IMG_PREFIX = "[[IMG:"
const val IMG_SUFFIX = "]]"

const val STK_PREFIX = "[[STK:"
const val SECRET_PREFIX = "[[SECRET:"
const val CARD_PREFIX = "[[CARD:"
const val POLL_PREFIX = "[[POLL:"

sealed class MessageBody {
    data class Text(val text: String) : MessageBody()
    data class Image(val base64: String) : MessageBody()
    data class Sticker(val emoji: String, val label: String) : MessageBody()
    data class Secret(val text: String) : MessageBody()
    data class LoveCard(val text: String) : MessageBody()
    data class Poll(val question: String, val options: List<String>) : MessageBody()
}

data class ParsedMessage(
    val replyPreview: String?,
    val body: String,
    val formatted: MessageBody
)

fun encodeReplyContent(replyPreview: String?, body: String): String {
    if (replyPreview.isNullOrBlank()) return body
    val cleanQuote = replyPreview.replace("\n", " ").replace("]]", "").take(60)
    return "$REPLY_PREFIX$cleanQuote$REPLY_SEP$body"
}

fun encodeImageMessage(base64: String): String = "$IMG_PREFIX$base64$IMG_SUFFIX"

fun encodeStickerMessage(emoji: String, label: String): String {
    val cleanLabel = label.replace("|", " ").replace("]]", "").trim()
    return "$STK_PREFIX$emoji|$cleanLabel$IMG_SUFFIX"
}

fun encodeSecretMessage(text: String): String {
    val clean = text.replace("]]", "").trim()
    return "$SECRET_PREFIX$clean$IMG_SUFFIX"
}

fun encodeCardMessage(text: String): String {
    val clean = text.replace("]]", "").trim()
    return "$CARD_PREFIX$clean$IMG_SUFFIX"
}

fun encodePollMessage(question: String, options: List<String>): String {
    val cleanQ = question.replace("|", " ").replace("]]", "").trim()
    val cleanOpts = options.map { it.replace("|", " ").replace("]]", "").trim() }.filter { it.isNotEmpty() }.take(3)
    return "$POLL_PREFIX$cleanQ|${cleanOpts.joinToString("|")}$IMG_SUFFIX"
}

private fun unwrapTag(raw: String, prefix: String): String? {
    if (raw.startsWith(prefix) && raw.endsWith(IMG_SUFFIX) && raw.length > prefix.length + IMG_SUFFIX.length) {
        return raw.substring(prefix.length, raw.length - IMG_SUFFIX.length)
    }
    return null
}

fun parseMessageContent(raw: String): ParsedMessage {
    var reply: String? = null
    var body = raw
    if (raw.startsWith(REPLY_PREFIX)) {
        val endIdx = raw.indexOf(REPLY_SEP)
        if (endIdx > REPLY_PREFIX.length) {
            reply = raw.substring(REPLY_PREFIX.length, endIdx)
            body = raw.substring(endIdx + REPLY_SEP.length)
        }
    }

    val formatted = when {
        unwrapTag(body, IMG_PREFIX) != null -> MessageBody.Image(unwrapTag(body, IMG_PREFIX)!!)
        unwrapTag(body, STK_PREFIX) != null -> {
            val inner = unwrapTag(body, STK_PREFIX)!!
            val parts = inner.split("|", limit = 2)
            MessageBody.Sticker(parts.getOrNull(0).orEmpty(), parts.getOrNull(1).orEmpty())
        }
        unwrapTag(body, SECRET_PREFIX) != null -> MessageBody.Secret(unwrapTag(body, SECRET_PREFIX)!!)
        unwrapTag(body, CARD_PREFIX) != null -> MessageBody.LoveCard(unwrapTag(body, CARD_PREFIX)!!)
        unwrapTag(body, POLL_PREFIX) != null -> {
            val inner = unwrapTag(body, POLL_PREFIX)!!
            val parts = inner.split("|").filter { it.isNotBlank() }
            if (parts.size >= 2) MessageBody.Poll(parts.first(), parts.drop(1))
            else MessageBody.Text(body)
        }
        else -> MessageBody.Text(body)
    }

    return ParsedMessage(replyPreview = reply, body = body, formatted = formatted)
}

fun previewText(raw: String, tr: BichaStrings? = null): String {
    val parsed = parseMessageContent(raw)
    return when (val f = parsed.formatted) {
        is MessageBody.Image -> "📷 ${tr?.previewPhoto ?: "Photo"}"
        is MessageBody.Sticker -> "${f.emoji} ${f.label}".trim()
        is MessageBody.Secret -> "🔒 ${tr?.previewSecret ?: "Secret"}"
        is MessageBody.LoveCard -> "💌 ${f.text.ifBlank { tr?.previewCard ?: "Love card" }}"
        is MessageBody.Poll -> "📊 ${f.question.ifBlank { tr?.previewPoll ?: "Poll" }}"
        is MessageBody.Text -> f.text.replace("\n", " ")
    }
}

fun decodeBase64Bitmap(base64: String): Bitmap? = runCatching {
    val bytes = Base64.decode(base64, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()

fun compressImageUriToBase64(context: Context, uri: Uri): String? {
    return runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val maxDim = 560
        var sample = 1
        while (max(boundsOpts.outWidth, boundsOpts.outHeight) / sample > maxDim * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val original = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val scaled = if (max(original.width, original.height) > maxDim) {
            val ratio = maxDim.toFloat() / max(original.width, original.height).toFloat()
            Bitmap.createScaledBitmap(
                original,
                (original.width * ratio).toInt().coerceAtLeast(1),
                (original.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            original
        }

        var quality = 72
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 10
        } while (bytes.size > 46_000 && quality >= 28)

        if (bytes.size > 65_000) null
        else Base64.encodeToString(bytes, Base64.NO_WRAP)
    }.getOrNull()
}
