package com.nexohub.bicha

import com.nexohub.bicha.data.AppLanguage
import com.nexohub.bicha.data.ConversationIds
import com.nexohub.bicha.ui.MessageBody
import com.nexohub.bicha.ui.encodeCardMessage
import com.nexohub.bicha.ui.encodeImageMessage
import com.nexohub.bicha.ui.encodePollMessage
import com.nexohub.bicha.ui.encodeReplyContent
import com.nexohub.bicha.ui.encodeSecretMessage
import com.nexohub.bicha.ui.encodeStickerMessage
import com.nexohub.bicha.ui.parseMessageContent
import com.nexohub.bicha.ui.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BichaLogicTest {
    @Test
    fun dmConversationIdIsDeterministicForBothUsers() {
        val id1 = ConversationIds.dmIdFor("user_a", "user_b")
        val id2 = ConversationIds.dmIdFor("user_b", "user_a")
        assertEquals(id1, id2)
        assertEquals("dm_user_a_user_b", id1)
    }

    @Test
    fun bilingualStringsWork() {
        assertEquals("Settings", stringsFor(AppLanguage.EN).tabSettings)
        assertEquals("الإعدادات", stringsFor(AppLanguage.AR).tabSettings)
        assertEquals("Reply", stringsFor(AppLanguage.EN).reply)
        assertEquals("رد", stringsFor(AppLanguage.AR).reply)
    }

    @Test
    fun richMessageFormatsRoundTripCleanly() {
        val imgParsed = parseMessageContent(encodeImageMessage("abc123"))
        assertTrue(imgParsed.formatted is MessageBody.Image)

        val stkParsed = parseMessageContent(encodeStickerMessage("🐱💜", "Meow"))
        assertEquals(MessageBody.Sticker("🐱💜", "Meow"), stkParsed.formatted)

        val secParsed = parseMessageContent(encodeSecretMessage("Surprise"))
        assertEquals(MessageBody.Secret("Surprise"), secParsed.formatted)

        val cardParsed = parseMessageContent(encodeCardMessage("Love you"))
        assertEquals(MessageBody.LoveCard("Love you"), cardParsed.formatted)

        val pollParsed = parseMessageContent(encodeReplyContent("Hey", encodePollMessage("Dinner?", listOf("Pizza", "Pasta"))))
        assertEquals("Hey", pollParsed.replyPreview)
        assertEquals(MessageBody.Poll("Dinner?", listOf("Pizza", "Pasta")), pollParsed.formatted)
    }
}
