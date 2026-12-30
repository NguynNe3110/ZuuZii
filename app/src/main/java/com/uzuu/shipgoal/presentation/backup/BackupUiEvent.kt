package com.uzuu.shipgoal.presentation.backup

import android.net.Uri

sealed interface BackupUiEvent {
    data class ExportFile(val uri: Uri) : BackupUiEvent
    data class ImportFile(val uri: Uri) : BackupUiEvent
    data class EditJson(val text: String) : BackupUiEvent
    data object ToggleManual : BackupUiEvent
    data object CopyJson : BackupUiEvent
    data object ImportJson : BackupUiEvent
    data object CancelRestore : BackupUiEvent
    data object ConfirmRestore : BackupUiEvent
    data object Close : BackupUiEvent
}
