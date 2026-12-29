# Compatibilidade — FP Morphic

## Ambiente real do FPedit

- `minSdk = 31` (Android 12)
- `targetSdk = 37`
- `compileSdk = 37`
- Kotlin `2.2.10` / AGP `9.5.3` / Compose BOM `2026.05.01` / Navigation 3 `1.1.2` / Media3 `1.11.1`

## Recursos por versão do Android

| Recurso | API mínima | Comportamento em versões anteriores ou fallback |
|---|---|---|
| `MorphicSurface` (gradientes, luz, borda, microtextura 64×64) | API 31+ | Nativamente suportado em toda a faixa do app |
| Shader AGSL `SATIN_AGSL` (`RuntimeShader`) | API 33+ (apenas nível `Ultra`) | Isolado em `MorphicAgslLayer` (`@RequiresApi(33)`); API 31–32 e falhas de compilação usam brushes Compose + tile procedural |
| `PowerManager.currentThermalStatus` / listener | API 29+ | Suportado em todo `minSdk 31+`, protegido por `runCatching` |
| `FrameMetrics` em `HandlerThread` dedicada | API 24+ | Suportado em todo `minSdk 31+`, ativado apenas no modo `Auto` |
| `HapticFeedbackType` semânticos (Compose) | API 31+ | Delega ao sistema; respeita configurações globais e possui rate limiter |
| `preferredFrameRate(FrameRateCategory.High)` | API 35+ (ARR) | Tratado como no-op/dica pela plataforma quando indisponível |

## Form factors suportados

- Smartphones retrato (`Compact < 600dp`): barra ancorada, rótulo abaixo do ícone.
- Dobráveis abertos e tablets pequenos (`Medium 600–839dp`): barra flutuante centralizada (`maxWidth = 560dp`).
- Tablets e desktop (`Expanded ≥ 840dp`): barra flutuante centralizada (`maxWidth = 640dp`) ou `MorphicNavigationRail` via `MorphicNavigation`.
- Orientação paisagem (`compactHeight < 480dp`): barra compacta (`48dp`) com rótulo ao lado do ícone.
- Grade de `TemplatesScreen`: `StaggeredGridCells.Adaptive(minSize = 168.dp)` adapta o número de colunas automaticamente.
- Insets de status bar, navigation bar, gestos e teclado (`imePadding`) respeitados.
