package br.com.fpagency.fpedit.data.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.opengl.GLES20
import android.os.Build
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
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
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
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import br.com.fpagency.fpedit.domain.export.ExportRepository
import br.com.fpagency.fpedit.domain.export.ExportState
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.CanvasBackground
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundCatalog
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundType
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.ImageAdjustments
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.effectiveBackground
import br.com.fpagency.fpedit.domain.timeline.endPositionUs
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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@OptIn(UnstableApi::class)
@Singleton
class Media3ExportRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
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
            .build()

        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(videoEncoderSettings)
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
                try {
                    tf.cancel()
                } catch (_: Exception) {}
            }
            dynamicOverlayHolder.get()?.disposeResources()
            if (tempFile.exists()) tempFile.delete()
        }
    }.flowOn(Dispatchers.Default)

    override fun cancelExport() {
        val tf = activeTransformer
        activeTransformer = null
        if (tf != null) {
            try {
                tf.cancel()
            } catch (_: Exception) {}
        }
        exportJob?.cancel()
        exportJob = null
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
                width = targetWidth,
                height = targetHeight,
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

                        val itemBuilder = if (clip.isImage) {
                            val imageDurationMs = (clip.durationUs / 1000L).coerceAtLeast(100L)
                            val mediaItem = MediaItem.Builder()
                                .setUri(parseUri(clip.sourceUri))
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
                                .setUri(parseUri(clip.sourceUri))
                                .setClippingConfiguration(clippingConfig)
                                .build()
                            EditedMediaItem.Builder(mediaItem)
                                .setFrameRate(settings.frameRate.coerceAtLeast(24))
                        }

                        val effectiveVol = if (track.isMuted || clip.isMuted) 0f else (clip.volume * track.volume).coerceIn(0f, 2f)
                        if (effectiveVol == 0f) {
                            itemBuilder.setRemoveAudio(true)
                        }
                        if (!track.isVisible) {
                            itemBuilder.setRemoveVideo(true)
                        }

                        val clipVideoEffects = mutableListOf<Effect>()
                        if (clip.rotation != 0) {
                            clipVideoEffects.add(
                                ScaleAndRotateTransformation.Builder()
                                    .setRotationDegrees(clip.rotation.toFloat())
                                    .build()
                            )
                        }
                        buildFilterGlEffect(clip.filterId)?.let { clipVideoEffects.add(it) }
                        if (!clip.adjustments.isDefault()) {
                            clipVideoEffects.add(ImageAdjustmentsGlEffect(clip.adjustments))
                        }

                        val effectiveBg = clip.effectiveBackground(project)
                        val hasCanvasTransform = abs(clip.canvasScale - 1.0f) > 0.005f ||
                            abs(clip.canvasOffsetX - 0.5f) > 0.005f ||
                            abs(clip.canvasOffsetY - 0.5f) > 0.005f
                        if (effectiveBg.type != CanvasBackgroundType.NONE || hasCanvasTransform) {
                            clipVideoEffects.add(
                                CanvasBackgroundGlEffect(
                                    context = context,
                                    targetWidth = targetWidth,
                                    targetHeight = targetHeight,
                                    background = effectiveBg,
                                    canvasScale = clip.canvasScale,
                                    canvasOffsetX = clip.canvasOffsetX,
                                    canvasOffsetY = clip.canvasOffsetY
                                )
                            )
                        }

                        val clipAudioProcessors = mutableListOf<AudioProcessor>()
                        if (!clip.isImage && effectiveVol > 0f && abs(effectiveVol - 1.0f) > 0.02f) {
                            clipAudioProcessors.add(createVolumeAudioProcessor(effectiveVol))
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

                        val effectiveVol = if (track.isMuted || clip.isMuted) 0f else (clip.volume * track.volume).coerceIn(0f, 2f)
                        if (effectiveVol == 0f) {
                            itemBuilder.setRemoveAudio(true)
                        } else if (abs(effectiveVol - 1.0f) > 0.02f) {
                            itemBuilder.setEffects(Effects(listOf(createVolumeAudioProcessor(effectiveVol)), emptyList()))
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
                            val vol = (clip.volume * track.volume).coerceIn(0f, 2f)
                            if (abs(vol - 1.0f) > 0.02f) {
                                itemBuilder.setEffects(Effects(listOf(createVolumeAudioProcessor(vol)), emptyList()))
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

    private fun createVolumeAudioProcessor(volume: Float): ChannelMixingAudioProcessor {
        val processor = ChannelMixingAudioProcessor()
        processor.putChannelMixingMatrix(
            ChannelMixingMatrix(1, 1, floatArrayOf(volume))
        )
        processor.putChannelMixingMatrix(
            ChannelMixingMatrix(2, 2, floatArrayOf(volume, 0f, 0f, volume))
        )
        return processor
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
            else -> null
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
    private val width: Int,
    private val height: Int,
    private val texts: List<TextOverlay>,
    private val subtitles: List<SubtitleClip>,
    private val overlays: List<OverlayClip>,
    private val transitions: List<VideoClip>
) : BitmapOverlay() {

    private val emptyBitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    private val renderBitmap = Bitmap.createBitmap(width.coerceAtLeast(2), height.coerceAtLeast(2), Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(renderBitmap)

    private val imageCache = mutableMapOf<String, Bitmap>()
    private val videoRetrievers = mutableMapOf<String, MediaMetadataRetriever>()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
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

        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        // 1. Transition overlay (Fade / Flash)
        if (activeTransition != null) {
            val dur = activeTransition.transitionDurationUs.coerceAtLeast(100_000L)
            val progress = ((presentationTimeUs - activeTransition.startPositionUs).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            when (activeTransition.transitionIn) {
                "fade" -> {
                    paint.alpha = ((1f - progress) * 255).toInt().coerceIn(0, 255)
                    paint.color = Color.argb(paint.alpha, 0, 0, 0)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                }
                "flash" -> {
                    val alpha = ((1f - progress) * 220).toInt().coerceIn(0, 255)
                    paint.color = Color.argb(alpha, 255, 255, 255)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                }
            }
        }

        // 2. Picture-in-Picture Overlays
        for (overlay in activeOverlays) {
            val bmp = loadOverlayBitmap(overlay, presentationTimeUs) ?: continue
            val boxW = (width * overlay.scale).coerceIn(32f, width * 0.9f)
            val aspect = if (bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else 16f / 9f
            val boxH = boxW / aspect
            val cx = overlay.positionX * width
            val cy = overlay.positionY * height
            val destRect = RectF(cx - boxW / 2f, cy - boxH / 2f, cx + boxW / 2f, cy + boxH / 2f)
            paint.alpha = (overlay.opacity * 255).toInt().coerceIn(10, 255)
            canvas.drawBitmap(bmp, null, destRect, paint)
        }
        paint.alpha = 255

        // 3. Text Overlays
        val scaleFactor = minOf(width, height) / 360f
        for (textItem in activeTexts) {
            val animElapsed = (presentationTimeUs - textItem.startPositionUs).coerceAtLeast(0L)
            val animProgress = (animElapsed / 350_000f).coerceIn(0f, 1f)
            val alphaMult = if (textItem.animation == "fade") animProgress else 1f
            val sizeMult = if (textItem.animation == "zoom") (0.5f + 0.5f * animProgress) else 1f
            val slideOffsetY = if (textItem.animation == "slide") (1f - animProgress) * 40f * scaleFactor else 0f

            textPaint.color = parseAndroidColor(textItem.color, Color.WHITE)
            textPaint.alpha = (textPaint.alpha * alphaMult).toInt().coerceIn(0, 255)
            textPaint.textSize = textItem.fontSize * scaleFactor * sizeMult
            textPaint.typeface = when (textItem.fontFamily) {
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
            val cx = textItem.positionX * width
            val cy = textItem.positionY * height + slideOffsetY

            val left = cx - maxTextWidth / 2f
            val top = cy - drawHeight / 2f

            textItem.backgroundColor?.let { bgHex ->
                bgPaint.color = parseAndroidColor(bgHex, Color.argb(153, 0, 0, 0))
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

            canvas.save()
            canvas.translate(left, top)
            staticLayout.draw(canvas)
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

            canvas.save()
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

        return renderBitmap
    }

    private fun loadOverlayBitmap(overlay: OverlayClip, presentationTimeUs: Long): Bitmap? {
        if (overlay.isImage) {
            return imageCache.getOrPut(overlay.sourceUri) {
                val uri = Uri.parse(overlay.sourceUri)
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
                decoded ?: Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
            }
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
        val localTimeUs = overlay.sourceStartUs +
            (((presentationTimeUs - overlay.startPositionUs) * overlay.playbackSpeed).toLong())
        val quantizedUs = (localTimeUs / 33_333L) * 33_333L
        return try {
            retriever.getFrameAtTime(quantizedUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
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

    fun disposeResources() {
        videoRetrievers.values.forEach {
            try { it.release() } catch (_: Exception) {}
        }
        videoRetrievers.clear()
        imageCache.clear()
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
    private val canvasOffsetY: Float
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
            canvasOffsetY = canvasOffsetY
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
    private val canvasScale: Float,
    private val canvasOffsetX: Float,
    private val canvasOffsetY: Float
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram
    private var bgTexId: Int = C.INDEX_UNSET
    private var bgMode: Int = BG_MODE_NONE
    private val bgColorRgba: FloatArray
    private var inputWidth: Int = targetWidth
    private var inputHeight: Int = targetHeight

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
        val outW = targetWidth.coerceAtLeast(2).toFloat()
        val outH = targetHeight.coerceAtLeast(2).toFloat()
        val outAspect = outW / outH
        val inAspect = inputWidth.toFloat() / inputHeight.toFloat()

        val fitW = if (inAspect > outAspect) 1.0f else (inAspect / outAspect)
        val fitH = if (inAspect > outAspect) (outAspect / inAspect) else 1.0f
        val fgW = (fitW * canvasScale).coerceAtLeast(0.01f)
        val fgH = (fitH * canvasScale).coerceAtLeast(0.01f)

        val fgCenterX = canvasOffsetX.coerceIn(0f, 1f)
        val fgCenterY = 1.0f - canvasOffsetY.coerceIn(0f, 1f)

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
            uniform vec2 uBlurCropScale;
            uniform float uBlurStep;
            varying vec2 vTexSamplingCoord;

            vec4 sampleVideoBlur(vec2 uv) {
                vec2 baseUv = (uv - vec2(0.5)) * uBlurCropScale + vec2(0.5);
                vec4 sum = vec4(0.0);
                for (int iy = -2; iy <= 2; iy++) {
                    float wy = (iy == 0) ? 6.0 : ((iy == -1 || iy == 1) ? 4.0 : 1.0);
                    for (int ix = -2; ix <= 2; ix++) {
                        float wx = (ix == 0) ? 6.0 : ((ix == -1 || ix == 1) ? 4.0 : 1.0);
                        vec2 offset = vec2(float(ix), float(iy)) * uBlurStep;
                        vec2 sUv = clamp(baseUv + offset, vec2(0.002), vec2(0.998));
                        sum += texture2D(uVideoTex, sUv) * (wx * wy);
                    }
                }
                return sum / 256.0;
            }

            void main() {
                vec2 fgUv = (vTexSamplingCoord - uFgCenter) / uFgSize + vec2(0.5);
                if (fgUv.x >= 0.0 && fgUv.x <= 1.0 && fgUv.y >= 0.0 && fgUv.y <= 1.0) {
                    gl_FragColor = texture2D(uVideoTex, fgUv);
                    return;
                }
                if (uBgMode == 1) {
                    gl_FragColor = vec4(uBgColor.rgb, 1.0);
                } else if (uBgMode == 2) {
                    gl_FragColor = texture2D(uBgTex, vec2(vTexSamplingCoord.x, 1.0 - vTexSamplingCoord.y));
                } else if (uBgMode == 3) {
                    gl_FragColor = sampleVideoBlur(vTexSamplingCoord);
                } else {
                    gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
                }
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
    private val adjustments: ImageAdjustments
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ImageAdjustmentsShaderProgram(useHdr = useHdr, adjustments = adjustments)
    }
}

@OptIn(UnstableApi::class)
private class ImageAdjustmentsShaderProgram(
    useHdr: Boolean,
    private val adjustments: ImageAdjustments
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram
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
        val timeSeed = ((presentationTimeUs / 33_333.0) % 1000.0).toFloat() * 0.13f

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
