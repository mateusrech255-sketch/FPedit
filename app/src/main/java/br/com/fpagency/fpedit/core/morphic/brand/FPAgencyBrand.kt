package br.com.fpagency.fpedit.core.morphic.brand

import br.com.fpagency.fpedit.core.designsystem.theme.BackgroundDark
import br.com.fpagency.fpedit.core.designsystem.theme.BackgroundLight
import br.com.fpagency.fpedit.core.designsystem.theme.ErrorDark
import br.com.fpagency.fpedit.core.designsystem.theme.ErrorLight
import br.com.fpagency.fpedit.core.designsystem.theme.OnBackgroundDark
import br.com.fpagency.fpedit.core.designsystem.theme.OnBackgroundLight
import br.com.fpagency.fpedit.core.designsystem.theme.OnErrorDark
import br.com.fpagency.fpedit.core.designsystem.theme.OnErrorLight
import br.com.fpagency.fpedit.core.designsystem.theme.OnPrimaryDark
import br.com.fpagency.fpedit.core.designsystem.theme.OnPrimaryLight
import br.com.fpagency.fpedit.core.designsystem.theme.OnSurfaceVariantDark
import br.com.fpagency.fpedit.core.designsystem.theme.OnSurfaceVariantLight
import br.com.fpagency.fpedit.core.designsystem.theme.PrimaryDark
import br.com.fpagency.fpedit.core.designsystem.theme.PrimaryLight
import br.com.fpagency.fpedit.core.designsystem.theme.SurfaceDark
import br.com.fpagency.fpedit.core.designsystem.theme.SurfaceLight
import br.com.fpagency.fpedit.core.designsystem.theme.SurfaceVariantDark
import br.com.fpagency.fpedit.core.designsystem.theme.SurfaceVariantLight
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicBrand

/**
 * Identidade institucional FP Agency para o FP Morphic.
 *
 * **Nenhuma cor nova é definida aqui**: todas apontam para as cores oficiais já existentes em
 * `core/designsystem/theme/Color.kt` (ciano da marca `#00D8F5`, canvas `#0A0B0E`, etc.).
 * Este é o único arquivo que acopla o design system ao FPedit; ao extrair o FP Morphic para outro app,
 * basta criar um `MorphicBrand` equivalente.
 */
val FPAgencyBrand: MorphicBrand = MorphicBrand(
    accentDark = PrimaryDark,
    onAccentDark = OnPrimaryDark,
    accentLight = PrimaryLight,
    onAccentLight = OnPrimaryLight,
    canvasDark = BackgroundDark,
    surfaceDark = SurfaceDark,
    surfaceHighDark = SurfaceVariantDark,
    onSurfaceDark = OnBackgroundDark,
    onSurfaceMutedDark = OnSurfaceVariantDark,
    canvasLight = BackgroundLight,
    surfaceLight = SurfaceLight,
    surfaceHighLight = SurfaceVariantLight,
    onSurfaceLight = OnBackgroundLight,
    onSurfaceMutedLight = OnSurfaceVariantLight,
    errorDark = ErrorDark,
    onErrorDark = OnErrorDark,
    errorLight = ErrorLight,
    onErrorLight = OnErrorLight,
)
