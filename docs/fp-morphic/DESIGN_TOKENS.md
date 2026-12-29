# Design Tokens — FP Morphic

Todos os tokens estão centralizados em:
- `core/morphic/tokens/MorphicColorTokens.kt`
- `core/morphic/tokens/MorphicDesignTokens.kt`

## Color Tokens e identidade da marca

O sistema **não** embute cores institucionais. Ele recebe uma `MorphicBrand` do aplicativo hospedeiro (`brand/FPAgencyBrand.kt` reutiliza exatamente `PrimaryDark` `#00D8F5`, `BackgroundDark` `#0A0B0E`, `SurfaceDark` `#0E1015`, etc. de `core/designsystem/theme/Color.kt`).

Modos suportados (`MorphicThemeMode`):
- `Dark` (Dark Studio)
- `Amoled` (canvas `#000000`)
- `Light` (Light Editorial)
- `HighContrast` (contraste reforçado ≥ 7.0:1)
- `Adaptive` (segue modo escuro e alto contraste do sistema)

A função `Color.ensureContrast(background, target)` ajusta apenas a luminosidade em direção ao polo oposto do fundo para garantir legibilidade (`accentOnSurface` e `onSurfaceMuted` ≥ 4.5:1).

## Demais grupos de tokens

| Grupo | Objeto | Valores principais |
|---|---|---|
| Forma | `MorphicShapeTokens` | `xs=6dp`, `sm=10dp`, `md=16dp`, `lg=24dp`, `xl=32dp`, `shapePill` |
| Espaçamento | `MorphicSpacingTokens` | Grade 4dp: `0, 2, 4, 8, 12, 16, 24, 32dp` |
| Elevação | `MorphicElevation` | `Flat (0dp)`, `Raised (2dp)`, `Floating (6dp)`, `Overlay (12dp)`, `Modal (20dp)` |
| Tipografia | `MorphicTypographyTokens` | `barLabel (11sp)`, `label (12sp)`, `body (14sp)`, `button (14sp)`, `title (18sp)` |
| Movimento | `MorphicMotionTokens` | `instant=90ms`, `quick=160ms`, `standard=240ms`, `emphasized=360ms`, `max=400ms` |
| Física | `MorphicPhysicsTokens` | Molas `press`, `release`, `settle`, `morph`, `gentle`; `indicatorMaxStretch=0.32f`, `crestHeight=5dp` |
| Interação | `MorphicInteractionTokens` | `pressScaleX=0.03f`, `pressScaleY=0.05f`, `hapticMinIntervalMs=45ms`, `gestureThreshold=24dp` |
| Acessibilidade | `MorphicAccessibilityTokens` | `minTouchTarget=48dp`, `minTextContrast=4.5f`, `minNonTextContrast=3.0f`, `enhancedContrast=7.0f` |
| Desempenho | `MorphicPerformanceTokens` | Orçamentos para `60/90/120/144/165 Hz`, janela 120 quadros, limiares de jank `10% / 3%` |
