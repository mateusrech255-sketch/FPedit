package br.com.fpagency.fpedit.domain.assets

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sin

enum class CreativeAssetType(val apiValue: String, val label: String) {
    TEXT_STYLE("text_style", "Estilos de Texto"),
    STICKER("sticker", "Stickers"),
    EFFECT("effect", "Efeitos FX"),
    FILTER("filter", "Filtros"),
    TRANSITION("transition", "Transições");

    companion object {
        fun fromApiValue(raw: String?): CreativeAssetType? {
            return entries.firstOrNull { it.apiValue.equals(raw, ignoreCase = true) }
        }
    }
}

@Serializable
data class CloudCreativeAsset(
    val id: String,
    val type: String,
    val name: String,
    val category: String,
    val badge: String? = null,
    val accentHex: String = "#00D8F5",
    val previewColors: List<String> = emptyList(),
    val previewText: String? = null,
    val isPro: Boolean = false,
    val version: Int = 1,
    val sizeBytes: Long = 0L,
    val sha256: String? = null,
    val bundleUrl: String? = null,
    val extraFileUrl: String? = null,
    val extraFileName: String? = null,
    val isDownloaded: Boolean = false,
    val localBundlePath: String? = null,
    val localExtraFilePath: String? = null
) {
    val assetType: CreativeAssetType?
        get() = CreativeAssetType.fromApiValue(type)
}

@Serializable
data class CloudTextStylePayload(
    val fontFamily: String = "bold",
    val textColorHex: String = "#FFFFFF",
    val backgroundColorHex: String? = null,
    val strokeColorHex: String? = null,
    val shadowColorHex: String? = null,
    val defaultFontSize: Float = 26f,
    val animation: String = "fade"
)

@Serializable
data class CloudStickerPayload(
    val kind: String = "graphic",
    val template: String = "subscribe_pill",
    val text: String = "",
    val subText: String? = null,
    val textColorHex: String = "#FFFFFF",
    val bgColorHex: String = "#00D8F5",
    val accentColorHex: String = "#6366F1",
    val positionX: Float = 0.5f,
    val positionY: Float = 0.5f,
    val scale: Float = 0.36f,
    val durationUs: Long = 3_000_000L,
    val animationIn: String = "zoom_in"
)

@Serializable
data class CloudEffectPayload(
    val shakeStrength: Float = 0f,
    val shakeFreq: Float = 28f,
    val zoomStrength: Float = 0f,
    val zoomFreq: Float = 2.5f,
    val strobeStrength: Float = 0f,
    val strobeFreq: Float = 4f,
    val glitchStrength: Float = 0f,
    val vhsStrength: Float = 0f,
    val dreamyStrength: Float = 0f,
    val noirStrength: Float = 0f,
    val neonStrength: Float = 0f
)

@Serializable
data class CloudFilterPayload(
    val matrixRowMajor4x5: List<Float> = listOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )
) {
    fun toComposeColorMatrixValues(): FloatArray? {
        if (matrixRowMajor4x5.size != 20) return null
        return matrixRowMajor4x5.toFloatArray()
    }

    /**
     * Converte matriz row-major 4x5 (Android ColorMatrix) para matriz column-major 4x4 (Media3 RgbMatrix).
     * Os termos de translação (coluna 4, escala 0..255) são normalizados para 0..1 na linha 3.
     */
    fun toGlColumnMajor4x4(): FloatArray? {
        if (matrixRowMajor4x5.size != 20) return null
        val m = matrixRowMajor4x5
        return floatArrayOf(
            m[0], m[5], m[10], m[15],
            m[1], m[6], m[11], m[16],
            m[2], m[7], m[12], m[17],
            m[4] / 255f, m[9] / 255f, m[14] / 255f, 1f
        )
    }
}

@Serializable
data class CloudTransitionPayload(
    val kind: String = "zoom_punch",
    val defaultDurationUs: Long = 500_000L,
    val startScale: Float = 1f,
    val endScale: Float = 1f,
    val offsetXStart: Float = 0f,
    val offsetYStart: Float = 0f,
    val rotationStartDeg: Float = 0f,
    val overlayColorHex: String? = null,
    val overlayPeakAlpha: Float = 0f
)

