package br.com.fpagency.fpedit.core.morphic.materials

import android.annotation.SuppressLint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.morphic.interaction.MorphicPressState
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicInteractionTokens
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val TEXTURE_MAX_ALPHA = 0.10f

/**
 * Aplica um material Morphic: sombra (quando o nível permite), preenchimento em gradiente, iluminação
 * direcional (reflexo anisotrópico), microtextura, compressão de toque e borda inteligente — tudo em um único
 * nó de desenho, sem alocação por quadro. O conteúdo é desenhado por cima; quem precisa recortar o conteúdo
 * deve aplicar `clip(style.shape)` em seguida.
 *
 * [press] é lido **na fase de desenho**: a resposta ao toque nunca causa recomposição.
 */
fun Modifier.morphicSurface(style: MorphicSurfaceStyle, press: MorphicPressState? = null): Modifier {
    var m: Modifier = this
    val shadow = style.shadowDp
    if (shadow.value > 0f) {
        m = m.shadow(
            elevation = shadow,
            shape = style.shape,
            clip = false,
            ambientColor = style.shadowAmbient,
            spotColor = style.shadowSpot,
        )
    }
    return m.then(MorphicSurfaceElement(style, press))
}

private data class MorphicSurfaceElement(
    val style: MorphicSurfaceStyle,
    val press: MorphicPressState?,
) : ModifierNodeElement<MorphicSurfaceNode>() {
    override fun create() = MorphicSurfaceNode(style, press)
    override fun update(node: MorphicSurfaceNode) {
        node.update(style, press)
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "morphicSurface"
        properties["material"] = style.material.id
    }
}

