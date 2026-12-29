package br.com.fpagency.fpedit.core.morphic.diagnostics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import br.com.fpagency.fpedit.core.morphic.materials.MorphicShaders
import br.com.fpagency.fpedit.core.morphic.performance.LocalMorphicWorkload
import br.com.fpagency.fpedit.core.morphic.performance.MorphicDeviceProbe
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQuality
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQualityMode
import br.com.fpagency.fpedit.core.morphic.performance.MorphicWorkload
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicHaptics
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicMotion
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicQuality
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPerformanceTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicThemeMode

/**
 * Retrato instantâneo local (zero telemetria, zero rede, zero benchmark contínuo) do estado
 * atual do FP Morphic Design System para exibição em telas de configuração e auditoria técnica.
 */
@Immutable
data class MorphicDiagnosticSnapshot(
    val activeQuality: MorphicQuality,
    val baselineQuality: MorphicQuality,
    val qualityModeLabel: String,
    val themeMode: MorphicThemeMode,
    val activeWorkload: MorphicWorkload,
    val agslSupported: Boolean,
    val agslActive: Boolean,
    val maxRefreshHz: Float,
    val targetFrameBudgetMs: Float,
    val cpuCores: Int,
    val memoryClassMb: Int,
    val reducedMotion: Boolean,
    val hapticsEnabled: Boolean,
)

/** Constrói sob demanda um [MorphicDiagnosticSnapshot] com dados reais do aparelho e do tema. */
@Composable
fun rememberMorphicDiagnosticSnapshot(qualityMode: MorphicQualityMode): MorphicDiagnosticSnapshot {
    val context = LocalContext.current
    val palette = LocalMorphicPalette.current
    val quality = LocalMorphicQuality.current
    val motion = LocalMorphicMotion.current
    val haptics = LocalMorphicHaptics.current
    val workload = LocalMorphicWorkload.current.current

    val profile = remember(context) { MorphicDeviceProbe.profile(context) }
    val baseline = remember(profile) { profile.baselineQuality() }
    val modeLabel = when (qualityMode) {
        MorphicQualityMode.Auto -> "Morphic Auto"
        is MorphicQualityMode.Fixed -> qualityMode.quality.displayName
    }
    val agslSupported = profile.supportsAgsl && MorphicShaders.isAvailable

    return remember(
        quality, baseline, modeLabel, palette.mode, workload,
        agslSupported, profile.maxRefreshHz, profile.cpuCores, profile.memoryClassMb,
        motion.reducedMotion, haptics.enabled,
    ) {
        MorphicDiagnosticSnapshot(
            activeQuality = quality,
            baselineQuality = baseline,
            qualityModeLabel = modeLabel,
            themeMode = palette.mode,
            activeWorkload = workload,
            agslSupported = agslSupported,
            agslActive = agslSupported && quality.features.runtimeShader,
            maxRefreshHz = profile.maxRefreshHz,
            targetFrameBudgetMs = MorphicPerformanceTokens.frameBudgetMs(profile.maxRefreshHz),
            cpuCores = profile.cpuCores,
            memoryClassMb = profile.memoryClassMb,
            reducedMotion = motion.reducedMotion,
            hapticsEnabled = haptics.enabled,
        )
    }
}
