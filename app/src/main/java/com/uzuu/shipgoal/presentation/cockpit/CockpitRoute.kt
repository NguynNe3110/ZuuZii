package com.uzuu.shipgoal.presentation.cockpit

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uzuu.shipgoal.domain.model.Horizon

@Composable
internal fun CockpitRoute(
    cockpit: CockpitViewModel, wide: Boolean, innerPadding: PaddingValues,
    impactTrigger: Int, onTarget: (Offset) -> Unit,
    animate: (Long, Offset) -> Unit, openPlan: (Horizon) -> Unit
) {
    val state by cockpit.uiState.collectAsStateWithLifecycle()
    CockpitScreen(state, wide, innerPadding, impactTrigger, onTarget, openPlan,
        onEvent = { cockpit.onEvent(it) },
        onAdd = { quick, origin ->
            val value = quick ?: state.draftOrderAmount.toLongOrNull() ?: 0L
            val submitted = cockpit.onEvent(if (quick == null) CockpitUiEvent.Submit else CockpitUiEvent.Add(quick))
            if (submitted && value > 0L) animate(value, origin)
        }
    )
}
