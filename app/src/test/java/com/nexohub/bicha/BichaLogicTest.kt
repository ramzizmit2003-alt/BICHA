package com.nexohub.bicha

import com.nexohub.bicha.data.AppLanguage
import com.nexohub.bicha.data.SupabaseConfig
import com.nexohub.bicha.ui.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BichaLogicTest {
    @Test
    fun supabaseConfigValidationWorks() {
        val empty = SupabaseConfig()
        assertFalse(empty.isConfigured)

        val valid = SupabaseConfig(url = "https://demo.supabase.co/", anonKey = "pk_123", enabled = true)
        assertTrue(valid.isConfigured)
        assertEquals("https://demo.supabase.co", valid.cleanUrl)
    }

    @Test
    fun bilingualStringsReturnExpectedBrandName() {
        assertEquals("BICHA", stringsFor(AppLanguage.AR).tabChat)
        assertEquals("BICHA", stringsFor(AppLanguage.EN).tabChat)
        assertEquals("Settings", stringsFor(AppLanguage.EN).tabSettings)
    }
}
