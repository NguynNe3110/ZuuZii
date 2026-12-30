package com.uzuu.shipgoal.presentation.entry

import com.uzuu.shipgoal.domain.model.GoalRole
import com.uzuu.shipgoal.domain.model.MoneyEntry
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

enum class EntryDialog { DATE, TIME, CREATE_CATEGORY, DELETE, DISCARD }

data class EntryUiState(
    val session: String = "",
    val original: MoneyEntry? = null,
    val incoming: Boolean = original?.income ?: false,
    val category: String = original?.category.orEmpty(),
    val digits: String = original?.amount?.toString().orEmpty(),
    val previous: Long? = null,
    val add: Boolean = true,
    val note: String = original?.note.orEmpty(),
    val day: LocalDate = original?.date ?: LocalDate.now(),
    val time: String = original?.time ?: LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")),
    val walletId: String = original?.walletId ?: if (incoming) "bank" else "cash",
    val goalRole: GoalRole = original?.goalRole ?: GoalRole.NONE,
    val countsAsOrder: Boolean = original?.countsAsOrder ?: false,
    val initialIncome: Boolean = incoming,
    val initialWallet: String = walletId,
    val initialDay: LocalDate = day,
    val initialTime: String = time,
    val dialog: EntryDialog? = null,
    val categoryName: String = "",
    val error: String? = null
) {
    val hasChanges: Boolean
        get() = previous != null || if (original == null) {
            incoming != initialIncome || walletId != initialWallet || day != initialDay || time != initialTime ||
                    category.isNotBlank() || digits.isNotEmpty() || note.isNotBlank() || goalRole != GoalRole.NONE || countsAsOrder
        } else {
            digits != original.amount.toString() || category != original.category ||
                    incoming != original.income || note != original.note || day != original.date || time != original.time ||
                    walletId != original.walletId || goalRole != original.goalRole || countsAsOrder != original.countsAsOrder
        }
    val amount: Long get() = digits.toLongOrNull() ?: 0L
    val result: Long get() = (previous ?: 0L) + if (add) amount else -amount
}
