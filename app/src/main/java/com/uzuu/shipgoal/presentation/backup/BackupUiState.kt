package com.uzuu.shipgoal.presentation.backup

import com.uzuu.shipgoal.domain.model.ShipGoalPersistedData

data class BackupUiState(
    val manual: Boolean = false,
    val text: String = "",
    val message: String = "",
    val busy: Boolean = false,
    val pending: ShipGoalPersistedData? = null,
    val accountChoice: AccountChoice? = null,
    val page: com.uzuu.shipgoal.data.remote.DrivePage? = null,
    val restored: Boolean = false
)

data class AccountChoice(val email: String, val profile: String, val existing: Boolean)
