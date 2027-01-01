package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RecordStatus
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.Strings
import com.example.security.RbacPermission
import com.example.security.RbacPolicy
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.KhowarViewModel

@Composable
fun AppHeader(
    viewModel: KhowarViewModel,
    onCommunityClick: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang by viewModel.currentLanguage.collectAsState()
    val isDark by viewModel.isDarkTheme.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    var showMenu by remember { mutableStateOf(false) }
    // Draw the header surface behind the transparent system status bar, but
    // inset its contents so the logo and menu never overlap system icons.
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp, modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(AppScreen.HOME) }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
                        .background(Navy800).border(1.dp, TealAccent, RoundedCornerShape(10.dp))
                ) {
                    Icon(Icons.Default.Terrain, contentDescription = null, tint = TealAccent, modifier = Modifier.size(23.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("KHOWAR", fontWeight = FontWeight.Black, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface, letterSpacing = 0.7.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("DATASET", fontWeight = FontWeight.Black, fontSize = 16.sp, color = TealAccent, letterSpacing = 0.7.sp)
                }
            }
            Box {
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.Menu, contentDescription = Strings.get("header_open_menu", lang), tint = MaterialTheme.colorScheme.onSurface)
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    Text(
                        Strings.get("header_language", lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    AppLanguage.values().forEach { language ->
                        DropdownMenuItem(
                            text = { Text(language.nativeName + " (" + language.displayName + ")") },
                            leadingIcon = { if (language == lang) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = { viewModel.setLanguage(language); showMenu = false }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(Strings.get(if (isDark) "header_light_theme" else "header_dark_theme", lang)) },
                        leadingIcon = { Icon(if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode, contentDescription = null) },
                        onClick = { viewModel.toggleDarkTheme(); showMenu = false }
                    )
                    HorizontalDivider()
                    if (currentUser == null) {
                        DropdownMenuItem(
                            text = { Text("Sign in") },
                            leadingIcon = { Icon(Icons.Default.Login, contentDescription = null) },
                            onClick = { showMenu = false; viewModel.openAuth() }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("My Profile") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            onClick = { showMenu = false; onNavigate(AppScreen.PROFILE) }
                        )
                        DropdownMenuItem(
                            text = { Text("Sign out") },
                            leadingIcon = { Icon(Icons.Default.Logout, contentDescription = null) },
                            onClick = { showMenu = false; viewModel.signOut() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(Strings.get("nav_community", lang)) },
                        leadingIcon = { Icon(Icons.Default.Groups, contentDescription = null) },
                        onClick = { showMenu = false; onCommunityClick() }
                    )
                    DropdownMenuItem(
                        text = { Text(Strings.get("profile_menu_about", lang)) },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                        onClick = { showMenu = false; viewModel.openAbout() }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(Strings.get("nav_stats", lang)) },
                        leadingIcon = { Icon(Icons.Default.BarChart, contentDescription = null) },
                        onClick = { showMenu = false; onNavigate(AppScreen.STATS) }
                    )
                    DropdownMenuItem(
                        text = { Text(Strings.get("nav_docs", lang)) },
                        leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) },
                        onClick = { showMenu = false; onNavigate(AppScreen.DOCS) }
                    )
                }
            }
            }
        }
    }
}

@Composable
fun AppNavigationBar(currentScreen: AppScreen, onNavigate: (AppScreen) -> Unit, lang: AppLanguage, reviewQueueCount: Int, role: com.example.data.model.UserRole?) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp) {
        // Keep primary navigation predictable. Privileged workspaces remain reachable
        // from authorized contextual entry points and are still guarded by MainActivity.
        val items = listOf(
            Triple(AppScreen.HOME, Strings.get("nav_home", lang), Icons.Default.Home),
            Triple(AppScreen.EXPLORE, Strings.get("nav_explore", lang), Icons.Default.Search),
            Triple(AppScreen.CONTRIBUTE, Strings.get("nav_contribute", lang), Icons.Default.AddCircleOutline),
            Triple(AppScreen.PROFILE, Strings.get("nav_profile", lang), Icons.Default.Person)
        )
        items.forEach { (screen, label, icon) ->
            val selected = currentScreen == screen || (screen == AppScreen.CONTRIBUTE && currentScreen == AppScreen.CONTRIBUTE_FORM)
            NavigationBarItem(selected = selected, onClick = { onNavigate(screen) }, icon = {
                BadgedBox(badge = { if (screen == AppScreen.PROFILE && reviewQueueCount > 0 && RbacPolicy.can(role, RbacPermission.VALIDATE_COMMUNITY)) Badge(containerColor = MaterialTheme.colorScheme.tertiary) { Text(reviewQueueCount.toString(), color = MaterialTheme.colorScheme.onTertiary, fontWeight = FontWeight.Bold) } }) {
                    Icon(icon, contentDescription = label, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }, label = { Text(label, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, maxLines = 1) }, colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.secondaryContainer))
        }
    }
}

@Composable
fun EmptyStateView(title: String, subtitle: String, icon: ImageVector = Icons.Outlined.Inbox, actionText: String? = null, onAction: (() -> Unit)? = null) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(32.dp)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
                Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (actionText != null && onAction != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Button(onClick = onAction, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary), shape = RoundedCornerShape(8.dp)) { Text(actionText, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun StatusBadge(status: RecordStatus, lang: AppLanguage = AppLanguage.ENGLISH) {
    // Use theme-owned foreground/background pairs so every status remains legible
    // in both light and dark mode without screen-specific accent colors.
    val colors = MaterialTheme.colorScheme
    val (bgColor, textColor, labelKey) = when (status) {
        RecordStatus.APPROVED -> Triple(colors.secondaryContainer, colors.onSecondaryContainer, "status_approved")
        RecordStatus.SUBMITTED -> Triple(colors.tertiaryContainer, colors.onTertiaryContainer, "status_submitted")
        RecordStatus.UNDER_REVIEW -> Triple(colors.primaryContainer, colors.onPrimaryContainer, "status_under_review")
        RecordStatus.REJECTED -> Triple(colors.errorContainer, colors.onErrorContainer, "status_rejected")
        RecordStatus.CHANGES_REQUESTED -> Triple(colors.surfaceVariant, colors.onSurfaceVariant, "status_changes_requested")
        RecordStatus.DRAFT -> Triple(colors.surfaceVariant, colors.onSurfaceVariant, "status_draft")
        RecordStatus.ARCHIVED -> Triple(colors.surfaceVariant, colors.onSurfaceVariant, "status_archived")
    }
    Surface(color = bgColor, shape = RoundedCornerShape(8.dp), modifier = Modifier.padding(2.dp)) {
        Text(
            text = Strings.get(labelKey, lang),
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun StatMetricBox(number: String, label: String, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)), modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(text = number, fontSize = 20.sp, fontWeight = FontWeight.Black, color = color)
                Icon(icon, contentDescription = null, tint = color.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
        }
    }
}
