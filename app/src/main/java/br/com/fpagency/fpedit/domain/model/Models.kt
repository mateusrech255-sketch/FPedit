package br.com.fpagency.fpedit.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrackType {
    VIDEO, AUDIO, TEXT, EFFECT, OVERLAY, SUBTITLE
}

@Serializable
sealed interface Clip {
    val id: String
    val startPositionUs: Long
    val linkGroupId: String?
}

@Serializable
data class Project(
    val id: String,
    val name: String,
    val thumbnail: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val durationUs: Long,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val aspectRatio: Float,
    val tracks: List<TimelineTrack>,
    val exportSettings: ExportSettings
)

@Serializable
data class TimelineTrack(
    val id: String,
    val projectId: String,
    val type: TrackType,
    val name: String,
    val clips: List<Clip>,
    val isMuted: Boolean,
    val isVisible: Boolean,
    val volume: Float,
    val order: Int
)

@Serializable
data class VideoClip(
    override val id: String,
    val sourceUri: String,
    override val startPositionUs: Long,
    val sourceStartUs: Long,
    val sourceEndUs: Long,
    val durationUs: Long,
    val playbackSpeed: Float,
    val volume: Float,
    val rotation: Int,
    val effects: List<String> = emptyList(),
    val isMuted: Boolean = false,
    val isImage: Boolean = false,
    val filterId: String? = null,
    val filterIntensity: Float = 1.0f,
    val transitionIn: String? = null,
    val transitionDurationUs: Long = 500_000L,
    val background: CanvasBackground? = null,
    val canvasScale: Float = 1.0f,
    val canvasOffsetX: Float = 0.5f,
    val canvasOffsetY: Float = 0.5f,
    val canvasRotation: Float = 0.0f,
    val opacity: Float = 1.0f,
    val adjustments: ImageAdjustments = ImageAdjustments(),
    val crop: VideoCrop = VideoCrop(),
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val keyframes: List<ClipKeyframe> = emptyList(),
    override val linkGroupId: String? = null,
    val isReversed: Boolean = false,
    val originalSourceUri: String? = null,
    val originalSourceStartUs: Long? = null,
    val originalSourceEndUs: Long? = null,
    val reversedSourceUri: String? = null,
    val isFreezeFrame: Boolean = false,
    val mask: ClipMask = ClipMask(),
    val audioEnhancement: AudioEnhancementSettings = AudioEnhancementSettings(),
    val stabilization: ClipStabilization = ClipStabilization(),
    val cameraTracking: CameraTrackingConfig = CameraTrackingConfig(),
    val backgroundRemoval: BackgroundRemovalConfig = BackgroundRemovalConfig(),
    val beatMarkers: List<BeatMarker> = emptyList(),
    val isMirrored: Boolean = false,
    val animation: ClipAnimationConfig = ClipAnimationConfig()
) : Clip

fun VideoClip.displayAspectRatioOrNull(): Float? {
    if (sourceWidth <= 0 || sourceHeight <= 0) return null
    val swap = !isImage && (rotation == 90 || rotation == 270)
    val w = if (swap) sourceHeight else sourceWidth
    val h = if (swap) sourceWidth else sourceHeight
    return (w.toFloat() / h.toFloat()).coerceIn(0.1f, 10f)
}

@Serializable
data class AudioClip(
    override val id: String,
    val sourceUri: String,
    override val startPositionUs: Long,
    val sourceStartUs: Long,
    val sourceEndUs: Long,
    val volume: Float,
    val fadeInUs: Long,
    val fadeOutUs: Long,
    val title: String = "",
    val category: String = "music",
    val isMuted: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    override val linkGroupId: String? = null,
    val audioEnhancement: AudioEnhancementSettings = AudioEnhancementSettings(),
    val beatMarkers: List<BeatMarker> = emptyList()
) : Clip

