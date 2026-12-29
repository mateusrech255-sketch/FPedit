package br.com.fpagency.fpedit.feature.update

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.R

private val ForceUpdateBackground = Color(0xFF000000)
private val ForceUpdateGlowAmber = Color(0xFF3D3421)
private val ForceUpdateGlowBlue = Color(0xFF0B2340)
private val ForceUpdateBadgeBackground = Color(0xFF152942)
private val ForceUpdateSubtitleColor = Color(0xFFB4B9C2)
private val ForceUpdatePrimaryBlue = Color(0xFF0080FF)

@Composable
fun ForceUpdateScreen(
    onUpdateClick: () -> Unit,
    modifier: Modifier = Modifier,
    onBlockedBack: () -> Unit = {},
) {
    BackHandler(enabled = true, onBack = onBlockedBack)

    val iconDescription = stringResource(R.string.force_update_icon_cd)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ForceUpdateBackground),
    ) {
        // Gradiente ambiente superior (âmbar suave à esquerda, azul escuro à direita)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val glowHeight = height * 0.44f

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ForceUpdateGlowAmber.copy(alpha = 0.95f),
                        ForceUpdateGlowAmber.copy(alpha = 0.35f),
                        Color.Transparent,
                    ),
                    center = Offset(width * 0.12f, height * 0.08f),
                    radius = width * 0.95f,
                ),
                size = Size(width, glowHeight),
            )

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ForceUpdateGlowBlue.copy(alpha = 0.95f),
                        ForceUpdateGlowBlue.copy(alpha = 0.45f),
                        Color.Transparent,
                    ),
                    center = Offset(width * 0.88f, height * 0.18f),
                    radius = width * 0.95f,
                ),
                size = Size(width, glowHeight),
            )

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF04070B).copy(alpha = 0.72f),
                        ForceUpdateBackground,
                    ),
                    startY = glowHeight * 0.55f,
                    endY = glowHeight,
                ),
                size = Size(width, glowHeight),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(0.76f))

            // Ícone circular com smartphone e seta para baixo
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .clip(CircleShape)
                    .background(ForceUpdateBadgeBackground.copy(alpha = 0.92f))
                    .semantics { contentDescription = iconDescription },
                contentAlignment = Alignment.Center,
            ) {
                PhoneUpdateIcon(modifier = Modifier.size(34.dp))
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = stringResource(R.string.force_update_title),
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.force_update_description),
                color = ForceUpdateSubtitleColor,
                fontSize = 15.5.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 36.dp),
            )

            Spacer(modifier = Modifier.weight(1.0f))

            Button(
                onClick = onUpdateClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 26.dp)
                    .height(54.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ForceUpdatePrimaryBlue,
                    contentColor = Color.White,
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                ),
            ) {
                Text(
                    text = stringResource(R.string.force_update_button),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.1.sp,
                )
            }
        }
    }
}

@Composable
private fun PhoneUpdateIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.08f
        val bodyLeft = w * 0.24f
        val bodyTop = h * 0.12f
        val bodyWidth = w * 0.48f
        val bodyHeight = h * 0.76f

        // Corpo do celular
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Botão lateral direito (power)
        drawLine(
            color = Color.White,
            start = Offset(bodyLeft + bodyWidth + strokeWidth * 0.75f, h * 0.34f),
            end = Offset(bodyLeft + bodyWidth + strokeWidth * 0.75f, h * 0.48f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )

        // Haste da seta para baixo
        val centerX = bodyLeft + bodyWidth / 2f
        drawLine(
            color = Color.White,
            start = Offset(centerX, h * 0.34f),
            end = Offset(centerX, h * 0.64f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )

        // Ponta da seta para baixo
        val arrowPath = Path().apply {
            moveTo(centerX - w * 0.11f, h * 0.54f)
            lineTo(centerX, h * 0.66f)
            lineTo(centerX + w * 0.11f, h * 0.54f)
        }
        drawPath(
            path = arrowPath,
            color = Color.White,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Preview(name = "Atualização obrigatória FPedit", showSystemUi = true)
@Composable
private fun ForceUpdateScreenPreview() {
    ForceUpdateScreen(onUpdateClick = {})
}
