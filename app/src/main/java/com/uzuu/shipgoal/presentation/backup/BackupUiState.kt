package com.uzuu.shipgoal.presentation.backup

import com.uzuu.shipgoal.domain.model.ShipGoalPersistedData

data class BackupUiState(
    val manual: Boolean = false,
    val text: String = "",
    val message: String = "",
    val busy: Boolean = false,
    val pending: ShipGoalPersistedData? = null,
    val restored: Boolean = false
)
