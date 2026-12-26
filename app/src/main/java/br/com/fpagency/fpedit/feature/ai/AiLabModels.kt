package br.com.fpagency.fpedit.feature.ai

import br.com.fpagency.fpedit.domain.model.AdjustQualityCatalog
import br.com.fpagency.fpedit.domain.model.ImageAdjustments
import java.util.Locale

enum class AiToolCategory(val label: String) {
    ALL("Todos"),
    VIDEO_EDIT("Vídeo & Edição"),
    VOICE_CAPTIONS("Voz & Legendas"),
    SCRIPT_COPY("Roteiro & Copy")
}

enum class AiToolId {
    AUTOCUT,
    AUTO_CAPTIONS,
    SCRIPT_WRITER,
    TEXT_TO_SPEECH,
    QUALITY_ENHANCER,
    SMART_REFRAME,
    VIDEO_TRANSCRIBE,
    AUDIO_EXTRACTOR,
    TELEPROMPTER,
    IMAGE_GENERATOR,
    VIDEO_GENERATOR
}

data class AiToolCardItem(
    val id: AiToolId,
    val title: String,
    val subtitle: String,
    val badge: String,
    val category: AiToolCategory,
    val accentStartHex: Long,
    val accentEndHex: Long
)

object AiLabCatalog {
    val tools: List<AiToolCardItem> = listOf(
        AiToolCardItem(
            id = AiToolId.AUTO_CAPTIONS,
            title = "Legendas IA",
            subtitle = "Karaokê palavra por palavra sincronizado automaticamente",
            badge = "POPULAR",
            category = AiToolCategory.VOICE_CAPTIONS,
            accentStartHex = 0xFF00E0FA,
            accentEndHex = 0xFF0077FF
        ),
        AiToolCardItem(
            id = AiToolId.SCRIPT_WRITER,
            title = "Roteiro & Ganchos IA",
            subtitle = "Crie roteiros virais com gancho de 3s para Kwai, Reels e TikTok",
            badge = "COPY IA",
            category = AiToolCategory.SCRIPT_COPY,
            accentStartHex = 0xFFA855F7,
            accentEndHex = 0xFFEC4899
        ),
        AiToolCardItem(
            id = AiToolId.TEXT_TO_SPEECH,
            title = "Texto em Voz IA",
            subtitle = "Gere narração neural com legendas alinhadas na timeline",
            badge = "IA VOZ",
            category = AiToolCategory.VOICE_CAPTIONS,
            accentStartHex = 0xFF10B981,
            accentEndHex = 0xFF06B6D4
        ),
        AiToolCardItem(
            id = AiToolId.QUALITY_ENHANCER,
            title = "Melhorar Qualidade",
            subtitle = "Nitidez HD, cor HDR/Cinema e fluidez Optical Flow 60fps",
            badge = "ULTRA HD",
            category = AiToolCategory.VIDEO_EDIT,
            accentStartHex = 0xFFF59E0B,
            accentEndHex = 0xFFEF4444
        ),
        AiToolCardItem(
            id = AiToolId.SMART_REFRAME,
            title = "Auto Enquadramento",
            subtitle = "Converta 16:9 para 9:16 ou 1:1 com fundo Blur inteligente",
            badge = "9:16",
            category = AiToolCategory.VIDEO_EDIT,
            accentStartHex = 0xFF3B82F6,
            accentEndHex = 0xFF00D8F5
        ),
        AiToolCardItem(
            id = AiToolId.AUTOCUT,
            title = "AutoCut Mágico",
            subtitle = "Montagem automática com cortes no ritmo, transições e SFX",
            badge = "1 TOQUE",
            category = AiToolCategory.VIDEO_EDIT,
            accentStartHex = 0xFF00D8F5,
            accentEndHex = 0xFF6366F1
        ),
        AiToolCardItem(
            id = AiToolId.VIDEO_TRANSCRIBE,
            title = "Transcrever em Texto",
            subtitle = "Extraia tudo que foi falado com minutagem para copiar",
            badge = "OFFLINE",
            category = AiToolCategory.SCRIPT_COPY,
            accentStartHex = 0xFF06B6D4,
            accentEndHex = 0xFF3B82F6
        ),
        AiToolCardItem(
            id = AiToolId.AUDIO_EXTRACTOR,
            title = "Extrator de Áudio Pro",
            subtitle = "Separe a voz ou trilha em M4A, AAC, Opus, FLAC ou WAV",
            badge = "CODECS",
            category = AiToolCategory.VOICE_CAPTIONS,
            accentStartHex = 0xFF14B8A6,
            accentEndHex = 0xFF0EA5E9
        ),
        AiToolCardItem(
            id = AiToolId.TELEPROMPTER,
            title = "Teleprompter Pro",
            subtitle = "Grave olhando para a câmera com rolagem suave e roteiro IA",
            badge = "GRAVAÇÃO",
            category = AiToolCategory.SCRIPT_COPY,
            accentStartHex = 0xFF00E0FA,
            accentEndHex = 0xFF10B981
        ),
        AiToolCardItem(
            id = AiToolId.IMAGE_GENERATOR,
            title = "Gerar Imagens (Nano)",
            subtitle = "Crie imagens via Nano Banana (Omni)",
            badge = "BETA",
            category = AiToolCategory.VIDEO_EDIT,
            accentStartHex = 0xFF8B5CF6,
            accentEndHex = 0xFFD946EF
        ),
        AiToolCardItem(
            id = AiToolId.VIDEO_GENERATOR,
            title = "Gerar / Animar Vídeo",
            subtitle = "Gemini Omni Flash - Video",
            badge = "BETA",
            category = AiToolCategory.VIDEO_EDIT,
            accentStartHex = 0xFF10B981,
            accentEndHex = 0xFF00D8F5
        )
    )
}

