package com.uzuu.shipgoal

import com.uzuu.shipgoal.data.mapper.BackupMapper
import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.domain.usecase.UpdatePlanUseCase
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class WorkdayPlanTest {
    private val today = LocalDate.of(2026, 12, 22)
    private val change = UpdatePlanUseCase()
    private val original = SampleDataProvider.defaultData()
    private fun target(data: ShipGoalPersistedData) = computeMetrics(data.expenses, data.orders, data.goalConfig, today)

    @Test fun allocationReproducesPrototypeThroughEndOfYear() {
        val week = original.plan(Horizon.WEEK, today)
        assertEquals(listOf(today, LocalDate.of(2027, 1, 3)), week.days)
        assertEquals(300000L, week.share)
        assertEquals(LocalDate.of(2027, 1, 31), original.plan(Horizon.MONTH, today).end)
        assertEquals(8, original.plan(Horizon.MONTH, today).days.size)
        assertEquals(520000L, target(original).dailyTarget)
    }

    @Test fun workingDatesControlDashboardAndSurviveRestart() {
        val second = change.workday(original, Horizon.WEEK, today.plusDays(1), true, today)
        assertEquals(420000L, target(second).dailyTarget)
        assertEquals(second, change.workday(second, Horizon.WEEK, today.plusDays(1), true, today))
        assertEquals(second, change.workday(second, Horizon.WEEK, today.plusDays(20), true, today))
        val removed = change.workday(second, Horizon.WEEK, today, false, today)
        assertEquals(220000L, target(removed).dailyTarget)
        assertEquals(300000L, removed.plan(Horizon.WEEK, today).share)
        assertEquals(removed, BackupMapper.decodeJson(BackupMapper.encodeJson(removed)))
        val one = change.workday(removed, Horizon.WEEK, today.plusDays(1), false, today)
        assertEquals(one, change.workday(one, Horizon.WEEK, one.plan(Horizon.WEEK, today).days.single(), false, today))
    }

    @Test fun customDeadlinesRemainIndependentAndRespectToggles() {
        val horizon = Horizon.custom(today.plusDays(3))
        val item = ExpenseItem("rent", "Tiền nhà", 180000L, horizon, ExpenseCategory.BILL)
        val data = change.save(original, item)
        assertEquals(700000L, target(data).dailyTarget)
        assertEquals(data, BackupMapper.decodeJson(BackupMapper.encodeJson(data)))
        assertEquals(520000L, target(change.toggle(data, item.id)).dailyTarget)
        assertEquals(1, change.save(data, item.copy(amount = 5000)).plan(horizon, today).items.size)
        assertEquals(original, change.remove(data, item.id))
        assertEquals(0.0, data.plan(horizon, today.plusDays(4)).todayAmount, 0.0)
    }
}
