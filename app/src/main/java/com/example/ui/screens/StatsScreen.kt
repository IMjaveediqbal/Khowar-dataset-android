package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RecordStatus
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatMetricBox
import com.example.ui.i18n.Strings
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.KhowarViewModel

@Composable
fun StatsScreen(
    viewModel: KhowarViewModel,
    modifier: Modifier = Modifier
) {
    val lang by viewModel.currentLanguage.collectAsState()
    val stats by viewModel.statistics.collectAsState()
    val words by viewModel.approvedLexicon.collectAsState()
    val sentences by viewModel.approvedSentences.collectAsState()
    val speech by viewModel.approvedSpeech.collectAsState()
    val user by viewModel.currentUser.collectAsState()
    val uid = user?.id.orEmpty()
    val personalLexicon by remember(uid) { viewModel.repository.getUserContributionsLexicon(uid) }.collectAsState(initial = emptyList())
    val personalSentences by remember(uid) { viewModel.repository.getUserContributionsSentences(uid) }.collectAsState(initial = emptyList())
    val personalSpeech by remember(uid) { viewModel.repository.getUserContributionsSpeech(uid) }.collectAsState(initial = emptyList())
    val personalStories by remember(uid) { viewModel.repository.getUserContributionsStories(uid) }.collectAsState(initial = emptyList())
    val personalKnowledge by remember(uid) { viewModel.repository.getUserContributionsKnowledge(uid) }.collectAsState(initial = emptyList())
    val personalImages by remember(uid) { viewModel.repository.getUserContributionsImages(uid) }.collectAsState(initial = emptyList())
    val personalStatuses = personalLexicon.map { it.status } + personalSentences.map { it.status } +
        personalSpeech.map { it.status } + personalStories.map { it.status } +
        personalKnowledge.map { it.status } + personalImages.map { it.status }
    val personalTotal = personalStatuses.count { it != RecordStatus.ARCHIVED }
    val personalApproved = personalStatuses.count { it == RecordStatus.APPROVED }
    val personalReview = personalStatuses.count { it == RecordStatus.SUBMITTED || it == RecordStatus.UNDER_REVIEW }
    val personalDrafts = personalStatuses.count { it == RecordStatus.DRAFT || it == RecordStatus.CHANGES_REQUESTED }

    // Real Dialect distribution calculation from Room DB
    val dialectCounts = remember(words, sentences, speech) {
        val map = mutableMapOf<String, Int>()
        words.forEach { map[it.dialectId] = (map[it.dialectId] ?: 0) + 1 }
        sentences.forEach { map[it.dialectId] = (map[it.dialectId] ?: 0) + 1 }
        speech.forEach { map[it.dialectId] = (map[it.dialectId] ?: 0) + 1 }
        map
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(Brush.linearGradient(listOf(Navy900, Navy700, TealAccent.copy(alpha = 0.72f))), RoundedCornerShape(22.dp))
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.BarChart, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(Strings.get("stats_title", lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Text(Strings.get("stats_subtitle", lang), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.82f))
            }
        }

        if (user != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(Strings.get("home_your_impact", lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        StatMetricBox(number = personalTotal.toString(), label = Strings.get("home_total", lang), icon = Icons.Default.Dataset, color = TealAccent, modifier = Modifier.weight(1f))
                        StatMetricBox(number = personalApproved.toString(), label = Strings.get("home_approved", lang), icon = Icons.Default.Verified, color = EmeraldGreen, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        StatMetricBox(number = personalReview.toString(), label = Strings.get("home_in_review", lang), icon = Icons.Default.HourglassTop, color = AmberAccent, modifier = Modifier.weight(1f))
                        StatMetricBox(number = personalDrafts.toString(), label = Strings.get("home_drafts", lang), icon = Icons.Default.EditNote, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Platform-wide metrics
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatMetricBox(
                        label = Strings.get("stat_total_words", lang),
                        number = stats.totalWords.toString(),
                        icon = Icons.Default.MenuBook,
                        color = TealAccent,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricBox(
                        label = Strings.get("stat_total_sentences", lang),
                        number = stats.totalSentences.toString(),
                        icon = Icons.Default.FormatQuote,
                        color = EmeraldGreen,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatMetricBox(
                        label = Strings.get("stat_speech_hours", lang),
                        number = String.format("%.2f hrs", stats.totalSpeechHours),
                        icon = Icons.Default.Mic,
                        color = AmberAccent,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricBox(
                        label = Strings.get("stat_contributors", lang),
                        number = stats.totalContributors.toString(),
                        icon = Icons.Default.Groups,
                        color = Color(0xFFC77DFF),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatMetricBox(
                        label = Strings.get("stat_stories", lang),
                        number = stats.totalStories.toString(),
                        icon = Icons.Default.AutoStories,
                        color = TealAccent,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricBox(
                        label = Strings.get("stat_knowledge", lang),
                        number = stats.totalKnowledge.toString(),
                        icon = Icons.Default.Psychology,
                        color = AmberAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Dialect Distribution Breakdown Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = Strings.get("stats_dialect_title", lang),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = Strings.get("stats_dialect_subtitle", lang),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    if (dialectCounts.isEmpty()) {
                        Text(
                            text = Strings.get("stats_no_dialects", lang),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val total = dialectCounts.values.sum().coerceAtLeast(1)
                        dialectCounts.forEach { (dialect, count) ->
                            val fraction = count.toFloat() / total.toFloat()
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(text = dialect, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(text = Strings.get("stats_dialect_entries", lang).replace("{count}", count.toString()).replace("{percent}", (fraction * 100).toInt().toString()), fontSize = 11.sp, color = TealAccent)
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                    color = TealAccent,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Validation Pipeline Metrics
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = Strings.get("stats_pipeline_title", lang),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(Strings.get("stats_validated", lang), fontSize = 12.sp)
                        Text(Strings.get("stats_items", lang).replace("{count}", stats.totalApprovedRecords.toString()), fontWeight = FontWeight.Bold, color = EmeraldGreen, fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(Strings.get("stats_pending_review", lang), fontSize = 12.sp)
                        Text(Strings.get("stats_items", lang).replace("{count}", stats.pendingReviewCount.toString()), fontWeight = FontWeight.Bold, color = AmberAccent, fontSize = 12.sp)
                    }
                }
            }
        }

        if (stats.totalApprovedRecords == 0) {
            item {
                EmptyStateView(
                    title = Strings.get("stats_empty_title", lang),
                    subtitle = Strings.get("stats_empty_subtitle", lang),
                    actionText = Strings.get("stats_add_first", lang),
                    onAction = { viewModel.navigateTo(AppScreen.CONTRIBUTE) }
                )
            }
        }
    }
}
