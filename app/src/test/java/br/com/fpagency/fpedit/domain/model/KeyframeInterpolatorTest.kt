package br.com.fpagency.fpedit.domain.model

import br.com.fpagency.fpedit.data.database.Converters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyframeInterpolatorTest {

    private val defaultFallback = KeyframeTransform(
        scale = 1.0f,
        positionX = 0.5f,
        positionY = 0.5f,
        rotation = 0.0f,
        opacity = 1.0f
    )

    @Test
    fun `evaluate returns fallback when keyframes list is empty`() {
        val result = KeyframeInterpolator.evaluate(emptyList(), 500_000L, defaultFallback)
        assertEquals(defaultFallback, result)
    }

    @Test
    fun `evaluate clamps before first and after last keyframe`() {
        val kfs = listOf(
            ClipKeyframe(id = "k1", timeOffsetUs = 1_000_000L, scale = 1.2f, positionX = 0.2f, opacity = 0.5f),
            ClipKeyframe(id = "k2", timeOffsetUs = 3_000_000L, scale = 2.0f, positionX = 0.8f, opacity = 1.0f)
        )

        val before = KeyframeInterpolator.evaluate(kfs, 0L, defaultFallback)
        assertEquals(1.2f, before.scale, 0.001f)
        assertEquals(0.2f, before.positionX, 0.001f)
        assertEquals(0.5f, before.opacity, 0.001f)

        val after = KeyframeInterpolator.evaluate(kfs, 5_000_000L, defaultFallback)
        assertEquals(2.0f, after.scale, 0.001f)
        assertEquals(0.8f, after.positionX, 0.001f)
        assertEquals(1.0f, after.opacity, 0.001f)
    }

    @Test
    fun `evaluate interpolates linearly between two keyframes`() {
        val kfs = listOf(
            ClipKeyframe(
                id = "k1",
                timeOffsetUs = 0L,
                scale = 1.0f,
                positionX = 0.2f,
                positionY = 0.2f,
                rotation = 0f,
                opacity = 0.0f,
                easing = KeyframeEasing.LINEAR
            ),
            ClipKeyframe(
                id = "k2",
                timeOffsetUs = 2_000_000L,
                scale = 2.0f,
                positionX = 0.8f,
                positionY = 0.6f,
                rotation = 90f,
                opacity = 1.0f
            )
        )

        val mid = KeyframeInterpolator.evaluate(kfs, 1_000_000L, defaultFallback)
        assertEquals(1.5f, mid.scale, 0.001f)
        assertEquals(0.5f, mid.positionX, 0.001f)
        assertEquals(0.4f, mid.positionY, 0.001f)
        assertEquals(45f, mid.rotation, 0.01f)
        assertEquals(0.5f, mid.opacity, 0.001f)
    }

    @Test
    fun `applyEasing curves satisfy boundary conditions and expected shapes`() {
        for (easing in KeyframeEasing.entries) {
            assertEquals("Start for $easing", 0f, KeyframeInterpolator.applyEasing(0f, easing), 0.001f)
            assertEquals("End for $easing", 1f, KeyframeInterpolator.applyEasing(1f, easing), 0.001f)
        }
        // EASE_IN começa mais devagar que linear no meio
        assertTrue(KeyframeInterpolator.applyEasing(0.5f, KeyframeEasing.EASE_IN) < 0.5f)
        // EASE_OUT começa mais rápido que linear no meio
        assertTrue(KeyframeInterpolator.applyEasing(0.5f, KeyframeEasing.EASE_OUT) > 0.5f)
        // EASE_IN_OUT passa exatamente por 0.5 no meio
        assertEquals(0.5f, KeyframeInterpolator.applyEasing(0.5f, KeyframeEasing.EASE_IN_OUT), 0.001f)
        // EASE_OUT_BACK possui leve overshoot (> 1f) antes de estabilizar em 1f
        assertTrue(KeyframeInterpolator.applyEasing(0.7f, KeyframeEasing.EASE_OUT_BACK) > 1.0f)
    }

    @Test
    fun `upsertKeyframe updates existing keyframe within tolerance instead of duplicating`() {
        val initial = listOf(
            ClipKeyframe(id = "k1", timeOffsetUs = 1_000_000L, scale = 1.0f)
        )
        val updated = KeyframeInterpolator.upsertKeyframe(
            keyframes = initial,
            localTimeUs = 1_030_000L, // dentro da tolerância de 65ms
            transform = KeyframeTransform(scale = 1.8f, positionX = 0.6f, positionY = 0.4f, rotation = 30f, opacity = 0.9f)
        )
        assertEquals(1, updated.size)
        assertEquals("k1", updated.first().id)
        assertEquals(1.8f, updated.first().scale, 0.001f)
        assertEquals(30f, updated.first().rotation, 0.01f)
    }

    @Test
    fun `splitKeyframes preserves smooth animation across split point`() {
        val kfs = listOf(
            ClipKeyframe(id = "k1", timeOffsetUs = 0L, scale = 1.0f, positionX = 0.2f),
            ClipKeyframe(id = "k2", timeOffsetUs = 4_000_000L, scale = 2.0f, positionX = 0.8f)
        )

        val (left, right) = KeyframeInterpolator.splitKeyframes(kfs, 2_000_000L, defaultFallback)

        assertEquals(2, left.size)
        assertEquals(0L, left[0].timeOffsetUs)
        assertEquals(2_000_000L, left[1].timeOffsetUs)
        assertEquals(1.5f, left[1].scale, 0.001f)
        assertEquals(0.5f, left[1].positionX, 0.001f)

        assertEquals(2, right.size)
        assertEquals(0L, right[0].timeOffsetUs)
        assertEquals(1.5f, right[0].scale, 0.001f)
        assertEquals(2_000_000L, right[1].timeOffsetUs)
        assertEquals(2.0f, right[1].scale, 0.001f)
    }

    @Test
    fun `trimKeyframes shifts and filters out of range keyframes`() {
        val kfs = listOf(
            ClipKeyframe(id = "k1", timeOffsetUs = 200_000L, scale = 1.0f),
            ClipKeyframe(id = "k2", timeOffsetUs = 1_500_000L, scale = 1.5f),
            ClipKeyframe(id = "k3", timeOffsetUs = 4_000_000L, scale = 2.0f)
        )

        val trimmed = KeyframeInterpolator.trimKeyframes(
            keyframes = kfs,
            deltaStartUs = 500_000L,
            newDurationUs = 2_000_000L
        )
        assertEquals(1, trimmed.size)
        assertEquals("k2", trimmed.first().id)
        assertEquals(1_000_000L, trimmed.first().timeOffsetUs)
    }

    @Test
    fun `findPreviousKeyframe and findNextKeyframe navigate accurately`() {
        val clip = VideoClip(
            id = "v1",
            sourceUri = "file://v.mp4",
            startPositionUs = 1_000_000L,
            sourceStartUs = 0L,
            sourceEndUs = 5_000_000L,
            durationUs = 5_000_000L,
            playbackSpeed = 1f,
            volume = 1f,
            rotation = 0,
            keyframes = listOf(
                ClipKeyframe(id = "k1", timeOffsetUs = 500_000L),
                ClipKeyframe(id = "k2", timeOffsetUs = 2_000_000L),
                ClipKeyframe(id = "k3", timeOffsetUs = 4_000_000L)
            )
        )

        // Playhead em 3.0s (offset local = 2.0s -> exatamente em k2)
        val prev = KeyframeInterpolator.findPreviousKeyframe(clip, 3_000_000L)
        val next = KeyframeInterpolator.findNextKeyframe(clip, 3_000_000L)
        assertNotNull(prev)
        assertNotNull(next)
        assertEquals("k1", prev?.id)
        assertEquals("k3", next?.id)

        // No primeiro keyframe, não há anterior
        assertNull(KeyframeInterpolator.findPreviousKeyframe(clip, 1_500_000L))
        // No último keyframe, não há próximo
        assertNull(KeyframeInterpolator.findNextKeyframe(clip, 5_000_000L))
    }

    @Test
    fun `Converters serializes and deserializes clips with keyframes`() {
        val converters = Converters()
        val videoClip = VideoClip(
            id = "v1",
            sourceUri = "file://test.mp4",
            startPositionUs = 0L,
            sourceStartUs = 0L,
            sourceEndUs = 3_000_000L,
            durationUs = 3_000_000L,
            playbackSpeed = 1f,
            volume = 1f,
            rotation = 0,
            keyframes = listOf(
                ClipKeyframe(
                    id = "kf1",
                    timeOffsetUs = 0L,
                    scale = 1.0f,
                    positionX = 0.5f,
                    positionY = 0.5f,
                    rotation = 0f,
                    opacity = 1f,
                    easing = KeyframeEasing.EASE_IN_OUT
                ),
                ClipKeyframe(
                    id = "kf2",
                    timeOffsetUs = 2_000_000L,
                    scale = 1.6f,
                    positionX = 0.3f,
                    positionY = 0.7f,
                    rotation = 25f,
                    opacity = 0.8f,
                    easing = KeyframeEasing.LINEAR
                )
            )
        )
        val track = TimelineTrack(
            id = "t1",
            projectId = "p1",
            type = TrackType.VIDEO,
            name = "Video",
            clips = listOf(videoClip),
            isMuted = false,
            isVisible = true,
            volume = 1f,
            order = 0
        )

        val encoded = converters.fromTracksList(listOf(track))
        val decoded = converters.toTracksList(encoded)
        val restored = decoded.first().clips.first() as VideoClip

        assertEquals(2, restored.keyframes.size)
        assertEquals(KeyframeEasing.EASE_IN_OUT, restored.keyframes[0].easing)
        assertEquals(1.6f, restored.keyframes[1].scale, 0.001f)
        assertEquals(25f, restored.keyframes[1].rotation, 0.01f)
        assertEquals(0.8f, restored.keyframes[1].opacity, 0.001f)
    }
}
