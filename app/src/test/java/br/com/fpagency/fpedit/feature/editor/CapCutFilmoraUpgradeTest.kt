package br.com.fpagency.fpedit.feature.editor

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import br.com.fpagency.fpedit.core.media.MediaPlayerController
import br.com.fpagency.fpedit.data.media.AudioBeatAnalyzer
import br.com.fpagency.fpedit.data.media.AudioToolsRepository
import br.com.fpagency.fpedit.data.media.BackgroundCutoutProcessor
import br.com.fpagency.fpedit.data.media.CapCutAudioDspProcessor
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.MediaMetadataResult
import br.com.fpagency.fpedit.data.media.ThumbnailRepository
import br.com.fpagency.fpedit.data.media.VideoFreezeAndReverseRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.BeatMarker
import br.com.fpagency.fpedit.domain.model.ClipAnimationConfig
import br.com.fpagency.fpedit.domain.model.ClipAnimationEvaluator
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.SpeedCurvePreset
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.VideoFxEvaluator
import br.com.fpagency.fpedit.domain.model.ViralStickerCatalog
import br.com.fpagency.fpedit.domain.timeline.TimelineEngine
import br.com.fpagency.fpedit.feature.ai.CameraTrackingAnalyzer
import br.com.fpagency.fpedit.feature.ai.SmartReframeAnalyzer
import br.com.fpagency.fpedit.feature.ai.VideoStabilizerAnalyzer
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

@OptIn(ExperimentalCoroutinesApi::class)
class CapCutFilmoraUpgradeTest {

    private val testDispatcher = UnconfinedTestDispatcher()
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

    private val baseVideo1 = VideoClip(
        id = "v1",
        sourceUri = "file:///clip1.mp4",
        startPositionUs = 0L,
        sourceStartUs = 0L,
        sourceEndUs = 6_000_000L,
        durationUs = 6_000_000L,
        playbackSpeed = 1.0f,
        volume = 0.8f,
        rotation = 0,
        sourceWidth = 1080,
        sourceHeight = 1920
    )

    private val baseVideo2 = VideoClip(
        id = "v2",
        sourceUri = "file:///clip2.mp4",
        startPositionUs = 6_000_000L,
        sourceStartUs = 0L,
        sourceEndUs = 4_000_000L,
        durationUs = 4_000_000L,
        playbackSpeed = 1.0f,
        volume = 1.0f,
        rotation = 0,
        sourceWidth = 1080,
        sourceHeight = 1920
    )

    private val baseMusicClip = AudioClip(
        id = "a1",
        sourceUri = "file:///music.mp3",
        startPositionUs = 0L,
        sourceStartUs = 0L,
        sourceEndUs = 8_000_000L,
        volume = 1.0f,
        fadeInUs = 0L,
        fadeOutUs = 0L,
        title = "Beat",
        category = "music"
    )

