package com.example.ui.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LocalizationTest {
    // Translations supplied by the project owner; spellings must stay exactly as given.
    private val ownerKhowar = mapOf(
        "form_word_title" to "لفظ شامیل کو",
        "form_sentence_title" to "جملہ شامیل کو",
        "form_voice_title" to "لو دراوے",
        "form_save_draft" to "بھچیرو مھفظ کو",
        "form_submit_contribution" to "کھوارا کیاغ دی شامیل کو",
        "form_recording_active" to "رکارڈ چالو شھیر",
        "form_recording_complete" to "رکارڈ پورا ہوءی"
    )

    @Test
    fun ownerProvidedKhowarStringsAreServedForKhowar() {
        ownerKhowar.forEach { (key, khowar) ->
            assertEquals(key, khowar, Strings.get(key, AppLanguage.KHOWAR))
        }
    }

    @Test
    fun urduDoesNotServeTheKhowarStrings() {
        ownerKhowar.forEach { (key, khowar) ->
            assertNotEquals(key, khowar, Strings.get(key, AppLanguage.URDU))
        }
    }

    @Test
    fun syncCenterStringsAreAvailableAndKhowarUsesEnglishFallback() {
        val keys = listOf("sync_center_title", "sync_network_offline", "sync_retry_failed", "sync_state_synced", "sync_collection_voice", "sync_count_local_drafts", "sync_drafts_note")
        keys.forEach { key ->
            assertNotEquals(key, Strings.get(key, AppLanguage.ENGLISH))
            assertNotEquals(key, Strings.get(key, AppLanguage.URDU))
            assertEquals(Strings.get(key, AppLanguage.ENGLISH), Strings.get(key, AppLanguage.KHOWAR))
            assertNotEquals(Strings.get(key, AppLanguage.ENGLISH), Strings.get(key, AppLanguage.URDU))
        }
    }

    @Test
    fun everyOutboxStateHasATranslatedLabel() {
        // States written to cloud_outbox; without a label the raw state name was shown.
        listOf("pending", "queued", "uploading", "failed", "synced", "withdrawn").forEach { state ->
            val key = "sync_state_$state"
            assertNotEquals(key, Strings.get(key, AppLanguage.ENGLISH))
            assertNotEquals(Strings.get(key, AppLanguage.ENGLISH), Strings.get(key, AppLanguage.URDU))
        }
    }

    @Test
    fun appChromeTextIsTranslated() {
        listOf("nav_community", "community_password_first", "header_change_language", "header_dark_theme",
            "header_light_theme", "header_open_menu", "header_language", "home_add_record",
            "explore_ai_assisted", "explore_parallel_sentence").forEach { key ->
            assertNotEquals(key, Strings.get(key, AppLanguage.ENGLISH))
            assertNotEquals(key, Strings.get(key, AppLanguage.URDU))
            assertNotEquals(Strings.get(key, AppLanguage.ENGLISH), Strings.get(key, AppLanguage.URDU))
            assertEquals(Strings.get(key, AppLanguage.ENGLISH), Strings.get(key, AppLanguage.KHOWAR))
        }
    }

    @Test
    fun missingKeysFallBackToEnglishThenKey() {
        assertEquals("Add a word", Strings.get("home_add_word", AppLanguage.ENGLISH))
        assertEquals("no_such_key", Strings.get("no_such_key", AppLanguage.KHOWAR))
    }
}
