package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.security.RbacPolicy
import com.example.security.RbacPermission
import com.example.community.CommunityScreen
import com.example.community.CommunityUiState
import com.example.ui.components.AppHeader
import com.example.ui.components.AppNavigationBar
import com.example.ui.screens.*
import com.example.ui.theme.KhowarDatasetTheme
import com.example.ui.i18n.Strings
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.KhowarViewModel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
private fun RbacDeniedScreen(title: String, message: String) {
    Box(Modifier.fillMaxSize()) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
            ) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
                Text(message, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: KhowarViewModel = viewModel()
            val isDark by viewModel.isDarkTheme.collectAsState()
            val currentScreen by viewModel.currentScreen.collectAsState()
            val currentLanguage by viewModel.currentLanguage.collectAsState()
            val statusMessage by viewModel.statusMessage.collectAsState()
            val currentUser by viewModel.currentUser.collectAsState()
            val communityOpen by CommunityUiState.open.collectAsState()
            val managedPasswordRequired by produceState(initialValue = false, key1 = currentUser?.id) {
                val uid = currentUser?.id
                value = if (uid == null) false else runCatching {
                    FirebaseFirestore.getInstance().collection("users").document(uid).get().await().getBoolean("mustChangePassword") == true
                }.getOrDefault(false)
            }

            val lexiconQueue by viewModel.lexiconQueue.collectAsState()
            val sentenceQueue by viewModel.sentenceQueue.collectAsState()
            val speechQueue by viewModel.speechQueue.collectAsState()
            val storyQueue by viewModel.storyQueue.collectAsState()
            val knowledgeQueue by viewModel.knowledgeQueue.collectAsState()
            val imageQueue by viewModel.imageQueue.collectAsState()
            val totalQueueCount = lexiconQueue.size + sentenceQueue.size + speechQueue.size + storyQueue.size + knowledgeQueue.size + imageQueue.size
            val formState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            val role = currentUser?.role
            val snackbarHostState = remember { SnackbarHostState() }
            val coroutineScope = rememberCoroutineScope()

            LaunchedEffect(statusMessage) {
                statusMessage?.let { msg ->
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearStatusMessage()
                    }
                }
            }
            LaunchedEffect(managedPasswordRequired) {
                if (managedPasswordRequired) viewModel.navigateTo(AppScreen.PROFILE)
            }
            fun navigateWithRbac(target: AppScreen) {
                if (managedPasswordRequired && target != AppScreen.PROFILE) {
                    coroutineScope.launch { snackbarHostState.showSnackbar("Change your temporary password before using the platform.") }
                    viewModel.navigateTo(AppScreen.PROFILE)
                    return
                }
                val allowed = when (target) {
                    // Signed-out users may open Contribute: it shows the sign-in prompt, not the workspace.
                    AppScreen.CONTRIBUTE, AppScreen.CONTRIBUTE_FORM -> currentUser == null || RbacPolicy.can(role, RbacPermission.CONTRIBUTE_DATA)
                    AppScreen.VALIDATE -> RbacPolicy.can(role, RbacPermission.VALIDATE_COMMUNITY)
                    AppScreen.RESEARCH -> RbacPolicy.can(role, RbacPermission.ACCESS_RESEARCH_HUB)
                    else -> true
                }
                if (allowed) viewModel.navigateTo(target)
                else coroutineScope.launch { snackbarHostState.showSnackbar("Your role does not have access to this workspace.") }
            }

            BackHandler(enabled = currentScreen == AppScreen.CONTRIBUTE_FORM) {
                viewModel.navigateTo(AppScreen.CONTRIBUTE)
            }
            BackHandler(enabled = currentScreen == AppScreen.SYNC_CENTER) {
                viewModel.closeSyncCenter()
            }
            BackHandler(enabled = currentScreen == AppScreen.AUTH) {
                viewModel.closeAuth()
            }
            // The sign-in page is full screen: no header, bottom navigation or Community button.
            val showChrome = currentScreen != AppScreen.AUTH

            CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides if (currentLanguage.isRtl) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr) {
                KhowarDatasetTheme(darkTheme = isDark) {
                    Box(Modifier.fillMaxSize()) {
                        Scaffold(
                            topBar = { if (showChrome) AppHeader(viewModel = viewModel) },
                            bottomBar = { if (showChrome) AppNavigationBar(currentScreen = currentScreen, onNavigate = ::navigateWithRbac, lang = currentLanguage, reviewQueueCount = totalQueueCount, role = role) },
                            floatingActionButton = {
                                if (showChrome) ExtendedFloatingActionButton(
                                    onClick = {
                                        if (managedPasswordRequired) coroutineScope.launch { snackbarHostState.showSnackbar(Strings.get("community_password_first", currentLanguage)) }
                                        else CommunityUiState.show()
                                    },
                                    icon = { Icon(Icons.Default.Groups, contentDescription = null) },
                                    text = { Text(Strings.get("nav_community", currentLanguage)) }
                                )
                            },
                            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                            modifier = Modifier.fillMaxSize()
                        ) { innerPadding ->
                            Crossfade(targetState = currentScreen, label = "ScreenTransition", modifier = Modifier.padding(innerPadding)) { screen ->
                                when (screen) {
                                    AppScreen.HOME -> HomeScreen(viewModel = viewModel)
                                    AppScreen.EXPLORE -> ExploreScreen(viewModel = viewModel)
                                    // With no signed-in user, ContributeScreen renders only its localized sign-in prompt.
                                    AppScreen.CONTRIBUTE -> if (currentUser == null) ContributeScreen(viewModel = viewModel) else if (RbacPolicy.can(role, RbacPermission.CONTRIBUTE_DATA)) formState.SaveableStateProvider("contribute-hub-${currentUser?.id}") { ContributorHubScreen(viewModel = viewModel) } else RbacDeniedScreen("Contribution restricted", "Your account does not currently have contribution permission.")
                                    AppScreen.CONTRIBUTE_FORM -> if (currentUser == null) ContributeScreen(viewModel = viewModel) else if (RbacPolicy.can(role, RbacPermission.CONTRIBUTE_DATA)) formState.SaveableStateProvider("contribute-form-${currentUser?.id}") { ContributeScreen(viewModel = viewModel) } else RbacDeniedScreen("Contribution restricted", "Your account does not currently have contribution permission.")
                                    AppScreen.VALIDATE -> if (RbacPolicy.can(role, RbacPermission.VALIDATE_COMMUNITY)) ValidateScreen(viewModel = viewModel) else RbacDeniedScreen("Validation restricted", "A Validator, Expert, Admin or Super Admin role is required.")
                                    AppScreen.STATS -> StatsScreen(viewModel = viewModel)
                                    AppScreen.RESEARCH -> if (RbacPolicy.can(role, RbacPermission.ACCESS_RESEARCH_HUB)) ResearcherScreen(viewModel = viewModel) else RbacDeniedScreen("Research workspace restricted", "Researcher, Admin or Super Admin access is required.")
                                    AppScreen.DOCS -> DocsScreen(viewModel = viewModel)
                                    AppScreen.PROFILE -> ProfileScreen(viewModel = viewModel)
                                    AppScreen.SYNC_CENTER -> SyncCenterScreen(viewModel = viewModel)
                                    AppScreen.AUTH -> AuthScreen(viewModel = viewModel)
                                }
                            }
                        }
                        if (communityOpen && !managedPasswordRequired) {
                            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { CommunityScreen(viewModel = viewModel) }
                        }
                    }
                }
            }
        }
    }
}
