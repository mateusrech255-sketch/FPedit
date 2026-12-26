package br.com.fpagency.fpedit.domain.timeline

import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TimelineEngineTest {

    private lateinit var engine: TimelineEngine
    private val trackId = "track_1"

    @Before
    fun setUp() {
        val initialTrack = TimelineTrack(
            id = trackId,
            projectId = "proj_1",
            type = TrackType.VIDEO,
            name = "Video 1",
            clips = emptyList(),
            isMuted = false,
            isVisible = true,
            volume = 1.0f,
            order = 0
        )
        val project = TimelineEngine.createDefaultProject().copy(tracks = listOf(initialTrack))
        engine = TimelineEngine(project)
    }

    @Test
    fun `add clip inserts clip and recalculates total project duration`() {
        // Initial state: 0 clips, duration 0s
        assertEquals(0L, engine.currentProject.durationUs)

        val clip1 = VideoClip(
            id = "clip_1",
            sourceUri = "file:///video1.mp4",
            startPositionUs = 0L,
            sourceStartUs = 0L,
            sourceEndUs = 5_000_000L,
            durationUs = 5_000_000L,
            playbackSpeed = 1.0f,
            volume = 1.0f,
            rotation = 0
        )

        engine.addClip(trackId, clip1)

        var project = engine.currentProject
        var track = project.tracks.find { it.id == trackId }
        assertNotNull(track)
        assertEquals(1, track!!.clips.size)
        assertEquals("clip_1", track.clips[0].id)
        assertEquals(5_000_000L, project.durationUs)

        // Add clip 2 starting at 5s, lasting 10s
        val clip2 = VideoClip(
            id = "clip_2",
            sourceUri = "file:///video2.mp4",
            startPositionUs = 5_000_000L,
            sourceStartUs = 0L,
            sourceEndUs = 10_000_000L,
            durationUs = 10_000_000L,
            playbackSpeed = 1.0f,
            volume = 1.0f,
            rotation = 0
        )

        engine.addClip(trackId, clip2)

        project = engine.currentProject
        track = project.tracks.find { it.id == trackId }!!
        assertEquals(2, track.clips.size)
        assertEquals(15_000_000L, project.durationUs)

        // Remove clip2 and check duration recalculation back to 5s
        engine.removeClip(trackId, "clip_2")
        project = engine.currentProject
        assertEquals(5_000_000L, project.durationUs)
    }

    @Test
    fun `splitClip divides 10s clip into two 5s clips at 5_000_000 us`() {
        val originalClip = VideoClip(
            id = "clip_10s",
            sourceUri = "file:///video_10s.mp4",
            startPositionUs = 0L,
            sourceStartUs = 0L,
            sourceEndUs = 10_000_000L,
            durationUs = 10_000_000L,
            playbackSpeed = 1.0f,
            volume = 1.0f,
            rotation = 0
        )
        engine.addClip(trackId, originalClip)
        assertEquals(10_000_000L, engine.currentProject.durationUs)

        // Split clip of 10s at 5,000,000 µs (5s mark)
        val newClipId = "clip_5s_part2"
        engine.splitClip(trackId, "clip_10s", 5_000_000L, newClipId = newClipId)

        val track = engine.currentProject.tracks.find { it.id == trackId }!!
        assertEquals(2, track.clips.size)

        val leftClip = track.clips[0] as VideoClip
        assertEquals("clip_10s", leftClip.id)
        assertEquals(0L, leftClip.startPositionUs)
        assertEquals(0L, leftClip.sourceStartUs)
        assertEquals(5_000_000L, leftClip.sourceEndUs)
        assertEquals(5_000_000L, leftClip.durationUs)
        assertEquals(5_000_000L, leftClip.endPositionUs)

        val rightClip = track.clips[1] as VideoClip
        assertEquals(newClipId, rightClip.id)
        assertEquals(5_000_000L, rightClip.startPositionUs)
        assertEquals(5_000_000L, rightClip.sourceStartUs)
        assertEquals(10_000_000L, rightClip.sourceEndUs)
        assertEquals(5_000_000L, rightClip.durationUs)
        assertEquals(10_000_000L, rightClip.endPositionUs)

        // Total project duration should still be 10s
        assertEquals(10_000_000L, engine.currentProject.durationUs)
    }

    @Test
    fun `trimClip adjusts start and end cut points and updates duration`() {
        val clip = VideoClip(
            id = "clip_to_trim",
            sourceUri = "file:///video.mp4",
            startPositionUs = 1_000_000L,
            sourceStartUs = 0L,
            sourceEndUs = 10_000_000L,
            durationUs = 10_000_000L,
            playbackSpeed = 1.0f,
            volume = 1.0f,
            rotation = 0
        )
        engine.addClip(trackId, clip)
        assertEquals(11_000_000L, engine.currentProject.durationUs) // 1s start + 10s duration

        // Trim source start from 0 to 2s, and source end from 10s to 7s (5s duration)
        engine.trimClip(trackId, "clip_to_trim", newSourceStartUs = 2_000_000L, newSourceEndUs = 7_000_000L)

        val track = engine.currentProject.tracks.find { it.id == trackId }!!
        val trimmedClip = track.clips[0] as VideoClip
        assertEquals(2_000_000L, trimmedClip.sourceStartUs)
        assertEquals(7_000_000L, trimmedClip.sourceEndUs)
        assertEquals(5_000_000L, trimmedClip.durationUs)
        assertEquals(6_000_000L, trimmedClip.endPositionUs) // 1s start + 5s duration

        // Project duration recalculated to 6_000_000 µs
        assertEquals(6_000_000L, engine.currentProject.durationUs)
    }

    @Test
    fun `undo and redo guarantee exact state restoration across multiple operations`() {
        assertFalse(engine.canUndo())
        assertFalse(engine.canRedo())

        // Step 1: Add initial clip (10s)
        val clip = VideoClip(
            id = "clip_undo_test",
            sourceUri = "file:///video.mp4",
            startPositionUs = 0L,
            sourceStartUs = 0L,
            sourceEndUs = 10_000_000L,
            durationUs = 10_000_000L,
            playbackSpeed = 1.0f,
            volume = 1.0f,
            rotation = 0
        )
        engine.addClip(trackId, clip)

        // Step 2: Trim clip to 6s (source 0 to 6s)
        engine.trimClip(trackId, "clip_undo_test", newSourceStartUs = 0L, newSourceEndUs = 6_000_000L)

        // Step 3: Split clip at 3s
        engine.splitClip(trackId, "clip_undo_test", splitPositionUs = 3_000_000L, newClipId = "clip_part2")

        // Assert state after 3 operations
        val stateAfterOps = engine.currentProject
        assertEquals(2, stateAfterOps.tracks[0].clips.size)
        assertEquals(6_000_000L, stateAfterOps.durationUs)
        assertTrue(engine.canUndo())

        // Undo Step 3 (Undo Split)
        engine.undo()
        val stateAfterUndo1 = engine.currentProject
        assertEquals(1, stateAfterUndo1.tracks[0].clips.size)
        val clipAfterUndo1 = stateAfterUndo1.tracks[0].clips[0] as VideoClip
        assertEquals("clip_undo_test", clipAfterUndo1.id)
        assertEquals(6_000_000L, clipAfterUndo1.durationUs)
        assertTrue(engine.canRedo())

        // Undo Step 2 (Undo Trim)
        engine.undo()
        val stateAfterUndo2 = engine.currentProject
        assertEquals(1, stateAfterUndo2.tracks[0].clips.size)
        val clipAfterUndo2 = stateAfterUndo2.tracks[0].clips[0] as VideoClip
        assertEquals(10_000_000L, clipAfterUndo2.durationUs)
        assertEquals(10_000_000L, stateAfterUndo2.durationUs)

        // Undo Step 1 (Undo Add)
        engine.undo()
        val stateAfterUndo3 = engine.currentProject
        assertEquals(0, stateAfterUndo3.tracks[0].clips.size)
        assertEquals(0L, stateAfterUndo3.durationUs)
        assertFalse(engine.canUndo())

        // Redo Step 1 (Redo Add)
        engine.redo()
        assertEquals(1, engine.currentProject.tracks[0].clips.size)
        assertEquals(10_000_000L, engine.currentProject.durationUs)

        // Redo Step 2 (Redo Trim)
        engine.redo()
        val clipAfterRedo2 = engine.currentProject.tracks[0].clips[0] as VideoClip
        assertEquals(6_000_000L, clipAfterRedo2.durationUs)

        // Redo Step 3 (Redo Split)
        engine.redo()
        assertEquals(2, engine.currentProject.tracks[0].clips.size)
        assertEquals(6_000_000L, engine.currentProject.durationUs)
        assertFalse(engine.canRedo())
    }

    @Test
    fun `snapPosition aligns position to closest clip boundary within threshold`() {
        val clip = VideoClip(
            id = "clip_1",
            sourceUri = "file:///video.mp4",
            startPositionUs = 2_000_000L,
            sourceStartUs = 0L,
            sourceEndUs = 3_000_000L,
            durationUs = 3_000_000L,
            playbackSpeed = 1.0f,
            volume = 1.0f,
            rotation = 0
        )
        engine.addClip(trackId, clip)

        // Snap targets: 0L (timeline origin), 2_000_000L (clip start), 5_000_000L (clip end)
        val threshold = 100_000L

        // Snapping near 0
        assertEquals(0L, engine.snapPosition(30_000L, threshold))

        // Snapping near 2_000_000L (start)
        assertEquals(2_000_000L, engine.snapPosition(1_920_000L, threshold))
        assertEquals(2_000_000L, engine.snapPosition(2_060_000L, threshold))

        // Snapping near 5_000_000L (end)
        assertEquals(5_000_000L, engine.snapPosition(4_960_000L, threshold))
        assertEquals(5_000_000L, engine.snapPosition(5_040_000L, threshold))

        // Position far beyond threshold should not snap
        assertEquals(3_500_000L, engine.snapPosition(3_500_000L, threshold))
    }

    @Test
    fun `removeClip on video track ripple shifts subsequent clips and undo restores them`() {
        val clip1 = VideoClip("c1", "v1.mp4", 0L, 0L, 4_000_000L, 4_000_000L, 1f, 1f, 0)
        val clip2 = VideoClip("c2", "v2.mp4", 4_000_000L, 0L, 3_000_000L, 3_000_000L, 1f, 1f, 0)
        val clip3 = VideoClip("c3", "v3.mp4", 7_000_000L, 0L, 5_000_000L, 5_000_000L, 1f, 1f, 0)
        engine.addClip(trackId, clip1)
        engine.addClip(trackId, clip2)
        engine.addClip(trackId, clip3)

        engine.removeClip(trackId, "c2")
        val afterRemove = engine.currentProject.tracks.first().clips
        assertEquals(2, afterRemove.size)
        assertEquals(0L, afterRemove[0].startPositionUs)
        assertEquals(4_000_000L, afterRemove[1].startPositionUs)
        assertEquals(9_000_000L, engine.currentProject.durationUs)

        engine.undo()
        val afterUndo = engine.currentProject.tracks.first().clips
        assertEquals(3, afterUndo.size)
        assertEquals(7_000_000L, afterUndo[2].startPositionUs)
        assertEquals(12_000_000L, engine.currentProject.durationUs)
    }

    @Test
    fun `splitClip on SubtitleClip splits text and words cleanly`() {
        val subTrackId = "sub-track"
        val subTrack = TimelineTrack(
            id = subTrackId,
            projectId = "proj_1",
            type = TrackType.SUBTITLE,
            name = "Legendas",
            clips = emptyList(),
            isMuted = false,
            isVisible = true,
            volume = 1f,
            order = 4
        )
        val sub = br.com.fpagency.fpedit.domain.model.SubtitleClip(
            id = "sub-1",
            text = "Olá mundo incrível",
            startPositionUs = 1_000_000L,
            durationUs = 3_000_000L,
            words = listOf(
                br.com.fpagency.fpedit.domain.model.SubtitleWord("Olá", 0L, 1_000_000L),
                br.com.fpagency.fpedit.domain.model.SubtitleWord("mundo", 1_000_000L, 2_000_000L),
                br.com.fpagency.fpedit.domain.model.SubtitleWord("incrível", 2_000_000L, 3_000_000L)
            )
        )
        engine.addClipOrCreateTrack(subTrackId, subTrack, sub)
        engine.splitClip(subTrackId, "sub-1", 2_500_000L, "sub-2")

        val updatedSubTrack = engine.currentProject.tracks.first { it.id == subTrackId }
        assertEquals(2, updatedSubTrack.clips.size)
        val left = updatedSubTrack.clips[0] as br.com.fpagency.fpedit.domain.model.SubtitleClip
        val right = updatedSubTrack.clips[1] as br.com.fpagency.fpedit.domain.model.SubtitleClip
        assertEquals(1_500_000L, left.durationUs)
        assertEquals(1_500_000L, right.durationUs)
        assertEquals(2_500_000L, right.startPositionUs)
        assertTrue(left.text.isNotBlank())
        assertTrue(right.text.isNotBlank())
    }

    @Test
    fun `persistent TextOverlay auto-syncs with video duration changes and clears on manual edit`() {
        val clip1 = VideoClip(
            id = "v1",
            sourceUri = "content://video/1",
            startPositionUs = 0L,
            sourceStartUs = 0L,
            sourceEndUs = 5_000_000L,
            durationUs = 5_000_000L,
            playbackSpeed = 1f,
            volume = 1f,
            rotation = 0
        )
        engine.addClip(trackId, clip1)

        val textTrackId = "text-track"
        val textTrack = TimelineTrack(
            id = textTrackId,
            projectId = "proj_1",
            type = TrackType.TEXT,
            name = "Texto",
            clips = emptyList(),
            isMuted = false,
            isVisible = true,
            volume = 1f,
            order = 3
        )
        val persistentText = br.com.fpagency.fpedit.domain.model.TextOverlay(
            id = "t1",
            content = "Duradouro",
            startPositionUs = 0L,
            durationUs = 5_000_000L,
            fontSize = 24f,
            color = "#FFFFFF",
            positionX = 0.5f,
            positionY = 0.5f,
            animation = "fade",
            isPersistent = true
        )
        engine.addClipOrCreateTrack(textTrackId, textTrack, persistentText)

        // Add second video clip -> persistent text extends to 12s
        val clip2 = clip1.copy(id = "v2", startPositionUs = 5_000_000L, sourceEndUs = 7_000_000L, durationUs = 7_000_000L)
        engine.addClip(trackId, clip2)
        var syncedText = engine.currentProject.tracks.first { it.id == textTrackId }.clips.single()
            as br.com.fpagency.fpedit.domain.model.TextOverlay
        assertEquals(0L, syncedText.startPositionUs)
        assertEquals(12_000_000L, syncedText.durationUs)
        assertTrue(syncedText.isPersistent)

        // Remove second video clip -> persistent text shrinks back to 5s
        engine.removeClip(trackId, "v2")
        syncedText = engine.currentProject.tracks.first { it.id == textTrackId }.clips.single()
            as br.com.fpagency.fpedit.domain.model.TextOverlay
        assertEquals(0L, syncedText.startPositionUs)
        assertEquals(5_000_000L, syncedText.durationUs)

        // Manual move disables persistent mode
        engine.moveClip(textTrackId, "t1", 1_000_000L)
        syncedText = engine.currentProject.tracks.first { it.id == textTrackId }.clips.single()
            as br.com.fpagency.fpedit.domain.model.TextOverlay
        assertEquals(1_000_000L, syncedText.startPositionUs)
        assertEquals(false, syncedText.isPersistent)

        // Undo restores persistent mode and startPositionUs = 0L
        engine.undo()
        syncedText = engine.currentProject.tracks.first { it.id == textTrackId }.clips.single()
            as br.com.fpagency.fpedit.domain.model.TextOverlay
        assertEquals(0L, syncedText.startPositionUs)
        assertTrue(syncedText.isPersistent)
    }
}
