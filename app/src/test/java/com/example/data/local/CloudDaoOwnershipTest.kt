package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CloudOperation
import com.example.data.model.OutboxIdentity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudDaoOwnershipTest {
    private lateinit var database: AppDatabase

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun sameRecordIdForDifferentOwnersKeepsBothOutboxRows() = runBlocking {
        val dao = database.cloudDao()
        val accountAKey = OutboxIdentity.key("user-a", "lexicon", "record-1")
        val accountBKey = OutboxIdentity.key("user-b", "lexicon", "record-1")

        dao.put(CloudOperation(accountAKey, "lexicon", "record-1", "user-a", "{}"))
        dao.put(CloudOperation(accountBKey, "lexicon", "record-1", "user-b", "{}"))

        assertNotNull(dao.get(accountAKey))
        assertNotNull(dao.get(accountBKey))
        assertEquals("user-a", dao.getOwnedRecord("user-a", "lexicon", "record-1")?.ownerUid)
        assertEquals("user-b", dao.getOwnedRecord("user-b", "lexicon", "record-1")?.ownerUid)
    }

    @Test
    fun stateUpdateRequiresMatchingKeyAndOwner() = runBlocking {
        val dao = database.cloudDao()
        val key = OutboxIdentity.key("user-a", "speech", "record-2")
        dao.put(CloudOperation(key, "speech", "record-2", "user-a", "{}"))

        assertEquals(0, dao.updateStateIfOwned(key, "user-b", "SYNCED", ""))
        assertEquals("PENDING", dao.get(key)?.state)

        assertEquals(1, dao.updateStateIfOwned(key, "user-a", "SYNCED", ""))
        assertEquals("SYNCED", dao.get(key)?.state)
    }

    @Test
    fun ownerScopedLookupDoesNotReturnAnotherAccountsOperation() = runBlocking {
        val dao = database.cloudDao()
        val key = OutboxIdentity.key("user-a", "images", "record-3")
        dao.put(CloudOperation(key, "images", "record-3", "user-a", "{}"))

        assertNull(dao.getOwnedRecord("user-b", "images", "record-3"))
    }
}
