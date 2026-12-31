package com.uzuu.shipgoal

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import com.uzuu.shipgoal.data.local.datasource.ShipGoalLocalDataSource
import com.uzuu.shipgoal.data.mapper.LocalLedger
import com.uzuu.shipgoal.domain.model.ShipGoalPersistedData
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProfileLedgerTest {
    @get:Rule val folder = TemporaryFolder()

    private fun withStore(test: suspend (ShipGoalLocalDataSource) -> Unit) = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            // Android's FileStorage uses renameTo over an existing file, unsupported on Windows.
            // Exercise the real filesystem on Linux CI and the same Preferences edits in memory here.
            val store = if (java.io.File.separatorChar == '\\') object : DataStore<Preferences> {
                override val data = MutableStateFlow(emptyPreferences())
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                    transform(data.value).also { data.value = it }
            } else PreferenceDataStoreFactory.create(scope = scope) {
                folder.root.resolve("test.preferences_pb")
            }
            test(ShipGoalLocalDataSource(store))
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
        }
    }

    private fun ledger(value: Long) = LocalLedger.encode(ShipGoalPersistedData(quickChips = listOf(value)))

    @Test fun guestAndAccountsKeepIndependentRestoreHistory() = withStore { source ->
        source.writeLedger(ledger(123))
        source.openProfile("one", false)
        source.replace(ledger(200), ledger(201))
        source.openProfile(null, false)
        assertEquals(ledger(123), source.ledger())
        assertNull(source.previous())
        source.openProfile("two", false)
        assertNull(source.previous())
        assertNotEquals(ledger(201), source.ledger())
        source.openProfile(null, false)
        source.openProfile("one", false)
        assertEquals(ledger(201), source.ledger())
        assertEquals(ledger(200), source.previous())
    }

    @Test fun explicitMoveClearsGuestAndCannotOverwriteAnExistingProfile() = withStore { source ->
        source.replace(ledger(100), ledger(101))
        source.openProfile("one", true)
        assertEquals(ledger(101), source.ledger())
        assertEquals(ledger(100), source.previous())
        source.openProfile(null, false)
        assertNull(source.previous())
        assertNotEquals(ledger(101), source.ledger())
        source.writeLedger(ledger(102))
        assertTrue(runCatching { source.openProfile("one", true) }.isFailure)
        assertEquals(ledger(102), source.ledger())
        source.openProfile("one", false)
        assertEquals(ledger(101), source.ledger())
    }

    @Test fun invalidGuestDoesNotPartiallyMove() = withStore { source ->
        source.writeLedger("invalid")
        assertTrue(runCatching { source.openProfile("one", true) }.isFailure)
        assertEquals("invalid", source.ledger())
        assertFalse(source.exists("one"))
    }
}