private class MorphicSurfaceNode(
    private var style: MorphicSurfaceStyle,
    private var press: MorphicPressState?,
) : Modifier.Node(), DrawModifierNode {

    private var builtStyle: MorphicSurfaceStyle? = null
    private var builtSize = Size.Unspecified
    private var builtDirection = LayoutDirection.Ltr

    private var outline: Outline? = null
    private var fill: Brush? = null
    private var sheenBrush: Brush? = null
    private var textureBrush: Brush? = null
    private var edgeBrush: Brush? = null
    private var agsl: MorphicAgslLayer? = null

    fun update(newStyle: MorphicSurfaceStyle, newPress: MorphicPressState?) {
        val changed = newStyle != style || newPress !== press
        style = newStyle
        press = newPress
        if (changed) invalidateDraw()
    }

    override fun onDetach() {
        agsl = null
        builtStyle = null
    }

    @SuppressLint("NewApi")
    override fun ContentDrawScope.draw() {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) {
            drawContent()
            return
        }
        if (builtStyle != style || builtSize != size || builtDirection != layoutDirection) {
            rebuild(w, h)
        }
        val s = style
        val o = outline!!
        val p = press?.progress ?: 0f

        drawOutline(o, fill!!, alpha = s.material.opacity)

        val layer = agsl
        if (layer != null) {
            layer.draw(this, o, p)
        } else {
            sheenBrush?.let { drawOutline(o, it, alpha = (1f - 0.6f * p).coerceIn(0f, 1f)) }
            textureBrush?.let {
                drawOutline(o, it, alpha = s.material.textureIntensity * s.material.intensity * TEXTURE_MAX_ALPHA)
            }
        }

        if (p > 0.001f) {
            drawOutline(
                o, SolidColor(Color.Black),
                alpha = MorphicInteractionTokens.pressShade * p * (0.5f + 0.5f * s.material.depth),
            )
        }
        edgeBrush?.let { drawOutline(o, it, style = Stroke(width = 1.dp.toPx())) }
        if (s.outlineWidth.value > 0f && s.outline.alpha > 0f) {
            drawOutline(o, SolidColor(s.outline), style = Stroke(width = s.outlineWidth.toPx()))
        }
        drawContent()
    }

    @SuppressLint("NewApi")
    private fun ContentDrawScope.rebuild(w: Float, h: Float) {
        val s = style
        builtStyle = s
        builtSize = size
        builtDirection = layoutDirection
        outline = s.shape.createOutline(size, layoutDirection, this)

        fill = if (s.aurora != null) {
            Brush.linearGradient(listOf(s.aurora, s.top, s.bottom), start = Offset.Zero, end = Offset(w, h))
        } else {
            Brush.verticalGradient(listOf(s.top, s.bottom), startY = 0f, endY = h)
        }

        val rad = Math.toRadians(s.material.lightAngleDeg.toDouble())
        val dx = cos(rad).toFloat()
        val dy = sin(rad).toFloat()

        val useAgsl = s.features.runtimeShader && !s.highContrast &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && MorphicShaders.isAvailable
        if (useAgsl) {
            if (agsl == null) agsl = MorphicAgslLayer.create()
        } else {
            agsl = null
        }
        val layer = agsl
        if (layer != null) {
            layer.configure(w, h, dx, dy, s)
            sheenBrush = null
            textureBrush = null
        } else {
            sheenBrush = if (s.sheen.alpha > 0f) buildSheen(w, h, dx, dy, s) else null
            textureBrush = if (s.textureEnabled) {
                MorphicTextureCache.tile(s.material.texture, s.lightTexture)?.let {
                    ShaderBrush(ImageShader(it, TileMode.Repeated, TileMode.Repeated))
                }
            } else null
        }

        edgeBrush = if (s.edgeLight.alpha > 0f || s.edgeShade.alpha > 0f) {
            Brush.verticalGradient(
                listOf(s.edgeLight, s.edgeLight.copy(alpha = s.edgeLight.alpha * 0.12f), s.edgeShade),
                startY = 0f, endY = h,
            )
        } else null
    }

    private fun buildSheen(w: Float, h: Float, dx: Float, dy: Float, s: MorphicSurfaceStyle): Brush {
        val length = abs(dx) * w + abs(dy) * h
        val cx = w / 2f
        val cy = h / 2f
        val start = Offset(cx - dx * length / 2f, cy - dy * length / 2f)
        val end = Offset(cx + dx * length / 2f, cy + dy * length / 2f)
        val rough = s.material.roughness
        val aniso = s.material.anisotropy
        val spread = (0.10f + 0.25f * rough) * (1f - 0.4f * aniso)
        val center = 0.28f
        val clear = s.sheen.copy(alpha = 0f)
        return Brush.linearGradient(
            colorStops = arrayOf(
                0f to clear,
                (center - spread).coerceAtLeast(0.001f) to clear,
                center to s.sheen,
                (center + spread).coerceAtMost(0.999f) to clear,
                1f to clear,
            ),
            start = start,
            end = end,
        )
    }
}

/** Camada AGSL isolada (API 33+) para que a verificação de classes em API 31/32 nunca toque `RuntimeShader`. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class MorphicAgslLayer private constructor(private val shader: RuntimeShader) {
    private val brush = ShaderBrush(shader)

    fun configure(w: Float, h: Float, dx: Float, dy: Float, s: MorphicSurfaceStyle) {
        shader.setFloatUniform("resolution", w, h)
        shader.setFloatUniform("lightDir", dx, dy)
        shader.setFloatUniform("phase", -0.22f)
        shader.setFloatUniform(
            "sheenColor",
            s.sheen.red, s.sheen.green, s.sheen.blue, (s.sheen.alpha * 1.25f).coerceAtMost(0.4f),
        )
        shader.setFloatUniform("rough", s.material.roughness)
        shader.setFloatUniform("aniso", s.material.anisotropy)
        shader.setFloatUniform("grain", s.material.textureIntensity * s.material.intensity * 0.10f)
    }

    fun draw(scope: ContentDrawScope, outline: Outline, press: Float) {
        shader.setFloatUniform("phase", -0.22f + 0.10f * press)
        scope.drawOutline(outline, brush, alpha = (1f - 0.5f * press).coerceIn(0f, 1f))
    }

    companion object {
        fun create(): MorphicAgslLayer? = try {
            MorphicAgslLayer(RuntimeShader(MorphicShaders.SATIN_AGSL))
        } catch (t: Throwable) {
            MorphicShaders.markFailed(t)
            null
        }
    }
}
