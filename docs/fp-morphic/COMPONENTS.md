# Catálogo de Componentes — FP Morphic

## Fundações e superfícies (`core/morphic/components/`)
- `MorphicSurface`, `MorphicCard`, `MorphicContainer`, `MorphicPanel`, `rememberMorphicSurfaceStyle`

## Ações
- `MorphicButton` (`Primary`, `Secondary`, `Tonal`, `Destructive`, `loading`)
- `MorphicIconButton` (alvo mínimo 48dp, `contentDescription` obrigatório)
- `MorphicFloatingButton` (*shape morphing* círculo ↔ pílula)

## Controles e seleção
- `MorphicSwitch` (polegar elástico + glifos traço/anel)
- `MorphicCheckbox` (check vetorial animado)
- `MorphicRadioButton` (núcleo elástico por mola)
- `MorphicSlider` e `MorphicRangeSlider` (háptico em extremos/passos + semântica `setProgress`)
- `MorphicChip` (seleção com borda + peso tipográfico)
- `MorphicBadge` (ponto ou contagem até `99+`)

## Entrada de dados
- `MorphicTextField` (foco iluminado + erro com ícone, borda, texto e semântica)
- `MorphicSearchBar` (pílula com botão de limpeza acessível)

## Feedback, painéis e sobreposições
- `MorphicLoading`, `MorphicProgress`, `MorphicSkeleton` (animados em fase de desenho; estáticos sob redução de movimento)
- `MorphicDialog`, `MorphicBottomSheet`, `MorphicDrawer`
- `MorphicMenu`, `MorphicContextMenu`, `MorphicDropdown`, `MorphicTooltip`
- `MorphicNotification`, `MorphicSnackbar`, `MorphicSnackbarHost`
- `MorphicToolbar`, `MorphicDock`, `MorphicGestureHandle`

## Navegação (`core/morphic/navigation/`)
- `MorphicBar` — barra proprietária com **Morphic Crest** (deformação da borda superior sobre o item ativo), brilho localizado, esticamento por velocidade, arrasto horizontal com háptico, modo `scrollable`, painel contextual expansível, atenuação suave da crista perto de cantos arredondados e geometria adaptativa (`Docked` em telefones retrato / `Floating` em janelas largas).
- `MorphicSelectionIndicator`, `MorphicTabs`, `MorphicNavigationRail`, `MorphicNavigation`.

## Especializados de edição de vídeo (`core/morphic/editor/MorphicVideoComponents.kt`)
- `MorphicTimeline` / `MorphicVideoTimeline` (superfície `Carbon` + `FrameRateCategory.High` + `MorphicWorkload.Playback`)
- `MorphicEditingDock` (dock Nível 1 rolável sobre `MorphicBar`)
- `MorphicContextualTools` (barra Nível 2 com botão fixo `<`)
- `MorphicPlaybackControls` (timecode tabular `tnum` + transporte tátil)
- `MorphicMediaInspector`, `MorphicKeyframeEditor`, `MorphicAudioMixer`, `MorphicEffectsPanel`, `MorphicExportInterface` (`MorphicWorkload.Intensive`), `MorphicMediaBrowser`.
