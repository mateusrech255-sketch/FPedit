package br.com.fpagency.fpedit.core.designsystem.auth

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicAccessibilityTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicMotionTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicSpacingTokens
import br.com.fpagency.fpedit.core.morphic.tokens.ensureContrast

/**
 * Tokens cromáticos derivados de [MorphicPalette] para a experiência de autenticação do FPEdit.
 * Preserva a identidade institucional FP Agency (azul cobalto + ciano editorial) com suporte
 * completo a tema escuro, claro, AMOLED e alto contraste.
 */
@Immutable
data class AuthColorTokens(
    val isDark: Boolean,
    val isHighContrast: Boolean,
    val canvasBase: Color,
    val canvasDepth: Color,
    val ambientCobalt: Color,
    val ambientCyan: Color,
    val viewfinderLine: Color,
    val title: Color,
    val subtitle: Color,
    val label: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentText: Color,
    val fieldContainer: Color,
    val fieldContainerFocused: Color,
    val fieldBorder: Color,
    val fieldBorderFocused: Color,
    val fieldPlaceholder: Color,
    val socialContainer: Color,
    val socialContent: Color,
    val socialBorder: Color,
    val socialSubtleBadgeBg: Color,
    val socialSubtleBadgeText: Color,
    val primaryDisabledContainer: Color,
    val primaryDisabledContent: Color,
    val primaryBadgeBg: Color,
    val primaryBadgeText: Color,
    val divider: Color,
    val error: Color,
    val errorSurface: Color,
    val errorBorder: Color,
    val warning: Color,
    val warningSurface: Color,
    val warningBorder: Color,
    val success: Color,
    val successSurface: Color,
    val successBorder: Color,
    val modalContainer: Color,
    val modalBorder: Color,
    val autofillHighlight: Color,
) {
    companion object {
        private val FpCobalt = Color(0xFF0066FF)
        private val WarningDark = Color(0xFFF5B942)
        private val WarningLight = Color(0xFF9A5B00)
        private val SuccessDark = Color(0xFF34D399)
        private val SuccessLight = Color(0xFF0F7A53)

        fun from(palette: MorphicPalette): AuthColorTokens {
            val dark = palette.isDark
            val hc = palette.isHighContrast

            val canvasBase = if (dark) {
                if (hc) Color.Black else lerp(palette.canvas, Color(0xFF05070B), 0.35f)
            } else {
                if (hc) Color.White else Color(0xFFF6F8FB)
            }

            val canvasDepth = if (dark) {
                if (hc) Color.Black else Color(0xFF06080D)
            } else {
                if (hc) Color.White else Color(0xFFFFFFFF)
            }

            val fieldContainer = if (dark) {
                if (hc) Color.Black else Color(0xFF10131B)
            } else {
                Color.White
            }

            val fieldContainerFocused = if (dark) {
                if (hc) Color(0xFF0B0E14) else Color(0xFF131822)
            } else {
                Color.White
            }

            val socialContainer = if (dark) {
                if (hc) Color.White else Color(0xFFF3F5F9)
            } else {
                Color.White
            }

            val socialContent = Color(0xFF10141C)

            val socialBorder = if (dark) {
                if (hc) Color.White else Color.White.copy(alpha = 0.14f)
            } else {
                if (hc) Color.Black else Color(0xFFD2DAE6)
            }

            val warning = (if (dark) WarningDark else WarningLight)
                .ensureContrast(canvasBase, MorphicAccessibilityTokens.minTextContrast)
            val success = (if (dark) SuccessDark else SuccessLight)
                .ensureContrast(canvasBase, MorphicAccessibilityTokens.minTextContrast)

            return AuthColorTokens(
                isDark = dark,
                isHighContrast = hc,
                canvasBase = canvasBase,
                canvasDepth = canvasDepth,
                ambientCobalt = if (hc) Color.Transparent else FpCobalt.copy(alpha = if (dark) 0.14f else 0.06f),
                ambientCyan = if (hc) Color.Transparent else palette.accent.copy(alpha = if (dark) 0.09f else 0.05f),
                viewfinderLine = if (hc) Color.Transparent else palette.onSurface.copy(alpha = if (dark) 0.055f else 0.06f),
                title = palette.onSurface,
                subtitle = palette.onSurfaceMuted.ensureContrast(canvasBase, MorphicAccessibilityTokens.minTextContrast),
                label = palette.onSurface.copy(alpha = if (dark) 0.86f else 0.84f),
                muted = palette.onSurfaceMuted.ensureContrast(canvasBase, MorphicAccessibilityTokens.minTextContrast),
                accent = palette.accent,
                onAccent = palette.onAccent,
                accentText = palette.accentOnSurface.ensureContrast(canvasBase, MorphicAccessibilityTokens.minTextContrast),
                fieldContainer = fieldContainer,
                fieldContainerFocused = fieldContainerFocused,
                fieldBorder = if (hc) palette.outlineStrong else {
                    if (dark) Color(0xFF232938) else Color(0xFFD5DCE6)
                },
                fieldBorderFocused = palette.accentOnSurface,
                fieldPlaceholder = palette.onSurfaceMuted.copy(alpha = if (dark) 0.72f else 0.76f),
                socialContainer = socialContainer,
                socialContent = socialContent,
                socialBorder = socialBorder,
                socialSubtleBadgeBg = Color(0xFF0066FF).copy(alpha = 0.11f),
                socialSubtleBadgeText = Color(0xFF084298),
                primaryDisabledContainer = if (dark) Color(0xFF171C26) else Color(0xFFE3E8F0),
                primaryDisabledContent = if (dark) Color(0xFF828CA1) else Color(0xFF565E6E),
                primaryBadgeBg = palette.onAccent.copy(alpha = 0.14f),
                primaryBadgeText = palette.onAccent,
                divider = if (hc) palette.outlineStrong else palette.onSurface.copy(alpha = if (dark) 0.10f else 0.12f),
                error = palette.error.ensureContrast(canvasBase, MorphicAccessibilityTokens.minTextContrast),
                errorSurface = palette.error.copy(alpha = if (dark) 0.11f else 0.08f),
                errorBorder = palette.error.copy(alpha = if (hc) 1f else 0.34f),
                warning = warning,
                warningSurface = warning.copy(alpha = if (dark) 0.11f else 0.09f),
                warningBorder = warning.copy(alpha = if (hc) 1f else 0.34f),
                success = success,
                successSurface = success.copy(alpha = if (dark) 0.11f else 0.08f),
                successBorder = success.copy(alpha = if (hc) 1f else 0.34f),
                modalContainer = if (dark) Color(0xFF11151E) else Color.White,
                modalBorder = if (hc) palette.outlineStrong else {
                    if (dark) Color(0xFF252C3B) else Color(0xFFD5DCE6)
                },
                autofillHighlight = palette.accent.copy(alpha = 0.16f),
            )
        }
    }
}