@Serializable
data class TextOverlay(
    override val id: String,
    val content: String,
    override val startPositionUs: Long,
    val durationUs: Long,
    val fontSize: Float,
    val color: String,
    val positionX: Float,
    val positionY: Float,
    val animation: String?,
    val fontFamily: String = "sans",
    val backgroundColor: String? = null,
    val isPersistent: Boolean = false,
    val scale: Float = 1.0f,
    val rotation: Float = 0.0f,
    val opacity: Float = 1.0f,
    val keyframes: List<ClipKeyframe> = emptyList(),
    override val linkGroupId: String? = null,
    val strokeColor: String? = null,
    val shadowColor: String? = null
) : Clip

@Serializable
data class OverlayClip(
    override val id: String,
    val sourceUri: String,
    val isImage: Boolean = false,
    override val startPositionUs: Long,
    val sourceStartUs: Long = 0L,
    val sourceEndUs: Long,
    val durationUs: Long,
    val positionX: Float = 0.72f,
    val positionY: Float = 0.28f,
    val scale: Float = 0.35f,
    val rotation: Float = 0.0f,
    val opacity: Float = 1.0f,
    val volume: Float = 1.0f,
    val isMuted: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val keyframes: List<ClipKeyframe> = emptyList(),
    override val linkGroupId: String? = null,
    val isReversed: Boolean = false,
    val originalSourceUri: String? = null,
    val originalSourceStartUs: Long? = null,
    val originalSourceEndUs: Long? = null,
    val reversedSourceUri: String? = null,
    val isFreezeFrame: Boolean = false,
    val mask: ClipMask = ClipMask(),
    val audioEnhancement: AudioEnhancementSettings = AudioEnhancementSettings(),
    val backgroundRemoval: BackgroundRemovalConfig = BackgroundRemovalConfig(),
    val isMirrored: Boolean = false,
    val animation: ClipAnimationConfig = ClipAnimationConfig()
) : Clip

@Serializable
data class SubtitleWord(
    val text: String,
    val startOffsetUs: Long,
    val endOffsetUs: Long
)

@Serializable
data class SubtitleClip(
    override val id: String,
    val text: String,
    override val startPositionUs: Long,
    val durationUs: Long,
    val fontSize: Float = 16f,
    val color: String = "#FFFFFF",
    val backgroundColor: String = "#B3000000",
    val positionY: Float = 0.86f,
    val rotation: Float = 0f,
    val isAutoGenerated: Boolean = false,
    val templateId: String = "default",
    val fontFamily: String = "bold",
    val highlightColor: String = "#FFE600",
    val animation: String = "none",
    val strokeColor: String? = "#FF000000",
    val words: List<SubtitleWord> = emptyList(),
    override val linkGroupId: String? = null
) : Clip

enum class CaptionSourceType(val label: String) {
    VIDEO("Vídeo"),
    VOICEOVER("Narração"),
    ALL("Todos")
}

enum class CaptionLanguage(val bcp47Tag: String?, val label: String) {
    AUTO(null, "Detectar automaticamente"),
    PT_BR("pt-BR", "Português (Brasil)"),
    EN_US("en-US", "Inglês (EUA)"),
    ES_ES("es-ES", "Espanhol"),
    FR_FR("fr-FR", "Francês")
}

data class CaptionTemplate(
    val id: String,
    val name: String,
    val sampleText: String,
    val fontFamily: String,
    val fontSize: Float,
    val textColor: String,
    val highlightColor: String,
    val backgroundColor: String,
    val strokeColor: String?,
    val animation: String,
    val isDynamic: Boolean
)

