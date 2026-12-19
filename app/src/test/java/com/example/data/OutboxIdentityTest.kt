package com.example.data

import com.example.data.model.OutboxIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class OutboxIdentityTest {
    @Test
    fun sameRecordIdForDifferentOwnersProducesDifferentKeys() {
        val accountA = OutboxIdentity.key("user-a", "lexicon", "record-1")
        val accountB = OutboxIdentity.key("user-b", "lexicon", "record-1")

        assertNotEquals(accountA, accountB)
        assertEquals("user-a/lexicon/record-1", accountA)
        assertEquals("user-b/lexicon/record-1", accountB)
    }

    @Test
    fun sameOwnerAndRecordProducesStableKey() {
        assertEquals(
            OutboxIdentity.key("user-a", "speech", "record-2"),
            OutboxIdentity.key("user-a", "speech", "record-2")
        )
    }

    @Test
    fun rejectsBlankIdentityParts() {
        assertThrows(IllegalArgumentException::class.java) {
            OutboxIdentity.key("", "lexicon", "record-1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            OutboxIdentity.key("user-a", " ", "record-1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            OutboxIdentity.key("user-a", "lexicon", "")
        }
    }
}
