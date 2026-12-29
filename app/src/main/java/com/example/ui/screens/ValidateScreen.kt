package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.*
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusBadge
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.Strings
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.KhowarViewModel

@Composable
fun ValidateScreen(
    viewModel: KhowarViewModel,
    modifier: Modifier = Modifier
) {
    val lang by viewModel.currentLanguage.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()

    val lexiconQueue by viewModel.lexiconQueue.collectAsState()
    val sentenceQueue by viewModel.sentenceQueue.collectAsState()
    val speechQueue by viewModel.speechQueue.collectAsState()
    val storyQueue by viewModel.storyQueue.collectAsState()
    val imageQueue by viewModel.imageQueue.collectAsState()
    val knowledgeQueue by viewModel.knowledgeQueue.collectAsState()

    var selectedReviewRecord by remember { mutableStateOf<Any?>(null) }
    var reviewQueueType by remember { mutableStateOf("ALL") }

    val totalQueueCount = lexiconQueue.size + sentenceQueue.size + speechQueue.size + storyQueue.size + knowledgeQueue.size + imageQueue.size

    Column(modifier = modifier.fillMaxSize()) {
        // Queue Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = Strings.get("nav_validate", lang),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = Strings.get("validate_subtitle", lang),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        color = if (totalQueueCount > 0) AmberAccent.copy(alpha = 0.2f) else EmeraldGreen.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = Strings.get("validate_pending_count", lang).replace("{count}", totalQueueCount.toString()),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (totalQueueCount > 0) AmberAccent else EmeraldGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Filter Sub-tabs
                ScrollableTabRow(
                    selectedTabIndex = when (reviewQueueType) {
                        "ALL" -> 0
                        "WORDS" -> 1
                        "SENTENCES" -> 2
                        "SPEECH" -> 3
                        "STORIES" -> 4
                        else -> 0
                    },
                    edgePadding = 0.dp,
                    containerColor = Color.Transparent,
                    contentColor = TealAccent
                ) {
                    Tab(selected = reviewQueueType == "ALL", onClick = { reviewQueueType = "ALL" }, text = { Text("${Strings.get("explore_tab_all", lang)} ($totalQueueCount)") })
                    Tab(selected = reviewQueueType == "WORDS", onClick = { reviewQueueType = "WORDS" }, text = { Text("${Strings.get("explore_tab_words", lang)} (${lexiconQueue.size})") })
                    Tab(selected = reviewQueueType == "SENTENCES", onClick = { reviewQueueType = "SENTENCES" }, text = { Text("${Strings.get("explore_tab_sentences", lang)} (${sentenceQueue.size})") })
                    Tab(selected = reviewQueueType == "SPEECH", onClick = { reviewQueueType = "SPEECH" }, text = { Text("${Strings.get("explore_tab_speech", lang)} (${speechQueue.size})") })
                    Tab(selected = reviewQueueType == "STORIES", onClick = { reviewQueueType = "STORIES" }, text = { Text("${Strings.get("explore_tab_stories", lang)} (${storyQueue.size})") })
                }
            }
        }

        // List Content
        if (totalQueueCount == 0) {
            EmptyStateView(
                title = Strings.get("empty_queue_clean", lang),
                subtitle = Strings.get("validate_empty_subtitle", lang),
                icon = Icons.Outlined.CheckCircle,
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
                if(reviewQueueType == "ALL") {
                    items(knowledgeQueue,key={it.id}) { record -> ValidationCard("KNOWLEDGE",record.title,record.khowarContent,record.contributorName,record.dialectId,lang) { selectedReviewRecord=record } }
                    items(imageQueue,key={it.id}) { record -> ValidationCard("IMAGE",record.title,record.khowarLabel,record.contributorName,record.regionId,lang) { selectedReviewRecord=record } }
                }
                // Lexicon items in queue
                if (reviewQueueType == "ALL" || reviewQueueType == "WORDS") {
                    items(lexiconQueue) { word ->
                        ValidationCard(
                            type = "LEXICON",
                            primaryText = word.khowarWord,
                            secondaryText = "/${word.transliteration}/ • ${word.englishMeaning}",
                            contributor = word.contributorName,
                            dialect = word.dialectId,
                            lang = lang,
                            onClick = { selectedReviewRecord = word }
                        )
                    }
                }

                // Sentence items in queue
                if (reviewQueueType == "ALL" || reviewQueueType == "SENTENCES") {
                    items(sentenceQueue) { sen ->
                        ValidationCard(
                            type = "SENTENCE",
                            primaryText = sen.khowarText,
                            secondaryText = sen.englishTranslation,
                            contributor = sen.contributorName,
                            dialect = sen.dialectId,
                            lang = lang,
                            onClick = { selectedReviewRecord = sen }
                        )
                    }
                }

                // Speech items in queue
                if (reviewQueueType == "ALL" || reviewQueueType == "SPEECH") {
                    items(speechQueue) { sp ->
                        ValidationCard(
                            type = "SPEECH",
                            primaryText = Strings.get("validate_audio_clip", lang).replace("{seconds}", String.format(java.util.Locale.ROOT, "%.1f", sp.durationSeconds)),
                            secondaryText = sp.transcriptKhowar,
                            contributor = sp.contributorName,
                            dialect = sp.dialectId,
                            lang = lang,
                            onClick = { selectedReviewRecord = sp }
                        )
                    }
                }

                // Stories in queue
                if (reviewQueueType == "ALL" || reviewQueueType == "STORIES") {
                    items(storyQueue) { story ->
                        ValidationCard(
                            type = "STORY",
                            primaryText = story.title,
                            secondaryText = story.khowarText.take(60) + "...",
                            contributor = story.contributorName,
                            dialect = story.dialectId,
                            lang = lang,
                            onClick = { selectedReviewRecord = story }
                        )
                    }
                }
            }
        }
    }

    // Review & Decision Dialog
    selectedReviewRecord?.let { record ->
        ValidationDecisionDialog(
            record = record,
            viewModel = viewModel,
            currentUser = currentUser,
            onDismiss = { selectedReviewRecord = null }
        )
    }
}

