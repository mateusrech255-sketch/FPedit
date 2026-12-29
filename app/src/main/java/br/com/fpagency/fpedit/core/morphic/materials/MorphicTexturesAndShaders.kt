package br.com.fpagency.fpedit.core.morphic.materials

import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Cache de microtexturas procedurais. Cada tile (64×64, ~16 KB) é gerado uma única vez por processo e
 * compartilhado por todas as superfícies — nenhuma alocação por quadro, nenhum recurso de arquivo.
 * Geração é determinística (hash inteiro), sem `Random`: mesma imagem em todo aparelho.
 */
internal object MorphicTextureCache {
    private const val SIZE = 64
    private val tiles = arrayOfNulls<ImageBitmap>(MorphicTexture.entries.size * 2)

    @Synchronized
    fun tile(texture: MorphicTexture, lightSpecks: Boolean): ImageBitmap? {
        if (texture == MorphicTexture.None) return null
        val slot = texture.ordinal * 2 + if (lightSpecks) 1 else 0
        tiles[slot]?.let { return it }
        return generate(texture, lightSpecks).also { tiles[slot] = it }
    }

    /** Índice de pixel → alpha (0..255) do padrão. Exposto para testes. */
    internal fun alphaAt(texture: MorphicTexture, x: Int, y: Int): Int = when (texture) {
        MorphicTexture.None -> 0
        MorphicTexture.Grain -> hash(x, y, 17) and 0xFF
        MorphicTexture.Weave -> {
            val cell = ((x / 8) + (y / 8)) and 1
            val u = x and 7
            val v = y and 7
            val a = if (cell == 0) (u + v) * 16 else (7 - u + v) * 16
            a.coerceIn(0, 255)
        }
        MorphicTexture.Brushed -> {
            val row = hash(0, y, 31) and 0xFF
            val jitter = hash(x, y, 7) and 0xFF
            ((row * 3 + jitter) / 4).coerceIn(0, 255)
        }
    }

    private fun generate(texture: MorphicTexture, lightSpecks: Boolean): ImageBitmap {
        val pixels = IntArray(SIZE * SIZE)
        val rgb = if (lightSpecks) 0x00FFFFFF else 0x00000000
        for (y in 0 until SIZE) {
            for (x in 0 until SIZE) {
                pixels[y * SIZE + x] = (alphaAt(texture, x, y) shl 24) or rgb
            }
        }
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        return bmp.asImageBitmap()
    }

    private fun hash(x: Int, y: Int, seed: Int): Int {
        var h = x * 374761393 + y * 668265263 + seed * 2147483647
        h = (h xor (h ushr 13)) * 1274126177
        return h xor (h ushr 16)
    }
}

/**
 * Shader AGSL "Satin" (API 33+): reflexo anisotrópico + grão em uma única passada de GPU, substituindo as
 * camadas de brilho e microtextura do caminho de fallback (Compose puro). Somente no nível Ultra.
 *
 * Falhas de compilação são capturadas: a primeira falha desativa o shader para o processo inteiro
 * e o caminho de fallback assume (nenhum crash, nenhuma tentativa repetida).
 */
internal object MorphicShaders {
    const val SATIN_AGSL = """
uniform float2 resolution;
uniform float2 lightDir;
uniform float phase;
uniform half4 sheenColor;
uniform float rough;
uniform float aniso;
uniform float grain;

float hash21(float2 p) {
    return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453);
}

half4 main(float2 fc) {
    float2 uv = fc / resolution;
    float s = dot(uv - float2(0.5), lightDir) + phase;
    float w = mix(0.07, 0.30, rough);
    float band = exp(-(s * s) / (2.0 * w * w));
    float2 tangent = float2(-lightDir.y, lightDir.x);
    float streak = 0.5 + 0.5 * sin(dot(fc, tangent) * 0.35 + hash21(floor(fc * 0.05)) * 6.28);
    band *= mix(1.0, 0.65 + 0.35 * streak, aniso);
    float g = (hash21(fc) - 0.5) * grain;
    float a = clamp(sheenColor.a * band + g, 0.0, 1.0);
    return half4(half3(sheenColor.rgb * a), half(a));
}
"""

    @Volatile
    private var failed = false

    val isAvailable: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !failed

    /** Registra falha de compilação: desativa o shader no processo e mantém o fallback. */
    fun markFailed(t: Throwable) {
        failed = true
        Log.w("FPMorphic", "AGSL Satin indisponível; usando fallback Compose.", t)
    }
}
