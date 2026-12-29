# Adaptive Performance Engine — FP Morphic

Implementado em:
- `core/morphic/performance/MorphicQuality.kt` (`MorphicQuality`, `MorphicQualityMode`, `MorphicFeatures`, `MorphicWorkload`, `MorphicDeviceProfile`, `MorphicQualityGovernor`)
- `core/morphic/performance/MorphicPerformanceMonitor.kt` (`MorphicDeviceProbe`, `MorphicJankWindow`, `MorphicSignalMonitor`, `MorphicQualityController`)
- `core/morphic/performance/MorphicWorkload.kt` (`MorphicWorkloadRegistry`, `MorphicWorkloadEffect`)
- `core/morphic/context/MorphicContextEngine.kt` (`MorphicContextEngine`, `ProvideMorphicContext`)
- `core/morphic/diagnostics/MorphicDiagnostics.kt` (`MorphicDiagnosticSnapshot`)

## Níveis de qualidade

| Nível | Sombras | Textura | Sheen | Luz dinâmica | AGSL | Crista | Esticamento | Intensidade de movimento |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| `Essential` | Não | Não | Não | Não | Não | Não | Não | 0.35 |
| `Balanced` | 0.6× | Não | Sim | Sim | Não | Sim | Não | 0.75 |
| `Advanced` | 1.0× | Sim | Sim | Sim | Não | Sim | Sim | 1.00 |
| `Ultra` | 1.0× | Sim | Sim | Sim | Sim | Sim | Sim | 1.00 |

## Regras do governador (`Morphic Auto`)

1. **Teto duro (aplicado imediatamente):** interseção entre baseline do hardware, status térmico (`THERMAL_STATUS_*`), economia de bateria (teto `Balanced`), pressão crítica de memória (teto `Essential`) e carga multimídia (`Idle → Ultra`, `Playback → Balanced`, `Intensive → Essential`).
2. **Penalidade suave por jank (apenas `Auto`):** amostrada via `FrameMetrics` em `HandlerThread` dedicada (`morphic-frames`) com janela circular `BooleanArray` sem alocação. Se `jankRatio >= 10%` após `2.5s`, reduz 1 nível; recupera após `10s` com `jankRatio <= 3%`.
3. **Histerese de subida:** sobe apenas 1 nível por vez após `8s` sem queda, impedindo oscilação visual.
4. **Sem telemetria e sem benchmarks contínuos:** todos os sinais permanecem locais ao processo.

## Prioridade multimídia no FPedit

- `EditorScreen`: `RealTimePlayback` (`Playback → Balanced`) durante reprodução; `HeavyProcessing` (`Intensive → Essential`) durante gravação/processamento de clipe; zero efeitos sobre a superfície de vídeo.
- `ExportScreen`: `HeavyProcessing` (`Intensive → Essential`) durante validação/codificação Media3 Transformer.
- `AiLabScreen`, `TranscribeScreen`, `AudioConvertScreen`: `HeavyProcessing` enquanto houver processamento ativo.
