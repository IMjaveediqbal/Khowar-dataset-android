package com.example.ui.i18n

import com.example.data.model.KnowledgeType
import com.example.data.model.PartOfSpeech
import com.example.data.model.RecordStatus
import com.example.data.model.StoryCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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
        listOf("pending", "queued", "uploading", "failed", "synced", "withdrawn", "needs_user_action").forEach { state ->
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
    fun validationScreenTextIsTranslated() {
        listOf("validate_subtitle", "validate_pending_count", "validate_empty_subtitle", "validate_audio_clip",
            "validate_submitted_by", "validate_review", "validate_dialog_title", "validate_confidence",
            "validate_notes_label", "validate_notes_hint", "validate_own_submission", "validate_approve", "common_close",
            "form_voice_subtitle", "sync_needs_action_note", "sync_retry_after_fix").forEach { key ->
            assertNotEquals(key, Strings.get(key, AppLanguage.ENGLISH))
            assertNotEquals(Strings.get(key, AppLanguage.ENGLISH), Strings.get(key, AppLanguage.URDU))
            assertEquals(Strings.get(key, AppLanguage.ENGLISH), Strings.get(key, AppLanguage.KHOWAR))
        }
        // Placeholders must survive translation, or the count/name would silently disappear.
        mapOf("validate_pending_count" to "{count}", "validate_audio_clip" to "{seconds}", "validate_submitted_by" to "{name}").forEach { (key, placeholder) ->
            AppLanguage.values().forEach { lang -> assertTrue("$key/$lang", Strings.get(key, lang).contains(placeholder)) }
        }
    }

    @Test
    fun contributionMetadataFieldsAreTranslated() {
        val keys = listOf("form_story_category", "form_knowledge_type", "form_author_storyteller_optional",
            "form_source_required", "hint_story_source", "hint_knowledge_source", "form_description_optional",
            "form_english_explanation_optional", "form_urdu_meaning_optional", "form_photographer_required",
            "hint_photographer") +
            StoryCategory.values().map { "story_category_${it.name.lowercase()}" } +
            KnowledgeType.values().map { "knowledge_type_${it.name.lowercase()}" }
        keys.forEach { key ->
            assertNotEquals(key, Strings.get(key, AppLanguage.ENGLISH))
            assertNotEquals(Strings.get(key, AppLanguage.ENGLISH), Strings.get(key, AppLanguage.URDU))
            // No owner-supplied Khowar yet: Khowar shows the English text rather than an invented translation.
            assertEquals(Strings.get(key, AppLanguage.ENGLISH), Strings.get(key, AppLanguage.KHOWAR))
        }
    }

    @Test
    fun everyWordTypeAndStatusHasALabel() {
        val keys = PartOfSpeech.values().map { "pos_${it.name.lowercase()}" } + "explore_all_word_types"
        keys.forEach { key ->
            assertNotEquals(key, Strings.get(key, AppLanguage.ENGLISH))
            assertNotEquals(Strings.get(key, AppLanguage.ENGLISH), Strings.get(key, AppLanguage.URDU))
            assertEquals(Strings.get(key, AppLanguage.ENGLISH), Strings.get(key, AppLanguage.KHOWAR))
        }
        // The record detail dialog shows statuses through these keys.
        RecordStatus.values().forEach { status ->
            val key = "status_${status.name.lowercase()}"
            assertNotEquals(key, Strings.get(key, AppLanguage.ENGLISH))
        }
    }

    @Test
    fun missingKeysFallBackToEnglishThenKey() {
        assertEquals("Add a word", Strings.get("home_add_word", AppLanguage.ENGLISH))
        assertEquals("no_such_key", Strings.get("no_such_key", AppLanguage.KHOWAR))
    }
}