object CaptionTemplateCatalog {
    val presets: List<CaptionTemplate> = listOf(
        CaptionTemplate(
            id = "default",
            name = "Padrão",
            sampleText = "Padrão",
            fontFamily = "bold",
            fontSize = 16f,
            textColor = "#FFFFFF",
            highlightColor = "#FFFFFF",
            backgroundColor = "#B3000000",
            strokeColor = null,
            animation = "none",
            isDynamic = false
        ),
        CaptionTemplate(
            id = "hormozi_yellow",
            name = "Amarelo Pop",
            sampleText = "DESTAQUE",
            fontFamily = "bold",
            fontSize = 19f,
            textColor = "#FFFFFF",
            highlightColor = "#FFE600",
            backgroundColor = "#00000000",
            strokeColor = "#FF000000",
            animation = "karaoke",
            isDynamic = true
        ),
        CaptionTemplate(
            id = "cyan_dynamic",
            name = "Ciano Dinâmico",
            sampleText = "CAPCUT",
            fontFamily = "bold",
            fontSize = 18f,
            textColor = "#FFFFFF",
            highlightColor = "#00D8F5",
            backgroundColor = "#990A0A0E",
            strokeColor = "#FF000000",
            animation = "pop",
            isDynamic = true
        ),
        CaptionTemplate(
            id = "yellow_box",
            name = "Caixa Amarela",
            sampleText = "VIRAL",
            fontFamily = "bold",
            fontSize = 17f,
            textColor = "#FF111111",
            highlightColor = "#FF111111",
            backgroundColor = "#FFFFE600",
            strokeColor = null,
            animation = "bounce",
            isDynamic = false
        ),
        CaptionTemplate(
            id = "neon_pink",
            name = "Neon Viral",
            sampleText = "NEON",
            fontFamily = "bold",
            fontSize = 18f,
            textColor = "#FFFFFF",
            highlightColor = "#FF3B8D",
            backgroundColor = "#CC14141C",
            strokeColor = "#FF000000",
            animation = "karaoke",
            isDynamic = true
        ),
        CaptionTemplate(
            id = "green_energy",
            name = "Verde Energia",
            sampleText = "FOCO",
            fontFamily = "bold",
            fontSize = 18f,
            textColor = "#FFFFFF",
            highlightColor = "#39FF14",
            backgroundColor = "#00000000",
            strokeColor = "#FF000000",
            animation = "karaoke",
            isDynamic = true
        ),
        CaptionTemplate(
            id = "minimal_clean",
            name = "Minimalista",
            sampleText = "Cinema",
            fontFamily = "serif",
            fontSize = 16f,
            textColor = "#FFFFFF",
            highlightColor = "#FFFFFF",
            backgroundColor = "#00000000",
            strokeColor = "#CC000000",
            animation = "fade",
            isDynamic = false
        )
    )

    fun findById(id: String): CaptionTemplate =
        presets.firstOrNull { it.id == id } ?: presets.first()
}

data class AutoCaptionConfig(
    val source: CaptionSourceType = CaptionSourceType.VIDEO,
    val language: CaptionLanguage = CaptionLanguage.AUTO,
    val templateId: String = "hormozi_yellow",
    val removeFillerWords: Boolean = false,
    val dynamicWordHighlight: Boolean = true
)

@Serializable
enum class CanvasBackgroundType {
    NONE,
    COLOR,
    IMAGE,
    BLUR
}

@Serializable
data class CanvasBackground(
    val type: CanvasBackgroundType = CanvasBackgroundType.NONE,
    val colorHex: String = "#000000",
    val imageUri: String? = null,
    val presetId: String? = null,
    val blurLevel: Int = 0
)

data class CanvasBackgroundPreset(
    val id: String,
    val label: String,
    val colors: List<String>,
    val pattern: String? = null
)

data class CanvasBlurPreset(
    val level: Int,
    val label: String,
    val previewBlurDp: Float,
    val shaderStep: Float
)

object CanvasBackgroundCatalog {
    val colorHexes: List<String> = listOf(
        "#000000",
        "#FFFFFF",
        "#1C1C22",
        "#2B2D42",
        "#FF3B30",
        "#FF9500",
        "#FFCC00",
        "#34C759",
        "#00D8F5",
        "#007AFF",
        "#5856D6",
        "#AF52DE",
        "#FF2D55",
        "#F5E6CC",
        "#1B4332",
        "#4A154B"
    )

