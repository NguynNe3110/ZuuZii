package com.uzuu.shipgoal

import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.domain.repository.*
import com.uzuu.shipgoal.domain.usecase.*
import com.uzuu.shipgoal.presentation.entry.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FeatureStateTest {
    @Test fun calculatorRestoresOnlyTheCurrentSession() {
        val vm = EntryViewModel()
        val session = EntryUiEvent.Open("first", null, true)
        vm.onEvent(session)
        vm.onEvent(EntryUiEvent.Save)
        assertNotNull(vm.uiState.value.error)
        vm.onEvent(EntryUiEvent.SelectCategory("Giao hàng"))
        vm.onEvent(EntryUiEvent.TypeDigits("47000"))
        vm.onEvent(EntryUiEvent.Calculate(true))
        vm.onEvent(EntryUiEvent.TypeDigits("1000"))
        vm.onEvent(session)
        val row = (vm.onEvent(EntryUiEvent.Save) as EntryResult.Save).entry
        assertEquals(48000L, row.amount)
        assertTrue(row.income)
        vm.onEvent(EntryUiEvent.Open("second", null, false))
        assertFalse(vm.uiState.value.incoming)
        assertTrue(vm.uiState.value.digits.isEmpty())
    }

    @Test fun monthAndOverviewUseTheSameLedger() {
        val day = LocalDate.of(2026, 12, 11)
        val income = MoneyEntry("a", day, "11:20", 48000, true, "Giao hàng", "")
        val expense = MoneyEntry("b", day, "12:30", 15000, false, "Ăn uống", "")
        val ledger = BuildLedgerUseCase()(ShipGoalPersistedData(records = listOf(
            income, expense, expense.copy(id = "c", date = day.plusMonths(1))
        )))
        assertEquals(33000L, ledger.month(YearMonth.from(day)).totals.balance)
        assertEquals(48000L, ledger.report(day, day.plusDays(1), Metric.INCOME).total)
        assertEquals(15000L, ledger.report(day, day.plusDays(1), Metric.SPENDING).total)
        assertEquals(1L, ledger.report(day, day.plusDays(1), Metric.COUNT).total)
    }

    @Test fun previewDoesNotWriteToDiskAndSettingsCanBeAppliedSeparately() = runBlocking {
        val repo = FakeRepository()
        val session = ShipGoalSession(
            LoadShipGoalUseCase(repo), SaveShipGoalUseCase(repo),
            AppearanceUseCase(repo), BuildLedgerUseCase(), this
        )
        yield()
        val base = session.data.value
        val selected = Appearance(theme = "bow", mode = "dark", income = "iris")
        session.changeAppearance(selected)
        session.startPreview()
        session.update { it.copy(orders = emptyList()) }
        assertTrue(session.ledger.value.entries.isEmpty())
        session.applyAppearance()
        yield()
        assertEquals(base, session.data.value)
        assertEquals(0, repo.writes)
        assertEquals(selected, repo.look)
        assertNull(session.draft.value)
        session.update { it.copy(orders = emptyList()) }
        yield()
        assertEquals(1, repo.writes)
        assertTrue(repo.stored.orders.isEmpty())
    }

    private class FakeRepository : ShipGoalRepository, AppearanceRepository {
        var stored = SampleDataProvider.defaultData()
        var look = Appearance()
        var writes = 0
        override suspend fun load() = stored
        override suspend fun save(data: ShipGoalPersistedData) { stored = data; writes++ }
        override suspend fun loadAppearance() = look
        override suspend fun saveAppearance(appearance: Appearance) { look = appearance }
        override fun export(data: ShipGoalPersistedData) = error("Unused")
        override fun decode(raw: String) = error("Unused")
    }
}
