package br.com.fpagency.fpedit.feature.editor.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.editor.MorphicEditingDock
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBarItem

/**
 * Abas principais (Nível 1) da barra de ferramentas inferior estilo CapCut.
 */
enum class EditorBottomTab(val label: String, val icon: ImageVector) {
    EDIT("Editar", Icons.Rounded.ContentCut),
    AUDIO("Áudio", Icons.Rounded.Audiotrack),
    TEXT("Texto", Icons.Rounded.TextFields),
    STICKERS("Stickers", Icons.Rounded.EmojiEmotions),
    EFFECTS("Efeitos", Icons.Rounded.AutoAwesome),
    ADJUST("Ajustar", Icons.Rounded.Tune),
    LAYER("Camada", Icons.Rounded.Layers),
    SUBTITLES("Legendas", Icons.Rounded.ClosedCaption),
    RATIO("Proporção", Icons.Rounded.AspectRatio),
    BACKGROUND("Plano de fundo", Icons.Rounded.Wallpaper)
}

/**
 * Barra principal inferior (Nível 1) estilo CapCut.
 */
@Composable
fun EditorBottomBar(
    modifier: Modifier = Modifier,
    selectedTab: EditorBottomTab? = null,
    onTabSelected: (EditorBottomTab) -> Unit = {},
) {
    if (LocalMorphicEnabled.current) {
        val dockItems = remember {
            EditorBottomTab.entries.map { tab ->
                MorphicBarItem(
                    key = tab.name,
                    label = tab.label,
                    icon = tab.icon,
                )
            }
        }
        MorphicEditingDock(
            items = dockItems,
            selectedIndex = selectedTab?.ordinal,
            onSelect = { index -> onTabSelected(EditorBottomTab.entries[index]) },
            modifier = modifier,
        )
        return
    }

    val scrollState = rememberScrollState()

    Surface(
        color = Color(0xFF0B0C10),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(thickness = 0.8.dp, color = Color(0xFF1A1C24))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .heightIn(min = 66.dp)
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorBottomTab.entries.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val tint = if (isSelected) Color(0xFF00D8F5) else Color.White.copy(alpha = 0.90f)
                    val textColor = if (isSelected) Color(0xFF00D8F5) else Color.White.copy(alpha = 0.78f)

                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) Color(0xFF181B24) else Color.Transparent)
                            .clickable { onTabSelected(tab) }
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tab.label,
                            color = textColor,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EditorBottomBarPreview() {
    var selectedTab by remember { mutableStateOf<EditorBottomTab?>(EditorBottomTab.EDIT) }
    FPeditTheme(darkTheme = true) {
        EditorBottomBar(
            selectedTab = selectedTab,
            onTabSelected = { selectedTab = it }
        )
    }
}
