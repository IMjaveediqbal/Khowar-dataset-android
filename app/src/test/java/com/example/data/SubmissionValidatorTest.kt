package com.example.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubmissionValidatorTest {
    @Test
    fun word_requires_khowar_text() {
        assertFalse(
            SubmissionValidator.validateWord("", "meaning", "", "native speaker").isSuccess
        )
    }

    @Test
    fun raw_word_allows_translation_to_be_added_during_validation() {
        assertTrue(
            SubmissionValidator.validateWord("کھوار", "", "", "native speaker").isSuccess
        )
    }

    @Test
    fun sentence_accepts_urdu_or_english_translation() {
        assertTrue(
            SubmissionValidator.validateSentence("کھوار جملہ", "", "اردو ترجمہ", "fieldwork").isSuccess
        )
    }

    @Test
    fun story_requires_title_and_khowar_text() {
        assertFalse(SubmissionValidator.validateStory("", "کھوار", "", "", "oral history").isSuccess)
        assertFalse(SubmissionValidator.validateStory("Story", " ", "", "", "oral history").isSuccess)
        assertTrue(SubmissionValidator.validateStory("Story", "کھوار متن", "", "", "oral history").isSuccess)
    }

    @Test
    fun knowledge_requires_title_and_khowar_content() {
        assertFalse(SubmissionValidator.validateKnowledge("", "کھوار", "", "", "", "community elder").isSuccess)
        assertFalse(SubmissionValidator.validateKnowledge("Proverb", "", "", "", "", "community elder").isSuccess)
        assertTrue(SubmissionValidator.validateKnowledge("Proverb", "کھوار کہاوت", "", "", "", "community elder").isSuccess)
    }

    @Test
    fun image_requires_khowar_label_and_local_file_reference() {
        assertFalse(SubmissionValidator.validateImage("Object", "", "", "", "", "/tmp/object.jpg", "contributor").isSuccess)
        assertFalse(SubmissionValidator.validateImage("Object", "شِنا", "", "", "", "", "contributor").isSuccess)
        assertTrue(SubmissionValidator.validateImage("Object", "ثقافتی شے", "", "", "", "/tmp/object.jpg", "contributor").isSuccess)
    }

    @Test
    fun story_knowledge_and_image_enforce_text_limits() {
        val tooLong = "x".repeat(100_001)
        assertFalse(SubmissionValidator.validateStory("Story", tooLong, "", "", "source").isSuccess)
        assertFalse(SubmissionValidator.validateKnowledge("Knowledge", tooLong, "", "", "", "source").isSuccess)
        assertFalse(SubmissionValidator.validateImage("Object", tooLong, "", "", "", "/tmp/object.jpg", "source").isSuccess)
    }

    @Test
    fun speech_rejects_invalid_duration() {
        assertFalse(
            SubmissionValidator.validateSpeech("recording.wav", 0.0, "کھوار").isSuccess
        )
        assertFalse(
            SubmissionValidator.validateSpeech("recording.wav", Double.NaN, "کھوار").isSuccess
        )
    }

    @Test
    fun speech_accepts_valid_recording() {
        assertTrue(
            SubmissionValidator.validateSpeech("recording.wav", 12.5, "کھوار جملہ").isSuccess
        )
    }
}
