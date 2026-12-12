package br.com.fpagency.fpedit.data.project

import br.com.fpagency.fpedit.data.database.ProjectDao
import br.com.fpagency.fpedit.data.database.ProjectEntity
import br.com.fpagency.fpedit.domain.model.ExportSettings
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ProjectRepositoryTest {

    private val projectDao: ProjectDao = mockk(relaxed = true)
    private val repository = ProjectRepository(projectDao)

    private val sampleEntity = ProjectEntity(
        id = "proj-1",
        name = "Projeto Original",
        thumbnail = null,
        createdAt = 1000L,
        updatedAt = 1000L,
        durationUs = 5000000L,
        width = 1080,
        height = 1920,
        frameRate = 30,
        aspectRatio = 0.5625f,
        tracks = emptyList(),
        exportSettings = ExportSettings(
            format = "mp4",
            resolution = "1080p",
            frameRate = 30,
            bitrate = 10000,
            codec = "h264",
            watermarkEnabled = false,
            aiUpscalingEnabled = false,
            opticalFlowEnabled = false
        )
    )

    @Test
    fun `duplicateProject creates a copy with updated name and new ID`() = runTest {
        // Given
        coEvery { projectDao.getProjectById("proj-1") } returns sampleEntity
        val insertedSlot = slot<ProjectEntity>()
        coEvery { projectDao.insertProject(capture(insertedSlot)) } returns Unit

        // When
        repository.duplicateProject("proj-1")

        // Then
        coVerify(exactly = 1) { projectDao.insertProject(any()) }
        val inserted = insertedSlot.captured
        assertNotEquals("proj-1", inserted.id)
        assertEquals("Projeto Original (Cópia)", inserted.name)
        assertNotEquals(1000L, inserted.createdAt)
    }

    @Test
    fun `renameProject calls dao updateProjectName`() = runTest {
        // Given
        coEvery { projectDao.updateProjectName("proj-1", "Novo Nome", any()) } returns Unit

        // When
        repository.renameProject("proj-1", "Novo Nome")

        // Then
        coVerify(exactly = 1) { projectDao.updateProjectName(eq("proj-1"), eq("Novo Nome"), any()) }
    }

    @Test
    fun `deleteProject calls dao deleteById`() = runTest {
        // Given
        coEvery { projectDao.deleteById("proj-1") } returns Unit

        // When
        repository.deleteProject("proj-1")

        // Then
        coVerify(exactly = 1) { projectDao.deleteById("proj-1") }
    }
}
