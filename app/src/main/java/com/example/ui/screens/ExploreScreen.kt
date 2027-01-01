package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.KhowarNormalizer
import com.example.data.model.*
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusBadge
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.Strings
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.ExploreTab
import com.example.ui.viewmodel.KhowarViewModel

@Composable
fun ExploreScreen(
    viewModel: KhowarViewModel,
    modifier: Modifier = Modifier
) {
    val lang by viewModel.currentLanguage.collectAsState()
    val currentTab by viewModel.exploreTab.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedDialect by viewModel.selectedDialectFilter.collectAsState()
    val selectedPartOfSpeech by viewModel.selectedPosFilter.collectAsState()
    val dialects by viewModel.allDialects.collectAsState()

    val words by viewModel.approvedLexicon.collectAsState()
    val sentences by viewModel.approvedSentences.collectAsState()
    val speech by viewModel.approvedSpeech.collectAsState()
    val stories by viewModel.approvedStories.collectAsState()
    val images by viewModel.approvedImages.collectAsState()
    val knowledge by viewModel.approvedKnowledge.collectAsState()

    var selectedRecordDetails by remember { mutableStateOf<Any?>(null) }
    var reportDialogRecord by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Normalize search query for multilingual matching
    val normQuery = KhowarNormalizer.normalizeKhowarText(searchQuery).lowercase()
    val latinQuery = KhowarNormalizer.normalizeTransliteration(searchQuery)

    // Filtered lists
    val filteredWords = remember(words, searchQuery, selectedDialect) {
        words.filter { w ->
            (selectedDialect == "All" || w.dialectId.equals(selectedDialect, ignoreCase = true)) &&
            (normQuery.isEmpty() ||
             w.normalizedKhowarWord.contains(normQuery) ||
             (latinQuery.isNotEmpty() && w.transliteration.lowercase().contains(latinQuery)) ||
             (latinQuery.isNotEmpty() && w.englishMeaning.lowercase().contains(latinQuery)) ||
             w.urduMeaning.contains(searchQuery))
        }
    }

    val filteredSentences = remember(sentences, searchQuery, selectedDialect) {
        sentences.filter { s ->
            (selectedDialect == "All" || s.dialectId.equals(selectedDialect, ignoreCase = true)) &&
            (normQuery.isEmpty() ||
             s.normalizedText.contains(normQuery) ||
             (latinQuery.isNotEmpty() && s.transliteration.lowercase().contains(latinQuery)) ||
             (latinQuery.isNotEmpty() && s.englishTranslation.lowercase().contains(latinQuery)) ||
             s.urduTranslation.contains(searchQuery))
        }
    }

    val filteredSpeech = remember(speech, searchQuery, selectedDialect) {
        speech.filter { sp ->
            (selectedDialect == "All" || sp.dialectId.equals(selectedDialect, ignoreCase = true)) &&
            (normQuery.isEmpty() ||
             sp.normalizedTranscript.contains(normQuery) ||
             (latinQuery.isNotEmpty() && sp.transliteration.lowercase().contains(latinQuery)) ||
             (latinQuery.isNotEmpty() && sp.englishTranslation.lowercase().contains(latinQuery)))
        }
    }

    val filteredStories = remember(stories, searchQuery, selectedDialect) {
        stories.filter { st ->
            (selectedDialect == "All" || st.dialectId.equals(selectedDialect, ignoreCase = true)) &&
            (normQuery.isEmpty() ||
             (latinQuery.isNotEmpty() && st.title.lowercase().contains(latinQuery)) ||
             st.khowarText.contains(searchQuery) ||
             (latinQuery.isNotEmpty() && st.englishTranslation.lowercase().contains(latinQuery)))
        }
    }

    val filteredKnowledge = remember(knowledge, searchQuery, selectedDialect) {
        knowledge.filter { k ->
            (selectedDialect == "All" || k.dialectId.equals(selectedDialect, ignoreCase = true)) &&
            (normQuery.isEmpty() ||
             (latinQuery.isNotEmpty() && k.title.lowercase().contains(latinQuery)) ||
             k.khowarContent.contains(searchQuery) ||
             (latinQuery.isNotEmpty() && k.englishContent.lowercase().contains(latinQuery)))
        }
    }

    val filteredImages = images.filter { image -> searchQuery.isBlank() || image.khowarLabel.contains(searchQuery) || (latinQuery.isNotEmpty() && image.englishLabel.lowercase().contains(latinQuery)) }
    val totalRecords = filteredWords.size + filteredSentences.size + filteredSpeech.size + filteredStories.size + filteredKnowledge.size + filteredImages.size
    val visibleRecords = when (currentTab) {
        ExploreTab.ALL -> totalRecords
        ExploreTab.WORDS -> filteredWords.size
        ExploreTab.SENTENCES -> filteredSentences.size
        ExploreTab.SPEECH -> filteredSpeech.size
        ExploreTab.STORIES -> filteredStories.size
        ExploreTab.KNOWLEDGE -> filteredKnowledge.size
        ExploreTab.IMAGES -> filteredImages.size
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Premium discovery header
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(
                        Brush.linearGradient(listOf(Navy900, Navy700, TealAccent.copy(alpha = 0.72f))),
                        RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Color.White.copy(alpha = 0.14f), shape = RoundedCornerShape(18.dp)) {
                        Icon(Icons.Outlined.Explore, contentDescription = null, tint = Color.White, modifier = Modifier.padding(10.dp).size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Strings.get("explore_title", lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(Strings.get("explore_subtitle", lang), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.82f))
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = { Text(Strings.get("explore_search_hint", lang)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                Icon(Icons.Default.Clear, contentDescription = Strings.get("common_cancel", lang))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    item {
                        FilterChip(
                            selected = selectedDialect == "All",
                            onClick = { viewModel.setDialectFilter("All") },
                            label = { Text(Strings.get("explore_all_dialects", lang)) }
                        )
                    }
                    items(dialects) { dialect ->
                        FilterChip(
                            selected = selectedDialect == dialect.id,
                            onClick = { viewModel.setDialectFilter(dialect.id) },
                            label = { Text(dialect.id) }
                        )
                    }
                }
            }
            ScrollableTabRow(
                selectedTabIndex = currentTab.ordinal,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                ExploreTab.values().forEach { tab ->
                    val label = when (tab) {
                        ExploreTab.ALL -> Strings.get("explore_tab_all", lang)
                        ExploreTab.WORDS -> Strings.get("explore_tab_words", lang)
                        ExploreTab.SENTENCES -> Strings.get("explore_tab_sentences", lang)
                        ExploreTab.SPEECH -> Strings.get("explore_tab_speech", lang)
                        ExploreTab.STORIES -> Strings.get("explore_tab_stories", lang)
                        ExploreTab.KNOWLEDGE -> Strings.get("explore_tab_knowledge", lang)
                        ExploreTab.IMAGES -> Strings.get("explore_tab_images", lang)
                    }
                    val count = when (tab) {
                        ExploreTab.ALL -> totalRecords
                        ExploreTab.WORDS -> filteredWords.size
                        ExploreTab.SENTENCES -> filteredSentences.size
                        ExploreTab.SPEECH -> filteredSpeech.size
                        ExploreTab.STORIES -> filteredStories.size
                        ExploreTab.KNOWLEDGE -> filteredKnowledge.size
                        ExploreTab.IMAGES -> filteredImages.size
                    }
                    Tab(
                        selected = currentTab == tab,
                        onClick = { viewModel.setExploreTab(tab) },
                        text = {
                            Text("$label ($count)", fontSize = 12.sp, fontWeight = if (currentTab == tab) FontWeight.Bold else FontWeight.Medium)
                        }
                    )
                }
            }
            if (currentTab == ExploreTab.WORDS) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = selectedPartOfSpeech == null,
                            onClick = { viewModel.setPosFilter(null) },
                            label = { Text(Strings.get("explore_all_word_types", lang)) }
                        )
                    }
                    items(PartOfSpeech.values().toList()) { pos ->
                        FilterChip(
                            selected = selectedPartOfSpeech == pos,
                            onClick = { viewModel.setPosFilter(if (selectedPartOfSpeech == pos) null else pos) },
                            label = { Text(Strings.get("pos_${pos.name.lowercase()}", lang)) }
                        )
                    }
                }
            }
        }

        // List Content
        TextButton(onClick = { viewModel.loadMoreRecords() }, modifier = Modifier.padding(horizontal = 16.dp)) { Text(Strings.get("explore_load_more", lang)) }
        if (visibleRecords == 0) {
            EmptyStateView(
                title = Strings.get("empty_no_verified", lang),
                subtitle = Strings.get("explore_empty_subtitle", lang),
                icon = Icons.Outlined.SearchOff,
                actionText = Strings.get("btn_contribute", lang),
                onAction = { viewModel.navigateTo(AppScreen.CONTRIBUTE) }
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Lexicon entries
                if(currentTab == ExploreTab.ALL || currentTab == ExploreTab.IMAGES) {
                    items(filteredImages,key={it.id}) { image -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) { Text(image.title); Text(image.khowarLabel); Text(image.englishLabel); Text(image.culturalContext) } } }
                }
                if (currentTab == ExploreTab.ALL || currentTab == ExploreTab.WORDS) {
                    items(filteredWords) { word ->
                        LexiconItemCard(
                            entry = word,
                            lang = lang,
                            onClick = { selectedRecordDetails = word }
                        )
                    }
                }

                // Sentence entries
                if (currentTab == ExploreTab.ALL || currentTab == ExploreTab.SENTENCES) {
                    items(filteredSentences) { sentence ->
                        SentenceItemCard(
                            entry = sentence,
                            lang = lang,
                            onClick = { selectedRecordDetails = sentence }
                        )
                    }
                }

                // Speech entries
                if (currentTab == ExploreTab.ALL || currentTab == ExploreTab.SPEECH) {
                    items(filteredSpeech) { sp ->
                        SpeechItemCard(
                            entry = sp,
                            viewModel = viewModel,
                            lang = lang,
                            onClick = { selectedRecordDetails = sp }
                        )
                    }
                }

                // Story entries
                if (currentTab == ExploreTab.ALL || currentTab == ExploreTab.STORIES) {
                    items(filteredStories) { story ->
                        StoryItemCard(
                            entry = story,
                            lang = lang,
                            onClick = { selectedRecordDetails = story }
                        )
                    }
                }

                // Knowledge entries
                if (currentTab == ExploreTab.ALL || currentTab == ExploreTab.KNOWLEDGE) {
                    items(filteredKnowledge) { k ->
                        KnowledgeItemCard(
                            entry = k,
                            lang = lang,
                            onClick = { selectedRecordDetails = k }
                        )
                    }
                }
            }
        }
    }

    // Detail Modal Dialog
    selectedRecordDetails?.let { record ->
        RecordDetailDialog(
            record = record,
            lang = lang,
            onDismiss = { selectedRecordDetails = null },
            onReport = { type, id ->
                reportDialogRecord = Pair(type, id)
                selectedRecordDetails = null
            }
        )
    }

    // Moderation Report Dialog
    reportDialogRecord?.let { (type, id) ->
        ReportSubmissionDialog(
            recordType = type,
            recordId = id,
            viewModel = viewModel,
            onDismiss = { reportDialogRecord = null }
        )
    }
}

