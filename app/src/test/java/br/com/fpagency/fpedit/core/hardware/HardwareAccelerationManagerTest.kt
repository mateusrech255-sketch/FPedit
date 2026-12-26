package br.com.fpagency.fpedit.core.hardware

import android.content.Context
import android.os.PowerManager
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareAccelerationManagerTest {

    @Test
    fun `preferredAiBackend prioritizes NPU then GPU then CPU`() {
        val npuCaps = HardwareCapabilities(
            socName = "MT6877",
            cpuCores = 8,
            hasArm64Neon = true,
            isLowRamDevice = false,
            memoryClassMb = 512,
            glEsVersion = "3.2",
            supportsAgslShaders = true,
            hasOpenCl = true,
            npuBackendName = "MediaTek Neuron APU (MT6877)",
            hasHardwareH264Encoder = true,
            hasHardwareHevcEncoder = true,
            hasHardwareAv1Encoder = false,
            hasPerformanceHintApi = true
        )
        assertEquals(AiComputeBackend.NPU, npuCaps.preferredAiBackend)
        assertTrue(npuCaps.formatSummaryLine().contains("MediaTek Neuron APU"))

        val gpuCaps = npuCaps.copy(npuBackendName = null)
        assertEquals(AiComputeBackend.GPU, gpuCaps.preferredAiBackend)

        val cpuCaps = gpuCaps.copy(hasOpenCl = false, supportsAgslShaders = false)
        assertEquals(AiComputeBackend.CPU, cpuCaps.preferredAiBackend)
    }

    @Test
    fun `thermal throttling lowers thumbnail and decoder concurrency`() {
        val powerManager: PowerManager = mockk(relaxed = true)
        val context: Context = mockk(relaxed = true)
        every { context.getSystemService(PowerManager::class.java) } returns powerManager
        every { powerManager.currentThermalStatus } returns PowerManager.THERMAL_STATUS_SEVERE

        val manager = HardwareAccelerationManager(context)
        assertTrue(manager.isThermallyThrottled())
        assertEquals(1, manager.recommendedThumbnailConcurrency())
        assertEquals(1, manager.recommendedDecoderConcurrency())
    }

    @Test
    fun `supportedExportFrameRates filters standard options up to 144fps and formats summary`() {
        val baseCaps = HardwareCapabilities(
            socName = "MT6877",
            cpuCores = 8,
            hasArm64Neon = true,
            isLowRamDevice = false,
            memoryClassMb = 512,
            glEsVersion = "3.2",
            supportsAgslShaders = true,
            hasOpenCl = true,
            npuBackendName = null,
            hasHardwareH264Encoder = true,
            hasHardwareHevcEncoder = true,
            hasHardwareAv1Encoder = false,
            hasPerformanceHintApi = true
        )

        assertEquals(listOf(24, 25, 30, 50, 60), baseCaps.copy(maxHardwareEncodeFps = 60).supportedExportFrameRates())
        assertEquals(listOf(24, 25, 30, 50, 60, 90, 120), baseCaps.copy(maxHardwareEncodeFps = 120).supportedExportFrameRates())
        assertEquals(listOf(24, 25, 30, 50, 60, 90, 120, 144), baseCaps.copy(maxHardwareEncodeFps = 144).supportedExportFrameRates())

        val summary = baseCaps.copy(
            maxDisplayRefreshRateHz = 120f,
            maxHardwareEncodeFps = 144
        ).formatSummaryLine()
        assertTrue(summary.contains("120Hz"))
        assertTrue(summary.contains("144fps"))
    }
}
