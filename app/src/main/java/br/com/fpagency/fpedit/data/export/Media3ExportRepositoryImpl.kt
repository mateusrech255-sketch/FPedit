package br.com.fpagency.fpedit.data.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.opengl.GLES20
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.Layout
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.GlObjectsProvider
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.PassthroughShaderProgram
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.EncoderSelector
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import br.com.fpagency.fpedit.data.media.CapCutAudioDspProcessor
import br.com.fpagency.fpedit.domain.export.ExportRepository
import br.com.fpagency.fpedit.domain.export.ExportState
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.BackgroundRemovalConfig
import br.com.fpagency.fpedit.domain.model.BackgroundRemovalMode
import br.com.fpagency.fpedit.domain.model.CanvasBackground
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundCatalog
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundType
import br.com.fpagency.fpedit.domain.model.ClipAnimationConfig
import br.com.fpagency.fpedit.domain.model.ClipAnimationEvaluator
import br.com.fpagency.fpedit.domain.model.ClipKeyframe
import br.com.fpagency.fpedit.domain.model.ClipMask
import br.com.fpagency.fpedit.domain.model.ClipStabilization
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.assets.CloudAssetRuntimeRegistry
import br.com.fpagency.fpedit.domain.assets.TransitionEvaluator
import br.com.fpagency.fpedit.domain.model.ImageAdjustments
import br.com.fpagency.fpedit.domain.model.KeyframeInterpolator
import br.com.fpagency.fpedit.domain.model.KeyframeTransform
import br.com.fpagency.fpedit.domain.model.MaskType
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.StabilizationInterpolator
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.VideoCrop
import br.com.fpagency.fpedit.domain.model.VideoFxEvaluator
import br.com.fpagency.fpedit.domain.model.effectiveBackground
import br.com.fpagency.fpedit.domain.timeline.endPositionUs
import br.com.fpagency.fpedit.feature.editor.components.MaskPathBuilder
import br.com.fpagency.fpedit.feature.editor.components.createPresetBackgroundBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Singleton
class Media3ExportRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val hardwareAccelerationManager: HardwareAccelerationManager
) : ExportRepository {

    @Volatile
    private var activeTransformer: Transformer? = null

    @Volatile
    private var exportJob: Job? = null

    override fun exportProject(project: Project, settings: ExportSettings): Flow<ExportState> = callbackFlow {
        trySend(ExportState.Validating)

        val validationError = validate(project, settings)
        if (validationError != null) {
            trySend(ExportState.Failed(validationError))
            close()
            return@callbackFlow
        }

        val outputDir = context.cacheDir
        val tempFile = File(outputDir, "fpedit_export_${System.currentTimeMillis()}.mp4")
        if (tempFile.exists()) {
            tempFile.delete()
        }

        val dynamicOverlayHolder = AtomicReference<TimelineCanvasBitmapOverlay?>(null)

        val composition = try {
            buildComposition(project, settings) { overlay ->
                dynamicOverlayHolder.set(overlay)
            }
        } catch (e: Exception) {
            trySend(ExportState.Failed("Erro ao construir composição: ${e.localizedMessage ?: e.message}"))
            close()
            return@callbackFlow
        }

        if (composition == null) {
            trySend(ExportState.Failed("Não foi possível gerar a composição para os vídeos/faixas do projeto."))
            close()
            return@callbackFlow
        }

        val isCompleted = AtomicBoolean(false)
        val isFailed = AtomicBoolean(false)
        val failureMessage = AtomicReference<String?>(null)

        val transformerListener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                isCompleted.set(true)
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException
            ) {
                android.util.Log.e("FPeditExport", "Export error (${exportException.errorCodeName})", exportException)
                isFailed.set(true)
                val rootCause = generateSequence<Throwable>(exportException) { it.cause }.lastOrNull()
                val detail = rootCause?.takeIf { it !== exportException }?.let { " (${it.message})" } ?: ""
                failureMessage.set(
                    (exportException.localizedMessage
                        ?: exportException.message
                        ?: "Falha durante o processo de exportação.") + detail
                )
            }
        }

        val videoMimeType = parseVideoMimeType(settings.codec)
        val bitrateBps = parseBitrateBps(settings.bitrate)

        val videoEncoderSettings = VideoEncoderSettings.Builder()
            .setBitrate(bitrateBps)
            .setEncoderPerformanceParameters(
                VideoEncoderSettings.NO_VALUE,
                VideoEncoderSettings.NO_VALUE
            )
            .build()

        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setVideoEncoderSelector(EncoderSelector.DEFAULT)
            .setRequestedVideoEncoderSettings(videoEncoderSettings)
            .setEnableFallback(true)
            .setEnableFormatFallback(true)
            .setCodecPriority(C.PRIORITY_PROCESSING_FOREGROUND)
            .build()

        val transformer = withContext(Dispatchers.Main) {
            Transformer.Builder(context)
                .setVideoMimeType(videoMimeType)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(transformerListener)
                .build()
        }

        activeTransformer = transformer

        try {
            withContext(Dispatchers.Main) {
                transformer.start(composition, tempFile.absolutePath)
            }
        } catch (e: Exception) {
            trySend(ExportState.Failed("Falha ao iniciar exportador: ${e.localizedMessage ?: e.message}"))
            if (tempFile.exists()) tempFile.delete()
            dynamicOverlayHolder.get()?.disposeResources()
            activeTransformer = null
            close()
            return@callbackFlow
        }

        val progressHolder = ProgressHolder()
        val pollingJob = launch(Dispatchers.Default) {
            while (isActive && !isCompleted.get() && !isFailed.get()) {
                val progressState = withContext(Dispatchers.Main) {
                    transformer.getProgress(progressHolder)
                }

                if (progressState == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val progressFloat = (progressHolder.progress / 100f).coerceIn(0f, 1f)
                    trySend(ExportState.Exporting(progressFloat))
                }
                delay(100L)
            }

            if (!isActive) return@launch

            dynamicOverlayHolder.get()?.disposeResources()

            if (isFailed.get()) {
                if (tempFile.exists()) tempFile.delete()
                trySend(ExportState.Failed(failureMessage.get() ?: "Exportação falhou."))
                activeTransformer = null
                close()
            } else if (isCompleted.get()) {
                trySend(ExportState.Exporting(1.0f))
                try {
                    val outputUriString = saveToMediaStore(context, tempFile, project.name, settings)
                    trySend(ExportState.Completed(outputUriString))
                } catch (e: Exception) {
                    trySend(ExportState.Failed("Erro ao salvar no MediaStore: ${e.localizedMessage ?: e.message}"))
                } finally {
                    if (tempFile.exists()) tempFile.delete()
                    activeTransformer = null
                    close()
                }
            }
        }

        exportJob = pollingJob

        awaitClose {
            pollingJob.cancel()
            val tf = activeTransformer
            activeTransformer = null
            if (tf != null) {
                cancelTransformerSafely(tf)
            }
            dynamicOverlayHolder.get()?.disposeResources()
            if (tempFile.exists()) tempFile.delete()
        }
    }.flowOn(Dispatchers.Default)

    override fun cancelExport() {
        val tf = activeTransformer
        activeTransformer = null
        if (tf != null) {
            cancelTransformerSafely(tf)
        }
        exportJob?.cancel()
        exportJob = null
    }

    private fun cancelTransformerSafely(transformer: Transformer) {
        val mainLooper = Looper.getMainLooper()
        if (mainLooper == null || Looper.myLooper() == mainLooper) {
            try {
                transformer.cancel()
            } catch (_: Exception) {}
        } else {
            Handler(mainLooper).post {
                try {
                    transformer.cancel()
                } catch (_: Exception) {}
            }
        }
    }

    private fun validate(project: Project, settings: ExportSettings): String? {
        if (project.tracks.isEmpty()) {
            return "O projeto não possui faixas."
        }
        val hasClips = project.tracks.any { it.clips.isNotEmpty() }
        if (!hasClips) {
            return "O projeto não possui clipes para exportação."
        }
        if (project.durationUs <= 0L) {
            return "Duração do projeto é inválida."
        }
        if (settings.frameRate <= 0) {
            return "Taxa de quadros inválida."
        }
        return null
    }

    private fun buildComposition(
        project: Project,
        settings: ExportSettings,
        onOverlayCreated: (TimelineCanvasBitmapOverlay) -> Unit
    ): Composition? {
        val (targetWidth, targetHeight) = parseTargetResolution(
            settings.resolution,
            project.width,
            project.height,
            project.aspectRatio
        )

        val compositionVideoEffects = mutableListOf<Effect>()
        compositionVideoEffects.add(
            Presentation.createForWidthAndHeight(
                targetWidth,
                targetHeight,
                Presentation.LAYOUT_SCALE_TO_FIT
            )
        )

        if (settings.aiUpscalingEnabled) {
            compositionVideoEffects.add(AiSuperResGlEffect())
        }

        if (settings.opticalFlowEnabled && settings.frameRate >= 48) {
            compositionVideoEffects.add(OpticalFlowSmoothGlEffect(settings.frameRate.toFloat()))
        }

        if (settings.frameRate > 0) {
            compositionVideoEffects.add(
                SafeFrameDropGlEffect(settings.frameRate.toFloat())
            )
        }

        val textOverlays = project.tracks
            .filter { it.type == TrackType.TEXT && it.isVisible }
            .flatMap { it.clips.filterIsInstance<TextOverlay>() }

        val subtitles = project.tracks
            .filter { it.type == TrackType.SUBTITLE && it.isVisible }
            .flatMap { it.clips.filterIsInstance<SubtitleClip>() }

        val piPOverlays = project.tracks
            .filter { it.type == TrackType.OVERLAY && it.isVisible }
            .flatMap { it.clips.filterIsInstance<OverlayClip>() }

        val transitionClips = project.tracks
            .filter { it.type == TrackType.VIDEO && it.isVisible }
            .flatMap { it.clips.filterIsInstance<VideoClip>() }
            .filter { !it.transitionIn.isNullOrBlank() && it.transitionIn != "none" }

        if (textOverlays.isNotEmpty() || subtitles.isNotEmpty() || piPOverlays.isNotEmpty() || transitionClips.isNotEmpty()) {
            val canvasOverlay = TimelineCanvasBitmapOverlay(
                context = context,
                hardwareAccelerationManager = hardwareAccelerationManager,
                width = targetWidth,
                height = targetHeight,
                targetFrameRate = settings.frameRate.coerceIn(24, 144),
                texts = textOverlays,
                subtitles = subtitles,
                overlays = piPOverlays,
                transitions = transitionClips
            )
            onOverlayCreated(canvasOverlay)
            compositionVideoEffects.add(OverlayEffect(listOf(canvasOverlay)))
        }

        val compositionEffects = Effects(emptyList(), compositionVideoEffects)
        val sequences = mutableListOf<EditedMediaItemSequence>()
        val sortedTracks = project.tracks.sortedBy { it.order }

        for (track in sortedTracks) {
            if (track.clips.isEmpty()) continue

            when (track.type) {
                TrackType.VIDEO -> {
                    val videoClips = track.clips.filterIsInstance<VideoClip>().sortedBy { it.startPositionUs }
                    if (videoClips.isEmpty()) continue

                    val sequenceBuilder = EditedMediaItemSequence.Builder(
                        setOf(C.TRACK_TYPE_VIDEO, C.TRACK_TYPE_AUDIO)
                    )

                    var currentCursorUs = 0L

                    for (clip in videoClips) {
                        if (clip.startPositionUs > currentCursorUs) {
                            sequenceBuilder.addGap(clip.startPositionUs - currentCursorUs)
                        }

                        val effectiveSourceUri = if (
                            clip.isImage &&
                            clip.backgroundRemoval.mode == BackgroundRemovalMode.AUTO_CUTOUT &&
                            !clip.backgroundRemoval.matteUri.isNullOrBlank()
                        ) {
                            clip.backgroundRemoval.matteUri
                        } else {
                            clip.sourceUri
                        }

                        val itemBuilder = if (clip.isImage) {
                            val imageDurationMs = (clip.durationUs / 1000L).coerceAtLeast(100L)
                            val mediaItem = MediaItem.Builder()
                                .setUri(parseUri(effectiveSourceUri))
                                .setImageDurationMs(imageDurationMs)
                                .build()
                            EditedMediaItem.Builder(mediaItem)
                                .setFrameRate(settings.frameRate.coerceAtLeast(24))
                        } else {
                            val clippingConfig = MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionUs(clip.sourceStartUs.coerceAtLeast(0L))
                                .setEndPositionUs(clip.sourceEndUs.coerceAtLeast(clip.sourceStartUs + 1_000L))
                                .build()
                            val mediaItem = MediaItem.Builder()
                                .setUri(parseUri(effectiveSourceUri))
                                .setClippingConfiguration(clippingConfig)
                                .build()
                            EditedMediaItem.Builder(mediaItem)
                                .setFrameRate(settings.frameRate.coerceAtLeast(24))
                        }

                        val effectiveVol = if (track.isMuted || clip.isMuted) 0f else (clip.volume * track.volume).coerceIn(0f, 10.0f)
                        if (effectiveVol == 0f) {
                            itemBuilder.setRemoveAudio(true)
                        }
                        if (!track.isVisible) {
                            itemBuilder.setRemoveVideo(true)
                        }

                        val clipVideoEffects = mutableListOf<Effect>()
                        if (clip.rotation != 0 || clip.isMirrored) {
                            clipVideoEffects.add(
                                ScaleAndRotateTransformation.Builder()
                                    .setScale(if (clip.isMirrored) -1f else 1f, 1f)
                                    .setRotationDegrees(clip.rotation.toFloat())
                                    .build()
                            )
                        }
                        if (!clip.crop.isDefault()) {
                            clipVideoEffects.add(VideoCropGlEffect(clip.crop))
                        }
                        if (!clip.isImage && clip.stabilization.isActive()) {
                            clipVideoEffects.add(StabilizationGlEffect(clip.stabilization))
                        }
                        buildFilterGlEffect(clip.filterId)?.let { clipVideoEffects.add(it) }
                        if (!clip.adjustments.isDefault()) {
                            clipVideoEffects.add(
                                ImageAdjustmentsGlEffect(
                                    adjustments = clip.adjustments,
                                    targetFrameRate = settings.frameRate.coerceIn(24, 144)
                                )
                            )
                        }
                        if (clip.effects.any { it.isNotBlank() && it != "none" }) {
                            clipVideoEffects.add(VideoFxGlEffect(clip.effects))
                        }
                        if (clip.backgroundRemoval.mode == BackgroundRemovalMode.CHROMA_KEY) {
                            clipVideoEffects.add(ChromaKeyGlEffect(clip.backgroundRemoval))
                        } else if (!clip.isImage &&
                            clip.backgroundRemoval.mode == BackgroundRemovalMode.AUTO_CUTOUT &&
                            !clip.backgroundRemoval.matteUri.isNullOrBlank()
                        ) {
                            clipVideoEffects.add(
                                AlphaMatteCutoutGlEffect(
                                    context = context,
                                    matteUri = clip.backgroundRemoval.matteUri,
                                    playbackSpeed = clip.playbackSpeed
                                )
                            )
                        }
                        if (clip.mask.isActive()) {
                            clipVideoEffects.add(ClipMaskGlEffect(clip.mask))
                        }

                        val effectiveBg = clip.effectiveBackground(project)
                        val hasGeometricTransition = TransitionEvaluator.hasGeometricMotion(clip.transitionIn)
                        val hasCanvasTransform = abs(clip.canvasScale - 1.0f) > 0.005f ||
                            abs(clip.canvasOffsetX - 0.5f) > 0.005f ||
                            abs(clip.canvasOffsetY - 0.5f) > 0.005f ||
                            abs(clip.canvasRotation) > 0.05f ||
                            clip.opacity < 0.995f ||
                            clip.keyframes.isNotEmpty() ||
                            clip.mask.isActive() ||
                            clip.backgroundRemoval.isActive() ||
                            clip.animation.isActive() ||
                            hasGeometricTransition
                        if (effectiveBg.type != CanvasBackgroundType.NONE || hasCanvasTransform) {
                            clipVideoEffects.add(
                                CanvasBackgroundGlEffect(
                                    context = context,
                                    targetWidth = targetWidth,
                                    targetHeight = targetHeight,
                                    background = effectiveBg,
                                    canvasScale = clip.canvasScale,
                                    canvasOffsetX = clip.canvasOffsetX,
                                    canvasOffsetY = clip.canvasOffsetY,
                                    canvasRotation = clip.canvasRotation,
                                    opacity = clip.opacity,
                                    keyframes = clip.keyframes,
                                    animation = clip.animation,
                                    clipDurationUs = clip.durationUs,
                                    transitionIn = clip.transitionIn,
                                    transitionDurationUs = clip.transitionDurationUs
                                )
                            )
                        }

                        val clipAudioProcessors = mutableListOf<AudioProcessor>()
                        if (!clip.isImage && effectiveVol > 0f &&
                            (abs(effectiveVol - 1.0f) > 0.02f || clip.audioEnhancement.hasActiveProcessing())
                        ) {
                            clipAudioProcessors.add(CapCutAudioDspProcessor(effectiveVol, clip.audioEnhancement))
                        }

                        itemBuilder.setEffects(Effects(clipAudioProcessors, clipVideoEffects))

                        if (!clip.isImage && clip.playbackSpeed > 0f && abs(clip.playbackSpeed - 1.0f) > 0.01f) {
                            val speed = clip.playbackSpeed.coerceIn(0.25f, 4.0f)
                            itemBuilder.setSpeed(constantSpeedProvider(speed))
                        }

                        sequenceBuilder.addItem(itemBuilder.build())
                        currentCursorUs = clip.endPositionUs
                    }

                    sequences.add(sequenceBuilder.build())
                }

                TrackType.AUDIO -> {
                    val audioClips = track.clips.filterIsInstance<AudioClip>().sortedBy { it.startPositionUs }
                    if (audioClips.isEmpty()) continue

                    val sequenceBuilder = EditedMediaItemSequence.Builder(
                        setOf(C.TRACK_TYPE_AUDIO)
                    )

                    var currentCursorUs = 0L

                    for (clip in audioClips) {
                        if (clip.startPositionUs > currentCursorUs) {
                            sequenceBuilder.addGap(clip.startPositionUs - currentCursorUs)
                        }

                        val clippingConfig = MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionUs(clip.sourceStartUs.coerceAtLeast(0L))
                            .setEndPositionUs(clip.sourceEndUs.coerceAtLeast(clip.sourceStartUs + 1_000L))
                            .build()

                        val mediaItem = MediaItem.Builder()
                            .setUri(parseUri(clip.sourceUri))
                            .setClippingConfiguration(clippingConfig)
                            .build()

                        val itemBuilder = EditedMediaItem.Builder(mediaItem)
                            .setRemoveVideo(true)

                        val effectiveVol = if (track.isMuted || clip.isMuted) 0f else (clip.volume * track.volume).coerceIn(0f, 10.0f)
                        val hasAudioFades = clip.fadeInUs > 0L || clip.fadeOutUs > 0L
                        if (effectiveVol == 0f) {
                            itemBuilder.setRemoveAudio(true)
                        } else if (abs(effectiveVol - 1.0f) > 0.02f || clip.audioEnhancement.hasActiveProcessing() || hasAudioFades) {
                            val clipSpanUs = (clip.sourceEndUs - clip.sourceStartUs).coerceAtLeast(0L)
                            val spd = if (clip.playbackSpeed > 0f) clip.playbackSpeed.coerceIn(0.25f, 4.0f) else 1f
                            itemBuilder.setEffects(
                                Effects(
                                    listOf(
                                        CapCutAudioDspProcessor(
                                            initialVolumeGain = effectiveVol,
                                            initialEnhancement = clip.audioEnhancement,
                                            fadeInUs = (clip.fadeInUs * spd).toLong(),
                                            fadeOutUs = (clip.fadeOutUs * spd).toLong(),
                                            clipDurationUs = clipSpanUs
                                        )
                                    ),
                                    emptyList()
                                )
                            )
                        }

                        if (clip.playbackSpeed > 0f && abs(clip.playbackSpeed - 1.0f) > 0.01f) {
                            itemBuilder.setSpeed(constantSpeedProvider(clip.playbackSpeed.coerceIn(0.25f, 4.0f)))
                        }

                        sequenceBuilder.addItem(itemBuilder.build())
                        currentCursorUs = clip.endPositionUs
                    }

                    sequences.add(sequenceBuilder.build())
                }

                TrackType.OVERLAY -> {
                    // Add audio from non-muted video overlay clips if any
                    val audioOverlays = track.clips.filterIsInstance<OverlayClip>()
                        .filter { !it.isImage && !it.isMuted && !track.isMuted && it.volume > 0f }
                        .sortedBy { it.startPositionUs }

                    if (audioOverlays.isNotEmpty()) {
                        val sequenceBuilder = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
                        var currentCursorUs = 0L
                        for (clip in audioOverlays) {
                            if (clip.startPositionUs > currentCursorUs) {
                                sequenceBuilder.addGap(clip.startPositionUs - currentCursorUs)
                            }
                            val clippingConfig = MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionUs(clip.sourceStartUs.coerceAtLeast(0L))
                                .setEndPositionUs(clip.sourceEndUs.coerceAtLeast(clip.sourceStartUs + 1_000L))
                                .build()
                            val mediaItem = MediaItem.Builder()
                                .setUri(parseUri(clip.sourceUri))
                                .setClippingConfiguration(clippingConfig)
                                .build()
                            val itemBuilder = EditedMediaItem.Builder(mediaItem).setRemoveVideo(true)
                            val vol = (clip.volume * track.volume).coerceIn(0f, 10.0f)
                            if (abs(vol - 1.0f) > 0.02f || clip.audioEnhancement.hasActiveProcessing()) {
                                itemBuilder.setEffects(
                                    Effects(
                                        listOf(CapCutAudioDspProcessor(vol, clip.audioEnhancement)),
                                        emptyList()
                                    )
                                )
                            }
                            sequenceBuilder.addItem(itemBuilder.build())
                            currentCursorUs = clip.endPositionUs
                        }
                        sequences.add(sequenceBuilder.build())
                    }
                }

                TrackType.TEXT, TrackType.EFFECT, TrackType.SUBTITLE -> {
                    // Rendered onto video via OverlayEffect
                }
            }
        }

        if (sequences.isEmpty()) {
            return null
        }

        return Composition.Builder(sequences)
            .setEffects(compositionEffects)
            .build()
    }

    private fun constantSpeedProvider(speed: Float): SpeedProvider {
        return object : SpeedProvider {
            override fun getSpeed(timeUs: Long): Float = speed
            override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
        }
    }

    private fun buildFilterGlEffect(filterId: String?): Effect? {
        return when (filterId) {
            "bw" -> RgbFilter.createGrayscaleFilter()
            "sepia" -> RgbMatrix { _, _ ->
                // Column-major 4x4 matrix
                floatArrayOf(
                    0.393f, 0.349f, 0.272f, 0f,
                    0.769f, 0.686f, 0.534f, 0f,
                    0.189f, 0.168f, 0.131f, 0f,
                    0f, 0f, 0f, 1f
                )
            }
            "vivid" -> RgbMatrix { _, _ ->
                floatArrayOf(
                    1.25f, -0.10f, -0.10f, 0f,
                    -0.10f, 1.25f, -0.10f, 0f,
                    -0.10f, -0.10f, 1.25f, 0f,
                    0.02f, 0.02f, 0.02f, 1f
                )
            }
            "warm" -> RgbMatrix { _, _ ->
                floatArrayOf(
                    1.14f, 0f, 0f, 0f,
                    0f, 1.04f, 0f, 0f,
                    0f, 0f, 0.86f, 0f,
                    0.03f, 0.01f, -0.02f, 1f
                )
            }
            "cool" -> RgbMatrix { _, _ ->
                floatArrayOf(
                    0.88f, 0f, 0f, 0f,
                    0f, 1.02f, 0f, 0f,
                    0f, 0f, 1.18f, 0f,
                    -0.02f, 0.01f, 0.04f, 1f
                )
            }
            "vintage" -> RgbMatrix { _, _ ->
                floatArrayOf(
                    0.90f, 0.05f, 0.02f, 0f,
                    0.12f, 0.88f, 0.06f, 0f,
                    0.05f, 0.08f, 0.74f, 0f,
                    0.05f, 0.03f, 0.05f, 1f
                )
            }
            "cinema" -> RgbMatrix { _, _ ->
                floatArrayOf(
                    1.18f, -0.05f, -0.02f, 0f,
                    -0.05f, 1.16f, -0.02f, 0f,
                    -0.05f, -0.05f, 1.22f, 0f,
                    -0.04f, -0.03f, -0.02f, 1f
                )
            }
            else -> CloudAssetRuntimeRegistry.getFilter(filterId)?.toGlColumnMajor4x4()?.let { matrix ->
                RgbMatrix { _, _ -> matrix }
            }
        }
    }

    private fun parseUri(uriString: String): Uri {
        val uri = Uri.parse(uriString)
        return if (uri.scheme == null) Uri.fromFile(File(uriString)) else uri
    }

    private fun parseTargetResolution(
        resolutionStr: String,
        projectWidth: Int,
        projectHeight: Int,
        aspectRatio: Float
    ): Pair<Int, Int> {
        if (resolutionStr.contains("x", ignoreCase = true)) {
            val parts = resolutionStr.split("x", "X")
            if (parts.size == 2) {
                val w = parts[0].trim().toIntOrNull()
                val h = parts[1].trim().toIntOrNull()
                if (w != null && h != null && w > 0 && h > 0) {
                    val finalW = if (w % 2 != 0) w + 1 else w
                    val finalH = if (h % 2 != 0) h + 1 else h
                    return Pair(finalW, finalH)
                }
            }
        }

        val targetShortEdge = when {
            resolutionStr.contains("4K", ignoreCase = true) || resolutionStr.contains("2160", ignoreCase = true) -> 2160
            resolutionStr.contains("2K", ignoreCase = true) || resolutionStr.contains("1440", ignoreCase = true) -> 1440
            resolutionStr.contains("1080", ignoreCase = true) -> 1080
            resolutionStr.contains("720", ignoreCase = true) -> 720
            resolutionStr.contains("540", ignoreCase = true) -> 540
            resolutionStr.contains("480", ignoreCase = true) -> 480
            else -> if (projectHeight > 0) minOf(projectWidth, projectHeight) else 1080
        }

        val ratio = if (aspectRatio > 0f) {
            aspectRatio
        } else if (projectWidth > 0 && projectHeight > 0) {
            projectWidth.toFloat() / projectHeight
        } else {
            16f / 9f
        }

        val (rawW, rawH) = if (ratio >= 1f) {
            // Landscape or Square: short edge is height
            (targetShortEdge * ratio).toInt() to targetShortEdge
        } else {
            // Portrait (9:16): short edge is width
            targetShortEdge to (targetShortEdge / ratio).toInt()
        }

        val finalW = if (rawW % 2 != 0) rawW + 1 else rawW
        val finalH = if (rawH % 2 != 0) rawH + 1 else rawH
        return Pair(finalW.coerceAtLeast(2), finalH.coerceAtLeast(2))
    }

    private fun parseVideoMimeType(codec: String): String {
        return when {
            codec.contains("H.265", ignoreCase = true) || codec.contains("HEVC", ignoreCase = true) -> MimeTypes.VIDEO_H265
            codec.contains("AV1", ignoreCase = true) -> MimeTypes.VIDEO_AV1
            else -> MimeTypes.VIDEO_H264
        }
    }

    private fun parseBitrateBps(bitrateMbps: Int): Int {
        return if (bitrateMbps in 1..200) {
            bitrateMbps * 1_000_000
        } else if (bitrateMbps > 200) {
            bitrateMbps
        } else {
            10_000_000
        }
    }

    private fun saveToMediaStore(
        context: Context,
        sourceFile: File,
        projectName: String,
        settings: ExportSettings
    ): String {
        val cleanProjectName = projectName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "FPEdit_Export" }
        val extension = when {
            settings.format.equals("MOV", ignoreCase = true) -> "mov"
            settings.format.equals("MKV", ignoreCase = true) -> "mkv"
            else -> "mp4"
        }
        val displayName = "${cleanProjectName}_${System.currentTimeMillis()}.$extension"

        val mimeType = when (extension) {
            "mov" -> "video/quicktime"
            "mkv" -> "video/x-matroska"
            else -> "video/mp4"
        }

        val contentValues = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, mimeType)
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/FPEdit")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: throw IOException("Não foi possível criar o arquivo no MediaStore.")

        try {
            resolver.openOutputStream(uri)?.use { outputStream ->
                sourceFile.inputStream().use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
            } ?: throw IOException("Não foi possível abrir o OutputStream do MediaStore.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            }

            return uri.toString()
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }
}

