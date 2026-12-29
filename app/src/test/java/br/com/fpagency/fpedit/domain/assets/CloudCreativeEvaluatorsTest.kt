package br.com.fpagency.fpedit.domain.assets

import br.com.fpagency.fpedit.domain.model.VideoFxEvaluator
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudCreativeEvaluatorsTest {

    @After
    fun tearDown() {
        CloudAssetRuntimeRegistry.clearAll()
    }

    @Test
    fun `CloudFilterPayload converts 4x5 row-major matrix to 4x4 GL column-major matrix`() {
        val filter = CloudFilterPayload(
            matrixRowMajor4x5 = listOf(
                1.2f, 0.1f, 0.0f, 0f, 25.5f,
                0.0f, 0.9f, 0.2f, 0f, -25.5f,
                0.3f, 0.0f, 1.1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val gl = filter.toGlColumnMajor4x4()
        assertNotNull(gl)
        assertEquals(16, gl!!.size)
        assertEquals(1.2f, gl[0], 0.001f)
        assertEquals(0.9f, gl[5], 0.001f)
        assertEquals(1.1f, gl[10], 0.001f)
        assertEquals(0.1f, gl[12], 0.001f)
        assertEquals(-0.1f, gl[13], 0.001f)
        assertEquals(1f, gl[15], 0.001f)
    }

    @Test
    fun `VideoFxEvaluator evaluates registered cloud effect`() {
        CloudAssetRuntimeRegistry.registerEffect(
            "cloud_fx_test",
            CloudEffectPayload(
                shakeStrength = 0.8f,
                zoomStrength = 0.15f,
                glitchStrength = 0.7f,
                neonStrength = 0.9f
            )
        )

        val evaluated = VideoFxEvaluator.evaluate(listOf("cloud_fx_test"), localTimeUs = 250_000L)

        assertTrue(evaluated.hasAny())
        assertTrue(evaluated.glitchStrength > 0.2f)
        assertEquals(0.9f, evaluated.neonStrength, 0.001f)
        assertTrue(evaluated.zoomMultiplier > 1.0f)
    }

    @Test
    fun `TransitionEvaluator evaluates registered cloud transition geometry and overlay`() {
        CloudAssetRuntimeRegistry.registerTransition(
            "cloud_trans_test",
            CloudTransitionPayload(
                kind = "zoom_punch",
                defaultDurationUs = 450_000L,
                startScale = 1.6f,
                endScale = 1.0f,
                offsetXStart = -0.5f,
                rotationStartDeg = -15f,
                overlayColorHex = "#FF9F43",
                overlayPeakAlpha = 0.8f
            )
        )

        assertTrue(TransitionEvaluator.hasGeometricMotion("cloud_trans_test"))
        val mid = TransitionEvaluator.evaluate("cloud_trans_test", progress = 0.5f)
        assertTrue(mid.scaleMultiplier > 1.0f && mid.scaleMultiplier < 1.6f)
        assertTrue(mid.offsetXFraction < 0f)
        assertTrue(mid.rotationDegrees < 0f)
        assertEquals("#FF9F43", mid.overlayColorHex)
        assertTrue(mid.overlayAlpha > 0.5f)

        val end = TransitionEvaluator.evaluate("cloud_trans_test", progress = 1.0f)
        assertEquals(1.0f, end.scaleMultiplier, 0.001f)
        assertEquals(0f, end.overlayAlpha, 0.001f)
    }
}
