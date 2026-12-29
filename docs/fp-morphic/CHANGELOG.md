# Changelog — FP Morphic

## 1.0.0 — 2026-12-28 (FPedit)

### Adicionado
- Estrutura modular `core/morphic/` com **29 arquivos Kotlin** organizados em `tokens`, `brand`, `materials`, `motion`, `physics`, `interaction`, `gestures`, `haptics`, `context`, `performance`, `accessibility`, `diagnostics`, `theme`, `components`, `navigation` e `editor`.
- 8 variantes de materiais (`Core`, `Satin`, `Carbon`, `Ceramic`, `Titanium`, `Aurora`, `Matte`, `Adaptive`), 3 microtexturas procedurais determinísticas (tiles 64×64) e shader AGSL `SATIN_AGSL` (API 33+) com fallback automático.
- Governador adaptativo (`Essential`, `Balanced`, `Advanced`, `Ultra`, `Auto`) com tetos térmicos, bateria, memória, carga multimídia, `FrameMetrics` em `HandlerThread` dedicada e histerese.
- `MorphicContextEngine` determinístico (sem IA/ML/NPU) com proteção de fidelidade cromática para `Editor` e `Export`.
- `MorphicBar` com **Morphic Crest**, arrasto horizontal com háptico, modo rolável com atenuação de borda, painel contextual expansível e geometria adaptativa (`Docked`/`Floating`).
- Ecossistema completo de componentes reutilizáveis e componentes especializados de vídeo (`MorphicTimeline`, `MorphicEditingDock`, `MorphicContextualTools`, `MorphicPlaybackControls`, `MorphicMediaInspector`, `MorphicKeyframeEditor`, `MorphicAudioMixer`, `MorphicEffectsPanel`, `MorphicExportInterface`, `MorphicMediaBrowser`).
- Ponte com `FPeditTheme`, feature flag `LocalMorphicEnabled`, persistência DataStore e seção **FP Morphic Design System** em `MeScreen` (com diagnóstico local em tempo real).
- Suíte de testes unitários (+26 novos testes; 203/203 aprovados), microbenchmark JVM e testes instrumentados Compose (`MorphicComponentsUiTest.kt`).
- Documentação oficial completa em `docs/fp-morphic/`.
