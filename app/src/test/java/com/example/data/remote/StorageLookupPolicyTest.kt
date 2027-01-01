package com.example.data.remote

import com.google.firebase.storage.StorageException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageLookupPolicyTest {
    @Test
    fun onlyObjectNotFoundIsTreatedAsMissingMedia() {
        assertTrue(StorageLookupPolicy.isMissingObject(StorageException.ERROR_OBJECT_NOT_FOUND))
        assertFalse(StorageLookupPolicy.isMissingObject(StorageException.ERROR_NOT_AUTHORIZED))
        assertFalse(StorageLookupPolicy.isMissingObject(StorageException.ERROR_NOT_AUTHENTICATED))
        assertFalse(StorageLookupPolicy.isMissingObject(StorageException.ERROR_RETRY_LIMIT_EXCEEDED))
    }
}
