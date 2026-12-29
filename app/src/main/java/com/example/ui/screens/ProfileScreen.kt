package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.repository.RbacRemoteService
import com.example.security.RbacPolicy
import com.example.security.RbacPermission
import com.example.ui.i18n.Strings
import com.example.ui.viewmodel.AuthMode
import com.example.ui.viewmodel.KhowarViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun ProfileScreen(viewModel: KhowarViewModel, modifier: Modifier = Modifier) {
    val lang by viewModel.currentLanguage.collectAsState()
    val user by viewModel.currentUser.collectAsState()
    val operations by viewModel.syncOperations.collectAsState()
    val pendingSyncCount = operations.count { it.state == "PENDING" || it.state == "QUEUED" }
    val uploadingSyncCount = operations.count { it.state == "UPLOADING" }
    val failedSyncCount = operations.count { it.state == "FAILED" || it.state == "NEEDS_USER_ACTION" }
    val syncedCount = operations.count { it.state == "SYNCED" }
    var name by rememberSaveable(user?.id) { mutableStateOf(user?.displayName.orEmpty()) }
    var username by rememberSaveable(user?.id) { mutableStateOf(user?.username.orEmpty()) }
    var region by rememberSaveable(user?.id) { mutableStateOf(user?.region.orEmpty()) }
    var bio by rememberSaveable(user?.id) { mutableStateOf(user?.bio.orEmpty()) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var confirmWithdrawal by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var mustChangePassword by remember(user?.id) { mutableStateOf(false) }
    var passwordChangeBusy by remember { mutableStateOf(false) }
    var passwordChangeError by remember { mutableStateOf<String?>(null) }
    var profileBusy by remember { mutableStateOf(false) }
    var profileError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(user?.id) {
        val uid = user?.id ?: return@LaunchedEffect
        val remote = runCatching { FirebaseFirestore.getInstance().collection("users").document(uid).get().await() }.getOrNull() ?: return@LaunchedEffect
        if (!remote.exists()) return@LaunchedEffect
        val remoteName = remote.getString("displayName").orEmpty()
        val remoteUsername = remote.getString("username").orEmpty()
        val remoteRegion = remote.getString("region").orEmpty()
        val remoteBio = remote.getString("bio").orEmpty()
        name = remoteName.ifBlank { name }
        username = remoteUsername
        region = remoteRegion
        bio = remoteBio
        val cached = user!!
        viewModel.repository.setCurrentUser(cached.copy(
            displayName = remoteName.ifBlank { cached.displayName },
            username = remoteUsername,
            region = remoteRegion,
            bio = remoteBio
        ))
        mustChangePassword = remote.getBoolean("mustChangePassword") == true
    }

    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (user == null) Strings.get("profile_account", lang) else Strings.get("profile_my", lang), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    if (user == null) Strings.get("profile_guest_desc", lang)
                    else Strings.get("profile_member_desc", lang),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (user == null) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(Strings.get("profile_signin", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(Strings.get("profile_signin_note", lang), style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { viewModel.openAuth(AuthMode.SIGN_IN) }, modifier = Modifier.fillMaxWidth()) { Text(Strings.get("contribute_signin", lang)) }
                        OutlinedButton(onClick = { viewModel.openAuth(AuthMode.SIGN_UP) }, modifier = Modifier.fillMaxWidth()) { Text(Strings.get("profile_create_account", lang)) }
                    }
                }
            }
        } else {
            val initials = user!!.displayName.trim().split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "K" }
            val profileNeedsCompletion = user!!.username.isBlank() || user!!.region.isBlank() || user!!.displayName.isBlank()
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, tonalElevation = 4.dp) { Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) { Text(initials, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge) } }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user!!.displayName.ifBlank { Strings.get("profile_complete", lang) }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                if (user!!.username.isNotBlank()) Text("@${user!!.username}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                Text(user!!.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        HorizontalDivider()
                        if (profileNeedsCompletion) {
                            Text(Strings.get("profile_complete", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(Strings.get("profile_complete_note", lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text(user!!.region, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            if (user!!.bio.isNotBlank()) Text(user!!.bio, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            item {
                val canValidate = RbacPolicy.can(user!!.role, RbacPermission.VALIDATE_COMMUNITY)
                val canResearch = RbacPolicy.can(user!!.role, RbacPermission.ACCESS_RESEARCH_HUB)
                if (canValidate || canResearch) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(Strings.get("profile_specialist_title", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                Strings.get("profile_specialist_description", lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (canValidate) {
                                OutlinedButton(
                                    onClick = { viewModel.navigateTo(com.example.ui.viewmodel.AppScreen.VALIDATE) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(Strings.get("profile_open_validation", lang)) }
                            }
                            if (canResearch) {
                                OutlinedButton(
                                    onClick = { viewModel.navigateTo(com.example.ui.viewmodel.AppScreen.RESEARCH) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(Strings.get("profile_open_research", lang)) }
                            }
                        }
                    }
                }
            }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Edit, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(Strings.get("profile_edit", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        OutlinedTextField(username, { username = it.take(32) }, label = { Text(Strings.get("profile_username", lang)) }, supportingText = { Text(Strings.get("profile_username_hint", lang)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(name, { name = it.take(100) }, label = { Text(Strings.get("profile_display_name", lang)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(region, { region = it.take(100) }, label = { Text(Strings.get("profile_region", lang)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(bio, { bio = it.take(300) }, label = { Text(Strings.get("profile_bio", lang)) }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
                        Text(Strings.get("profile_security_note", lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (profileError != null) Text(profileError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        Button(onClick = {
                            profileBusy = true
                            profileError = null
                            scope.launch {
                                val result = runCatching {
                                    val account = FirebaseAuth.getInstance().currentUser ?: error(Strings.get("profile_signed_out", lang))
                                    val cleanName = name.trim()
                                    val cleanUsername = username.trim()
                                    val cleanRegion = region.trim()
                                    val cleanBio = bio.trim()
                                    require(cleanName.length in 2..100) { Strings.get("profile_name_invalid", lang) }
                                    require(cleanUsername.matches(Regex("[A-Za-z0-9_.-]{2,32}"))) { Strings.get("profile_username_invalid", lang) }
                                    require(cleanRegion.isNotEmpty()) { Strings.get("profile_region_required", lang) }
                                    FirebaseFunctions.getInstance().getHttpsCallable("saveProfileDetails").call(mapOf("displayName" to cleanName, "username" to cleanUsername, "region" to cleanRegion, "bio" to cleanBio)).await()
                                    account.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()).await()
                                    viewModel.repository.setCurrentUser(user!!.copy(displayName = cleanName, username = cleanUsername, region = cleanRegion, bio = cleanBio))
                                }
                                result.onFailure { profileError = it.message ?: Strings.get("profile_save_error", lang) }.onSuccess { viewModel.showStatus(Strings.get("profile_saved", lang)) }
                                profileBusy = false
                            }
                        }, enabled = !profileBusy && name.trim().length in 2..100 && username.trim().matches(Regex("[A-Za-z0-9_.-]{2,32}")) && region.trim().isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                            Text(if (profileBusy) Strings.get("common_saving", lang) else Strings.get("profile_save", lang))
                        }
                    }
                }
            }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (pendingSyncCount + uploadingSyncCount + failedSyncCount == 0) Icon(Icons.Default.CloudDone, contentDescription = null) else Icon(Icons.Default.CloudOff, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(Strings.get("sync_title", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            if (pendingSyncCount + uploadingSyncCount + failedSyncCount == 0) Strings.get("sync_all_done", lang)
                            else Strings.get("sync_waiting", lang).replace("{pending}", pendingSyncCount.toString()).replace("{uploading}", uploadingSyncCount.toString()).replace("{failed}", failedSyncCount.toString()),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (failedSyncCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(Strings.get("sync_synced_count", lang).replace("{count}", syncedCount.toString()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Strings.get("sync_retention", lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = { viewModel.openSyncCenter(com.example.ui.viewmodel.AppScreen.PROFILE) }, modifier = Modifier.fillMaxWidth()) { Text(Strings.get("sync_center_open", lang)) }
                        TextButton(onClick = { viewModel.retrySync() }) { Text(Strings.get("sync_retry", lang)) }
                    }
                }
            }
            items(operations.filter { it.state != "SYNCED" }.take(10), key = { it.key }) { operation ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        val stateLabel = Strings.get("sync_state_${operation.state.lowercase()}", lang).let { if (it.startsWith("sync_state_")) operation.state else it }
                        Text(Strings.get("sync_operation", lang).replace("{collection}", operation.collection).replace("{state}", stateLabel), style = MaterialTheme.typography.labelMedium)
                        if (operation.error.isNotBlank()) Text(operation.error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        if (operation.state == "NEEDS_USER_ACTION") {
                            Text(Strings.get("sync_needs_action_note", lang), style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { viewModel.retrySyncOperation(operation.key) }) { Text(Strings.get("sync_retry_after_fix", lang)) }
                        }
                    }
                }
            }
            item { OutlinedButton(onClick = { confirmWithdrawal = true }, modifier = Modifier.fillMaxWidth()) { Text(Strings.get("profile_withdraw", lang)) } }
            item { TextButton(onClick = { confirmSignOut = true }, modifier = Modifier.fillMaxWidth()) { Text(Strings.get("common_signout", lang)) } }
        }
    }

    if (confirmSignOut) {
        // Every contribution not yet accepted by the server; these stay on the device.
        val waitingUploads = operations.count { it.state in setOf("PENDING", "QUEUED", "UPLOADING", "FAILED", "NEEDS_USER_ACTION") }
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(Strings.get("signout_title", lang)) },
            text = {
                Text(
                    if (waitingUploads > 0) Strings.get("signout_pending", lang).replace("{count}", waitingUploads.toString())
                    else Strings.get("signout_message", lang)
                )
            },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; viewModel.signOut() }) { Text(Strings.get("common_signout", lang)) } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text(Strings.get("common_cancel", lang)) } }
        )
    }

    if (confirmWithdrawal) {
        AlertDialog(onDismissRequest = { confirmWithdrawal = false }, title = { Text(Strings.get("profile_withdraw_title", lang)) }, text = { Text(Strings.get("profile_withdraw_desc", lang)) }, confirmButton = { TextButton(onClick = { confirmWithdrawal = false; viewModel.withdrawConsent("ALL_USER_RECORDS", user!!.id) }) { Text(Strings.get("common_withdraw", lang)) } }, dismissButton = { TextButton(onClick = { confirmWithdrawal = false }) { Text(Strings.get("common_cancel", lang)) } })
    }

    if (user != null && mustChangePassword) {
        AlertDialog(onDismissRequest = { }, title = { Text(Strings.get("password_title", lang)) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(Strings.get("password_admin_note", lang))
                OutlinedTextField(newPassword, { newPassword = it }, label = { Text(Strings.get("password_new", lang)) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), enabled = !passwordChangeBusy)
                OutlinedTextField(confirmPassword, { confirmPassword = it }, label = { Text(Strings.get("password_confirm", lang)) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), enabled = !passwordChangeBusy)
                if (passwordChangeError != null) Text(passwordChangeError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Text(Strings.get("password_hint", lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }, confirmButton = { TextButton(enabled = !passwordChangeBusy && newPassword.length >= 12 && newPassword == confirmPassword, onClick = {
            passwordChangeBusy = true
            passwordChangeError = null
            scope.launch {
                val result = runCatching {
                    val account = FirebaseAuth.getInstance().currentUser ?: error(Strings.get("profile_signed_out", lang))
                    account.updatePassword(newPassword).await()
                    RbacRemoteService().completeManagedPasswordChange().getOrThrow()
                }
                result.onSuccess { mustChangePassword = false; newPassword = ""; confirmPassword = "" }
                    .onFailure { error -> passwordChangeError = error.message ?: Strings.get("password_error", lang) }
                passwordChangeBusy = false
            }
        }) { Text(if (passwordChangeBusy) Strings.get("common_saving", lang) else Strings.get("password_change", lang)) } }, dismissButton = { TextButton(onClick = { viewModel.signOut() }, enabled = !passwordChangeBusy) { Text(Strings.get("common_signout", lang)) } })
    }
}

