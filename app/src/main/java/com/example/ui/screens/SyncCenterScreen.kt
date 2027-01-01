package com.example.ui.screens

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CloudOperation
import com.example.ui.i18n.Strings
import com.example.ui.viewmodel.KhowarViewModel
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun rememberInternetAvailable(): Boolean {
    val context = LocalContext.current
    val connectivity = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }
    var available by remember { mutableStateOf(hasValidatedInternet(connectivity)) }

    DisposableEffect(connectivity) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                available = hasValidatedInternet(connectivity)
            }

            override fun onLost(network: Network) {
                available = hasValidatedInternet(connectivity)
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                available = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
        }
        connectivity.registerDefaultNetworkCallback(callback)
        onDispose { runCatching { connectivity.unregisterNetworkCallback(callback) } }
    }
    return available
}

private fun hasValidatedInternet(connectivity: ConnectivityManager): Boolean {
    val network = connectivity.activeNetwork ?: return false
    val capabilities = connectivity.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

private fun syncStateLabel(state: String, lang: com.example.ui.i18n.AppLanguage): String {
    val key = "sync_state_" + state.lowercase(Locale.ROOT)
    val translated = Strings.get(key, lang)
    return if (translated == key) state else translated
}

private fun collectionLabel(collection: String, lang: com.example.ui.i18n.AppLanguage): String {
    val key = when (collection.lowercase(Locale.ROOT)) {
        "lexicon" -> "sync_collection_words"
        "sentences" -> "sync_collection_sentences"
        "speech" -> "sync_collection_voice"
        "stories" -> "sync_collection_stories"
        "knowledge" -> "sync_collection_knowledge"
        "images" -> "sync_collection_images"
        else -> return collection.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
    }
    return Strings.get(key, lang)
}

@Composable
fun SyncCenterScreen(viewModel: KhowarViewModel, modifier: Modifier = Modifier) {
    val lang by viewModel.currentLanguage.collectAsState()
    val user by viewModel.currentUser.collectAsState()
    val operations by viewModel.syncOperations.collectAsState()
    val uid = user?.id.orEmpty()
    val lexicon by remember(uid) { viewModel.repository.getUserContributionsLexicon(uid) }.collectAsState(initial = emptyList())
    val sentences by remember(uid) { viewModel.repository.getUserContributionsSentences(uid) }.collectAsState(initial = emptyList())
    val speech by remember(uid) { viewModel.repository.getUserContributionsSpeech(uid) }.collectAsState(initial = emptyList())
    val stories by remember(uid) { viewModel.repository.getUserContributionsStories(uid) }.collectAsState(initial = emptyList())
    val knowledge by remember(uid) { viewModel.repository.getUserContributionsKnowledge(uid) }.collectAsState(initial = emptyList())
    val images by remember(uid) { viewModel.repository.getUserContributionsImages(uid) }.collectAsState(initial = emptyList())
    val localDrafts = (lexicon.map { it.status } + sentences.map { it.status } + speech.map { it.status } + stories.map { it.status } + knowledge.map { it.status } + images.map { it.status }).count { it == com.example.data.model.RecordStatus.DRAFT }
    val online = rememberInternetAvailable()
    val pending = operations.count { it.state == "PENDING" || it.state == "QUEUED" }
    val uploading = operations.count { it.state == "UPLOADING" }
    val needsAction = operations.count { it.state == "NEEDS_USER_ACTION" }
    val failed = operations.count { it.state == "FAILED" } + needsAction
    // Only these are picked up again by a sync run; NEEDS_USER_ACTION needs the per-card retry.
    val retryable = pending + failed - needsAction
    val conflicts = operations.count { it.state == "CONFLICT" }
    val synced = operations.count { it.state == "SYNCED" }
    val lastSuccess = operations.filter { it.state == "SYNCED" }.maxOfOrNull { it.updatedAt }
    val dateTime = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault())

    if (user == null) {
        Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(Strings.get("sync_center_title", lang), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(Strings.get("contribute_signin_required", lang), style = MaterialTheme.typography.bodyMedium)
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(Strings.get("sync_center_title", lang), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(Strings.get("sync_center_intro", lang), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Surface(
                    color = if (online) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (online) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = if (online) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            Strings.get(if (online) "sync_network_online" else "sync_network_offline", lang),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (online) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            item {
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            SyncMetric(Strings.get("sync_count_pending", lang), pending, Modifier.weight(1f))
                            SyncMetric(Strings.get("sync_count_uploading", lang), uploading, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            SyncMetric(Strings.get("sync_count_failed", lang), failed, Modifier.weight(1f), MaterialTheme.colorScheme.error)
                            SyncMetric(Strings.get("sync_count_conflict", lang), conflicts, Modifier.weight(1f), if (conflicts > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            SyncMetric(Strings.get("sync_count_synced", lang), synced, Modifier.weight(1f), MaterialTheme.colorScheme.primary)
                            SyncMetric(Strings.get("sync_count_local_drafts", lang), localDrafts, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            SyncMetric(Strings.get("sync_total_operations", lang), operations.size, Modifier.weight(1f))
                            Spacer(Modifier.weight(1f))
                        }
                        HorizontalDivider()
                        Text(
                            if (lastSuccess == null) Strings.get("sync_never_synced", lang)
                            else Strings.get("sync_last_success", lang).replace("{time}", dateTime.format(Date(lastSuccess))),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.retrySync() },
                        enabled = online && retryable > 0,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(Strings.get("sync_retry_failed", lang))
                    }
                    if (!online && retryable > 0) {
                        Text(Strings.get("sync_offline_retry_hint", lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Strings.get("sync_local_safety", lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Strings.get("sync_drafts_note", lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (operations.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(Strings.get("sync_empty_title", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(Strings.get("sync_empty_body", lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                item {
                    Text(Strings.get("sync_upload_history", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                items(operations.sortedByDescending { it.updatedAt }, key = { it.key }) { operation ->
                    SyncOperationCard(operation = operation, lang = lang, dateFormat = dateTime, onRetryAfterFix = { viewModel.retrySyncOperation(operation.key) })
                }
            }
        }
    }
}

@Composable
private fun SyncMetric(label: String, value: Int, modifier: Modifier = Modifier, valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(value.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = valueColor)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SyncOperationCard(
    operation: CloudOperation,
    lang: com.example.ui.i18n.AppLanguage,
    dateFormat: DateFormat,
    onRetryAfterFix: () -> Unit
) {
    val state = operation.state.uppercase(Locale.ROOT)
    val statusColor = when (state) {
        "FAILED", "CONFLICT", "NEEDS_USER_ACTION" -> MaterialTheme.colorScheme.error
        "SYNCED" -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(collectionLabel(operation.collection, lang) + " · " + syncStateLabel(state, lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = statusColor)
            Text(Strings.get("sync_operation_record", lang).replace("{id}", operation.recordId.take(12)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Strings.get("sync_operation_updated", lang).replace("{time}", dateFormat.format(Date(operation.updatedAt))), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (operation.error.isNotBlank()) {
                HorizontalDivider()
                Text(operation.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (state == "NEEDS_USER_ACTION") {
                // Automatic retries stop here; the worker no longer picks this operation up.
                Text(Strings.get("sync_needs_action_note", lang), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onRetryAfterFix) { Text(Strings.get("sync_retry_after_fix", lang)) }
            }
        }
    }
}
