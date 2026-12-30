package com.uzuu.shipgoal.presentation.settings

sealed interface SettingsUiEvent {
    data class SelectMode(val mode: String) : SettingsUiEvent
    data class SelectTheme(val theme: String) : SettingsUiEvent
    data class SetSimpleArt(val enabled: Boolean) : SettingsUiEvent
    data class SelectAccent(val hex: String) : SettingsUiEvent
    data class SelectIncome(val color: String) : SettingsUiEvent
    data class SelectLogo(val id: String) : SettingsUiEvent
    data class ConfirmPhoto(val encodedPhoto: String, val crop: Boolean) : SettingsUiEvent
    data class OpenDialog(val dialog: SettingsDialog) : SettingsUiEvent
    data object CloseDialog : SettingsUiEvent
    data object ResetAppearance : SettingsUiEvent
}
