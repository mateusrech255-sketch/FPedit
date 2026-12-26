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
import br.com.fpagency.fpedit.data.media.BackgroundCutoutResult
import br.com.fpagency.fpedit.data.media.CapCutAudioDspProcessor
import br.com.fpagency.fpedit.data.media.FreezeFrameResult
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.ReverseVideoResult
import br.com.fpagency.fpedit.data.media.ThumbnailRepository
import br.com.fpagency.fpedit.data.media.VideoFreezeAndReverseRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.AudioEnhancementSettings
import br.com.fpagency.fpedit.domain.model.AutoReframePreset
import br.com.fpagency.fpedit.domain.model.AutoReframeSpeed
import br.com.fpagency.fpedit.domain.model.BackgroundRemovalConfig
import br.com.fpagency.fpedit.domain.model.BackgroundRemovalMode
import br.com.fpagency.fpedit.domain.model.BeatGenerationMode
import br.com.fpagency.fpedit.domain.model.BeatMarker
import br.com.fpagency.fpedit.domain.model.CameraTrackingConfig
import br.com.fpagency.fpedit.domain.model.CameraTrackingTargetType
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundType
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.ClipKeyframe
import br.com.fpagency.fpedit.domain.model.ClipMask
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.MaskType
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.StabilizationInterpolator
import br.com.fpagency.fpedit.domain.model.StabilizationLevel
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.VoiceIsolationMode
import br.com.fpagency.fpedit.domain.timeline.TimelineEngine
import br.com.fpagency.fpedit.feature.ai.CameraTrackingAnalyzer
import br.com.fpagency.fpedit.feature.ai.CameraTrackingResult
import br.com.fpagency.fpedit.feature.ai.SmartReframeAnalyzer
import br.com.fpagency.fpedit.feature.ai.SmartReframeResult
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@OptIn(ExperimentalCoroutinesApi::class)
class CapCutFeaturesTest {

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

    private val videoClip = VideoClip(
        id = "v1",
        sourceUri = "file:///video.mp4",
        startPositionUs = 0L,
        sourceStartUs = 0L,
        sourceEndUs = 6_000_000L,
        durationUs = 6_000_000L,
        playbackSpeed = 1.0f,
        volume = 1.0f,
        rotation = 0,
        sourceWidth = 1920,
        sourceHeight = 1080
    )

    private val audioClip = AudioClip(
        id = "a1",
        sourceUri = "file:///music.mp3",
        startPositionUs = 1_000_000L,
        sourceStartUs = 0L,
        sourceEndUs = 4_000_000L,
        volume = 1.0f,
        fadeInUs = 0L,
        fadeOutUs = 0L,
        title = "Beat Track"
    )

