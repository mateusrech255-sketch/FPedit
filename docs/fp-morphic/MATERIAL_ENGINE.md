# Material Engine — FP Morphic

Implementado em `core/morphic/materials/`:
- `MorphicMaterial.kt`: definição paramétrica e resolução pura `MorphicSurfaceStyle.resolve(...)`.
- `MorphicTexturesAndShaders.kt`: cache procedural determinístico 64×64 e shader AGSL `SATIN_AGSL`.
- `MorphicSurfaceModifier.kt`: `Modifier.morphicSurface(style, press)` implementado como `DrawModifierNode` (cache de `Outline` e `Brush`es; zero alocação por quadro; leitura de `press.progress` apenas na fase de desenho).

## Variantes oficiais

| Variante | Tom | Rugosidade | Textura | Uso típico |
|---|---|---|---|---|
| `Core` | 0.45 | 0.50 | None | Base equilibrada |
| `Satin` | 0.55 | 0.25 | None | Ações primárias e destaques |
| `Carbon` | 0.20 | 0.70 | Weave | Editor de vídeo, timeline e docks (mínimo reflexo) |
| `Ceramic` | 0.65 | 0.10 | Grain | Superfícies polidas |
| `Titanium` | 0.60 | 0.40 | Brushed | Superfícies metálicas em `Ultra` |
| `Aurora` | 0.50 | 0.35 | Grain | Estados selecionados |
| `Matte` | 0.50 | 1.00 | None | Alto contraste, `Essential`, campos de texto |
| `Adaptive` | contextual | contextual | contextual | Resolvido por qualidade, contraste e seleção |

## Microtexturas e AGSL com fallback

- Tiles 64×64 (~16 KB) gerados uma vez por processo com hash inteiro determinístico (`Grain`, `Weave`, `Brushed`).
- No nível `Ultra` e API 33+, `MorphicAgslLayer` (isolada em `@RequiresApi(33)`) executa o shader `SATIN_AGSL` em uma única passada.
- Qualquer falha de compilação marca `MorphicShaders.markFailed(t)` e ativa automaticamente o caminho de fallback Compose para todo o processo.
- Em `Essential` ou `HighContrast`: sombra = `0dp`, sem brilho, sem textura e sem shader.
