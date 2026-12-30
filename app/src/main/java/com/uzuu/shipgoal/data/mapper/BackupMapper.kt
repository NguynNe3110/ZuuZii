package com.uzuu.shipgoal.data.mapper

import com.uzuu.shipgoal.domain.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

internal object BackupMapper {
    fun encodeJson(data: ShipGoalPersistedData): String {
        val root = JSONObject()
        root.put("schemaVersion", 4)

        val chipsArr = JSONArray()
        data.quickChips.take(4).forEach { chipsArr.put(it) }
        root.put("quickChips", chipsArr)

        val cfgObj = JSONObject().apply {
            put("shipDaysPerWeek", data.goalConfig.shipDaysPerWeek.coerceIn(1, 7))
            put("strategy", data.goalConfig.strategy.id)
            val days = JSONObject()
            data.goalConfig.workdays.forEach { (key, dates) ->
                days.put(key.id, JSONArray(dates.map { it.toString() }))
            }
            put("workdays", days)
        }
        root.put("goalConfig", cfgObj)

        root.put("goalSettings", JSONObject().apply {
            put("enabled", data.goalSettings.enabled)
            put("mode", data.goalSettings.mode.id)
            put("fixedAmount", data.goalSettings.fixedAmount)
            put("driverWalletId", data.goalSettings.driverWalletId)
            data.goalSettings.defaultWalletId?.let { put("defaultWalletId", it) }
        })

        val expensesArr = JSONArray()
        data.expenses.forEach { exp ->
            expensesArr.put(
                JSONObject().apply {
                    put("id", exp.id)
                    put("title", exp.title)
                    put("amount", exp.amount)
                    put("horizon", exp.horizon.id)
                    put("category", exp.category.id)
                    put("active", exp.active)
                }
            )
        }
        root.put("expenses", expensesArr)

        val ordersArr = JSONArray()
        data.orders.forEach { ord ->
            ordersArr.put(
                JSONObject().apply {
                    put("id", ord.id)
                    put("amount", ord.amount)
                    put("title", ord.title)
                    put("timeLabel", ord.timeLabel)
                    put("category", ord.category)
                    put("createdAtMillis", ord.createdAtMillis)
                    put("walletId", ord.walletId)
                    put("goalRole", ord.goalRole.id)
                    put("countsAsOrder", ord.countsAsOrder)
                    put("revision", ord.revision)
                }
            )
        }
        root.put("orders", ordersArr)

        val records = JSONArray()
        data.records.forEach { row ->
            records.put(JSONObject().apply {
                put("id", row.id)
                put("date", row.date.toString())
                put("time", row.time)
                put("amount", row.amount)
                put("income", row.income)
                put("category", row.category)
                put("note", row.note)
                put("walletId", row.walletId)
                put("goalRole", row.goalRole.id)
                put("countsAsOrder", row.countsAsOrder)
                put("revision", row.revision)
            })
        }
        root.put("records", records)

        val walletsArr = JSONArray()
        data.wallets.forEach { w ->
            walletsArr.put(JSONObject().apply {
                put("id", w.id)
                put("name", w.name)
                put("icon", w.icon)
                put("color", w.color)
                put("photo", w.photo)
                if (w.openingBalance != null) put("openingBalance", w.openingBalance)
                if (w.openingAt != null) put("openingAt", w.openingAt)
                put("archived", w.archived)
            })
        }
        root.put("wallets", walletsArr)

        val transfersArr = JSONArray()
        data.transfers.forEach { tr ->
            transfersArr.put(JSONObject().apply {
                put("id", tr.id)
                put("date", tr.date.toString())
                put("time", tr.time)
                put("amount", tr.amount)
                put("fee", tr.fee)
                put("fromWalletId", tr.fromWalletId)
                put("toWalletId", tr.toWalletId)
                put("note", tr.note)
                if (tr.feeRecordId != null) put("feeRecordId", tr.feeRecordId)
                put("revision", tr.revision)
            })
        }
        root.put("transfers", transfersArr)

        val goalDaysArr = JSONArray()
        data.goalDays.forEach { gd ->
            goalDaysArr.put(JSONObject().apply {
                put("date", gd.date.toString())
                put("target", gd.target)
                put("mode", gd.mode.id)
                put("updatedAtMillis", gd.updatedAtMillis)
                put("configRevision", gd.configRevision)
            })
        }
        root.put("goalDays", goalDaysArr)

        val checkpointsArr = JSONArray()
        data.checkpoints.forEach { cp ->
            checkpointsArr.put(JSONObject().apply {
                put("id", cp.id)
                put("walletId", cp.walletId)
                put("at", cp.at)
                put("actualBalance", cp.actualBalance)
                if (cp.bookBalanceAtCheck != null) put("bookBalanceAtCheck", cp.bookBalanceAtCheck)
                put("kind", cp.kind.id)
                put("needsReview", cp.needsReview)
                put("note", cp.note)
                if (cp.replacedById != null) put("replacedById", cp.replacedById)
                put("revision", cp.revision)
                put("choices", JSONArray().apply {
                    cp.choices.forEach { ch ->
                        put(JSONObject().apply {
                            put("entryId", ch.entryId)
                            put("leg", ch.leg)
                            put("decision", ch.decision.id)
                            put("revision", ch.revision)
                        })
                    }
                })
            })
        }
        root.put("checkpoints", checkpointsArr)

        return root.toString(2)
    }

