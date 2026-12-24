package com.example.ui.viewmodel

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

/** Maps Firebase Authentication failures to localization keys shown on the sign-in page. */
internal object AuthErrorMapper {
    fun messageKey(error: Throwable): String = when (error) {
        // Must precede FirebaseAuthInvalidCredentialsException, which it extends.
        is FirebaseAuthWeakPasswordException -> "auth_error_weak_password"
        is FirebaseAuthUserCollisionException -> "auth_error_email_in_use"
        is FirebaseAuthInvalidUserException ->
            if (error.errorCode == "ERROR_USER_DISABLED") "auth_error_account_disabled" else "auth_error_invalid_credentials"
        is FirebaseAuthInvalidCredentialsException ->
            if (error.errorCode == "ERROR_INVALID_EMAIL") "auth_invalid_email" else "auth_error_invalid_credentials"
        is FirebaseTooManyRequestsException -> "auth_error_too_many_requests"
        is FirebaseNetworkException -> "auth_error_network"
        else -> "auth_error_generic"
    }
}
