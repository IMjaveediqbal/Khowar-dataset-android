package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RecordStatus
import com.example.data.model.User
import com.example.ui.components.*
import com.example.ui.i18n.Strings
import com.example.ui.theme.*
import com.example.ui.viewmodel.*

private data class HomeRecentItem(val title: String, val status: RecordStatus, val createdAt: Long)

@Composable
fun HomeScreen(
    viewModel: KhowarViewModel,
    modifier: Modifier = Modifier
) {
    val lang by viewModel.currentLanguage.collectAsState()
    val user by viewModel.currentUser.collectAsState()
    val uid = user?.id.orEmpty()
    val lexicon by remember(uid) { viewModel.repository.getUserContributionsLexicon(uid) }.collectAsState(initial = emptyList())
    val sentences by remember(uid) { viewModel.repository.getUserContributionsSentences(uid) }.collectAsState(initial = emptyList())
    val speech by remember(uid) { viewModel.repository.getUserContributionsSpeech(uid) }.collectAsState(initial = emptyList())
    val stories by remember(uid) { viewModel.repository.getUserContributionsStories(uid) }.collectAsState(initial = emptyList())
    val knowledge by remember(uid) { viewModel.repository.getUserContributionsKnowledge(uid) }.collectAsState(initial = emptyList())
    val images by remember(uid) { viewModel.repository.getUserContributionsImages(uid) }.collectAsState(initial = emptyList())
    val syncOperations by viewModel.syncOperations.collectAsState()

    val allStatuses = lexicon.map { it.status } + sentences.map { it.status } + speech.map { it.status } +
        stories.map { it.status } + knowledge.map { it.status } + images.map { it.status }
    val total = allStatuses.count { it != RecordStatus.ARCHIVED }
    val approved = allStatuses.count { it == RecordStatus.APPROVED }
    val inReview = allStatuses.count { it == RecordStatus.SUBMITTED || it == RecordStatus.UNDER_REVIEW }
    val drafts = allStatuses.count { it == RecordStatus.DRAFT || it == RecordStatus.CHANGES_REQUESTED }
    val recent = buildList {
        lexicon.forEach { add(HomeRecentItem(it.khowarWord, it.status, it.createdAt)) }
        sentences.forEach { add(HomeRecentItem(it.khowarText, it.status, it.createdAt)) }
        speech.forEach { add(HomeRecentItem(it.transcriptKhowar.ifBlank { Strings.get("home_voice_recording", lang) }, it.status, it.createdAt)) }
        stories.forEach { add(HomeRecentItem(it.title, it.status, it.createdAt)) }
        knowledge.forEach { add(HomeRecentItem(it.title, it.status, it.createdAt)) }
        images.forEach { add(HomeRecentItem(it.title, it.status, it.createdAt)) }
    }.filter { it.status != RecordStatus.ARCHIVED }.sortedByDescending { it.createdAt }.take(4)
    val pendingSync = syncOperations.count { it.state in setOf("PENDING", "QUEUED", "UPLOADING", "FAILED") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            if (user == null) {
                WelcomePanel(
                    title = Strings.get("home_guest_title", lang),
                    subtitle = Strings.get("home_guest_subtitle", lang),
                    action = Strings.get("home_sign_in", lang),
                    onAction = { viewModel.openAuth() }
                )
            } else {
                PersonalWelcomePanel(user = user!!, lang = lang, onProfile = { viewModel.navigateTo(AppScreen.PROFILE) })
            }
        }
        if (user != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(Strings.get("home_your_impact", lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(Strings.get("home_personal", lang), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        PersonalMetricCard(Strings.get("home_total", lang), total.toString(), Icons.Default.Dataset, Modifier.weight(1f))
                        PersonalMetricCard(Strings.get("home_approved", lang), approved.toString(), Icons.Default.Verified, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        PersonalMetricCard(Strings.get("home_in_review", lang), inReview.toString(), Icons.Default.HourglassTop, Modifier.weight(1f))
                        PersonalMetricCard(Strings.get("home_drafts", lang), drafts.toString(), Icons.Default.EditNote, Modifier.weight(1f))
                    }
                }
            }
            item {
                SyncSummaryCard(
                    pending = pendingSync,
                    title = Strings.get("home_sync_title", lang),
                    pendingLabel = Strings.get("home_sync_pending", lang),
                    syncedLabel = Strings.get("home_all_synced", lang),
                    onClick = { viewModel.openSyncCenter(AppScreen.HOME) }
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(Strings.get("home_quick_actions", lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    QuickActionCard(Strings.get("home_add_word", lang), Icons.Default.MenuBook, Modifier.weight(1f)) {
                        viewModel.setContributeTab(ContributeTab.WORD)
                        viewModel.navigateTo(AppScreen.CONTRIBUTE_FORM)
                    }
                    QuickActionCard(Strings.get("home_record_voice", lang), Icons.Default.Mic, Modifier.weight(1f)) {
                        viewModel.setContributeTab(ContributeTab.VOICE)
                        viewModel.navigateTo(AppScreen.CONTRIBUTE_FORM)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    QuickActionCard(Strings.get("btn_add_sentence", lang), Icons.Default.ShortText, Modifier.weight(1f)) {
                        viewModel.setContributeTab(ContributeTab.SENTENCE)
                        viewModel.navigateTo(AppScreen.CONTRIBUTE_FORM)
                    }
                    QuickActionCard(Strings.get("home_all_types", lang), Icons.Default.AddCircleOutline, Modifier.weight(1f)) {
                        viewModel.navigateTo(AppScreen.CONTRIBUTE)
                    }
                }
            }
        }
        if (user != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(Strings.get("home_recent", lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (recent.isEmpty()) {
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(Strings.get("empty_my_contributions", lang), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(18.dp))
                        }
                    } else {
                        recent.forEach { item -> RecentContributionRow(item = item, lang = lang) }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(Strings.get("home_explore_title", lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().clickable { viewModel.navigateTo(AppScreen.EXPLORE) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(18.dp)) {
                        Icon(Icons.Default.Explore, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Strings.get("btn_explore", lang), fontWeight = FontWeight.SemiBold)
                            Text(Strings.get("home_explore_subtitle", lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonalWelcomePanel(user: User, lang: com.example.ui.i18n.AppLanguage, onProfile: () -> Unit) {
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(26.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.background(Brush.linearGradient(listOf(Navy900, Navy700, TealAccent.copy(alpha = 0.88f))))
                .clickable(onClick = onProfile).padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(54.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Text(user.displayName.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.toString() }.joinToString("").uppercase().ifBlank { "K" },
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(Strings.get("home_welcome_back", lang), color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelLarge)
                Text(user.displayName.ifBlank { Strings.get("common_contributor", lang) }, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(user.username.takeIf { it.isNotBlank() }?.let { "@$it" } ?: user.email, color = Color.White.copy(alpha = 0.76f), style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun WelcomePanel(title: String, subtitle: String, action: String, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Navy900, Navy700))).padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium)
        Button(onClick = onAction, colors = ButtonDefaults.buttonColors(containerColor = TealAccent, contentColor = Navy900)) { Text(action, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun PersonalMetricCard(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun QuickActionCard(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(modifier = modifier.clickable(onClick = onClick), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SyncSummaryCard(pending: Int, title: String, pendingLabel: String, syncedLabel: String, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (pending == 0) Icons.Default.CloudDone else Icons.Default.CloudSync, contentDescription = null,
                tint = if (pending == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(25.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(if (pending == 0) syncedLabel else "$pending $pendingLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RecentContributionRow(item: HomeRecentItem, lang: com.example.ui.i18n.AppLanguage) {
    val statusColor = when (item.status) {
        RecordStatus.APPROVED -> MaterialTheme.colorScheme.primary
        RecordStatus.REJECTED -> MaterialTheme.colorScheme.error
        RecordStatus.DRAFT, RecordStatus.CHANGES_REQUESTED -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 15.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Article, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(item.title.ifBlank { "—" }, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.weight(1f))
            val statusLabel = when (item.status) {
                RecordStatus.APPROVED -> Strings.get("status_approved", lang)
                RecordStatus.SUBMITTED -> Strings.get("status_submitted", lang)
                RecordStatus.UNDER_REVIEW -> Strings.get("status_under_review", lang)
                RecordStatus.DRAFT -> Strings.get("status_draft", lang)
                RecordStatus.CHANGES_REQUESTED -> Strings.get("status_changes_requested", lang)
                RecordStatus.REJECTED -> Strings.get("status_rejected", lang)
                RecordStatus.ARCHIVED -> Strings.get("status_archived", lang)
            }
            Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = statusColor)
        }
    }
}
