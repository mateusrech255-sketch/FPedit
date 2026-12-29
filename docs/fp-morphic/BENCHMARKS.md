# Benchmarks e Medições Reais — FP Morphic

> Todos os valores abaixo foram efetivamente coletados nesta sessão. Nenhuma métrica foi estimada ou inventada.

## 1. Linha de base vs. pós-implementação (Build e Testes JVM)

| Métrica | Antes (baseline) | Depois (FP Morphic) | Observação |
|---|---:|---:|---|
| `:app:compileDebugKotlin` | OK | OK | Sem erros |
| `:app:testDebugUnitTest` | 177 passed, 0 failed (17s) | **203 passed, 0 skipped, 0 failed** (19s) | +26 novos testes unitários (100% preservados) |
| `:app:compileDebugAndroidTestKotlin` | N/A | OK | 3 novos testes de UI Compose compilados |
| `:app:assembleDebug` | OK | OK | `app-debug.apk` = **319 MB** (inclui `sherpa-onnx-2.0.4.aar`, ML Kit e deps debug) |

## 2. Microbenchmark JVM de CPU pura (`MorphicEngineMicrobenchmarkTest`)

50.000 iterações após warm-up de 5.000 iterações. Última execução registrada em `TEST-br.com.fpagency.fpedit.core.morphic.MorphicEngineMicrobenchmarkTest.xml`:

| Operação | Execução 1 (ns/op) | Execução 2 (ns/op) | Guard rail (ns/op) |
|---|---:|---:|---:|
| `MorphicSurfaceStyle.resolve` | 1.532 ns | 2.436 ns | < 200.000 ns |
| `MorphicQualityGovernor.update` | 57 ns | 124 ns | < 50.000 ns |
| `MorphicContextEngine.evaluate` | 34 ns | 79 ns | < 50.000 ns |
| `MorphicBarGeometry.interpolate` | 17 ns | 37 ns | < 20.000 ns |

Em escala de quadro (60 Hz = 16.666.667 ns; 120 Hz = 8.333.333 ns; 165 Hz = 6.060.606 ns), todas as operações de núcleo ficam abaixo de **0,05%** do orçamento de um quadro de 165 Hz. (Execução em JVM de desktop não substitui profiling de GPU/raster em dispositivo físico.)

## 3. Dispositivo físico detectado

- **Modelo:** Samsung `SM-A346M` (`a34x`), SoC `MT6877`, ABI `arm64-v8a`
- **Android SDK:** 37 (suporta AGSL API 33+)
- **Tela:** `1080×2340`, densidade `450 dpi`, taxas suportadas `[60 Hz, 120 Hz]` (`hasArrSupport=false`)
- **Memória:** `MemTotal: 5.587.196 kB` (~5,3 GB)
- **Estado durante validação:** `isKeyguardShowing=true` (tela bloqueada). Por esse motivo, **não** foram coletados Perfetto, JankStats, frame timing de GPU ou execução de `connectedDebugAndroidTest` neste turno.
