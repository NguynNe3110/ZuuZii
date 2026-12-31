package com.uzuu.shipgoal.presentation.settings

import com.uzuu.shipgoal.domain.model.Appearance

data class SettingsUiState(
    val look: Appearance,
    val dialog: SettingsDialog? = null,
    val premium: Boolean = false
)

enum class SettingsDialog { ACCENT, INCOME }
