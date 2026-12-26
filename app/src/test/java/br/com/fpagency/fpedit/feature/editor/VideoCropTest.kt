package br.com.fpagency.fpedit.feature.editor

import br.com.fpagency.fpedit.domain.model.CropAspectRatioCatalog
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.VideoCrop
import br.com.fpagency.fpedit.domain.model.displayAspectRatioOrNull
import br.com.fpagency.fpedit.feature.editor.components.CropDragHandle
import br.com.fpagency.fpedit.feature.editor.components.VideoCropGestureMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class VideoCropTest {

    @Test
    fun `default VideoCrop isDefault and has autoScale 1`() {
        val crop = VideoCrop()
        assertTrue(crop.isDefault())
        assertEquals(1f, crop.requiredAutoScale(16f / 9f), 0.0001f)
        assertEquals(16f / 9f, crop.croppedAspectRatio(16f / 9f), 0.001f)
    }

    @Test
    fun `requiredAutoScale keeps all four crop corners inside rotated source frame`() {
        val sourceAspects = listOf(16f / 9f, 9f / 16f, 1f, 4f / 3f)
        val angles = listOf(-45f, -23f, -12f, 0f, 12f, 30f, 45f)
        val rects = listOf(
            VideoCrop(0f, 0f, 1f, 1f),
            VideoCrop(0.25f, 0f, 0.75f, 1f),
            VideoCrop(0.05f, 0.1f, 0.6f, 0.85f)
        )

        for (aspect in sourceAspects) {
            for (angle in angles) {
                for (base in rects) {
                    val crop = base.copy(rotationDegrees = angle)
                    val s = crop.requiredAutoScale(aspect)
                    assertTrue("Scale must be >= 1f", s >= 1f)

                    val rad = Math.toRadians(angle.toDouble())
                    val cosT = cos(rad).toFloat()
                    val sinT = sin(rad).toFloat()
                    val xs = floatArrayOf((crop.left - 0.5f) * aspect, (crop.right - 0.5f) * aspect)
                    val ys = floatArrayOf(crop.top - 0.5f, crop.bottom - 0.5f)
                    for (qx in xs) {
                        for (qy in ys) {
                            val ux = (qx * cosT + qy * sinT) / s
                            val uy = (-qx * sinT + qy * cosT) / s
                            val srcX = ux / aspect + 0.5f
                            val srcY = uy + 0.5f
                            assertTrue(
                                "srcX=$srcX out of [0,1] for aspect=$aspect angle=$angle",
                                srcX >= -0.001f && srcX <= 1.001f
                            )
                            assertTrue(
                                "srcY=$srcY out of [0,1] for aspect=$aspect angle=$angle",
                                srcY >= -0.001f && srcY <= 1.001f
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `fittedToAspectPreset matches target ratio for all CapCut presets`() {
        val sourceAspect = 16f / 9f
        assertEquals(10, CropAspectRatioCatalog.presets.size)

        for (preset in CropAspectRatioCatalog.presets) {
            val fitted = VideoCrop().fittedToAspectPreset(preset, sourceAspect)
            assertEquals(preset.id, fitted.aspectPresetId)
            assertTrue(fitted.left >= 0f && fitted.right <= 1f)
            assertTrue(fitted.top >= 0f && fitted.bottom <= 1f)
            if (preset.aspectRatio != null) {
                val actualRatio = fitted.croppedAspectRatio(sourceAspect)
                assertEquals(
                    "Preset ${preset.label} mismatch",
                    preset.aspectRatio,
                    actualRatio,
                    0.01f
                )
            }
        }
    }

    @Test
    fun `freeform drag respects min size and bounds`() {
        val initial = VideoCrop(0.1f, 0.1f, 0.9f, 0.9f)
        val shrunk = VideoCropGestureMath.applyDrag(
            crop = initial,
            handle = CropDragHandle.TOP_LEFT,
            dxNorm = 2.0f,
            dyNorm = 2.0f,
            sourceAspectRatio = 16f / 9f,
            lockedAspectRatio = null
        )
        assertTrue(shrunk.width >= VideoCrop.MIN_CROP_SIZE - 0.001f)
        assertTrue(shrunk.height >= VideoCrop.MIN_CROP_SIZE - 0.001f)
        assertEquals(0.9f, shrunk.right, 0.001f)
        assertEquals(0.9f, shrunk.bottom, 0.001f)

        val moved = VideoCropGestureMath.applyDrag(
            crop = initial,
            handle = CropDragHandle.MOVE,
            dxNorm = 0.5f,
            dyNorm = -0.5f,
            sourceAspectRatio = 16f / 9f,
            lockedAspectRatio = null
        )
        assertEquals(1f, moved.right, 0.001f)
        assertEquals(0.2f, moved.left, 0.001f)
        assertEquals(0f, moved.top, 0.001f)
        assertEquals(0.8f, moved.bottom, 0.001f)
    }

    @Test
    fun `locked aspect ratio drag preserves ratio on corners and edges`() {
        val sourceAspect = 16f / 9f
        val preset3x4 = CropAspectRatioCatalog.findById("3:4")
        val start = VideoCrop().fittedToAspectPreset(preset3x4, sourceAspect)

        val handles = listOf(
            CropDragHandle.TOP_LEFT to Pair(0.08f, 0.12f),
            CropDragHandle.TOP_RIGHT to Pair(-0.08f, 0.12f),
            CropDragHandle.BOTTOM_LEFT to Pair(0.08f, -0.12f),
            CropDragHandle.BOTTOM_RIGHT to Pair(-0.08f, -0.12f),
            CropDragHandle.LEFT to Pair(0.06f, 0f),
            CropDragHandle.RIGHT to Pair(-0.06f, 0f),
            CropDragHandle.TOP to Pair(0f, 0.10f),
            CropDragHandle.BOTTOM to Pair(0f, -0.10f),
            CropDragHandle.MOVE to Pair(0.15f, 0.05f)
        )

        for ((handle, delta) in handles) {
            val updated = VideoCropGestureMath.applyDrag(
                crop = start,
                handle = handle,
                dxNorm = delta.first,
                dyNorm = delta.second,
                sourceAspectRatio = sourceAspect,
                lockedAspectRatio = preset3x4.aspectRatio
            )
            assertTrue("Bounds violated for $handle", updated.left >= -0.001f && updated.right <= 1.001f)
            assertTrue("Bounds violated for $handle", updated.top >= -0.001f && updated.bottom <= 1.001f)
            val ratio = updated.croppedAspectRatio(sourceAspect)
            assertTrue(
                "Ratio drifted for $handle: expected 0.75 got $ratio",
                abs(ratio - 0.75f) < 0.015f
            )
        }
    }

    @Test
    fun `detectHandle identifies corners edges inside and outside`() {
        assertEquals(
            CropDragHandle.TOP_LEFT,
            VideoCropGestureMath.detectHandle(102f, 204f, 100f, 200f, 500f, 600f, 30f)
        )
        assertEquals(
            CropDragHandle.BOTTOM_RIGHT,
            VideoCropGestureMath.detectHandle(495f, 595f, 100f, 200f, 500f, 600f, 30f)
        )
        assertEquals(
            CropDragHandle.TOP,
            VideoCropGestureMath.detectHandle(300f, 205f, 100f, 200f, 500f, 600f, 30f)
        )
        assertEquals(
            CropDragHandle.MOVE,
            VideoCropGestureMath.detectHandle(300f, 400f, 100f, 200f, 500f, 600f, 30f)
        )
        assertNull(
            VideoCropGestureMath.detectHandle(10f, 10f, 100f, 200f, 500f, 600f, 30f)
        )
    }

    @Test
    fun `displayAspectRatioOrNull swaps width and height for 90 and 270 degree video`() {
        val portraitRecorded = VideoClip(
            id = "c1",
            sourceUri = "file://a.mp4",
            startPositionUs = 0L,
            sourceStartUs = 0L,
            sourceEndUs = 1_000_000L,
            durationUs = 1_000_000L,
            playbackSpeed = 1f,
            volume = 1f,
            rotation = 90,
            sourceWidth = 1920,
            sourceHeight = 1080
        )
        assertEquals(9f / 16f, portraitRecorded.displayAspectRatioOrNull() ?: 0f, 0.001f)

        val unknownSize = portraitRecorded.copy(sourceWidth = 0, sourceHeight = 0)
        assertNull(unknownSize.displayAspectRatioOrNull())
        assertFalse(VideoCrop(left = 0.2f).isDefault())
    }
}