@Composable
fun rememberAuthColors(): AuthColorTokens {
    val palette = Morphic.palette
    return remember(palette) { AuthColorTokens.from(palette) }
}

/** Escala de espaçamento (grade de 4dp alinhada a [MorphicSpacingTokens]). */
object AuthSpacingTokens {
    val xxs: Dp = MorphicSpacingTokens.xs       // 4dp
    val xs: Dp = MorphicSpacingTokens.sm        // 8dp
    val sm: Dp = MorphicSpacingTokens.md        // 12dp
    val md: Dp = MorphicSpacingTokens.lg        // 16dp
    val lg: Dp = MorphicSpacingTokens.xl        // 24dp
    val xl: Dp = MorphicSpacingTokens.xxl       // 32dp
    val xxl: Dp = 44.dp
    val maxFormWidth: Dp = 408.dp
    val minTouchTarget: Dp = MorphicAccessibilityTokens.minTouchTarget // 48dp
    val controlHeight: Dp = 52.dp
    val fieldMinHeight: Dp = 50.dp
}

/** Formas contidas de precisão editorial (sem arredondamento exagerado). */
object AuthShapeTokens {
    val controlRadius: Dp = 10.dp
    val modalRadius: Dp = 16.dp
    val control: CornerBasedShape = RoundedCornerShape(controlRadius)
    val notice: CornerBasedShape = RoundedCornerShape(10.dp)
    val tag: CornerBasedShape = RoundedCornerShape(6.dp)
    val modal: CornerBasedShape = RoundedCornerShape(modalRadius)
}

/** Elevação sutil e funcional (evita sombras decorativas exageradas). */
object AuthElevationTokens {
    val flat: MorphicElevation = MorphicElevation.Flat
    val modal: MorphicElevation = MorphicElevation.Modal
    val hairlineStroke: Dp = 1.dp
    val focusedStroke: Dp = 1.5.dp
    val highContrastStroke: Dp = MorphicAccessibilityTokens.highContrastOutlineWidth
}

/** Tipografia editorial da autenticação, com hierarquia clara e suporte a fontScale. */
object AuthTypographyTokens {
    val brandWordmark = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.2).sp,
    )
    val headline = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.6).sp,
    )
    val headlineExpanded = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp,
    )
    val subtitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    )
    val fieldLabel = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    )
    val fieldInput = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    )
    val button = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    )
    val actionLink = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    )
    val caption = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.15.sp,
    )
    val microTag = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.1.sp,
    )
}

/** Curvas e tempos consistentes de entrada e feedback de estado. */
object AuthMotionTokens {
    const val entranceDurationMs: Int = MorphicMotionTokens.durationStandard // 240ms
    const val entranceStaggerMs: Int = 45
    const val stateDurationMs: Int = MorphicMotionTokens.durationQuick       // 160ms
    val entranceEasing = MorphicMotionTokens.easeOut
}
