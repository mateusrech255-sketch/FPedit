# Arquitetura — FP Morphic

No FPedit, o FP Morphic reside isolado em `app/src/main/java/br/com/fpagency/fpedit/core/morphic/`, preparado para extração futura como módulo Gradle independente (`:designsystem:morphic`).

## Estrutura real de pacotes

```text
core/morphic/
├── accessibility/   # Auditoria WCAG 2.2 e helpers semânticos
├── brand/           # Único acoplamento ao FPedit (FPAgencyBrand)
├── components/      # Surface, Card, Container, Panel, Buttons, Controls, Inputs, Feedback, Overlays, Toolbar, Dock, Handle
├── context/         # MorphicContextEngine determinístico + ProvideMorphicContext
├── diagnostics/     # MorphicDiagnosticSnapshot local sob demanda
├── editor/          # Componentes especializados para edição de vídeo
├── gestures/        # MorphicDragThresholdTracker e swipe direcional
├── haptics/         # MorphicHaptics e rate limiter MorphicHapticGate
├── interaction/     # Press state, deformação em GPU, focus ring, click/select sem ripple
├── materials/       # Catálogo (8 variantes), MorphicSurfaceStyle, texturas 64x64, AGSL Satin e ModifierNode
├── motion/          # MorphicMotionPolicy + observer de ANIMATOR_DURATION_SCALE
├── navigation/      # MorphicBar, MorphicBarGeometry, MorphicBarMetrics, MorphicTabs, MorphicNavigationRail, MorphicNavigation
├── performance/     # MorphicQuality, Governor com histerese, SignalMonitor (FrameMetrics) e WorkloadRegistry
├── physics/         # Amortecimento dinâmico, deslocamento elástico tanh e shape morphing
├── theme/           # MorphicTheme, CompositionLocals e MorphicWindowClass
└── tokens/          # Todos os design tokens centralizados
```

## Ponte com o tema legado e Feature Flag

- `core/designsystem/theme/Theme.kt` envolve o app em `MorphicTheme(brand = FPAgencyBrand, ...)` e expõe `LocalMorphicEnabled`.
- Quando `morphicEnabled = true`, o `ColorScheme` do Material 3 é derivado de `Morphic.palette` para manter coerência nos diálogos e componentes legados.
- Quando `morphicEnabled = false`, as telas preservam os componentes clássicos do FPedit.
- Nenhum ViewModel existente teve seu construtor alterado.
