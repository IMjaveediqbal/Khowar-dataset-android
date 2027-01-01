package com.example.ui.screens

import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.Strings
import com.example.ui.theme.KdaShapes
import com.example.ui.theme.KdaSpacing
import com.example.ui.theme.Navy700
import com.example.ui.theme.Navy900
import com.example.ui.theme.TealAccent
import com.example.ui.viewmodel.AuthMode
import com.example.ui.viewmodel.KhowarViewModel

/** Contributor sign-in and sign-up. Administrative sign-in lives in the separate Admin Panel. */
@Composable
fun AuthScreen(viewModel: KhowarViewModel, modifier: Modifier = Modifier) {
    val lang by viewModel.currentLanguage.collectAsState()
    val mode by viewModel.authMode.collectAsState()
    val busy by viewModel.authBusy.collectAsState()
    val message by viewModel.authMessage.collectAsState()
    val user by viewModel.currentUser.collectAsState()
    val isSignUp = mode == AuthMode.SIGN_UP

    // Already signed in (or sign-in just completed through another path): leave the page.
    LaunchedEffect(user?.id) { if (user != null) viewModel.closeAuth() }

    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    // Passwords are deliberately not saveable so they never enter the saved-state bundle.
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    // Validation messages appear only after the first submit attempt in this mode.
    var attempted by rememberSaveable(mode) { mutableStateOf(false) }
    var resetNeedsEmail by remember(mode) { mutableStateOf(false) }

    val emailValid = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val nameValid = name.trim().length >= 2
    val passwordValid = if (isSignUp) password.length >= 8 else password.isNotEmpty()
    val confirmValid = !isSignUp || confirmPassword == password
    val formValid = emailValid && passwordValid && confirmValid && (!isSignUp || nameValid)

    val focus = LocalFocusManager.current
    fun submit() {
        attempted = true
        resetNeedsEmail = false
        if (!formValid || busy) return
        focus.clearFocus()
        viewModel.authenticate(email.trim(), password, isSignUp, name.trim())
    }

    // Surface supplies the background and its content color, so text and icons stay
    // legible in dark mode wherever the page is hosted.
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = KdaSpacing.screenHorizontal, vertical = KdaSpacing.screenVertical),
            verticalArrangement = Arrangement.spacedBy(KdaSpacing.lg)
        ) {
            IconButton(onClick = { viewModel.closeAuth() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = Strings.get("auth_back", lang))
            }

            AuthBrandPanel(lang)

            AuthModeToggle(
                isSignUp = isSignUp,
                signInLabel = Strings.get("contribute_signin", lang),
                signUpLabel = Strings.get("profile_create_account", lang),
                onSelect = { viewModel.setAuthMode(it) }
            )

            Column(verticalArrangement = Arrangement.spacedBy(KdaSpacing.xs)) {
                Text(
                    Strings.get(if (isSignUp) "auth_signup_title" else "auth_signin_title", lang),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    Strings.get(if (isSignUp) "auth_signup_subtitle" else "auth_signin_subtitle", lang),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isSignUp) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text(Strings.get("profile_display_name", lang)) },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    isError = attempted && !nameValid,
                    supportingText = if (attempted && !nameValid) { { Text(Strings.get("auth_name_rule", lang)) } } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                    shape = KdaShapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it.trim().take(254); resetNeedsEmail = false },
                label = { Text(Strings.get("common_email", lang)) },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                isError = (attempted || resetNeedsEmail) && !emailValid,
                supportingText = if ((attempted || resetNeedsEmail) && !emailValid) { { Text(Strings.get("auth_invalid_email", lang)) } } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                shape = KdaShapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(Strings.get("common_password", lang)) },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = Strings.get(if (showPassword) "auth_hide_password" else "auth_show_password", lang)
                        )
                    }
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                isError = attempted && !passwordValid,
                supportingText = if (isSignUp) { { Text(Strings.get("auth_password_rule", lang)) } } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (isSignUp) ImeAction.Next else ImeAction.Done),
                keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }, onDone = { submit() }),
                shape = KdaShapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            if (isSignUp) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text(Strings.get("auth_confirm_password", lang)) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    isError = attempted && !confirmValid,
                    supportingText = if (attempted && !confirmValid) { { Text(Strings.get("auth_password_mismatch", lang)) } } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    shape = KdaShapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                TextButton(
                    onClick = {
                        if (emailValid) viewModel.sendPasswordReset(email) else resetNeedsEmail = true
                    },
                    enabled = !busy,
                    modifier = Modifier.align(Alignment.End)
                ) { Text(Strings.get("auth_forgot_password", lang)) }
            }

            if (resetNeedsEmail && !emailValid) {
                AuthMessageBanner(Strings.get("auth_reset_need_email", lang), isError = false)
            } else {
                message?.let { AuthMessageBanner(Strings.get(it.key, lang), it.isError) }
            }

            Button(
                onClick = { submit() },
                enabled = !busy,
                shape = KdaShapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                } else {
                    Text(
                        Strings.get(if (isSignUp) "profile_create_account" else "contribute_signin", lang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (isSignUp) {
                Text(
                    Strings.get("auth_signup_note", lang),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TextButton(
                onClick = { viewModel.setAuthMode(if (isSignUp) AuthMode.SIGN_IN else AuthMode.SIGN_UP) },
                enabled = !busy,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(Strings.get(if (isSignUp) "profile_already_signin" else "profile_new_account", lang), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun AuthBrandPanel(lang: AppLanguage) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KdaShapes.extraLarge)
            .background(Brush.linearGradient(listOf(Navy900, Navy700, TealAccent.copy(alpha = 0.88f))))
            .padding(KdaSpacing.xl),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(KdaSpacing.md))
        Column {
            Text(Strings.get("app_title", lang), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(Strings.get("app_motto", lang), color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AuthModeToggle(isSignUp: Boolean, signInLabel: String, signUpLabel: String, onSelect: (AuthMode) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = KdaShapes.pill, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(KdaSpacing.xs).selectableGroup()) {
            AuthModeSegment(signInLabel, isSelected = !isSignUp, modifier = Modifier.weight(1f)) { onSelect(AuthMode.SIGN_IN) }
            AuthModeSegment(signUpLabel, isSelected = isSignUp, modifier = Modifier.weight(1f)) { onSelect(AuthMode.SIGN_UP) }
        }
    }
}

@Composable
private fun AuthModeSegment(label: String, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(KdaShapes.pill)
            .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .selectable(selected = isSelected, onClick = onClick, role = Role.Tab)
            .heightIn(min = 44.dp)
            .padding(horizontal = KdaSpacing.sm, vertical = KdaSpacing.sm),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AuthMessageBanner(text: String, isError: Boolean) {
    Surface(
        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        shape = KdaShapes.medium,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(Modifier.padding(KdaSpacing.md), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (isError) Icons.Default.ErrorOutline else Icons.Default.MarkEmailRead, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(KdaSpacing.sm))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
