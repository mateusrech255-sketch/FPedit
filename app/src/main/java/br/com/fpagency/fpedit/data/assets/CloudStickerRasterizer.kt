package br.com.fpagency.fpedit.data.assets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import br.com.fpagency.fpedit.domain.assets.CloudStickerPayload
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

interface StickerGraphicGenerator {
    fun generatePng(template: String, payload: CloudStickerPayload, outputFile: File): Boolean
}

@Singleton
class AndroidStickerGraphicGenerator @Inject constructor() : StickerGraphicGenerator {

    override fun generatePng(
        template: String,
        payload: CloudStickerPayload,
        outputFile: File
    ): Boolean {
        return runCatching {
            val isSquare = template == "starburst" || template == "verified_seal"
            val width = 512
            val height = if (isSquare) 512 else 220
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val bgColor = parseColorSafe(payload.bgColorHex, Color.parseColor("#00D8F5"))
            val accentColor = parseColorSafe(payload.accentColorHex, Color.parseColor("#6366F1"))
            val textColor = parseColorSafe(payload.textColorHex, Color.WHITE)

            when (template) {
                "live_badge" -> drawLiveBadge(canvas, width, height, payload, bgColor, textColor)
                "subscribe_pill" -> drawSubscribePill(canvas, width, height, payload, bgColor, accentColor, textColor)
                "starburst" -> drawStarburst(canvas, width, height, payload, bgColor, accentColor, textColor)
                "verified_seal" -> drawVerifiedSeal(canvas, width, height, payload, bgColor, accentColor, textColor)
                "neon_arrow" -> drawNeonArrow(canvas, width, height, payload, bgColor, accentColor, textColor)
                "breaking_banner" -> drawBreakingBanner(canvas, width, height, payload, bgColor, accentColor, textColor)
                else -> drawSubscribePill(canvas, width, height, payload, bgColor, accentColor, textColor)
            }

            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            bitmap.recycle()
            true
        }.getOrDefault(false)
    }

    private fun drawLiveBadge(
        canvas: Canvas,
        w: Int,
        h: Int,
        payload: CloudStickerPayload,
        bgColor: Int,
        textColor: Int
    ) {
        val rect = RectF(20f, 34f, w - 20f, h - 34f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, bgColor, Color.parseColor("#991B1B"), Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, 38f, 38f, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.argb(180, 255, 255, 255)
        }
        canvas.drawRoundRect(rect, 38f, 38f, borderPaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(92f, h / 2f, 20f, dotPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 62f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText(payload.text.ifBlank { "AO VIVO" }, 138f, h / 2f + 10f, titlePaint)

        payload.subText?.let { sub ->
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(220, 255, 255, 255)
                textSize = 26f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText(sub, 140f, h / 2f + 46f, subPaint)
        }
    }

    private fun drawSubscribePill(
        canvas: Canvas,
        w: Int,
        h: Int,
        payload: CloudStickerPayload,
        bgColor: Int,
        accentColor: Int,
        textColor: Int
    ) {
        val rect = RectF(16f, 24f, w - 16f, h - 24f)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 0, 0, 0)
        }
        canvas.drawRoundRect(RectF(rect.left, rect.top + 8f, rect.right, rect.bottom + 8f), 86f, 86f, shadowPaint)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, bgColor, accentColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, 86f, 86f, bgPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = Color.argb(190, 255, 255, 255)
        }
        canvas.drawRoundRect(rect, 86f, 86f, strokePaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val titleY = if (payload.subText.isNullOrBlank()) h / 2f + 18f else h / 2f + 4f
        canvas.drawText(payload.text.ifBlank { "INSCREVA-SE" }, w / 2f, titleY, titlePaint)

        payload.subText?.let { sub ->
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                alpha = 210
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(sub, w / 2f, h / 2f + 42f, subPaint)
        }
    }

