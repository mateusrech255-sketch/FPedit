package br.com.fpagency.fpedit.feature.editor.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.text.font.FontFamily
import android.graphics.Typeface
import br.com.fpagency.fpedit.domain.assets.CloudAssetRuntimeRegistry
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundPreset
import br.com.fpagency.fpedit.domain.model.ImageAdjustments
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.pow

enum class VideoFilterPreset(val id: String, val label: String) {
    NONE("none", "Original"),
    BW("bw", "P&B"),
    SEPIA("sepia", "Sépia"),
    VIVID("vivid", "Vívido"),
    WARM("warm", "Quente"),
    COOL("cool", "Frio"),
    VINTAGE("vintage", "Vintage"),
    CINEMA("cinema", "Cinema")
}

enum class VideoTransitionPreset(val id: String, val label: String) {
    NONE("none", "Nenhuma"),
    FADE("fade", "Fade"),
    FLASH("flash", "Flash"),
    ZOOM("zoom", "Zoom"),
    SLIDE_LEFT("slide_left", "Deslizar")
}

fun getComposeColorMatrixForFilter(filterId: String?): ColorMatrix? {
    return when (filterId) {
        "bw" -> ColorMatrix().apply { setToSaturation(0f) }
        "sepia" -> ColorMatrix(
            floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        "vivid" -> ColorMatrix(
            floatArrayOf(
                1.25f, -0.10f, -0.10f, 0f, 5f,
                -0.10f, 1.25f, -0.10f, 0f, 5f,
                -0.10f, -0.10f, 1.25f, 0f, 5f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        "warm" -> ColorMatrix(
            floatArrayOf(
                1.14f, 0f, 0f, 0f, 8f,
                0f, 1.04f, 0f, 0f, 2f,
                0f, 0f, 0.86f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        "cool" -> ColorMatrix(
            floatArrayOf(
                0.88f, 0f, 0f, 0f, -5f,
                0f, 1.02f, 0f, 0f, 2f,
                0f, 0f, 1.18f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        "vintage" -> ColorMatrix(
            floatArrayOf(
                0.90f, 0.12f, 0.05f, 0f, 12f,
                0.05f, 0.88f, 0.08f, 0f, 8f,
                0.02f, 0.06f, 0.74f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        "cinema" -> ColorMatrix(
            floatArrayOf(
                1.18f, -0.05f, -0.05f, 0f, -12f,
                -0.05f, 1.16f, -0.05f, 0f, -10f,
                -0.02f, -0.02f, 1.22f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        else -> CloudAssetRuntimeRegistry.getFilter(filterId)?.toComposeColorMatrixValues()?.let { ColorMatrix(it) }
    }
}

fun buildColorMatrixForAdjustments(adj: ImageAdjustments): AndroidColorMatrix? {
    if (adj.isDefault()) return null
    val result = AndroidColorMatrix()

    // Exposição + Brilho + Destaques/Sombras aproximados para fallback
    val exposureScale = 2f.pow((adj.exposure / 50f) * 1.15f)
    val brightOffset = (adj.brightness / 50f) * 70f +
        (adj.shadows / 50f) * 14f +
        (adj.highlights / 50f) * 14f +
        (adj.whites / 50f) * 12f +
        (adj.blacks / 50f) * 12f

    // Contraste + Fade
    val c = (1f + (adj.contrast / 50f) * 0.65f) * (1f - (adj.fade / 100f) * 0.18f)
    val cTranslate = (1f - c) * 127.5f + (adj.fade / 100f) * 35f

    // Temperatura & Matiz
    val tempNorm = adj.temperature / 50f
    val tintNorm = adj.tint / 50f
    val rShift = (tempNorm * 0.16f + tintNorm * 0.07f) * 255f
    val gShift = (tempNorm * 0.02f - tintNorm * 0.14f) * 255f
    val bShift = (-tempNorm * 0.16f + tintNorm * 0.07f) * 255f

    val toneScale = exposureScale * c
    val toneMatrix = AndroidColorMatrix(
        floatArrayOf(
            toneScale, 0f, 0f, 0f, brightOffset * c + cTranslate + rShift,
            0f, toneScale, 0f, 0f, brightOffset * c + cTranslate + gShift,
            0f, 0f, toneScale, 0f, brightOffset * c + cTranslate + bShift,
            0f, 0f, 0f, 1f, 0f
        )
    )
    result.postConcat(toneMatrix)

    val sat = (1f + adj.saturation / 50f).coerceIn(0f, 2.2f)
    if (abs(sat - 1f) > 0.01f) {
        val satMatrix = AndroidColorMatrix().apply { setSaturation(sat) }
        result.postConcat(satMatrix)
    }

    return result
}

private const val IMAGE_ADJUSTMENTS_AGSL = """
    uniform shader uContent;
    uniform float2 uResolution;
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

    float3 sampleUnpremul(float2 p) {
        half4 c = uContent.eval(p);
        float a = float(c.a);
        return (a > 0.001) ? clamp(float3(c.rgb) / a, 0.0, 1.0) : float3(0.0);
    }

    half4 main(float2 fragCoord) {
        half4 raw = uContent.eval(fragCoord);
        float alpha = float(raw.a);
        if (alpha <= 0.001) {
            return raw;
        }
        float3 rgb = clamp(float3(raw.rgb) / alpha, 0.0, 1.0);

        if (uSharpen > 0.001 || abs(uClarity) > 0.001) {
            float3 n = sampleUnpremul(fragCoord + float2(0.0, -1.0));
            float3 s = sampleUnpremul(fragCoord + float2(0.0, 1.0));
            float3 e = sampleUnpremul(fragCoord + float2(1.0, 0.0));
            float3 w = sampleUnpremul(fragCoord + float2(-1.0, 0.0));
            float3 blur4 = 0.25 * (n + s + e + w);
            rgb += (rgb - blur4) * (uSharpen * 1.85);

            if (abs(uClarity) > 0.001) {
                float3 c1 = sampleUnpremul(fragCoord + float2(2.5, 2.5));
                float3 c2 = sampleUnpremul(fragCoord + float2(-2.5, 2.5));
                float3 c3 = sampleUnpremul(fragCoord + float2(2.5, -2.5));
                float3 c4 = sampleUnpremul(fragCoord + float2(-2.5, -2.5));
                float3 wideBlur = 0.25 * (c1 + c2 + c3 + c4);
                float lumaC = dot(rgb, float3(0.299, 0.587, 0.114));
                float midMask = clamp(1.0 - abs(lumaC - 0.5) * 1.6, 0.0, 1.0);
                rgb += (rgb - wideBlur) * (uClarity * 0.90 * midMask);
            }
            rgb = clamp(rgb, 0.0, 1.0);
        }

        if (abs(uExposure) > 0.001) {
            rgb *= exp2(uExposure * 1.15);
        }
        rgb += uBrightness * 0.28;

        float luma = dot(clamp(rgb, 0.0, 1.0), float3(0.299, 0.587, 0.114));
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
        float satLuma = dot(rgb, float3(0.299, 0.587, 0.114));
        rgb = mix(float3(satLuma), rgb, clamp(1.0 + uSaturation, 0.0, 2.2));

        if (uFade > 0.001) {
            rgb = mix(rgb, rgb * 0.82 + float3(0.14), uFade * 0.85);
        }

        if (abs(uVignette) > 0.001) {
            float2 safeRes = max(uResolution, float2(1.0));
            float2 uv = fragCoord / safeRes;
            float dist = length(uv - float2(0.5)) * 1.41421356;
            float vMask = smoothstep(0.35, 1.15, dist);
            if (uVignette > 0.0) {
                rgb *= (1.0 - vMask * uVignette * 0.78);
            } else {
                rgb = mix(rgb, float3(1.0), vMask * (-uVignette) * 0.65);
            }
        }

        if (uGrain > 0.001) {
            float noise = fract(sin(dot(fragCoord + float2(uTimeSeed, uTimeSeed * 1.37), float2(12.9898, 78.233))) * 43758.5453) - 0.5;
            rgb += noise * (uGrain * 0.22);
        }

        rgb = clamp(rgb, 0.0, 1.0);
        return half4(rgb.r * alpha, rgb.g * alpha, rgb.b * alpha, alpha);
    }
"""

private val cachedAdjustmentsShader = object : ThreadLocal<RuntimeShader>() {
    override fun initialValue(): RuntimeShader? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(IMAGE_ADJUSTMENTS_AGSL) }.getOrNull()
        } else {
            null
        }
    }
}

fun createCombinedVideoRenderEffect(
    filterColorMatrix: ColorMatrix?,
    adjustments: ImageAdjustments,
    widthPx: Float,
    heightPx: Float,
    timeSeed: Float = 0f
): RenderEffect? {
    val filterEffect = filterColorMatrix?.let {
        RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(it.values))
    }
    if (adjustments.isDefault()) {
        return filterEffect
    }

    val adjustEffect: RenderEffect? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        try {
            val shader = (cachedAdjustmentsShader.get() ?: RuntimeShader(IMAGE_ADJUSTMENTS_AGSL).also {
                cachedAdjustmentsShader.set(it)
            }).apply {
                setFloatUniform("uResolution", widthPx.coerceAtLeast(1f), heightPx.coerceAtLeast(1f))
                setFloatUniform("uBrightness", adjustments.brightness / 50f)
                setFloatUniform("uContrast", adjustments.contrast / 50f)
                setFloatUniform("uSaturation", adjustments.saturation / 50f)
                setFloatUniform("uExposure", adjustments.exposure / 50f)
                setFloatUniform("uSharpen", adjustments.sharpen / 100f)
                setFloatUniform("uClarity", adjustments.clarity / 50f)
                setFloatUniform("uHighlights", adjustments.highlights / 50f)
                setFloatUniform("uShadows", adjustments.shadows / 50f)
                setFloatUniform("uWhites", adjustments.whites / 50f)
                setFloatUniform("uBlacks", adjustments.blacks / 50f)
                setFloatUniform("uTemperature", adjustments.temperature / 50f)
                setFloatUniform("uTint", adjustments.tint / 50f)
                setFloatUniform("uFade", adjustments.fade / 100f)
                setFloatUniform("uVignette", adjustments.vignette / 50f)
                setFloatUniform("uGrain", adjustments.grain / 100f)
                setFloatUniform("uTimeSeed", timeSeed)
            }
            RenderEffect.createRuntimeShaderEffect(shader, "uContent")
        } catch (_: Exception) {
            buildColorMatrixForAdjustments(adjustments)?.let {
                RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(it))
            }
        }
    } else {
        buildColorMatrixForAdjustments(adjustments)?.let {
            RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(it))
        }
    }

    return when {
        adjustEffect != null && filterEffect != null ->
            RenderEffect.createChainEffect(adjustEffect, filterEffect)
        adjustEffect != null -> adjustEffect
        else -> filterEffect
    }
}

fun parseComposeColor(hex: String, fallback: Color = Color.White): Color {
    return try {
        Color(AndroidColor.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

private val cloudFontFamilyCache = ConcurrentHashMap<String, FontFamily>()

fun parseComposeFontFamily(fontKey: String): FontFamily {
    val customPath = CloudAssetRuntimeRegistry.getFontFilePath(fontKey)
    if (!customPath.isNullOrBlank()) {
        cloudFontFamilyCache[customPath]?.let { return it }
        val loaded = runCatching {
            val file = File(customPath)
            if (file.exists()) FontFamily(Typeface.createFromFile(file)) else null
        }.getOrNull()
        if (loaded != null) {
            cloudFontFamilyCache[customPath] = loaded
            return loaded
        }
    }
    return when (fontKey) {
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        "cursive" -> FontFamily.Cursive
        else -> FontFamily.SansSerif
    }
}

@Composable
fun CanvasBackgroundPresetBox(
    preset: CanvasBackgroundPreset,
    modifier: Modifier = Modifier
) {
    val colors = remember(preset.id) {
        preset.colors.map { parseComposeColor(it, Color(0xFF1A1A22)) }
    }
    val brush = remember(colors) {
        if (colors.size >= 2) {
            Brush.linearGradient(colors)
        } else {
            Brush.linearGradient(listOf(colors.firstOrNull() ?: Color.Black, Color.Black))
        }
    }
    Box(modifier = modifier.background(brush)) {
        when (preset.pattern) {
            "grid" -> {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val step = (size.minDimension / 6f).coerceAtLeast(12f)
                    val lineColor = Color.White.copy(alpha = 0.12f)
                    var x = 0f
                    while (x <= size.width) {
                        drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                        x += step
                    }
                    var y = 0f
                    while (y <= size.height) {
                        drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                        y += step
                    }
                }
            }
            "dots" -> {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val step = (size.minDimension / 5f).coerceAtLeast(14f)
                    val dotColor = Color.White.copy(alpha = 0.18f)
                    val radius = (step * 0.14f).coerceAtLeast(2f)
                    var y = step / 2f
                    while (y < size.height) {
                        var x = step / 2f
                        while (x < size.width) {
                            drawCircle(dotColor, radius = radius, center = Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }
            }
        }
    }
}

fun createPresetBackgroundBitmap(
    preset: CanvasBackgroundPreset,
    width: Int,
    height: Int
): Bitmap {
    val safeW = width.coerceAtLeast(16)
    val safeH = height.coerceAtLeast(16)
    val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val intColors = preset.colors.map { hex ->
        try {
            AndroidColor.parseColor(hex)
        } catch (_: Exception) {
            AndroidColor.BLACK
        }
    }.toIntArray()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    if (intColors.size >= 2) {
        paint.shader = LinearGradient(
            0f, 0f, safeW.toFloat(), safeH.toFloat(),
            intColors, null, Shader.TileMode.CLAMP
        )
    } else {
        paint.color = intColors.firstOrNull() ?: AndroidColor.BLACK
    }
    canvas.drawRect(0f, 0f, safeW.toFloat(), safeH.toFloat(), paint)

    val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    when (preset.pattern) {
        "grid" -> {
            overlayPaint.color = AndroidColor.argb(34, 255, 255, 255)
            overlayPaint.strokeWidth = (minOf(safeW, safeH) / 240f).coerceAtLeast(1.5f)
            val step = (minOf(safeW, safeH) / 6f).coerceAtLeast(24f)
            var x = 0f
            while (x <= safeW) {
                canvas.drawLine(x, 0f, x, safeH.toFloat(), overlayPaint)
                x += step
            }
            var y = 0f
            while (y <= safeH) {
                canvas.drawLine(0f, y, safeW.toFloat(), y, overlayPaint)
                y += step
            }
        }
        "dots" -> {
            overlayPaint.color = AndroidColor.argb(46, 255, 255, 255)
            val step = (minOf(safeW, safeH) / 5f).coerceAtLeast(28f)
            val radius = (step * 0.14f).coerceAtLeast(3f)
            var y = step / 2f
            while (y < safeH) {
                var x = step / 2f
                while (x < safeW) {
                    canvas.drawCircle(x, y, radius, overlayPaint)
                    x += step
                }
                y += step
            }
        }
    }
    return bitmap
}