    private val sampleProject = Project(
        id = "proj-upgrade",
        name = "Upgrade Test",
        thumbnail = null,
        createdAt = 1000L,
        updatedAt = 1000L,
        durationUs = 10_000_000L,
        width = 1080,
        height = 1920,
        frameRate = 30,
        aspectRatio = 9f / 16f,
        tracks = listOf(
            TimelineTrack("t-video", "proj-upgrade", TrackType.VIDEO, "Vídeo", listOf(baseVideo1, baseVideo2), false, true, 1f, 0),
            TimelineTrack("t-audio", "proj-upgrade", TrackType.AUDIO, "Áudio", listOf(baseMusicClip), false, true, 1f, 1)
        ),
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
            every { uri.toString() } returns str
            uri
        }
        every { mediaPlayerController.currentPositionUs } returns currentPositionFlow
        every { mediaPlayerController.durationUs } returns durationFlow
        every { mediaPlayerController.isPlaying } returns isPlayingFlow
        coEvery { projectRepository.getProjectById("proj-upgrade") } returns sampleProject
        currentPositionFlow.value = 0L
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkStatic(Uri::class)
    }

    private fun createViewModel(engine: TimelineEngine = TimelineEngine()): EditorViewModel {
        return EditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf("projectId" to "proj-upgrade")),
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
        ).also {
            it.ioDispatcher = testDispatcher
            it.loadProject("proj-upgrade")
        }
    }

    @Test
    fun `ClipAnimationEvaluator evaluates in out and combo deltas accurately`() {
        val cfg = ClipAnimationConfig(
            inPresetId = "fade_in",
            inDurationUs = 1_000_000L,
            outPresetId = "zoom_out",
            outDurationUs = 1_000_000L,
            comboPresetId = "pulse"
        )
        val start = ClipAnimationEvaluator.evaluate(cfg, 0L, 4_000_000L)
        assertEquals(0f, start.alphaMultiplier, 0.01f)

        val mid = ClipAnimationEvaluator.evaluate(cfg, 2_250_000L, 4_000_000L)
        assertTrue(mid.alphaMultiplier > 0.99f)
        assertTrue(mid.scaleMultiplier > 1.0f)

        val end = ClipAnimationEvaluator.evaluate(cfg, 4_000_000L, 4_000_000L)
        assertTrue(end.scaleMultiplier < 0.8f)
        assertTrue(end.alphaMultiplier < 0.2f)
    }

    @Test
    fun `VideoFxEvaluator evaluates glitch vhs shake strobe and noir`() {
        val fx = VideoFxEvaluator.evaluate(
            listOf("glitch", "vhs", "shake", "strobe", "noir"),
            localTimeUs = 10_000L
        )
        assertTrue(fx.hasAny())
        assertTrue(fx.glitchStrength > 0f)
        assertTrue(fx.vhsStrength > 0f)
        assertEquals(1.0f, fx.noirStrength, 0.01f)
        assertTrue(fx.zoomMultiplier > 1.0f)
        assertTrue(fx.strobeAlpha > 0f)
    }

    @Test
    fun `TimelineEngine snapPosition snaps magnetically to global BeatMarkers`() {
        val beatClip = baseVideo1.copy(
            startPositionUs = 1_000_000L,
            beatMarkers = listOf(BeatMarker(id = "b1", timeOffsetUs = 750_000L))
        )
        val proj = sampleProject.copy(
            tracks = listOf(
                TimelineTrack("t-video", "proj-upgrade", TrackType.VIDEO, "Vídeo", listOf(beatClip), false, true, 1f, 0)
            )
        )
        val engine = TimelineEngine(proj)
        assertEquals(1_750_000L, engine.snapPosition(1_710_000L, thresholdUs = 80_000L))
        assertEquals(1_500_000L, engine.snapPosition(1_500_000L, thresholdUs = 80_000L))
    }

    @Test
    fun `CapCutAudioDspProcessor applies fade-in and fade-out envelope when clipDurationUs is set`() {
        val sampleRate = 10_000
        val processor = CapCutAudioDspProcessor(
            initialVolumeGain = 1.0f,
            fadeInUs = 100_000L,
            fadeOutUs = 100_000L,
            clipDurationUs = 400_000L
        )
        val format = AudioProcessor.AudioFormat(sampleRate, 1, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)

        val totalFrames = 4000 // 0.4s at 10kHz
        val input = ByteBuffer.allocateDirect(totalFrames * 2).order(ByteOrder.LITTLE_ENDIAN)
        repeat(totalFrames) { input.putShort(20000) }
        input.flip()

        processor.queueInput(input)
        val out = processor.output.order(ByteOrder.LITTLE_ENDIAN)
        val firstSample = abs(out.getShort(0).toInt())
        val midSample = abs(out.getShort(2000 * 2).toInt())
        val lastSample = abs(out.getShort((totalFrames - 1) * 2).toInt())

        assertTrue("Expected fade-in near zero, got $firstSample", firstSample < 500)
        assertTrue("Expected mid near full amplitude, got $midSample", midSample > 18000)
        assertTrue("Expected fade-out near zero, got $lastSample", lastSample < 500)
    }

    @Test
    fun `extractAudioFromSelectedVideo creates AudioClip mutes video and undoes atomically`() = runTest {
        val engine = TimelineEngine()
        val vm = createViewModel(engine)
        vm.selectClip("t-video", "v1")

        vm.extractAudioFromSelectedVideo()

        val afterVideo = engine.currentProject.tracks.first { it.type == TrackType.VIDEO }
            .clips.first { it.id == "v1" } as VideoClip
        val afterAudioClips = engine.currentProject.tracks.first { it.type == TrackType.AUDIO }
            .clips.filterIsInstance<AudioClip>()

        assertTrue(afterVideo.isMuted)
        assertEquals(2, afterAudioClips.size)
        assertTrue(afterAudioClips.any { it.category == "extracted" && it.sourceUri == baseVideo1.sourceUri })

        vm.undo()

        val undoneVideo = engine.currentProject.tracks.first { it.type == TrackType.VIDEO }
            .clips.first { it.id == "v1" } as VideoClip
        val undoneAudioClips = engine.currentProject.tracks.first { it.type == TrackType.AUDIO }.clips
        assertFalse(undoneVideo.isMuted)
        assertEquals(1, undoneAudioClips.size)
    }

    @Test
    fun `applySpeedCurvePreset splits into segments ripples following clip and undoes cleanly`() = runTest {
        val engine = TimelineEngine()
        val vm = createViewModel(engine)
        vm.selectClip("t-video", "v1")

        vm.applySpeedCurvePreset(SpeedCurvePreset.MONTAGE)

        val videoClips = engine.currentProject.tracks.first { it.type == TrackType.VIDEO }
            .clips.filterIsInstance<VideoClip>()
        assertEquals(4, videoClips.size) // 3 segments from v1 + v2
        val endOfSegs = videoClips[2].startPositionUs + videoClips[2].durationUs
        assertEquals(endOfSegs, videoClips[3].startPositionUs)

        vm.undo()
        val undoneClips = engine.currentProject.tracks.first { it.type == TrackType.VIDEO }.clips
        assertEquals(2, undoneClips.size)
        assertEquals(6_000_000L, undoneClips[1].startPositionUs)
    }

    @Test
    fun `mirror rotate replace ducking fx and viral sticker actions work cleanly`() = runTest {
        val engine = TimelineEngine()
        val vm = createViewModel(engine)
        vm.selectClip("t-video", "v1")

        vm.toggleMirrorSelectedClip()
        var v1 = engine.currentProject.tracks.first { it.type == TrackType.VIDEO }.clips.first { it.id == "v1" } as VideoClip
        assertTrue(v1.isMirrored)

        vm.rotateSelectedClip90()
        v1 = engine.currentProject.tracks.first { it.type == TrackType.VIDEO }.clips.first { it.id == "v1" } as VideoClip
        assertEquals(90, v1.rotation)

        vm.toggleVideoEffect("glitch")
        v1 = engine.currentProject.tracks.first { it.type == TrackType.VIDEO }.clips.first { it.id == "v1" } as VideoClip
        assertTrue("glitch" in v1.effects)

        every { mediaInspector.inspectMedia("file:///new_clip.mp4") } returns MediaMetadataResult(
            durationUs = 12_000_000L,
            width = 1080,
            height = 1920,
            frameRate = 60,
            rotation = 0
        )
        vm.replaceSelectedVideoClip("file:///new_clip.mp4")
        v1 = engine.currentProject.tracks.first { it.type == TrackType.VIDEO }.clips.first { it.id == "v1" } as VideoClip
        assertEquals("file:///new_clip.mp4", v1.sourceUri)
        assertTrue("glitch" in v1.effects) // preserves FX

        // Auto-ducking toggle down to 22%, then back to 100%
        vm.applySmartAudioDucking(0.22f)
        var music = engine.currentProject.tracks.first { it.type == TrackType.AUDIO }.clips.first() as AudioClip
        assertEquals(0.22f, music.volume, 0.01f)
        vm.applySmartAudioDucking(0.22f)
        music = engine.currentProject.tracks.first { it.type == TrackType.AUDIO }.clips.first() as AudioClip
        assertEquals(1.0f, music.volume, 0.01f)

        // Viral Sticker adds styled TextOverlay
        val sticker = ViralStickerCatalog.presets.first()
        vm.addViralSticker(sticker)
        val textTrack = engine.currentProject.tracks.first { it.type == TrackType.TEXT }
        val addedText = textTrack.clips.first() as TextOverlay
        assertEquals(sticker.text, addedText.content)
        assertEquals(sticker.bgColorHex, addedText.backgroundColor)
    }
}
