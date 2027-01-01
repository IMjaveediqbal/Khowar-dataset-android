package com.example.ui.viewmodel

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.data.KhowarNormalizer
import com.example.data.local.AppDatabase
import com.example.data.model.SentenceEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.UUID

/** The sentence form warns about existing sentences the same way the word form does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SentenceDuplicateCheckTest {
    private lateinit var app: Application
    private lateinit var viewModel: KhowarViewModel
    private val stored = "کھوار جملہ " + UUID.randomUUID().toString().take(8)

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        viewModel = KhowarViewModel(app)
        val db = AppDatabase.getDatabase(app, CoroutineScope(Dispatchers.IO))
        runBlocking {
            db.sentenceDao().insert(
                SentenceEntry(
                    khowarText = stored, normalizedText = KhowarNormalizer.normalizeKhowarText(stored),
                    transliteration = "", englishTranslation = "Existing translation", urduTranslation = "",
                    contributorId = "someone-else", contributorName = "Someone"
                )
            )
        }
    }

    private fun awaitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    @Test
    fun matchesTheSameSentenceTypedWithExtraSpacesAndArabicLetterVariants() {
        // Extra whitespace and the Arabic kaf (U+0643) normalize to the stored text.
        val typed = "  " + stored.replace("ک", "\u0643").replace(" ", "   ") + " "
        viewModel.checkSentenceDuplicate(typed)
        awaitUntil { viewModel.detectedSentenceDuplicates.value.isNotEmpty() }
        val warning = viewModel.detectedSentenceDuplicates.value.single()
        assertTrue(warning, warning.startsWith(stored))
        assertTrue(warning, warning.endsWith("Existing translation"))
    }

    @Test
    fun clearsTheWarningWhenTheTextNoLongerMatches() {
        viewModel.checkSentenceDuplicate(stored)
        awaitUntil { viewModel.detectedSentenceDuplicates.value.isNotEmpty() }
        viewModel.checkSentenceDuplicate(stored + " مزید")
        awaitUntil { viewModel.detectedSentenceDuplicates.value.isEmpty() }
        assertEquals(emptyList<String>(), viewModel.detectedSentenceDuplicates.value)
    }

    @Test
    fun ignoresTextTooShortToBeASentence() {
        viewModel.checkSentenceDuplicate("کھ")
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(emptyList<String>(), viewModel.detectedSentenceDuplicates.value)
    }
}