@OptIn(UnstableApi::class)
private class TimelineCanvasBitmapOverlay(
    private val context: Context,
    private val hardwareAccelerationManager: HardwareAccelerationManager,
    private val width: Int,
    private val height: Int,
    targetFrameRate: Int,
    private val texts: List<TextOverlay>,
    private val subtitles: List<SubtitleClip>,
    private val overlays: List<OverlayClip>,
    private val transitions: List<VideoClip>
) : BitmapOverlay() {

    private val frameBucketUs: Long =
        (1_000_000L / targetFrameRate.coerceIn(24, 144)).coerceIn(6_944L, 41_667L)

    private val emptyBitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    private val renderBitmap = Bitmap.createBitmap(width.coerceAtLeast(2), height.coerceAtLeast(2), Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(renderBitmap)
    private val resourceLock = Any()
    @Volatile
    private var isDisposed: Boolean = false
    private var glHintSession: android.os.PerformanceHintManager.Session? = null
    private var glHintInitialized: Boolean = false

    private val imageCache = mutableMapOf<String, Bitmap>()
    private val videoRetrievers = mutableMapOf<String, MediaMetadataRetriever>()
    private val matteRetrievers = mutableMapOf<String, MediaMetadataRetriever>()
    private val lastVideoFramePts = mutableMapOf<String, Long>()
    private val lastVideoFrames = mutableMapOf<String, Bitmap>()
    private val lastMatteFramePts = mutableMapOf<String, Long>()
    private val lastMatteFrames = mutableMapOf<String, Bitmap>()
    private var lastFrameSignature: String? = null
    private var hasRenderedFrame: Boolean = false

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    override fun getBitmap(presentationTimeUs: Long): Bitmap = synchronized(resourceLock) {
        if (isDisposed) {
            return emptyBitmap
        }
        if (!glHintInitialized) {
            glHintInitialized = true
            glHintSession = hardwareAccelerationManager.startHintSessionForCurrentThread(targetDurationMs = 16L)
        }
        val activeTexts = texts.filter {
            presentationTimeUs >= it.startPositionUs && presentationTimeUs < it.endPositionUs
        }
        val activeSubs = subtitles.filter {
            presentationTimeUs >= it.startPositionUs && presentationTimeUs < it.endPositionUs
        }
        val activeOverlays = overlays.filter {
            presentationTimeUs >= it.startPositionUs && presentationTimeUs < it.endPositionUs
        }
        val activeTransition = transitions.firstOrNull {
            presentationTimeUs >= it.startPositionUs &&
                presentationTimeUs < (it.startPositionUs + it.transitionDurationUs)
        }

        if (activeTexts.isEmpty() && activeSubs.isEmpty() && activeOverlays.isEmpty() && activeTransition == null) {
            return emptyBitmap
        }

        val frameSig = buildFrameSignature(
            presentationTimeUs = presentationTimeUs,
            activeTexts = activeTexts,
            activeSubs = activeSubs,
            activeOverlays = activeOverlays,
            activeTransition = activeTransition
        )
        if (hasRenderedFrame && frameSig == lastFrameSignature) {
            // Reutiliza o Bitmap sem alterar seu generationId para evitar redraw na CPU e upload glTexImage2D na GPU
            return renderBitmap
        }
        lastFrameSignature = frameSig
        hasRenderedFrame = true

        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        // 1. Transition overlay (built-in & cloud CapCut transitions)
        if (activeTransition != null) {
            val dur = activeTransition.transitionDurationUs.coerceAtLeast(100_000L)
            val progress = ((presentationTimeUs - activeTransition.startPositionUs).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            val evaluated = TransitionEvaluator.evaluate(activeTransition.transitionIn, progress)
            if (evaluated.overlayAlpha > 0.005f && !evaluated.overlayColorHex.isNullOrBlank()) {
                val baseColor = parseAndroidColor(evaluated.overlayColorHex, Color.BLACK)
                val alphaInt = (evaluated.overlayAlpha.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
                paint.color = Color.argb(alphaInt, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                paint.alpha = alphaInt
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            }
        }

        // 2. Picture-in-Picture Overlays (com interpolação de Keyframes, Máscara e Remoção de Fundo)
        for (overlay in activeOverlays) {
            val rawBmp = loadOverlayBitmap(overlay, presentationTimeUs) ?: continue
            val bmp = if (overlay.backgroundRemoval.mode == BackgroundRemovalMode.CHROMA_KEY) {
                applyChromaKeyToBitmap(rawBmp, overlay.backgroundRemoval)
            } else {
                rawBmp
            }
            val kf = KeyframeInterpolator.evaluateOverlayClip(overlay, presentationTimeUs)
            val localOverlayUs = (presentationTimeUs - overlay.startPositionUs).coerceAtLeast(0L)
            val animDelta = ClipAnimationEvaluator.evaluate(overlay.animation, localOverlayUs, overlay.durationUs)
            val boxW = (width * kf.scale * animDelta.scaleMultiplier).coerceIn(32f, width * 2.2f)
            val aspect = if (bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else 16f / 9f
            val boxH = boxW / aspect
            val cx = (kf.positionX + animDelta.offsetXFraction) * width
            val cy = (kf.positionY + animDelta.offsetYFraction) * height
            val destRect = RectF(cx - boxW / 2f, cy - boxH / 2f, cx + boxW / 2f, cy + boxH / 2f)
            val alphaInt = (kf.opacity.coerceIn(0f, 1f) * animDelta.alphaMultiplier * 255).toInt().coerceIn(0, 255)
            if (alphaInt <= 0) {
                if (bmp !== rawBmp) bmp.recycle()
                continue
            }

            val videoMatteBmp = if (!overlay.isImage &&
                overlay.backgroundRemoval.mode == BackgroundRemovalMode.AUTO_CUTOUT &&
                !overlay.backgroundRemoval.matteUri.isNullOrBlank()
            ) {
                loadOverlayMatteBitmap(overlay, presentationTimeUs)
            } else null

            val needsLayer = overlay.mask.isActive() || videoMatteBmp != null
            paint.alpha = alphaInt
            canvas.save()
            val totalRotation = kf.rotation + animDelta.rotationDeltaDegrees
            if (abs(totalRotation) > 0.05f) {
                canvas.rotate(totalRotation, cx, cy)
            }
            if (overlay.isMirrored) {
                canvas.scale(-1f, 1f, cx, cy)
            }
            if (needsLayer) {
                val layerId = canvas.saveLayer(destRect, null)
                canvas.drawBitmap(bmp, null, destRect, paint)
                if (videoMatteBmp != null) {
                    val mattePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        colorFilter = ColorMatrixColorFilter(
                            floatArrayOf(
                                0f, 0f, 0f, 0f, 0f,
                                0f, 0f, 0f, 0f, 0f,
                                0f, 0f, 0f, 0f, 0f,
                                0.299f, 0.587f, 0.114f, 0f, 0f
                            )
                        )
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                    }
                    canvas.drawBitmap(videoMatteBmp, null, destRect, mattePaint)
                }
                if (overlay.mask.isActive()) {
                    canvas.save()
                    canvas.translate(destRect.left, destRect.top)
                    val maskPath = MaskPathBuilder.buildAndroidMaskPath(overlay.mask, boxW, boxH)
                    val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        if (overlay.mask.feather > 0.005f) {
                            val blurR = (overlay.mask.feather * minOf(boxW, boxH) * 0.16f).coerceIn(1f, 64f)
                            maskFilter = BlurMaskFilter(blurR, BlurMaskFilter.Blur.NORMAL)
                        }
                        xfermode = PorterDuffXfermode(
                            if (overlay.mask.inverted) PorterDuff.Mode.DST_OUT else PorterDuff.Mode.DST_IN
                        )
                    }
                    canvas.drawPath(maskPath, maskPaint)
                    canvas.restore()
                }
                canvas.restoreToCount(layerId)
            } else {
                canvas.drawBitmap(bmp, null, destRect, paint)
            }
            canvas.restore()
            if (bmp !== rawBmp) bmp.recycle()
        }
        paint.alpha = 255

        // 3. Text Overlays (com interpolação de Keyframes)
        val scaleFactor = minOf(width, height) / 360f
        for (textItem in activeTexts) {
            val kf = KeyframeInterpolator.evaluateTextOverlay(textItem, presentationTimeUs)
            val animElapsed = (presentationTimeUs - textItem.startPositionUs).coerceAtLeast(0L)
            val animProgress = (animElapsed / 350_000f).coerceIn(0f, 1f)
            val alphaMult = (if (textItem.animation == "fade") animProgress else 1f) * kf.opacity.coerceIn(0f, 1f)
            if (alphaMult <= 0.005f) continue
            val sizeMult = (if (textItem.animation == "zoom") (0.5f + 0.5f * animProgress) else 1f) * kf.scale.coerceAtLeast(0.1f)
            val slideOffsetY = if (textItem.animation == "slide") (1f - animProgress) * 40f * scaleFactor else 0f

            val customFontPath = CloudAssetRuntimeRegistry.getFontFilePath(textItem.fontFamily)
            val customTypeface = customFontPath?.let { path ->
                runCatching {
                    val f = File(path)
                    if (f.exists()) Typeface.createFromFile(f) else null
                }.getOrNull()
            }
            textPaint.color = parseAndroidColor(textItem.color, Color.WHITE)
            textPaint.alpha = (textPaint.alpha * alphaMult).toInt().coerceIn(0, 255)
            textPaint.textSize = textItem.fontSize * scaleFactor * sizeMult
            textPaint.style = Paint.Style.FILL
            textPaint.clearShadowLayer()
            textItem.shadowColor?.let { shadowHex ->
                val sc = parseAndroidColor(shadowHex, Color.BLACK)
                textPaint.setShadowLayer(8f * scaleFactor, 0f, 0f, sc)
            }
            textPaint.typeface = customTypeface ?: when (textItem.fontFamily) {
                "serif" -> Typeface.SERIF
                "mono" -> Typeface.MONOSPACE
                "bold" -> Typeface.DEFAULT_BOLD
                else -> Typeface.SANS_SERIF
            }

            val maxTextWidth = (width * 0.85f).toInt().coerceAtLeast(100)
            val staticLayout = StaticLayout.Builder
                .obtain(textItem.content, 0, textItem.content.length, textPaint, maxTextWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()

            val drawWidth = (0 until staticLayout.lineCount).maxOfOrNull { staticLayout.getLineWidth(it) } ?: 0f
            val drawHeight = staticLayout.height.toFloat()
            val cx = kf.positionX * width
            val cy = kf.positionY * height + slideOffsetY

            val left = cx - maxTextWidth / 2f
            val top = cy - drawHeight / 2f

            canvas.save()
            if (abs(kf.rotation) > 0.05f) {
                canvas.rotate(kf.rotation, cx, cy)
            }

            textItem.backgroundColor?.let { bgHex ->
                val parsedBg = parseAndroidColor(bgHex, Color.argb(153, 0, 0, 0))
                bgPaint.color = parsedBg
                bgPaint.alpha = (Color.alpha(parsedBg) * alphaMult).toInt().coerceIn(0, 255)
                val padX = 14f * scaleFactor
                val padY = 8f * scaleFactor
                val rect = RectF(
                    cx - drawWidth / 2f - padX,
                    top - padY,
                    cx + drawWidth / 2f + padX,
                    top + drawHeight + padY
                )
                canvas.drawRoundRect(rect, 10f * scaleFactor, 10f * scaleFactor, bgPaint)
            }

            canvas.translate(left, top)
            textItem.strokeColor?.let { strokeHex ->
                val strokePaint = TextPaint(textPaint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (3.2f * scaleFactor).coerceAtLeast(2f)
                    strokeJoin = Paint.Join.ROUND
                    color = parseAndroidColor(strokeHex, Color.BLACK)
                    alpha = (Color.alpha(color) * alphaMult).toInt().coerceIn(0, 255)
                    clearShadowLayer()
                }
                val strokeLayout = StaticLayout.Builder
                    .obtain(textItem.content, 0, textItem.content.length, strokePaint, maxTextWidth)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .build()
                strokeLayout.draw(canvas)
            }
            staticLayout.draw(canvas)
            textPaint.clearShadowLayer()
            canvas.restore()
        }

        // 4. Subtitles (CapCut templates, word highlight, stroke & animation)
        for (sub in activeSubs) {
            val elapsedUs = (presentationTimeUs - sub.startPositionUs).coerceAtLeast(0L)
            val animProgress = (elapsedUs / 240_000f).coerceIn(0f, 1f)
            val alphaMult = if (sub.animation == "fade") animProgress else 1f
            val scaleMult = if (sub.animation == "bounce") {
                0.72f + 0.28f * kotlin.math.sin(animProgress * Math.PI.toFloat() * 0.65f) /
                    kotlin.math.sin(Math.PI.toFloat() * 0.65f)
            } else 1f

            val baseColor = parseAndroidColor(sub.color, Color.WHITE)
            val highlightColor = parseAndroidColor(sub.highlightColor, Color.YELLOW)
            val bgColor = parseAndroidColor(sub.backgroundColor, Color.argb(180, 0, 0, 0))
            val typeface = when (sub.fontFamily) {
                "serif" -> Typeface.SERIF
                "mono" -> Typeface.MONOSPACE
                "sans" -> Typeface.SANS_SERIF
                else -> Typeface.DEFAULT_BOLD
            }

            textPaint.style = Paint.Style.FILL
            textPaint.color = baseColor
            textPaint.alpha = (Color.alpha(baseColor) * alphaMult).toInt().coerceIn(0, 255)
            textPaint.textSize = sub.fontSize * scaleFactor * scaleMult
            textPaint.typeface = typeface

            val useDynamic = (sub.animation == "karaoke" || sub.animation == "pop") && sub.words.isNotEmpty()
            val styledText: CharSequence = if (!useDynamic) {
                sub.text
            } else {
                val builder = SpannableStringBuilder()
                sub.words.forEachIndexed { idx, w ->
                    if (idx > 0) builder.append(" ")
                    val startIdx = builder.length
                    builder.append(w.text)
                    val endIdx = builder.length
                    val isCurrent = elapsedUs >= w.startOffsetUs && elapsedUs <= w.endOffsetUs
                    if (isCurrent) {
                        builder.setSpan(
                            ForegroundColorSpan(highlightColor),
                            startIdx,
                            endIdx,
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                        builder.setSpan(
                            StyleSpan(Typeface.BOLD),
                            startIdx,
                            endIdx,
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                        if (sub.animation == "pop") {
                            builder.setSpan(
                                RelativeSizeSpan(1.16f),
                                startIdx,
                                endIdx,
                                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                        }
                    }
                }
                builder
            }

            val maxSubWidth = (width * 0.88f).toInt().coerceAtLeast(120)
            val layout = StaticLayout.Builder
                .obtain(styledText, 0, styledText.length, textPaint, maxSubWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()

            val drawWidth = (0 until layout.lineCount).maxOfOrNull { layout.getLineWidth(it) } ?: 0f
            val drawHeight = layout.height.toFloat()
            val cx = width / 2f
            val cy = sub.positionY * height
            val top = cy - drawHeight / 2f

            canvas.save()
            if (abs(sub.rotation) > 0.05f) {
                canvas.rotate(sub.rotation, cx, cy)
            }

            if (Color.alpha(bgColor) > 0) {
                bgPaint.color = bgColor
                bgPaint.alpha = (Color.alpha(bgColor) * alphaMult).toInt().coerceIn(0, 255)
                val padX = 16f * scaleFactor
                val padY = 8f * scaleFactor
                val bgRect = RectF(
                    cx - drawWidth / 2f - padX,
                    top - padY,
                    cx + drawWidth / 2f + padX,
                    top + drawHeight + padY
                )
                canvas.drawRoundRect(bgRect, 10f * scaleFactor, 10f * scaleFactor, bgPaint)
            }

            canvas.translate(cx - maxSubWidth / 2f, top)
            sub.strokeColor?.let { strokeHex ->
                val strokePaint = TextPaint(textPaint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3.2f * scaleFactor
                    strokeJoin = Paint.Join.ROUND
                    color = parseAndroidColor(strokeHex, Color.BLACK)
                    alpha = (255 * alphaMult).toInt().coerceIn(0, 255)
                }
                val strokeLayout = StaticLayout.Builder
                    .obtain(sub.text, 0, sub.text.length, strokePaint, maxSubWidth)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .build()
                strokeLayout.draw(canvas)
            }
            layout.draw(canvas)
            canvas.restore()
        }

        return@synchronized renderBitmap
    }

    private fun buildFrameSignature(
        presentationTimeUs: Long,
        activeTexts: List<TextOverlay>,
        activeSubs: List<SubtitleClip>,
        activeOverlays: List<OverlayClip>,
        activeTransition: VideoClip?
    ): String {
        val sb = StringBuilder(96)
        if (activeTransition != null) {
            val bucket = ((presentationTimeUs - activeTransition.startPositionUs).coerceAtLeast(0L)) / frameBucketUs
            sb.append("tr:").append(activeTransition.id).append(':').append(bucket).append(';')
        }
        for (o in activeOverlays) {
            val videoBucket = if (o.isImage) {
                -1L
            } else {
                val localTimeUs = o.sourceStartUs +
                    (((presentationTimeUs - o.startPositionUs) * o.playbackSpeed).toLong())
                localTimeUs / frameBucketUs
            }
            val kfBucket = if (o.keyframes.isNotEmpty() || o.animation.isActive()) presentationTimeUs / frameBucketUs else -1L
            sb.append("ov:").append(o.id).append(':').append(videoBucket).append(':').append(kfBucket).append(':').append(if (o.isMirrored) 1 else 0).append(';')
        }
        for (t in activeTexts) {
            val elapsed = (presentationTimeUs - t.startPositionUs).coerceAtLeast(0L)
            val animBucket = if (t.animation != "none" && elapsed < 350_000L) elapsed / frameBucketUs else -1L
            val kfBucket = if (t.keyframes.isNotEmpty()) presentationTimeUs / frameBucketUs else -1L
            sb.append("tx:").append(t.id).append(':').append(animBucket).append(':').append(kfBucket)
                .append(':').append(t.strokeColor.orEmpty()).append(':').append(t.shadowColor.orEmpty()).append(';')
        }
        for (s in activeSubs) {
            val elapsed = (presentationTimeUs - s.startPositionUs).coerceAtLeast(0L)
            val animBucket = if ((s.animation == "fade" || s.animation == "bounce") && elapsed < 240_000L) {
                elapsed / frameBucketUs
            } else {
                -1L
            }
            val wordIdx = if ((s.animation == "karaoke" || s.animation == "pop") && s.words.isNotEmpty()) {
                s.words.indexOfFirst { elapsed >= it.startOffsetUs && elapsed <= it.endOffsetUs }
            } else {
                -2
            }
            sb.append("sb:").append(s.id).append(':').append(animBucket).append(':').append(wordIdx).append(':').append(s.rotation.toInt()).append(';')
        }
        return sb.toString()
    }

    private fun loadOverlayBitmap(overlay: OverlayClip, presentationTimeUs: Long): Bitmap? {
        if (overlay.isImage) {
            val imgUri = if (
                overlay.backgroundRemoval.mode == BackgroundRemovalMode.AUTO_CUTOUT &&
                !overlay.backgroundRemoval.matteUri.isNullOrBlank()
            ) {
                overlay.backgroundRemoval.matteUri
            } else {
                overlay.sourceUri
            }
            return imageCache.getOrPut(imgUri) {
                decodeDownsampledOverlayImage(imgUri)
                    ?: Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
            }
        }
        val localTimeUs = overlay.sourceStartUs +
            (((presentationTimeUs - overlay.startPositionUs) * overlay.playbackSpeed).toLong())
        val quantizedUs = (localTimeUs / frameBucketUs) * frameBucketUs
        val cachedPts = lastVideoFramePts[overlay.id]
        val cachedBmp = lastVideoFrames[overlay.id]
        if (cachedPts == quantizedUs && cachedBmp != null && !cachedBmp.isRecycled) {
            return cachedBmp
        }

        val retriever = videoRetrievers.getOrPut(overlay.id) {
            MediaMetadataRetriever().apply {
                val uri = Uri.parse(overlay.sourceUri)
                if (uri.scheme == "content" || uri.scheme == "file") {
                    setDataSource(context, uri)
                } else {
                    setDataSource(overlay.sourceUri)
                }
            }
        }
        return try {
            val next = retriever.getFrameAtTime(quantizedUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (next != null) {
                lastVideoFrames.put(overlay.id, next)?.let { old ->
                    if (old !== next && !old.isRecycled) old.recycle()
                }
                lastVideoFramePts[overlay.id] = quantizedUs
            }
            next
        } catch (_: Exception) {
            null
        }
    }

    private fun loadOverlayMatteBitmap(overlay: OverlayClip, presentationTimeUs: Long): Bitmap? {
        val matteUri = overlay.backgroundRemoval.matteUri ?: return null
        val localTimeUs = (((presentationTimeUs - overlay.startPositionUs) * overlay.playbackSpeed).toLong()).coerceAtLeast(0L)
        val matteBucketUs = (localTimeUs / 66_000L) * 66_000L
        val cachedPts = lastMatteFramePts[overlay.id]
        val cachedBmp = lastMatteFrames[overlay.id]
        if (cachedPts == matteBucketUs && cachedBmp != null && !cachedBmp.isRecycled) {
            return cachedBmp
        }
        val retriever = matteRetrievers.getOrPut(overlay.id) {
            MediaMetadataRetriever().apply {
                val uri = Uri.parse(matteUri)
                if (uri.scheme == "content" || uri.scheme == "file") {
                    setDataSource(context, uri)
                } else {
                    setDataSource(matteUri)
                }
            }
        }
        return try {
            val next = retriever.getFrameAtTime(matteBucketUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (next != null) {
                lastMatteFrames.put(overlay.id, next)?.let { old ->
                    if (old !== next && !old.isRecycled) old.recycle()
                }
                lastMatteFramePts[overlay.id] = matteBucketUs
            }
            next
        } catch (_: Exception) {
            null
        }
    }

    private fun applyChromaKeyToBitmap(src: Bitmap, config: BackgroundRemovalConfig): Bitmap {
        val w = src.width.coerceAtLeast(1)
        val h = src.height.coerceAtLeast(1)
        val keyInt = parseAndroidColor(config.chromaColorHex, Color.GREEN)
        val keyR = Color.red(keyInt) / 255f
        val keyG = Color.green(keyInt) / 255f
        val keyB = Color.blue(keyInt) / 255f
        val keyCb = -0.169f * keyR - 0.331f * keyG + 0.500f * keyB
        val keyCr = 0.500f * keyR - 0.419f * keyG - 0.081f * keyB
        val keyLuma = 0.299f * keyR + 0.587f * keyG + 0.114f * keyB
        val sim = config.chromaSimilarity.coerceIn(0.05f, 0.85f)
        val smooth = config.chromaSmoothness.coerceIn(0.01f, 0.50f)

        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val p = pixels[i]
            val origA = Color.alpha(p) / 255f
            val r = Color.red(p) / 255f
            val g = Color.green(p) / 255f
            val b = Color.blue(p) / 255f
            val cb = -0.169f * r - 0.331f * g + 0.500f * b
            val cr = 0.500f * r - 0.419f * g - 0.081f * b
            val luma = 0.299f * r + 0.587f * g + 0.114f * b
            val dCb = cb - keyCb
            val dCr = cr - keyCr
            val dist = kotlin.math.sqrt(dCb * dCb + dCr * dCr) + 0.25f * abs(luma - keyLuma)
            val t = ((dist - sim) / smooth).coerceIn(0f, 1f)
            var alpha = t * t * (3f - 2f * t)
            if (config.invertCutout) alpha = 1f - alpha
            val outA = (origA * alpha * 255f).toInt().coerceIn(0, 255)
            pixels[i] = (p and 0x00FFFFFF) or (outA shl 24)
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    private fun decodeDownsampledOverlayImage(uriStr: String): Bitmap? {
        val uri = Uri.parse(uriStr)
        val maxEdge = maxOf(width, height).coerceAtLeast(1080)
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxEdge * 2 || (bounds.outHeight / sampleSize) > maxEdge * 2) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseAndroidColor(hex: String, fallback: Int): Int {
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            fallback
        }
    }

    override fun release() {
        super.release()
        runCatching { glHintSession?.close() }
        glHintSession = null
    }

    fun disposeResources() = synchronized(resourceLock) {
        isDisposed = true
        videoRetrievers.values.forEach {
            try { it.release() } catch (_: Exception) {}
        }
        videoRetrievers.clear()
        matteRetrievers.values.forEach {
            try { it.release() } catch (_: Exception) {}
        }
        matteRetrievers.clear()
        lastVideoFrames.values.forEach {
            if (!it.isRecycled) it.recycle()
        }
        lastVideoFrames.clear()
        lastVideoFramePts.clear()
        lastMatteFrames.values.forEach {
            if (!it.isRecycled) it.recycle()
        }
        lastMatteFrames.clear()
        lastMatteFramePts.clear()
        imageCache.values.forEach {
            if (!it.isRecycled) it.recycle()
        }
        imageCache.clear()
        lastFrameSignature = null
        hasRenderedFrame = false
    }
}

@OptIn(UnstableApi::class)
private class CanvasBackgroundGlEffect(
    private val context: Context,
    private val targetWidth: Int,
    private val targetHeight: Int,
    private val background: CanvasBackground,
    private val canvasScale: Float,
    private val canvasOffsetX: Float,
    private val canvasOffsetY: Float,
    private val canvasRotation: Float = 0.0f,
    private val opacity: Float = 1.0f,
    private val keyframes: List<ClipKeyframe> = emptyList(),
    private val animation: ClipAnimationConfig = ClipAnimationConfig(),
    private val clipDurationUs: Long = 0L,
    private val transitionIn: String? = null,
    private val transitionDurationUs: Long = 500_000L
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return CanvasBackgroundShaderProgram(
            context = this.context,
            useHdr = useHdr,
            targetWidth = targetWidth,
            targetHeight = targetHeight,
            background = background,
            canvasScale = canvasScale,
            canvasOffsetX = canvasOffsetX,
            canvasOffsetY = canvasOffsetY,
            canvasRotation = canvasRotation,
            opacity = opacity,
            keyframes = keyframes,
            animation = animation,
            clipDurationUs = clipDurationUs,
            transitionIn = transitionIn,
            transitionDurationUs = transitionDurationUs
        )
    }
}

@OptIn(UnstableApi::class)
private class CanvasBackgroundShaderProgram(
    context: Context,
    useHdr: Boolean,
    private val targetWidth: Int,
    private val targetHeight: Int,
    private val background: CanvasBackground,
    canvasScale: Float,
    canvasOffsetX: Float,
    canvasOffsetY: Float,
    canvasRotation: Float = 0.0f,
    opacity: Float = 1.0f,
    private val keyframes: List<ClipKeyframe> = emptyList(),
    private val animation: ClipAnimationConfig = ClipAnimationConfig(),
    private val clipDurationUs: Long = 0L,
    private val transitionIn: String? = null,
    private val transitionDurationUs: Long = 500_000L
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram
    private var bgTexId: Int = C.INDEX_UNSET
    private var bgMode: Int = BG_MODE_NONE
    private val bgColorRgba: FloatArray
    private var inputWidth: Int = targetWidth
    private var inputHeight: Int = targetHeight
    private var firstFrameUs: Long = C.TIME_UNSET
    private val fallbackTransform = KeyframeTransform(
        scale = canvasScale,
        positionX = canvasOffsetX,
        positionY = canvasOffsetY,
        rotation = canvasRotation,
        opacity = opacity
    )

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }

        bgColorRgba = parseGlColor(background.colorHex)

        when (background.type) {
            CanvasBackgroundType.NONE -> {
                bgMode = BG_MODE_NONE
            }
            CanvasBackgroundType.COLOR -> {
                bgMode = BG_MODE_COLOR
            }
            CanvasBackgroundType.BLUR -> {
                bgMode = if (background.blurLevel > 0) BG_MODE_BLUR else BG_MODE_NONE
            }
            CanvasBackgroundType.IMAGE -> {
                val bitmap = loadBackgroundBitmap(context, background, targetWidth, targetHeight)
                if (bitmap != null) {
                    try {
                        bgTexId = GlUtil.generateTexture()
                        GlUtil.setTexture(bgTexId, bitmap)
                        bgMode = BG_MODE_IMAGE
                    } catch (_: GlUtil.GlException) {
                        bgTexId = C.INDEX_UNSET
                        bgMode = BG_MODE_NONE
                    } finally {
                        bitmap.recycle()
                    }
                } else {
                    bgMode = BG_MODE_NONE
                }
            }
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        this.inputWidth = inputWidth.coerceAtLeast(1)
        this.inputHeight = inputHeight.coerceAtLeast(1)
        return Size(targetWidth.coerceAtLeast(2), targetHeight.coerceAtLeast(2))
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        if (firstFrameUs == C.TIME_UNSET) {
            firstFrameUs = presentationTimeUs
        }
        val localTimeUs = (presentationTimeUs - firstFrameUs).coerceAtLeast(0L)
        val kf = if (keyframes.isNotEmpty()) {
            KeyframeInterpolator.evaluate(keyframes, localTimeUs, fallbackTransform)
        } else {
            fallbackTransform
        }
        val animDelta = ClipAnimationEvaluator.evaluate(animation, localTimeUs, clipDurationUs)
        val transEval = if (!transitionIn.isNullOrBlank() && transitionIn != "none") {
            val dur = transitionDurationUs.coerceAtLeast(100_000L)
            val progress = (localTimeUs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            TransitionEvaluator.evaluate(transitionIn, progress)
        } else {
            null
        }

        val outW = targetWidth.coerceAtLeast(2).toFloat()
        val outH = targetHeight.coerceAtLeast(2).toFloat()
        val outAspect = outW / outH
        val inAspect = inputWidth.toFloat() / inputHeight.toFloat()

        val fitW = if (inAspect > outAspect) 1.0f else (inAspect / outAspect)
        val fitH = if (inAspect > outAspect) (outAspect / inAspect) else 1.0f
        val transScale = transEval?.scaleMultiplier ?: 1f
        val fgW = (fitW * kf.scale * animDelta.scaleMultiplier * transScale).coerceAtLeast(0.01f)
        val fgH = (fitH * kf.scale * animDelta.scaleMultiplier * transScale).coerceAtLeast(0.01f)

        val fgCenterX = (kf.positionX + animDelta.offsetXFraction + (transEval?.offsetXFraction ?: 0f)).coerceIn(-1.5f, 2.5f)
        val fgCenterY = 1.0f - (kf.positionY + animDelta.offsetYFraction + (transEval?.offsetYFraction ?: 0f)).coerceIn(-1.5f, 2.5f)
        val fgRotationRad = Math.toRadians((kf.rotation + animDelta.rotationDeltaDegrees + (transEval?.rotationDegrees ?: 0f)).toDouble()).toFloat()
        val fgOpacity = (kf.opacity * animDelta.alphaMultiplier * (transEval?.clipAlphaMultiplier ?: 1f)).coerceIn(0f, 1f)

        val blurCropX = if (inAspect > outAspect) (outAspect / inAspect) else 1.0f
        val blurCropY = if (inAspect > outAspect) 1.0f else (inAspect / outAspect)
        val blurStep = CanvasBackgroundCatalog.findBlur(background.blurLevel).shaderStep * 0.9f

        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uVideoTex", inputTexId, 0)
            glProgram.setSamplerTexIdUniform(
                "uBgTex",
                if (bgTexId != C.INDEX_UNSET) bgTexId else inputTexId,
                1
            )
            glProgram.setIntUniform("uBgMode", bgMode)
            glProgram.setFloatsUniform("uBgColor", bgColorRgba)
            glProgram.setFloatsUniform("uFgSize", floatArrayOf(fgW, fgH))
            glProgram.setFloatsUniform("uFgCenter", floatArrayOf(fgCenterX, fgCenterY))
            glProgram.setFloatUniform("uFgRotationRad", fgRotationRad)
            glProgram.setFloatUniform("uOutAspect", outAspect)
            glProgram.setFloatUniform("uFgOpacity", fgOpacity)
            glProgram.setFloatsUniform("uBlurCropScale", floatArrayOf(blurCropX, blurCropY))
            glProgram.setFloatUniform("uBlurStep", blurStep)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
            if (bgTexId != C.INDEX_UNSET) {
                GlUtil.deleteTexture(bgTexId)
                bgTexId = C.INDEX_UNSET
            }
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    companion object {
        private const val BG_MODE_NONE = 0
        private const val BG_MODE_COLOR = 1
        private const val BG_MODE_IMAGE = 2
        private const val BG_MODE_BLUR = 3

        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uVideoTex;
            uniform sampler2D uBgTex;
            uniform int uBgMode;
            uniform vec4 uBgColor;
            uniform vec2 uFgSize;
            uniform vec2 uFgCenter;
            uniform float uFgRotationRad;
            uniform float uOutAspect;
            uniform float uFgOpacity;
            uniform vec2 uBlurCropScale;
            uniform float uBlurStep;
            varying vec2 vTexSamplingCoord;

            vec4 sampleVideoBlur(vec2 uv) {
                // Gaussiano 5x5 separável [1,4,6,4,1]/16 reduzido via filtragem bilinear de hardware
                // para apenas 9 leituras de textura (offset 1.2 * uBlurStep) em vez de 25.
                vec2 baseUv = (uv - vec2(0.5)) * uBlurCropScale + vec2(0.5);
                vec2 o = vec2(1.2 * uBlurStep);
                vec2 minUv = vec2(0.002);
                vec2 maxUv = vec2(0.998);
                vec4 sum = texture2D(uVideoTex, clamp(baseUv, minUv, maxUv)) * 0.140625;
                sum += texture2D(uVideoTex, clamp(baseUv + vec2( o.x, 0.0), minUv, maxUv)) * 0.1171875;
                sum += texture2D(uVideoTex, clamp(baseUv + vec2(-o.x, 0.0), minUv, maxUv)) * 0.1171875;
                sum += texture2D(uVideoTex, clamp(baseUv + vec2(0.0,  o.y), minUv, maxUv)) * 0.1171875;
                sum += texture2D(uVideoTex, clamp(baseUv + vec2(0.0, -o.y), minUv, maxUv)) * 0.1171875;
                sum += texture2D(uVideoTex, clamp(baseUv + vec2( o.x,  o.y), minUv, maxUv)) * 0.09765625;
                sum += texture2D(uVideoTex, clamp(baseUv + vec2(-o.x,  o.y), minUv, maxUv)) * 0.09765625;
                sum += texture2D(uVideoTex, clamp(baseUv + vec2( o.x, -o.y), minUv, maxUv)) * 0.09765625;
                sum += texture2D(uVideoTex, clamp(baseUv + vec2(-o.x, -o.y), minUv, maxUv)) * 0.09765625;
                return sum;
            }

            vec4 sampleBackground(vec2 uv) {
                if (uBgMode == 1) {
                    return vec4(uBgColor.rgb, 1.0);
                } else if (uBgMode == 2) {
                    return texture2D(uBgTex, vec2(uv.x, 1.0 - uv.y));
                } else if (uBgMode == 3) {
                    return sampleVideoBlur(uv);
                } else {
                    return vec4(0.0, 0.0, 0.0, 1.0);
                }
            }

            void main() {
                vec2 d = vTexSamplingCoord - uFgCenter;
                vec2 p = vec2(d.x * uOutAspect, d.y);
                float c = cos(uFgRotationRad);
                float s = sin(uFgRotationRad);
                vec2 rp = vec2(p.x * c - p.y * s, p.x * s + p.y * c);
                vec2 rd = vec2(rp.x / uOutAspect, rp.y);
                vec2 fgUv = rd / uFgSize + vec2(0.5);

                if (fgUv.x >= 0.0 && fgUv.x <= 1.0 && fgUv.y >= 0.0 && fgUv.y <= 1.0) {
                    vec4 fg = texture2D(uVideoTex, fgUv);
                    float effAlpha = clamp(uFgOpacity * fg.a, 0.0, 1.0);
                    if (effAlpha >= 0.995) {
                        gl_FragColor = vec4(fg.rgb, 1.0);
                    } else {
                        vec4 bg = sampleBackground(vTexSamplingCoord);
                        gl_FragColor = mix(bg, vec4(fg.rgb, 1.0), effAlpha);
                    }
                    return;
                }
                gl_FragColor = sampleBackground(vTexSamplingCoord);
            }
        """

        private fun parseGlColor(hex: String): FloatArray {
            val c = try {
                Color.parseColor(hex)
            } catch (_: Exception) {
                Color.BLACK
            }
            return floatArrayOf(
                Color.red(c) / 255f,
                Color.green(c) / 255f,
                Color.blue(c) / 255f,
                Color.alpha(c) / 255f
            )
        }

        private fun loadBackgroundBitmap(
            context: Context,
            bg: CanvasBackground,
            targetWidth: Int,
            targetHeight: Int
        ): Bitmap? {
            val maxEdge = 1280f
            val scaleDown = minOf(1f, maxEdge / maxOf(targetWidth, targetHeight).coerceAtLeast(1))
            val texW = (targetWidth * scaleDown).toInt().coerceAtLeast(16)
            val texH = (targetHeight * scaleDown).toInt().coerceAtLeast(16)

            val uriStr = bg.imageUri
            if (!uriStr.isNullOrBlank()) {
                val uri = Uri.parse(uriStr)
                val decoded = try {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, bounds)
                    }
                    var sample = 1
                    while ((bounds.outWidth / sample) > texW * 2 && (bounds.outHeight / sample) > texH * 2) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                } catch (_: Exception) {
                    null
                } ?: return null

                return centerCropBitmap(decoded, texW, texH)
            }

            val preset = CanvasBackgroundCatalog.findPreset(bg.presetId) ?: return null
            return createPresetBackgroundBitmap(preset, texW, texH)
        }

        private fun centerCropBitmap(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
            if (source.width <= 0 || source.height <= 0) return source
            val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val srcRatio = source.width.toFloat() / source.height.toFloat()
            val dstRatio = targetW.toFloat() / targetH.toFloat()
            val srcRect = if (srcRatio > dstRatio) {
                val cropW = (source.height * dstRatio).toInt().coerceIn(1, source.width)
                val left = (source.width - cropW) / 2
                Rect(left, 0, left + cropW, source.height)
            } else {
                val cropH = (source.width / dstRatio).toInt().coerceIn(1, source.height)
                val top = (source.height - cropH) / 2
                Rect(0, top, source.width, top + cropH)
            }
            val destRect = RectF(0f, 0f, targetW.toFloat(), targetH.toFloat())
            canvas.drawBitmap(source, srcRect, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
            if (source != output) source.recycle()
            return output
        }
    }
}

@OptIn(UnstableApi::class)
private class ImageAdjustmentsGlEffect(
    private val adjustments: ImageAdjustments,
    private val targetFrameRate: Int = 60
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ImageAdjustmentsShaderProgram(
            useHdr = useHdr,
            adjustments = adjustments,
            targetFrameRate = targetFrameRate
        )
    }
}

@OptIn(UnstableApi::class)
private class ImageAdjustmentsShaderProgram(
    useHdr: Boolean,
    private val adjustments: ImageAdjustments,
    targetFrameRate: Int = 60
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram
    private val frameBucketUsDouble: Double =
        (1_000_000.0 / targetFrameRate.coerceIn(24, 144).toDouble()).coerceIn(6_944.0, 41_667.0)
    private var inputWidth: Int = 1280
    private var inputHeight: Int = 720

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        this.inputWidth = inputWidth.coerceAtLeast(1)
        this.inputHeight = inputHeight.coerceAtLeast(1)
        return Size(this.inputWidth, this.inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val texelX = 1.0f / inputWidth.toFloat()
        val texelY = 1.0f / inputHeight.toFloat()
        val timeSeed = ((presentationTimeUs / frameBucketUsDouble) % 1000.0).toFloat() * 0.13f

        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatsUniform("uTexelSize", floatArrayOf(texelX, texelY))
            glProgram.setFloatUniform("uBrightness", adjustments.brightness / 50f)
            glProgram.setFloatUniform("uContrast", adjustments.contrast / 50f)
            glProgram.setFloatUniform("uSaturation", adjustments.saturation / 50f)
            glProgram.setFloatUniform("uExposure", adjustments.exposure / 50f)
            glProgram.setFloatUniform("uSharpen", adjustments.sharpen / 100f)
            glProgram.setFloatUniform("uClarity", adjustments.clarity / 50f)
            glProgram.setFloatUniform("uHighlights", adjustments.highlights / 50f)
            glProgram.setFloatUniform("uShadows", adjustments.shadows / 50f)
            glProgram.setFloatUniform("uWhites", adjustments.whites / 50f)
            glProgram.setFloatUniform("uBlacks", adjustments.blacks / 50f)
            glProgram.setFloatUniform("uTemperature", adjustments.temperature / 50f)
            glProgram.setFloatUniform("uTint", adjustments.tint / 50f)
            glProgram.setFloatUniform("uFade", adjustments.fade / 100f)
            glProgram.setFloatUniform("uVignette", adjustments.vignette / 50f)
            glProgram.setFloatUniform("uGrain", adjustments.grain / 100f)
            glProgram.setFloatUniform("uTimeSeed", timeSeed)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            uniform float uBrightness;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uExposure;
            uniform float uSharpen;
            uniform float uClarity;
            uniform float uHighlights;
            uniform float uShadows;
            uniform float uWhites;
            uniform float uBlacks;
            uniform float uTemperature;
            uniform float uTint;
            uniform float uFade;
            uniform float uVignette;
            uniform float uGrain;
            uniform float uTimeSeed;
            varying vec2 vTexSamplingCoord;

            void main() {
                vec4 raw = texture2D(uTexSampler, vTexSamplingCoord);
                vec3 rgb = clamp(raw.rgb, 0.0, 1.0);

                if (uSharpen > 0.001 || abs(uClarity) > 0.001) {
                    vec3 n = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(0.0, -uTexelSize.y), vec2(0.0), vec2(1.0))).rgb;
                    vec3 s = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(0.0, uTexelSize.y), vec2(0.0), vec2(1.0))).rgb;
                    vec3 e = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(uTexelSize.x, 0.0), vec2(0.0), vec2(1.0))).rgb;
                    vec3 w = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(-uTexelSize.x, 0.0), vec2(0.0), vec2(1.0))).rgb;
                    vec3 blur4 = 0.25 * (n + s + e + w);
                    rgb += (rgb - blur4) * (uSharpen * 1.85);

                    if (abs(uClarity) > 0.001) {
                        vec2 d = uTexelSize * 2.5;
                        vec3 c1 = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(d.x, d.y), vec2(0.0), vec2(1.0))).rgb;
                        vec3 c2 = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(-d.x, d.y), vec2(0.0), vec2(1.0))).rgb;
                        vec3 c3 = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(d.x, -d.y), vec2(0.0), vec2(1.0))).rgb;
                        vec3 c4 = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(-d.x, -d.y), vec2(0.0), vec2(1.0))).rgb;
                        vec3 wideBlur = 0.25 * (c1 + c2 + c3 + c4);
                        float lumaC = dot(rgb, vec3(0.299, 0.587, 0.114));
                        float midMask = clamp(1.0 - abs(lumaC - 0.5) * 1.6, 0.0, 1.0);
                        rgb += (rgb - wideBlur) * (uClarity * 0.90 * midMask);
                    }
                    rgb = clamp(rgb, 0.0, 1.0);
                }

                if (abs(uExposure) > 0.001) {
                    rgb *= exp2(uExposure * 1.15);
                }
                rgb += uBrightness * 0.28;

                float luma = dot(clamp(rgb, 0.0, 1.0), vec3(0.299, 0.587, 0.114));
                if (abs(uHighlights) > 0.001) {
                    float hiMask = smoothstep(0.45, 0.95, luma);
                    rgb += hiMask * uHighlights * 0.35;
                }
                if (abs(uShadows) > 0.001) {
                    float shMask = 1.0 - smoothstep(0.05, 0.55, luma);
                    rgb += shMask * uShadows * 0.35;
                }
                if (abs(uWhites) > 0.001) {
                    float wMask = smoothstep(0.70, 1.0, luma);
                    rgb += wMask * uWhites * 0.30;
                }
                if (abs(uBlacks) > 0.001) {
                    float bMask = 1.0 - smoothstep(0.0, 0.30, luma);
                    rgb += bMask * uBlacks * 0.28;
                }

                rgb = (rgb - 0.5) * (1.0 + uContrast * 0.65) + 0.5;

                rgb.r += uTemperature * 0.16 + uTint * 0.07;
                rgb.g += uTemperature * 0.02 - uTint * 0.14;
                rgb.b -= uTemperature * 0.16 - uTint * 0.07;

                rgb = clamp(rgb, 0.0, 1.0);
                float satLuma = dot(rgb, vec3(0.299, 0.587, 0.114));
                rgb = mix(vec3(satLuma), rgb, clamp(1.0 + uSaturation, 0.0, 2.2));

                if (uFade > 0.001) {
                    rgb = mix(rgb, rgb * 0.82 + vec3(0.14), uFade * 0.85);
                }

                if (abs(uVignette) > 0.001) {
                    float dist = length(vTexSamplingCoord - vec2(0.5)) * 1.41421356;
                    float vMask = smoothstep(0.35, 1.15, dist);
                    if (uVignette > 0.0) {
                        rgb *= (1.0 - vMask * uVignette * 0.78);
                    } else {
                        rgb = mix(rgb, vec3(1.0), vMask * (-uVignette) * 0.65);
                    }
                }

                if (uGrain > 0.001) {
                    float noise = fract(sin(dot((vTexSamplingCoord / max(uTexelSize, vec2(0.0001))) + vec2(uTimeSeed, uTimeSeed * 1.37), vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
                    rgb += noise * (uGrain * 0.22);
                }

                gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), raw.a);
            }
        """
    }
}

@OptIn(UnstableApi::class)
private class SafeFrameDropGlEffect(
    private val targetFrameRate: Float
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return SafeFrameDropShaderProgram(targetFrameRate)
    }
}

@OptIn(UnstableApi::class)
private class SafeFrameDropShaderProgram(
    targetFrameRate: Float
) : PassthroughShaderProgram() {
    private val targetFrameDeltaUs: Long =
        (C.MICROS_PER_SECOND.toDouble() / targetFrameRate.coerceAtLeast(1f)).toLong()
    private var lastQueuedPresentationTimeUs: Long = C.TIME_UNSET

    override fun queueInputFrame(
        glObjectsProvider: GlObjectsProvider,
        inputTexture: GlTextureInfo,
        presentationTimeUs: Long
    ) {
        val lastPts = lastQueuedPresentationTimeUs
        val minDeltaUs = (targetFrameDeltaUs * 0.85).toLong()
        if (lastPts == C.TIME_UNSET ||
            presentationTimeUs <= lastPts ||
            (presentationTimeUs - lastPts) >= minDeltaUs
        ) {
            lastQueuedPresentationTimeUs = presentationTimeUs
            super.queueInputFrame(glObjectsProvider, inputTexture, presentationTimeUs)
        } else {
            getInputListener().onInputFrameProcessed(inputTexture)
            getInputListener().onReadyToAcceptInputFrame()
        }
    }

    override fun signalEndOfCurrentInputStream() {
        super.signalEndOfCurrentInputStream()
        lastQueuedPresentationTimeUs = C.TIME_UNSET
    }

    override fun flush() {
        super.flush()
        lastQueuedPresentationTimeUs = C.TIME_UNSET
    }

    override fun release() {
        super.release()
        lastQueuedPresentationTimeUs = C.TIME_UNSET
    }
}

@OptIn(UnstableApi::class)
private class VideoCropGlEffect(
    private val crop: VideoCrop
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return VideoCropShaderProgram(useHdr = useHdr, crop = crop.normalized())
    }
}

@OptIn(UnstableApi::class)
private class VideoCropShaderProgram(
    useHdr: Boolean,
    private val crop: VideoCrop
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram
    private var inputWidth: Int = 2
    private var inputHeight: Int = 2

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        this.inputWidth = inputWidth.coerceAtLeast(2)
        this.inputHeight = inputHeight.coerceAtLeast(2)
        val rawW = (this.inputWidth * crop.width).toInt().coerceAtLeast(2)
        val rawH = (this.inputHeight * crop.height).toInt().coerceAtLeast(2)
        val evenW = (rawW and 1.inv()).coerceAtLeast(2)
        val evenH = (rawH and 1.inv()).coerceAtLeast(2)
        return Size(evenW, evenH)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val inputAspect = (inputWidth.toFloat() / inputHeight.toFloat()).coerceIn(0.1f, 10f)
        val autoScale = crop.requiredAutoScale(inputAspect)
        val rotRad = Math.toRadians(crop.rotationDegrees.toDouble())
        val cosT = kotlin.math.cos(rotRad).toFloat()
        val sinT = kotlin.math.sin(rotRad).toFloat()

        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatsUniform(
                "uCropRect",
                floatArrayOf(crop.left, crop.top, crop.right, crop.bottom)
            )
            glProgram.setFloatUniform("uInputAspect", inputAspect)
            glProgram.setFloatUniform("uCosTheta", cosT)
            glProgram.setFloatUniform("uSinTheta", sinT)
            glProgram.setFloatUniform("uAutoScale", autoScale)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision highp float;
            uniform sampler2D uTexSampler;
            uniform vec4 uCropRect;
            uniform float uInputAspect;
            uniform float uCosTheta;
            uniform float uSinTheta;
            uniform float uAutoScale;
            varying vec2 vTexSamplingCoord;

            void main() {
                vec2 cropUv = vec2(vTexSamplingCoord.x, 1.0 - vTexSamplingCoord.y);
                vec2 srcNorm = vec2(
                    uCropRect.x + cropUv.x * (uCropRect.z - uCropRect.x),
                    uCropRect.y + cropUv.y * (uCropRect.w - uCropRect.y)
                );
                vec2 q = vec2((srcNorm.x - 0.5) * uInputAspect, srcNorm.y - 0.5);
                vec2 u = vec2(
                    q.x * uCosTheta + q.y * uSinTheta,
                    -q.x * uSinTheta + q.y * uCosTheta
                ) / max(uAutoScale, 0.001);
                vec2 finalTopDown = vec2(u.x / uInputAspect + 0.5, u.y + 0.5);
                vec2 glUv = clamp(vec2(finalTopDown.x, 1.0 - finalTopDown.y), vec2(0.0), vec2(1.0));
                gl_FragColor = texture2D(uTexSampler, glUv);
            }
        """
    }
}

/**
 * Super-resolução perceptual e limpeza adaptativa de compressão em GPU (OpenGL ES 2.0)
 * acionada quando [ExportSettings.aiUpscalingEnabled] está ativo.
 */
@OptIn(UnstableApi::class)
private class AiSuperResGlEffect : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return AiSuperResShaderProgram(useHdr = useHdr)
    }
}

@OptIn(UnstableApi::class)
private class AiSuperResShaderProgram(useHdr: Boolean) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram
    private var inputWidth: Int = 1080
    private var inputHeight: Int = 1920

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        this.inputWidth = inputWidth.coerceAtLeast(2)
        this.inputHeight = inputHeight.coerceAtLeast(2)
        return Size(this.inputWidth, this.inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatsUniform(
                "uTexelSize",
                floatArrayOf(1.0f / inputWidth.toFloat(), 1.0f / inputHeight.toFloat())
            )
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            varying vec2 vTexSamplingCoord;

            void main() {
                vec4 center = texture2D(uTexSampler, vTexSamplingCoord);
                vec3 c = center.rgb;
                vec3 n = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(0.0, -uTexelSize.y), vec2(0.0), vec2(1.0))).rgb;
                vec3 s = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(0.0,  uTexelSize.y), vec2(0.0), vec2(1.0))).rgb;
                vec3 e = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2( uTexelSize.x, 0.0), vec2(0.0), vec2(1.0))).rgb;
                vec3 w = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(-uTexelSize.x, 0.0), vec2(0.0), vec2(1.0))).rgb;

                // Suavização bilateral leve para reduzir blocagem de compressão sem apagar bordas
                float wn = exp(-dot(n - c, n - c) * 48.0);
                float ws = exp(-dot(s - c, s - c) * 48.0);
                float we = exp(-dot(e - c, e - c) * 48.0);
                float ww = exp(-dot(w - c, w - c) * 48.0);
                float wSum = 1.0 + wn + ws + we + ww;
                vec3 denoised = (c + n * wn + s * ws + e * we + w * ww) / wSum;

                // Contrast-Adaptive Sharpening com clamp local para nitidez sem halos
                vec3 minNbr = min(c, min(min(n, s), min(e, w)));
                vec3 maxNbr = max(c, max(max(n, s), max(e, w)));
                vec3 avg4 = 0.25 * (n + s + e + w);
                float contrast = length(maxNbr - minNbr);
                float boost = mix(0.20, 0.52, clamp(contrast * 2.2, 0.0, 1.0));
                vec3 sharpened = clamp(denoised + (denoised - avg4) * boost, minNbr, maxNbr);

                gl_FragColor = vec4(clamp(sharpened, 0.0, 1.0), center.a);
            }
        """
    }
}

/**
 * Síntese de quadros intermediários em GPU guiada por busca local de movimento (Optical Flow)
 * quando [ExportSettings.opticalFlowEnabled] está ativo para taxas >= 48fps.
 */
@OptIn(UnstableApi::class)
private class OpticalFlowSmoothGlEffect(
    private val targetFrameRate: Float
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return OpticalFlowSmoothShaderProgram(useHdr = useHdr, targetFrameRate = targetFrameRate)
    }
}

@OptIn(UnstableApi::class)
private class OpticalFlowSmoothShaderProgram(
    private val useHdr: Boolean,
    targetFrameRate: Float
) : GlShaderProgram {

    private val targetFrameDeltaUs: Long =
        (C.MICROS_PER_SECOND.toDouble() / targetFrameRate.coerceAtLeast(1f)).toLong()

    private val copyProgram: GlProgram
    private val flowProgram: GlProgram

    private var inputListener: GlShaderProgram.InputListener? = null
    private var outputListener: GlShaderProgram.OutputListener? = null
    private var errorListenerExecutor: Executor? = null
    private var errorListener: GlShaderProgram.ErrorListener? = null

    private val freeTextures = ArrayDeque<GlTextureInfo>(POOL_CAPACITY)
    private val inUseTextures = ArrayDeque<GlTextureInfo>(POOL_CAPACITY)
    private var prevFrameTexture: GlTextureInfo? = null
    private var prevPtsUs: Long = C.TIME_UNSET
    private var configuredWidth: Int = 0
    private var configuredHeight: Int = 0
    private var pendingInputTokens: Int = 0

    init {
        try {
            copyProgram = GlProgram(VERTEX_SHADER, COPY_FRAGMENT_SHADER)
            flowProgram = GlProgram(VERTEX_SHADER, FLOW_FRAGMENT_SHADER)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun setInputListener(inputListener: GlShaderProgram.InputListener) {
        this.inputListener = inputListener
        pendingInputTokens = 0
        maybeSignalReadyForInput()
    }

    override fun setOutputListener(outputListener: GlShaderProgram.OutputListener) {
        this.outputListener = outputListener
    }

    override fun setErrorListener(executor: Executor, errorListener: GlShaderProgram.ErrorListener) {
        this.errorListenerExecutor = executor
        this.errorListener = errorListener
    }

    override fun queueInputFrame(
        glObjectsProvider: GlObjectsProvider,
        inputTexture: GlTextureInfo,
        presentationTimeUs: Long
    ) {
        pendingInputTokens = (pendingInputTokens - 1).coerceAtLeast(0)
        try {
            ensureConfigured(glObjectsProvider, inputTexture.width, inputTexture.height)
            val prevTex = prevFrameTexture
            val lastPts = prevPtsUs

            if (prevTex != null && lastPts != C.TIME_UNSET && presentationTimeUs > lastPts) {
                val deltaUs = presentationTimeUs - lastPts
                val interpThresholdUs = (targetFrameDeltaUs * 1.45).toLong()
                if (deltaUs > interpThresholdUs && deltaUs <= MAX_INTERPOLATION_GAP_US && freeTextures.size >= 2) {
                    val subFrames = (deltaUs.toDouble() / targetFrameDeltaUs.toDouble())
                        .roundToInt()
                        .coerceIn(2, MAX_SUBFRAMES)
                    for (k in 1 until subFrames) {
                        if (freeTextures.size < 2) break
                        val alpha = k.toFloat() / subFrames.toFloat()
                        val midTexture = acquireOutputTexture()
                        drawFlowInterpolated(prevTex.texId, inputTexture.texId, alpha, midTexture)
                        outputListener?.onOutputFrameAvailable(
                            midTexture,
                            lastPts + (deltaUs * k) / subFrames
                        )
                    }
                }
            }

            if (freeTextures.isNotEmpty()) {
                val outTexture = acquireOutputTexture()
                drawCopy(inputTexture.texId, outTexture)
                outputListener?.onOutputFrameAvailable(outTexture, presentationTimeUs)
            }

            prevTex?.let { cacheTarget ->
                drawCopy(inputTexture.texId, cacheTarget)
                prevPtsUs = presentationTimeUs
            }

            inputListener?.onInputFrameProcessed(inputTexture)
            maybeSignalReadyForInput()
        } catch (e: Exception) {
            val wrapped = VideoFrameProcessingException.from(e)
            errorListenerExecutor?.execute { errorListener?.onError(wrapped) }
        }
    }

    override fun releaseOutputFrame(outputTexture: GlTextureInfo) {
        if (inUseTextures.remove(outputTexture)) {
            freeTextures.addLast(outputTexture)
        }
        maybeSignalReadyForInput()
    }

    override fun signalEndOfCurrentInputStream() {
        prevPtsUs = C.TIME_UNSET
        outputListener?.onCurrentOutputStreamEnded()
    }

    override fun flush() {
        while (inUseTextures.isNotEmpty()) {
            freeTextures.addLast(inUseTextures.removeFirst())
        }
        prevPtsUs = C.TIME_UNSET
        pendingInputTokens = 0
        inputListener?.onFlush()
        maybeSignalReadyForInput()
    }

    override fun release() {
        try {
            copyProgram.delete()
            flowProgram.delete()
            deletePoolTextures()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    private fun ensureConfigured(
        glObjectsProvider: GlObjectsProvider,
        width: Int,
        height: Int
    ) {
        val safeW = width.coerceAtLeast(2)
        val safeH = height.coerceAtLeast(2)
        if (configuredWidth == safeW && configuredHeight == safeH && prevFrameTexture != null) {
            return
        }
        deletePoolTextures()
        configuredWidth = safeW
        configuredHeight = safeH
        repeat(POOL_CAPACITY) {
            val texId = GlUtil.createTexture(safeW, safeH, useHdr)
            freeTextures.addLast(glObjectsProvider.createBuffersForTexture(texId, safeW, safeH))
        }
        val prevTexId = GlUtil.createTexture(safeW, safeH, useHdr)
        prevFrameTexture = glObjectsProvider.createBuffersForTexture(prevTexId, safeW, safeH)
        prevPtsUs = C.TIME_UNSET
    }

    private fun deletePoolTextures() {
        while (freeTextures.isNotEmpty()) {
            freeTextures.removeFirst().release()
        }
        while (inUseTextures.isNotEmpty()) {
            inUseTextures.removeFirst().release()
        }
        prevFrameTexture?.release()
        prevFrameTexture = null
        configuredWidth = 0
        configuredHeight = 0
    }

    private fun acquireOutputTexture(): GlTextureInfo {
        val tex = freeTextures.removeFirst()
        inUseTextures.addLast(tex)
        return tex
    }

    private fun maybeSignalReadyForInput() {
        val listener = inputListener ?: return
        val available = if (prevFrameTexture == null) POOL_CAPACITY else freeTextures.size
        while (available - pendingInputTokens >= MAX_SUBFRAMES + 1 && pendingInputTokens < 1) {
            pendingInputTokens++
            listener.onReadyToAcceptInputFrame()
        }
    }

    private fun drawCopy(srcTexId: Int, target: GlTextureInfo) {
        GlUtil.focusFramebufferUsingCurrentContext(target.fboId, target.width, target.height)
        GlUtil.clearFocusedBuffers()
        copyProgram.use()
        copyProgram.setSamplerTexIdUniform("uTexSampler", srcTexId, 0)
        copyProgram.setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
        )
        copyProgram.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    private fun drawFlowInterpolated(
        prevTexId: Int,
        currTexId: Int,
        blendAlpha: Float,
        target: GlTextureInfo
    ) {
        GlUtil.focusFramebufferUsingCurrentContext(target.fboId, target.width, target.height)
        GlUtil.clearFocusedBuffers()
        flowProgram.use()
        flowProgram.setSamplerTexIdUniform("uPrevTex", prevTexId, 0)
        flowProgram.setSamplerTexIdUniform("uCurrTex", currTexId, 1)
        flowProgram.setFloatsUniform(
            "uTexelSize",
            floatArrayOf(1.0f / configuredWidth.toFloat(), 1.0f / configuredHeight.toFloat())
        )
        flowProgram.setFloatUniform("uBlendAlpha", blendAlpha.coerceIn(0f, 1f))
        flowProgram.setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
        )
        flowProgram.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    companion object {
        private const val POOL_CAPACITY = 8
        private const val MAX_SUBFRAMES = 5
        private const val MAX_INTERPOLATION_GAP_US = 200_000L

        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val COPY_FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_FragColor = texture2D(uTexSampler, vTexSamplingCoord);
            }
        """

        private const val FLOW_FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uPrevTex;
            uniform sampler2D uCurrTex;
            uniform vec2 uTexelSize;
            uniform float uBlendAlpha;
            varying vec2 vTexSamplingCoord;

            void main() {
                vec2 uv = vTexSamplingCoord;
                vec2 stepUv = uTexelSize * 3.5;
                vec2 bestVec = vec2(0.0);
                float bestCost = 10.0;

                for (int iy = -1; iy <= 1; iy++) {
                    for (int ix = -1; ix <= 1; ix++) {
                        vec2 cand = vec2(float(ix), float(iy)) * stepUv;
                        vec3 p = texture2D(uPrevTex, clamp(uv - cand, vec2(0.0), vec2(1.0))).rgb;
                        vec3 c = texture2D(uCurrTex, clamp(uv + cand, vec2(0.0), vec2(1.0))).rgb;
                        vec3 d = p - c;
                        float cost = dot(d, d);
                        if (cost < bestCost) {
                            bestCost = cost;
                            bestVec = cand;
                        }
                    }
                }

                // Se a diferença for de corte brusco de cena, evita artefatos reduzindo o deslocamento
                float motionWeight = 1.0 - smoothstep(0.06, 0.28, bestCost);
                vec2 pOffset = bestVec * (2.0 * uBlendAlpha) * motionWeight;
                vec2 cOffset = bestVec * (2.0 * (1.0 - uBlendAlpha)) * motionWeight;
                vec4 pWarp = texture2D(uPrevTex, clamp(uv - pOffset, vec2(0.0), vec2(1.0)));
                vec4 cWarp = texture2D(uCurrTex, clamp(uv + cOffset, vec2(0.0), vec2(1.0)));
                gl_FragColor = mix(pWarp, cWarp, uBlendAlpha);
            }
        """
    }
}

@OptIn(UnstableApi::class)
private class StabilizationGlEffect(
    private val stabilization: ClipStabilization
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return StabilizationShaderProgram(useHdr = useHdr, stabilization = stabilization)
    }
}

@OptIn(UnstableApi::class)
private class StabilizationShaderProgram(
    useHdr: Boolean,
    private val stabilization: ClipStabilization
) : BaseGlShaderProgram(useHdr, 1) {
    private val glProgram: GlProgram
    private var firstFrameUs: Long = C.TIME_UNSET

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        return Size(inputWidth.coerceAtLeast(2), inputHeight.coerceAtLeast(2))
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        if (firstFrameUs == C.TIME_UNSET) firstFrameUs = presentationTimeUs
        val localUs = (presentationTimeUs - firstFrameUs).coerceAtLeast(0L)
        val stab = StabilizationInterpolator.evaluate(stabilization, localUs)
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatUniform("uScale", stab.scale.coerceIn(1.0f, 1.35f))
            glProgram.setFloatsUniform("uOffset", floatArrayOf(stab.offsetX, -stab.offsetY))
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        runCatching { glProgram.delete() }
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform float uScale;
            uniform vec2 uOffset;
            varying vec2 vTexSamplingCoord;
            void main() {
                vec2 uv = (vTexSamplingCoord - vec2(0.5)) / max(uScale, 1.0) + vec2(0.5) - uOffset;
                gl_FragColor = texture2D(uTexSampler, clamp(uv, vec2(0.0), vec2(1.0)));
            }
        """
    }
}

@OptIn(UnstableApi::class)
private class ChromaKeyGlEffect(
    private val config: BackgroundRemovalConfig
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ChromaKeyShaderProgram(useHdr = useHdr, config = config)
    }
}

@OptIn(UnstableApi::class)
private class ChromaKeyShaderProgram(
    useHdr: Boolean,
    private val config: BackgroundRemovalConfig
) : BaseGlShaderProgram(useHdr, 1) {
    private val glProgram: GlProgram
    private val keyRgb: FloatArray

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
        val c = try {
            Color.parseColor(config.chromaColorHex)
        } catch (_: Exception) {
            Color.GREEN
        }
        keyRgb = floatArrayOf(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        return Size(inputWidth.coerceAtLeast(2), inputHeight.coerceAtLeast(2))
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatsUniform("uKeyColor", keyRgb)
            glProgram.setFloatUniform("uSimilarity", config.chromaSimilarity.coerceIn(0.05f, 0.85f))
            glProgram.setFloatUniform("uSmoothness", config.chromaSmoothness.coerceIn(0.01f, 0.50f))
            glProgram.setFloatUniform("uInvert", if (config.invertCutout) 1f else 0f)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        runCatching { glProgram.delete() }
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform vec3 uKeyColor;
            uniform float uSimilarity;
            uniform float uSmoothness;
            uniform float uInvert;
            varying vec2 vTexSamplingCoord;
            void main() {
                vec4 c = texture2D(uTexSampler, vTexSamplingCoord);
                float keyCb = -0.169 * uKeyColor.r - 0.331 * uKeyColor.g + 0.500 * uKeyColor.b;
                float keyCr = 0.500 * uKeyColor.r - 0.419 * uKeyColor.g - 0.081 * uKeyColor.b;
                float cb = -0.169 * c.r - 0.331 * c.g + 0.500 * c.b;
                float cr = 0.500 * c.r - 0.419 * c.g - 0.081 * c.b;
                float dist = distance(vec2(cb, cr), vec2(keyCb, keyCr)) + 0.25 * abs(dot(c.rgb - uKeyColor, vec3(0.299, 0.587, 0.114)));
                float alpha = smoothstep(uSimilarity, uSimilarity + uSmoothness, dist);
                if (uInvert > 0.5) alpha = 1.0 - alpha;
                gl_FragColor = vec4(c.rgb, c.a * alpha);
            }
        """
    }
}

@OptIn(UnstableApi::class)
private class AlphaMatteCutoutGlEffect(
    private val context: Context,
    private val matteUri: String,
    private val playbackSpeed: Float
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return AlphaMatteCutoutShaderProgram(
            context = this.context,
            useHdr = useHdr,
            matteUri = matteUri,
            playbackSpeed = playbackSpeed
        )
    }
}

@OptIn(UnstableApi::class)
private class AlphaMatteCutoutShaderProgram(
    context: Context,
    useHdr: Boolean,
    matteUri: String,
    private val playbackSpeed: Float
) : BaseGlShaderProgram(useHdr, 1) {
    private val glProgram: GlProgram
    private var matteRetriever: MediaMetadataRetriever? = null
    private var matteTexId: Int = C.INDEX_UNSET
    private var firstFrameUs: Long = C.TIME_UNSET
    private var lastMatteBucket: Long = -1L

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            matteTexId = GlUtil.generateTexture()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
        matteRetriever = runCatching {
            MediaMetadataRetriever().apply {
                val uri = Uri.parse(matteUri)
                if (uri.scheme == "content" || uri.scheme == "file") {
                    setDataSource(context, uri)
                } else {
                    setDataSource(matteUri)
                }
            }
        }.getOrNull()
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        return Size(inputWidth.coerceAtLeast(2), inputHeight.coerceAtLeast(2))
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        if (firstFrameUs == C.TIME_UNSET) firstFrameUs = presentationTimeUs
        val localUs = (((presentationTimeUs - firstFrameUs).coerceAtLeast(0L)) * playbackSpeed.coerceAtLeast(0.1f)).toLong()
        val bucket = localUs / 66_000L
        if (bucket != lastMatteBucket) {
            lastMatteBucket = bucket
            val bmp = runCatching {
                matteRetriever?.getFrameAtTime(bucket * 66_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }.getOrNull()
            if (bmp != null) {
                runCatching { GlUtil.setTexture(matteTexId, bmp) }
                bmp.recycle()
            }
        }
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setSamplerTexIdUniform("uMatteSampler", matteTexId, 1)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        runCatching { matteRetriever?.release() }
        matteRetriever = null
        if (matteTexId != C.INDEX_UNSET) {
            runCatching { GlUtil.deleteTexture(matteTexId) }
            matteTexId = C.INDEX_UNSET
        }
        runCatching { glProgram.delete() }
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform sampler2D uMatteSampler;
            varying vec2 vTexSamplingCoord;
            void main() {
                vec4 src = texture2D(uTexSampler, vTexSamplingCoord);
                float alpha = texture2D(uMatteSampler, vec2(vTexSamplingCoord.x, 1.0 - vTexSamplingCoord.y)).r;
                gl_FragColor = vec4(src.rgb, src.a * alpha);
            }
        """
    }
}

@OptIn(UnstableApi::class)
private class ClipMaskGlEffect(
    private val mask: ClipMask
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ClipMaskShaderProgram(useHdr = useHdr, mask = mask.normalized())
    }
}

@OptIn(UnstableApi::class)
private class ClipMaskShaderProgram(
    useHdr: Boolean,
    private val mask: ClipMask
) : BaseGlShaderProgram(useHdr, 1) {
    private val glProgram: GlProgram
    private var inputWidth: Int = 1080
    private var inputHeight: Int = 1920

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        this.inputWidth = inputWidth.coerceAtLeast(2)
        this.inputHeight = inputHeight.coerceAtLeast(2)
        return Size(this.inputWidth, this.inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val typeCode = when (mask.type) {
            MaskType.NONE -> 0
            MaskType.LINEAR -> 1
            MaskType.MIRROR -> 2
            MaskType.CIRCLE -> 3
            MaskType.RECTANGLE -> 4
            MaskType.HEART -> 5
            MaskType.STAR -> 6
        }
        val rotRad = Math.toRadians(mask.rotationDegrees.toDouble()).toFloat()
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setIntUniform("uMaskType", typeCode)
            glProgram.setFloatsUniform("uCenter", floatArrayOf(mask.centerX, 1.0f - mask.centerY))
            glProgram.setFloatsUniform("uSize", floatArrayOf(mask.width, mask.height))
            glProgram.setFloatsUniform("uResolution", floatArrayOf(inputWidth.toFloat(), inputHeight.toFloat()))
            glProgram.setFloatUniform("uRotationRad", rotRad)
            glProgram.setFloatUniform("uFeather", (mask.feather * 0.18f).coerceAtLeast(0.002f))
            glProgram.setFloatUniform("uCornerRadius", mask.cornerRadius)
            glProgram.setFloatUniform("uInvert", if (mask.inverted) 1f else 0f)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        runCatching { glProgram.delete() }
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision highp float;
            uniform sampler2D uTexSampler;
            uniform int uMaskType;
            uniform vec2 uCenter;
            uniform vec2 uSize;
            uniform vec2 uResolution;
            uniform float uRotationRad;
            uniform float uFeather;
            uniform float uCornerRadius;
            uniform float uInvert;
            varying vec2 vTexSamplingCoord;

            float sdRoundedBox(vec2 p, vec2 b, float r) {
                vec2 q = abs(p) - b + vec2(r);
                return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
            }

            float sdStar5(vec2 p, float r, float rf) {
                const vec2 k1 = vec2(0.809016994375, -0.587785252292);
                const vec2 k2 = vec2(-k1.x, k1.y);
                p.x = abs(p.x);
                p -= 2.0 * max(dot(k1, p), 0.0) * k1;
                p -= 2.0 * max(dot(k2, p), 0.0) * k2;
                p.x = abs(p.x);
                p.y -= r;
                vec2 ba = rf * vec2(-k1.y, k1.x) - vec2(0.0, 1.0);
                float h = clamp(dot(p, ba) / dot(ba, ba), 0.0, r);
                return length(p - ba * h) * sign(p.y * ba.x - p.x * ba.y);
            }

            float sdHeart(vec2 p) {
                p.x = abs(p.x);
                p.y = -p.y + 0.5;
                if (p.y + p.x > 1.0) {
                    return sqrt(dot(p - vec2(0.25, 0.75), p - vec2(0.25, 0.75))) - sqrt(2.0) / 4.0;
                }
                return sqrt(min(
                    dot(p - vec2(0.0, 1.0), p - vec2(0.0, 1.0)),
                    dot(p - 0.5 * max(p.x + p.y, 0.0), p - 0.5 * max(p.x + p.y, 0.0))
                )) * sign(p.x - p.y);
            }

            void main() {
                vec4 src = texture2D(uTexSampler, vTexSamplingCoord);
                if (uMaskType == 0) {
                    gl_FragColor = src;
                    return;
                }

                float minDim = min(uResolution.x, uResolution.y);
                vec2 px = (vTexSamplingCoord - uCenter) * uResolution / max(minDim, 1.0);
                // Inverte Y para ficar consistente com coordenadas top-down da tela
                px.y = -px.y;

                float c = cos(-uRotationRad);
                float s = sin(-uRotationRad);
                vec2 rp = vec2(px.x * c - px.y * s, px.x * s + px.y * c);

                float sdf = 0.0;
                if (uMaskType == 1) {
                    // Dividir (Linear)
                    sdf = rp.y;
                } else if (uMaskType == 2) {
                    // Película (Mirror)
                    float halfH = max(uSize.y * 0.5 * (uResolution.y / max(minDim, 1.0)), 0.02);
                    sdf = abs(rp.y) - halfH;
                } else if (uMaskType == 3) {
                    // Círculo / Elipse
                    vec2 halfAxes = max(uSize * 0.5, vec2(0.04));
                    vec2 normP = rp / halfAxes;
                    sdf = (length(normP) - 1.0) * min(halfAxes.x, halfAxes.y);
                } else if (uMaskType == 4) {
                    // Retângulo
                    vec2 halfAxes = max(uSize * 0.5, vec2(0.04));
                    float r = uCornerRadius * min(halfAxes.x, halfAxes.y) * 2.0;
                    sdf = sdRoundedBox(rp, halfAxes, r);
                } else if (uMaskType == 5) {
                    // Coração
                    vec2 halfAxes = max(uSize * 0.5, vec2(0.05));
                    vec2 hp = vec2(rp.x / halfAxes.x, -rp.y / halfAxes.y) * 0.75;
                    sdf = sdHeart(hp) * min(halfAxes.x, halfAxes.y);
                } else {
                    // Estrela
                    vec2 halfAxes = max(uSize * 0.5, vec2(0.05));
                    vec2 sp = vec2(rp.x / halfAxes.x, -rp.y / halfAxes.y);
                    sdf = sdStar5(sp, 0.95, 0.42) * min(halfAxes.x, halfAxes.y);
                }

                float alpha = 1.0 - smoothstep(-uFeather, uFeather, sdf);
                if (uInvert > 0.5) alpha = 1.0 - alpha;
                gl_FragColor = vec4(src.rgb, src.a * clamp(alpha, 0.0, 1.0));
            }
        """
    }
}

@OptIn(UnstableApi::class)
private class VideoFxGlEffect(
    private val effects: List<String>
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return VideoFxShaderProgram(useHdr = useHdr, effects = effects)
    }
}

@OptIn(UnstableApi::class)
private class VideoFxShaderProgram(
    useHdr: Boolean,
    private val effects: List<String>
) : BaseGlShaderProgram(useHdr, 1) {
    private val glProgram: GlProgram
    private var firstFrameUs: Long = C.TIME_UNSET

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        return Size(inputWidth.coerceAtLeast(2), inputHeight.coerceAtLeast(2))
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        if (firstFrameUs == C.TIME_UNSET) firstFrameUs = presentationTimeUs
        val localUs = (presentationTimeUs - firstFrameUs).coerceAtLeast(0L)
        val fx = VideoFxEvaluator.evaluate(effects, localUs)
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatsUniform("uShakeOffset", floatArrayOf(fx.shakeOffsetXFraction, -fx.shakeOffsetYFraction))
            glProgram.setFloatUniform("uZoom", fx.zoomMultiplier.coerceIn(1.0f, 1.35f))
            glProgram.setFloatUniform("uStrobe", fx.strobeAlpha.coerceIn(0f, 0.8f))
            glProgram.setFloatUniform("uGlitch", fx.glitchStrength.coerceIn(0f, 1f))
            glProgram.setFloatUniform("uVhs", fx.vhsStrength.coerceIn(0f, 1f))
            glProgram.setFloatUniform("uDreamy", fx.dreamyStrength.coerceIn(0f, 1f))
            glProgram.setFloatUniform("uNoir", fx.noirStrength.coerceIn(0f, 1f))
            glProgram.setFloatUniform("uNeon", fx.neonStrength.coerceIn(0f, 1f))
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        runCatching { glProgram.delete() }
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform vec2 uShakeOffset;
            uniform float uZoom;
            uniform float uStrobe;
            uniform float uGlitch;
            uniform float uVhs;
            uniform float uDreamy;
            uniform float uNoir;
            uniform float uNeon;
            varying vec2 vTexSamplingCoord;

            void main() {
                vec2 uv = (vTexSamplingCoord - vec2(0.5)) / max(uZoom, 1.0) + vec2(0.5) - uShakeOffset;
                uv = clamp(uv, vec2(0.0), vec2(1.0));
                vec4 base = texture2D(uTexSampler, uv);
                vec3 col = base.rgb;

                if (uGlitch > 0.01) {
                    float shift = 0.014 * uGlitch;
                    float r = texture2D(uTexSampler, clamp(uv + vec2(shift, 0.0), vec2(0.0), vec2(1.0))).r;
                    float b = texture2D(uTexSampler, clamp(uv - vec2(shift, 0.0), vec2(0.0), vec2(1.0))).b;
                    col = vec3(r, col.g, b);
                }

                if (uVhs > 0.01) {
                    float scan = 0.90 + 0.10 * sin(uv.y * 420.0);
                    col *= scan;
                    col = mix(col, vec3(col.r * 1.08 + 0.04, col.g * 1.02 + 0.02, col.b * 0.88 + 0.03), uVhs * 0.55);
                }

                if (uDreamy > 0.01) {
                    col = mix(col, col * 1.06 + vec3(0.08, 0.05, 0.07), uDreamy * 0.6);
                }

                if (uNoir > 0.01) {
                    float lum = dot(col, vec3(0.299, 0.587, 0.114));
                    float contrastLum = clamp((lum - 0.5) * 1.35 + 0.5, 0.0, 1.0);
                    vec2 d = uv - vec2(0.5);
                    float vig = clamp(1.0 - dot(d, d) * 1.3, 0.25, 1.0);
                    col = mix(col, vec3(contrastLum * vig), uNoir);
                }

                if (uNeon > 0.01) {
                    vec3 tint = mix(vec3(0.0, 0.85, 0.96), vec3(0.66, 0.33, 0.97), uv.y);
                    float lum = dot(col, vec3(0.299, 0.587, 0.114));
                    col = mix(col, col * 1.2 + tint * (0.18 + lum * 0.15), uNeon * 0.45);
                }

                if (uStrobe > 0.01) {
                    col = mix(col, vec3(1.0), uStrobe);
                }

                gl_FragColor = vec4(clamp(col, 0.0, 1.0), base.a);
            }
        """
    }
}


