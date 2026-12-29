# Filosofia de Design — FP Morphic

> *Beyond Glass. Beyond Static.*  
> Conceito central: **Adaptive Digital Matter**

## O que o FP Morphic é (e o que não é)

O FP Morphic busca identidade reconhecível pelo comportamento da superfície e da interação, preservando legibilidade, desempenho e a identidade cromática institucional da FP Agency. Não replica:
- Apple Liquid Glass / Liquid Bar
- Glassmorphism baseado em desfoque contínuo pesado
- Neumorphism de baixo contraste
- Material Design ou Fluent Design padrão
- Interfaces holográficas ou neon excessivo

## Os oito pilares

1. **Adaptive Geometry:** componentes alteram forma e densidade conforme classe de janela, orientação, escala de fonte e estado da tarefa (ex.: `MorphicBar` ancorada em smartphones retrato e flutuante/centralizada em janelas largas; `MorphicFloatingButton` círculo ↔ pílula).
2. **Digital Matter:** superfícies sólidas, acetinadas, minerais ou escovadas com microtexturas procedurais discretas e iluminação direcional sem depender de transparência excessiva.
3. **Contextual Intelligence:** `MorphicContextEngine` adapta material, barra e orçamento gráfico por regras determinísticas (zero IA/ML/NPU para tarefas simples).
4. **Physical Motion:** molas interrompíveis e reversíveis (`Animatable`) que preservam velocidade e respeitam a escala de animações do sistema e a preferência de redução de movimento.
5. **Dynamic Illumination:** luz direcional e borda inteligente reagem ao estado de pressão e seleção.
6. **Spatial Hierarchy:** cinco níveis discretos de elevação (`Flat`, `Raised`, `Floating`, `Overlay`, `Modal`) comunicam profundidade funcional.
7. **Tactile Interaction:** compressão anisotrópica em GPU (`graphicsLayer`) sincronizada com hápticos nativos opcionais e limitados em frequência.
8. **Performance First:** em aplicativos multimídia como o FPedit, reprodução, scrubbing, exportação e IA têm prioridade absoluta sobre efeitos decorativos.
