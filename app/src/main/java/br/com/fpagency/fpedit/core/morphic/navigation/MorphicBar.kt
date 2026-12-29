package br.com.fpagency.fpedit.core.morphic.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.morphic.components.MorphicBadge
import br.com.fpagency.fpedit.core.morphic.components.MorphicGestureHandle
import br.com.fpagency.fpedit.core.morphic.components.MorphicSurface
import br.com.fpagency.fpedit.core.morphic.components.rememberMorphicSurfaceStyle
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.interaction.morphicFocusRing
import br.com.fpagency.fpedit.core.morphic.interaction.morphicPressDeform
import br.com.fpagency.fpedit.core.morphic.interaction.morphicSelectable
import br.com.fpagency.fpedit.core.morphic.interaction.rememberMorphicPressState
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterial
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.materials.MorphicSurfaceStyle
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicHaptics
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicMotion
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicQuality
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicWindow
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicAccessibilityTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicMotionTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPhysicsTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicTypographyTokens
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// ───────────────────────────── Modelo público ─────────────────────────────

sealed interface MorphicBarBadge {
    data object None : MorphicBarBadge
    data object Dot : MorphicBarBadge
    data class Count(val value: Int) : MorphicBarBadge
}

/** Item da barra. [key] deve ser estável (identidade do destino), [label] é sempre visível (acessibilidade). */
@Immutable
data class MorphicBarItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val badge: MorphicBarBadge = MorphicBarBadge.None,
)

/** [Auto]: ancorada em janelas compactas e flutuante em Medium/Expanded (geometria adaptativa). */
enum class MorphicBarStyle { Auto, Docked, Floating }

// ───────────────────────────── Estado de medição ─────────────────────────────

/**
 * Posições dos itens em coordenadas de raiz (px). Escrita na fase de layout, lida na fase de desenho:
 * mudanças invalidam somente o desenho, nunca a composição.
 */
@Stable
internal class MorphicItemBounds(val count: Int) {
    private val lefts = FloatArray(count)
    private val widths = FloatArray(count)
    private val placed = BooleanArray(count)
    var itemTop = 0f; private set
    var itemHeight = 0f; private set
    var barLeft = 0f; private set
    var barWidth = 0f; private set
    var revision by mutableIntStateOf(0)
        private set

    fun setItem(i: Int, rootX: Float, rootY: Float, w: Float, h: Float) {
        if (i !in 0 until count) return
        if (lefts[i] != rootX || widths[i] != w || !placed[i] || itemTop != rootY || itemHeight != h) {
            lefts[i] = rootX; widths[i] = w; placed[i] = true; itemTop = rootY; itemHeight = h
            revision++
        }
    }

    fun setBar(rootX: Float, w: Float) {
        if (barLeft != rootX || barWidth != w) {
            barLeft = rootX; barWidth = w; revision++
        }
    }

    val isReady: Boolean get() = count > 0 && barWidth > 0f && placed.all { it }

    fun left(i: Int) = lefts[i] - barLeft
    fun width(i: Int) = widths[i]
    fun center(i: Int) = lefts[i] - barLeft + widths[i] / 2f

    /** Preenche [out] com centros em coordenadas da barra (sem alocar). */
    fun fillCenters(out: FloatArray) { for (i in 0 until count) out[i] = center(i) }
    fun fillWidths(out: FloatArray) { for (i in 0 until count) out[i] = widths[i] }
}

// ───────────────────────────── Pintor da barra ─────────────────────────────

/** Valores imutáveis e já em pixels necessários ao desenho; recriado só quando tema/geometria mudam. */
@Immutable
internal class MorphicBarPaint(
    val style: MorphicSurfaceStyle,
    val palette: MorphicPalette,
    val crestMaxPx: Float,
    val crestHalfMaxPx: Float,
    val topRadiusPx: Float,
    val bottomRadiusPx: Float,
    val swellInsetPx: Float,
    val strokePx: Float,
    val hcStrokePx: Float,
    val poolRadiusPx: Float,
) {
    val features get() = style.features
}

/**
 * Pinta a Morphic Bar. Um único objeto reutilizado: o [Path] é reaproveitado (`rewind`) e todos os pincéis
 * são cacheados — por quadro só ocorrem cálculos aritméticos e as chamadas de desenho.
 */