@Composable
fun ValidationCard(
    type: String,
    primaryText: String,
    secondaryText: String,
    contributor: String,
    dialect: String,
    lang: AppLanguage,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = Navy800,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = recordTypeLabel(type, lang),
                            fontSize = 9.sp,
                            color = TealAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${Strings.get("detail_dialect", lang)}: $dialect",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = primaryText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = secondaryText,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = Strings.get("validate_submitted_by", lang).replace("{name}", contributor),
                    fontSize = 10.sp,
                    color = TealAccent
                )
            }

            Icon(
                imageVector = Icons.Default.RateReview,
                contentDescription = Strings.get("validate_review", lang),
                tint = EmeraldGreen,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun ValidationDecisionDialog(
    record: Any,
    viewModel: KhowarViewModel,
    currentUser: User?,
    onDismiss: () -> Unit
) {
    val lang by viewModel.currentLanguage.collectAsState()
    var comments by remember { mutableStateOf("") }
    var confidenceScore by remember { mutableStateOf(5) }
    val isPlaying by viewModel.audioPlayer.isPlaying.collectAsState()

    val (recordType, recordId, isSelf) = when (record) {
        is LexiconEntry -> Triple("LEXICON", record.id, record.contributorId == currentUser?.id)
        is SentenceEntry -> Triple("SENTENCE", record.id, record.contributorId == currentUser?.id)
        is SpeechRecording -> Triple("SPEECH", record.id, record.contributorId == currentUser?.id)
        is StoryEntry -> Triple("STORY", record.id, record.contributorId == currentUser?.id)
        is KnowledgeEntry -> Triple("KNOWLEDGE", record.id, record.contributorId == currentUser?.id)
        is ImageEntry -> Triple("IMAGE",record.id,record.contributorId == currentUser?.id)
        else -> Triple("RECORD", "", false)
    }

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
                            text = Strings.get("validate_dialog_title", lang),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, contentDescription = Strings.get("common_close", lang))
                        }
                    }
                    Divider(modifier = Modifier.padding(vertical = 10.dp))
                }

                // Record details preview
                item {
                    when (record) {
                        is LexiconEntry -> {
                            Text(record.khowarWord, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("${Strings.get("detail_transliteration", lang)}: /${record.transliteration}/", fontSize = 13.sp, color = TealAccent)
                            Text("${Strings.get("detail_english_meaning", lang)}: ${record.englishMeaning}", fontSize = 13.sp)
                            Text("${Strings.get("detail_urdu_meaning", lang)}: ${record.urduMeaning}", fontSize = 13.sp)
                            Text("${Strings.get("detail_part_of_speech", lang)}: ${record.partOfSpeech.name} • ${Strings.get("detail_dialect", lang)}: ${record.dialectId}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        is SentenceEntry -> {
                            Text(record.khowarText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("${Strings.get("detail_transliteration", lang)}: ${record.transliteration}", fontSize = 13.sp, color = TealAccent)
                            Text("${Strings.get("detail_english_translation", lang)}: ${record.englishTranslation}", fontSize = 13.sp)
                            Text("${Strings.get("detail_urdu_translation", lang)}: ${record.urduTranslation}", fontSize = 13.sp)
                        }
                        is SpeechRecording -> {
                            Text("${Strings.get("detail_transcript", lang)}: ${record.transcriptKhowar}", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("${Strings.get("detail_english_translation", lang)}: ${record.englishTranslation}", fontSize = 13.sp)
                            Text("${Strings.get("detail_speaker_id", lang)}: ${record.speakerPublicId} (${record.speakerAgeGroup})", fontSize = 11.sp)
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    if (isPlaying) viewModel.audioPlayer.pauseAudio()
                                    else viewModel.audioPlayer.playAudio(record.audioFilePath)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Navy800)
                            ) {
                                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, tint = TealAccent)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(Strings.get(if (isPlaying) "btn_pause" else "btn_play", lang), color = Color.White)
                            }
                        }
                        is ImageEntry -> { Text(record.title); Text(record.khowarLabel); Text(record.culturalContext) }
                        is KnowledgeEntry -> { Text(record.title); Text(record.khowarContent); Text(record.explanation) }
                        is StoryEntry -> {
                            Text(record.title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(record.khowarText, fontSize = 13.sp)
                            Text("${Strings.get("detail_english_translation", lang)}: ${record.englishTranslation}", fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Divider()
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Confidence score rating
                item {
                    Text(Strings.get("validate_confidence", lang), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        (1..5).forEach { score ->
                            FilledTonalButton(
                                onClick = { confidenceScore = score },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (confidenceScore == score) TealAccent else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (confidenceScore == score) Navy900 else MaterialTheme.colorScheme.onSurface
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("$score★", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = comments,
                        onValueChange = { comments = it },
                        label = { Text(Strings.get("validate_notes_label", lang)) },
                        placeholder = { Text(Strings.get("validate_notes_hint", lang)) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    if (isSelf) {
                        Surface(
                            color = CoralAccent.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = Strings.get("validate_own_submission", lang),
                                color = CoralAccent,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        // Action buttons
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    viewModel.submitValidationDecision(recordType, recordId, "APPROVED", comments, confidenceScore) {
                                        onDismiss()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = Navy900),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(Strings.get("validate_approve", lang), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.submitValidationDecision(recordType, recordId, "REJECTED", comments.ifEmpty { "Did not meet linguistic criteria." }, confidenceScore) {
                                        onDismiss()
                                    }
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAccent),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CoralAccent),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(Strings.get("btn_reject", lang), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Readable record type for the queue badge; queue types are internal identifiers. */
private fun recordTypeLabel(type: String, lang: AppLanguage): String {
    val key = when (type) {
        "LEXICON" -> "contribute_word"
        "SENTENCE" -> "contribute_sentence"
        "SPEECH" -> "contribute_voice"
        "STORY" -> "contribute_story"
        "KNOWLEDGE" -> "contribute_knowledge"
        "IMAGE" -> "contribute_image"
        else -> return type
    }
    return Strings.get(key, lang).uppercase()
}
