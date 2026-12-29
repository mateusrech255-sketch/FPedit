package br.com.fpagency.fpedit.core.morphic

import br.com.fpagency.fpedit.core.morphic.context.MorphicContentType
import br.com.fpagency.fpedit.core.morphic.context.MorphicContextEngine
import br.com.fpagency.fpedit.core.morphic.context.MorphicContextState
import br.com.fpagency.fpedit.core.morphic.context.MorphicEditingState
import br.com.fpagency.fpedit.core.morphic.context.MorphicScreenKind
import br.com.fpagency.fpedit.core.morphic.context.MorphicTaskComplexity
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBarStyle
import br.com.fpagency.fpedit.core.morphic.performance.MorphicWorkload
import br.com.fpagency.fpedit.core.morphic.theme.MorphicWindowMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MorphicContextEngineTest {

    @Test
    fun `editor enforces Carbon material, Docked bar, color protection and Playback workload`() {
        val decision = MorphicContextEngine.evaluate(
            MorphicContextState(
                screen = MorphicScreenKind.Editor,
                editingState = MorphicEditingState.RealTimePlayback,
                contentType = MorphicContentType.Video,
            ),
        )
        assertEquals(MorphicWorkload.Playback, decision.workload)
        assertEquals(MorphicMaterials.Carbon, decision.recommendedMaterial)
        assertEquals(MorphicBarStyle.Docked, decision.barStyle)
        assertTrue(decision.protectColorAccuracy)
    }

    @Test
    fun `export heavy processing triggers Intensive workload and Matte material`() {
        val decision = MorphicContextEngine.evaluate(
            MorphicContextState(
                screen = MorphicScreenKind.Export,
                editingState = MorphicEditingState.HeavyProcessing,
                contentType = MorphicContentType.Video,
                taskComplexity = MorphicTaskComplexity.Critical,
            ),
        )
        assertEquals(MorphicWorkload.Intensive, decision.workload)
        assertEquals(MorphicMaterials.Matte, decision.recommendedMaterial)
        assertTrue(decision.protectColorAccuracy)
    }

    @Test
    fun `home adapts bar style by window width and compact height`() {
        val phone = MorphicContextEngine.evaluate(
            MorphicContextState(screen = MorphicScreenKind.Home, window = MorphicWindowMetrics(360f, 800f)),
        )
        assertEquals(MorphicWorkload.Idle, phone.workload)
        assertEquals(MorphicBarStyle.Auto, phone.barStyle)
        assertFalse(phone.protectColorAccuracy)
        assertFalse(phone.compactChrome)

        val tabletLandscape = MorphicContextEngine.evaluate(
            MorphicContextState(screen = MorphicScreenKind.Home, window = MorphicWindowMetrics(960f, 420f)),
        )
        assertEquals(MorphicBarStyle.Floating, tabletLandscape.barStyle)
        assertTrue(tabletLandscape.compactChrome)
    }
}
