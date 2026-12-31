package com.uzuu.shipgoal.presentation.settings

import com.uzuu.shipgoal.presentation.theme.ShipPalettes
import com.uzuu.shipgoal.presentation.theme.withAccess
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uzuu.shipgoal.domain.model.Appearance
import com.uzuu.shipgoal.domain.usecase.ShipGoalSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val session: ShipGoalSession
) : ViewModel() {
    private val dialog = MutableStateFlow<SettingsDialog?>(null)
    private val currentLook get() = (session.draft.value ?: session.appearance.value).withAccess(session.premium.active.value)

    val uiState: StateFlow<SettingsUiState> =
        combine(session.appearance, session.draft, dialog, session.premium.active) { saved, draft, open, premium ->
            SettingsUiState((draft ?: saved).withAccess(premium), open, premium)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState(currentLook))

    fun onEvent(event: SettingsUiEvent) {
        // Always merge into the latest draft, including after an asynchronous photo import.
        val look = currentLook
        when (event) {
            is SettingsUiEvent.SelectMode -> session.changeAppearance(look.copy(mode = event.mode))
            is SettingsUiEvent.SelectTheme -> {
                val palette = ShipPalettes[event.theme] ?: return
                if (palette.premium && !session.premium.active.value) return
                if (look.theme != event.theme) {
                    session.changeAppearance(look.copy(theme = event.theme, accent = ""))
                }
            }
            is SettingsUiEvent.SetSimpleArt -> session.changeAppearance(look.copy(simpleArt = event.enabled))
            is SettingsUiEvent.SelectAccent -> {
                session.changeAppearance(look.copy(accent = event.hex))
                dialog.value = null
            }
            is SettingsUiEvent.SelectIncome -> {
                session.changeAppearance(look.copy(income = event.color))
                dialog.value = null
            }
            is SettingsUiEvent.SelectLogo -> session.changeAppearance(look.copy(logo = event.id))
            is SettingsUiEvent.ConfirmPhoto -> session.changeAppearance(
                look.copy(logo = "photo", photo = event.encodedPhoto, crop = event.crop)
            )
            is SettingsUiEvent.OpenDialog -> dialog.value = event.dialog
            SettingsUiEvent.CloseDialog -> dialog.value = null
            SettingsUiEvent.ResetAppearance -> {
                session.changeAppearance(Appearance())
                dialog.value = null
            }
        }
    }
}
