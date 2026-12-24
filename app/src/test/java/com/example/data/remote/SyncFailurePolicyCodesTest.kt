package com.example.data.remote

import com.google.firebase.functions.FirebaseFunctionsException
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric because FirebaseFunctionsException.Code needs Android classes to load.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncFailurePolicyCodesTest {
    @Test
    fun permanentCodesAreRealFunctionsCodes() {
        SyncFailurePolicy.PERMANENT_FUNCTIONS_CODES.forEach { name ->
            FirebaseFunctionsException.Code.valueOf(name) // throws on a typo
        }
    }

    @Test
    fun unauthenticatedFromTheRealEnumIsRetried() {
        assertFalse(SyncFailurePolicy.isPermanent(FirebaseFunctionsException.Code.UNAUTHENTICATED.name))
    }
}
