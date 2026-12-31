package com.uzuu.shipgoal

import com.uzuu.shipgoal.data.mapper.BackupMapper
import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.domain.repository.ShipGoalRepository
import com.uzuu.shipgoal.domain.usecase.*
import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class LedgerUseCaseTest {
    private val today = LocalDate.of(2026, 10, 23)
    private val amount = MoneyEntry(
        id = "first",
        date = today,
        time = "08:10",
        amount = 37800,
        income = true,
        category = "Giao hàng",
        note = "Buổi sáng",
        order = true
    )
    private val update = UpdateTransactionUseCase()
    private val goal = CalculateGoalUseCase()
    private val empty = ShipGoalPersistedData()

    @Test
    fun dailyIncomeIsCountedOnceAndCanBeEdited() {
        val initial = update(empty, amount, today)
        assertEquals(37800L, goal(initial).earned)
        val edited = update(initial, amount.copy(amount = 25000), today)
        assertEquals(25000L, goal(edited).earned)
        assertEquals(1, edited.entries().size)
        val spend = update(edited, amount.copy(income = false), today)
        assertEquals(0L, goal(spend).earned)
        assertFalse(spend.entries().single().income)
        assertEquals(empty, update.remove(spend, amount.id))
    }

    @Test
    fun previousIncomeRemainsInLedgerWhenDayChanges() {
        val active = update(empty, amount, today)
        val rolled = active.forDay(today.plusDays(1))
        assertEquals(0L, goal(rolled).earned)
        assertEquals(amount, rolled.records.single())
        assertEquals(rolled, rolled.forDay(today.plusDays(1)))
        val backdated = update(active, amount.copy(date = today.minusDays(1)), today)
        assertTrue(backdated.orders.isEmpty())
        assertEquals(1, backdated.records.size)
    }

    @Test
    fun readVersionOneThenRoundTripTransactions() {
        val sample = SampleDataProvider.defaultData()
        val legacy = JSONObject(BackupMapper.encodeJson(sample)).put("schemaVersion", 1)
        legacy.remove("records")
        for (i in sample.orders.indices) legacy.getJSONArray("orders").getJSONObject(i).remove("category")
        val restored = BackupMapper.decodeJson(legacy.toString())
        assertEquals(sample, restored)
        val current = update(restored, amount.copy(income = false), today)
        assertEquals(current, BackupMapper.decodeJson(BackupMapper.encodeJson(current)))
    }

    @Test
    fun invalidImportCannotOverwriteData() {
        val backup = BackupUseCase(object : ShipGoalRepository {
            override suspend fun load() = empty
            override suspend fun save(data: ShipGoalPersistedData) = error("No writes during validation")
            override fun export(data: ShipGoalPersistedData) = BackupMapper.encodeJson(data)
            override fun decode(raw: String) = BackupMapper.decodeJson(raw)
        })
        for (bad in listOf(
            "{}", "[]", """{"schemaVersion":77,"orders":[],"expenses":[]}""",
            backup.export(empty.copy(records = listOf(amount, amount))),
            backup.export(empty.copy(records = listOf(amount.copy(walletId = "missing")))),
            backup.export(empty.copy(records = listOf(amount.copy(amount = 0))))
        )) {
            assertTrue(runCatching { backup.restore(bad) }.isFailure)
        }
    }
}