    val imagePresets: List<CanvasBackgroundPreset> = listOf(
        CanvasBackgroundPreset("grad_sunset", "Pôr do Sol", listOf("#FF512F", "#DD2476")),
        CanvasBackgroundPreset("grad_ocean", "Oceano", listOf("#00C6FF", "#0072FF")),
        CanvasBackgroundPreset("grad_aurora", "Aurora", listOf("#11998E", "#38EF7D")),
        CanvasBackgroundPreset("grad_neon", "Neon", listOf("#8E2DE2", "#4A00E0")),
        CanvasBackgroundPreset("grad_midnight", "Meia-noite", listOf("#0F2027", "#203A43", "#2C5364")),
        CanvasBackgroundPreset("grad_pastel", "Pastel", listOf("#FFDEE9", "#B5FFFC")),
        CanvasBackgroundPreset("grad_fire", "Brasa", listOf("#F12711", "#F5AF19")),
        CanvasBackgroundPreset("grad_rose", "Rosa", listOf("#EC008C", "#FC6767")),
        CanvasBackgroundPreset("pattern_grid", "Grade", listOf("#14151C", "#232533"), pattern = "grid"),
        CanvasBackgroundPreset("pattern_dots", "Pontos", listOf("#18122B", "#393053"), pattern = "dots")
    )

    val blurPresets: List<CanvasBlurPreset> = listOf(
        CanvasBlurPreset(0, "Nenhum", 0f, 0f),
        CanvasBlurPreset(1, "Suave", 10f, 0.008f),
        CanvasBlurPreset(2, "Médio", 18f, 0.016f),
        CanvasBlurPreset(3, "Forte", 28f, 0.026f),
        CanvasBlurPreset(4, "Intenso", 40f, 0.038f)
    )

    fun findPreset(id: String?): CanvasBackgroundPreset? =
        if (id == null) null else imagePresets.firstOrNull { it.id == id }

    fun findBlur(level: Int): CanvasBlurPreset =
        blurPresets.firstOrNull { it.level == level } ?: blurPresets.first()
}

fun VideoClip?.effectiveBackground(project: Project?): CanvasBackground =
    this?.background ?: project?.exportSettings?.canvasBackground ?: CanvasBackground()

@Serializable
enum class AdjustParamType(
    val id: String,
    val label: String,
    val min: Float,
    val max: Float,
    val defaultValue: Float = 0f
) {
    BRIGHTNESS("brightness", "Brilho", -50f, 50f),
    CONTRAST("contrast", "Contraste", -50f, 50f),
    SATURATION("saturation", "Saturação", -50f, 50f),
    EXPOSURE("exposure", "Iluminação", -50f, 50f),
    SHARPEN("sharpen", "Nitidez", 0f, 100f),
    CLARITY("clarity", "Claridade", -50f, 50f),
    HIGHLIGHTS("highlights", "Destaques", -50f, 50f),
    SHADOWS("shadows", "Sombras", -50f, 50f),
    WHITES("whites", "Brancos", -50f, 50f),
    BLACKS("blacks", "Pretos", -50f, 50f),
    TEMPERATURE("temperature", "Temp", -50f, 50f),
    TINT("tint", "Matiz", -50f, 50f),
    FADE("fade", "Fade", 0f, 100f),
    VIGNETTE("vignette", "Vinheta", -50f, 50f),
    GRAIN("grain", "Granulado", 0f, 100f);

    val isBipolar: Boolean
        get() = min < 0f
}