    private fun drawStarburst(
        canvas: Canvas,
        w: Int,
        h: Int,
        payload: CloudStickerPayload,
        bgColor: Int,
        accentColor: Int,
        textColor: Int
    ) {
        val cx = w / 2f
        val cy = h / 2f
        val spikes = 14
        val outerR = 228f
        val innerR = 148f
        val path = Path()
        for (i in 0 until spikes * 2) {
            val r = if (i % 2 == 0) outerR else innerR
            val angle = (i * PI / spikes) - PI / 2.0
            val x = cx + (cos(angle) * r).toFloat()
            val y = cy + (sin(angle) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), bgColor, Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
        }
        canvas.drawPath(path, fillPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 14f
            color = accentColor
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(path, borderPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 86f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.save()
        canvas.rotate(-8f, cx, cy)
        canvas.drawText(payload.text.ifBlank { "BOOM!" }, cx, cy + 28f, textPaint)
        canvas.restore()
    }

    private fun drawVerifiedSeal(
        canvas: Canvas,
        w: Int,
        h: Int,
        payload: CloudStickerPayload,
        bgColor: Int,
        accentColor: Int,
        textColor: Int
    ) {
        val cx = w / 2f
        val cy = h / 2f
        val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), bgColor, accentColor, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy - 28f, 178f, outerPaint)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            color = Color.WHITE
        }
        canvas.drawCircle(cx, cy - 28f, 152f, ringPaint)

        val checkPath = Path().apply {
            moveTo(cx - 68f, cy - 28f)
            lineTo(cx - 18f, cy + 24f)
            lineTo(cx + 78f, cy - 82f)
        }
        val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 28f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = textColor
        }
        canvas.drawPath(checkPath, checkPaint)

        val pillRect = RectF(64f, h - 108f, w - 64f, h - 24f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0A0B0E") }
        canvas.drawRoundRect(pillRect, 42f, 42f, pillPaint)
        val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = accentColor
        }
        canvas.drawRoundRect(pillRect, 42f, 42f, pillBorder)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(payload.text.ifBlank { "VERIFICADO" }, cx, h - 52f, labelPaint)
    }

    private fun drawNeonArrow(
        canvas: Canvas,
        w: Int,
        h: Int,
        payload: CloudStickerPayload,
        bgColor: Int,
        accentColor: Int,
        textColor: Int
    ) {
        val path = Path().apply {
            moveTo(20f, 52f)
            lineTo(350f, 52f)
            lineTo(350f, 18f)
            lineTo(492f, h / 2f)
            lineTo(350f, h - 18f)
            lineTo(350f, h - 52f)
            lineTo(20f, h - 52f)
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), 0f, accentColor, bgColor, Shader.TileMode.CLAMP)
        }
        canvas.drawPath(path, paint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.WHITE
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(path, strokePaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(payload.text.ifBlank { "OLHA ISSO" }, 194f, h / 2f + 17f, textPaint)
    }

    private fun drawBreakingBanner(
        canvas: Canvas,
        w: Int,
        h: Int,
        payload: CloudStickerPayload,
        bgColor: Int,
        accentColor: Int,
        textColor: Int
    ) {
        val mainRect = RectF(14f, 58f, w - 14f, h - 22f)
        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
        canvas.drawRoundRect(mainRect, 18f, 18f, mainPaint)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRect(mainRect.left, mainRect.bottom - 12f, mainRect.right, mainRect.bottom, barPaint)

        val tagRect = RectF(28f, 20f, 268f, 88f)
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRoundRect(tagRect, 14f, 14f, tagPaint)

        val tagText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(payload.text.ifBlank { "URGENTE" }, tagRect.centerX(), tagRect.centerY() + 13f, tagText)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText(payload.subText?.ifBlank { "FPEDIT NEWS" } ?: "FPEDIT NEWS", 36f, h - 62f, subPaint)
    }

    private fun parseColorSafe(hex: String, fallback: Int): Int {
        return runCatching { Color.parseColor(hex) }.getOrDefault(fallback)
    }
}
