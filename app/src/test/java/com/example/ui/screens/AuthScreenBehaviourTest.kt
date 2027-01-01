package com.example.ui.screens

import android.app.Application
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.Strings
import com.example.ui.theme.KhowarDatasetTheme
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.AuthMode
import com.example.ui.viewmodel.KhowarViewModel
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Behaviour of the sign-in / sign-up page without a Firebase project, which is also what a
 * build without google-services.json does. Real account creation is not covered here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthScreenBehaviourTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var viewModel: KhowarViewModel

    private fun text(key: String) = Strings.get(key, AppLanguage.ENGLISH)
    private fun field(labelKey: String) = compose.onNode(hasSetTextAction() and hasText(text(labelKey)))
    private fun button(labelKey: String): SemanticsNodeInteraction =
        compose.onAllNodesWithText(text(labelKey)).filterToOne(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))

    @Before fun setUp() {
        viewModel = KhowarViewModel(ApplicationProvider.getApplicationContext<Application>())
    }

    private fun show(mode: AuthMode) {
        viewModel.navigateTo(AppScreen.PROFILE)
        viewModel.openAuth(mode)
        compose.setContent { KhowarDatasetTheme { AuthScreen(viewModel = viewModel) } }
        compose.waitForIdle()
    }

    @Test
    fun noValidationErrorsBeforeTheFirstSubmit() {
        show(AuthMode.SIGN_UP)
        compose.onAllNodesWithText(text("auth_invalid_email")).assertCountEquals(0)
        compose.onAllNodesWithText(text("auth_name_rule")).assertCountEquals(0)
    }

    @Test
    fun signUpExplainsEveryInvalidField() {
        show(AuthMode.SIGN_UP)
        field("common_email").performTextInput("not-an-email")
        field("common_password").performTextInput("short")
        field("auth_confirm_password").performTextInput("different")
        button("profile_create_account").performScrollTo().performClick()

        compose.onNodeWithText(text("auth_name_rule")).assertExists()
        compose.onNodeWithText(text("auth_invalid_email")).assertExists()
        compose.onNodeWithText(text("auth_password_mismatch")).assertExists()
        // Nothing was sent: the form stopped at validation.
        assertEquals(null, viewModel.authMessage.value)
    }

    @Test
    fun validSignInWithoutFirebaseExplainsThatSignInIsUnavailable() {
        show(AuthMode.SIGN_IN)
        field("common_email").performTextInput("reader@example.org")
        field("common_password").performTextInput("any-password")
        button("contribute_signin").performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals("auth_error_not_configured", viewModel.authMessage.value?.key)
        compose.onNodeWithText(text("auth_error_not_configured")).assertExists()
    }

    @Test
    fun forgotPasswordWithoutAnEmailAsksForOne() {
        show(AuthMode.SIGN_IN)
        compose.onNodeWithText(text("auth_forgot_password")).performScrollTo().performClick()
        compose.onNodeWithText(text("auth_reset_need_email")).assertExists()
    }

    @Test
    fun switchingToSignUpAddsNameAndConfirmFields() {
        show(AuthMode.SIGN_IN)
        compose.onAllNodes(hasSetTextAction() and hasText(text("profile_display_name"))).assertCountEquals(0)

        compose.onAllNodesWithText(text("profile_create_account"))
            .filterToOne(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()

        assertEquals(AuthMode.SIGN_UP, viewModel.authMode.value)
        field("profile_display_name").assertExists()
        field("auth_confirm_password").assertExists()
    }

    @Test
    fun backReturnsToTheScreenThatOpenedSignIn() {
        show(AuthMode.SIGN_IN)
        compose.onNodeWithContentDescription(text("auth_back")).performClick()
        assertEquals(AppScreen.PROFILE, viewModel.currentScreen.value)
    }
}
