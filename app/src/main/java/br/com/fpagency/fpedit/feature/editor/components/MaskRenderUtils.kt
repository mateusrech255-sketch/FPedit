package br.com.fpagency.fpedit.feature.editor.components

import android.graphics.Matrix
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import br.com.fpagency.fpedit.domain.model.ClipMask
import br.com.fpagency.fpedit.domain.model.MaskType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Constrói [android.graphics.Path] e [androidx.compose.ui.graphics.Path] idênticos para todas as
 * formas de máscara do CapCut (Dividir, Película, Círculo, Retângulo, Coração, Estrela),
 * garantindo paridade exata entre Preview e Exportação.
 */
object MaskPathBuilder {

    fun buildAndroidMaskPath(
        mask: ClipMask,
        width: Float,
        height: Float
    ): AndroidPath {
        val norm = mask.normalized()
        val path = AndroidPath()
        val cx = norm.centerX * width
        val cy = norm.centerY * height
        val minDim = minOf(width, height).coerceAtLeast(1f)

        when (norm.type) {
            MaskType.NONE -> {
                path.addRect(0f, 0f, width, height, AndroidPath.Direction.CW)
                return path
            }
            MaskType.LINEAR -> {
                // Metade visível acima da linha divisória (rotacionada em torno de cx, cy)
                val diag = width + height
                path.addRect(-diag, -diag, diag, 0f, AndroidPath.Direction.CW)
                val matrix = Matrix().apply {
                    postRotate(norm.rotationDegrees)
                    postTranslate(cx, cy)
                }
                path.transform(matrix)
                return path
            }
            MaskType.MIRROR -> {
                // Faixa paralela estilo CapCut "Película" (Mirror)
                val halfBand = (norm.height * height * 0.5f).coerceAtLeast(6f)
                val diag = width + height
                path.addRect(-diag, -halfBand, diag, halfBand, AndroidPath.Direction.CW)
                val matrix = Matrix().apply {
                    postRotate(norm.rotationDegrees)
                    postTranslate(cx, cy)
                }
                path.transform(matrix)
                return path
            }
            MaskType.CIRCLE -> {
                val halfW = (norm.width * minDim * 0.5f).coerceAtLeast(8f)
                val halfH = (norm.height * minDim * 0.5f).coerceAtLeast(8f)
                path.addOval(RectF(-halfW, -halfH, halfW, halfH), AndroidPath.Direction.CW)
            }
            MaskType.RECTANGLE -> {
                val halfW = (norm.width * minDim * 0.5f).coerceAtLeast(8f)
                val halfH = (norm.height * minDim * 0.5f).coerceAtLeast(8f)
                val r = (norm.cornerRadius * minOf(halfW, halfH) * 2f).coerceAtLeast(0f)
                path.addRoundRect(RectF(-halfW, -halfH, halfW, halfH), r, r, AndroidPath.Direction.CW)
            }
            MaskType.HEART -> {
                val halfW = (norm.width * minDim * 0.5f).coerceAtLeast(10f)
                val halfH = (norm.height * minDim * 0.5f).coerceAtLeast(10f)
                buildHeartPath(path, halfW, halfH)
            }
            MaskType.STAR -> {
                val outerW = (norm.width * minDim * 0.5f).coerceAtLeast(10f)
                val outerH = (norm.height * minDim * 0.5f).coerceAtLeast(10f)
                buildStarPath(path, outerW, outerH)
            }
        }

        val matrix = Matrix().apply {
            postRotate(norm.rotationDegrees)
            postTranslate(cx, cy)
        }
        path.transform(matrix)
        return path
    }

    fun buildComposeMaskPath(
        mask: ClipMask,
        width: Float,
        height: Float
    ): ComposePath {
        return buildAndroidMaskPath(mask, width, height).asComposePath()
    }

    fun buildInvertedComposeMaskPath(
        mask: ClipMask,
        width: Float,
        height: Float
    ): ComposePath {
        val full = ComposePath().apply {
            addRoundRect(RoundRect(Rect(Offset.Zero, androidx.compose.ui.geometry.Size(width, height)), CornerRadius.Zero))
        }
        val inner = buildComposeMaskPath(mask, width, height)
        val result = AndroidPath(full.asAndroidPath())
        result.op(inner.asAndroidPath(), AndroidPath.Op.DIFFERENCE)
        return result.asComposePath()
    }

    private fun buildHeartPath(path: AndroidPath, halfW: Float, halfH: Float) {
        // Curva paramétrica clássica de coração normalizada para [-halfW..halfW] x [-halfH..halfH]
        val steps = 64
        for (i in 0..steps) {
            val t = (i.toDouble() / steps) * 2.0 * PI
            val sx = 16.0 * sin(t) * sin(t) * sin(t)
            val sy = -(13.0 * cos(t) - 5.0 * cos(2.0 * t) - 2.0 * cos(3.0 * t) - cos(4.0 * t))
            val px = ((sx / 16.0) * halfW).toFloat()
            val py = (((sy + 2.2) / 15.5) * halfH).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    private fun buildStarPath(path: AndroidPath, outerW: Float, outerH: Float) {
        val points = 5
        val innerRatio = 0.42f
        val totalVertices = points * 2
        for (i in 0 until totalVertices) {
            val angle = -PI / 2.0 + i * (PI / points)
            val rX = if (i % 2 == 0) outerW else outerW * innerRatio
            val rY = if (i % 2 == 0) outerH else outerH * innerRatio
            val px = (cos(angle) * rX).toFloat()
            val py = (sin(angle) * rY).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }
}
