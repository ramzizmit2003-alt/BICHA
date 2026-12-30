package com.nexohub.bicha

import com.nexohub.bicha.data.AppLanguage
import com.nexohub.bicha.data.ConversationIds
import com.nexohub.bicha.ui.stringsFor
import org.junit.Assert.assertEquals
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
}
