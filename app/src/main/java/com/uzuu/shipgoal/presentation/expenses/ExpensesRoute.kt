package com.uzuu.shipgoal.presentation.expenses

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun ExpensesRoute(expenses: ExpensesViewModel, wide: Boolean, innerPadding: PaddingValues) {
    val state by expenses.uiState.collectAsStateWithLifecycle()
    ExpensesScreen(state, wide, innerPadding, expenses::onEvent)
}