    private val baseProject = Project(
        id = "p1",
        name = "CapCut Parity",
        thumbnail = null,
        createdAt = 1L,
        updatedAt = 1L,
        durationUs = 6_000_000L,
        width = 1920,
        height = 1080,
        frameRate = 30,
        aspectRatio = 16f / 9f,
        tracks = listOf(
            TimelineTrack("t-video", "p1", TrackType.VIDEO, "Video", listOf<Clip>(videoClip), false, true, 1f, 0),
            TimelineTrack("t-audio", "p1", TrackType.AUDIO, "Audio", listOf<Clip>(audioClip), false, true, 1f, 1)
        ),
        exportSettings = ExportSettings("mp4", "1080p", 30, 10_000_000, "h264", false, false, false)
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers {
            val s = firstArg<String>()
            mockk<Uri>(relaxed = true).also { u ->
                every { u.scheme } returns if (s.startsWith("content://")) "content" else "file"
                every { u.path } returns s.removePrefix("file://")
            }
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

    private fun createVm(project: Project = baseProject): EditorViewModel {
        return EditorViewModel(
            savedStateHandle = SavedStateHandle(),
            projectRepository = projectRepository,
            timelineEngine = TimelineEngine(project),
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
    fun `volume supports up to 1000 percent and CapCutAudioDspProcessor boosts without clipping`() {
        val vm = createVm()
        vm.selectClip("t-video", "v1")
        vm.setSelectedClipVolume(10.0f)

        val updated = vm.timelineEngine.currentProject.tracks[0].clips[0] as VideoClip
        assertEquals(10.0f, updated.volume, 0.001f)

        vm.setSelectedClipVolume(15.0f)
        val clamped = vm.timelineEngine.currentProject.tracks[0].clips[0] as VideoClip
        assertEquals(10.0f, clamped.volume, 0.001f)

        // Verifica DSP em 1000% (10.0x) sem overflow de 16 bits
        val dsp = CapCutAudioDspProcessor(initialVolumeGain = 10.0f)
        val fmt = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)
        dsp.configure(fmt)
        dsp.flush(AudioProcessor.StreamMetadata.DEFAULT)

        val inBuf = ByteBuffer.allocateDirect(512).order(ByteOrder.LITTLE_ENDIAN)
        repeat(256) {
            inBuf.putShort(6000) // ~0.18 amplitude -> 10x = 1.8 -> soft-limited abaixo de 32767
        }
        inBuf.flip()
        dsp.queueInput(inBuf)
        val outBuf = dsp.output.order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(512, outBuf.remaining())
        while (outBuf.hasRemaining()) {
            val s = outBuf.short.toInt()
            assertTrue("Sample deve ser positivo sem wraparound: $s", s in 25000..32767)
        }
    }

    @Test
    fun `noise reduction and voice isolation STFT DSP attenuate non-speech noise and preserve center speech`() {
        val sampleRate = 44100
        val frames = 3072
        val dspVoice = CapCutAudioDspProcessor(
            initialVolumeGain = 1.0f,
            initialEnhancement = AudioEnhancementSettings(
                noiseReductionEnabled = true,
                noiseReductionIntensity = 0.9f,
                voiceIsolationMode = VoiceIsolationMode.KEEP_VOICE,
                voiceIsolationIntensity = 0.95f
            )
        )
        dspVoice.configure(AudioProcessor.AudioFormat(sampleRate, 2, C.ENCODING_PCM_16BIT))
        dspVoice.flush(AudioProcessor.StreamMetadata.DEFAULT)

        // 1) Sinal puro fora de fase (L = -R, típico acompanhamento estéreo lateral sem voz central)
        val inBufSide = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val sideVal = (sin(2.0 * PI * 40.0 * i / sampleRate) * 12000.0).toInt().toShort()
            inBufSide.putShort(sideVal)
            inBufSide.putShort((-sideVal).toShort())
        }
        inBufSide.flip()
        dspVoice.queueInput(inBufSide)
        val outSide = dspVoice.output.order(ByteOrder.LITTLE_ENDIAN)
        var maxSideOut = 0
        outSide.position(1536 * 4)
        while (outSide.hasRemaining()) {
            maxSideOut = maxOf(maxSideOut, abs(outSide.short.toInt()))
        }
        assertTrue("Isolamento Keep Voice + HP 85Hz deve atenuar sinal lateral de 40Hz (max=$maxSideOut)", maxSideOut < 3500)

        // 2) Voz central (L = R em 1000Hz) com Keep Voice deve manter amplitude clara com OLA completo
        dspVoice.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val inBufVoice = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val v = (sin(2.0 * PI * 1000.0 * i / sampleRate) * 14000.0).toInt().toShort()
            inBufVoice.putShort(v)
            inBufVoice.putShort(v)
        }
        inBufVoice.flip()
        dspVoice.queueInput(inBufVoice)
        val outVoice = dspVoice.output.order(ByteOrder.LITTLE_ENDIAN)
        var maxVoiceOut = 0
        outVoice.position(1536 * 4)
        while (outVoice.hasRemaining()) {
            maxVoiceOut = maxOf(maxVoiceOut, abs(outVoice.short.toInt()))
        }
        assertTrue("Voz central em 1kHz deve ser preservada com ganho claro (max=$maxVoiceOut)", maxVoiceOut > 10000)
    }

    @Test
    fun `freeze inserts 3s image clip at playhead and splits video`() = runTest {
        coEvery {
            videoFreezeAndReverseRepository.captureFreezeFrame(any(), any(), any())
        } returns FreezeFrameResult("file:///freeze_1.png", 1920, 1080)

        val vm = createVm()
        vm.selectClip("t-video", "v1")
        currentPositionFlow.value = 2_000_000L

        vm.freezeSelectedClipAtPlayhead()

        val videoClips = vm.timelineEngine.currentProject.tracks[0].clips.filterIsInstance<VideoClip>()
        assertEquals(3, videoClips.size)
        assertEquals(0L, videoClips[0].startPositionUs)
        assertEquals(2_000_000L, videoClips[0].durationUs)

        assertTrue(videoClips[1].isFreezeFrame)
        assertTrue(videoClips[1].isImage)
        assertEquals(2_000_000L, videoClips[1].startPositionUs)
        assertEquals(3_000_000L, videoClips[1].durationUs)

        assertEquals(5_000_000L, videoClips[2].startPositionUs)
        assertEquals(4_000_000L, videoClips[2].durationUs)
        assertEquals(9_000_000L, vm.timelineEngine.currentProject.durationUs)
    }

    @Test
    fun `reverse replaces video uri and toggles cleanly back to original`() = runTest {
        coEvery {
            videoFreezeAndReverseRepository.reverseVideoSegment(any(), any(), any(), any())
        } returns ReverseVideoResult("file:///reversed.mp4", 6_000_000L, 1920, 1080)

        val vm = createVm()
        vm.selectClip("t-video", "v1")
        vm.toggleReverseSelectedClip()

        var clip = vm.timelineEngine.currentProject.tracks[0].clips[0] as VideoClip
        assertTrue(clip.isReversed)
        assertEquals("file:///reversed.mp4", clip.sourceUri)
        assertEquals("file:///video.mp4", clip.originalSourceUri)

        // Segundo clique restaura instantaneamente o vídeo original
        vm.toggleReverseSelectedClip()
        clip = vm.timelineEngine.currentProject.tracks[0].clips[0] as VideoClip
        assertFalse(clip.isReversed)
        assertEquals("file:///video.mp4", clip.sourceUri)
    }

    @Test
    fun `link clips moves linked video and audio together and unlinks cleanly`() {
        val vm = createVm()
        vm.selectClip("t-video", "v1")
        vm.toggleLinkWithClip("a1")

        val linkedV = vm.timelineEngine.currentProject.tracks[0].clips[0]
        val linkedA = vm.timelineEngine.currentProject.tracks[1].clips[0]
        assertNotNull(linkedV.linkGroupId)
        assertEquals(linkedV.linkGroupId, linkedA.linkGroupId)

        // Mover v1 de 0s para 2s deve mover a1 de 1s para 3s juntos!
        vm.moveClip("t-video", "v1", 2_000_000L)
        assertEquals(2_000_000L, vm.timelineEngine.currentProject.tracks[0].clips[0].startPositionUs)
        assertEquals(3_000_000L, vm.timelineEngine.currentProject.tracks[1].clips[0].startPositionUs)

        vm.unlinkSelectedClipGroup()
        assertNull(vm.timelineEngine.currentProject.tracks[0].clips[0].linkGroupId)
        assertNull(vm.timelineEngine.currentProject.tracks[1].clips[0].linkGroupId)
    }

    @Test
    fun `mask and opacity and background removal update clip properties cleanly`() = runTest {
        coEvery {
            backgroundCutoutProcessor.generateAutoCutout(any(), any(), any(), any(), any(), any(), any())
        } returns BackgroundCutoutResult("file:///matte.mp4", isImageCutout = false, processedFrames = 90)

        val vm = createVm()
        vm.selectClip("t-video", "v1")

        vm.setSelectedClipOpacity(0.45f)
        vm.updateSelectedClipMask(ClipMask(type = MaskType.HEART, feather = 0.25f, inverted = true))
        vm.applyAutoBackgroundCutout(invert = false, edgeFeather = 0.1f)

        val clip = vm.timelineEngine.currentProject.tracks[0].clips[0] as VideoClip
        assertEquals(0.45f, clip.opacity, 0.001f)
        assertEquals(MaskType.HEART, clip.mask.type)
        assertTrue(clip.mask.inverted)
        assertEquals(BackgroundRemovalMode.AUTO_CUTOUT, clip.backgroundRemoval.mode)
        assertEquals("file:///matte.mp4", clip.backgroundRemoval.matteUri)

        vm.updateChromaKeyConfig(BackgroundRemovalConfig(chromaColorHex = "#00FF00", chromaSimilarity = 0.42f))
        val chromaClip = vm.timelineEngine.currentProject.tracks[0].clips[0] as VideoClip
        assertEquals(BackgroundRemovalMode.CHROMA_KEY, chromaClip.backgroundRemoval.mode)
        assertEquals(0.42f, chromaClip.backgroundRemoval.chromaSimilarity, 0.001f)
    }

    @Test
    fun `stabilization and camera tracking and auto reframe update clip and project`() = runTest {
        val deltas = listOf(0.04f to -0.03f, -0.05f to 0.04f, 0.05f to -0.04f, -0.04f to 0.03f)
        val stab = VideoStabilizerAnalyzer.buildStabilizationFromFrameDeltas(
            timestampsUs = listOf(0L, 100_000L, 200_000L, 300_000L, 400_000L),
            frameDeltas = deltas,
            level = StabilizationLevel.MEDIUM
        )
        assertTrue(stab.isActive())
        assertEquals(StabilizationLevel.MEDIUM.cropScale, stab.cropScale, 0.001f)
        val midStab = StabilizationInterpolator.evaluate(stab, 150_000L)
        assertTrue(abs(midStab.offsetX) <= 0.06f)

        coEvery { videoStabilizerAnalyzer.analyzeStabilization(any(), any(), any()) } returns stab
        coEvery { cameraTrackingAnalyzer.trackSubject(any(), any(), any(), any()) } returns CameraTrackingResult(
            keyframes = listOf(
                ClipKeyframe(timeOffsetUs = 0L, scale = 1.4f, positionX = 0.42f, positionY = 0.5f),
                ClipKeyframe(timeOffsetUs = 2_000_000L, scale = 1.4f, positionX = 0.58f, positionY = 0.5f)
            ),
            trackedPointsCount = 2,
            detectedTargetSummary = "Rosto rastreado"
        )
        coEvery { smartReframeAnalyzer.analyzeClip(any(), any()) } returns SmartReframeResult(
            canvasScale = 1.25f,
            canvasOffsetX = 0.48f,
            canvasOffsetY = 0.50f,
            keyframes = emptyList(),
            detectedFacesCount = 1
        )

        val vm = createVm()
        vm.selectClip("t-video", "v1")
        vm.applyStabilizationToSelectedClip(StabilizationLevel.MEDIUM)
        vm.startCameraTracking(CameraTrackingConfig(targetType = CameraTrackingTargetType.FACE, zoomStrength = 1.4f))

        val trackedClip = vm.timelineEngine.currentProject.tracks[0].clips[0] as VideoClip
        assertTrue(trackedClip.stabilization.isActive())
        assertTrue(trackedClip.cameraTracking.enabled)
        assertEquals(2, trackedClip.keyframes.size)

        vm.applyAutoReframeInEditor(AutoReframePreset.RATIO_9_16, AutoReframeSpeed.NORMAL, applyBlurBackground = true)
        val reframedProj = vm.timelineEngine.currentProject
        assertEquals(1080, reframedProj.width)
        assertEquals(1920, reframedProj.height)
        val reframedClip = reframedProj.tracks[0].clips[0] as VideoClip
        assertEquals(CanvasBackgroundType.BLUR, reframedClip.background?.type)
        assertEquals(1.25f, reframedClip.canvasScale, 0.001f)
    }

    @Test
    fun `beat analyzer detects rhythmic pulses and ViewModel adds toggles beats`() = runTest {
        // Gera áudio PCM sintético com 4 batidas de 120 BPM (a cada 0.5s em 2.5s)
        val sr = 8000
        val samples = FloatArray(sr * 3)
        val beatTimesSec = listOf(0.5f, 1.0f, 1.5f, 2.0f)
        for (bt in beatTimesSec) {
            val startIdx = (bt * sr).toInt()
            for (k in 0 until 400) {
                if (startIdx + k < samples.size) {
                    val env = 1.0f - (k / 400f)
                    samples[startIdx + k] = (sin(2.0 * PI * 90.0 * k / sr) * env).toFloat()
                }
            }
        }
        val detected = AudioBeatAnalyzer.detectBeatsFromMonoPcm(
            samples = samples,
            sampleRate = sr,
            playbackSpeed = 1.0f,
            mode = BeatGenerationMode.DOWNBEAT
        )
        assertTrue("Deve detectar >= 3 batidas sintéticas (encontrou ${detected.size})", detected.size >= 3)

        coEvery { audioBeatAnalyzer.detectBeats(any(), any(), any(), any(), any()) } returns listOf(
            BeatMarker(timeOffsetUs = 500_000L),
            BeatMarker(timeOffsetUs = 1_000_000L)
        )
        val vm = createVm()
        vm.selectClip("t-audio", "a1")
        vm.generateBeatsForSelectedClip(BeatGenerationMode.DOWNBEAT)

        var aClip = vm.timelineEngine.currentProject.tracks[1].clips[0] as AudioClip
        assertEquals(2, aClip.beatMarkers.size)

        // Adiciona batida manual em 2.5s (1.5s dentro de a1 que começa em 1.0s)
        currentPositionFlow.value = 2_500_000L
        vm.toggleBeatAtPlayhead()
        aClip = vm.timelineEngine.currentProject.tracks[1].clips[0] as AudioClip
        assertEquals(3, aClip.beatMarkers.size)
    }

    @Test
    fun `text overlay opacity updates directly`() {
        val textClip = TextOverlay(
            id = "txt1",
            content = "Oi",
            startPositionUs = 0L,
            durationUs = 3_000_000L,
            fontSize = 20f,
            color = "#FFFFFF",
            positionX = 0.5f,
            positionY = 0.5f,
            animation = null
        )
        val proj = baseProject.copy(
            tracks = baseProject.tracks + TimelineTrack(
                "t-text", "p1", TrackType.TEXT, "Texto", listOf<Clip>(textClip), false, true, 1f, 2
            )
        )
        val vm = createVm(proj)
        vm.selectClip("t-text", "txt1")
        vm.setSelectedClipOpacity(0.62f)
        val updated = vm.timelineEngine.currentProject.tracks[2].clips[0] as TextOverlay
        assertEquals(0.62f, updated.opacity, 0.001f)
    }
}
