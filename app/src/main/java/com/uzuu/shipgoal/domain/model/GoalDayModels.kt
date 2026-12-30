package com.uzuu.shipgoal.domain.model

import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

enum class GoalMode(val id: String) {
    PLAN("plan"),
    FIXED("fixed");

    companion object {
        fun fromId(id: String): GoalMode = entries.firstOrNull { it.id == id } ?: PLAN
    }
}

data class GoalSettings(
    val enabled: Boolean = true,
    val mode: GoalMode = GoalMode.PLAN,
    val fixedAmount: Long = 300_000L,
    val driverWalletId: String = "driver",
    val defaultWalletId: String? = null
)

data class GoalDaySnapshot(
    val date: LocalDate,
    val target: Long,
    val mode: GoalMode,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val configRevision: Int = 1
)

data class GoalDayProgress(
    val date: LocalDate,
    val target: Long?, // null = no record for that day
    val earned: Long,
    val orderCount: Int,
    val remaining: Long,
    val surplus: Long,
    val pct: Int,
    val statusText: String
)

data class PlanImpactPreview(
    val beforeTarget: Long,
    val afterTarget: Long,
    val beforeRemaining: Long,
    val afterRemaining: Long,
    val reason: String
) {
    val deltaTarget: Long get() = afterTarget - beforeTarget
    val hasChange: Boolean get() = deltaTarget != 0L
}

fun syncGoalDay(
    existing: List<GoalDaySnapshot>,
    today: LocalDate,
    settings: GoalSettings,
    computedTarget: Long,
    replaceToday: Boolean = false
): List<GoalDaySnapshot> {
    if (!settings.enabled) return existing
    val target = if (settings.mode == GoalMode.FIXED) settings.fixedAmount.coerceAtLeast(0L) else computedTarget
    val current = existing.firstOrNull { it.date == today }
    if (current != null && !replaceToday) return existing
    val next = GoalDaySnapshot(
        date = today,
        target = target,
        mode = settings.mode,
        updatedAtMillis = System.currentTimeMillis(),
        configRevision = (current?.configRevision ?: 0) + 1
    )
    return existing.filterNot { it.date == today } + next
}

fun computeGoalDayProgress(
    date: LocalDate,
    snapshot: GoalDaySnapshot?,
    entries: List<MoneyEntry>
): GoalDayProgress {
    val workEntries = entries.filter { it.date == date && it.income && it.goalRole == GoalRole.DELIVERY }
    val earned = workEntries.sumOf { it.amount }
    val orderCount = workEntries.count { it.countsAsOrder }
    val target = snapshot?.target
    if (target == null) {
        return GoalDayProgress(
            date = date,
            target = null,
            earned = earned,
            orderCount = orderCount,
            remaining = 0L,
            surplus = 0L,
            pct = 0,
            statusText = "Không có dữ liệu mục tiêu ngày này"
        )
    }
    if (target == 0L) {
        return GoalDayProgress(
            date = date,
            target = 0L,
            earned = earned,
            orderCount = orderCount,
            remaining = 0L,
            surplus = earned,
            pct = 0,
            statusText = "Không đặt mức ngày này"
        )
    }
    val remaining = max(0L, target - earned)
    val surplus = max(0L, earned - target)
    val pct = cappedProgressPct(earned, target)
    val status = if (earned >= target) {
        if (surplus > 0L) "Vượt ${formatVnd(surplus)}" else "Đạt mục tiêu"
    } else {
        "Còn thiếu ${formatVnd(remaining)}"
    }
    return GoalDayProgress(
        date = date,
        target = target,
        earned = earned,
        orderCount = orderCount,
        remaining = remaining,
        surplus = surplus,
        pct = pct,
        statusText = status
    )
}

fun cappedProgressPct(earned: Long, target: Long): Int {
    if (target <= 0L) return if (earned > 0L) 100 else 0
    if (earned >= target) return 100
    val raw = ((earned.toDouble() / target) * 100.0).roundToInt()
    return raw.coerceIn(0, 99)
}

fun previewPlanChange(
    before: ShipGoalPersistedData,
    after: ShipGoalPersistedData,
    today: LocalDate = LocalDate.now()
): PlanImpactPreview {
    val beforeMetrics =
        computeMetrics(before.expenses, before.orders, before.goalConfig, today, before.records, before.goalSettings)
    val afterMetrics =
        computeMetrics(after.expenses, after.orders, after.goalConfig, today, after.records, after.goalSettings)

    val reason = when {
        before.goalSettings.mode == GoalMode.FIXED && after.goalSettings.mode == GoalMode.FIXED &&
                beforeMetrics.dailyTarget == afterMetrics.dailyTarget ->
            "Lịch thay đổi, mục tiêu cố định không đổi"

        afterMetrics.dailyTarget > beforeMetrics.dailyTarget ->
            "Tăng thêm ${formatVnd(afterMetrics.dailyTarget - beforeMetrics.dailyTarget)} cho hôm nay"

        afterMetrics.dailyTarget < beforeMetrics.dailyTarget ->
            "Giảm ${formatVnd(beforeMetrics.dailyTarget - afterMetrics.dailyTarget)} cho hôm nay"

        else -> "Mục tiêu hôm nay không thay đổi"
    }
    return PlanImpactPreview(
        beforeTarget = beforeMetrics.dailyTarget,
        afterTarget = afterMetrics.dailyTarget,
        beforeRemaining = beforeMetrics.remaining,
        afterRemaining = afterMetrics.remaining,
        reason = reason
    )
}
