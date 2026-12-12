package br.com.fpagency.fpedit.domain.export

import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import kotlinx.coroutines.flow.Flow

interface ExportRepository {
    fun exportProject(project: Project, settings: ExportSettings): Flow<ExportState>
    fun cancelExport()
}
