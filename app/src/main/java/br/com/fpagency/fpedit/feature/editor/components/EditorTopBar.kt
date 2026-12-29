package br.com.fpagency.fpedit.feature.editor.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicSurface
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.interaction.morphicClickable
import br.com.fpagency.fpedit.core.morphic.interaction.morphicPressDeform
import br.com.fpagency.fpedit.core.morphic.interaction.rememberMorphicPressState
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicHaptics
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember

@Composable
fun EditorTopBar(
    canUndo: Boolean,
    canRedo: Boolean,
    onBackClick: () -> Unit,
    onUndoClick: () -> Unit,
    onRedoClick: () -> Unit,
    onExportClick: () -> Unit,
    modifier: Modifier = Modifier,
    resolutionText: String = "1080P 30fps",
    onResolutionClick: () -> Unit = {}
) {
    val morphicEnabled = LocalMorphicEnabled.current
    val haptics = LocalMorphicHaptics.current
    val barBg = if (morphicEnabled) Morphic.palette.surfaceLow else Color(0xFF0B0C10)
    val dividerColor = if (morphicEnabled) Morphic.palette.outline else Color(0xFF191B23)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .heightIn(min = 52.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Esquerda: Botão Fechar (X) + Desfazer / Refazer
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                IconButton(
                    onClick = {
                        if (morphicEnabled) haptics.perform(MorphicHapticEvent.Selection)
                        onBackClick()
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fechar Editor",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = {
                        if (morphicEnabled) haptics.perform(MorphicHapticEvent.Selection)
                        onUndoClick()
                    },
                    enabled = canUndo,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Desfazer",
                        tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.28f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = {
                        if (morphicEnabled) haptics.perform(MorphicHapticEvent.Selection)
                        onRedoClick()
                    },
                    enabled = canRedo,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Refazer",
                        tint = if (canRedo) Color.White else Color.White.copy(alpha = 0.28f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Direita: Seletor de Resolução/FPS + Botão Exportar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (morphicEnabled) {
                    val resInteraction = remember { MutableInteractionSource() }
                    val resPress = rememberMorphicPressState(resInteraction)
                    MorphicSurface(
                        material = MorphicMaterials.Carbon,
                        shape = MorphicShapeTokens.shapeMd,
                        elevation = MorphicElevation.Flat,
                        press = resPress,
                        modifier = Modifier
                            .morphicPressDeform(resPress)
                            .morphicClickable(
                                interactionSource = resInteraction,
                                minTarget = false,
                                onClick = onResolutionClick,
                            ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = resolutionText,
                                color = Morphic.palette.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Configurar Resolução e FPS",
                                tint = Morphic.palette.onSurfaceMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    val exportInteraction = remember { MutableInteractionSource() }
                    val exportPress = rememberMorphicPressState(exportInteraction)
                    Button(
                        onClick = {
                            haptics.perform(MorphicHapticEvent.Confirm)
                            onExportClick()
                        },
                        interactionSource = exportInteraction,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Morphic.palette.accent,
                            contentColor = Morphic.palette.onAccent
                        ),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 16.dp,
                            vertical = 0.dp
                        ),
                        modifier = Modifier
                            .height(33.dp)
                            .morphicPressDeform(exportPress)
                    ) {
                        Text(
                            text = "Exportar",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF181A22),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .border(0.8.dp, Color(0xFF282B36), RoundedCornerShape(14.dp))
                            .clickable(onClick = onResolutionClick)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = resolutionText,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Configurar Resolução e FPS",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onExportClick,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF00D8F5),
                            contentColor = Color(0xFF071117)
                        ),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 16.dp,
                            vertical = 0.dp
                        ),
                        modifier = Modifier.height(33.dp)
                    ) {
                        Text(
                            text = "Exportar",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.8.dp, color = dividerColor)
    }
}

@Preview(showBackground = true)
@Composable
private fun EditorTopBarPreview() {
    FPeditTheme(darkTheme = true) {
        EditorTopBar(
            canUndo = true,
            canRedo = false,
            onBackClick = {},
            onUndoClick = {},
            onRedoClick = {},
            onExportClick = {},
            onResolutionClick = {}
        )
    }
}
