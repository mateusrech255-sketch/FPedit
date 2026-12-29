package br.com.fpagency.fpedit.core.morphic

import br.com.fpagency.fpedit.core.morphic.brand.FPAgencyBrand
import br.com.fpagency.fpedit.core.morphic.context.MorphicContentType
import br.com.fpagency.fpedit.core.morphic.context.MorphicContextEngine
import br.com.fpagency.fpedit.core.morphic.context.MorphicContextState
import br.com.fpagency.fpedit.core.morphic.context.MorphicEditingState
import br.com.fpagency.fpedit.core.morphic.context.MorphicScreenKind
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.materials.MorphicSurfaceStyle
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBarGeometry
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQuality
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQualityGovernor
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQualityMode
import br.com.fpagency.fpedit.core.morphic.performance.MorphicRuntimeSignals
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicThemeMode
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Microbenchmark JVM determinístico (sem alocação de GPU/Android) para acompanhar
 * o custo de CPU puro das funções críticas do FP Morphic Design System.
 */
class MorphicEngineMicrobenchmarkTest {

    @Test
    fun `measure core engine CPU cost per operation`() {
        val palette = MorphicPalette.resolve(FPAgencyBrand, MorphicThemeMode.Dark)
        val gov = MorphicQualityGovernor(baseline = MorphicQuality.Ultra, initial = MorphicQuality.Balanced)
        val centers = floatArrayOf(54f, 162f, 270f, 378f, 486f)
        val signals = MorphicRuntimeSignals(jankRatio = 0.02f, sampledFrames = 120)
        val ctxState = MorphicContextState(
            screen = MorphicScreenKind.Editor,
            editingState = MorphicEditingState.RealTimePlayback,
            contentType = MorphicContentType.Video,
        )

        val iterations = 50_000
        // Warm-up
        repeat(5_000) {
            MorphicSurfaceStyle.resolve(MorphicMaterials.Adaptive, palette, MorphicQuality.Ultra, MorphicShapeTokens.shapeMd, MorphicElevation.Floating, it % 2 == 0)
            gov.update(MorphicQualityMode.Auto, signals, it.toLong())
            MorphicContextEngine.evaluate(ctxState)
            MorphicBarGeometry.interpolate(centers, 5, (it % 40) / 10f)
        }

        val tStyle = measureNs(iterations) { i ->
            MorphicSurfaceStyle.resolve(MorphicMaterials.Adaptive, palette, MorphicQuality.Ultra, MorphicShapeTokens.shapeMd, MorphicElevation.Floating, i % 2 == 0)
        }
        val tGov = measureNs(iterations) { i ->
            gov.update(MorphicQualityMode.Auto, signals, 100_000L + i)
        }
        val tCtx = measureNs(iterations) {
            MorphicContextEngine.evaluate(ctxState)
        }
        val tGeo = measureNs(iterations) { i ->
            MorphicBarGeometry.interpolate(centers, 5, (i % 40) / 10f)
        }

        println("MORPHIC_BENCH surfaceStyleResolve_ns=$tStyle governorUpdate_ns=$tGov contextEval_ns=$tCtx barInterpolate_ns=$tGeo")

        // Guard rails generosos para evitar falhas em CI/máquinas carregadas
        assertTrue("surfaceStyleResolve too slow: ${tStyle}ns", tStyle < 200_000L)
        assertTrue("governorUpdate too slow: ${tGov}ns", tGov < 50_000L)
        assertTrue("contextEval too slow: ${tCtx}ns", tCtx < 50_000L)
        assertTrue("barInterpolate too slow: ${tGeo}ns", tGeo < 20_000L)
    }

    private inline fun measureNs(iterations: Int, block: (Int) -> Any): Long {
        var sink = 0
        val start = System.nanoTime()
        for (i in 0 until iterations) {
            sink = sink xor block(i).hashCode()
        }
        val elapsed = System.nanoTime() - start
        if (sink == Int.MIN_VALUE) println(sink)
        return elapsed / iterations
    }
}