data class EvaluatedTransition(
    val scaleMultiplier: Float = 1f,
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f,
    val rotationDegrees: Float = 0f,
    val clipAlphaMultiplier: Float = 1f,
    val overlayColorHex: String? = null,
    val overlayAlpha: Float = 0f
)

object CloudAssetRuntimeRegistry {
    private val filters = ConcurrentHashMap<String, CloudFilterPayload>()
    private val effects = ConcurrentHashMap<String, CloudEffectPayload>()
    private val transitions = ConcurrentHashMap<String, CloudTransitionPayload>()
    private val textStyles = ConcurrentHashMap<String, CloudTextStylePayload>()
    private val stickers = ConcurrentHashMap<String, CloudStickerPayload>()
    private val fontPaths = ConcurrentHashMap<String, String>()

    fun registerFilter(id: String, payload: CloudFilterPayload) {
        filters[id] = payload
    }

    fun registerEffect(id: String, payload: CloudEffectPayload) {
        effects[id] = payload
    }

    fun registerTransition(id: String, payload: CloudTransitionPayload) {
        transitions[id] = payload
    }

    fun registerTextStyle(id: String, payload: CloudTextStylePayload) {
        textStyles[id] = payload
    }

    fun registerSticker(id: String, payload: CloudStickerPayload) {
        stickers[id] = payload
    }

    fun registerFontFile(key: String, absolutePath: String) {
        fontPaths[key] = absolutePath
    }

    fun getFilter(id: String?): CloudFilterPayload? = if (id.isNullOrBlank()) null else filters[id]
    fun getEffect(id: String?): CloudEffectPayload? = if (id.isNullOrBlank()) null else effects[id]
    fun getTransition(id: String?): CloudTransitionPayload? = if (id.isNullOrBlank()) null else transitions[id]
    fun getTextStyle(id: String?): CloudTextStylePayload? = if (id.isNullOrBlank()) null else textStyles[id]
    fun getSticker(id: String?): CloudStickerPayload? = if (id.isNullOrBlank()) null else stickers[id]
    fun getFontFilePath(key: String?): String? = if (key.isNullOrBlank()) null else fontPaths[key]

    fun clearAll() {
        filters.clear()
        effects.clear()
        transitions.clear()
        textStyles.clear()
        stickers.clear()
        fontPaths.clear()
    }
}

object TransitionEvaluator {

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t.coerceIn(0f, 1f)
        return 1f - inv * inv * inv
    }

    fun hasGeometricMotion(transitionId: String?): Boolean {
        if (transitionId.isNullOrBlank() || transitionId == "none") return false
        if (transitionId == "zoom" || transitionId == "slide_left") return true
        val cloud = CloudAssetRuntimeRegistry.getTransition(transitionId) ?: return false
        return kotlin.math.abs(cloud.startScale - cloud.endScale) > 0.01f ||
            kotlin.math.abs(cloud.offsetXStart) > 0.01f ||
            kotlin.math.abs(cloud.offsetYStart) > 0.01f ||
            kotlin.math.abs(cloud.rotationStartDeg) > 0.2f
    }

    fun evaluate(transitionId: String?, progress: Float): EvaluatedTransition {
        if (transitionId.isNullOrBlank() || transitionId == "none" || progress >= 1f) {
            return EvaluatedTransition()
        }
        val p = progress.coerceIn(0f, 1f)
        val eased = easeOutCubic(p)
        val inv = 1f - eased

        return when (transitionId) {
            "fade" -> EvaluatedTransition(
                clipAlphaMultiplier = p,
                overlayColorHex = "#000000",
                overlayAlpha = (1f - p).coerceIn(0f, 1f)
            )
            "flash" -> EvaluatedTransition(
                overlayColorHex = "#FFFFFF",
                overlayAlpha = ((1f - p) * 0.85f).coerceIn(0f, 1f)
            )
            "zoom" -> EvaluatedTransition(
                scaleMultiplier = 0.7f + 0.3f * p,
                clipAlphaMultiplier = p
            )
            "slide_left" -> EvaluatedTransition(
                offsetXFraction = (1f - p) * 0.6f
            )
            else -> {
                val cloud = CloudAssetRuntimeRegistry.getTransition(transitionId)
                    ?: return EvaluatedTransition()
                val bellAlpha = if (cloud.overlayPeakAlpha > 0f && !cloud.overlayColorHex.isNullOrBlank()) {
                    (sin(p * Math.PI).toFloat() * cloud.overlayPeakAlpha).coerceIn(0f, 1f)
                } else {
                    0f
                }
                EvaluatedTransition(
                    scaleMultiplier = (cloud.startScale + (cloud.endScale - cloud.startScale) * eased)
                        .coerceIn(0.2f, 3f),
                    offsetXFraction = cloud.offsetXStart * inv,
                    offsetYFraction = cloud.offsetYStart * inv,
                    rotationDegrees = cloud.rotationStartDeg * inv,
                    clipAlphaMultiplier = 1f,
                    overlayColorHex = cloud.overlayColorHex,
                    overlayAlpha = bellAlpha
                )
            }
        }
    }
}

