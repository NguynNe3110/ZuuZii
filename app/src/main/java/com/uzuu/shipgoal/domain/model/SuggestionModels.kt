package com.uzuu.shipgoal.domain.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

enum class SuggestionStatus(val id: String) {
    PENDING("pending"),
    LINKED("linked"),
    CREATED("created"),
    IGNORED("ignored");

    companion object {
        fun fromId(id: String): SuggestionStatus = entries.firstOrNull { it.id == id } ?: PENDING
    }
}

data class BankSuggestion(
    val id: String,
    val sourceId: String,
    val walletId: String?,
    val amount: Long,
    val income: Boolean,
    val date: LocalDate,
    val time: String,
    val timeEstimated: Boolean = false,
    val reason: String = "Chưa ghi vào sổ",
    val status: SuggestionStatus = SuggestionStatus.PENDING,
    val linkedEntryId: String? = null,
    val linkedTransferId: String? = null,
    val dedupKey: String = "",
    val expiresAtMillis: Long = System.currentTimeMillis() + 30L * 86_400_000L,
    val ignoredAtMillis: Long? = null
)

data class SuggestionSourceConfig(
    val enabled: Boolean = false,
    val consented: Boolean = false,
    val permissionGranted: Boolean = false,
    val configRevision: Int = 1,
    val activeSourceId: String = "mock-bank"
)

data class SuggestionMatchCandidate(
    val entry: MoneyEntry,
    val minuteDiff: Long
)

fun findSuggestionMatches(
    suggestion: BankSuggestion,
    entries: List<MoneyEntry>,
    windowMinutes: Long = 10L
): List<SuggestionMatchCandidate> {
    val sugDt = toMinuteStamp(suggestion.date, suggestion.time)
    return entries.mapNotNull { entry ->
        if (entry.amount != suggestion.amount) return@mapNotNull null
        if (entry.income != suggestion.income) return@mapNotNull null
        if (suggestion.walletId != null && entry.walletId != suggestion.walletId) return@mapNotNull null
        val entryDt = toMinuteStamp(entry.date, entry.time)
        val diff = abs(ChronoUnit.MINUTES.between(sugDt, entryDt))
        if (diff <= windowMinutes || suggestion.timeEstimated && entry.date == suggestion.date) {
            SuggestionMatchCandidate(entry, diff)
        } else null
    }.sortedBy { it.minuteDiff }
}
