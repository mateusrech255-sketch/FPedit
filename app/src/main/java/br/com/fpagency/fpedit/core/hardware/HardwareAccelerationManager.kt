package br.com.fpagency.fpedit.core.hardware

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.os.PerformanceHintManager
import android.os.PowerManager
import android.os.Process
import android.view.Display
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class AiComputeBackend(val label: String) {
    NPU("NPU / APU Dedicada"),
    GPU("GPU (OpenGL / OpenCL)"),
    CPU("CPU Multi-Core")
}

data class HardwareCapabilities(
    val socName: String,
    val cpuCores: Int,
    val hasArm64Neon: Boolean,
    val isLowRamDevice: Boolean,
    val memoryClassMb: Int,
    val glEsVersion: String,
    val supportsAgslShaders: Boolean,
    val hasOpenCl: Boolean,
    val npuBackendName: String?,
    val hasHardwareH264Encoder: Boolean,
    val hasHardwareHevcEncoder: Boolean,
    val hasHardwareAv1Encoder: Boolean,
    val hasPerformanceHintApi: Boolean,
    val maxDisplayRefreshRateHz: Float = 60f,
    val maxHardwareEncodeFps: Int = 60
) {
    val preferredAiBackend: AiComputeBackend
        get() = when {
            npuBackendName != null -> AiComputeBackend.NPU
            hasOpenCl || supportsAgslShaders -> AiComputeBackend.GPU
            else -> AiComputeBackend.CPU
        }

    fun supportedExportFrameRates(): List<Int> {
        val standard = listOf(24, 25, 30, 50, 60, 90, 120, 144)
        return standard.filter { it <= maxHardwareEncodeFps.coerceAtLeast(60) }
    }

    fun formatSummaryLine(): String {
        val npuLabel = npuBackendName ?: "Fallback GPU/CPU"
        val gpuFlags = buildList {
            add("GLES $glEsVersion")
            if (supportsAgslShaders) add("AGSL")
            if (hasOpenCl) add("OpenCL")
        }.joinToString(" + ")
        return "CPU: $cpuCores núcleos${if (hasArm64Neon) " (ARM64 NEON)" else ""}\n" +
            "GPU: $gpuFlags\n" +
            "NPU/IA: $npuLabel\n" +
            "Tela: até ${maxDisplayRefreshRateHz.toInt()}Hz | Encode HW: ${buildCodecSummary()} (até ${maxHardwareEncodeFps}fps)"
    }

    private fun buildCodecSummary(): String {
        val codecs = buildList {
            if (hasHardwareH264Encoder) add("H.264")
            if (hasHardwareHevcEncoder) add("HEVC")
            if (hasHardwareAv1Encoder) add("AV1")
        }
        return if (codecs.isEmpty()) "Software fallback" else codecs.joinToString(", ")
    }
}

/**
 * Centraliza a detecção real de capacidades de CPU, GPU e NPU do aparelho,
 * controla concorrência sensível ao estado térmico (ADPF) e fornece
 * sessões de PerformanceHintManager para cargas intensivas de mídia/IA.
 */
