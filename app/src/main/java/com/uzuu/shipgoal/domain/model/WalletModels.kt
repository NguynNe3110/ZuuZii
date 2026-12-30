package com.uzuu.shipgoal.domain.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class Wallet(
    val id: String,
    val name: String,
    val icon: String = "bank",
    val color: String = "#2563EB",
    val photo: String = "",
    val openingBalance: Long? = null,
    val openingAt: String? = null,
    val archived: Boolean = false
)

data class TransferRecord(
    val id: String,
    val date: LocalDate,
    val time: String,
    val amount: Long,
    val fee: Long = 0L,
    val fromWalletId: String,
    val toWalletId: String,
    val note: String = "",
    val feeRecordId: String? = null,
    val revision: Int = 1
)

enum class CheckpointKind(val id: String) {
    OPENING("opening"),
    MATCHED("matched"),
    REBASE("rebase");

    companion object {
        fun fromId(id: String): CheckpointKind = entries.firstOrNull { it.id == id } ?: MATCHED
    }
}

enum class CheckpointOrderDecision(val id: String) {
    INCLUDED("included"),
    EXCLUDED("excluded"),
    DEFER("defer");

    companion object {
        fun fromId(id: String): CheckpointOrderDecision = entries.firstOrNull { it.id == id } ?: DEFER
    }
}

data class CheckpointOrderChoice(
    val entryId: String,
    val leg: String = "main",
    val decision: CheckpointOrderDecision = CheckpointOrderDecision.DEFER,
    val revision: Int = 1
)

data class WalletCheckpoint(
    val id: String,
    val walletId: String,
    val at: String, // ISO yyyy-MM-ddTHH:mm
    val actualBalance: Long,
    val bookBalanceAtCheck: Long? = null,
    val kind: CheckpointKind = CheckpointKind.MATCHED,
    val needsReview: Boolean = false,
    val note: String = "",
    val replacedById: String? = null,
    val choices: List<CheckpointOrderChoice> = emptyList(),
    val revision: Int = 1
)

data class WalletBalanceResult(
    val walletId: String,
    val known: Boolean,
    val balance: Long,
    val activeCheckpoint: WalletCheckpoint?,
    val ambiguousEntries: List<MoneyEntry>,
    val needsReview: Boolean
)

private val dtFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

fun toMinuteStamp(date: LocalDate, time: String): LocalDateTime {
    val parsedTime = runCatching {
        LocalTime.parse(if (time.length == 4 && time[1] == ':') "0$time" else time)
    }.getOrDefault(LocalTime.MIDNIGHT)
    return LocalDateTime.of(date, parsedTime)
}

fun parseCheckpointAt(at: String): LocalDateTime? =
    runCatching { LocalDateTime.parse(at.take(16), dtFormatter) }.getOrNull()