enum class AutoCutStylePreset(
    val id: String,
    val label: String,
    val description: String,
    val aspectRatioLabel: String,
    val maxClipDurationUs: Long,
    val filterId: String,
    val transitions: List<String>,
    val sfxId: String,
    val targetFps: Int,
    val adjustments: ImageAdjustments
) {
    KWAI_VIRAL(
        id = "kwai_viral",
        label = "Kwai Cut Viral",
        description = "Cortes rápidos (2.8s), cores vibrantes, Zoom Punch e SFX de impacto",
        aspectRatioLabel = "9:16",
        maxClipDurationUs = 2_800_000L,
        filterId = "vivid",
        transitions = listOf("zoom", "flash", "slide_left"),
        sfxId = "impact",
        targetFps = 60,
        adjustments = AdjustQualityCatalog.findById("hdr_vivid")?.adjustments ?: ImageAdjustments()
    ),
    REELS_BEAT(
        id = "reels_beat",
        label = "Reels & TikTok Beat",
        description = "Ritmo dinâmico (2.4s), transições Flash/Slide e look moderno frio",
        aspectRatioLabel = "9:16",
        maxClipDurationUs = 2_400_000L,
        filterId = "cool",
        transitions = listOf("flash", "zoom", "slide_left"),
        sfxId = "whoosh",
        targetFps = 60,
        adjustments = AdjustQualityCatalog.findById("hd_sharp")?.adjustments ?: ImageAdjustments()
    ),
    NARRASTARS_CINEMA(
        id = "narrastars_cinema",
        label = "Narrastars Cinema",
        description = "Cadência narrativa (4.5s), grade de cor cinematográfica e Fade suave",
        aspectRatioLabel = "9:16",
        maxClipDurationUs = 4_500_000L,
        filterId = "cinema",
        transitions = listOf("fade", "zoom"),
        sfxId = "rise",
        targetFps = 30,
        adjustments = AdjustQualityCatalog.findById("cinema_pro")?.adjustments ?: ImageAdjustments()
    ),
    YOUTUBE_VLOG(
        id = "youtube_vlog",
        label = "Vlog Widescreen 16:9",
        description = "Formato horizontal (5.0s) com tom quente natural e nitidez HD",
        aspectRatioLabel = "16:9",
        maxClipDurationUs = 5_000_000L,
        filterId = "warm",
        transitions = listOf("fade", "slide_left"),
        sfxId = "whoosh",
        targetFps = 30,
        adjustments = AdjustQualityCatalog.autoEnhance.adjustments
    );

    val targetDimensions: Pair<Int, Int>
        get() = when (aspectRatioLabel) {
            "16:9" -> 1920 to 1080
            "1:1" -> 1080 to 1080
            else -> 1080 to 1920
        }

    val aspectRatioFloat: Float
        get() = when (aspectRatioLabel) {
            "16:9" -> 16f / 9f
            "1:1" -> 1f
            else -> 9f / 16f
        }
}

