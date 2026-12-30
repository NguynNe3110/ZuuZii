package com.uzuu.shipgoal.data.repository

import com.uzuu.shipgoal.data.local.datasource.ShipGoalLocalDataSource
import com.uzuu.shipgoal.data.mapper.BackupMapper
import com.uzuu.shipgoal.data.mapper.LocalLedger
import com.uzuu.shipgoal.domain.model.SampleDataProvider
import com.uzuu.shipgoal.domain.model.ShipGoalPersistedData
import com.uzuu.shipgoal.domain.model.Appearance
import com.uzuu.shipgoal.domain.repository.AppearanceRepository
import com.uzuu.shipgoal.domain.repository.ShipGoalRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.inject.Inject

class ShipGoalRepositoryImpl @Inject constructor(
    private val source: ShipGoalLocalDataSource
) : ShipGoalRepository {
    override suspend fun load() = withContext(Dispatchers.IO) {
        source.ledger()?.let(LocalLedger::decode) ?: SampleDataProvider.defaultData()
    }

    override suspend fun save(data: ShipGoalPersistedData) = withContext(Dispatchers.IO) {
        source.writeLedger(LocalLedger.encode(data))
    }

    override fun export(data: ShipGoalPersistedData) = BackupMapper.encodeJson(data)
    override fun decode(raw: String) = BackupMapper.decodeJson(raw)
}

class AppearanceRepositoryImpl @Inject constructor(
    private val source: ShipGoalLocalDataSource
) : AppearanceRepository {
    override suspend fun loadAppearance() = withContext(Dispatchers.IO) {
        val raw = source.appearance() ?: return@withContext Appearance()
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return@withContext Appearance()
        Appearance(
            theme = obj.optString("theme", "original"),
            mode = obj.optString("mode", "system"),
            accent = obj.optString("accent"),
            income = obj.optString("income", "auto"),
            simpleArt = obj.optBoolean("simpleArt"),
            logo = obj.optString("logo", "bolt"),
            photo = obj.optString("photo"),
            crop = obj.optBoolean("crop")
        )
    }

    override suspend fun saveAppearance(appearance: Appearance) = withContext(Dispatchers.IO) {
        val json = with(appearance) {
            JSONObject().put("theme", theme).put("mode", mode).put("accent", accent)
                .put("income", income).put("simpleArt", simpleArt).put("logo", logo)
                .put("photo", photo).put("crop", crop).toString()
        }
        source.writeAppearance(json)
    }
}