internal class MorphicBarPainter {
    private val path = Path()
    private val centers = FloatArray(MAX_ITEMS)
    private val widths = FloatArray(MAX_ITEMS)

    private var cachedFor: MorphicBarPaint? = null
    private var cachedW = -1f
    private var cachedH = -1f
    private var cachedItemTop = -1f
    private var cachedItemH = -1f
    private var body: Brush = SolidColor(Color.Transparent)
    private var edge: Brush = SolidColor(Color.Transparent)
    private var sheen: Brush? = null
    private var swell: Brush = SolidColor(Color.Transparent)
    private var swellEdge: Brush = SolidColor(Color.Transparent)
    private var pool: Brush = SolidColor(Color.Transparent)

    fun DrawScope.paint(
        p: MorphicBarPaint,
        bounds: MorphicItemBounds,
        pos: Float,
        presence: Float,
        velocity: Float,
    ) {
        @Suppress("UNUSED_VARIABLE") val rev = bounds.revision // assina invalidação de desenho
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return
        val n = bounds.count.coerceAtMost(MAX_ITEMS)
        val ready = bounds.isReady && n > 0
        val f = p.features
        val top = p.crestMaxPx

        if (ready) { bounds.fillCenters(centers); bounds.fillWidths(widths) }
        rebuildBrushes(p, w, h, if (ready) bounds.itemTop - bounds.barTopFallback(this) else top, bounds.itemHeight)

        val cx = if (ready) MorphicBarGeometry.interpolate(centers, n, pos) else w / 2f
        val iw = if (ready) MorphicBarGeometry.interpolate(widths, n, pos) else 0f
        val visibleX = cx in 0f..w
        val shownPresence = if (ready && visibleX) presence.coerceIn(0f, 1f) else 0f
        val stretch = MorphicBarGeometry.stretch(velocity, f.indicatorStretch)
        val hw = minOf(iw * 0.5f, p.crestHalfMaxPx) * (1f + stretch)
        val edgeFade = if (hw > 1f) {
            (minOf(cx - p.topRadiusPx, w - p.topRadiusPx - cx) / hw).coerceIn(0f, 1f)
        } else {
            1f
        }
        val crestH = MorphicBarGeometry.crestHeight(p.crestMaxPx, shownPresence, velocity, f.crest) * edgeFade

        buildPath(w, h, top, cx, hw, crestH, p.topRadiusPx, p.bottomRadiusPx)

        drawPath(path, body)
        clipPath(path) {
            if (f.dynamicLight && shownPresence > 0f && !p.style.highContrast) {
                translate(left = cx) {
                    drawRect(
                        brush = pool, topLeft = Offset(-p.poolRadiusPx, top),
                        size = Size(p.poolRadiusPx * 2f, h - top), alpha = shownPresence,
                    )
                }
            }
            sheen?.let { drawRect(it, topLeft = Offset(0f, top), size = Size(w, h - top)) }
            if (shownPresence > 0f) drawSwell(p, cx, iw, stretch, shownPresence, bounds)
        }
        if (!p.style.highContrast) drawPath(path, edge, style = Stroke(p.strokePx))
        else drawPath(path, SolidColor(p.palette.outline), style = Stroke(p.hcStrokePx))
    }

    private fun DrawScope.drawSwell(
        p: MorphicBarPaint, cx: Float, iw: Float, stretch: Float, alpha: Float, bounds: MorphicItemBounds,
    ) {
        val inset = p.swellInsetPx
        val sw = ((iw - inset * 2f).coerceAtLeast(inset * 4f)) * (1f + stretch)
        val sy = bounds.itemTopInBar(p.crestMaxPx) + inset * 0.5f
        val sh = (bounds.itemHeight - inset).coerceAtLeast(inset * 2f)
        val r = CornerRadius(minOf(sh / 2f, 20f * (p.strokePx)))
        val tl = Offset(cx - sw / 2f, sy)
        if (p.style.highContrast) {
            drawRoundRect(SolidColor(p.palette.surfaceHigh), tl, Size(sw, sh), r, alpha = alpha)
            drawRoundRect(SolidColor(p.palette.accent), tl, Size(sw, sh), r, style = Stroke(p.hcStrokePx), alpha = alpha)
        } else {
            drawRoundRect(swell, tl, Size(sw, sh), r, alpha = alpha)
            drawRoundRect(swellEdge, tl, Size(sw, sh), r, style = Stroke(p.strokePx), alpha = alpha)
        }
    }

