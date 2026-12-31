package com.uzuu.shipgoal.domain.usecase

import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.domain.repository.AppearanceRepository
import com.uzuu.shipgoal.domain.repository.ShipGoalRepository
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

class LoadShipGoalUseCase @Inject constructor(private val repository: ShipGoalRepository) {
    suspend operator fun invoke() = repository.load().forDay(LocalDate.now())
}

class SaveShipGoalUseCase @Inject constructor(private val repository: ShipGoalRepository) {
    suspend operator fun invoke(data: ShipGoalPersistedData) = repository.save(data)
}

class BackupUseCase @Inject constructor(private val repository: ShipGoalRepository) {
    fun export(data: ShipGoalPersistedData) = repository.export(data)

    fun restore(raw: String): ShipGoalPersistedData {
        require(raw.isNotBlank() && raw.toByteArray().size <= 5 * 1024 * 1024) { "Tệp phải có dữ liệu và không quá 5 MB." }
        val data = repository.decode(raw)
        val entries = data.entries()
        require(entries.distinctBy { it.id }.size == entries.size && entries.all {
            it.id.isNotBlank() && it.amount in 1..999_999_999_999L && !it.date.isAfter(LocalDate.now())
        }) { "Giao dịch không hợp lệ hoặc bị trùng." }
        require(data.expenses.all { it.amount in 1..999_999_999_999L } &&
                data.expenses.distinctBy { it.id }.size == data.expenses.size) { "Khoản dự kiến không hợp lệ." }
        val ids = entries.mapTo(mutableSetOf()) { it.id }
        require(data.transfers.all { it.id.isNotBlank() && ids.add(it.id) && it.fromWalletId != it.toWalletId &&
                it.amount in 1..999_999_999_999L && it.fee in 0..999_999_999_999L && !it.date.isAfter(LocalDate.now())
        }) { "Chuyển ví không hợp lệ hoặc bị trùng." }
        require(data.goalDays.distinctBy { it.date }.size == data.goalDays.size) { "Mục tiêu ngày bị trùng." }
        require(data.wallets.distinctBy { it.id }.size == data.wallets.size) { "Danh sách ví bị trùng." }
        val walletIds = data.wallets.mapTo(mutableSetOf()) { it.id }
        require(walletIds.none { it.isBlank() } && entries.all { it.walletId in walletIds } &&
            data.transfers.all { it.fromWalletId in walletIds && it.toWalletId in walletIds } &&
            data.checkpoints.all { it.walletId in walletIds }) { "Bản sao tham chiếu ví không tồn tại." }
        require(data.checkpoints.distinctBy { it.id }.size == data.checkpoints.size) { "Mốc đối soát bị trùng." }
        return data.forDay(LocalDate.now())
    }
}

class AppearanceUseCase @Inject constructor(private val repository: AppearanceRepository) {
    suspend fun load() = repository.loadAppearance()
    suspend fun apply(appearance: Appearance) = repository.saveAppearance(appearance)
}

class CalculateGoalUseCase @Inject constructor() {
    operator fun invoke(data: ShipGoalPersistedData, today: LocalDate = LocalDate.now()) =
        computeMetrics(data.expenses, data.orders, data.goalConfig, today, data.records, data.goalSettings)
}

// Archive old day orders into records without mixing ordinary non-delivery income into orders.
fun ShipGoalPersistedData.forDay(today: LocalDate): ShipGoalPersistedData {
    val (activeOrders, archivedOrders) = orders.partition { it.asEntry().date == today }
    val metrics = computeMetrics(expenses, activeOrders, goalConfig, today, records, goalSettings)
    val syncedGoalDays = syncGoalDay(goalDays, today, goalSettings, metrics.dailyTarget, replaceToday = false)
    if (archivedOrders.isEmpty() && syncedGoalDays == goalDays) return this
    return copy(
        orders = activeOrders,
        records = archivedOrders.map { it.asEntry() } + records,
        goalDays = syncedGoalDays
    )
}

private fun MoneyEntry.toOrder() = DeliveryOrder(
    id = id,
    amount = amount,
    title = note.ifBlank { category },
    timeLabel = time,
    createdAtMillis = toMinuteStamp(date, time)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    category = category,
    walletId = walletId,
    goalRole = goalRole,
    countsAsOrder = countsAsOrder,
    revision = revision
)

class UpdateTransactionUseCase @Inject constructor() {
    fun removeIfCurrent(data: ShipGoalPersistedData, expected: MoneyEntry): ShipGoalPersistedData {
        if (data.entries().singleOrNull { it.id == expected.id } != expected) return data
        return remove(data, expected.id)
    }

    fun restoreIfAbsent(data: ShipGoalPersistedData, removed: MoneyEntry): ShipGoalPersistedData {
        if (data.entries().any { it.id == removed.id }) return data
        return invoke(data, removed.copy(revision = removed.revision + 1))
    }

    fun remove(data: ShipGoalPersistedData, id: String): ShipGoalPersistedData {
        val existing = data.entries().firstOrNull { it.id == id }
        val next = data.copy(
            orders = data.orders.filterNot { it.id == id },
            records = data.records.filterNot { it.id == id }
        )
        return if (existing != null) markAffectedCheckpoints(
            next,
            id,
            existing.walletId,
            toMinuteStamp(existing.date, existing.time)
        )
        else next
    }

