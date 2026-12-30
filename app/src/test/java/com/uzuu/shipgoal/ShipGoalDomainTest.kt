package com.uzuu.shipgoal

import com.uzuu.shipgoal.domain.model.DeliveryOrder
import com.uzuu.shipgoal.domain.model.ExpenseCategory
import com.uzuu.shipgoal.domain.model.ExpenseItem
import com.uzuu.shipgoal.domain.model.GoalConfig
import com.uzuu.shipgoal.domain.model.GoalStrategy
import com.uzuu.shipgoal.domain.model.Horizon
import com.uzuu.shipgoal.domain.model.SampleDataProvider
import com.uzuu.shipgoal.domain.model.computeMetrics
import com.uzuu.shipgoal.domain.model.dailyImpact
import com.uzuu.shipgoal.domain.model.formatShortK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShipGoalDomainTest {

    @Test
    fun computeMetrics_defaultSample_matchesPrototypeFormula() {
        val sample = SampleDataProvider.defaultData()
        val m = computeMetrics(sample.expenses, sample.orders, sample.goalConfig)

        // Today: 45k + 55k = 100k
        assertEquals(100_000L, m.todayRaw)
        // Week: 300k + 240k + 60k = 600k -> / 2 days = 300k
        assertEquals(600_000L, m.weekRaw)
        assertEquals(300_000L, m.weekShare)
        // Month: 800k + 160k = 960k -> / (2 * 4) = 120k
        assertEquals(960_000L, m.monthRaw)
        assertEquals(120_000L, m.monthShare)
        // Daily target: 100k + 300k + 120k = 520k
        assertEquals(520_000L, m.dailyTarget)
        // Earned: 48+32+65+28+54+38+35+25 = 325k
        assertEquals(325_000L, m.earned)
        assertEquals(8, m.orderCount)
        assertEquals(195_000L, m.remaining)
        assertEquals(0L, m.surplus)
        assertEquals(63, m.pct)
        assertFalse(m.isComplete)
    }

    @Test
    fun computeMetrics_collectAllStrategy_takesFullWeek() {
        val sample = SampleDataProvider.defaultData()
        val cfg = GoalConfig(shipDaysPerWeek = 2, strategy = GoalStrategy.COLLECT_ALL)
        val m = computeMetrics(sample.expenses, sample.orders, cfg)

        assertEquals(600_000L, m.weekShare)
        // 100k + 600k + 120k = 820k
        assertEquals(820_000L, m.dailyTarget)
    }

    @Test
    fun computeMetrics_inactiveExpenses_areExcluded() {
        val expenses = listOf(
            ExpenseItem("1", "Ăn", 45_000L, Horizon.TODAY, ExpenseCategory.FOOD, active = true),
            ExpenseItem("2", "AI", 240_000L, Horizon.WEEK, ExpenseCategory.AI, active = false)
        )
        val m = computeMetrics(expenses, emptyList(), GoalConfig(shipDaysPerWeek = 2))

        assertEquals(45_000L, m.todayRaw)
        assertEquals(0L, m.weekRaw)
        assertEquals(45_000L, m.dailyTarget)
        assertEquals(0, m.pct)
    }

    @Test
    fun computeMetrics_surplusAndRoundingTo1000() {
        val expenses = listOf(
            ExpenseItem("1", "Xăng", 50_100L, Horizon.TODAY, ExpenseCategory.FUEL, active = true)
        )
        val orders = listOf(
            DeliveryOrder("o1", 70_000L, "Đơn #1", "09:00")
        )
        val m = computeMetrics(expenses, orders, GoalConfig())

        assertEquals(51_000L, m.dailyTarget)
        assertEquals(19_000L, m.surplus)
        assertEquals(0L, m.remaining)
        assertTrue(m.isComplete)
    }

    @Test
    fun dailyImpact_and_formatShortK_workAsExpected() {
        val sample = SampleDataProvider.defaultData()
        val m = computeMetrics(sample.expenses, sample.orders, sample.goalConfig)
        val weekItem = sample.expenses.first { it.horizon == Horizon.WEEK }

        assertEquals(weekItem.amount / 2, weekItem.dailyImpact(m))
        assertEquals("45k", formatShortK(45_000L))
        assertEquals("1tr", formatShortK(1_000_000L))
        assertEquals("1.2tr", formatShortK(1_200_000L))
    }
}
