package com.uzuu.shipgoal.data.mapper

import com.uzuu.shipgoal.domain.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

// Device-only mock inbox. External imports never read this section.
object LocalLedger {
    fun encode(data: ShipGoalPersistedData): String {
        val items = JSONArray()
        data.suggestions.filter { it.expiresAtMillis > System.currentTimeMillis() }.forEach { s ->
            items.put(JSONObject().put("id", s.id).put("wallet", s.walletId).put("amount", s.amount)
                .put("income", s.income).put("date", s.date.toString()).put("time", s.time)
                .put("estimated", s.timeEstimated).put("status", s.status.id).put("entry", s.linkedEntryId)
                .put("transfer", s.linkedTransferId).put("expires", s.expiresAtMillis)
                .put("ignored", s.ignoredAtMillis).put("key", s.dedupKey).put("reason", s.reason))
        }
        val source = data.suggestionSource
        return JSONObject(BackupMapper.encodeJson(data)).put("mockInbox", items)
            .put("mockEnabled", source.enabled).put("mockConsent", source.consented)
            .put("mockRevision", source.configRevision).toString()
    }

    fun decode(raw: String): ShipGoalPersistedData {
        val data = BackupMapper.decodeJson(raw)
        val json = JSONObject(raw)
        val items = json.optJSONArray("mockInbox") ?: return data
        val source = SuggestionSourceConfig(enabled = json.optBoolean("mockEnabled"),
            consented = json.optBoolean("mockConsent"), configRevision = json.optInt("mockRevision", 1))
        val drafts = List(items.length()) { index ->
            with(items.getJSONObject(index)) {
                BankSuggestion(getString("id"), source.activeSourceId, optString("wallet").ifEmpty { null },
                    getLong("amount"), getBoolean("income"), LocalDate.parse(getString("date")), getString("time"),
                    optBoolean("estimated"), getString("reason"), SuggestionStatus.fromId(getString("status")),
                    optString("entry").ifEmpty { null }, optString("transfer").ifEmpty { null }, optString("key"),
                    getLong("expires"), optLong("ignored").takeIf { has("ignored") })
            }
        }.filter { it.expiresAtMillis > System.currentTimeMillis() }
        return data.copy(suggestionSource = source, suggestions = drafts)
    }
}