    operator fun invoke(
        data: ShipGoalPersistedData,
        entry: MoneyEntry,
        today: LocalDate = LocalDate.now()
    ): ShipGoalPersistedData {
        require(entry.amount in 1..999_999_999_999L && !entry.date.isAfter(today))
        val previous = data.entries().firstOrNull { it.id == entry.id }
        val normalized = if (!entry.income) {
            entry.copy(order = false, goalRole = GoalRole.NONE, countsAsOrder = false)
        } else {
            entry.copy(order = entry.countsAsOrder)
        }
        if (previous != null && previous == normalized.copy(revision = previous.revision)) return data
        val bumped = normalized.copy(revision = previous?.let { it.revision + 1 } ?: normalized.revision.coerceAtLeast(1))

        val clean = data.copy(
            orders = data.orders.filterNot { it.id == bumped.id },
            records = data.records.filterNot { it.id == bumped.id }
        )

        val updated =
            if (bumped.income && bumped.date == today && bumped.goalRole == GoalRole.DELIVERY && bumped.countsAsOrder) {
                clean.copy(orders = listOf(bumped.toOrder()) + clean.orders)
            } else {
                clean.copy(records = listOf(bumped) + clean.records)
            }

        // Only financial properties (amount, income, date, time, walletId) invalidate checkpoints; goalRole changes do not.
        val financialChanged = previous == null ||
                previous.amount != bumped.amount ||
                previous.income != bumped.income ||
                previous.date != bumped.date ||
                previous.time != bumped.time ||
                previous.walletId != bumped.walletId

        if (!financialChanged) return updated

        var result = markAffectedCheckpoints(updated, bumped.id, bumped.walletId, toMinuteStamp(bumped.date, bumped.time))
        if (previous != null && (previous.walletId != bumped.walletId || previous.date != bumped.date || previous.time != bumped.time)) {
            result = markAffectedCheckpoints(result, previous.id, previous.walletId, toMinuteStamp(previous.date, previous.time))
        }
        return result
    }

    fun transfer(data: ShipGoalPersistedData, move: TransferRecord, today: LocalDate): ShipGoalPersistedData {
        val legs = setOf(move.fromWalletId, move.toWalletId)
        if (legs.size != 2 || legs.any { id -> data.wallets.none { it.id == id && !it.archived } } ||
            move.date > today || move.amount !in 1..999_999_999_999L || move.fee !in 0..999_999_999_999L ||
            (move.fee > 0) != (move.feeRecordId != null) || move.id == move.feeRecordId ||
            data.transfers.any { it.id == move.id || it.id == move.feeRecordId } ||
            data.entries().any { it.id == move.id || it.id == move.feeRecordId }) return data
        val stamp = toMinuteStamp(move.date, move.time)
        val next = legs.fold(data.copy(transfers = listOf(move) + data.transfers)) { current, id ->
            markAffectedCheckpoints(current, move.id, id, stamp)
        }
        val feeId = move.feeRecordId ?: return next
        return invoke(next, MoneyEntry(feeId, move.date, move.time, move.fee, false,
            "Phí chuyển", "Phí chuyển ví", walletId = move.fromWalletId), today)
    }

    // The fee is an independent spending entry, even after deleting its transfer.
    fun reviseTransfer(data: ShipGoalPersistedData, old: TransferRecord, draft: TransferRecord?, today: LocalDate): ShipGoalPersistedData {
        if (data.transfers.singleOrNull { it.id == old.id } != old) return data
        val next = draft?.let {
            if (it.id != old.id || it.amount !in 1..999_999_999_999L || it.date > today ||
                it.fromWalletId == it.toWalletId || runCatching { LocalTime.parse(it.time) }.isFailure ||
                listOf(it.fromWalletId, it.toWalletId).any { id -> data.wallets.none { w -> w.id == id && !w.archived } }) return data
            it.copy(revision = old.revision + 1, fee = old.fee, feeRecordId = old.feeRecordId)
        }
        val financial = next == null || next.copy(note = old.note, revision = old.revision) != old
        var result = data.copy(transfers = data.transfers.mapNotNull { if (it.id == old.id) next else it })
        if (!financial) return result
        for (move in listOfNotNull(old, next)) {
            for (wallet in listOf(move.fromWalletId, move.toWalletId)) {
                result = markAffectedCheckpoints(result, move.id, wallet, toMinuteStamp(move.date, move.time))
            }
        }
        return result.copy(suggestions = data.suggestions.map {
            if (it.linkedTransferId == old.id && (next == null || !it.matches(next)))
                it.copy(status = SuggestionStatus.PENDING, linkedTransferId = null) else it
        })
    }

    private fun markAffectedCheckpoints(
        data: ShipGoalPersistedData,
        entryId: String,
        walletId: String,
        entryTime: LocalDateTime
    ): ShipGoalPersistedData {
        if (data.checkpoints.isEmpty()) return data
        var changed = false
        val updatedCheckpoints = data.checkpoints.map { cp ->
            val cpDt = parseCheckpointAt(cp.at)
            if (cp.walletId == walletId && cp.replacedById == null && cpDt != null && !entryTime.isAfter(cpDt)) {
                changed = true
                cp.copy(needsReview = true, choices = cp.choices.filterNot { it.entryId == entryId })
            } else cp
        }
        return if (changed) data.copy(checkpoints = updatedCheckpoints) else data
    }
}
