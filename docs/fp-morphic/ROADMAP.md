# Roadmap — FP Morphic

## Próximos passos recomendados

1. **Profiling em dispositivo físico desbloqueado:** executar `connectedDebugAndroidTest`, capturar traces Perfetto e validar p95/p99 de quadros no `SM-A346M` em 60 Hz e 120 Hz durante scroll da timeline, scrubbing, reprodução e troca de abas da `MorphicBar`.
2. **Macrobenchmark & Baseline Profiles:** adicionar módulo `:macrobenchmark` para medir tempo de startup e frame pacing do pipeline completo (`MorphicBar` + `EditorScreen`) e gerar Baseline Profile.
3. **Migração gradual de cores literais restantes:** o projeto ainda possui cores `Color(0xFF...)` legadas em painéis internos (`EditorToolPanels.kt`, `CapCutToolPanels.kt`, `AiLabComponents.kt`, etc.). Migrar incrementalmente para `Morphic.palette` e tokens semânticos conforme cada tela for evoluída.
4. **Extração para módulo Gradle compartilhado (`:designsystem:morphic`):** isolar `core/morphic/` (exceto `brand/FPAgencyBrand.kt`) em biblioteca reutilizável entre todos os aplicativos da FP Agency, com publicação interna e Screenshot Tests (Paparazzi/Roborazzi/Compose Preview Screenshot Testing).
5. **Testes visuais e TalkBack manual:** auditar visualmente os 5 modos (`Dark`, `Amoled`, `Light`, `HighContrast`, `Adaptive`), `fontScale = 1.6f`/`2.0f` e fluxos reais com TalkBack em smartphone, tablet e dobrável.
6. **Extensão do shader AGSL:** avaliar variantes procedurais leves (`Carbon` weave e `Titanium` brushed) apenas se o profiling em GPU comprovar ganho de tempo frente às texturas 64×64 cacheadas.
