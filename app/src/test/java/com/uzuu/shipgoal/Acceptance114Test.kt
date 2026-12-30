package com.uzuu.shipgoal

import com.uzuu.shipgoal.data.mapper.BackupMapper
import com.uzuu.shipgoal.data.mapper.LocalLedger
import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.domain.usecase.*
import com.uzuu.shipgoal.presentation.entry.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class Acceptance114Test {
    private val day = LocalDate.of(2026, 12, 29)
    private val update = UpdateTransactionUseCase()
    private val goal = CalculateGoalUseCase()
    private val base = ShipGoalPersistedData()
    private val order = MoneyEntry("first", day, "12:00", 30000, true, "Đơn", "Đơn", order = true)
    private val buy = MoneyEntry("buy", day, "12:00", 20000, false, "Ăn", "", walletId = "a")
    private val mark = WalletCheckpoint("cp", "a", "2026-12-29T12:00", 5000000)
    private val draft = BankSuggestion("draft", "mock-bank", "a", 20000, false, day, "12:01")
    private val inbox = base.copy(records = listOf(buy, buy.copy(id = "other")), suggestions = listOf(draft))
    private fun reopen(data: ShipGoalPersistedData) = LocalLedger.decode(LocalLedger.encode(data))

    @Test fun AT01_tip() {
        val tip = order.copy(id = "tip", amount = 15000, order = false, countsAsOrder = false)
        var data = update(update(base, order, day), tip.copy(id = "salary", amount = 8000000, goalRole = GoalRole.NONE), day)
        for (earned in listOf(30000L, 45000L, 30000L)) {
            data = update(data, tip.copy(goalRole = if (earned == 45000L) GoalRole.DELIVERY else GoalRole.NONE), day)
            assertEquals(8045000L, data.entries().sumOf { it.amount })
            assertEquals(earned, goal(data, day).earned)
            assertEquals(1, goal(data, day).orderCount)
        }
    }

    @Test fun AT02_retryAcrossDays() {
        val two = update(update(base, order, day), order.copy(id = "second"), day)
        val saved = reopen(update(two, order, day).forDay(day.plusDays(1)))
        assertEquals(2, saved.records.size)
        assertEquals(60000L, saved.records.sumOf { it.amount })
    }

    @Test fun AT03_resumeSession() {
        val vm = EntryViewModel()
        val open = EntryUiEvent.Open("stable", null, false)
        listOf(open, EntryUiEvent.TypeDigits("35000"), EntryUiEvent.SelectWallet("bank"),
            EntryUiEvent.SelectCategory("Ăn"), EntryUiEvent.ShowDialog(EntryDialog.DATE),
            EntryUiEvent.RequestClose, EntryUiEvent.RequestClose).forEach { vm.onEvent(it) }
        assertEquals(EntryDialog.DISCARD, vm.uiState.value.dialog)
        vm.onEvent(EntryUiEvent.RequestClose)
        vm.onEvent(open)
        fun save() = (vm.onEvent(EntryUiEvent.Save) as EntryResult.Save).entry
        val saved = update(update(base, save()), save()).entries().single()
        assertEquals(35000L, saved.amount)
        assertEquals("bank", saved.walletId)
    }

    @Test fun AT04_cleanCancel() {
        val vm = EntryViewModel()
        vm.onEvent(EntryUiEvent.Open("new", null, false))
        assertEquals(EntryResult.Cancel, vm.onEvent(EntryUiEvent.RequestClose))
        vm.onEvent(EntryUiEvent.SelectWallet("bank"))
        assertTrue(vm.uiState.value.hasChanges)
        vm.onEvent(EntryUiEvent.SelectWallet("cash"))
        assertEquals(EntryResult.Cancel, vm.onEvent(EntryUiEvent.RequestClose))
    }

    @Test fun AT05_thresholdUndo() {
        val fixed = base.copy(goalSettings = GoalSettings(mode = GoalMode.FIXED, fixedAmount = 520000))
        val before = update(fixed, order.copy(amount = 519999), day)
        assertEquals(99, goal(before, day).pct)
        val one = order.copy(id = "one", amount = 1)
        val after = reopen(update(before, one, day))
        assertEquals(100, goal(after, day).pct)
        assertEquals(after, update(after, one, day))
        assertEquals(1L, goal(update.remove(after, "one"), day).remaining)
    }

    @Test fun AT06_history() {
        val old = day.minusDays(1)
        val row = order.copy(date = old, amount = 310000)
        val data = update(base.copy(goalDays = listOf(GoalDaySnapshot(old, 300000, GoalMode.FIXED))), row, day)
        val next = update(data.copy(goalSettings = GoalSettings(mode = GoalMode.FIXED, fixedAmount = 500000)), row.copy(amount = 290000), day)
        assertEquals(10000L, computeGoalDayProgress(old, next.goalDays.single(), next.entries()).remaining)
        assertEquals(500000L, goal(next, day).remaining)
    }

    @Test fun AT07_preview() {
        val plan = base.copy(expenses = listOf(Horizon.TODAY, Horizon.WEEK, Horizon.MONTH).zip(listOf(100000L, 400000L, 800000L)).map { (h, amount) ->
            ExpenseItem(h.id, h.label, amount, h, ExpenseCategory.OTHER)
        }, records = listOf(order.copy(amount = 150000)))
        for ((keep, target) in listOf(day.plusDays(1) to 200000L, day to 600000L)) {
            val next = plan.copy(goalConfig = GoalConfig(workdays = mapOf(Horizon.WEEK to listOf(keep))))
            val preview = previewPlanChange(plan, next, day)
            assertEquals(400000L, preview.beforeTarget)
            assertEquals(target, preview.afterTarget)
            assertEquals(target - 150000, preview.afterRemaining)
            assertEquals(400000L, goal(plan, day).dailyTarget)
            assertEquals(plan.entries(), next.entries())
        }
    }

    @Test fun AT08_sameMinute() {
        val rows = listOf(buy, buy.copy(id = "early", time = "11:30", amount = 55000), buy.copy(id = "fee", time = "13:00", amount = 1100))
        val moves = listOf(TransferRecord("move", day, "13:00", 500000, 1100, "a", "b", feeRecordId = "fee"))
        fun balance(cp: WalletCheckpoint) = computeWalletBalance(Wallet("a", "A"), rows, moves, listOf(cp))
        assertFalse(balance(mark).known)
        val included = CheckpointOrderChoice("buy", decision = CheckpointOrderDecision.INCLUDED)
        assertEquals(4498900L, balance(mark.copy(choices = listOf(included))).balance)
        assertEquals(600000L, computeWalletBalance(Wallet("b", "B", openingBalance = 100000), rows, moves, emptyList()).balance)
        assertEquals(76100L, rows.sumOf { it.amount })
    }

    @Test fun AT09_reviewRestore() {
        val old = buy.copy(time = "11:30")
        val edited = update(base.copy(records = listOf(old), checkpoints = listOf(mark)), old.copy(amount = 21000), day)
        val restored = BackupMapper.decodeJson(BackupMapper.encodeJson(edited))
        assertTrue(restored.checkpoints.single().needsReview)
        assertEquals(5000000L, restored.checkpoints.single().actualBalance)
        assertEquals(21000L, restored.entries().single().amount)
    }

    @Test fun AT10_unlink() {
        val linked = inbox.changeLink(draft, 1, buy.id, 1)
        assertEquals(buy.id, linked.suggestions.single().linkedEntryId)
        val unlinked = linked.changeLink(linked.suggestions.single(), 1, null, 0)
        assertEquals(inbox, unlinked)
        assertEquals(inbox.records, unlinked.changeLink(draft, 1, "other", 1).records)
    }

    @Test fun AT11_stale() {
        val edited = update(inbox, buy.copy(note = "Sửa"), day)
        assertEquals(edited, edited.changeLink(draft, 1, buy.id, 1))
        val deleted = inbox.copy(suggestions = emptyList(), suggestionSource = SuggestionSourceConfig(configRevision = 2))
        assertEquals(deleted, deleted.changeLink(draft, 1, buy.id, 1))
        assertEquals(inbox, inbox.changeLink(draft, 2, buy.id, 1))
    }

    @Test fun AT12_lateLegs() {
        val move = TransferRecord("move", day, "12:00", 75000, fromWalletId = "a", toWalletId = "b")
        val out = draft.copy(amount = 75000)
        val incoming = out.copy(id = "in", walletId = "b", income = true)
        val data = base.copy(records = listOf(order, order.copy(id = "second", amount = 45000)),
            transfers = listOf(move), suggestions = listOf(out, incoming))
        val linked = data.changeLink(out, 1, move.id, 1, true).changeLink(incoming, 1, move.id, 1, true)
        val saved = reopen(linked)
        assertEquals(listOf("move", "move"), saved.suggestions.map { it.linkedTransferId })
        assertEquals(move, saved.transfers.single())
        assertEquals(75000L, goal(saved, day).earned)
        assertEquals(75000L, saved.entries().sumOf { it.amount })
        assertFalse(BackupMapper.encodeJson(saved).contains("mockInbox"))
    }
}
