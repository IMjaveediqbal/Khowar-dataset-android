package com.example.ui.viewmodel

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.data.KhowarNormalizer
import com.example.data.local.AppDatabase
import com.example.data.model.LexiconEntry
import com.example.data.model.PartOfSpeech
import com.example.data.model.RecordStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.UUID

/** Explore's word-type chips narrow the Words tab, and only that tab. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WordTypeFilterTest {
    private lateinit var viewModel: KhowarViewModel
    private lateinit var collector: Job
    @Volatile private var shown: List<LexiconEntry> = emptyList()
    private val token = "wordtype" + UUID.randomUUID().toString().filter { it.isLetter() }.take(8)

    @Before fun setUp() {
        val app: Application = ApplicationProvider.getApplicationContext()
        viewModel = KhowarViewModel(app)
        val db = AppDatabase.getDatabase(app, CoroutineScope(Dispatchers.IO))
        runBlocking {
            listOf("کھوار" to PartOfSpeech.VERB, "لفظ" to PartOfSpeech.NOUN).forEach { (word, pos) ->
                db.lexiconDao().insert(
                    LexiconEntry(
                        khowarWord = word, normalizedKhowarWord = KhowarNormalizer.normalizeKhowarText(word),
                        transliteration = "", englishMeaning = "$token ${pos.name}", urduMeaning = "",
                        partOfSpeech = pos, contributorId = "someone", contributorName = "Someone",
                        status = RecordStatus.APPROVED
                    )
                )
            }
        }
        // Only these two entries contain the token, so seeded words never match.
        viewModel.setSearchQuery(token)
        collector = CoroutineScope(Dispatchers.IO).launch { viewModel.approvedLexicon.collect { shown = it } }
    }

    @After fun tearDown() { collector.cancel() }

    private fun awaitTypes(expected: Set<PartOfSpeech>) {
        val deadline = System.currentTimeMillis() + 5_000
        while (shown.map { it.partOfSpeech }.toSet() != expected && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        assertEquals(expected, shown.map { it.partOfSpeech }.toSet())
    }

    @Test
    fun wordsTabShowsOnlyTheChosenWordType() {
        viewModel.setExploreTab(ExploreTab.WORDS)
        awaitTypes(setOf(PartOfSpeech.VERB, PartOfSpeech.NOUN))
        viewModel.setPosFilter(PartOfSpeech.VERB)
        awaitTypes(setOf(PartOfSpeech.VERB))
        viewModel.setPosFilter(null)
        awaitTypes(setOf(PartOfSpeech.VERB, PartOfSpeech.NOUN))
    }

    @Test
    fun otherTabsIgnoreTheWordTypeFilter() {
        viewModel.setExploreTab(ExploreTab.WORDS)
        viewModel.setPosFilter(PartOfSpeech.VERB)
        awaitTypes(setOf(PartOfSpeech.VERB))
        viewModel.setExploreTab(ExploreTab.ALL)
        awaitTypes(setOf(PartOfSpeech.VERB, PartOfSpeech.NOUN))
    }
}
