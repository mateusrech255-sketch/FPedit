package br.com.fpagency.fpedit.feature.ai

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun TeleprompterStudioDialog(
    initialText: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var scriptText by remember(initialText) {
        mutableStateOf(
            initialText.ifBlank {
                "Olá! Esse é o seu Teleprompter Pro no FPEdit.\n\n" +
                    "Olhe diretamente para a faixa ciano próxima à lente da câmera enquanto o roteiro desliza suavemente.\n\n" +
                    "Dica de ouro: pause para editar o texto, ajuste a velocidade ou ative a câmera frontal para gravar olhando nos olhos da sua audiência!"
            }
        )
    }
    var isEditing by remember { mutableStateOf(false) }
    var isScrolling by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(0) }
    var scrollSpeed by remember { mutableFloatStateOf(1.1f) } // 0.5x..3.0x
    var fontSizeSp by remember { mutableFloatStateOf(26f) } // 18..38sp
    var isMirrored by remember { mutableStateOf(false) }
    var cameraEnabled by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraEnabled = granted
    }

    // Auto-scroll suave em ~60fps durante leitura
    LaunchedEffect(isScrolling, scrollSpeed, isEditing) {
        if (!isScrolling || isEditing) return@LaunchedEffect
        while (isActive) {
            val deltaPx = (1.15f * scrollSpeed).coerceAtLeast(0.4f)
            val nextValue = scrollState.value + deltaPx
            if (scrollState.value >= scrollState.maxValue && scrollState.maxValue > 0) {
                isScrolling = false
                break
            }
            scrollState.scrollTo(nextValue.toInt().coerceAtMost(scrollState.maxValue))
            delay(16L)
        }
    }

    val startWithCountdown: () -> Unit = {
        if (isScrolling) {
            isScrolling = false
        } else {
            isEditing = false
            scope.launch {
                for (n in 3 downTo 1) {
                    countdown = n
                    delay(700L)
                }
                countdown = 0
                isScrolling = true
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF07080B))
        ) {
            // Câmera frontal opcional via CameraX com fallback seguro para modo estúdio escuro
            if (cameraEnabled) {
                val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
                var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

                DisposableEffect(lifecycleOwner, previewViewRef) {
                    val view = previewViewRef
                    val listener = Runnable {
                        runCatching {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(view?.surfaceProvider)
                            }
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_FRONT_CAMERA,
                                preview
                            )
                        }.onFailure {
                            cameraEnabled = false
                        }
                    }
                    if (view != null) {
                        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
                    }
                    onDispose {
                        runCatching {
                            if (cameraProviderFuture.isDone) {
                                cameraProviderFuture.get().unbindAll()
                            }
                        }
                    }
                }

                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            previewViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Scrim escuro para garantir contraste cristalino do texto sobre a câmera
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.62f),
                                    Color.Black.copy(alpha = 0.42f),
                                    Color.Black.copy(alpha = 0.78f)
                                )
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Topo
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF161923).copy(alpha = 0.85f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar Teleprompter",
                            tint = Color.White
                        )
                    }

                    Text(
                        text = "Teleprompter Pro",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                if (cameraEnabled) {
                                    cameraEnabled = false
                                } else {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        cameraEnabled = true
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (cameraEnabled) Color(0xFF00D8F5).copy(alpha = 0.24f)
                                    else Color(0xFF161923).copy(alpha = 0.85f)
                                )
                                .border(
                                    0.8.dp,
                                    if (cameraEnabled) Color(0xFF00D8F5) else Color(0xFF282C3C),
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = if (cameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                contentDescription = "Alternar câmera frontal",
                                tint = if (cameraEnabled) Color(0xFF00D8F5) else Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = { isMirrored = !isMirrored },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isMirrored) Color(0xFF00D8F5).copy(alpha = 0.24f)
                                    else Color(0xFF161923).copy(alpha = 0.85f)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flip,
                                contentDescription = "Espelhar texto",
                                tint = if (isMirrored) Color(0xFF00D8F5) else Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                isScrolling = false
                                isEditing = !isEditing
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isEditing) Color(0xFF00D8F5).copy(alpha = 0.24f)
                                    else Color(0xFF161923).copy(alpha = 0.85f)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Editar roteiro",
                                tint = if (isEditing) Color(0xFF00D8F5) else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Área central de leitura / edição
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    if (isEditing) {
                        OutlinedTextField(
                            value = scriptText,
                            onValueChange = { scriptText = it },
                            placeholder = { Text("Cole ou digite seu roteiro aqui...") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF00D8F5),
                                unfocusedBorderColor = Color(0xFF2E3345),
                                focusedContainerColor = Color(0xFF12151E).copy(alpha = 0.9f),
                                unfocusedContainerColor = Color(0xFF12151E).copy(alpha = 0.9f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 8.dp)
                        )
                    } else {
                        // Faixa guia próxima à câmera para manter contato visual natural
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 56.dp)
                                .height(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF00D8F5).copy(alpha = 0.10f))
                                .border(1.dp, Color(0xFF00D8F5).copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        ) {
                            Text(
                                text = "● OLHE AQUI",
                                color = Color(0xFF00D8F5).copy(alpha = 0.85f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .graphicsLayer {
                                    scaleX = if (isMirrored) -1f else 1f
                                }
                                .padding(top = 64.dp, bottom = 320.dp)
                        ) {
                            Text(
                                text = scriptText,
                                color = Color.White,
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp * 1.42f).sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Start
                            )
                        }
                    }

                    // Contagem regressiva 3 - 2 - 1
                    androidx.compose.animation.AnimatedVisibility(
                        visible = countdown > 0,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00D8F5).copy(alpha = 0.92f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$countdown",
                                color = Color(0xFF061318),
                                fontSize = 46.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                // Painel inferior de controles
                Surface(
                    color = Color(0xFF10131C).copy(alpha = 0.94f),
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Velocidade",
                                color = Color(0xFFA0A8BC),
                                fontSize = 11.5.sp,
                                modifier = Modifier.width(68.dp)
                            )
                            Slider(
                                value = scrollSpeed,
                                onValueChange = { scrollSpeed = it },
                                valueRange = 0.5f..3.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFF00D8F5),
                                    activeTrackColor = Color(0xFF00D8F5)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = String.format(Locale.ROOT, "%.1fx", scrollSpeed),
                                color = Color(0xFF00D8F5),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(34.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Fonte",
                                color = Color(0xFFA0A8BC),
                                fontSize = 11.5.sp,
                                modifier = Modifier.width(68.dp)
                            )
                            Slider(
                                value = fontSizeSp,
                                onValueChange = { fontSizeSp = it },
                                valueRange = 18f..38f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFF00D8F5),
                                    activeTrackColor = Color(0xFF00D8F5)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${fontSizeSp.toInt()}sp",
                                color = Color(0xFF00D8F5),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(38.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    isScrolling = false
                                    scope.launch { scrollState.animateScrollTo(0) }
                                },
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1A1E2C))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = "Voltar ao início",
                                    tint = Color.White
                                )
                            }

                            Spacer(modifier = Modifier.width(20.dp))

                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF00E0FA), Color(0xFF0088FF))
                                        )
                                    )
                                    .clickable(onClick = startWithCountdown),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isScrolling) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isScrolling) "Pausar rolagem" else "Iniciar teleprompter",
                                    tint = Color(0xFF051319),
                                    modifier = Modifier.size(34.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(20.dp))

                            Spacer(modifier = Modifier.size(46.dp))
                        }
                    }
                }
            }
        }
    }
}