enum class AiEnhancerMode(
    val id: String,
    val label: String,
    val description: String,
    val presetId: String,
    val filterId: String?
) {
    HD_SHARP(
        id = "hd_sharp",
        label = "Restaurar Nitidez HD",
        description = "Realça microdetalhes, bordas e clareza para vídeos comprimidos",
        presetId = "hd_sharp",
        filterId = null
    ),
    HDR_VIVID(
        id = "hdr_vivid",
        label = "HDR Vívido",
        description = "Expande alcance dinâmico, recupera sombras e realça cores",
        presetId = "hdr_vivid",
        filterId = "vivid"
    ),
    CINEMA_PRO(
        id = "cinema_pro",
        label = "Cinema Master",
        description = "Contraste dramático com pretos profundos e vinheta sutil",
        presetId = "cinema_pro",
        filterId = "cinema"
    ),
    SOFT_PORTRAIT(
        id = "soft_portrait",
        label = "Retrato & Pele Suave",
        description = "Iluminação equilibrada e suavização natural para rosto/câmera frontal",
        presetId = "soft_portrait",
        filterId = "warm"
    );

    val adjustments: ImageAdjustments
        get() = AdjustQualityCatalog.findById(presetId)?.adjustments
            ?: AdjustQualityCatalog.autoEnhance.adjustments
}

enum class SmartReframeTarget(
    val ratioLabel: String,
    val title: String,
    val platformHint: String,
    val width: Int,
    val height: Int
) {
    VERTICAL_9_16("9:16", "Vertical 9:16", "Kwai, Reels, TikTok, Shorts", 1080, 1920),
    SQUARE_1_1("1:1", "Quadrado 1:1", "Feed Instagram, Anúncios", 1080, 1080),
    HORIZONTAL_16_9("16:9", "Horizontal 16:9", "YouTube, Treinamentos", 1920, 1080);

    val aspectRatioFloat: Float
        get() = width.toFloat() / height.toFloat()
}

enum class AiVoicePreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val pitch: Float,
    val speechRate: Float
) {
    NATURAL_BR(
        id = "natural_br",
        label = "Narrador Natural",
        subtitle = "Equilibrado e claro para tutoriais e cortes",
        pitch = 1.0f,
        speechRate = 1.04f
    ),
    DYNAMIC_VIRAL(
        id = "dynamic_viral",
        label = "Viral & Rápido",
        subtitle = "Ritmo energético ideal para ganchos de alta retenção",
        pitch = 1.08f,
        speechRate = 1.22f
    ),
    DEEP_CINEMA(
        id = "deep_cinema",
        label = "Locutor Cinema",
        subtitle = "Timbre grave e imponente estilo Narrastars",
        pitch = 0.82f,
        speechRate = 0.95f
    ),
    CALM_DOC(
        id = "calm_doc",
        label = "Storytelling Suave",
        subtitle = "Cadência pausada para histórias e documentários",
        pitch = 0.94f,
        speechRate = 0.90f
    )
}

enum class AiScriptFormat(
    val label: String,
    val targetSeconds: Int
) {
    HOOK_15S("Gancho Viral 15s", 15),
    STORYTELLING_30S("Storytelling 30s", 30),
    TUTORIAL_45S("Passo a Passo 45s", 45),
    AD_CTA_30S("Oferta & CTA 30s", 30)
}

enum class AiScriptTone(val label: String) {
    VIRAL_DIRECT("Viral & Direto"),
    NARRASTARS_CINEMA("Narrastars / Cinema"),
    EDUCATIONAL("Educativo & Prático"),
    PERSUASIVE("Persuasivo")
}

data class AiScriptScene(
    val timeRangeLabel: String,
    val stageTitle: String,
    val narration: String,
    val visualDirection: String,
    val durationSeconds: Int
)

data class GeneratedAiScript(
    val variantLabel: String,
    val title: String,
    val totalSeconds: Int,
    val scenes: List<AiScriptScene>,
    val hashtags: List<String>
) {
    val fullNarrationText: String
        get() = scenes.joinToString(" ") { it.narration.trim() }.trim()

    fun toFormattedClipboardText(): String {
        val sb = StringBuilder()
        sb.appendLine("🎬 $title (${totalSeconds}s)")
        sb.appendLine()
        scenes.forEach { scene ->
            sb.appendLine("[${scene.timeRangeLabel}] ${scene.stageTitle}")
            sb.appendLine("🗣️ \"${scene.narration}\"")
            sb.appendLine("🎥 Visual: ${scene.visualDirection}")
            sb.appendLine()
        }
        sb.append(hashtags.joinToString(" "))
        return sb.toString().trim()
    }
}

// AiScriptGenerator class e fallback scenes foram removidos.
