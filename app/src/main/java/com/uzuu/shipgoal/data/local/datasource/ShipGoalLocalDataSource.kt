package com.uzuu.shipgoal.data.local.datasource

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import com.uzuu.shipgoal.data.mapper.LocalLedger
import com.uzuu.shipgoal.domain.model.ShipGoalPersistedData
import com.uzuu.shipgoal.domain.usecase.forDay
import java.time.LocalDate

private val Context.shipGoalDataStore by preferencesDataStore(name = "shipgoal_store")

@javax.inject.Singleton
class ShipGoalLocalDataSource internal constructor(
    private val store: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>
) {
    @Inject constructor(@ApplicationContext context: Context) : this(context.shipGoalDataStore)

    // Keep the original key so upgrading doesn't replace an existing ledger.
    private var profile: String? = null
    private val ledger get() = ledgerKey(profile)
    private val fallback get() = stringPreferencesKey(ledger.name + "_before_restore")

    // Invoked under ShipGoalSession's write lock. Only the current process keeps the login.
    suspend fun openProfile(key: String?, moveGuest: Boolean): ShipGoalPersistedData {
        val destination = ledgerKey(key)
        val empty = ShipGoalPersistedData()
        var next = empty
        store.edit { values ->
            if (moveGuest) {
                check(profile == null && key != null && values[destination] == null)
                values[destination] = values[ledger] ?: LocalLedger.encode(empty)
                values[ledger] = LocalLedger.encode(empty)
                values[fallback]?.let {
                    values[stringPreferencesKey(destination.name + "_before_restore")] = it
                    values.remove(fallback)
                }
            }
            next = values[destination]?.let(LocalLedger::decode)?.forDay(LocalDate.now()) ?: empty
            if (values[destination] == null) values[destination] = LocalLedger.encode(empty)
        }
        profile = key
        return next
    }

    suspend fun exists(key: String) = store.data.first()[ledgerKey(key)] != null
    suspend fun previous() = store.data.first()[fallback]
    suspend fun replace(before: String, after: String) {
        store.edit { values ->
            values[fallback] = before
            values[ledger] = after
        }
    }
    private val appearance = stringPreferencesKey("shipgoal_appearance_v1")

    suspend fun ledger() = store.data.first()[ledger]
    suspend fun appearance() = store.data.first()[appearance]
    suspend fun writeLedger(json: String) { store.edit { it[ledger] = json } }
    suspend fun writeAppearance(json: String) { store.edit { it[appearance] = json } }
}

private fun ledgerKey(profile: String?) = stringPreferencesKey(
    if (profile == null) "shipgoal_state_json_v1" else "shipgoal_profile_$profile"
)
