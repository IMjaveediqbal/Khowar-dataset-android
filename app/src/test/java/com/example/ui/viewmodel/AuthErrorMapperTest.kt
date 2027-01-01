package com.example.ui.viewmodel

import com.example.account.PasswordSetupIncompleteException
import com.example.account.ProfileSetupException
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.Strings
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric: Firebase exception constructors validate their arguments with Android APIs.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthErrorMapperTest {
    @Test
    fun weakPasswordIsNotReportedAsWrongCredentials() {
        val error = FirebaseAuthWeakPasswordException("ERROR_WEAK_PASSWORD", "weak", "too short")
        assertEquals("auth_error_weak_password", AuthErrorMapper.messageKey(error))
    }

    @Test
    fun credentialAndAccountFailuresMapToFriendlyKeys() {
        assertEquals("auth_error_invalid_credentials", AuthErrorMapper.messageKey(FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", "bad")))
        assertEquals("auth_invalid_email", AuthErrorMapper.messageKey(FirebaseAuthInvalidCredentialsException("ERROR_INVALID_EMAIL", "bad email")))
        assertEquals("auth_error_invalid_credentials", AuthErrorMapper.messageKey(FirebaseAuthInvalidUserException("ERROR_USER_NOT_FOUND", "none")))
        assertEquals("auth_error_account_disabled", AuthErrorMapper.messageKey(FirebaseAuthInvalidUserException("ERROR_USER_DISABLED", "disabled")))
        assertEquals("auth_error_email_in_use", AuthErrorMapper.messageKey(FirebaseAuthUserCollisionException("ERROR_EMAIL_ALREADY_IN_USE", "taken")))
    }

    @Test
    fun transientFailuresMapToRetryableMessages() {
        assertEquals("auth_error_network", AuthErrorMapper.messageKey(FirebaseNetworkException("offline")))
        assertEquals("auth_error_too_many_requests", AuthErrorMapper.messageKey(FirebaseTooManyRequestsException("slow down")))
        assertEquals("auth_error_generic", AuthErrorMapper.messageKey(IllegalStateException("unexpected")))
    }

    @Test
    fun interruptedAccountSetupExplainsHowToContinue() {
        val offline = FirebaseNetworkException("offline")
        assertEquals("auth_error_profile_incomplete", AuthErrorMapper.messageKey(ProfileSetupException(offline)))
        assertEquals("password_setup_incomplete", AuthErrorMapper.passwordChangeKey(PasswordSetupIncompleteException(offline)))
        assertEquals("password_recent_login", AuthErrorMapper.passwordChangeKey(FirebaseAuthRecentLoginRequiredException("ERROR_REQUIRES_RECENT_LOGIN", "old session")))
        assertEquals("auth_error_network", AuthErrorMapper.passwordChangeKey(offline))
        assertEquals("password_error", AuthErrorMapper.passwordChangeKey(IllegalStateException("unexpected")))
    }

    @Test
    fun everyMappedKeyHasAnEnglishString() {
        listOf(
            "auth_error_weak_password", "auth_error_email_in_use", "auth_error_account_disabled",
            "auth_error_invalid_credentials", "auth_invalid_email", "auth_error_too_many_requests",
            "auth_error_network", "auth_error_generic", "auth_error_not_configured", "auth_reset_sent",
            "auth_error_profile_incomplete", "password_setup_incomplete", "password_recent_login", "password_error"
        ).forEach { key -> assertNotEquals(key, key, Strings.get(key, AppLanguage.ENGLISH)) }
    }
}
