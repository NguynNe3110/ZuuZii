package com.uzuu.shipgoal.data.local.datasource

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject

private val Context.shipGoalDataStore by preferencesDataStore(name = "shipgoal_store")

class ShipGoalLocalDataSource @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.shipGoalDataStore
    // Keep the original key so upgrading doesn't replace an existing ledger.
    private val ledger = stringPreferencesKey("shipgoal_state_json_v1")
    private val appearance = stringPreferencesKey("shipgoal_appearance_v1")

    suspend fun ledger() = store.data.first()[ledger]
    suspend fun appearance() = store.data.first()[appearance]
    suspend fun writeLedger(json: String) { store.edit { it[ledger] = json } }
    suspend fun writeAppearance(json: String) { store.edit { it[appearance] = json } }
}