    private fun buildPath(
        w: Float, h: Float, top: Float, cx: Float, hw: Float, crestH: Float, rTop: Float, rBottom: Float,
    ) {
        val rt = rTop.coerceAtMost(w / 2f)
        val rb = rBottom.coerceAtMost(w / 2f)
        path.rewind()
        path.moveTo(rt, top)
        if (crestH > 0.5f && hw > 1f) {
            val c = cx.coerceIn(rt + hw, (w - rt - hw).coerceAtLeast(rt + hw))
            val s = c - hw
            val e = c + hw
            path.lineTo(s, top)
            path.cubicTo(s + hw * 0.55f, top, c - hw * 0.45f, top - crestH, c, top - crestH)
            path.cubicTo(c + hw * 0.45f, top - crestH, e - hw * 0.55f, top, e, top)
        }
        path.lineTo(w - rt, top)
        if (rt > 0f) path.arcTo(Rect(w - 2 * rt, top, w, top + 2 * rt), -90f, 90f, false)
        path.lineTo(w, h - rb)
        if (rb > 0f) path.arcTo(Rect(w - 2 * rb, h - 2 * rb, w, h), 0f, 90f, false)
        path.lineTo(rb, h)
        if (rb > 0f) path.arcTo(Rect(0f, h - 2 * rb, 2 * rb, h), 90f, 90f, false)
        path.lineTo(0f, top + rt)
        if (rt > 0f) path.arcTo(Rect(0f, top, 2 * rt, top + 2 * rt), 180f, 90f, false)
        path.close()
    }

    private fun rebuildBrushes(p: MorphicBarPaint, w: Float, h: Float, itemTop: Float, itemH: Float) {
        if (cachedFor === p && cachedW == w && cachedH == h && cachedItemTop == itemTop && cachedItemH == itemH) return
        cachedFor = p; cachedW = w; cachedH = h; cachedItemTop = itemTop; cachedItemH = itemH
        val s = p.style
        val pal = p.palette
        val top = p.crestMaxPx
        body = Brush.verticalGradient(listOf(s.top, s.bottom), startY = top, endY = h)
        edge = Brush.verticalGradient(
            listOf(s.edgeLight, s.edgeLight.copy(alpha = s.edgeLight.alpha * 0.1f), s.edgeShade), startY = top, endY = h,
        )
        sheen = if (s.sheen.alpha > 0f) {
            Brush.verticalGradient(
                listOf(s.sheen, s.sheen.copy(alpha = 0f)), startY = top, endY = top + (h - top) * 0.55f,
            )
        } else null
        val sy = itemTop + p.swellInsetPx * 0.5f
        val sh = (itemH - p.swellInsetPx).coerceAtLeast(1f)
        swell = Brush.verticalGradient(
            listOf(lerp(pal.surfaceHigh, pal.accent, 0.24f), lerp(pal.surface, pal.accent, 0.09f)),
            startY = sy, endY = sy + sh,
        )
        swellEdge = Brush.verticalGradient(
            listOf(pal.accent.copy(alpha = 0.55f), pal.accent.copy(alpha = 0.08f)), startY = sy, endY = sy + sh,
        )
        pool = Brush.radialGradient(
            listOf(pal.accent.copy(alpha = 0.16f), pal.accent.copy(alpha = 0f)),
            center = Offset(0f, top + itemH / 2f), radius = p.poolRadiusPx,
        )
    }

    private companion object { const val MAX_ITEMS = 16 }
}

private fun MorphicItemBounds.barTopFallback(@Suppress("UNUSED_PARAMETER") scope: DrawScope): Float = 0f

/** Topo dos itens em coordenadas da barra: o layout reserva exatamente [crestMax] acima da linha de itens. */
private fun MorphicItemBounds.itemTopInBar(crestMax: Float): Float = crestMax

// ───────────────────────────── Composable ─────────────────────────────

