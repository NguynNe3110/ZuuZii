package com.uzuu.shipgoal

import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.domain.repository.*
import com.uzuu.shipgoal.domain.usecase.*
import com.uzuu.shipgoal.presentation.entry.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class SessionWriteTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
    private val transactions = UpdateTransactionUseCase()
    private val first = DeliveryOrder("one", 519999, "Đơn", "10:00").asEntry()
    private val last = first.copy(id = "two", amount = 1)
    private var disk = ShipGoalPersistedData(goalSettings = GoalSettings(mode = GoalMode.FIXED, fixedAmount = 520000))
    private var fail = false
    private var gate: CompletableDeferred<Unit>? = null
    private var attempts = 0
    private val repo = object : ShipGoalRepository, AppearanceRepository {
        override suspend fun load() = disk
        override suspend fun save(data: ShipGoalPersistedData) {
            attempts++
            gate?.await()
            if (fail) throw IOException()
            disk = data
        }
        override fun export(data: ShipGoalPersistedData) = error("unused")
        override fun decode(raw: String) = error("unused")
        override suspend fun loadAppearance() = Appearance()
        override suspend fun saveAppearance(appearance: Appearance) = Unit
    }
    private fun newSession() = ShipGoalSession(LoadShipGoalUseCase(repo), SaveShipGoalUseCase(repo),
        AppearanceUseCase(repo), BuildLedgerUseCase(), scope)
    private val session = newSession()
    private val retries = mutableListOf<() -> Unit>()
    init {
        scope.launch { session.failures.filterIsInstance<SaveFailure.Ledger>().collect { retries.add(it.retry) } }
    }
    @After fun close() = scope.cancel()

    @Test fun serializedChangesReadOnlySuccessfulPredecessors() {
        gate = CompletableDeferred()
        session.update { transactions(it, first) }
        session.update { transactions(it, last) }
        assertEquals(1, attempts)
        assertTrue(session.data.value.entries().isEmpty())
        assertTrue(session.ledger.value.entries.isEmpty())
        gate!!.complete(Unit)
        assertEquals(2, attempts)
        assertEquals(disk, session.data.value)
        assertEquals(520000L, session.ledger.value.entries.sumOf { it.amount })
    }

    @Test fun failedOperationsHaveSeparateSingleUseRetries() {
        var successes = 0
        fail = true
        session.update(onSaved = { successes++ }) { transactions(it, first) }
        session.update { transactions(it, last) }
        assertEquals(0, successes)
        assertEquals(2, retries.size)
        assertTrue(session.data.value.entries().isEmpty())
        fail = false
        session.update { it.copy(quickChips = listOf(456L)) }
        assertTrue(disk.entries().isEmpty())
        session.startPreview()
        session.update { it.copy(quickChips = listOf(999L)) }
        retries.first()()
        assertTrue(disk.entries().isEmpty())
        session.endPreview()
        repeat(2) { retries.first()() }
        assertEquals(1, successes)
        assertEquals(listOf(456L), disk.quickChips)
        assertEquals(first.id, disk.entries().single().id)
    }

    @Test fun previewDuringWriteCannotOverwriteCommit() {
        gate = CompletableDeferred()
        session.update { transactions(it, first) }
        session.startPreview()
        session.update { transactions(it, last) }
        gate!!.complete(Unit)
        assertEquals(last.id, session.data.value.entries().single().id)
        session.endPreview()
        assertEquals(first.id, session.data.value.entries().single().id)
        assertEquals(1, attempts)
    }

    @Test fun AT05_onlyCommittedCrossingCelebratesAndUndoChecksRevision() {
        var signals = 0
        scope.launch { session.celebrations.collect { signals++ } }
        session.update(addedOrderId = first.id) { transactions(it, first) }
        fail = true
        session.update(addedOrderId = last.id) { transactions(it, last) }
        assertEquals(0, signals)
        assertEquals(99, CalculateGoalUseCase()(session.data.value).pct)
        fail = false
        repeat(2) { retries.single()() }
        session.update(addedOrderId = last.id) { transactions(it, last) }
        assertEquals(1, signals)
        val reopened = newSession()
        scope.launch { reopened.celebrations.collect { signals++ } }
        reopened.refreshDay()
        assertEquals(1, signals)
        assertEquals(100, CalculateGoalUseCase()(reopened.data.value).pct)
        session.update { transactions.removeIfCurrent(it, last) }
        assertEquals(1L, CalculateGoalUseCase()(disk).remaining)
        session.update { transactions.restoreIfAbsent(it, last) }
        session.update { transactions.removeIfCurrent(it, last) }
        assertEquals(2, disk.orders.single { it.id == last.id }.revision)
        session.update { transactions(it, last.copy(amount = 99)) }
        session.update { transactions.removeIfCurrent(it, last) }
        session.update { transactions.restoreIfAbsent(it, last) }
        assertEquals(99L, disk.orders.single { it.id == last.id }.amount)
        assertEquals(1, signals)
    }

    @Test fun AT03_failedSaveKeepsFormAndRetryUsesEditedDraft() {
        val vm = EntryViewModel()
        val open = EntryUiEvent.Open("stable", null, false)
        listOf(open, EntryUiEvent.TypeDigits("35000"), EntryUiEvent.SelectWallet("bank"),
            EntryUiEvent.SelectCategory("Ăn")).forEach { vm.onEvent(it) }
        var closed = false
        var error = false
        fun submit() {
            val row = (vm.onEvent(EntryUiEvent.Save) as EntryResult.Save).entry
            session.update(onSaved = { closed = true }, onFailure = { error = true }) { transactions(it, row) }
        }
        fail = true
        submit()
        assertTrue(error)
        assertFalse(closed)
        assertTrue(retries.isEmpty())
        assertTrue(session.ledger.value.entries.isEmpty())
        vm.onEvent(open)
        assertEquals("35000", vm.uiState.value.digits)
        assertEquals("bank", vm.uiState.value.walletId)
        vm.onEvent(EntryUiEvent.EditNote("Sửa sau lỗi"))
        fail = false
        repeat(2) { submit() }
        assertTrue(closed)
        assertEquals(2, attempts)
        assertEquals("Sửa sau lỗi", disk.entries().single().note)
    }

    @Test fun previousProfileRetryCannotWriteToCurrentAccount() = runBlocking {
        fail = true
        session.update { transactions(it, first) }
        fail = false
        session.replaceLedger(session.data.value, "account") { ShipGoalPersistedData() }
        retries.single()()
        assertEquals(1, attempts)
        assertTrue(session.data.value.entries().isEmpty())
    }

    @Test fun failedSwitchPreservesCurrentSessionAndStaleRestoreIsRejected() = runBlocking {
        val before = session.data.value
        assertTrue(runCatching {
            session.replaceLedger(before, "account") { throw IOException() }
        }.isFailure)
        assertNull(session.account.value)
        assertEquals(SessionStatus.Ready, session.status.value)
        session.update { transactions(it, first) }
        assertTrue(runCatching { session.replaceLedger(before, null) { before } }.isFailure)
        assertEquals(first.id, session.data.value.entries().single().id)
    }
}