@Composable
fun LexiconItemCard(entry: LexiconEntry, lang: AppLanguage = AppLanguage.ENGLISH, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.khowarWord,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "/${entry.transliteration}/",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
                StatusBadge(status = entry.status, lang = lang)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "EN: ${entry.englishMeaning}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )

            if (entry.urduMeaning.isNotEmpty()) {
                Text(
                    text = "UR: ${entry.urduMeaning}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = Strings.get("pos_${entry.partOfSpeech.name.lowercase()}", lang),
                        fontSize = 9.sp,
                        color = EmeraldGreen,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "${Strings.get("detail_dialect", lang)}: ${entry.dialectId}",
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                if (entry.isAiAssisted) {
                    Surface(
                        color = AmberAccent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = Strings.get("explore_ai_assisted", lang),
                            fontSize = 9.sp,
                            color = AmberAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SentenceItemCard(entry: SentenceEntry, lang: AppLanguage = AppLanguage.ENGLISH, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(Strings.get("explore_parallel_sentence", lang).uppercase(), fontSize = 9.sp, color = EmeraldGreen, fontWeight = FontWeight.Bold)
                StatusBadge(status = entry.status, lang = lang)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = entry.khowarText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = entry.transliteration,
                fontSize = 12.sp,
                color = TealAccent
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "EN: ${entry.englishTranslation}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (entry.urduTranslation.isNotEmpty()) {
                Text(
                    text = "UR: ${entry.urduTranslation}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SpeechItemCard(entry: SpeechRecording, viewModel: KhowarViewModel, lang: AppLanguage = AppLanguage.ENGLISH, onClick: () -> Unit) {
    val isPlaying by viewModel.audioPlayer.isPlaying.collectAsState()
    var isCurrentPlayingThis by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Mic, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${Strings.get("contribute_voice", lang).uppercase()} • ${entry.speakerPublicId}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = AmberAccent
                    )
                }
                StatusBadge(status = entry.status, lang = lang)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = entry.transcriptKhowar,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "EN: ${entry.englishTranslation}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Audio Player Bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (isCurrentPlayingThis && isPlaying) {
                                viewModel.audioPlayer.pauseAudio()
                            } else {
                                isCurrentPlayingThis = true
                                viewModel.audioPlayer.playAudio(entry.audioFilePath) {
                                    isCurrentPlayingThis = false
                                }
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isCurrentPlayingThis && isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled,
                            contentDescription = Strings.get("explore_play", lang),
                            tint = TealAccent,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = String.format("%.1fs • %s • %s", entry.durationSeconds, entry.format, entry.speakerAgeGroup),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun StoryItemCard(entry: StoryEntry, lang: AppLanguage = AppLanguage.ENGLISH, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = Color(0xFFC77DFF).copy(alpha = 0.2f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = Strings.get("story_category_${entry.category.name.lowercase()}", lang),
                        fontSize = 9.sp,
                        color = Color(0xFFC77DFF),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                StatusBadge(status = entry.status, lang = lang)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = entry.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = entry.khowarText,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}

@Composable
fun KnowledgeItemCard(entry: KnowledgeEntry, lang: AppLanguage = AppLanguage.ENGLISH, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = AmberAccent.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = Strings.get("knowledge_type_${entry.type.name.lowercase()}", lang),
                        fontSize = 9.sp,
                        color = AmberAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                StatusBadge(status = entry.status, lang = lang)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = entry.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = entry.khowarContent,
                fontSize = 14.sp,
                color = TealAccent
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = entry.explanation,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}

@Composable
fun RecordDetailDialog(
    record: Any,
    lang: com.example.ui.i18n.AppLanguage,
    onDismiss: () -> Unit,
    onReport: (String, String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            LazyColumn(modifier = Modifier.padding(20.dp)) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = Strings.get("explore_record_metadata", lang),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, contentDescription = Strings.get("explore_close", lang))
                        }
                    }
                    Divider(modifier = Modifier.padding(vertical = 10.dp))
                }

                when (record) {
                    is LexiconEntry -> {
                        item {
                            DetailField(Strings.get("detail_khowar_word", lang), record.khowarWord, lang = lang, isPrimary = true)
                            DetailField(Strings.get("detail_transliteration", lang), "/${record.transliteration}/", lang = lang)
                            DetailField(Strings.get("detail_english_meaning", lang), record.englishMeaning, lang = lang)
                            DetailField(Strings.get("detail_urdu_meaning", lang), record.urduMeaning, lang = lang)
                            DetailField(Strings.get("detail_part_of_speech", lang), Strings.get("pos_${record.partOfSpeech.name.lowercase()}", lang), lang = lang)
                            DetailField(Strings.get("detail_dialect", lang), record.dialectId, lang = lang)
                            DetailField(Strings.get("detail_region", lang), record.regionId, lang = lang)
                            DetailField(Strings.get("detail_source", lang), record.source, lang = lang)
                            DetailField(Strings.get("detail_license", lang), record.licenseId, lang = lang)
                            DetailField(Strings.get("detail_status", lang), Strings.get("status_${record.status.name.lowercase()}", lang), lang = lang)
                            DetailField(Strings.get("detail_citation_key", lang), "KhowarDataset:${record.id.take(8)}", lang = lang)
                            
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = { onReport("LEXICON", record.id) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAccent),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(Strings.get("explore_report_record", lang), fontSize = 11.sp)
                            }
                        }
                    }
                    is SentenceEntry -> {
                        item {
                            DetailField(Strings.get("detail_khowar_text", lang), record.khowarText, lang = lang, isPrimary = true)
                            DetailField(Strings.get("detail_transliteration", lang), record.transliteration, lang = lang)
                            DetailField(Strings.get("detail_english_translation", lang), record.englishTranslation, lang = lang)
                            DetailField(Strings.get("detail_urdu_translation", lang), record.urduTranslation, lang = lang)
                            DetailField(Strings.get("detail_dialect", lang), record.dialectId, lang = lang)
                            DetailField(Strings.get("detail_context", lang), record.context, lang = lang)
                            DetailField(Strings.get("detail_license", lang), record.licenseId, lang = lang)
                            
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = { onReport("SENTENCE", record.id) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAccent),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(Strings.get("explore_report_issue", lang), fontSize = 11.sp)
                            }
                        }
                    }
                    is SpeechRecording -> {
                        item {
                            DetailField(Strings.get("detail_speaker_id", lang), record.speakerPublicId, lang = lang)
                            DetailField(Strings.get("detail_age_gender", lang), "${record.speakerAgeGroup} • ${record.speakerGender}", lang = lang)
                            DetailField(Strings.get("detail_duration", lang), String.format("%.2f %s", record.durationSeconds, Strings.get("detail_seconds", lang)))
                            DetailField(Strings.get("detail_transcript", lang), record.transcriptKhowar, lang = lang, isPrimary = true)
                            DetailField(Strings.get("detail_english_translation", lang), record.englishTranslation, lang = lang)
                            DetailField(Strings.get("detail_dialect", lang), record.dialectId, lang = lang)
                            DetailField(Strings.get("detail_license", lang), record.licenseId, lang = lang)
                            
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = { onReport("SPEECH", record.id) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAccent),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(Strings.get("explore_report_issue", lang), fontSize = 11.sp)
                            }
                        }
                    }
                    is StoryEntry -> {
                        item {
                            DetailField(Strings.get("detail_title", lang), record.title, lang = lang, isPrimary = true)
                            DetailField(Strings.get("detail_category", lang), Strings.get("story_category_${record.category.name.lowercase()}", lang), lang = lang)
                            DetailField(Strings.get("detail_khowar_text", lang), record.khowarText, lang = lang)
                            DetailField(Strings.get("detail_english_translation", lang), record.englishTranslation, lang = lang)
                            DetailField(Strings.get("detail_author_speaker", lang), record.authorOrSpeaker, lang = lang)
                            DetailField(Strings.get("detail_dialect", lang), record.dialectId, lang = lang)
                        }
                    }
                    is KnowledgeEntry -> {
                        item {
                            DetailField(Strings.get("detail_title", lang), record.title, lang = lang, isPrimary = true)
                            DetailField(Strings.get("detail_category", lang), Strings.get("knowledge_type_${record.type.name.lowercase()}", lang), lang = lang)
                            DetailField(Strings.get("detail_khowar_content", lang), record.khowarContent, lang = lang)
                            DetailField(Strings.get("detail_explanation", lang), record.explanation, lang = lang)
                            DetailField(Strings.get("detail_dialect", lang), record.dialectId, lang = lang)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DetailField(label: String, value: String, lang: AppLanguage = AppLanguage.ENGLISH, isPrimary: Boolean = false) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value.ifEmpty { Strings.get("report_not_specified", lang) },
            fontSize = if (isPrimary) 18.sp else 13.sp,
            fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun ReportSubmissionDialog(
    recordType: String,
    recordId: String,
    viewModel: KhowarViewModel,
    onDismiss: () -> Unit
) {
    val lang by viewModel.currentLanguage.collectAsState()
    var category by remember { mutableStateOf("INACCURATE_TRANSLATION") }
    var description by remember { mutableStateOf("") }
    val categories = listOf(
        "INACCURATE_TRANSLATION",
        "COPYRIGHT_VIOLATION",
        "PRIVACY_CONCERN",
        "OFFENSIVE_CONTENT",
        "DUPLICATE_ENTRY"
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = Strings.get("report_dialog_title", lang),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))

                Text(Strings.get("report_category", lang), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                categories.forEach { cat ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { category = cat }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(selected = category == cat, onClick = { category = cat })
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            Strings.get(
                                when (cat) {
                                    "INACCURATE_TRANSLATION" -> "report_cat_inaccurate_translation"
                                    "COPYRIGHT_VIOLATION" -> "report_cat_copyright_violation"
                                    "PRIVACY_CONCERN" -> "report_cat_privacy_concern"
                                    "OFFENSIVE_CONTENT" -> "report_cat_offensive_content"
                                    else -> "report_cat_duplicate_entry"
                                },
                                lang
                            ),
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(Strings.get("report_details_label", lang)) },
                    placeholder = { Text(Strings.get("report_details_hint", lang)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(Strings.get("report_cancel", lang))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            viewModel.submitReport(recordType, recordId, category, description)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CoralAccent)
                    ) {
                        Text(Strings.get("report_submit", lang), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