/**
 * **Morphic Bar** — navegação principal do FP Morphic.
 *
 * Identidade: a barra é uma superfície de matéria contínua. O item ativo não recebe um "chip" por cima:
 * ele *deforma a própria matéria* — a borda superior se eleva numa **crista** (Morphic Crest) e a região do
 * item ganha uma intumescência iluminada pela mesma luz da superfície. Durante o deslocamento a matéria
 * estica pela velocidade (mola interrompível) e achata a crista.
 *
 * Comportamento:
 * - **Geometria adaptativa** ([MorphicBarMetrics]): ancorada em janelas compactas, flutuante e centralizada
 *   em largas; rótulo abaixo ou ao lado; altura cresce com a escala de fonte.
 * - **Gesto**: arrastar horizontalmente sobre a barra (modo não rolável) move a matéria com o dedo, com háptico
 *   a cada item cruzado; a seleção só é efetivada ao soltar (sem trocas inesperadas).
 * - **Posições previsíveis**: itens têm largura/posição fixas; só o ícone sobe ~2dp na seleção.
 * - **Contextual**: [contextual] aparece/recolhe acima da barra ([contextualExpanded]) e pode ser alternado
 *   por [MorphicGestureHandle] (arrastar/tocar/ação de acessibilidade).
 * - **Inset-safe**: ancorada respeita a barra de navegação/gestos; flutuante a usa como margem.
 * - **Qualidade**: Essential desliga crista, iluminação e esticamento (indicador simples e barato).
 */
