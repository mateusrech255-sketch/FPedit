package br.com.fpagency.fpedit.feature.ai

import android.content.Context
import android.net.Uri
import br.com.fpagency.fpedit.data.media.AudioToolsRepository
import br.com.fpagency.fpedit.data.media.AutoCaptionResult
import br.com.fpagency.fpedit.data.media.BuiltInSfx
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.MediaMetadataResult
import br.com.fpagency.fpedit.data.media.TranscriptionStatus
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundType
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class AiLabViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val projectRepository: ProjectRepository = mockk(relaxed = true)
    private val mediaInspector: MediaInspector = mockk(relaxed = true)
    private val audioToolsRepository: AudioToolsRepository = mockk(relaxed = true)
    private val aiVoiceSynthesizer: AiVoiceSynthesizer = mockk(relaxed = true)
    private val userPreferencesRepository: UserPreferencesRepository = mockk(relaxed = true)
    private val geminiImageGenerator: GeminiImageGenerator = mockk(relaxed = true)
    private val geminiVideoGenerator: GeminiVideoGenerator = mockk(relaxed = true)
    private val geminiScriptGenerator: GeminiScriptGenerator = mockk(relaxed = true)
    private val smartReframeAnalyzer: SmartReframeAnalyzer = mockk(relaxed = true)
    private val context: Context = mockk(relaxed = true)

    private val projectsFlow = MutableStateFlow<List<Project>>(emptyList())

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { projectRepository.getAllProjects() } returns projectsFlow
        coEvery { userPreferencesRepository.getSnapshot() } returns UserPreferences()
        every { audioToolsRepository.builtInSfxCatalog } returns listOf(
            BuiltInSfx("impact", "Impacto", 550_000L),
            BuiltInSfx("whoosh", "Whoosh", 800_000L)
        )
        every { audioToolsRepository.rebuildProportionalWords(any(), any()) } returns emptyList()
        coEvery { smartReframeAnalyzer.analyzeClip(any(), any()) } returns SmartReframeResult(
            canvasScale = 1.25f,
            canvasOffsetX = 0.52f,
            canvasOffsetY = 0.48f
        )

        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers {
            val str = firstArg<String>()
            val uri = mockk<Uri>(relaxed = true)
            every { uri.scheme } returns if (str.startsWith("content://")) "content" else "file"
            every { uri.toString() } returns str
            uri
        }
        every { Uri.fromFile(any()) } answers {
            val file = firstArg<java.io.File>()
            val uri = mockk<Uri>(relaxed = true)
            every { uri.scheme } returns "file"
            every { uri.toString() } returns "file://${file.absolutePath}"
            uri
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkStatic(Uri::class)
    }

    private fun createViewModel(): AiLabViewModel = AiLabViewModel(
        projectRepository = projectRepository,
        mediaInspector = mediaInspector,
        audioToolsRepository = audioToolsRepository,
        aiVoiceSynthesizer = aiVoiceSynthesizer,
        userPreferencesRepository = userPreferencesRepository,
        geminiImageGenerator = geminiImageGenerator,
        geminiVideoGenerator = geminiVideoGenerator,
        geminiScriptGenerator = geminiScriptGenerator,
        smartReframeAnalyzer = smartReframeAnalyzer,
        context = context
    ).apply {
        ioDispatcher = testDispatcher
    }

    @Test
    fun `selectCategory filters tools by CapCut AI categories and tool shortcuts emit navigation events`() = runTest {
        val viewModel = createViewModel()
        val events = mutableListOf<AiLabEvent>()
        val job = backgroundScope.launch(testDispatcher) {
            viewModel.events.collect { events.add(it) }
        }

        assertEquals(AiLabCatalog.tools.size, viewModel.uiState.value.filteredTools.size)

        viewModel.selectCategory(AiToolCategory.VIDEO_EDIT)
        assertTrue(viewModel.uiState.value.filteredTools.all { it.category == AiToolCategory.VIDEO_EDIT })

        viewModel.selectCategory(AiToolCategory.VOICE_CAPTIONS)
        assertTrue(viewModel.uiState.value.filteredTools.all { it.category == AiToolCategory.VOICE_CAPTIONS })

        viewModel.onToolClicked(AiToolId.VIDEO_TRANSCRIBE)
        viewModel.onToolClicked(AiToolId.AUDIO_EXTRACTOR)

        assertEquals(
            listOf(AiLabEvent.NavigateToTranscribe, AiLabEvent.NavigateToAudioConvert),
            events
        )
        job.cancel()
    }

    @Test
    fun `AutoCut creates rhythmic 9x16 project with transitions filters adjustments and SFX track`() = runTest {
        val sfxFile = tempFolder.newFile("sfx_impact.wav").apply { writeBytes(ByteArray(128)) }
        coEvery { audioToolsRepository.getOrCreateSfxFile("impact") } returns sfxFile
        every { mediaInspector.inspectMedia(any()) } returns MediaMetadataResult(
            durationUs = 8_000_000L,
            width = 1080,
            height = 1920,
            frameRate = 30,
            rotation = 0
        )

        val viewModel = createViewModel()
        val events = mutableListOf<AiLabEvent>()
        val job = backgroundScope.launch(testDispatcher) {
            viewModel.events.collect { events.add(it) }
        }

        viewModel.selectAutoCutStyle(AutoCutStylePreset.KWAI_VIRAL)
        viewModel.onMediaPicked(
            action = AiMediaPickerAction.AUTOCUT,
            uris = listOf("content://media/clip1.mp4", "content://media/clip2.mp4")
        )

        val projectSlot = slot<Project>()
        coVerify(exactly = 1) { projectRepository.createProject(capture(projectSlot)) }
        val created = projectSlot.captured

        assertEquals(1080, created.width)
        assertEquals(1920, created.height)
        assertEquals(60, created.frameRate)
        assertTrue(created.exportSettings.aiUpscalingEnabled)
        assertTrue(created.exportSettings.opticalFlowEnabled)

        val videoTrack = created.tracks.first { it.type == TrackType.VIDEO }
        val clips = videoTrack.clips.filterIsInstance<VideoClip>()
        assertEquals(2, clips.size)
        assertEquals(AutoCutStylePreset.KWAI_VIRAL.maxClipDurationUs, clips[0].durationUs)
        assertEquals("vivid", clips[0].filterId)
        assertEquals("zoom", clips[1].transitionIn)

        val audioTrack = created.tracks.firstOrNull { it.type == TrackType.AUDIO }
        assertNotNull(audioTrack)
        val sfxClip = audioTrack?.clips?.firstOrNull() as? AudioClip
        assertEquals("sfx", sfxClip?.category)

        assertTrue(events.any { it is AiLabEvent.NavigateToEditor && it.projectId == created.id })
        job.cancel()
    }

    @Test
    fun `Script Writer generates variants transfers narration to TTS and creates voiceover captioned project`() = runTest {
        val wavFile = tempFolder.newFile("tts_voice.wav").apply { writeBytes(ByteArray(256)) }
        coEvery { aiVoiceSynthesizer.synthesizeToWav(any(), any()) } returns Result.success(wavFile)
        coEvery { geminiScriptGenerator.generateScripts(any(), any(), any()) } answers {
            val topic = firstArg<String>().ifBlank { "vídeo" }
            listOf(1, 2, 3).map { idx ->
                GeneratedAiScript(
                    variantLabel = "Opção $idx",
                    title = "Roteiro $idx sobre $topic",
                    totalSeconds = 15,
                    scenes = listOf(
                        AiScriptScene("00s - 05s", "Gancho", "Aprenda sobre $topic agora!", "Close no rosto", 5),
                        AiScriptScene("05s - 15s", "CTA", "Salve este vídeo e compartilhe.", "Texto na tela", 10)
                    ),
                    hashtags = listOf("#fpedit")
                )
            }
        }
        every { mediaInspector.inspectMedia(any()) } returns MediaMetadataResult(
            durationUs = 6_000_000L,
            width = 1080,
            height = 1920,
            frameRate = 30,
            rotation = 0
        )

        val viewModel = createViewModel()
        val events = mutableListOf<AiLabEvent>()
        val job = backgroundScope.launch(testDispatcher) {
            viewModel.events.collect { events.add(it) }
        }

        viewModel.onToolClicked(AiToolId.SCRIPT_WRITER)
        viewModel.updateScriptTopic("edição viral no Kwai")
        viewModel.selectScriptFormat(AiScriptFormat.HOOK_15S)
        viewModel.selectScriptTone(AiScriptTone.VIRAL_DIRECT)
        viewModel.generateScripts()

        assertEquals(3, viewModel.uiState.value.generatedScripts.size)
        assertTrue(
            viewModel.uiState.value.generatedScripts.first().fullNarrationText
                .contains("edição viral no Kwai")
        )

        viewModel.sendSelectedScriptToTts()
        assertEquals(AiToolId.TEXT_TO_SPEECH, viewModel.uiState.value.activeDialogTool)
        assertFalse(viewModel.uiState.value.ttsText.isBlank())

        viewModel.selectVoicePreset(AiVoicePreset.DEEP_CINEMA)
        viewModel.synthesizeTtsAndPickMedia()

        assertTrue(
            events.any {
                it is AiLabEvent.LaunchMultipleMediaPicker &&
                    it.action == AiMediaPickerAction.TTS_VOICEOVER_PROJECT
            }
        )

        viewModel.onMediaPicked(
            action = AiMediaPickerAction.TTS_VOICEOVER_PROJECT,
            uris = listOf("content://media/bg.mp4")
        )

        val projectSlot = slot<Project>()
        coVerify(exactly = 1) { projectRepository.createProject(capture(projectSlot)) }
        val created = projectSlot.captured
        assertTrue(created.tracks.any { it.type == TrackType.AUDIO })
        assertTrue(created.tracks.any { it.type == TrackType.SUBTITLE })
        job.cancel()
    }

    @Test
    fun `AutoCaptions attaches Vosk generated subtitle track to project`() = runTest {
        every { mediaInspector.inspectMedia(any()) } returns MediaMetadataResult(
            durationUs = 5_000_000L,
            width = 1080,
            height = 1920,
            frameRate = 30,
            rotation = 0
        )
        val generatedSub = SubtitleClip(
            id = "sub-1",
            text = "Bem-vindo ao laboratório de IA",
            startPositionUs = 0L,
            durationUs = 2_500_000L,
            isAutoGenerated = true
        )
        coEvery {
            audioToolsRepository.generateAutoSubtitles(any(), any(), any())
        } returns AutoCaptionResult(
            clips = listOf(generatedSub),
            status = TranscriptionStatus.SUCCESS
        )

        val viewModel = createViewModel()
        viewModel.onMediaPicked(
            action = AiMediaPickerAction.AUTO_CAPTIONS,
            uris = listOf("content://media/speech.mp4")
        )

        val projectSlot = slot<Project>()
        coVerify(exactly = 1) { projectRepository.createProject(capture(projectSlot)) }
        val subTrack = projectSlot.captured.tracks.firstOrNull { it.type == TrackType.SUBTITLE }
        assertNotNull(subTrack)
        assertEquals(1, subTrack?.clips?.size)
    }

    @Test
    fun `Quality Enhancer and Smart Reframe can transform an existing recent project`() = runTest {
        val existingProject = Project(
            id = "recent-1",
            name = "Meu Vídeo Bruto",
            thumbnail = null,
            createdAt = 100L,
            updatedAt = 100L,
            durationUs = 10_000_000L,
            width = 1920,
            height = 1080,
            frameRate = 30,
            aspectRatio = 16f / 9f,
            tracks = listOf(
                TimelineTrack(
                    id = "t-video",
                    projectId = "recent-1",
                    type = TrackType.VIDEO,
                    name = "Vídeo 1",
                    clips = listOf(
                        VideoClip(
                            id = "c-1",
                            sourceUri = "content://media/raw.mp4",
                            startPositionUs = 0L,
                            sourceStartUs = 0L,
                            sourceEndUs = 10_000_000L,
                            durationUs = 10_000_000L,
                            playbackSpeed = 1f,
                            volume = 1f,
                            rotation = 0
                        )
                    ),
                    isMuted = false,
                    isVisible = true,
                    volume = 1f,
                    order = 0
                )
            ),
            exportSettings = ExportSettings(
                format = "mp4",
                resolution = "1080p",
                frameRate = 30,
                bitrate = 15,
                codec = "h264",
                watermarkEnabled = false,
                aiUpscalingEnabled = false,
                opticalFlowEnabled = false
            )
        )

        val viewModel = createViewModel()
        val capturedProjects = mutableListOf<Project>()
        coEvery { projectRepository.createProject(capture(capturedProjects)) } returns Unit

        viewModel.selectEnhancerMode(AiEnhancerMode.CINEMA_PRO)
        viewModel.toggleSmooth60Fps(true)
        viewModel.applyQualityEnhancerToRecentProject(existingProject)

        val enhanced = capturedProjects.first()
        assertEquals(60, enhanced.frameRate)
        assertTrue(enhanced.exportSettings.aiUpscalingEnabled)
        assertTrue(enhanced.exportSettings.opticalFlowEnabled)
        val enhancedClip = enhanced.tracks.first().clips.first() as VideoClip
        assertEquals("cinema", enhancedClip.filterId)

        viewModel.selectReframeTarget(SmartReframeTarget.VERTICAL_9_16)
        viewModel.selectReframeBlurLevel(4)
        viewModel.applySmartReframeToRecentProject(existingProject)

        val reframed = capturedProjects.last()
        assertEquals(1080, reframed.width)
        assertEquals(1920, reframed.height)
        assertEquals(CanvasBackgroundType.BLUR, reframed.exportSettings.canvasBackground.type)
        assertEquals(4, reframed.exportSettings.canvasBackground.blurLevel)
    }
}
