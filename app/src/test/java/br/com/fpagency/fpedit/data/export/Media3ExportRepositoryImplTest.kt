package br.com.fpagency.fpedit.data.export

import android.content.Context
import androidx.media3.common.util.UnstableApi
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import br.com.fpagency.fpedit.domain.export.ExportState
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@UnstableApi
class Media3ExportRepositoryImplTest {

    private lateinit var context: Context
    private lateinit var hardwareAccelerationManager: HardwareAccelerationManager
    private lateinit var repository: Media3ExportRepositoryImpl

    @Before
    fun setUp() {
        context = mockk(relaxed = true)
        hardwareAccelerationManager = mockk(relaxed = true)
        repository = Media3ExportRepositoryImpl(context, hardwareAccelerationManager)
    }

    @Test
    fun `exportProject with empty tracks returns Failed state`() = runTest {
        val project = Project(
            id = "p1",
            name = "Test Project",
            thumbnail = null,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            durationUs = 0L,
            width = 1920,
            height = 1080,
            frameRate = 30,
            aspectRatio = 16f / 9f,
            tracks = emptyList(),
            exportSettings = ExportSettings(
                format = "MP4",
                resolution = "1080p",
                frameRate = 30,
                bitrate = 10,
                codec = "H.264",
                watermarkEnabled = false,
                aiUpscalingEnabled = false,
                opticalFlowEnabled = false
            )
        )

        val states = repository.exportProject(project, project.exportSettings).toList()

        assertEquals(2, states.size)
        assertEquals(ExportState.Validating, states[0])
        assertTrue(states[1] is ExportState.Failed)
        val failed = states[1] as ExportState.Failed
        assertEquals("O projeto não possui faixas.", failed.errorMessage)
    }
}