object DefaultCloudAssetsSeed {
    private val json = Json { ignoreUnknownKeys = true }

    data class SeedEntry(
        val meta: CloudCreativeAsset,
        val bundleJson: String
    )

    val entries: List<SeedEntry> by lazy {
        listOf(
            // Text Styles (6)
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_text_neon_cyber",
                    type = CreativeAssetType.TEXT_STYLE.apiValue,
                    name = "Neon Cyber",
                    category = "viral",
                    badge = "NOVO",
                    accentHex = "#00D8F5",
                    previewColors = listOf("#051622", "#00D8F5"),
                    previewText = "NEON",
                    isPro = false,
                    version = 1,
                    sizeBytes = 190
                ),
                json.encodeToString(
                    CloudTextStylePayload(
                        fontFamily = "bold",
                        textColorHex = "#FFFFFF",
                        backgroundColorHex = "#99051622",
                        strokeColorHex = "#00D8F5",
                        shadowColorHex = "#00D8F5",
                        defaultFontSize = 28f,
                        animation = "zoom"
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_text_tiktok_viral",
                    type = CreativeAssetType.TEXT_STYLE.apiValue,
                    name = "TikTok Viral",
                    category = "viral",
                    badge = "VIRAL",
                    accentHex = "#FFE600",
                    previewColors = listOf("#111111", "#FFE600"),
                    previewText = "VIRAL",
                    isPro = false,
                    version = 1,
                    sizeBytes = 185
                ),
                json.encodeToString(
                    CloudTextStylePayload(
                        fontFamily = "bold",
                        textColorHex = "#111111",
                        backgroundColorHex = "#FFFFE600",
                        strokeColorHex = null,
                        shadowColorHex = "#66000000",
                        defaultFontSize = 26f,
                        animation = "zoom"
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_text_hacker_hud",
                    type = CreativeAssetType.TEXT_STYLE.apiValue,
                    name = "Hacker HUD",
                    category = "tech",
                    badge = "TECH",
                    accentHex = "#34D399",
                    previewColors = listOf("#041A12", "#10B981"),
                    previewText = "CODE",
                    isPro = false,
                    version = 1,
                    sizeBytes = 188
                ),
                json.encodeToString(
                    CloudTextStylePayload(
                        fontFamily = "mono",
                        textColorHex = "#34D399",
                        backgroundColorHex = "#CC041A12",
                        strokeColorHex = "#10B981",
                        shadowColorHex = "#10B981",
                        defaultFontSize = 23f,
                        animation = "fade"
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_text_pink_pop",
                    type = CreativeAssetType.TEXT_STYLE.apiValue,
                    name = "Pink Pop",
                    category = "aesthetic",
                    badge = "PRO",
                    accentHex = "#EC4899",
                    previewColors = listOf("#2B071E", "#EC4899"),
                    previewText = "POP",
                    isPro = true,
                    version = 1,
                    sizeBytes = 192
                ),
                json.encodeToString(
                    CloudTextStylePayload(
                        fontFamily = "bold",
                        textColorHex = "#FFFFFF",
                        backgroundColorHex = "#E6DB2777",
                        strokeColorHex = "#FDE047",
                        shadowColorHex = "#EC4899",
                        defaultFontSize = 28f,
                        animation = "zoom"
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_text_cinema_gold",
                    type = CreativeAssetType.TEXT_STYLE.apiValue,
                    name = "Cinema Gold",
                    category = "cinema",
                    badge = "PRO",
                    accentHex = "#F59E0B",
                    previewColors = listOf("#1C1404", "#F59E0B"),
                    previewText = "GOLD",
                    isPro = true,
                    version = 1,
                    sizeBytes = 190
                ),
                json.encodeToString(
                    CloudTextStylePayload(
                        fontFamily = "serif",
                        textColorHex = "#FDE68A",
                        backgroundColorHex = null,
                        strokeColorHex = "#92400E",
                        shadowColorHex = "#F59E0B",
                        defaultFontSize = 30f,
                        animation = "fade"
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_text_royal_violet",
                    type = CreativeAssetType.TEXT_STYLE.apiValue,
                    name = "Royal Violet",
                    category = "aesthetic",
                    badge = "PRO",
                    accentHex = "#8B5CF6",
                    previewColors = listOf("#190B2E", "#8B5CF6"),
                    previewText = "GLOW",
                    isPro = true,
                    version = 1,
                    sizeBytes = 194
                ),
                json.encodeToString(
                    CloudTextStylePayload(
                        fontFamily = "bold",
                        textColorHex = "#F5F3FF",
                        backgroundColorHex = "#B3190B2E",
                        strokeColorHex = "#A855F7",
                        shadowColorHex = "#8B5CF6",
                        defaultFontSize = 27f,
                        animation = "slide"
                    )
                )
            ),

            // Stickers (6)
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_sticker_live_rec",
                    type = CreativeAssetType.STICKER.apiValue,
                    name = "AO VIVO • REC",
                    category = "social",
                    badge = "NOVO",
                    accentHex = "#EF4444",
                    previewColors = listOf("#2B0B0E", "#EF4444"),
                    previewText = "AO VIVO",
                    isPro = false,
                    version = 1,
                    sizeBytes = 240
                ),
                json.encodeToString(
                    CloudStickerPayload(
                        kind = "graphic",
                        template = "live_badge",
                        text = "AO VIVO",
                        subText = "REC • HD",
                        textColorHex = "#FFFFFF",
                        bgColorHex = "#DC2626",
                        accentColorHex = "#FF5252",
                        positionX = 0.22f,
                        positionY = 0.14f,
                        scale = 0.34f,
                        durationUs = 3_500_000L,
                        animationIn = "fade_in"
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_sticker_neon_subscribe",
                    type = CreativeAssetType.STICKER.apiValue,
                    name = "Inscreva-se",
                    category = "social",
                    badge = "CTA",
                    accentHex = "#00D8F5",
                    previewColors = listOf("#06202B", "#00D8F5"),
                    previewText = "INSCREVA-SE",
                    isPro = false,
                    version = 1,
                    sizeBytes = 248
                ),
                json.encodeToString(
                    CloudStickerPayload(
                        kind = "graphic",
                        template = "subscribe_pill",
                        text = "INSCREVA-SE",
                        subText = "ATIVE O SININHO",
                        textColorHex = "#051319",
                        bgColorHex = "#00D8F5",
                        accentColorHex = "#6366F1",
                        positionX = 0.5f,
                        positionY = 0.78f,
                        scale = 0.44f,
                        durationUs = 3_000_000L,
                        animationIn = "zoom_in"
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_sticker_comic_boom",
                    type = CreativeAssetType.STICKER.apiValue,
                    name = "BOOM!",
                    category = "viral",
                    badge = "POP",
                    accentHex = "#FFE600",
                    previewColors = listOf("#2E1A04", "#F59E0B"),
                    previewText = "BOOM!",
                    isPro = false,
                    version = 1,
                    sizeBytes = 232
                ),
                json.encodeToString(
                    CloudStickerPayload(
                        kind = "graphic",
                        template = "starburst",
                        text = "BOOM!",
                        subText = null,
                        textColorHex = "#111111",
                        bgColorHex = "#FFE600",
                        accentColorHex = "#FF5252",
                        positionX = 0.5f,
                        positionY = 0.28f,
                        scale = 0.36f,
                        durationUs = 2_400_000L,
                        animationIn = "shake_in"
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_sticker_verified_pro",
                    type = CreativeAssetType.STICKER.apiValue,
                    name = "Verificado PRO",
                    category = "badges",
                    badge = "PRO",
                    accentHex = "#38BDF8",
                    previewColors = listOf("#072033", "#0EA5E9"),
                    previewText = "VERIFICADO",
                    isPro = true,
                    version = 1,
                    sizeBytes = 240
                ),
                json.encodeToString(
                    CloudStickerPayload(
                        kind = "graphic",
                        template = "verified_seal",
                        text = "VERIFICADO",
                        subText = "PRO",
                        textColorHex = "#FFFFFF",
                        bgColorHex = "#0284C7",
                        accentColorHex = "#00D8F5",
                        positionX = 0.78f,
                        positionY = 0.16f,
                        scale = 0.28f,
                        durationUs = 3_500_000L,
                        animationIn = "zoom_in"
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_sticker_neon_arrow",
                    type = CreativeAssetType.STICKER.apiValue,
                    name = "Olha Isso",
                    category = "viral",
                    badge = "PRO",
                    accentHex = "#22D3EE",
                    previewColors = listOf("#071A26", "#8B5CF6"),
                    previewText = "OLHA",
                    isPro = true,
                    version = 1,
                    sizeBytes = 236
                ),
                json.encodeToString(
                    CloudStickerPayload(
                        kind = "graphic",
                        template = "neon_arrow",
                        text = "OLHA ISSO",
                        subText = null,
                        textColorHex = "#FFFFFF",
                        bgColorHex = "#00D8F5",
                        accentColorHex = "#8B5CF6",
                        positionX = 0.5f,
                        positionY = 0.34f,
                        scale = 0.36f,
                        durationUs = 2_800_000L,
                        animationIn = "slide_right"
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_sticker_breaking_banner",
                    type = CreativeAssetType.STICKER.apiValue,
                    name = "Urgente",
                    category = "news",
                    badge = "PRO",
                    accentHex = "#F43F5E",
                    previewColors = listOf("#2A0710", "#E11D48"),
                    previewText = "URGENTE",
                    isPro = true,
                    version = 1,
                    sizeBytes = 244
                ),
                json.encodeToString(
                    CloudStickerPayload(
                        kind = "graphic",
                        template = "breaking_banner",
                        text = "URGENTE",
                        subText = "FPEDIT NEWS",
                        textColorHex = "#FFFFFF",
                        bgColorHex = "#E11D48",
                        accentColorHex = "#FFE600",
                        positionX = 0.5f,
                        positionY = 0.80f,
                        scale = 0.58f,
                        durationUs = 3_500_000L,
                        animationIn = "slide_up"
                    )
                )
            ),

            // Effects (5)
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_fx_bass_drop",
                    type = CreativeAssetType.EFFECT.apiValue,
                    name = "Bass Drop",
                    category = "beat",
                    badge = "BEAT",
                    accentHex = "#00D8F5",
                    previewColors = listOf("#06202B", "#00D8F5"),
                    previewText = "BASS",
                    isPro = false,
                    version = 1,
                    sizeBytes = 210
                ),
                json.encodeToString(
                    CloudEffectPayload(
                        shakeStrength = 0.85f,
                        shakeFreq = 31f,
                        zoomStrength = 0.16f,
                        zoomFreq = 3.2f,
                        strobeStrength = 0.18f,
                        strobeFreq = 2f,
                        neonStrength = 0.25f
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_fx_rgb_prism",
                    type = CreativeAssetType.EFFECT.apiValue,
                    name = "Prisma RGB",
                    category = "glitch",
                    badge = "VIRAL",
                    accentHex = "#F43F5E",
                    previewColors = listOf("#07202D", "#EC4899"),
                    previewText = "RGB",
                    isPro = false,
                    version = 1,
                    sizeBytes = 212
                ),
                json.encodeToString(
                    CloudEffectPayload(
                        shakeStrength = 0.25f,
                        shakeFreq = 42f,
                        zoomStrength = 0.05f,
                        zoomFreq = 2f,
                        glitchStrength = 0.92f,
                        neonStrength = 0.45f
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_fx_paparazzi",
                    type = CreativeAssetType.EFFECT.apiValue,
                    name = "Paparazzi",
                    category = "flash",
                    badge = "HYPE",
                    accentHex = "#F8FAFC",
                    previewColors = listOf("#1F2430", "#FFFFFF"),
                    previewText = "FLASH",
                    isPro = false,
                    version = 1,
                    sizeBytes = 210
                ),
                json.encodeToString(
                    CloudEffectPayload(
                        shakeStrength = 0.2f,
                        shakeFreq = 18f,
                        zoomStrength = 0.06f,
                        zoomFreq = 6f,
                        strobeStrength = 0.72f,
                        strobeFreq = 5.5f,
                        dreamyStrength = 0.25f
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_fx_retro_cam",
                    type = CreativeAssetType.EFFECT.apiValue,
                    name = "Retro Cam",
                    category = "vintage",
                    badge = "PRO",
                    accentHex = "#F59E0B",
                    previewColors = listOf("#291B07", "#F59E0B"),
                    previewText = "VHS",
                    isPro = true,
                    version = 1,
                    sizeBytes = 212
                ),
                json.encodeToString(
                    CloudEffectPayload(
                        shakeStrength = 0.15f,
                        shakeFreq = 7.5f,
                        zoomStrength = 0.02f,
                        zoomFreq = 1.5f,
                        glitchStrength = 0.35f,
                        vhsStrength = 0.95f,
                        dreamyStrength = 0.4f
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_fx_cyber_storm",
                    type = CreativeAssetType.EFFECT.apiValue,
                    name = "Cyber Storm",
                    category = "neon",
                    badge = "PRO",
                    accentHex = "#A855F7",
                    previewColors = listOf("#1A0A2E", "#00D8F5"),
                    previewText = "CYBER",
                    isPro = true,
                    version = 1,
                    sizeBytes = 214
                ),
                json.encodeToString(
                    CloudEffectPayload(
                        shakeStrength = 0.45f,
                        shakeFreq = 26f,
                        zoomStrength = 0.12f,
                        zoomFreq = 2.8f,
                        strobeStrength = 0.22f,
                        strobeFreq = 3.5f,
                        glitchStrength = 0.65f,
                        vhsStrength = 0.25f,
                        neonStrength = 1.0f
                    )
                )
            ),

            // Filters (5)
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_filter_teal_orange",
                    type = CreativeAssetType.FILTER.apiValue,
                    name = "Teal & Orange",
                    category = "cinema",
                    badge = "HIT",
                    accentHex = "#00D8F5",
                    previewColors = listOf("#0F4C5C", "#F97316"),
                    previewText = "T&O",
                    isPro = false,
                    version = 1,
                    sizeBytes = 160
                ),
                json.encodeToString(
                    CloudFilterPayload(
                        matrixRowMajor4x5 = listOf(
                            1.16f, 0.06f, -0.10f, 0f, 10f,
                            -0.02f, 1.02f, 0.04f, 0f, 2f,
                            -0.12f, 0.08f, 1.18f, 0f, -4f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_filter_kodak_gold",
                    type = CreativeAssetType.FILTER.apiValue,
                    name = "Kodak Gold",
                    category = "vintage",
                    badge = "FILM",
                    accentHex = "#FBBF24",
                    previewColors = listOf("#78350F", "#FCD34D"),
                    previewText = "200",
                    isPro = false,
                    version = 1,
                    sizeBytes = 160
                ),
                json.encodeToString(
                    CloudFilterPayload(
                        matrixRowMajor4x5 = listOf(
                            1.18f, 0.08f, 0f, 0f, 12f,
                            0.04f, 1.06f, 0.02f, 0f, 6f,
                            -0.04f, 0.04f, 0.84f, 0f, -4f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_filter_moody_matte",
                    type = CreativeAssetType.FILTER.apiValue,
                    name = "Moody Matte",
                    category = "cinema",
                    badge = "DARK",
                    accentHex = "#94A3B8",
                    previewColors = listOf("#1E293B", "#475569"),
                    previewText = "MATT",
                    isPro = false,
                    version = 1,
                    sizeBytes = 160
                ),
                json.encodeToString(
                    CloudFilterPayload(
                        matrixRowMajor4x5 = listOf(
                            0.88f, 0.06f, 0.04f, 0f, 14f,
                            0.04f, 0.90f, 0.04f, 0f, 14f,
                            0.04f, 0.06f, 0.92f, 0f, 16f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_filter_cyber_tokyo",
                    type = CreativeAssetType.FILTER.apiValue,
                    name = "Cyber Tokyo",
                    category = "neon",
                    badge = "PRO",
                    accentHex = "#EC4899",
                    previewColors = listOf("#0891B2", "#DB2777"),
                    previewText = "TYO",
                    isPro = true,
                    version = 1,
                    sizeBytes = 160
                ),
                json.encodeToString(
                    CloudFilterPayload(
                        matrixRowMajor4x5 = listOf(
                            1.18f, -0.06f, 0.14f, 0f, 6f,
                            -0.08f, 0.94f, 0.12f, 0f, -2f,
                            0.10f, 0.12f, 1.28f, 0f, 12f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_filter_clean_influencer",
                    type = CreativeAssetType.FILTER.apiValue,
                    name = "Clean Glow",
                    category = "portrait",
                    badge = "PRO",
                    accentHex = "#38BDF8",
                    previewColors = listOf("#FDE68A", "#38BDF8"),
                    previewText = "GLOW",
                    isPro = true,
                    version = 1,
                    sizeBytes = 160
                ),
                json.encodeToString(
                    CloudFilterPayload(
                        matrixRowMajor4x5 = listOf(
                            1.08f, 0.02f, 0.02f, 0f, 10f,
                            0.02f, 1.08f, 0.02f, 0f, 10f,
                            0.02f, 0.02f, 1.10f, 0f, 12f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            ),

            // Transitions (4)
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_trans_zoom_punch",
                    type = CreativeAssetType.TRANSITION.apiValue,
                    name = "Zoom Punch",
                    category = "dinâmico",
                    badge = "VIRAL",
                    accentHex = "#00D8F5",
                    previewColors = listOf("#051D29", "#00D8F5"),
                    previewText = "ZOOM",
                    isPro = false,
                    version = 1,
                    sizeBytes = 195
                ),
                json.encodeToString(
                    CloudTransitionPayload(
                        kind = "zoom_punch",
                        defaultDurationUs = 450_000L,
                        startScale = 1.55f,
                        endScale = 1.0f,
                        overlayColorHex = "#FFFFFF",
                        overlayPeakAlpha = 0.25f
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_trans_whip_right",
                    type = CreativeAssetType.TRANSITION.apiValue,
                    name = "Whip Pan",
                    category = "dinâmico",
                    badge = "FAST",
                    accentHex = "#38BDF8",
                    previewColors = listOf("#0B1F3A", "#38BDF8"),
                    previewText = "WHIP",
                    isPro = false,
                    version = 1,
                    sizeBytes = 195
                ),
                json.encodeToString(
                    CloudTransitionPayload(
                        kind = "whip_pan",
                        defaultDurationUs = 400_000L,
                        startScale = 1.18f,
                        endScale = 1.0f,
                        offsetXStart = -0.75f,
                        rotationStartDeg = -4f,
                        overlayColorHex = "#00D8F5",
                        overlayPeakAlpha = 0.16f
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_trans_light_leak",
                    type = CreativeAssetType.TRANSITION.apiValue,
                    name = "Light Leak",
                    category = "cinema",
                    badge = "PRO",
                    accentHex = "#FB923C",
                    previewColors = listOf("#7C2D12", "#FDBA74"),
                    previewText = "LEAK",
                    isPro = true,
                    version = 1,
                    sizeBytes = 195
                ),
                json.encodeToString(
                    CloudTransitionPayload(
                        kind = "light_leak",
                        defaultDurationUs = 700_000L,
                        startScale = 1.05f,
                        endScale = 1.0f,
                        overlayColorHex = "#FF9F43",
                        overlayPeakAlpha = 0.78f
                    )
                )
            ),
            SeedEntry(
                CloudCreativeAsset(
                    id = "cloud_trans_spin_whirl",
                    type = CreativeAssetType.TRANSITION.apiValue,
                    name = "Spin Whirl",
                    category = "dinâmico",
                    badge = "PRO",
                    accentHex = "#A855F7",
                    previewColors = listOf("#1E1035", "#A855F7"),
                    previewText = "SPIN",
                    isPro = true,
                    version = 1,
                    sizeBytes = 195
                ),
                json.encodeToString(
                    CloudTransitionPayload(
                        kind = "spin_whirl",
                        defaultDurationUs = 550_000L,
                        startScale = 0.62f,
                        endScale = 1.0f,
                        rotationStartDeg = -28f,
                        overlayColorHex = "#8B5CF6",
                        overlayPeakAlpha = 0.28f
                    )
                )
            )
        )
    }

    val catalog: List<CloudCreativeAsset>
        get() = entries.map { it.meta }

    fun bundleJsonFor(assetId: String): String? =
        entries.firstOrNull { it.meta.id == assetId }?.bundleJson
}
