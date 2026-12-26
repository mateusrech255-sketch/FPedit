package br.com.fpagency.fpedit.feature.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartReframeAnalyzerTest {

    @Test
    fun `computeReframeCanvasOffset shifts left-placed subject toward center`() {
        // Sujeito à esquerda (normalizedX = 0.2f) em vídeo 16:9 re-enquadrado para 9:16
        val (offsetX, offsetY) = MlKitSmartReframeAnalyzer.computeReframeCanvasOffset(
            subjectX = 0.2f,
            subjectY = 0.5f,
            scale = 1.32f,
            sourceAspectRatio = 16f / 9f,
            targetAspectRatio = 9f / 16f
        )

        // Para mover um sujeito à esquerda (x < 0.5) para o centro, o vídeo precisa deslocar à direita (> 0.5)
        assertTrue("offsetX=$offsetX deveria ser > 0.5f", offsetX > 0.5f)
        assertEquals(0.5f, offsetY, 0.01f)
    }

    @Test
    fun `buildReframeFromObservations creates tracking keyframes when subject moves across clip`() {
        val observations = listOf(
            SubjectObservation(timeOffsetUs = 0L, normalizedX = 0.25f, normalizedY = 0.5f, subjectWidthFraction = 0.2f, usedMlModel = true),
            SubjectObservation(timeOffsetUs = 2_000_000L, normalizedX = 0.50f, normalizedY = 0.5f, subjectWidthFraction = 0.2f, usedMlModel = true),
            SubjectObservation(timeOffsetUs = 4_000_000L, normalizedX = 0.78f, normalizedY = 0.5f, subjectWidthFraction = 0.2f, usedMlModel = true)
        )

        val result = MlKitSmartReframeAnalyzer.buildReframeFromObservations(
            observations = observations,
            sourceAspectRatio = 16f / 9f,
            targetAspectRatio = 9f / 16f,
            detectedFacesCount = 3
        )

        assertEquals(3, result.detectedFacesCount)
        assertEquals(3, result.keyframes.size)
        assertTrue(result.keyframes.first().positionX > result.keyframes.last().positionX)
    }
}
