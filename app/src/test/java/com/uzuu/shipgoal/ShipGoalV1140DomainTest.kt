package com.uzuu.shipgoal

import com.uzuu.shipgoal.data.mapper.BackupMapper
import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.domain.usecase.CalculateGoalUseCase
import com.uzuu.shipgoal.domain.usecase.UpdateTransactionUseCase
import com.uzuu.shipgoal.domain.usecase.forDay
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ShipGoalV1140DomainTest {
    private val today = LocalDate.of(2026, 12, 29)
    private val transfer = TransferRecord("t1", today, "10:00", 30000L, 1000L, "bank", "cash", feeRecordId = "fee")

    @Test
    fun transferEditAndDeletionKeepIndependentFeeAndRejectStaleRevision() {
        val data = update.transfer(ShipGoalPersistedData(), transfer, today)
        val edited = update.reviseTransfer(data, transfer, transfer.copy(amount = 40000), today)
        assertEquals(2, edited.transfers.single().revision)
        assertEquals(40000L, edited.transfers.single().amount)
        assertEquals(data.entries(), edited.entries())
        assertEquals(edited, update.reviseTransfer(edited, transfer, null, today))
        val deleted = update.reviseTransfer(edited, edited.transfers.single(), null, today)
        assertTrue(deleted.transfers.isEmpty())
        assertEquals(1000L, deleted.entries().single().amount)
    }

    @Test
    fun transferEditReturnsMismatchedSuggestionToInbox() {
        val linked = BankSuggestion(
            "s", "mock-bank", "bank", 30000L, false, today, "10:00",
            status = SuggestionStatus.LINKED, linkedTransferId = transfer.id
        )
        val data = update.transfer(ShipGoalPersistedData(suggestions = listOf(linked)), transfer, today)
        val edited = update.reviseTransfer(data, transfer, transfer.copy(amount = 40000), today)
        assertEquals(SuggestionStatus.PENDING, edited.suggestions.single().status)
        assertNull(edited.suggestions.single().linkedTransferId)
    }

    @Test
    fun filteredReportExcludesPrincipalAndCountsFeeOnlyAtSource() {
        val data = update.transfer(ShipGoalPersistedData(), transfer, today)
        val ledger = com.uzuu.shipgoal.domain.usecase.Ledger(data.entries())
        fun total(wallet: String) = ledger.forWallet(wallet).report(
            today, today.plusDays(1),
            com.uzuu.shipgoal.domain.usecase.Metric.SPENDING
        ).total
        assertEquals(1000L, total("bank"))
        assertEquals(0L, total("cash"))
        assertEquals(1000L, total(""))
    }

    private val update = UpdateTransactionUseCase()
    private val goal = CalculateGoalUseCase()

    @Test
    fun openingAndRolesSurviveBackupWithoutIncome() {
        val wallet = Wallet("new", "Ví riêng", openingBalance = -10000L)
        val created = ShipGoalPersistedData().updateWallet(null, wallet, wallet.id, wallet.id, today.atTime(9, 25))
        val data = BackupMapper.decodeJson(BackupMapper.encodeJson(created))
        assertEquals(created, data)
        assertEquals(wallet.id, data.entryWallet(false))
        assertEquals(wallet.id, data.entryWallet(true))
        assertEquals(wallet.id, data.goalSettings.driverWalletId)
        assertTrue(data.entries().isEmpty())
        assertEquals(CheckpointKind.OPENING, data.checkpoints.single().kind)
        assertEquals(
            -10000L,
            computeWalletBalance(data.wallets.last(), data.entries(), data.transfers, data.checkpoints).balance
        )
    }

    @Test
    fun archivePreservesHistoryAndProtectsQuickWallet() {
        val entry = MoneyEntry("item", today, "09:00", 20000L, false, "Ăn", "", walletId = "cash")
        val data = ShipGoalPersistedData(records = listOf(entry))
        val cash = data.wallets.single { it.id == "cash" }
        val hidden = cash.copy(archived = true)
        val now = today.atTime(10, 0)
        val archived = data.updateWallet(cash, hidden, null, "driver", now)
        assertNotEquals(cash.id, archived.entryWallet(false))
        assertEquals(data.records, archived.records)
        assertEquals(data, archived.updateWallet(hidden, cash, null, "driver", now))
        val driver = data.wallets.single { it.id == "driver" }
        assertEquals(data, data.updateWallet(driver, driver.copy(archived = true), null, "driver", now))
        assertEquals(data, data.updateWallet(null, Wallet("other", cash.name), null, "driver", now))
    }

    @Test
    fun zeroOpeningIsDifferentFromUnknown() {
        val now = today.atTime(10, 0)
        val data = ShipGoalPersistedData().updateWallet(null, Wallet("new", "Ví mới"), null, "driver", now)
        val wallet = data.wallets.last()
        assertFalse(computeWalletBalance(wallet, emptyList(), emptyList(), data.checkpoints).known)
        assertEquals(data, data.updateWallet(wallet, wallet.copy(openingBalance = 0), null, "driver", now))
        val zero = data.updateWallet(null, Wallet("zero", "Ví trống", openingBalance = 0), null, "driver", now)
        assertTrue(computeWalletBalance(zero.wallets.last(), emptyList(), emptyList(), zero.checkpoints).known)
    }

    @Test
    fun fixedGoalDraftDoesNotChangeSavedSettings() {
        val state = com.uzuu.shipgoal.presentation.cockpit.CockpitUiState(
            draftMode = GoalMode.FIXED,
            draftFixedAmount = "500000"
        )
        assertEquals(500000L, state.proposedSettings?.fixedAmount)
        assertEquals(GoalMode.PLAN, state.data.goalSettings.mode)
        assertNull(state.copy(draftFixedAmount = "").proposedSettings)
    }

    @Test
    fun sameMinuteTransferNeedsIndependentWalletDecision() {
        val wallet = Wallet("a", "A", openingBalance = 100000L)
        val transfer = TransferRecord("t", today, "10:00", 30000L, fromWalletId = "a", toWalletId = "b")
        val cp = WalletCheckpoint("cp", "a", "2026-12-29T10:00", 100000L)
        fun balance(check: WalletCheckpoint) =
            computeWalletBalance(wallet, emptyList(), listOf(transfer), listOf(check))
        assertEquals("t", balance(cp).ambiguousEntries.single().id)
        val choice = CheckpointOrderChoice("t", decision = CheckpointOrderDecision.EXCLUDED)
        assertEquals(70000L, balance(cp.copy(choices = listOf(choice))).balance)
        assertEquals(
            100000L,
            balance(cp.copy(choices = listOf(choice.copy(decision = CheckpointOrderDecision.INCLUDED)))).balance
        )
    }

    @Test
    fun nonDeliveryIncomeDoesNotIncreaseGoalProgress() {
        val base = ShipGoalPersistedData(
            expenses = listOf(ExpenseItem("e1", "Xăng", 200_000L, Horizon.TODAY, ExpenseCategory.FUEL))
        )
        val nonDelivery = MoneyEntry(
            id = "inc-other",
            date = today,
            time = "09:00",
            amount = 500_000L,
            income = true,
            category = "Khác",
            note = "Bán đồ cũ",
            order = false,
            goalRole = GoalRole.NONE,
            countsAsOrder = false
        )
        val after = update(base, nonDelivery, today)
        val rolled = after.forDay(today)
        val metrics = goal(rolled, today)

        assertEquals(0L, metrics.earned)
        assertEquals(0, metrics.orderCount)
        assertTrue(rolled.orders.isEmpty())
        assertEquals(1, rolled.records.size)
    }

    @Test
    fun deliveryBonusCountsTowardEarnedButNotOrderCount() {
        val base = ShipGoalPersistedData(
            expenses = listOf(ExpenseItem("e1", "Mục tiêu", 100_000L, Horizon.TODAY, ExpenseCategory.OTHER))
        )
        val bonus = MoneyEntry(
            id = "bonus-1",
            date = today,
            time = "11:00",
            amount = 40_000L,
            income = true,
            category = "Thưởng ngày",
            note = "Thưởng mốc",
            order = false,
            goalRole = GoalRole.DELIVERY,
            countsAsOrder = false
        )
        val after = update(base, bonus, today)
        val metrics = goal(after, today)

        assertEquals(40_000L, metrics.earned)
        assertEquals(0, metrics.orderCount)
    }

    @Test
    fun progressPercentageCapsAt99WhenRemainingIsPositive() {
        assertEquals(99, cappedProgressPct(199_900L, 200_000L))
        assertEquals(100, cappedProgressPct(200_000L, 200_000L))
        assertEquals(100, cappedProgressPct(250_000L, 200_000L))
        assertEquals(0, cappedProgressPct(0L, 200_000L))
    }

    @Test
    fun goalDaySnapshotPreservesHistoricalTargetAndMissingDayIsNull() {
        val yesterday = today.minusDays(1)
        val snapYesterday = GoalDaySnapshot(yesterday, 250_000L, GoalMode.PLAN)
        val workEntryYesterday = MoneyEntry(
            id = "y1",
            date = yesterday,
            time = "14:00",
            amount = 150_000L,
            income = true,
            category = "Giao hàng",
            note = "Đơn hôm qua",
            order = true,
            goalRole = GoalRole.DELIVERY,
            countsAsOrder = true
        )

        val yesterdayProgress = computeGoalDayProgress(yesterday, snapYesterday, listOf(workEntryYesterday))
        assertEquals(250_000L, yesterdayProgress.target)
        assertEquals(150_000L, yesterdayProgress.earned)
        assertEquals(100_000L, yesterdayProgress.remaining)
        assertEquals(60, yesterdayProgress.pct)

        val missingDayProgress = computeGoalDayProgress(today.minusDays(2), null, emptyList())
        assertNull(missingDayProgress.target)
        assertEquals("Không có dữ liệu mục tiêu ngày này", missingDayProgress.statusText)
    }

    @Test
    fun previewPlanChangeExplainsBeforeAndAfterImpact() {
        val beforeExpenses = listOf(ExpenseItem("e1", "Ăn", 100_000L, Horizon.TODAY, ExpenseCategory.FOOD))
        val afterExpenses = beforeExpenses + ExpenseItem("e2", "Xăng", 50_000L, Horizon.TODAY, ExpenseCategory.FUEL)
        val beforeCfg = GoalConfig(shipDaysPerWeek = 2, strategy = GoalStrategy.SPLIT_SHIP_DAYS)
        val afterCfg = GoalConfig(shipDaysPerWeek = 3, strategy = GoalStrategy.SPLIT_SHIP_DAYS)

        val before = ShipGoalPersistedData(
            expenses = beforeExpenses,
            goalConfig = beforeCfg,
            goalSettings = GoalSettings(mode = GoalMode.PLAN)
        )
        val after = ShipGoalPersistedData(
            expenses = afterExpenses,
            goalConfig = afterCfg,
            goalSettings = GoalSettings(mode = GoalMode.PLAN)
        )
        val preview = previewPlanChange(
            before = before,
            after = after,
            today = today
        )

        assertTrue(preview.hasChange)
        assertEquals(100_000L, preview.beforeTarget)
        assertEquals(150_000L, preview.afterTarget)
        assertTrue(preview.reason.contains("Tăng thêm"))
    }

    @Test
    fun walletBalanceHandlesTransfersFeesAndSameMinuteAmbiguity() {
        val bank = Wallet("bank", "MB cá nhân", openingBalance = 1_000_000L, openingAt = "2026-12-29T08:00")
        val cash = Wallet("cash", "Tiền mặt", openingBalance = 200_000L, openingAt = "2026-12-29T08:00")

        val transfer = TransferRecord(
            id = "tr1",
            date = today,
            time = "09:00",
            amount = 300_000L,
            fee = 5_000L,
            fromWalletId = "bank",
            toWalletId = "cash"
        )
        val feeEntry = MoneyEntry(
            id = "fee1",
            date = today,
            time = "09:00",
            amount = 5_000L,
            income = false,
            category = "Phí chuyển",
            note = "Phí rút",
            walletId = "bank"
        )
        val sameMinuteExpense = MoneyEntry(
            id = "exp-ambig",
            date = today,
            time = "10:00",
            amount = 50_000L,
            income = false,
            category = "Ăn uống",
            note = "Cà phê",
            walletId = "cash"
        )
        val cp = WalletCheckpoint(
            id = "cp1",
            walletId = "cash",
            at = "2026-12-29T10:00",
            actualBalance = 500_000L,
            kind = CheckpointKind.MATCHED
        )

        val bankRes = computeWalletBalance(bank, listOf(feeEntry), listOf(transfer), emptyList())
        assertTrue(bankRes.known)
        assertEquals(695_000L, bankRes.balance)

        val cashRes = computeWalletBalance(cash, listOf(sameMinuteExpense), listOf(transfer), listOf(cp))
        assertFalse(cashRes.known)
        assertEquals(1, cashRes.ambiguousEntries.size)
        // Default DEFER excludes the same-minute entry from post-checkpoint delta
        assertEquals(500_000L, cashRes.balance)

        val cpIncluded = cp.copy(
            choices = listOf(CheckpointOrderChoice("exp-ambig", decision = CheckpointOrderDecision.INCLUDED))
        )
        val cashAfterIncluded =
            computeWalletBalance(cash, listOf(sameMinuteExpense), listOf(transfer), listOf(cpIncluded))
        assertEquals(500_000L, cashAfterIncluded.balance)

        val cpExcluded = cp.copy(
            choices = listOf(CheckpointOrderChoice("exp-ambig", decision = CheckpointOrderDecision.EXCLUDED))
        )
        val cashAfterExcluded =
            computeWalletBalance(cash, listOf(sameMinuteExpense), listOf(transfer), listOf(cpExcluded))
        assertEquals(450_000L, cashAfterExcluded.balance)
    }

    @Test
    fun editingEntryBeforeCheckpointFlagsNeedsReviewWhileGoalRoleEditDoesNot() {
        val cp = WalletCheckpoint(
            id = "cp1",
            walletId = "bank",
            at = "2026-12-29T12:00",
            actualBalance = 1_000_000L
        )
        val entry = MoneyEntry(
            id = "m1",
            date = today,
            time = "10:00",
            amount = 100_000L,
            income = true,
            category = "Giao hàng",
            note = "Đơn 1",
            order = true,
            walletId = "bank",
            goalRole = GoalRole.DELIVERY,
            countsAsOrder = true
        )
        val base = ShipGoalPersistedData(checkpoints = listOf(cp))
        val afterAdd = update(base, entry, today)
        assertTrue(afterAdd.checkpoints.single().needsReview)

        // Reset review flag, then change only goalRole (non-financial)
        val cleanCp = afterAdd.copy(checkpoints = listOf(afterAdd.checkpoints.single().copy(needsReview = false)))
        val afterRoleEdit = update(cleanCp, entry.copy(goalRole = GoalRole.NONE, countsAsOrder = false), today)
        assertFalse(afterRoleEdit.checkpoints.single().needsReview)
    }

    @Test
    fun backupV4RoundTripExcludesSuggestionsAndMarksLegacyV3IncomeAsUnknown() {
        val suggestion = BankSuggestion(
            id = "sug1",
            sourceId = "mock-bank",
            walletId = "bank",
            amount = 45_000L,
            income = true,
            date = today,
            time = "11:30"
        )
        val sample = ShipGoalPersistedData(
            wallets = DEFAULT_WALLETS,
            transfers = listOf(TransferRecord("tr1", today, "09:15", 200_000L, 0L, "driver", "bank", "Rút tiền")),
            goalSettings = GoalSettings(enabled = true, mode = GoalMode.FIXED, fixedAmount = 350_000L),
            goalDays = listOf(GoalDaySnapshot(today, 350_000L, GoalMode.FIXED)),
            checkpoints = listOf(WalletCheckpoint("cp1", "bank", "2026-12-29T10:00", 5_200_000L)),
            suggestions = listOf(suggestion)
        )

        val json = BackupMapper.encodeJson(sample)
        assertFalse(json.contains("sug1"))

        val restored = BackupMapper.decodeJson(json)
        assertEquals(GoalMode.FIXED, restored.goalSettings.mode)
        assertEquals(350_000L, restored.goalSettings.fixedAmount)
        assertEquals(1, restored.transfers.size)
        assertEquals(1, restored.goalDays.size)
        assertEquals(1, restored.checkpoints.size)
        assertTrue(restored.suggestions.isEmpty())

        // Simulate v3 backup without goalRole on income record
        val v3 = JSONObject(json).apply {
            put("schemaVersion", 3)
            put("records", JSONArray().put(JSONObject().apply {
                put("id", "leg1")
                put("date", today.toString())
                put("time", "08:00")
                put("amount", 120_000L)
                put("income", true)
                put("category", "Thu nhập")
                put("note", "Legacy")
            }))
        }
        val fromV3 = BackupMapper.decodeJson(v3.toString())
        assertEquals(GoalRole.LEGACY_UNKNOWN, fromV3.records.single().goalRole)
    }

    @Test
    fun suggestionMatcherFindsWithinTenMinutesAndSameWallet() {
        val entry = MoneyEntry(
            id = "e1",
            date = today,
            time = "14:05",
            amount = 55_000L,
            income = true,
            category = "Giao hàng",
            note = "Đơn chiều",
            order = true,
            walletId = "bank"
        )
        val sug = BankSuggestion(
            id = "s1",
            sourceId = "mock-bank",
            walletId = "bank",
            amount = 55_000L,
            income = true,
            date = today,
            time = "14:12"
        )
        val matches = findSuggestionMatches(sug, listOf(entry))
        assertEquals(1, matches.size)
        assertEquals(7L, matches.single().minuteDiff)
    }

    @Test
    fun transferUsesSelectedDateAndChargesOnlyOneFee() {
        val base = ShipGoalPersistedData(
            wallets = listOf(
                Wallet("a", "A", openingBalance = 100000L),
                Wallet("b", "B", openingBalance = 0L)
            )
        )
        val move = TransferRecord("move", today.minusDays(1), "09:45", 30000L, 1000L, "a", "b", feeRecordId = "fee")
        val saved = update.transfer(base, move, today)
        val fee = saved.entries().single()
        assertEquals(move.date, fee.date)
        assertEquals(move.time, fee.time)
        assertFalse(fee.income)
        assertEquals(1000L, fee.amount)
        assertEquals(listOf(69000L, 30000L), saved.wallets.map {
            computeWalletBalance(it, saved.entries(), saved.transfers, saved.checkpoints).balance
        })
        assertEquals(saved, update.transfer(saved, move, today))
        assertEquals(base, update.transfer(base, move.copy(date = today.plusDays(1)), today))
        assertEquals(base, update.transfer(base, move.copy(toWalletId = "a"), today))
        assertEquals(base, update.transfer(base, move.copy(fee = -1), today))
    }

    @Test
    fun backdatedTransferMarksBothWalletsForReview() {
        val checkpoints = listOf("bank", "cash", "driver").map { WalletCheckpoint(it, it, "2026-12-29T11:30", 50000L) }
        val move = TransferRecord("t", today, "10:30", 15000L, fromWalletId = "bank", toWalletId = "cash")
        val saved = update.transfer(ShipGoalPersistedData(checkpoints = checkpoints), move, today)
        assertEquals(listOf(true, true, false), saved.checkpoints.map { it.needsReview })
        assertTrue(saved.entries().isEmpty())
    }
}
