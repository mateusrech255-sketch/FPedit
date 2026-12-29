# FP Morphic Design System

**Desenvolvedora:** FP Agency  
**Slogan:** *Beyond Glass. Beyond Static.*  
**Conceito central:** *Adaptive Digital Matter*  
**Implementação inicial:** FPedit (`br.com.fpagency.fpedit.core.morphic`)

FP Morphic é a linguagem de design proprietária da FP Agency. Em vez de reproduzir estéticas de vidro genérico ou superfícies estáticas, trata a interface como matéria digital adaptativa cuja geometria, material, iluminação, física e orçamento gráfico respondem deterministicamente ao contexto e às interações do usuário.

## Índice da documentação

1. [DESIGN_PHILOSOPHY.md](./DESIGN_PHILOSOPHY.md) — Visão, pilares e diferenciação visual.
2. [DESIGN_TOKENS.md](./DESIGN_TOKENS.md) — Tokens centralizados (cor, tipografia, forma, espaçamento, elevação, movimento, física, interação, acessibilidade e desempenho).
3. [ARCHITECTURE.md](./ARCHITECTURE.md) — Organização modular e fronteira de marca (`MorphicBrand`).
4. [MATERIAL_ENGINE.md](./MATERIAL_ENGINE.md) — Variantes de material, resolução tonal, texturas procedurais e shader AGSL com fallback.
5. [MOTION_ENGINE.md](./MOTION_ENGINE.md) — Molas, amortecimento dinâmico, *shape morphing* e redução de movimento.
6. [TOUCH_ENGINE.md](./TOUCH_ENGINE.md) — Compressão tátil, gestos direcionais e háptico com rate limiting.
7. [PERFORMANCE_ENGINE.md](./PERFORMANCE_ENGINE.md) — Morphic Essential/Balanced/Advanced/Ultra/Auto, governador com histerese e prioridade multimídia.
8. [COMPONENTS.md](./COMPONENTS.md) — Catálogo de componentes gerais, Morphic Bar e componentes especializados de edição de vídeo.
9. [ACCESSIBILITY.md](./ACCESSIBILITY.md) — WCAG 2.2 AA/AAA, TalkBack, foco, alvos táteis e alternativas não-cromáticas.
10. [INTEGRATION_GUIDE.md](./INTEGRATION_GUIDE.md) — Como integrar e reutilizar em outros apps da FP Agency.
11. [COMPATIBILITY.md](./COMPATIBILITY.md) — Matriz de versões Android (`minSdk 31`, `targetSdk 37`), APIs opcionais e fallbacks.
12. [BENCHMARKS.md](./BENCHMARKS.md) — Resultados reais medidos antes e depois no FPedit.
13. [CHANGELOG.md](./CHANGELOG.md) — Registro da entrega inicial.
14. [ROADMAP.md](./ROADMAP.md) — Evoluções futuras e extração para módulo Gradle compartilhado.