@Singleton
class HardwareAccelerationManager @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    val capabilities: HardwareCapabilities by lazy { probeHardwareCapabilities() }

    val cpuWorkerDispatcher: CoroutineDispatcher by lazy {
        val parallelism = recommendedCpuParallelism()
        Dispatchers.Default.limitedParallelism(parallelism)
    }

    val singleCpuInferenceDispatcher: CoroutineDispatcher by lazy {
        Dispatchers.Default.limitedParallelism(1)
    }

    fun currentThermalStatus(): Int {
        return runCatching {
            val pm = context.getSystemService(PowerManager::class.java)
            pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
        }.getOrDefault(PowerManager.THERMAL_STATUS_NONE)
    }

    fun isThermallyThrottled(): Boolean {
        return currentThermalStatus() >= PowerManager.THERMAL_STATUS_SEVERE
    }

    fun recommendedCpuParallelism(): Int {
        val cores = capabilities.cpuCores
        val base = when {
            capabilities.isLowRamDevice -> 2
            cores >= 8 -> 4
            cores >= 4 -> 3
            else -> 2
        }
        return if (isThermallyThrottled()) (base - 1).coerceAtLeast(1) else base
    }

    fun recommendedThumbnailConcurrency(): Int {
        return when {
            isThermallyThrottled() -> 1
            capabilities.isLowRamDevice -> 1
            capabilities.cpuCores >= 6 -> 3
            else -> 2
        }
    }

    fun recommendedDecoderConcurrency(): Int {
        return if (isThermallyThrottled() || capabilities.isLowRamDevice) 1 else 2
    }

    /**
     * Executa um bloco pesado na thread atual reportando dica de desempenho via ADPF
     * (PerformanceHintManager, API 31+) quando suportado pelo SoC.
     */
    inline fun <T> withCpuPerformanceHint(
        targetDurationMs: Long = 16L,
        crossinline block: () -> T
    ): T {
        val session = startHintSessionForCurrentThread(targetDurationMs)
        val startNs = System.nanoTime()
        return try {
            block()
        } finally {
            if (session != null) {
                val elapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1L)
                runCatching { session.reportActualWorkDuration(elapsedNs) }
                runCatching { session.close() }
            }
        }
    }

    fun startHintSessionForCurrentThread(targetDurationMs: Long = 16L): PerformanceHintManager.Session? {
        return runCatching {
            val phm = context.getSystemService(PerformanceHintManager::class.java) ?: return null
            val tid = Process.myTid()
            val targetNs = (targetDurationMs.coerceAtLeast(1L)) * 1_000_000L
            phm.createHintSession(intArrayOf(tid), targetNs)
        }.getOrNull()
    }

    private fun probeHardwareCapabilities(): HardwareCapabilities {
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val hasArm64 = Build.SUPPORTED_ABIS.any { it.contains("arm64", ignoreCase = true) }

        val am = runCatching { context.getSystemService(ActivityManager::class.java) }.getOrNull()
        val isLowRam = runCatching { am?.isLowRamDevice == true }.getOrDefault(false)
        val memClass = runCatching { am?.memoryClass ?: 256 }.getOrDefault(256)
        val glEs = runCatching {
            val info = am?.deviceConfigurationInfo
            val ver = info?.reqGlEsVersion ?: 0x20000
            val major = (ver shr 16) and 0xFFFF
            val minor = ver and 0xFFFF
            "$major.$minor"
        }.getOrDefault("3.0")

        val socRaw = Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN } ?: Build.HARDWARE

        val hasOpenCl = hasVendorLib("libOpenCL.so")
        val npuName = detectNpuDriver(socRaw)

        var hwH264 = false
        var hwHevc = false
        var hwAv1 = false
        var maxHwFps = 60
        runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            for (codec in list) {
                if (!codec.isEncoder || !codec.isHardwareAccelerated) continue
                for (type in codec.supportedTypes) {
                    val isVideoTarget = when {
                        type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) -> {
                            hwH264 = true
                            true
                        }
                        type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true) -> {
                            hwHevc = true
                            true
                        }
                        type.equals(MediaFormat.MIMETYPE_VIDEO_AV1, ignoreCase = true) -> {
                            hwAv1 = true
                            true
                        }
                        else -> false
                    }
                    if (isVideoTarget) {
                        runCatching {
                            val caps = codec.getCapabilitiesForType(type)?.videoCapabilities
                            val upper = caps?.getSupportedFrameRatesFor(1920, 1080)?.upper?.toInt()
                                ?: caps?.supportedFrameRates?.upper
                            if (upper != null && upper > maxHwFps) {
                                maxHwFps = upper
                            }
                        }
                    }
                }
            }
        }
        val clampedHwFps = when {
            maxHwFps >= 144 -> 144
            maxHwFps >= 120 -> 120
            maxHwFps >= 90 -> 90
            else -> 60
        }

        val maxRefreshHz = runCatching {
            val dm = context.getSystemService(DisplayManager::class.java)
            val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
            display?.supportedModes
                ?.maxOfOrNull { it.refreshRate }
                ?.coerceIn(60f, 144f)
                ?: 60f
        }.getOrDefault(60f)

        val hasHintApi = runCatching {
            context.getSystemService(PerformanceHintManager::class.java) != null
        }.getOrDefault(false)

        return HardwareCapabilities(
            socName = socRaw,
            cpuCores = cores,
            hasArm64Neon = hasArm64,
            isLowRamDevice = isLowRam,
            memoryClassMb = memClass,
            glEsVersion = glEs,
            supportsAgslShaders = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
            hasOpenCl = hasOpenCl,
            npuBackendName = npuName,
            hasHardwareH264Encoder = hwH264,
            hasHardwareHevcEncoder = hwHevc,
            hasHardwareAv1Encoder = hwAv1,
            hasPerformanceHintApi = hasHintApi,
            maxDisplayRefreshRateHz = maxRefreshHz,
            maxHardwareEncodeFps = clampedHwFps
        )
    }

    private fun detectNpuDriver(socName: String): String? {
        val socLower = socName.lowercase()
        return when {
            hasAnyVendorLib("libneuron_runtime.5.so", "libneuron_runtime.so", "libneuron_graph_delegate.mtk.so", "libapusys.so") ->
                "MediaTek Neuron APU ($socName)"
            hasAnyVendorLib("libQnnHtp.so", "libQnnHtpPrepare.so", "libcdsprpc.so") ->
                "Qualcomm Hexagon NPU ($socName)"
            hasAnyVendorLib("libeden.so", "libenn_user.so", "libenn_public.so") ->
                "Samsung Exynos NPU ($socName)"
            socLower.contains("tensor") || socLower.startsWith("gs") || socLower.contains("zuma") ->
                "Google Tensor TPU ($socName)"
            else -> null
        }
    }

    private fun hasVendorLib(fileName: String): Boolean {
        val dirs = arrayOf("/vendor/lib64", "/system/vendor/lib64", "/vendor/lib", "/system/vendor/lib")
        return dirs.any { dir ->
            runCatching { File(dir, fileName).exists() }.getOrDefault(false)
        }
    }

    private fun hasAnyVendorLib(vararg fileNames: String): Boolean {
        return fileNames.any { hasVendorLib(it) }
    }
}
