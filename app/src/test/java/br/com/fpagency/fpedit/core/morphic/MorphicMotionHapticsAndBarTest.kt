package br.com.fpagency.fpedit.core.morphic

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import br.com.fpagency.fpedit.core.morphic.gestures.MorphicDragThresholdTracker
import br.com.fpagency.fpedit.core.morphic.gestures.MorphicSwipeDirection
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticGate
import br.com.fpagency.fpedit.core.morphic.motion.MorphicMotionPolicy
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBarGeometry
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBarMetrics
import br.com.fpagency.fpedit.core.morphic.physics.MorphicSpringPhysics
import br.com.fpagency.fpedit.core.morphic.theme.MorphicWindowMetrics
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPhysicsTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MorphicMotionHapticsAndBarTest {

    @Test
    fun `motion policy uses snap for zero scale, tween for reduced motion and spring normally`() {
        val instant = MorphicMotionPolicy(reducedMotion = false, animatorScale = 0f, intensity = 1f)
        assertTrue(instant.springSpec<Float>(MorphicPhysicsTokens.settle) is SnapSpec)

        val reduced = MorphicMotionPolicy(reducedMotion = true, animatorScale = 1f, intensity = 1f)
        assertTrue(reduced.springSpec<Float>(MorphicPhysicsTokens.settle) is TweenSpec)

        val full = MorphicMotionPolicy(reducedMotion = false, animatorScale = 1f, intensity = 1f)
        assertTrue(full.springSpec<Float>(MorphicPhysicsTokens.settle) is SpringSpec)
        assertEquals(MorphicPhysicsTokens.settle.dampingRatio, full.dampingFor(MorphicPhysicsTokens.settle), 0.001f)
        assertEquals(1f, MorphicMotionPolicy(false, 1f, 0f).dampingFor(MorphicPhysicsTokens.settle), 0.001f)
    }

    @Test
    fun `haptic gate throttles bursts within minimum interval`() {
        val gate = MorphicHapticGate(minIntervalMs = 45L)
        assertTrue(gate.allow(100L))
        assertFalse(gate.allow(120L))
        assertTrue(gate.allow(145L))
    }

    @Test
    fun `bar geometry interpolates safely, clamps overshoot and stretches by velocity`() {
        val centers = floatArrayOf(50f, 150f, 250f, 350f)
        assertEquals(100f, MorphicBarGeometry.interpolate(centers, 4, 0.5f), 0.01f)
        assertEquals(50f, MorphicBarGeometry.interpolate(centers, 4, -0.5f), 0.01f)
        assertEquals(350f, MorphicBarGeometry.interpolate(centers, 4, 4.2f), 0.01f)

        assertEquals(0f, MorphicBarGeometry.stretch(velocity = 10f, enabled = false), 0.001f)
        assertTrue(MorphicBarGeometry.stretch(velocity = 3f, enabled = true) > 0f)
        assertEquals(
            MorphicPhysicsTokens.indicatorMaxStretch,
            MorphicBarGeometry.stretch(velocity = 999f, enabled = true),
            0.001f,
        )

        assertEquals(1.5f, MorphicBarGeometry.fractionalIndexAt(200f, centers, 4), 0.01f)
        assertEquals(2, MorphicBarGeometry.nearestIndex(1.6f, 4))
        assertTrue(
            MorphicBarGeometry.crestHeight(10f, 1f, 6f, enabled = true) <
                MorphicBarGeometry.crestHeight(10f, 1f, 0f, enabled = true),
        )
    }

    @Test
    fun `bar metrics adapt to window class, landscape height and font scale`() {
        val phone = MorphicBarMetrics.resolve(MorphicWindowMetrics(360f, 800f), fontScale = 1f)
        assertFalse(phone.floating)
        assertFalse(phone.labelBeside)

        val tablet = MorphicBarMetrics.resolve(MorphicWindowMetrics(1024f, 768f), fontScale = 1f)
        assertTrue(tablet.floating)
        assertTrue(tablet.labelBeside)

        val landscape = MorphicBarMetrics.resolve(MorphicWindowMetrics(780f, 380f), fontScale = 1f)
        assertTrue(landscape.labelBeside)

        val largeFont = MorphicBarMetrics.resolve(MorphicWindowMetrics(360f, 800f), fontScale = 1.6f)
        assertTrue(largeFont.itemHeight > phone.itemHeight)
    }

    @Test
    fun `physics and drag threshold tracker behave deterministically`() {
        val displaced = MorphicSpringPhysics.elasticDisplacement(delta = 10_000f, resistance = 0.55f, maxDisplacement = 48f)
        assertTrue(displaced in 47f..48f)
        assertTrue(MorphicSpringPhysics.dynamicDamping(0.6f, velocity = 8f) > 0.6f)

        val tracker = MorphicDragThresholdTracker(thresholdPx = 24f)
        assertEquals(MorphicSwipeDirection.None, tracker.onDelta(10f))
        assertEquals(MorphicSwipeDirection.Positive, tracker.onDelta(15f))
        assertEquals(MorphicSwipeDirection.None, tracker.onDelta(5f)) // already fired
        tracker.reset()
        assertEquals(MorphicSwipeDirection.Negative, tracker.onDelta(-25f))
    }
}
