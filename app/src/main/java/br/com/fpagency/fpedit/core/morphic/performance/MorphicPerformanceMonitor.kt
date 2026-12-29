package br.com.fpagency.fpedit.core.morphic.performance

import android.app.Activity
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.SystemClock
import android.view.Display
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPerformanceTokens
import kotlinx.coroutines.delay

/** Sonda o hardware uma única vez (sem benchmark, sem alocação recorrente). */
object MorphicDeviceProbe {
    @Volatile private var cached: MorphicDeviceProfile? = null

    fun profile(context: Context): MorphicDeviceProfile {
        cached?.let { return it }
        val app = context.applicationContext
        val am = runCatching { app.getSystemService(ActivityManager::class.java) }.getOrNull()
        val refresh = runCatching {
            app.getSystemService(DisplayManager::class.java)
                ?.getDisplay(Display.DEFAULT_DISPLAY)
                ?.supportedModes?.maxOfOrNull { it.refreshRate }
        }.getOrNull() ?: 60f
        return MorphicDeviceProfile(
            sdkInt = Build.VERSION.SDK_INT,
            memoryClassMb = runCatching { am?.memoryClass }.getOrNull() ?: 256,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            isLowRamDevice = runCatching { am?.isLowRamDevice == true }.getOrDefault(false),
            maxRefreshHz = refresh,
        ).also { cached = it }
    }
}

/**
 * Janela deslizante de quadros sem alocação (anel de booleanos em `BooleanArray`).
 * Thread-safe o suficiente para um produtor (thread de métricas) e um consumidor (tick de 1 Hz).
 */
internal class MorphicJankWindow(private val size: Int = MorphicPerformanceTokens.frameWindow) {
    private val ring = BooleanArray(size)
    private var index = 0
    @Volatile private var count = 0
    @Volatile private var janky = 0

    @Synchronized fun record(isJank: Boolean) {
        if (count == size && ring[index]) janky--
        ring[index] = isJank
        if (isJank) janky++
        index = (index + 1) % size
        if (count < size) count++
    }

    @Synchronized fun reset() {
        index = 0; count = 0; janky = 0
        ring.fill(false)
    }

    val sampled: Int get() = count
    val ratio: Float get() = if (count == 0) 0f else janky.toFloat() / count
}

/**
 * Coleta sinais reais do sistema: térmico (listener), economia de bateria (broadcast), pressão de memória
 * (ComponentCallbacks2) e jank (FrameMetrics em HandlerThread dedicada — nada roda na main thread).
 * Sem telemetria: nada sai do processo.
 */
@Stable
class MorphicSignalMonitor(context: Context) {
    private val app = context.applicationContext
    private val power = app.getSystemService(PowerManager::class.java)
    private val jank = MorphicJankWindow()

    @Volatile private var thermal = runCatching { power?.currentThermalStatus ?: 0 }.getOrDefault(0)
    @Volatile private var powerSave = runCatching { power?.isPowerSaveMode == true }.getOrDefault(false)
    @Volatile private var memoryCriticalUntil = 0L