@Serializable
data class ImageAdjustments(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val exposure: Float = 0f,
    val sharpen: Float = 0f,
    val clarity: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val whites: Float = 0f,
    val blacks: Float = 0f,
    val temperature: Float = 0f,
    val tint: Float = 0f,
    val fade: Float = 0f,
    val vignette: Float = 0f,
    val grain: Float = 0f
) {
    fun isDefault(): Boolean =
        kotlin.math.abs(brightness) < 0.01f &&
            kotlin.math.abs(contrast) < 0.01f &&
            kotlin.math.abs(saturation) < 0.01f &&
            kotlin.math.abs(exposure) < 0.01f &&
            kotlin.math.abs(sharpen) < 0.01f &&
            kotlin.math.abs(clarity) < 0.01f &&
            kotlin.math.abs(highlights) < 0.01f &&
            kotlin.math.abs(shadows) < 0.01f &&
            kotlin.math.abs(whites) < 0.01f &&
            kotlin.math.abs(blacks) < 0.01f &&
            kotlin.math.abs(temperature) < 0.01f &&
            kotlin.math.abs(tint) < 0.01f &&
            kotlin.math.abs(fade) < 0.01f &&
            kotlin.math.abs(vignette) < 0.01f &&
            kotlin.math.abs(grain) < 0.01f

    fun valueOf(param: AdjustParamType): Float = when (param) {
        AdjustParamType.BRIGHTNESS -> brightness
        AdjustParamType.CONTRAST -> contrast
        AdjustParamType.SATURATION -> saturation
        AdjustParamType.EXPOSURE -> exposure
        AdjustParamType.SHARPEN -> sharpen
        AdjustParamType.CLARITY -> clarity
        AdjustParamType.HIGHLIGHTS -> highlights
        AdjustParamType.SHADOWS -> shadows
        AdjustParamType.WHITES -> whites
        AdjustParamType.BLACKS -> blacks
        AdjustParamType.TEMPERATURE -> temperature
        AdjustParamType.TINT -> tint
        AdjustParamType.FADE -> fade
        AdjustParamType.VIGNETTE -> vignette
        AdjustParamType.GRAIN -> grain
    }

    fun isModified(param: AdjustParamType): Boolean =
        kotlin.math.abs(valueOf(param) - param.defaultValue) >= 0.5f

    fun modifiedCount(): Int =
        AdjustParamType.entries.count { isModified(it) }

    fun withParam(param: AdjustParamType, value: Float): ImageAdjustments {
        val clamped = value.coerceIn(param.min, param.max)
        return when (param) {
            AdjustParamType.BRIGHTNESS -> copy(brightness = clamped)
            AdjustParamType.CONTRAST -> copy(contrast = clamped)
            AdjustParamType.SATURATION -> copy(saturation = clamped)
            AdjustParamType.EXPOSURE -> copy(exposure = clamped)
            AdjustParamType.SHARPEN -> copy(sharpen = clamped)
            AdjustParamType.CLARITY -> copy(clarity = clamped)
            AdjustParamType.HIGHLIGHTS -> copy(highlights = clamped)
            AdjustParamType.SHADOWS -> copy(shadows = clamped)
            AdjustParamType.WHITES -> copy(whites = clamped)
            AdjustParamType.BLACKS -> copy(blacks = clamped)
            AdjustParamType.TEMPERATURE -> copy(temperature = clamped)
            AdjustParamType.TINT -> copy(tint = clamped)
            AdjustParamType.FADE -> copy(fade = clamped)
            AdjustParamType.VIGNETTE -> copy(vignette = clamped)
            AdjustParamType.GRAIN -> copy(grain = clamped)
        }
    }

    fun resetParam(param: AdjustParamType): ImageAdjustments = withParam(param, param.defaultValue)
}

data class AdjustQualityPreset(
    val id: String,
    val label: String,
    val adjustments: ImageAdjustments
)

object AdjustQualityCatalog {
    val autoEnhance = AdjustQualityPreset(
        id = "auto",
        label = "Ajuste automático",
        adjustments = ImageAdjustments(
            brightness = 4f,
            contrast = 12f,
            saturation = 10f,
            exposure = 5f,
            sharpen = 22f,
            clarity = 12f,
            highlights = -8f,
            shadows = 10f
        )
    )

