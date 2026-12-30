package com.uzuu.shipgoal.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class GoalRole(val id: String) {
    NONE("none"),
    DELIVERY("delivery"),
    LEGACY_UNKNOWN("legacy_unknown");

    companion object {
        fun fromId(id: String): GoalRole = entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class MoneyEntry(
    val id: String,
    val date: LocalDate,
    val time: String,
    val amount: Long,
    val income: Boolean,
    val category: String,
    val note: String,
    val order: Boolean = false,
    val walletId: String = "bank",
    val goalRole: GoalRole = if (order) GoalRole.DELIVERY else GoalRole.NONE,
    val countsAsOrder: Boolean = order,
    val revision: Int = 1
)

fun DeliveryOrder.asEntry() = MoneyEntry(
    id = id,
    date = Instant.ofEpochMilli(createdAtMillis).atZone(ZoneId.systemDefault()).toLocalDate(),
    time = timeLabel,
    amount = amount,
    income = true,
    category = category,
    note = title,
    order = countsAsOrder,
    walletId = walletId,
    goalRole = goalRole,
    countsAsOrder = countsAsOrder,
    revision = revision
)

fun ShipGoalPersistedData.entries(): List<MoneyEntry> = orders.map { it.asEntry() } + records
