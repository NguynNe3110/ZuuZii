package com.uzuu.shipgoal.presentation.settings

import com.uzuu.shipgoal.domain.model.Appearance

data class SettingsUiState(
    val look: Appearance,
    val dialog: SettingsDialog? = null
)

enum class SettingsDialog { ACCENT, INCOME }
