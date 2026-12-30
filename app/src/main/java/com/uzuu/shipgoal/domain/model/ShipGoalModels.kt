package com.uzuu.shipgoal.domain.model

import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class ExpenseCategory(val id: String, val label: String) {
    FOOD("food", "Ăn uống"),
    AI("ai", "Tài khoản AI"),
    FUEL("fuel", "Xăng xe"),
    BILL("bill", "Hóa đơn"),
    OTHER("other", "Khác");

    companion object {
        fun fromId(id: String): ExpenseCategory = entries.firstOrNull { it.id == id } ?: OTHER
    }
}

enum class GoalStrategy(val id: String) {
    SPLIT_SHIP_DAYS("split_ship_days"),
    COLLECT_ALL("collect_all");

    companion object {
        fun fromId(id: String): GoalStrategy = entries.firstOrNull { it.id == id } ?: SPLIT_SHIP_DAYS
    }
}

data class GoalConfig(
    val shipDaysPerWeek: Int = 2,
    val strategy: GoalStrategy = GoalStrategy.SPLIT_SHIP_DAYS,
    val workdays: Map<Horizon, List<LocalDate>> = emptyMap()
)

data class ExpenseItem(
    val id: String,
    val title: String,
    val amount: Long,
    val horizon: Horizon,
    val category: ExpenseCategory,
    val active: Boolean = true
)

data class DeliveryOrder(
    val id: String,
    val amount: Long,
    val title: String,
    val timeLabel: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val category: String = "Giao hàng",
    val walletId: String = "driver",
    val goalRole: GoalRole = GoalRole.DELIVERY,
    val countsAsOrder: Boolean = true,
    val revision: Int = 1
)

val DEFAULT_WALLETS = listOf(
    Wallet("bank", "MB cá nhân", "bank", "#2563EB"),
    Wallet("cash", "Tiền mặt", "cash", "#16A34A"),
    Wallet("driver", "Ví nền tảng", "driver", "#F59E0B", openingBalance = 0L),
    Wallet("business", "MB bán hàng", "shop", "#8B5CF6", openingBalance = 0L),
    Wallet("momo", "MoMo", "wallet", "#D946EF", openingBalance = 0L)
)

data class ShipGoalPersistedData(
    val quickChips: List<Long> = DEFAULT_QUICK_CHIPS,
    val goalConfig: GoalConfig = GoalConfig(),
    val expenses: List<ExpenseItem> = emptyList(),
    val orders: List<DeliveryOrder> = emptyList(),
    val records: List<MoneyEntry> = emptyList(),
    val wallets: List<Wallet> = DEFAULT_WALLETS,
    val transfers: List<TransferRecord> = emptyList(),
    val goalSettings: GoalSettings = GoalSettings(),
    val goalDays: List<GoalDaySnapshot> = emptyList(),
    val checkpoints: List<WalletCheckpoint> = emptyList(),
    val suggestions: List<BankSuggestion> = emptyList(),
    val suggestionSource: SuggestionSourceConfig = SuggestionSourceConfig()
)

data class GoalMetrics(
    val todayRaw: Long,
    val weekRaw: Long,
    val monthRaw: Long,
    val weekShare: Long,
    val monthShare: Long,
    val shipDays: Int,
    val strategy: GoalStrategy,
    val dailyTarget: Long,
    val earned: Long,
    val orderCount: Int,
    val remaining: Long,
    val surplus: Long,
    val pct: Int,
    val estimatedOrdersLeft: Int,
    val contributions: Map<Horizon, Long>,
    val divisors: Map<Horizon, Int>,
    val isComplete: Boolean
)

val DEFAULT_QUICK_CHIPS = listOf(20_000L, 30_000L, 45_000L, 60_000L)

val QUICK_ORDER_TITLES = listOf("Sáng", "Trưa", "Chiều", "Tối", "Ghép đơn")