    fun decodeJson(raw: String): ShipGoalPersistedData {
        val root = JSONObject(raw)
        // Legacy backups may omit the version. Never discard a records array by falling back to v1.
        val version = if (root.has("schemaVersion")) root.get("schemaVersion") else 1
        require((version == 1 || version == 2 || version == 3 || version == 4) && root.has("orders") && root.has("expenses")) {
            "Không nhận diện được bản sao lưu ShipGoal."
        }
        require(version != 1 || !root.has("records")) { "Phiên bản tệp không khớp với dữ liệu thu chi." }

        val chipsArr = root.optJSONArray("quickChips")
        val chips = if (chipsArr != null && chipsArr.length() == 4) {
            List(4) { i -> chipsArr.optLong(i, DEFAULT_QUICK_CHIPS[i]).coerceAtLeast(1000L) }
        } else {
            DEFAULT_QUICK_CHIPS
        }

        val cfgObj = root.optJSONObject("goalConfig")
        val goalConfig = if (cfgObj != null) {
            val stored = if (cfgObj.has("workdays")) cfgObj.getJSONObject("workdays") else JSONObject()
            val days = stored.keys().asSequence().associate { id ->
                val horizon = Horizon.fromId(id)
                val dates = stored.getJSONArray(id)
                val list = List(dates.length()) { LocalDate.parse(dates.getString(it)) }
                require(list.isNotEmpty() && list == list.distinct().sorted()) { "Lịch làm việc không hợp lệ." }
                require(horizon.date == null || list.last() <= horizon.date)
                horizon to list
            }
            GoalConfig(
                workdays = days,
                shipDaysPerWeek = cfgObj.optInt("shipDaysPerWeek", 2).coerceIn(1, 7),
                strategy = GoalStrategy.fromId(cfgObj.optString("strategy", GoalStrategy.SPLIT_SHIP_DAYS.id))
            )
        } else {
            GoalConfig()
        }

        val gsObj = root.optJSONObject("goalSettings")
        val goalSettings = if (gsObj != null) {
            GoalSettings(
                enabled = gsObj.optBoolean("enabled", true),
                mode = GoalMode.fromId(gsObj.optString("mode", GoalMode.PLAN.id)),
                fixedAmount = gsObj.optLong("fixedAmount", 300_000L).coerceAtLeast(0L),
                driverWalletId = gsObj.optString("driverWalletId", "driver"),
                defaultWalletId = gsObj.optString("defaultWalletId").takeIf { it.isNotBlank() }
            )
        } else {
            GoalSettings()
        }

        val expensesArr = root.getJSONArray("expenses")
        val expenses = buildList {
            for (i in 0 until expensesArr.length()) {
                val obj = expensesArr.getJSONObject(i)
                add(
                    ExpenseItem(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        amount = obj.getLong("amount").coerceAtLeast(0L),
                        horizon = Horizon.fromId(obj.optString("horizon", Horizon.WEEK.id)),
                        category = ExpenseCategory.fromId(obj.optString("category", ExpenseCategory.OTHER.id)),
                        active = obj.optBoolean("active", true)
                    )
                )
            }
        }

        val ordersArr = root.getJSONArray("orders")
        val orders = buildList {
            for (i in 0 until ordersArr.length()) {
                val obj = ordersArr.getJSONObject(i)
                add(
                    DeliveryOrder(
                        id = obj.getString("id"),
                        amount = obj.getLong("amount").coerceAtLeast(0L),
                        title = obj.optString("title", "Đơn"),
                        timeLabel = readOrderTime(obj),
                        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                        category = obj.optString("category", "Giao hàng"),
                        walletId = obj.optString("walletId", "driver"),
                        goalRole = GoalRole.fromId(obj.optString("goalRole", GoalRole.DELIVERY.id)),
                        countsAsOrder = obj.optBoolean("countsAsOrder", true),
                        revision = obj.optInt("revision", 1)
                    )
                )
            }
        }

        val rows = if (version != 1) root.getJSONArray("records") else JSONArray()
        val records = List(rows.length()) { i ->
            val row = rows.getJSONObject(i)
            val isIncome = row.getBoolean("income")
            val roleStr = row.optString("goalRole", "")
            val goalRole = when {
                !isIncome -> GoalRole.NONE
                roleStr.isNotBlank() -> GoalRole.fromId(roleStr)
                // Legacy v2/v3 income rows without explicit goalRole need user review
                else -> GoalRole.LEGACY_UNKNOWN
            }
            MoneyEntry(
                id = row.getString("id"),
                date = LocalDate.parse(row.getString("date")),
                time = readOrderTime(row),
                amount = row.getLong("amount"),
                income = isIncome,
                category = row.getString("category"),
                note = row.getString("note"),
                order = row.optBoolean("countsAsOrder", false),
                walletId = row.optString("walletId", "bank"),
                goalRole = goalRole,
                countsAsOrder = row.optBoolean("countsAsOrder", false),
                revision = row.optInt("revision", 1)
            )
        }

        val walletsArr = root.optJSONArray("wallets")
        val wallets = if (walletsArr != null) {
            List(walletsArr.length()) { i ->
                val obj = walletsArr.getJSONObject(i)
                Wallet(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    icon = obj.optString("icon", "bank"),
                    color = obj.optString("color", "#2563EB"),
                    photo = obj.optString("photo", ""),
                    openingBalance = if (obj.has("openingBalance") && !obj.isNull("openingBalance")) obj.getLong("openingBalance") else null,
                    openingAt = if (obj.has("openingAt") && !obj.isNull("openingAt")) obj.getString("openingAt") else null,
                    archived = obj.optBoolean("archived", false)
                )
            }
        } else {
            DEFAULT_WALLETS
        }

        val transfersArr = root.optJSONArray("transfers")
        val transfers = if (transfersArr != null) {
            List(transfersArr.length()) { i ->
                val obj = transfersArr.getJSONObject(i)
                TransferRecord(
                    id = obj.getString("id"),
                    date = LocalDate.parse(obj.getString("date")),
                    time = LocalTime.parse(obj.getString("time")).toString(),
                    amount = obj.getLong("amount"),
                    fee = obj.optLong("fee", 0L),
                    fromWalletId = obj.getString("fromWalletId"),
                    toWalletId = obj.getString("toWalletId"),
                    note = obj.optString("note", ""),
                    feeRecordId = if (obj.has("feeRecordId") && !obj.isNull("feeRecordId")) obj.getString("feeRecordId") else null,
                    revision = obj.optInt("revision", 1)
                )
            }
        } else {
            emptyList()
        }

        val goalDaysArr = root.optJSONArray("goalDays")
        val goalDays = if (goalDaysArr != null) {
            List(goalDaysArr.length()) { i ->
                val obj = goalDaysArr.getJSONObject(i)
                GoalDaySnapshot(
                    date = LocalDate.parse(obj.getString("date")),
                    target = obj.getLong("target"),
                    mode = GoalMode.fromId(obj.optString("mode", GoalMode.PLAN.id)),
                    updatedAtMillis = obj.optLong("updatedAtMillis", 0L),
                    configRevision = obj.optInt("configRevision", 1)
                )
            }
        } else {
            emptyList()
        }

        val checkpointsArr = root.optJSONArray("checkpoints")
        val checkpoints = if (checkpointsArr != null) {
            List(checkpointsArr.length()) { i ->
                val obj = checkpointsArr.getJSONObject(i)
                val choicesArr = obj.optJSONArray("choices")
                val choices = if (choicesArr != null) {
                    List(choicesArr.length()) { j ->
                        val ch = choicesArr.getJSONObject(j)
                        CheckpointOrderChoice(
                            entryId = ch.getString("entryId"),
                            leg = ch.optString("leg", "main"),
                            decision = CheckpointOrderDecision.fromId(ch.optString("decision", "defer")),
                            revision = ch.optInt("revision", 1)
                        )
                    }
                } else emptyList()
                WalletCheckpoint(
                    id = obj.getString("id"),
                    walletId = obj.getString("walletId"),
                    at = obj.getString("at"),
                    actualBalance = obj.getLong("actualBalance"),
                    bookBalanceAtCheck = if (obj.has("bookBalanceAtCheck") && !obj.isNull("bookBalanceAtCheck")) obj.getLong(
                        "bookBalanceAtCheck"
                    ) else null,
                    kind = CheckpointKind.fromId(obj.optString("kind", CheckpointKind.MATCHED.id)),
                    needsReview = obj.optBoolean("needsReview", false),
                    note = obj.optString("note", ""),
                    replacedById = if (obj.has("replacedById") && !obj.isNull("replacedById")) obj.getString("replacedById") else null,
                    choices = choices,
                    revision = obj.optInt("revision", 1)
                )
            }
        } else {
            emptyList()
        }

        return ShipGoalPersistedData(
            records = records,
            quickChips = chips,
            goalConfig = goalConfig,
            expenses = expenses,
            orders = orders,
            wallets = wallets,
            transfers = transfers,
            goalSettings = goalSettings,
            goalDays = goalDays,
            checkpoints = checkpoints
        )
    }

    private fun readOrderTime(order: JSONObject): String {
        val time = when {
            order.has("timeLabel") -> order.getString("timeLabel")
            order.has("time") -> order.getString("time")
            else -> return ""
        }
        if (time.isBlank()) return ""
        // Normalize H:mm to HH:mm before checking the time and sorting transactions.
        return LocalTime.parse(if (time.getOrNull(1) == ':') "0$time" else time).toString()
    }
}
