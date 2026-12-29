package br.com.fpagency.fpedit.core.morphic

import br.com.fpagency.fpedit.core.morphic.performance.MorphicDeviceProfile
import br.com.fpagency.fpedit.core.morphic.performance.MorphicJankWindow
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQuality
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQualityGovernor
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQualityMode
import br.com.fpagency.fpedit.core.morphic.performance.MorphicRuntimeSignals
import br.com.fpagency.fpedit.core.morphic.performance.MorphicWorkload
import br.com.fpagency.fpedit.core.morphic.performance.MorphicWorkloadRegistry
import org.junit.Assert.assertEquals
import org.junit.Test

class MorphicAdaptivePerformanceTest {

    @Test
    fun `device profile baseline respects ram, cores and AGSL`() {
        assertEquals(
            MorphicQuality.Essential,
            MorphicDeviceProfile(sdkInt = 34, memoryClassMb = 128, cpuCores = 8, isLowRamDevice = true, maxRefreshHz = 60f).baselineQuality(),
        )
        assertEquals(
            MorphicQuality.Balanced,
            MorphicDeviceProfile(sdkInt = 34, memoryClassMb = 256, cpuCores = 6, isLowRamDevice = false, maxRefreshHz = 90f).baselineQuality(),
        )
        assertEquals(
            MorphicQuality.Advanced,
            MorphicDeviceProfile(sdkInt = 32, memoryClassMb = 512, cpuCores = 8, isLowRamDevice = false, maxRefreshHz = 120f).baselineQuality(),
        )
        assertEquals(
            MorphicQuality.Ultra,
            MorphicDeviceProfile(sdkInt = 35, memoryClassMb = 512, cpuCores = 8, isLowRamDevice = false, maxRefreshHz = 120f).baselineQuality(),
        )
    }

    @Test
    fun `hard ceilings clamp immediately for thermal, battery, memory and media workload`() {
        fun freshGov() = MorphicQualityGovernor(baseline = MorphicQuality.Ultra, initial = MorphicQuality.Ultra)
        assertEquals(
            MorphicQuality.Balanced,
            freshGov().update(MorphicQualityMode.Auto, MorphicRuntimeSignals(workload = MorphicWorkload.Playback), nowMs = 1_000L),
        )
        assertEquals(
            MorphicQuality.Essential,
            freshGov().update(MorphicQualityMode.Auto, MorphicRuntimeSignals(workload = MorphicWorkload.Intensive), nowMs = 1_100L),
        )
        assertEquals(
            MorphicQuality.Essential,
            freshGov().update(MorphicQualityMode.Fixed(MorphicQuality.Ultra), MorphicRuntimeSignals(thermalStatus = 3), nowMs = 1_200L),
        )
        assertEquals(
            MorphicQuality.Balanced,
            freshGov().update(MorphicQualityMode.Fixed(MorphicQuality.Ultra), MorphicRuntimeSignals(powerSave = true), nowMs = 1_300L),
        )
        assertEquals(
            MorphicQuality.Essential,
            freshGov().update(MorphicQualityMode.Fixed(MorphicQuality.Ultra), MorphicRuntimeSignals(memoryCritical = true), nowMs = 1_400L),
        )
    }

    @Test
    fun `auto governor downgrades on jank and upgrades one step after hysteresis dwell`() {
        val gov = MorphicQualityGovernor(baseline = MorphicQuality.Ultra, initial = MorphicQuality.Ultra)
        val janky = MorphicRuntimeSignals(jankRatio = 0.25f, sampledFrames = 100)
        assertEquals(MorphicQuality.Advanced, gov.update(MorphicQualityMode.Auto, janky, nowMs = 10_000L))

        val smooth = MorphicRuntimeSignals(jankRatio = 0.01f, sampledFrames = 100)
        // Before recovery dwell: stays Advanced
        assertEquals(MorphicQuality.Advanced, gov.update(MorphicQualityMode.Auto, smooth, nowMs = 15_000L))
        // After recovery dwell + upgrade dwell: climbs back to Ultra
        assertEquals(MorphicQuality.Ultra, gov.update(MorphicQualityMode.Auto, smooth, nowMs = 25_000L))
    }

    @Test
    fun `workload registry tracks reference counts and returns highest active workload`() {
        val registry = MorphicWorkloadRegistry()
        assertEquals(MorphicWorkload.Idle, registry.current)
        registry.acquire(MorphicWorkload.Playback)
        assertEquals(MorphicWorkload.Playback, registry.current)
        registry.acquire(MorphicWorkload.Intensive)
        assertEquals(MorphicWorkload.Intensive, registry.current)
        registry.release(MorphicWorkload.Intensive)
        assertEquals(MorphicWorkload.Playback, registry.current)
        registry.release(MorphicWorkload.Playback)
        assertEquals(MorphicWorkload.Idle, registry.current)
    }

    @Test
    fun `jank ring window calculates rolling ratio and resets cleanly`() {
        val win = MorphicJankWindow(size = 4)
        win.record(true)
        win.record(false)
        win.record(true)
        win.record(false)
        assertEquals(4, win.sampled)
        assertEquals(0.5f, win.ratio, 0.001f)
        win.record(false) // evicts oldest true
        assertEquals(0.25f, win.ratio, 0.001f)
        win.reset()
        assertEquals(0, win.sampled)
        assertEquals(0f, win.ratio, 0.001f)
    }
}
