# Guia de Integração — FP Morphic

## 1. Definir a identidade do aplicativo (`MorphicBrand`)

```kotlin
val MeuAppBrand = MorphicBrand(
    accentDark = PrimaryDark,
    onAccentDark = OnPrimaryDark,
    accentLight = PrimaryLight,
    onAccentLight = OnPrimaryLight,
    // ... cores oficiais do app hospedeiro
)
```

## 2. Envolver a raiz com `MorphicTheme`

No FPedit, `FPeditTheme` (`core/designsystem/theme/Theme.kt`) já faz essa ponte e expõe `LocalMorphicEnabled` como feature flag em runtime.

## 3. Declarar contexto nas telas

```kotlin
ProvideMorphicContext(
    screen = MorphicScreenKind.Editor,
    editingState = if (isPlaying) MorphicEditingState.RealTimePlayback else MorphicEditingState.TimelineEditing,
    contentType = MorphicContentType.Video,
) {
    // Conteúdo da tela
}
```

## 4. Usar a `MorphicBar` ou `MorphicNavigation`

```kotlin
MorphicBar(
    items = listOf(
        MorphicBarItem("edit", "Editar", Icons.Rounded.Edit),
        MorphicBarItem("inbox", "Inbox", Icons.Rounded.Email, badge = MorphicBarBadge.Dot),
    ),
    selectedIndex = selectedTab,
    onSelect = { selectedTab = it },
    style = LocalMorphicContext.current.barStyle,
    material = LocalMorphicContext.current.recommendedMaterial,
)
```

## 5. Diagnóstico local e preferências do usuário

No FPedit, a seção **Eu → FP Morphic Design System** persiste no DataStore:
- Feature flag `morphicEnabled`
- Modo visual `morphicThemeMode` (`dark`, `amoled`, `light`, `high_contrast`, `adaptive`)
- Nível adaptativo `morphicQualityMode` (`auto`, `essential`, `balanced`, `advanced`, `ultra`)
- `morphicHapticsEnabled`
- `morphicReduceMotion`

## 6. Reutilização em outros apps da FP Agency

Como nenhum arquivo fora de `core/morphic/brand/FPAgencyBrand.kt` referencia cores ou modelos do FPedit, o pacote `core/morphic/` (exceto `brand/`) pode ser movido diretamente para um módulo Gradle `:designsystem:morphic`.