@Composable
fun MorphicBar(
    items: List<MorphicBarItem>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    style: MorphicBarStyle = MorphicBarStyle.Auto,
    scrollable: Boolean = false,
    material: MorphicMaterial = MorphicMaterials.Adaptive,
    contextual: (@Composable ColumnScope.() -> Unit)? = null,
    contextualExpanded: Boolean = false,
    onContextualExpandedChange: ((Boolean) -> Unit)? = null,
) {
    val palette = LocalMorphicPalette.current
    val motion = LocalMorphicMotion.current
    val haptics = LocalMorphicHaptics.current
    val quality = LocalMorphicQuality.current
    val window = LocalMorphicWindow.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val metrics = remember(window, density.fontScale, style) {
        MorphicBarMetrics.resolve(
            window, density.fontScale,
            preferFloating = when (style) {
                MorphicBarStyle.Auto -> null
                MorphicBarStyle.Docked -> false
                MorphicBarStyle.Floating -> true
            },
        )
    }
    val features = quality.features
    val shape = remember(metrics) {
        if (metrics.floating) RoundedCornerShape(metrics.cornerRadius)
        else RoundedCornerShape(topStart = metrics.cornerRadius, topEnd = metrics.cornerRadius)
    }
    val surfaceStyle = rememberMorphicSurfaceStyle(material, shape, MorphicElevation.Floating)
    val crestMax = if (features.crest) MorphicPhysicsTokens.crestHeight else 0.dp
    val paint = remember(surfaceStyle, palette, metrics, density, crestMax) {
        with(density) {
            MorphicBarPaint(
                style = surfaceStyle, palette = palette,
                crestMaxPx = crestMax.toPx(),
                crestHalfMaxPx = 30.dp.toPx(),
                topRadiusPx = metrics.cornerRadius.toPx(),
                bottomRadiusPx = if (metrics.floating) metrics.cornerRadius.toPx() else 0f,
                swellInsetPx = 8.dp.toPx(),
                strokePx = 1.dp.toPx(),
                hcStrokePx = MorphicAccessibilityTokens.highContrastOutlineWidth.toPx(),
                poolRadiusPx = 96.dp.toPx(),
            )
        }
    }

    val count = items.size
    val bounds = remember(count) { MorphicItemBounds(count) }
    val painter = remember { MorphicBarPainter() }
    val position = remember { Animatable((selectedIndex ?: 0).toFloat()) }
    val presence = remember { Animatable(if (selectedIndex != null) 1f else 0f) }
    var scrubbing by remember { mutableIntStateOf(-1) }
    val scrollState = rememberScrollState()

    // Seleção externa → matéria se desloca (interrompível; preserva velocidade ao reverter).
    LaunchedEffect(selectedIndex, motion, count) {
        if (selectedIndex == null) {
            presence.animateTo(0f, motion.gentle)
        } else {
            launch { presence.animateTo(1f, motion.gentle) }
            position.animateTo(selectedIndex.coerceIn(0, (count - 1).coerceAtLeast(0)).toFloat(), motion.settle)
        }
    }
    // Modo rolável: mantém o item selecionado visível.
    LaunchedEffect(selectedIndex, scrollable, count) {
        if (!scrollable || selectedIndex == null || count == 0) return@LaunchedEffect
        snapshotFlow { bounds.revision }.first { bounds.isReady }
        val margin = with(density) { 16.dp.toPx() }
        val left = bounds.left(selectedIndex)
        val right = left + bounds.width(selectedIndex)
        when {
            left < margin -> scrollState.animateScrollBy(left - margin)
            right > bounds.barWidth - margin -> scrollState.animateScrollBy(right - bounds.barWidth + margin)
        }
    }

    val navInsets = WindowInsets.navigationBars
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (metrics.floating) Modifier
                    .windowInsetsPadding(navInsets)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                else Modifier
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .then(
                    if (metrics.maxContentWidth != Dp.Unspecified && metrics.floating)
                        Modifier.widthIn(max = metrics.maxContentWidth) else Modifier
                )
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (contextual != null) {
                AnimatedVisibility(
                    visible = contextualExpanded,
                    enter = expandVertically(motion.springSpec<IntSize>(MorphicPhysicsTokens.morph)) + fadeIn(),
                    exit = shrinkVertically(motion.springSpec<IntSize>(MorphicPhysicsTokens.morph)) + fadeOut(),
                ) {
                    MorphicSurface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        material = material,
                        shape = MorphicShapeTokens.shapeLg,
                        elevation = MorphicElevation.Floating,
                    ) { Column(Modifier.padding(12.dp), content = contextual) }
                }
                if (onContextualExpandedChange != null) {
                    MorphicGestureHandle(expanded = contextualExpanded, onExpandedChange = onContextualExpandedChange)
                }
            }

            // Corpo da barra: matéria + itens.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (surfaceStyle.shadowDp.value > 0f)
                            Modifier.shadow(
                                surfaceStyle.shadowDp, shape, clip = false,
                                ambientColor = surfaceStyle.shadowAmbient, spotColor = surfaceStyle.shadowSpot,
                            ) else Modifier
                    )
                    .onGloballyPositioned { c -> bounds.setBar(c.positionInRoot().x, c.size.width.toFloat()) }
                    .drawBehind {
                        with(painter) {
                            paint(paint, bounds, position.value, presence.value, position.velocity)
                        }
                    }
                    .then(
                        if (!scrollable && count > 1) Modifier.pointerInput(count, motion) {
                            var lastTick = -1
                            val centers = FloatArray(count)
                            detectHorizontalDragGestures(
                                onDragStart = { lastTick = -1 },
                                onDragCancel = {
                                    scrubbing = -1
                                    selectedIndex?.let { scope.launch { position.animateTo(it.toFloat(), motion.settle) } }
                                },
                                onDragEnd = {
                                    val target = MorphicBarGeometry.nearestIndex(position.targetValue, count)
                                    scrubbing = -1
                                    if (target != selectedIndex) onSelect(target)
                                    else selectedIndex?.let { scope.launch { position.animateTo(it.toFloat(), motion.settle) } }
                                },
                            ) { change, _ ->
                                change.consume()
                                bounds.fillCenters(centers)
                                // `change.position` está no espaço local do corpo; centros no espaço da barra (mesma origem em x).
                                val frac = MorphicBarGeometry.fractionalIndexAt(change.position.x, centers, count)
                                val idx = MorphicBarGeometry.nearestIndex(frac, count)
                                if (idx != lastTick) {
                                    if (lastTick != -1) haptics.perform(MorphicHapticEvent.GestureTick)
                                    lastTick = idx
                                    scrubbing = idx
                                }
                                scope.launch { position.animateTo(frac, motion.press) }
                            }
                        } else Modifier
                    ),
            ) {
                val contentModifier = Modifier
                    .fillMaxWidth()
                    .padding(top = crestMax + 4.dp, bottom = 4.dp)
                    .then(if (!metrics.floating) Modifier.windowInsetsPadding(navInsets) else Modifier)
                Box(modifier = contentModifier, contentAlignment = Alignment.Center) {
                    val rowModifier = Modifier
                        .selectableGroup()
                        .then(
                            if (metrics.maxContentWidth != Dp.Unspecified && !metrics.floating)
                                Modifier.widthIn(max = metrics.maxContentWidth) else Modifier
                        )
                        .fillMaxWidth()
                    if (scrollable) {
                        Row(
                            modifier = rowModifier.horizontalScroll(scrollState),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            items.forEachIndexed { i, item ->
                                MorphicBarItemView(
                                    item = item, selected = i == selectedIndex, metrics = metrics,
                                    modifier = Modifier.widthIn(min = metrics.itemMinWidth),
                                    onPlaced = { x, y, w, h -> bounds.setItem(i, x, y, w, h) },
                                    onClick = { onSelect(i) },
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = rowModifier,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            items.forEachIndexed { i, item ->
                                MorphicBarItemView(
                                    item = item, selected = i == selectedIndex, metrics = metrics,
                                    modifier = Modifier.weight(1f),
                                    onPlaced = { x, y, w, h -> bounds.setItem(i, x, y, w, h) },
                                    onClick = { onSelect(i) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────────── Item ─────────────────────────────

@Composable
private fun MorphicBarItemView(
    item: MorphicBarItem,
    selected: Boolean,
    metrics: MorphicBarMetrics,
    modifier: Modifier,
    onPlaced: (x: Float, y: Float, w: Float, h: Float) -> Unit,
    onClick: () -> Unit,
) {
    val palette = LocalMorphicPalette.current
    val motion = LocalMorphicMotion.current
    val interaction = remember { MutableInteractionSource() }
    val press = rememberMorphicPressState(interaction)
    val lift = animateFloatAsState(if (selected) 1f else 0f, motion.settle, label = "morphic-bar-lift")
    val tint by animateColorAsState(
        targetValue = if (selected) palette.accentOnSurface else palette.onSurfaceMuted,
        animationSpec = motion.tweenSpec(MorphicMotionTokens.durationQuick),
        label = "morphic-bar-tint",
    )
    val itemShape = MorphicShapeTokens.shapeMd
    val liftDp = 2.dp

    Box(
        modifier = modifier
            .heightIn(min = maxOf(metrics.itemHeight, MorphicAccessibilityTokens.minTouchTarget))
            .onGloballyPositioned {
                val p = it.positionInRoot()
                onPlaced(p.x, p.y, it.size.width.toFloat(), it.size.height.toFloat())
            }
            .morphicSelectable(selected, interaction, role = Role.Tab, onClick = onClick)
            .morphicFocusRing(interaction, itemShape),
        contentAlignment = Alignment.Center,
    ) {
        val content: @Composable () -> Unit = {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = item.icon, contentDescription = null, tint = tint,
                    modifier = Modifier.size(metrics.iconSize),
                )
                when (val b = item.badge) {
                    MorphicBarBadge.None -> Unit
                    MorphicBarBadge.Dot -> MorphicBadge(Modifier.offset(x = 4.dp, y = (-2).dp))
                    is MorphicBarBadge.Count -> MorphicBadge(Modifier.offset(x = 8.dp, y = (-6).dp), count = b.value)
                }
            }
        }
        val label: @Composable () -> Unit = {
            Text(
                text = item.label, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = if (selected) MorphicTypographyTokens.barLabelSelected else MorphicTypographyTokens.barLabel,
            )
        }
        val inner = Modifier
            .morphicPressDeform(press)
            .graphicsLayer {
                translationY = -liftDp.toPx() * lift.value
                val s = 1f + 0.06f * lift.value
                scaleX *= s; scaleY *= s
            }
            .padding(horizontal = 6.dp)
        if (metrics.labelBeside) {
            Row(inner, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                content(); Spacer(Modifier.width(8.dp)); label()
            }
        } else {
            Column(inner, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                content(); Spacer(Modifier.size(2.dp)); label()
            }
        }
    }
}