    val qualityPresets: List<AdjustQualityPreset> = listOf(
        autoEnhance,
        AdjustQualityPreset(
            id = "hd_sharp",
            label = "HD Nítido",
            adjustments = ImageAdjustments(
                contrast = 10f,
                saturation = 8f,
                sharpen = 48f,
                clarity = 24f,
                whites = 6f,
                blacks = -4f
            )
        ),
        AdjustQualityPreset(
            id = "hdr_vivid",
            label = "HDR Vívido",
            adjustments = ImageAdjustments(
                contrast = 16f,
                saturation = 20f,
                exposure = 6f,
                sharpen = 28f,
                clarity = 18f,
                highlights = -16f,
                shadows = 22f
            )
        ),
        AdjustQualityPreset(
            id = "cinema_pro",
            label = "Cinema Pro",
            adjustments = ImageAdjustments(
                contrast = 18f,
                saturation = -6f,
                sharpen = 16f,
                clarity = 10f,
                highlights = -12f,
                shadows = 8f,
                blacks = -10f,
                temperature = -6f,
                vignette = 18f
            )
        ),
        AdjustQualityPreset(
            id = "soft_portrait",
            label = "Retrato Suave",
            adjustments = ImageAdjustments(
                brightness = 8f,
                contrast = -4f,
                saturation = 4f,
                exposure = 8f,
                sharpen = 10f,
                clarity = -10f,
                shadows = 16f,
                temperature = 8f,
                fade = 10f
            )
        )
    )

    fun findById(id: String): AdjustQualityPreset? =
        qualityPresets.firstOrNull { it.id == id }
}

@Serializable
data class ExportSettings(
    val format: String,
    val resolution: String,
    val frameRate: Int,
    val bitrate: Int,
    val codec: String,
    val watermarkEnabled: Boolean,
    val aiUpscalingEnabled: Boolean,
    val opticalFlowEnabled: Boolean,
    val canvasBackground: CanvasBackground = CanvasBackground()
)

data class CropAspectRatioPreset(
    val id: String,
    val label: String,
    val aspectRatio: Float?
)

object CropAspectRatioCatalog {
    val presets: List<CropAspectRatioPreset> = listOf(
        CropAspectRatioPreset(id = "custom", label = "Personalizar", aspectRatio = null),
        CropAspectRatioPreset(id = "9:16", label = "9:16", aspectRatio = 9f / 16f),
        CropAspectRatioPreset(id = "16:9", label = "16:9", aspectRatio = 16f / 9f),
        CropAspectRatioPreset(id = "1:1", label = "1:1", aspectRatio = 1f),
        CropAspectRatioPreset(id = "4:3", label = "4:3", aspectRatio = 4f / 3f),
        CropAspectRatioPreset(id = "2:1", label = "2:1", aspectRatio = 2f),
        CropAspectRatioPreset(id = "5.8", label = "5.8\"", aspectRatio = 9f / 19.5f),
        CropAspectRatioPreset(id = "2.35:1", label = "2.35:1", aspectRatio = 2.35f),
        CropAspectRatioPreset(id = "3:4", label = "3:4", aspectRatio = 3f / 4f),
        CropAspectRatioPreset(id = "1.85:1", label = "1.85:1", aspectRatio = 1.85f)
    )

    fun findById(id: String?): CropAspectRatioPreset =
        presets.firstOrNull { it.id == id } ?: presets.first()
}

