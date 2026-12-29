# Motion Engine — FP Morphic

Implementado em:
- `core/morphic/motion/MorphicMotion.kt` (`MorphicMotionPolicy`, `rememberSystemAnimatorScale`)
- `core/morphic/physics/MorphicPhysics.kt` (`MorphicSpringPhysics`, `rememberMorphicAnimatedCornerRadius`, `rememberMorphicAnimatedShape`)

## Princípios

- Todas as animações usam `Animatable` ou specs interrompíveis: um novo toque/seleção cancela o curso atual preservando velocidade, sem saltos visuais.
- Nenhuma duração de transição excede `MorphicMotionTokens.durationMax` (`400ms`).
- `rememberSystemAnimatorScale()` observa `Settings.Global.ANIMATOR_DURATION_SCALE` por `ContentObserver` (sem polling).

## Comportamento da política

| Condição | `springSpec(...)` | `tweenSpec(...)` |
|---|---|---|
| `animatorScale <= 0f` | `snap()` (instantâneo) | `snap()` |
| `reducedMotion = true` | `tween(90ms, easeOut)` (sem overshoot) | `tween(durationMs)` |
| Normal | `spring(dampingFor(token), token.stiffness)` | `tween(scaled(durationMs).coerceAtMost(400ms))` |

O amortecimento efetivo interpola de `1.0` (crítico) até `token.dampingRatio` conforme `quality.features.motionIntensity` (`0.35` em `Essential`, `0.75` em `Balanced`, `1.0` em `Advanced`/`Ultra`).

## Física pura

- `MorphicSpringPhysics.dynamicDamping(baseDamping, velocity)` aumenta levemente o amortecimento em gestos muito rápidos.
- `MorphicSpringPhysics.elasticDisplacement(delta, resistance, maxDisplacement)` aplica compressão assintótica via `tanh` em limites de gesto.
