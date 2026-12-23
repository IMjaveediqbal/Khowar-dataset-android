package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.RecordStatus
import com.example.ui.components.ContributorActionGrid
import com.example.ui.components.ContributorQualityHeader
import com.example.ui.i18n.Strings
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.KhowarViewModel

@Composable
fun ContributorHubScreen(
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

    val statuses = lexicon.map { it.status } + sentences.map { it.status } + speech.map { it.status } +
        stories.map { it.status } + knowledge.map { it.status } + images.map { it.status }
    val pendingCount = statuses.count { it == RecordStatus.SUBMITTED || it == RecordStatus.UNDER_REVIEW }
    val approvedCount = statuses.count { it == RecordStatus.APPROVED }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            ContributorQualityHeader(
                lang = lang,
                pendingCount = pendingCount,
                approvedCount = approvedCount
            )
        }
        item {
            androidx.compose.material3.Text(
                Strings.get("home_quick_actions", lang),
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
            )
        }
        item {
            ContributorActionGrid(
                lang = lang,
                onActionSelected = { tab ->
                    viewModel.setContributeTab(tab)
                    viewModel.navigateTo(AppScreen.CONTRIBUTE_FORM)
                },
                modifier = Modifier.height(360.dp)
            )
        }
        item {
            androidx.compose.material3.Surface(
                color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = androidx.compose.material3.MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                androidx.compose.material3.Text(
                    Strings.get("contribute_subtitle", lang),
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}