fun computeWalletBalance(
    wallet: Wallet,
    entries: List<MoneyEntry>,
    transfers: List<TransferRecord>,
    checkpoints: List<WalletCheckpoint>,
    asOf: LocalDateTime? = null
): WalletBalanceResult {
    val activeList = checkpoints.asReversed()
        .filter { it.walletId == wallet.id && it.replacedById == null }
        .mapNotNull { cp -> parseCheckpointAt(cp.at)?.let { cp to it } }
        .filter { (_, dt) -> asOf == null || !dt.isAfter(asOf) }
        .sortedByDescending { it.second }

    val latestPair = activeList.firstOrNull()
    val anchorDt: LocalDateTime?
    val baseBalance: Long
    val activeCp: WalletCheckpoint?

    if (latestPair != null) {
        activeCp = latestPair.first
        anchorDt = latestPair.second
        baseBalance = activeCp.actualBalance
    } else if (wallet.openingBalance != null) {
        activeCp = null
        anchorDt =
            wallet.openingAt?.let(::parseCheckpointAt) ?: if (wallet.openingAt == null) LocalDateTime.MIN else null
        baseBalance = wallet.openingBalance
    } else {
        return WalletBalanceResult(
            walletId = wallet.id,
            known = false,
            balance = 0L,
            activeCheckpoint = null,
            ambiguousEntries = emptyList(),
            needsReview = false
        )
    }

    if (anchorDt == null || (asOf != null && anchorDt > asOf)) {
        return WalletBalanceResult(wallet.id, false, 0L, activeCp, emptyList(), false)
    }

    var balance = baseBalance
    val ambiguous = mutableListOf<MoneyEntry>()
    val choiceMap = activeCp?.choices?.associateBy { it.entryId } ?: emptyMap()

    // Project each transfer leg only for balance calculation, never into income or spending.
    val legs = transfers.mapNotNull { transfer ->
        val incoming = transfer.toWalletId == wallet.id
        if (!incoming && transfer.fromWalletId != wallet.id) return@mapNotNull null
        MoneyEntry(
            transfer.id, transfer.date, transfer.time, transfer.amount, incoming,
            if (incoming) "Chuyển đến" else "Chuyển đi", transfer.note, walletId = wallet.id,
            revision = transfer.revision
        )
    }
    for (entry in entries + legs) {
        if (entry.walletId != wallet.id) continue
        val unknownAtAnchor = entry.time.isBlank() && entry.date == anchorDt.toLocalDate()
        val dt = if (unknownAtAnchor) anchorDt else toMinuteStamp(entry.date, entry.time)
        if (asOf != null && dt.isAfter(asOf)) continue
        if (dt.isAfter(anchorDt)) {
            balance += if (entry.income) entry.amount else -entry.amount
        } else if (dt == anchorDt) {
            val choice = choiceMap[entry.id]
            when (choice?.decision) {
                CheckpointOrderDecision.EXCLUDED -> {
                    // Occurred after checkpoint in the same minute -> affects balance after checkpoint
                    balance += if (entry.income) entry.amount else -entry.amount
                }

                CheckpointOrderDecision.INCLUDED -> {
                    // Already included in checkpoint actualBalance
                }

                else -> {
                    ambiguous.add(entry)
                }
            }
        }
    }



    return WalletBalanceResult(
        walletId = wallet.id,
        known = ambiguous.isEmpty(),
        balance = balance,
        activeCheckpoint = activeCp,
        ambiguousEntries = ambiguous,
        needsReview = (activeCp?.needsReview == true) || ambiguous.isNotEmpty()
    )
}

fun ShipGoalPersistedData.entryWallet(income: Boolean): String? {
    val active = wallets.filterNot { it.archived }
    val preferred = goalSettings.defaultWalletId ?: if (income) "bank" else "cash"
    return active.firstOrNull { it.id == preferred }?.id ?: active.firstOrNull()?.id
}

fun ShipGoalPersistedData.updateWallet(original: Wallet?, next: Wallet,
    defaultId: String?, driverId: String, now: LocalDateTime): ShipGoalPersistedData {
    if (next.id.isBlank() || next.name.isBlank() || next.name.length > 40 ||
        wallets.firstOrNull { it.id == next.id } != original ||
        wallets.any { it.id != next.id && it.name.equals(next.name, ignoreCase = true) }) return this
    if (original != null && (original.id != next.id || original.openingBalance != next.openingBalance ||
            original.openingAt != next.openingAt)) return this
    val at = now.withSecond(0).withNano(0).toString()
    val opening = original == null && next.openingBalance != null
    val wallet = if (opening) next.copy(openingAt = at) else next
    val updated = if (original == null) wallets + wallet else wallets.map { if (it.id == wallet.id) wallet else it }
    val active = updated.filterNot { it.archived }.map { it.id }
    if (driverId !in active || (defaultId != null && defaultId !in active)) return this
    if (wallet.archived && (wallet.id == goalSettings.driverWalletId || wallet.id == goalSettings.defaultWalletId)) return this
    val marks = if (opening) checkpoints + WalletCheckpoint(java.util.UUID.randomUUID().toString(),
        wallet.id, at, requireNotNull(wallet.openingBalance), kind = CheckpointKind.OPENING) else checkpoints
    return copy(wallets = updated, checkpoints = marks,
        goalSettings = goalSettings.copy(defaultWalletId = defaultId, driverWalletId = driverId))
}
