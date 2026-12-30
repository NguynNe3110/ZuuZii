package com.uzuu.shipgoal.domain.repository

import com.uzuu.shipgoal.domain.model.ShipGoalPersistedData
import com.uzuu.shipgoal.domain.model.Appearance

interface ShipGoalRepository {
    suspend fun load(): ShipGoalPersistedData
    suspend fun save(data: ShipGoalPersistedData)
    fun export(data: ShipGoalPersistedData): String
    fun decode(raw: String): ShipGoalPersistedData
}

interface AppearanceRepository {
    suspend fun loadAppearance(): Appearance
    suspend fun saveAppearance(appearance: Appearance)
}