@Serializable
data class VideoCrop(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
    val rotationDegrees: Float = 0f,
    val aspectPresetId: String = "custom"
) {
    val width: Float get() = (right - left).coerceAtLeast(MIN_CROP_SIZE)
    val height: Float get() = (bottom - top).coerceAtLeast(MIN_CROP_SIZE)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f

    fun isDefault(): Boolean =
        kotlin.math.abs(left) < 0.002f &&
            kotlin.math.abs(top) < 0.002f &&
            kotlin.math.abs(right - 1f) < 0.002f &&
            kotlin.math.abs(bottom - 1f) < 0.002f &&
            kotlin.math.abs(rotationDegrees) < 0.05f

    fun normalized(): VideoCrop {
        val l = left.coerceIn(0f, 1f - MIN_CROP_SIZE)
        val t = top.coerceIn(0f, 1f - MIN_CROP_SIZE)
        val r = right.coerceIn(l + MIN_CROP_SIZE, 1f)
        val b = bottom.coerceIn(t + MIN_CROP_SIZE, 1f)
        val rot = rotationDegrees.coerceIn(MIN_ROTATION_DEGREES, MAX_ROTATION_DEGREES)
        return copy(
            left = l,
            top = t,
            right = r,
            bottom = b,
            rotationDegrees = rot
        )
    }

    /**
     * Fator mínimo de auto-escala (>= 1f) ao girar o vídeo em [rotationDegrees]
     * em torno do centro do vídeo para que todos os 4 cantos do retângulo de recorte
     * permaneçam dentro do quadro rotacionado (sem cantos pretos vazios).
     */
    fun requiredAutoScale(sourceAspectRatio: Float): Float {
        val safeAspect = sourceAspectRatio.coerceIn(0.1f, 10f)
        val clampedRot = rotationDegrees.coerceIn(MIN_ROTATION_DEGREES, MAX_ROTATION_DEGREES)
        val rotRad = Math.toRadians(clampedRot.toDouble())
        val cosT = kotlin.math.cos(rotRad).toFloat()
        val sinT = kotlin.math.sin(rotRad).toFloat()
        if (kotlin.math.abs(sinT) < 1e-5f) return 1f

        val halfA = safeAspect * 0.5f
        val norm = normalized()
        val xs = floatArrayOf((norm.left - 0.5f) * safeAspect, (norm.right - 0.5f) * safeAspect)
        val ys = floatArrayOf(norm.top - 0.5f, norm.bottom - 0.5f)

        var maxScale = 1f
        for (qx in xs) {
            for (qy in ys) {
                val ux = kotlin.math.abs(qx * cosT + qy * sinT)
                val uy = kotlin.math.abs(-qx * sinT + qy * cosT)
                val sx = ux / halfA
                val sy = uy / 0.5f
                if (sx > maxScale) maxScale = sx
                if (sy > maxScale) maxScale = sy
            }
        }
        return maxScale.coerceAtLeast(1f)
    }

    fun croppedAspectRatio(sourceAspectRatio: Float): Float {
        val safeAspect = sourceAspectRatio.coerceIn(0.1f, 10f)
        val norm = normalized()
        return ((norm.width / norm.height) * safeAspect).coerceIn(0.1f, 10f)
    }

    fun fittedToAspectPreset(
        preset: CropAspectRatioPreset,
        sourceAspectRatio: Float
    ): VideoCrop {
        val targetAspect = preset.aspectRatio
            ?: return normalized().copy(aspectPresetId = preset.id)
        val safeSource = sourceAspectRatio.coerceIn(0.1f, 10f)
        val norm = normalized()
        val normRatio = targetAspect / safeSource
        val maxW: Float
        val maxH: Float
        if (normRatio >= 1f) {
            maxW = 1f
            maxH = (1f / normRatio).coerceIn(MIN_CROP_SIZE, 1f)
        } else {
            maxH = 1f
            maxW = normRatio.coerceIn(MIN_CROP_SIZE, 1f)
        }
        val cx = norm.centerX.coerceIn(maxW * 0.5f, 1f - maxW * 0.5f)
        val cy = norm.centerY.coerceIn(maxH * 0.5f, 1f - maxH * 0.5f)
        val newLeft = (cx - maxW * 0.5f).coerceIn(0f, 1f - maxW)
        val newTop = (cy - maxH * 0.5f).coerceIn(0f, 1f - maxH)
        return copy(
            left = newLeft,
            top = newTop,
            right = (newLeft + maxW).coerceAtMost(1f),
            bottom = (newTop + maxH).coerceAtMost(1f),
            aspectPresetId = preset.id
        ).normalized()
    }

    companion object {
        const val MIN_CROP_SIZE = 0.12f
        const val MIN_ROTATION_DEGREES = -45f
        const val MAX_ROTATION_DEGREES = 45f
    }
}
