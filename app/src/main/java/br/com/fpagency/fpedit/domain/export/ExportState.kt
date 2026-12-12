package br.com.fpagency.fpedit.domain.export

sealed class ExportState {
    data object Idle : ExportState()
    data object Validating : ExportState()
    data class Exporting(val progress: Float) : ExportState()
    data class Completed(val outputUriString: String) : ExportState()
    data class Failed(val errorMessage: String) : ExportState()
}