fun computeMetrics(
    expenses: List<ExpenseItem>,
    orders: List<DeliveryOrder>,
    goalConfig: GoalConfig,
    today: LocalDate = LocalDate.now(),
    records: List<MoneyEntry> = emptyList(),
    goalSettings: GoalSettings = GoalSettings()
): GoalMetrics {
    val totals = expenses.groupBy { it.horizon }.mapValues { (_, rows) ->
        rows.sumOf { if (it.active) it.amount else 0L }
    }
    val periods = (Horizon.dashboard + totals.keys).distinct()
    val divisors = periods.associateWith { period ->
        val days = goalConfig.daysFor(period, today)
        if (today in days) days.size else 0
    }
    val shares = divisors.mapValues { (period, count) ->
        if (count > 0) (totals[period] ?: 0L).toDouble() / count else 0.0
    }
    val contributions = shares.mapValues { it.value.roundToLong() }
    val todayRaw = contributions.getValue(Horizon.TODAY)
    val weekRaw = totals[Horizon.WEEK] ?: 0L
    val monthRaw = totals[Horizon.MONTH] ?: 0L
    val weekShare = contributions.getValue(Horizon.WEEK)
    val monthShare = contributions.getValue(Horizon.MONTH)
    val shipDays = goalConfig.shipDaysPerWeek.coerceIn(1, 7)
    val strategy = goalConfig.strategy
    val planTarget = ceil(shares.values.sum() / 1000.0).toLong() * 1000L
    val dailyTarget =
        if (goalSettings.mode == GoalMode.FIXED) goalSettings.fixedAmount.coerceAtLeast(0L) else planTarget

    val todayOrderWork = orders.filter { it.goalRole == GoalRole.DELIVERY }
    val todayRecordWork = records.filter { it.date == today && it.income && it.goalRole == GoalRole.DELIVERY }
    val earned = todayOrderWork.sumOf { it.amount } + todayRecordWork.sumOf { it.amount }
    val orderCount = todayOrderWork.count { it.countsAsOrder } + todayRecordWork.count { it.countsAsOrder }
    val remaining = max(0L, dailyTarget - earned)
    val surplus = max(0L, earned - dailyTarget)
    val pct = cappedProgressPct(earned, dailyTarget)
    val avgOrder = if (orderCount > 0) earned.toDouble() / orderCount else 30_000.0
    val estimatedOrdersLeft = if (remaining <= 0L || avgOrder <= 0.0) {
        0
    } else {
        ceil(remaining / avgOrder).toInt()
    }

    return GoalMetrics(
        todayRaw = todayRaw,
        weekRaw = weekRaw,
        monthRaw = monthRaw,
        weekShare = weekShare,
        monthShare = monthShare,
        shipDays = shipDays,
        strategy = strategy,
        dailyTarget = dailyTarget,
        earned = earned,
        orderCount = orderCount,
        remaining = remaining,
        surplus = surplus,
        pct = pct,
        estimatedOrdersLeft = estimatedOrdersLeft,
        contributions = contributions, divisors = divisors,
        isComplete = dailyTarget > 0L && earned >= dailyTarget
    )
}

fun ExpenseItem.dailyImpact(metrics: GoalMetrics): Long {
    val count = metrics.divisors[horizon] ?: 0
    return if (active && count > 0) (amount.toDouble() / count).roundToLong() else 0L
}

private val viLocale: Locale = Locale.forLanguageTag("vi-VN")

fun formatVnd(amount: Long): String {
    val formatter = NumberFormat.getIntegerInstance(viLocale)
    return "${formatter.format(amount)}đ"
}

fun formatShortK(amount: Long): String {
    if (amount >= 1_000_000L) {
        return if (amount % 1_000_000L == 0L) {
            "${amount / 1_000_000L}tr"
        } else {
            val value = amount / 1_000_000.0
            String.format(Locale.US, "%.1ftr", value)
        }
    }
    if (amount >= 1_000L) {
        return "${(amount / 1000.0).roundToLong()}k"
    }
    return "${amount}đ"
}

fun currentDayLabel(date: LocalDate = LocalDate.now()): String =
    date.format(DateTimeFormatter.ofPattern("EEEE, d 'tháng' M, yyyy", viLocale))
        .replaceFirstChar { it.uppercaseChar() }

fun currentHHMM(): String = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

object SampleDataProvider {
    fun defaultData(): ShipGoalPersistedData = ShipGoalPersistedData(
        quickChips = DEFAULT_QUICK_CHIPS,
        goalConfig = GoalConfig(shipDaysPerWeek = 2, strategy = GoalStrategy.SPLIT_SHIP_DAYS),
        expenses = listOf(
            ExpenseItem("e1", "Cơm trưa + nước dọc đường", 45_000L, Horizon.TODAY, ExpenseCategory.FOOD, true),
            ExpenseItem("e2", "Đổ đầy bình xăng", 55_000L, Horizon.TODAY, ExpenseCategory.FUEL, true),
            ExpenseItem("e3", "Tiền ăn tuần tới (T2–T6)", 300_000L, Horizon.WEEK, ExpenseCategory.FOOD, true),
            ExpenseItem("e4", "Mua tài khoản AI tuần tới", 240_000L, Horizon.WEEK, ExpenseCategory.AI, true),
            ExpenseItem("e5", "Cước 4G", 60_000L, Horizon.WEEK, ExpenseCategory.BILL, true),
            ExpenseItem("e6", "Tiền phòng và Internet", 800_000L, Horizon.MONTH, ExpenseCategory.BILL, true),
            ExpenseItem("e7", "Bảo dưỡng xe", 160_000L, Horizon.MONTH, ExpenseCategory.FUEL, true)
        ),
        orders = listOf(
            DeliveryOrder("o1", 48_000L, "Đơn #8", "10:42"),
            DeliveryOrder("o2", 32_000L, "Đơn #7", "10:15"),
            DeliveryOrder("o3", 65_000L, "Ghép đơn", "09:40"),
            DeliveryOrder("o4", 28_000L, "Đơn #5", "09:12"),
            DeliveryOrder("o5", 54_000L, "Đơn #4", "08:45"),
            DeliveryOrder("o6", 38_000L, "Sáng", "08:18"),
            DeliveryOrder("o7", 35_000L, "Đơn #2", "07:50"),
            DeliveryOrder("o8", 25_000L, "Mở hàng", "07:22")
        )
    )
}
