# Acessibilidade — FP Morphic

Referência complementar: **WCAG 2.2 AA** (e AAA no modo `HighContrast`).

## Garantias implementadas

- **Contraste verificado por testes automatizados:** `MorphicPalette.auditContrast()` valida `onSurface`, `onSurfaceMuted` e `accentOnSurface` ≥ `4.5:1` nos 5 modos (`Dark`, `Amoled`, `Light`, `HighContrast`, `Adaptive`), e ≥ `7.0:1` em `HighContrast` claro e escuro.
- **Alvos de toque ≥ 48dp:** `morphicClickable` e controles (`Switch`, `Checkbox`, `RadioButton`, `Slider`, `IconButton`, `MorphicBarItemView`) aplicam `minimumInteractiveComponentSize()` / `minTouchTarget = 48.dp`.
- **Alternativas não-cromáticas:** seleção usa borda + peso tipográfico + estado elevado; `MorphicSwitch` usa glifos (traço/anel); `MorphicCheckbox` usa check vetorial; `MorphicTextField` em erro combina ícone, borda, texto e semântica `error`.
- **TalkBack e semântica:** `Role.Tab`/`Button`/`Switch`/`Checkbox`/`RadioButton`, `heading()`, `liveRegion = Polite` em notificações, `progressBarRangeInfo` e `setProgress` em sliders, `contentDescription` obrigatório em `MorphicIconButton`, `morphicSelectionSemantics(...)`.
- **Foco de teclado/D-pad:** `Modifier.morphicFocusRing(...)` desenha anel de foco de `2dp` com contraste adequado.
- **Escala de fonte:** todos os estilos tipográficos usam `sp`; `MorphicBarMetrics.resolve` aumenta a altura da barra conforme `fontScale` para evitar corte de texto.
- **Redução de movimento:** respeita tanto a preferência do usuário em *Eu → FP Morphic* quanto `ANIMATOR_DURATION_SCALE` do Android, desativando overshoot, esticamento, shimmer e rotações contínuas.
- **Alto contraste do sistema:** `MorphicThemeMode.Adaptive` lê `high_text_contrast_enabled` e força `MorphicMaterials.Matte` com contornos de `2dp`.
