package br.com.fpagency.fpedit.data.project

import br.com.fpagency.fpedit.data.database.ProjectDao
import br.com.fpagency.fpedit.data.database.ProjectEntity
import br.com.fpagency.fpedit.domain.model.Project
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProjectRepository @Inject constructor(
    private val projectDao: ProjectDao
) {
    fun getAllProjects(): Flow<List<Project>> {
        return projectDao.getAllProjectsFlow().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun createProject(project: Project) {
        projectDao.insertProject(ProjectEntity.fromDomain(project))
    }

    suspend fun getProjectById(id: String): Project? {
        return projectDao.getProjectById(id)?.toDomain()
    }

    suspend fun updateProject(project: Project) {
        projectDao.updateProject(ProjectEntity.fromDomain(project))
    }

    suspend fun duplicateProject(projectId: String) {
        val original = getProjectById(projectId) ?: return
        val now = System.currentTimeMillis()
        val duplicated = original.copy(
            id = UUID.randomUUID().toString(),
            name = "${original.name} (Cópia)",
            createdAt = now,
            updatedAt = now
        )
        createProject(duplicated)
    }

    suspend fun renameProject(projectId: String, newName: String) {
        projectDao.updateProjectName(projectId, newName)
    }

    suspend fun deleteProject(projectId: String) {
        projectDao.deleteById(projectId)
    }
}
