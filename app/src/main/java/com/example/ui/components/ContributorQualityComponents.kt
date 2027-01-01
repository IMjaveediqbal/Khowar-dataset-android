package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.Strings
import com.example.ui.viewmodel.ContributeTab

private data class ContributorAction(
    val tab: ContributeTab,
    val titleKey: String,
    val icon: ImageVector
)

private val contributorActions = listOf(
    ContributorAction(ContributeTab.WORD, "contribute_word", Icons.Default.MenuBook),
    ContributorAction(ContributeTab.SENTENCE, "contribute_sentence", Icons.Default.FormatQuote),
    ContributorAction(ContributeTab.VOICE, "contribute_voice", Icons.Default.Mic),
    ContributorAction(ContributeTab.STORY, "contribute_story", Icons.Default.AutoStories),
    ContributorAction(ContributeTab.KNOWLEDGE, "contribute_knowledge", Icons.Default.Psychology),
    ContributorAction(ContributeTab.IMAGE, "contribute_image", Icons.Default.Image)
)

/**
 * Two items side by side, or one per row when very large text on a narrow screen would
 * otherwise split words mid-line (e.g. 200% font on a 320dp phone).
 */
private fun itemsPerRow(maxWidth: Dp, fontScale: Float): Int = if (maxWidth.value / fontScale < 200f) 1 else 2

@Composable
fun ContributorQualityHeader(
    lang: AppLanguage,
    pendingCount: Int,
    approvedCount: Int,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                Strings.get("contribute_title", lang),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                Strings.get("contribute_subtitle", lang),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (itemsPerRow(maxWidth, LocalDensity.current.fontScale) == 2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        QualityMiniMetric(Strings.get("home_in_review", lang), pendingCount, Modifier.weight(1f))
                        QualityMiniMetric(Strings.get("home_approved", lang), approvedCount, Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        QualityMiniMetric(Strings.get("home_in_review", lang), pendingCount, Modifier.fillMaxWidth())
                        QualityMiniMetric(Strings.get("home_approved", lang), approvedCount, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun QualityMiniMetric(label: String, value: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(value.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ContributorActionGrid(
    lang: AppLanguage,
    onActionSelected: (ContributeTab) -> Unit,
    modifier: Modifier = Modifier
) {
    // Six fixed actions: plain rows rather than a lazy grid, so cards size to their content
    // at large font scales and scroll with the parent list instead of inside a fixed box.
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val perRow = itemsPerRow(maxWidth, LocalDensity.current.fontScale)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            contributorActions.chunked(perRow).forEach { rowActions ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowActions.forEach { action ->
                        ContributorActionCard(
                            action = action,
                            lang = lang,
                            onActionSelected = onActionSelected,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                    if (rowActions.size < perRow) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ContributorActionCard(
    action: ContributorAction,
    lang: AppLanguage,
    onActionSelected: (ContributeTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = { onActionSelected(action.tab) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    action.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Text(
                Strings.get(action.titleKey, lang),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}
