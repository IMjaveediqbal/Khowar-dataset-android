package com.example.data.remote

import com.google.firebase.storage.StorageException

/** Only a confirmed missing object permits a fresh media upload. */
internal object StorageLookupPolicy {
    fun isMissingObject(errorCode: Int): Boolean =
        errorCode == StorageException.ERROR_OBJECT_NOT_FOUND
}
