package com.example.data.model

/**
 * Stable local identity for an outbox operation.
 *
 * UID is part of the primary key so two signed-in contributors can safely
 * queue records that happen to share the same collection and record ID.
 */
object OutboxIdentity {
    fun key(ownerUid: String, collection: String, recordId: String): String {
        require(ownerUid.isNotBlank()) { "ownerUid must not be blank" }
        require(collection.isNotBlank()) { "collection must not be blank" }
        require(recordId.isNotBlank()) { "recordId must not be blank" }
        return "$ownerUid/$collection/$recordId"
    }
}
