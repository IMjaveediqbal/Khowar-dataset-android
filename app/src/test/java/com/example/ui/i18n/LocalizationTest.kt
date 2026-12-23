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
    fun missingKeysFallBackToEnglishThenKey() {
        assertEquals("Add a word", Strings.get("home_add_word", AppLanguage.ENGLISH))
        assertEquals("no_such_key", Strings.get("no_such_key", AppLanguage.KHOWAR))
    }
}
