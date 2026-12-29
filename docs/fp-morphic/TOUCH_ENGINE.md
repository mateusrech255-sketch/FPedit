# Touch & Haptics Engine — FP Morphic

Implementado em:
- `core/morphic/interaction/MorphicInteraction.kt`
- `core/morphic/haptics/MorphicHaptics.kt`
- `core/morphic/gestures/MorphicGestures.kt`

## Resposta visual ao toque

- `MorphicPressState` anima `0f..1f` por mola (`press` / `release`) sem causar recomposição: `progress` é lido apenas em `graphicsLayer` (`morphicPressDeform`) e `DrawModifierNode` (`morphicSurface`).
- Compressão anisotrópica controlada (`pressScaleX = 3%`, `pressScaleY = 5%`) com escurecimento sutil da superfície.
- Não há simulação de sensibilidade à pressão como recurso universal.
- Sem ripple padrão: a resposta vem da deformação da matéria + iluminação.

## Resposta háptica nativa e segura

`MorphicHaptics` delega ao `LocalHapticFeedback` do Compose (respeita a preferência global do Android) e é protegido pelo `MorphicHapticGate` (`hapticMinIntervalMs = 45ms`), evitando vibrações contínuas excessivas.

| Evento | `HapticFeedbackType` |
|---|---|
| `Selection` | `SegmentTick` |
| `ToggleOn` / `ToggleOff` | `ToggleOn` / `ToggleOff` |
| `Confirm` / `Error` | `Confirm` / `Reject` |
| `Limit` | `GestureThresholdActivate` |
| `GestureTick` | `SegmentFrequentTick` |
| `LongPress` | `LongPress` |

## Gestos direcionais

`MorphicDragThresholdTracker` implementa histerese de reset (`0.5×`) para que cada cruzamento de limiar dispare um único evento/háptico por gesto.
