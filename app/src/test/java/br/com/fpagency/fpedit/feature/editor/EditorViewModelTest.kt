package br.com.fpagency.fpedit.feature.editor

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import br.com.fpagency.fpedit.core.media.MediaPlayerController
import br.com.fpagency.fpedit.data.media.AudioBeatAnalyzer
import br.com.fpagency.fpedit.data.media.AudioToolsRepository
import br.com.fpagency.fpedit.data.media.BackgroundCutoutProcessor
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.MediaMetadataResult
import br.com.fpagency.fpedit.data.media.ThumbnailRepository
import br.com.fpagency.fpedit.data.media.VideoFreezeAndReverseRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.KeyframeEasing
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.VideoCrop
import br.com.fpagency.fpedit.domain.timeline.TimelineEngine
import br.com.fpagency.fpedit.feature.ai.CameraTrackingAnalyzer
import br.com.fpagency.fpedit.feature.ai.SmartReframeAnalyzer
import br.com.fpagency.fpedit.feature.ai.VideoStabilizerAnalyzer
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
    private val projectRepository: ProjectRepository = mockk(relaxed = true)
    private val mediaPlayerController: MediaPlayerController = mockk(relaxed = true)
    private val thumbnailRepository: ThumbnailRepository = mockk(relaxed = true)
    private val mediaInspector: MediaInspector = mockk(relaxed = true)
    private val audioToolsRepository: AudioToolsRepository = mockk(relaxed = true)
    private val videoFreezeAndReverseRepository: VideoFreezeAndReverseRepository = mockk(relaxed = true)
    private val audioBeatAnalyzer: AudioBeatAnalyzer = mockk(relaxed = true)
    private val backgroundCutoutProcessor: BackgroundCutoutProcessor = mockk(relaxed = true)
    private val videoStabilizerAnalyzer: VideoStabilizerAnalyzer = mockk(relaxed = true)
    private val cameraTrackingAnalyzer: CameraTrackingAnalyzer = mockk(relaxed = true)
    private val smartReframeAnalyzer: SmartReframeAnalyzer = mockk(relaxed = true)
    private val context: Context = mockk(relaxed = true)

    private val currentPositionFlow = MutableStateFlow(0L)
    private val durationFlow = MutableStateFlow(10_000_000L)
    private val isPlayingFlow = MutableStateFlow(false)

    private val sampleVideoClip = VideoClip(
        id = "clip-1",
        sourceUri = "file://sample.mp4",
        startPositionUs = 0L,
        sourceStartUs = 0L,
        sourceEndUs = 5_000_000L,
        durationUs = 5_000_000L,
        playbackSpeed = 1.0f,
        volume = 1.0f,
        rotation = 0
    )

    private val sampleTrack = TimelineTrack(
        id = "track-1",
        projectId = "proj-1",
        type = TrackType.VIDEO,
        name = "Video 1",
        clips = listOf<Clip>(sampleVideoClip),
        isMuted = false,
        isVisible = true,
        volume = 1.0f,
        order = 0
    )

    private val sampleProject = Project(
        id = "proj-1",
        name = "Test Project",
        thumbnail = null,
        createdAt = 1000L,
        updatedAt = 1000L,
        durationUs = 5_000_000L,
        width = 1080,
        height = 1920,
        frameRate = 30,
        aspectRatio = 9f / 16f,
        tracks = listOf(sampleTrack),
        exportSettings = ExportSettings("mp4", "1080p", 30, 10000, "h264", false, false, false)
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers {
            val str = firstArg<String>()
            val uri = mockk<Uri>(relaxed = true)
            every { uri.scheme } returns if (str.startsWith("content://")) "content" else "file"
            uri
        }
        every { mediaPlayerController.currentPositionUs } returns currentPositionFlow
        every { mediaPlayerController.durationUs } returns durationFlow
        every { mediaPlayerController.isPlaying } returns isPlayingFlow
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkStatic(Uri::class)
    }

    private fun createViewModel(engine: TimelineEngine = TimelineEngine(sampleProject)): EditorViewModel {
        return EditorViewModel(
            savedStateHandle = savedStateHandle,
            projectRepository = projectRepository,
            timelineEngine = engine,
            mediaPlayerController = mediaPlayerController,
            thumbnailRepository = thumbnailRepository,
            mediaInspector = mediaInspector,
            audioToolsRepository = audioToolsRepository,
            videoFreezeAndReverseRepository = videoFreezeAndReverseRepository,
            audioBeatAnalyzer = audioBeatAnalyzer,
            backgroundCutoutProcessor = backgroundCutoutProcessor,
            videoStabilizerAnalyzer = videoStabilizerAnalyzer,
            cameraTrackingAnalyzer = cameraTrackingAnalyzer,
            smartReframeAnalyzer = smartReframeAnalyzer,
            context = context
        ).apply {
            ioDispatcher = testDispatcher
        }
    }

    @Test
    fun `loadProject updates timelineEngine and uiState`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        coEvery { projectRepository.getProjectById("proj-1") } returns sampleProject

        savedStateHandle["projectId"] = "proj-1"
        val viewModel = createViewModel(timelineEngine)

        val job = backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect {}
        }

        assertEquals("proj-1", viewModel.uiState.value.project?.id)
        assertFalse(viewModel.uiState.value.isLoading)
        job.cancel()
    }

    @Test
    fun `togglePlayPause toggles playback state`() = runTest {
        val viewModel = createViewModel()

        isPlayingFlow.value = false
        viewModel.togglePlayPause()
        verify { mediaPlayerController.play() }

        isPlayingFlow.value = true
        viewModel.togglePlayPause()
        verify { mediaPlayerController.pause() }
    }

    @Test
    fun `selectClip updates selection in uiState`() = runTest {
        val viewModel = createViewModel()

        val job = backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect {}
        }

        viewModel.selectClip("track-1", "clip-1")

        assertEquals("track-1", viewModel.uiState.value.selectedTrackId)
        assertEquals("clip-1", viewModel.uiState.value.selectedClipId)

        viewModel.selectClip(null, null)
        assertNull(viewModel.uiState.value.selectedTrackId)
        assertNull(viewModel.uiState.value.selectedClipId)

        job.cancel()
    }

    @Test
    fun `splitCurrentClip splits selected clip at current position`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        val viewModel = createViewModel(timelineEngine)

        currentPositionFlow.value = 2_000_000L

        viewModel.selectClip("track-1", "clip-1")
        viewModel.splitCurrentClip()

        val updatedTrack = timelineEngine.currentProject.tracks.first { it.id == "track-1" }
        assertEquals(2, updatedTrack.clips.size)
        assertTrue(timelineEngine.canUndo())
    }

    @Test
    fun `removeSelectedClip removes selected clip and clears selection`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        val viewModel = createViewModel(timelineEngine)

        val job = backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect {}
        }

        viewModel.selectClip("track-1", "clip-1")
        viewModel.removeSelectedClip()

        val updatedTrack = timelineEngine.currentProject.tracks.first { it.id == "track-1" }
        assertTrue(updatedTrack.clips.isEmpty())
        assertNull(viewModel.uiState.value.selectedClipId)

        job.cancel()
    }

    @Test
    fun `undo and redo modify timeline history`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        val viewModel = createViewModel(timelineEngine)

        viewModel.selectClip("track-1", "clip-1")
        viewModel.removeSelectedClip()

        assertTrue(viewModel.timelineEngine.canUndo())
        viewModel.undo()

        val restoredTrack = timelineEngine.currentProject.tracks.first { it.id == "track-1" }
        assertEquals(1, restoredTrack.clips.size)

        assertTrue(viewModel.timelineEngine.canRedo())
        viewModel.redo()

        val redoTrack = timelineEngine.currentProject.tracks.first { it.id == "track-1" }
        assertTrue(redoTrack.clips.isEmpty())
    }

    @Test
    fun `addMediaClip inspects media and adds clip to timeline engine`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        every { mediaInspector.inspectMedia("content://media/2.mp4") } returns MediaMetadataResult(
            durationUs = 8_000_000L,
            width = 1080,
            height = 1920,
            frameRate = 30,
            rotation = 0
        )
        val viewModel = createViewModel(timelineEngine)

        viewModel.addMediaClip("content://media/2.mp4")

        val track = timelineEngine.currentProject.tracks.first { it.type == TrackType.VIDEO }
        assertEquals(2, track.clips.size)
        val newClip = track.clips.last() as VideoClip
        assertEquals("content://media/2.mp4", newClip.sourceUri)
        assertEquals(8_000_000L, newClip.durationUs)
        coVerify { projectRepository.updateProject(any()) }
    }

    @Test
    fun `setSelectedClipSpeed recalculates duration and ripple-shifts following clips`() = runTest {
        val clip2 = sampleVideoClip.copy(id = "clip-2", startPositionUs = 5_000_000L)
        val twoClipProject = sampleProject.copy(
            tracks = listOf(sampleTrack.copy(clips = listOf(sampleVideoClip, clip2))),
            durationUs = 10_000_000L
        )
        val timelineEngine = TimelineEngine(twoClipProject)
        val viewModel = createViewModel(timelineEngine)

        viewModel.selectClip("track-1", "clip-1")
        viewModel.setSelectedClipSpeed(2.0f)

        val updatedClips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertEquals(2_500_000L, updatedClips[0].durationUs)
        assertEquals(2.0f, updatedClips[0].playbackSpeed)
        assertEquals(2_500_000L, updatedClips[1].startPositionUs)
        assertEquals(7_500_000L, timelineEngine.currentProject.durationUs)
    }

    @Test
    fun `setSelectedClipVolume and toggleMuteSelectedClip update clip audio state`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        val viewModel = createViewModel(timelineEngine)

        viewModel.selectClip("track-1", "clip-1")
        viewModel.setSelectedClipVolume(1.75f)

        var updated = timelineEngine.currentProject.tracks.first().clips.first() as VideoClip
        assertEquals(1.75f, updated.volume)
        assertFalse(updated.isMuted)

        viewModel.toggleMuteSelectedClip()
        updated = timelineEngine.currentProject.tracks.first().clips.first() as VideoClip
        assertTrue(updated.isMuted)
        assertEquals(1.75f, updated.volume)

        viewModel.toggleMuteSelectedClip()
        updated = timelineEngine.currentProject.tracks.first().clips.first() as VideoClip
        assertFalse(updated.isMuted)
        assertEquals(1.75f, updated.volume)
    }

    @Test
    fun `aspect ratio and export quality updates project settings`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        val viewModel = createViewModel(timelineEngine)

        viewModel.setAspectRatio("1:1")
        assertEquals(1f, timelineEngine.currentProject.aspectRatio)
        assertEquals(1080, timelineEngine.currentProject.width)
        assertEquals(1080, timelineEngine.currentProject.height)

        viewModel.updateExportQuality("4K", 60)
        assertEquals("4K", timelineEngine.currentProject.exportSettings.resolution)
        assertEquals(60, timelineEngine.currentProject.exportSettings.frameRate)
    }

    @Test
    fun `adding audio text overlay and subtitle creates tracks without clearing undo history`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        every { mediaInspector.inspectMedia("content://audio/song.mp3") } returns MediaMetadataResult(
            durationUs = 12_000_000L, width = 0, height = 0, frameRate = 0, rotation = 0
        )
        every { mediaInspector.inspectMedia("content://media/pip.png") } returns MediaMetadataResult(
            durationUs = 5_000_000L, width = 500, height = 500, frameRate = 0, rotation = 0, isImage = true
        )
        val viewModel = createViewModel(timelineEngine)

        currentPositionFlow.value = 1_000_000L
        viewModel.addAudioClip("content://audio/song.mp3", title = "Musica", category = "music")
        viewModel.addTextOverlay("Olá FPedit")
        viewModel.addOverlayMedia("content://media/pip.png")
        viewModel.addManualSubtitle("Legenda teste")

        val tracks = timelineEngine.currentProject.tracks
        assertTrue(tracks.any { it.type == TrackType.AUDIO && it.clips.single() is AudioClip })
        assertTrue(tracks.any { it.type == TrackType.TEXT && it.clips.single() is TextOverlay })
        assertTrue(tracks.any { it.type == TrackType.OVERLAY && it.clips.single() is OverlayClip })
        assertTrue(tracks.any { it.type == TrackType.SUBTITLE && it.clips.single() is SubtitleClip })
        assertTrue(timelineEngine.canUndo())
    }

    @Test
    fun `duplicateSelectedClip inserts copy after selected video clip and shifts following clips`() = runTest {
        val clip2 = sampleVideoClip.copy(id = "clip-2", startPositionUs = 5_000_000L)
        val twoClipProject = sampleProject.copy(
            tracks = listOf(sampleTrack.copy(clips = listOf(sampleVideoClip, clip2))),
            durationUs = 10_000_000L
        )
        val timelineEngine = TimelineEngine(twoClipProject)
        val viewModel = createViewModel(timelineEngine)

        viewModel.selectClip("track-1", "clip-1")
        viewModel.duplicateSelectedClip()

        val updatedClips = timelineEngine.currentProject.tracks.first().clips.sortedBy { it.startPositionUs }
        assertEquals(3, updatedClips.size)
        assertEquals(0L, updatedClips[0].startPositionUs)
        assertEquals(5_000_000L, updatedClips[1].startPositionUs)
        assertEquals(10_000_000L, updatedClips[2].startPositionUs)
        assertEquals(15_000_000L, timelineEngine.currentProject.durationUs)
    }

    @Test
    fun `toggleMainVideoTrackMute toggles mute on video track and applyTransition targets specific clip`() = runTest {
        val clip2 = sampleVideoClip.copy(id = "clip-2", startPositionUs = 5_000_000L)
        val twoClipProject = sampleProject.copy(
            tracks = listOf(sampleTrack.copy(clips = listOf(sampleVideoClip, clip2))),
            durationUs = 10_000_000L
        )
        val timelineEngine = TimelineEngine(twoClipProject)
        val viewModel = createViewModel(timelineEngine)

        viewModel.toggleMainVideoTrackMute()
        assertTrue(timelineEngine.currentProject.tracks.first().isMuted)

        viewModel.toggleMainVideoTrackMute()
        assertFalse(timelineEngine.currentProject.tracks.first().isMuted)

        viewModel.applyTransitionToClip("fade", 600_000L, targetClipId = "clip-2")
        val updatedClip2 = timelineEngine.currentProject.tracks.first().clips.first { it.id == "clip-2" } as VideoClip
        assertEquals("fade", updatedClip2.transitionIn)
        assertEquals(600_000L, updatedClip2.transitionDurationUs)
    }

    @Test
    fun `capcut subtitle tools apply templates batch edit merge and preserve manual captions`() = runTest {
        val manualSub = SubtitleClip(
            id = "manual-1",
            text = "Fixa",
            startPositionUs = 0L,
            durationUs = 1_000_000L,
            isAutoGenerated = false
        )
        val oldAutoSub = SubtitleClip(
            id = "old-auto",
            text = "Antiga",
            startPositionUs = 1_000_000L,
            durationUs = 1_000_000L,
            isAutoGenerated = true
        )
        val subTrack = TimelineTrack(
            id = "sub-track",
            projectId = "proj-1",
            type = TrackType.SUBTITLE,
            name = "Legendas",
            clips = listOf(manualSub, oldAutoSub),
            isMuted = false,
            isVisible = true,
            volume = 1f,
            order = 4
        )
        val timelineEngine = TimelineEngine(sampleProject.copy(tracks = listOf(sampleTrack, subTrack)))

        val generated1 = SubtitleClip(
            id = "gen-1",
            text = "Primeira fala",
            startPositionUs = 1_200_000L,
            durationUs = 1_000_000L,
            isAutoGenerated = true
        )
        val generated2 = SubtitleClip(
            id = "gen-2",
            text = "Segunda fala",
            startPositionUs = 2_200_000L,
            durationUs = 1_000_000L,
            isAutoGenerated = true
        )
        coEvery { audioToolsRepository.generateAutoSubtitles(any(), any(), any()) } returns
            br.com.fpagency.fpedit.data.media.AutoCaptionResult(
                clips = listOf(generated1, generated2),
                status = br.com.fpagency.fpedit.data.media.TranscriptionStatus.SUCCESS
            )

        val viewModel = createViewModel(timelineEngine)
        viewModel.generateAutoSubtitles()

        var subs = timelineEngine.currentProject.tracks.first { it.type == TrackType.SUBTITLE }
            .clips.filterIsInstance<SubtitleClip>()
        assertEquals(3, subs.size)
        assertTrue(subs.any { it.id == "manual-1" })
        assertFalse(subs.any { it.id == "old-auto" })

        val hormozi = br.com.fpagency.fpedit.domain.model.CaptionTemplateCatalog.findById("hormozi_yellow")
        viewModel.applySubtitleTemplate(hormozi, targetClipId = "gen-1", applyToAll = true)
        subs = timelineEngine.currentProject.tracks.first { it.type == TrackType.SUBTITLE }
            .clips.filterIsInstance<SubtitleClip>()
        assertTrue(subs.all { it.templateId == "hormozi_yellow" })

        viewModel.batchUpdateSubtitles(mapOf("gen-1" to "Primeira editada"))
        subs = timelineEngine.currentProject.tracks.first { it.type == TrackType.SUBTITLE }
            .clips.filterIsInstance<SubtitleClip>()
        assertEquals("Primeira editada", subs.first { it.id == "gen-1" }.text)

        viewModel.mergeSubtitlesByIds(setOf("gen-1", "gen-2"))
        subs = timelineEngine.currentProject.tracks.first { it.type == TrackType.SUBTITLE }
            .clips.filterIsInstance<SubtitleClip>()
        assertEquals(2, subs.size)
        assertTrue(subs.any { it.text == "Primeira editada Segunda fala" && it.durationUs == 2_000_000L })

        viewModel.deleteSubtitlesByIds(setOf("manual-1"))
        subs = timelineEngine.currentProject.tracks.first { it.type == TrackType.SUBTITLE }
            .clips.filterIsInstance<SubtitleClip>()
        assertEquals(1, subs.size)
    }

    @Test
    fun `applyCanvasBackground supports applyToAll single clip and undo redo`() = runTest {
        val clip2 = sampleVideoClip.copy(id = "clip-2", startPositionUs = 5_000_000L)
        val twoClipProject = sampleProject.copy(
            tracks = listOf(sampleTrack.copy(clips = listOf(sampleVideoClip, clip2))),
            durationUs = 10_000_000L
        )
        val timelineEngine = TimelineEngine(twoClipProject)
        val viewModel = createViewModel(timelineEngine)

        val cyanBg = br.com.fpagency.fpedit.domain.model.CanvasBackground(
            type = br.com.fpagency.fpedit.domain.model.CanvasBackgroundType.COLOR,
            colorHex = "#00D8F5"
        )
        viewModel.applyCanvasBackground(cyanBg, applyToAll = true)

        var clips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertEquals(cyanBg, timelineEngine.currentProject.exportSettings.canvasBackground)
        assertTrue(clips.all { it.background == cyanBg })

        val blurBg = br.com.fpagency.fpedit.domain.model.CanvasBackground(
            type = br.com.fpagency.fpedit.domain.model.CanvasBackgroundType.BLUR,
            blurLevel = 3
        )
        viewModel.applyCanvasBackground(blurBg, applyToAll = false, targetClipId = "clip-2")

        clips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertEquals(cyanBg, clips.first { it.id == "clip-1" }.background)
        assertEquals(blurBg, clips.first { it.id == "clip-2" }.background)

        assertTrue(timelineEngine.canUndo())
        viewModel.undo()
        clips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertEquals(cyanBg, clips.first { it.id == "clip-2" }.background)

        viewModel.redo()
        clips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertEquals(blurBg, clips.first { it.id == "clip-2" }.background)
    }

    @Test
    fun `updateVideoCanvasTransform clamps bounds and supports reset`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        val viewModel = createViewModel(timelineEngine)

        viewModel.updateVideoCanvasTransform(
            clipId = "clip-1",
            scale = 0.65f,
            offsetX = 1.4f,
            offsetY = -0.2f
        )

        var updated = timelineEngine.currentProject.tracks.first().clips.first() as VideoClip
        assertEquals(0.65f, updated.canvasScale)
        assertEquals(1.0f, updated.canvasOffsetX)
        assertEquals(0.0f, updated.canvasOffsetY)

        viewModel.updateVideoCanvasTransform(clipId = "clip-1", reset = true)
        updated = timelineEngine.currentProject.tracks.first().clips.first() as VideoClip
        assertEquals(1.0f, updated.canvasScale)
        assertEquals(0.5f, updated.canvasOffsetX)
        assertEquals(0.5f, updated.canvasOffsetY)
    }

    @Test
    fun `updateVideoAdjustments clamps bounds supports applyToAll and undo redo`() = runTest {
        val clip2 = sampleVideoClip.copy(id = "clip-2", startPositionUs = 5_000_000L)
        val twoClipProject = sampleProject.copy(
            tracks = listOf(sampleTrack.copy(clips = listOf(sampleVideoClip, clip2))),
            durationUs = 10_000_000L
        )
        val timelineEngine = TimelineEngine(twoClipProject)
        val viewModel = createViewModel(timelineEngine)

        val extreme = br.com.fpagency.fpedit.domain.model.ImageAdjustments(
            brightness = 120f,
            contrast = -90f,
            sharpen = 150f,
            vignette = -80f,
            grain = -10f
        )
        viewModel.updateVideoAdjustments(
            adjustments = extreme,
            applyToAll = false,
            targetClipId = "clip-1"
        )

        var clips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertEquals(50f, clips[0].adjustments.brightness)
        assertEquals(-50f, clips[0].adjustments.contrast)
        assertEquals(100f, clips[0].adjustments.sharpen)
        assertEquals(-50f, clips[0].adjustments.vignette)
        assertEquals(0f, clips[0].adjustments.grain)
        assertTrue(clips[1].adjustments.isDefault())

        val graded = br.com.fpagency.fpedit.domain.model.ImageAdjustments(
            brightness = 14f,
            saturation = 22f,
            clarity = 18f
        )
        viewModel.updateVideoAdjustments(adjustments = graded, applyToAll = true)

        clips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertTrue(clips.all { it.adjustments == graded })

        assertTrue(timelineEngine.canUndo())
        viewModel.undo()
        clips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertEquals(50f, clips[0].adjustments.brightness)
        assertTrue(clips[1].adjustments.isDefault())

        viewModel.redo()
        clips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertTrue(clips.all { it.adjustments == graded })
    }

    @Test
    fun `applyAutoImageAdjustments and resetVideoAdjustments support single param and full reset`() = runTest {
        val clip2 = sampleVideoClip.copy(id = "clip-2", startPositionUs = 5_000_000L)
        val twoClipProject = sampleProject.copy(
            tracks = listOf(sampleTrack.copy(clips = listOf(sampleVideoClip, clip2))),
            durationUs = 10_000_000L
        )
        val timelineEngine = TimelineEngine(twoClipProject)
        val viewModel = createViewModel(timelineEngine)

        viewModel.applyAutoImageAdjustments(
            presetId = "hd_sharp",
            applyToAll = false,
            targetClipId = "clip-1"
        )

        val hdPreset = br.com.fpagency.fpedit.domain.model.AdjustQualityCatalog.findById("hd_sharp")!!
        var clips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertEquals(hdPreset.adjustments, clips[0].adjustments)
        assertTrue(clips[1].adjustments.isDefault())

        viewModel.resetVideoAdjustments(
            param = br.com.fpagency.fpedit.domain.model.AdjustParamType.SHARPEN,
            applyToAll = false,
            targetClipId = "clip-1"
        )
        clips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertEquals(0f, clips[0].adjustments.sharpen)
        assertEquals(hdPreset.adjustments.clarity, clips[0].adjustments.clarity)

        viewModel.applyAutoImageAdjustments(presetId = "auto", applyToAll = true)
        clips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertFalse(clips[0].adjustments.isDefault())
        assertFalse(clips[1].adjustments.isDefault())

        viewModel.resetVideoAdjustments(param = null, applyToAll = true)
        clips = timelineEngine.currentProject.tracks.first().clips.filterIsInstance<VideoClip>()
        assertTrue(clips.all { it.adjustments.isDefault() })
    }

    @Test
    fun `addTextOverlay with isPersistent extends across entire video including durations over 30s`() = runTest {
        val longClip = sampleVideoClip.copy(
            id = "long-clip",
            startPositionUs = 0L,
            sourceEndUs = 45_000_000L,
            durationUs = 45_000_000L
        )
        val longProject = sampleProject.copy(
            tracks = listOf(sampleTrack.copy(clips = listOf(longClip))),
            durationUs = 45_000_000L
        )
        val timelineEngine = TimelineEngine(longProject)
        val viewModel = createViewModel(timelineEngine)

        currentPositionFlow.value = 12_000_000L
        viewModel.addTextOverlay(content = "Marca d'água", isPersistent = true)

        val textClip = timelineEngine.currentProject.tracks
            .first { it.type == TrackType.TEXT }
            .clips.single() as TextOverlay
        assertTrue(textClip.isPersistent)
        assertEquals(0L, textClip.startPositionUs)
        assertEquals(45_000_000L, textClip.durationUs)
    }

    @Test
    fun `togglePersistentTextOverlay extends existing text to full video and disables cleanly`() = runTest {
        val clip2 = sampleVideoClip.copy(id = "clip-2", startPositionUs = 5_000_000L)
        val twoClipProject = sampleProject.copy(
            tracks = listOf(sampleTrack.copy(clips = listOf(sampleVideoClip, clip2))),
            durationUs = 10_000_000L
        )
        val timelineEngine = TimelineEngine(twoClipProject)
        val viewModel = createViewModel(timelineEngine)

        currentPositionFlow.value = 2_000_000L
        viewModel.addTextOverlay(content = "Título fixo", durationUs = 3_000_000L, isPersistent = false)

        val textTrack = timelineEngine.currentProject.tracks.first { it.type == TrackType.TEXT }
        val textClip = textTrack.clips.single() as TextOverlay
        assertFalse(textClip.isPersistent)
        assertEquals(2_000_000L, textClip.startPositionUs)
        assertEquals(3_000_000L, textClip.durationUs)

        viewModel.togglePersistentTextOverlay(textTrack.id, textClip.id)
        val persistentClip = timelineEngine.currentProject.tracks
            .first { it.type == TrackType.TEXT }
            .clips.single() as TextOverlay
        assertTrue(persistentClip.isPersistent)
        assertEquals(0L, persistentClip.startPositionUs)
        assertEquals(10_000_000L, persistentClip.durationUs)

        viewModel.togglePersistentTextOverlay(textTrack.id, textClip.id)
        val nonPersistentClip = timelineEngine.currentProject.tracks
            .first { it.type == TrackType.TEXT }
            .clips.single() as TextOverlay
        assertFalse(nonPersistentClip.isPersistent)
        assertEquals(3_000_000L, nonPersistentClip.durationUs)
    }

    @Test
    fun `updateVideoCrop and resetVideoCrop update selected clip with undo redo support`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        val viewModel = createViewModel(timelineEngine)
        viewModel.selectClip("track-1", "clip-1")

        // No-op com crop padrão não cria passo no histórico
        viewModel.updateVideoCrop(clipId = "clip-1", crop = VideoCrop())
        assertFalse(timelineEngine.canUndo())

        val cropped = VideoCrop(
            left = 0.2f,
            top = 0.0f,
            right = 0.8f,
            bottom = 1.0f,
            rotationDegrees = 12f,
            aspectPresetId = "3:4"
        )
        viewModel.updateVideoCrop(clipId = "clip-1", crop = cropped)
        var clip = timelineEngine.currentProject.tracks.first().clips.single() as VideoClip
        assertEquals(cropped, clip.crop)
        assertTrue(timelineEngine.canUndo())

        viewModel.undo()
        clip = timelineEngine.currentProject.tracks.first().clips.single() as VideoClip
        assertTrue(clip.crop.isDefault())

        viewModel.redo()
        clip = timelineEngine.currentProject.tracks.first().clips.single() as VideoClip
        assertEquals(12f, clip.crop.rotationDegrees, 0.01f)
        assertEquals("3:4", clip.crop.aspectPresetId)

        viewModel.resetVideoCrop(clipId = "clip-1")
        clip = timelineEngine.currentProject.tracks.first().clips.single() as VideoClip
        assertTrue(clip.crop.isDefault())
    }

    @Test
    fun `toggleKeyframeAtPlayhead adds removes and supports undo redo`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        val viewModel = createViewModel(timelineEngine)
        viewModel.selectClip("track-1", "clip-1")

        currentPositionFlow.value = 1_000_000L
        viewModel.toggleKeyframeAtPlayhead()

        var clip = timelineEngine.currentProject.tracks.first().clips.single() as VideoClip
        assertEquals(1, clip.keyframes.size)
        assertEquals(1_000_000L, clip.keyframes.first().timeOffsetUs)

        // Toggle novamente na mesma posição remove o keyframe
        viewModel.toggleKeyframeAtPlayhead()
        clip = timelineEngine.currentProject.tracks.first().clips.single() as VideoClip
        assertTrue(clip.keyframes.isEmpty())

        // Undo restaura o keyframe removido
        viewModel.undo()
        clip = timelineEngine.currentProject.tracks.first().clips.single() as VideoClip
        assertEquals(1, clip.keyframes.size)
    }

    @Test
    fun `auto keyframe creates new keyframe when transforming clip at another timestamp`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        val viewModel = createViewModel(timelineEngine)
        viewModel.selectClip("track-1", "clip-1")

        // 1º keyframe em t = 0s
        currentPositionFlow.value = 0L
        viewModel.toggleKeyframeAtPlayhead()

        // Move agulha para t = 2s e altera escala + posição + rotação -> cria 2º keyframe automaticamente
        currentPositionFlow.value = 2_000_000L
        viewModel.updateVideoCanvasTransform(
            clipId = "clip-1",
            scale = 1.6f,
            offsetX = 0.7f,
            offsetY = 0.3f,
            rotation = 20f
        )

        val clip = timelineEngine.currentProject.tracks.first().clips.single() as VideoClip
        assertEquals(2, clip.keyframes.size)
        assertEquals(0L, clip.keyframes[0].timeOffsetUs)
        assertEquals(1.0f, clip.keyframes[0].scale, 0.001f)
        assertEquals(2_000_000L, clip.keyframes[1].timeOffsetUs)
        assertEquals(1.6f, clip.keyframes[1].scale, 0.001f)
        assertEquals(0.7f, clip.keyframes[1].positionX, 0.001f)
        assertEquals(20f, clip.keyframes[1].rotation, 0.01f)
    }

    @Test
    fun `setKeyframeEasing navigation and clearAllKeyframes work as expected`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        val viewModel = createViewModel(timelineEngine)
        viewModel.selectClip("track-1", "clip-1")

        currentPositionFlow.value = 500_000L
        viewModel.updateKeyframeTransform(scale = 1.0f)

        currentPositionFlow.value = 3_000_000L
        viewModel.updateKeyframeTransform(scale = 1.8f, opacity = 0.6f)

        // Agulha no meio do segmento (1.5s) -> altera easing do segmento de 0.5s -> 3.0s
        currentPositionFlow.value = 1_500_000L
        viewModel.setKeyframeEasing(KeyframeEasing.EASE_IN_OUT)

        var clip = timelineEngine.currentProject.tracks.first().clips.single() as VideoClip
        assertEquals(KeyframeEasing.EASE_IN_OUT, clip.keyframes[0].easing)

        // Navegação para keyframe anterior e próximo
        viewModel.jumpToPreviousKeyframe()
        verify { mediaPlayerController.seekTo(500_000L) }

        currentPositionFlow.value = 500_000L
        viewModel.jumpToNextKeyframe()
        verify { mediaPlayerController.seekTo(3_000_000L) }

        // Limpar todos os keyframes
        viewModel.clearAllKeyframes()
        clip = timelineEngine.currentProject.tracks.first().clips.single() as VideoClip
        assertTrue(clip.keyframes.isEmpty())
    }

    @Test
    fun `playbackPositionUs streams live ticks without recomposing uiState during playback`() = runTest {
        val timelineEngine = TimelineEngine(sampleProject)
        val viewModel = createViewModel(timelineEngine)
        val job = backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect {}
        }

        currentPositionFlow.value = 1_000_000L
        assertEquals(1_000_000L, viewModel.uiState.value.currentPositionUs)
        assertEquals(1_000_000L, viewModel.playbackPositionUs.value)

        // Durante reprodução ativa, playbackPositionUs avança a 60Hz mas uiState mantém posição congelada
        isPlayingFlow.value = true
        currentPositionFlow.value = 2_500_000L
        assertEquals(2_500_000L, viewModel.playbackPositionUs.value)
        assertEquals(1_000_000L, viewModel.uiState.value.currentPositionUs)

        // Ao pausar, uiState sincroniza com a posição atual
        isPlayingFlow.value = false
        assertEquals(2_500_000L, viewModel.uiState.value.currentPositionUs)
        job.cancel()
    }
}