    private var thread: HandlerThread? = null
    private var window: Window? = null
    private var frameListener: Window.OnFrameMetricsAvailableListener? = null
    private var thermalListener: PowerManager.OnThermalStatusChangedListener? = null
    private var started = false

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            powerSave = runCatching { power?.isPowerSaveMode == true }.getOrDefault(false)
        }
    }

    private val memoryCallbacks = object : ComponentCallbacks2 {
        override fun onTrimMemory(level: Int) {
            if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) {
                memoryCriticalUntil = SystemClock.elapsedRealtime() + MEMORY_CRITICAL_HOLD_MS
            }
        }
        override fun onConfigurationChanged(newConfig: Configuration) = Unit
        @Deprecated("Deprecated in Java")
        override fun onLowMemory() {
            memoryCriticalUntil = SystemClock.elapsedRealtime() + MEMORY_CRITICAL_HOLD_MS
        }
    }

    fun start(window: Window?, trackFrames: Boolean) {
        if (started) return
        started = true
        thermalListener = PowerManager.OnThermalStatusChangedListener { thermal = it }.also {
            runCatching { power?.addThermalStatusListener(it) }
        }
        runCatching {
            app.registerReceiver(powerReceiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        }
        app.registerComponentCallbacks(memoryCallbacks)
        if (trackFrames && window != null) {
            val t = HandlerThread("morphic-frames").also { it.start() }
            thread = t
            this.window = window
            val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
                val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
                val deadline = metrics.getMetric(FrameMetrics.DEADLINE)
                if (deadline > 0L) jank.record(total > deadline)
            }
            frameListener = listener
            runCatching { window.addOnFrameMetricsAvailableListener(listener, Handler(t.looper)) }
        }
    }

    fun stop() {
        if (!started) return
        started = false
        thermalListener?.let { runCatching { power?.removeThermalStatusListener(it) } }
        thermalListener = null
        runCatching { app.unregisterReceiver(powerReceiver) }
        runCatching { app.unregisterComponentCallbacks(memoryCallbacks) }
        frameListener?.let { l -> window?.let { runCatching { it.removeOnFrameMetricsAvailableListener(l) } } }
        frameListener = null
        window = null
        thread?.quitSafely()
        thread = null
    }

    fun resetFrameWindow() = jank.reset()

    fun snapshot(workload: MorphicWorkload): MorphicRuntimeSignals = MorphicRuntimeSignals(
        thermalStatus = thermal,
        powerSave = powerSave,
        memoryCritical = SystemClock.elapsedRealtime() < memoryCriticalUntil,
        workload = workload,
        jankRatio = jank.ratio,
        sampledFrames = jank.sampled,
    )

    private companion object {
        const val MEMORY_CRITICAL_HOLD_MS = 30_000L
    }
}

/** Estado observável da qualidade efetiva. Leituras em Compose invalidam apenas quem lê. */
@Stable
class MorphicQualityController(
    private val governor: MorphicQualityGovernor,
) {
    var quality: MorphicQuality by mutableStateOf(governor.current)
        private set

    internal fun tick(mode: MorphicQualityMode, signals: MorphicRuntimeSignals, nowMs: Long): Boolean {
        val next = governor.update(mode, signals, nowMs)
        if (next != quality) {
            quality = next
            return true
        }
        return false
    }
}

private tailrec fun Context.findWindow(): Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.findWindow()
    else -> null
}

/**
 * Cria o controlador de qualidade e roda o laço de avaliação (1 Hz, trivial: uma leitura de sinais + regras).
 * O monitor de quadros só é ativado em modo Auto (em modo fixo o jank não é usado).
 */
@Composable
fun rememberMorphicQualityController(
    mode: MorphicQualityMode,
    workload: MorphicWorkloadRegistry,
): MorphicQualityController {
    val context = LocalContext.current
    val view = LocalView.current
    val profile = remember(context) { MorphicDeviceProbe.profile(context) }
    val baseline = remember(profile) { profile.baselineQuality() }
    val controller = remember(baseline) {
        MorphicQualityController(MorphicQualityGovernor(baseline = baseline, initial = initialFor(baseline)))
    }
    val monitor = remember(context) { MorphicSignalMonitor(context) }
    val trackFrames = mode is MorphicQualityMode.Auto

    DisposableEffect(monitor, trackFrames, view) {
        monitor.start(view.context.findWindow(), trackFrames)
        onDispose { monitor.stop() }
    }
    LaunchedEffect(controller, monitor, mode) {
        while (true) {
            val signals = monitor.snapshot(workload.current)
            if (controller.tick(mode, signals, SystemClock.elapsedRealtime())) monitor.resetFrameWindow()
            delay(MorphicPerformanceTokens.signalTickMs)
        }
    }
    return controller
}

/** Inicia em Balanced (ou menos) para a primeira renderização ser sempre barata; sobe por histerese. */
private fun initialFor(baseline: MorphicQuality): MorphicQuality = baseline.cappedAt(MorphicQuality.Balanced)
