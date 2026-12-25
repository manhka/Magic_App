package com.example.handtrackingmagiceffect.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.handtrackingmagiceffect.domain.game.CarnivalHudSnapshot
import com.example.handtrackingmagiceffect.domain.game.CarnivalPhase
import com.example.handtrackingmagiceffect.domain.game.MiniGameHudSummary
import com.example.handtrackingmagiceffect.domain.game.SportsHudSnapshot
import com.example.handtrackingmagiceffect.domain.game.SportsStagePhase
import com.example.handtrackingmagiceffect.domain.gesture.SequenceProgress
import com.example.handtrackingmagiceffect.engine.camera.CameraArController
import com.example.handtrackingmagiceffect.engine.camera.RecordingCallbackEvent
import com.example.handtrackingmagiceffect.ui.theme.HotBadgeRed
import com.example.handtrackingmagiceffect.ui.theme.NeonCyan
import com.example.handtrackingmagiceffect.ui.theme.NeonViolet
import com.example.handtrackingmagiceffect.ui.theme.ObsidianBg
import com.example.handtrackingmagiceffect.ui.theme.SuccessGreen
import com.example.handtrackingmagiceffect.ui.theme.SurfaceCard
import com.example.handtrackingmagiceffect.ui.theme.TextPrimary
import com.example.handtrackingmagiceffect.ui.theme.TextSecondary

/**
 * Màn hình Camera AR trực tiếp:
 * - Xin quyền CAMERA (bắt buộc) và RECORD_AUDIO (tùy chọn).
 * - Hiển thị Preview CameraX + VFX đồng bộ 60 FPS qua `OverlayEffect`.
 * - Hỗ trợ đổi nhanh Nhân vật / Vật phẩm ngay trên thanh Dock khi chưa quay.
 * - Khi bấm Quay: ẩn giao diện thừa, hiện thanh tiến trình kết ấn / đồng hồ `MM:SS` và nút `Dừng`.
 */
@Composable
fun CameraArRouteScreen(
    viewModel: CameraArViewModel,
    onBack: () -> Unit,
    onNavigateToResult: (videoPath: String, modeId: String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is CameraArOneShotEvent.OpenResult -> onNavigateToResult(event.videoPath, event.modeId)
                is CameraArOneShotEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }

    val controller = remember {
        CameraArController(
            context = context,
            onFrameUpdate = viewModel::onFrameUpdate,
            onError = viewModel::onCameraError,
        )
    }

    // Đồng bộ cấu hình chế độ, chế độ 1P/2P, nhân vật/vật phẩm và debug skeleton vào CameraArController
    LaunchedEffect(state.mode.id, state.isTwoPlayer) {
        controller.configureScene(state.mode, state.loadout, state.showSkeleton, state.isTwoPlayer)
    }
    LaunchedEffect(state.loadout) {
        controller.updateLoadout(state.loadout)
    }
    LaunchedEffect(state.showSkeleton) {
        controller.setShowSkeleton(state.showSkeleton)
    }

    DisposableEffect(Unit) {
        onDispose { controller.release() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = ObsidianBg,
    ) { padding ->
        if (!hasCameraPermission) {
            CameraPermissionPrompt(
                onRequestPermission = {
                    permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                },
                onBack = onBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
            return@Scaffold
        }

        Box(modifier = Modifier.fillMaxSize()) {
            // CameraX PreviewView (100% điều khiển bằng cử chỉ bàn tay & ngón tay trên camera!)
            var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        previewViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            LaunchedEffect(previewViewRef, state.useFrontCamera, state.videoQuality, state.mode.id, state.isTwoPlayer) {
                val pv = previewViewRef ?: return@LaunchedEffect
                controller.configureScene(state.mode, state.loadout, state.showSkeleton, state.isTwoPlayer)
                controller.bindCamera(
                    lifecycleOwner = lifecycleOwner,
                    previewView = pv,
                    useFrontCamera = state.useFrontCamera,
                    videoQuality = state.videoQuality,
                )
            }

            // Trạng thái Menu Tạm dừng, Hướng dẫn (?) & Nền Ảo (Ninja Phi Bóng bật nền Võ Đường; Bắt Gôn/Đá Bóng tạm tắt BG để chơi trên Camera thật!)
            var showCarnivalPause by remember { mutableStateOf(false) }
            var showHelpGuide by remember { mutableStateOf(false) }
            var useVirtualBg by remember(state.mode.id) { mutableStateOf(state.mode.id == "game_ninja_balloon") }
            LaunchedEffect(useVirtualBg, state.mode.id) {
                controller.setUseVirtualBackground(useVirtualBg)
            }

            val carnivalHud = state.carnivalHud
            val sportsHud = state.sportsHud
            val hud = state.miniGameHud
            val isCarnivalGame = state.mode.id == "game_ninja_balloon"
            val isSportsGame = state.mode.id == "game_goalkeeper" || state.mode.id == "game_soccer_kick"

            // Hàm dùng chung cho nút Quay / Dừng video MP4
            val toggleRecordAction: () -> Unit = {
                if (state.isRecording) {
                    controller.stopRecording()
                } else {
                    val outFile = viewModel.createOutputFile()
                    controller.startRecording(
                        outputFile = outFile,
                        wantAudio = true,
                    ) { callback ->
                        when (callback) {
                            RecordingCallbackEvent.Started -> viewModel.onRecordingStarted()
                            is RecordingCallbackEvent.Finalized -> viewModel.onRecordingFinalized(
                                callback.outputFile,
                                callback.errorMessage,
                            )
                        }
                    }
                }
            }

            if (isCarnivalGame) {
                val activeHud = carnivalHud ?: CarnivalHudSnapshot(isTwoPlayer = state.isTwoPlayer)
                // GIAO DIỆN SIÊU SẠCH GIỐNG ẢNH MẪU: Score (Trái) | Màn (Giữa) | Pause (Phải) + High Score & Cầu năng lượng dưới góc!
                CarnivalGlassTopHud(
                    hud = activeHud,
                    isRecording = state.isRecording,
                    formattedTimer = state.formattedTimer,
                    onHelpClick = { showHelpGuide = true },
                    onPauseClick = { showCarnivalPause = true },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding(),
                )

                CarnivalBottomCornersHud(
                    hud = activeHud,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding(),
                )

                if (activeHud.phase != CarnivalPhase.PLAYING) {
                    CarnivalStageResultCard(
                        hud = activeHud,
                        onNextStage = { controller.advanceCarnivalStage() },
                        onRetryStage = { controller.retryCarnivalStage() },
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                if (showCarnivalPause) {
                    CarnivalPauseOverlay(
                        isRecording = state.isRecording,
                        useVirtualBackground = useVirtualBg,
                        virtualBgTitle = "Võ Đường",
                        onResume = { showCarnivalPause = false },
                        onResetGame = { controller.resetGame() },
                        onToggleRecord = toggleRecordAction,
                        onToggleVirtualBackground = { useVirtualBg = !useVirtualBg },
                        onFlipCamera = viewModel::toggleCameraLens,
                        onExit = onBack,
                    )
                }
            } else if (isSportsGame) {
                val activeSports = sportsHud ?: SportsHudSnapshot(
                    isGoalkeeper = state.mode.id == "game_goalkeeper",
                    isTwoPlayer = state.isTwoPlayer,
                )
                // GIAO DIỆN SẠCH ĐẸP GIỐNG ẢNH MẪU CHO BẮT GÔN & ĐÁ BÓNG!
                SportsTopHud(
                    hud = activeSports,
                    isRecording = state.isRecording,
                    formattedTimer = state.formattedTimer,
                    onHelpClick = { showHelpGuide = true },
                    onPauseClick = { showCarnivalPause = true },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding(),
                )

                SportsBottomCornersHud(
                    hud = activeSports,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding(),
                )

                if (activeSports.phase != SportsStagePhase.PLAYING) {
                    SportsStageResultCard(
                        hud = activeSports,
                        onNextStage = { controller.advanceCarnivalStage() },
                        onRetryStage = { controller.retryCarnivalStage() },
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                if (showCarnivalPause) {
                    CarnivalPauseOverlay(
                        isRecording = state.isRecording,
                        useVirtualBackground = useVirtualBg,
                        virtualBgTitle = "Sân Vận Động",
                        onResume = { showCarnivalPause = false },
                        onResetGame = { controller.resetGame() },
                        onToggleRecord = toggleRecordAction,
                        onToggleVirtualBackground = { useVirtualBg = !useVirtualBg },
                        onFlipCamera = viewModel::toggleCameraLens,
                        onExit = onBack,
                    )
                }
            } else {
                // 1. Thanh điều khiển trên cùng cho các chế độ VFX / Mini-game khác
                if (!state.isRecording) {
                    CameraTopBar(
                        title = state.mode.title,
                        showSkeleton = state.showSkeleton,
                        isMiniGame = state.mode.isMiniGame,
                        onBack = onBack,
                        onHelpClick = { showHelpGuide = true },
                        onFlipCamera = viewModel::toggleCameraLens,
                        onToggleSkeleton = viewModel::toggleSkeleton,
                        onResetGame = { controller.resetGame() },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding(),
                    )
                }

                // 2. HUD chung cho các Mini-Game khác
                if (hud != null) {
                    MiniGameScoreHud(
                        hud = hud,
                        onReplay = { controller.resetGame() },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = if (state.isRecording) 16.dp else 66.dp),
                    )
                }

                // 3. Cụm điều khiển phía dưới: Sequence Strip + Đồng hồ + Nút Quay / Dừng
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 18.dp),
                ) {
                    if (state.sequenceProgress.steps.isNotEmpty()) {
                        SequenceProgressStrip(progress = state.sequenceProgress)
                        Spacer(Modifier.height(10.dp))
                    }

                    if (state.isRecording) {
                        Text(
                            text = state.formattedTimer,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    RecordShutterButton(
                        isRecording = state.isRecording,
                        onClick = toggleRecordAction,
                    )
                }
            }

            // Bảng Hướng Dẫn Cách Chơi khi bấm dấu hỏi chấm (?) ở góc trên
            if (showHelpGuide) {
                GameHelpGuideOverlay(
                    mode = state.mode,
                    isTwoPlayer = state.isTwoPlayer,
                    onDismiss = { showHelpGuide = false },
                )
            }
        }
    }
}

@Composable
private fun CameraTopBar(
    title: String,
    showSkeleton: Boolean,
    isMiniGame: Boolean,
    onBack: () -> Unit,
    onHelpClick: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleSkeleton: () -> Unit,
    onResetGame: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(40.dp)
                .background(Color.Black.copy(alpha = 0.5f), CircleShape),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = Color.White)
        }

        Text(
            text = title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xD60C1020))
                .border(1.2.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 7.dp),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(
                onClick = onHelpClick,
                modifier = Modifier
                    .size(40.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape),
            ) {
                Icon(Icons.Rounded.QuestionMark, contentDescription = "Hướng dẫn cách chơi", tint = Color(0xFFFFE04B))
            }
            if (isMiniGame) {
                IconButton(
                    onClick = onResetGame,
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Chơi lại", tint = NeonCyan)
                }
            }
            IconButton(
                onClick = onToggleSkeleton,
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (showSkeleton) NeonViolet else Color.Black.copy(alpha = 0.5f),
                        CircleShape,
                    ),
            ) {
                Icon(Icons.Rounded.GridOn, contentDescription = "Khung xương debug", tint = Color.White)
            }
            IconButton(
                onClick = onFlipCamera,
                modifier = Modifier
                    .size(40.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape),
            ) {
                Icon(Icons.Rounded.Cameraswitch, contentDescription = "Đổi camera", tint = Color.White)
            }
        }
    }
}

@Composable
private fun MiniGameScoreHud(
    hud: MiniGameHudSummary,
    onReplay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ScorePill(label = hud.leftLabel, value = hud.leftValue, accent = NeonCyan)
            ScorePill(label = hud.rightLabel, value = hud.rightValue, accent = HotBadgeRed)
        }
        val banner = hud.centerBanner
        if (!banner.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = banner,
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.58f))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
        if (hud.isGameOver) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onReplay,
                colors = ButtonDefaults.buttonColors(containerColor = NeonViolet),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Chơi lại ngay", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ScorePill(label: String, value: String, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.58f))
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text = label, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(6.dp))
        Text(text = value, color = accent, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun SequenceProgressStrip(progress: SequenceProgress) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(progress.steps, key = { it.order }) { step ->
            val completed = step.order <= progress.completedCount
            val isCurrent = step.order == progress.completedCount + 1 && !progress.isUltimateActive
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        when {
                            completed -> SuccessGreen.copy(alpha = 0.28f)
                            isCurrent -> NeonViolet.copy(alpha = 0.45f)
                            else -> Color.Black.copy(alpha = 0.52f)
                        },
                    )
                    .border(
                        width = if (isCurrent || completed) 1.5.dp else 1.dp,
                        color = when {
                            completed -> SuccessGreen
                            isCurrent -> NeonCyan
                            else -> Color.White.copy(alpha = 0.2f)
                        },
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (completed) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "${step.label} đã hoàn thành",
                        tint = SuccessGreen,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Text("${step.order}.", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(step.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(
                        text = if (completed) "Đã hoàn thành" else step.requiredGesture.labelVi,
                        color = if (completed) SuccessGreen else TextSecondary,
                        fontSize = 10.5.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordShutterButton(
    isRecording: Boolean,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(78.dp)
            .clip(CircleShape)
            .border(4.dp, Color.White, CircleShape)
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(if (isRecording) 34.dp else 60.dp)
                .clip(if (isRecording) RoundedCornerShape(8.dp) else CircleShape)
                .background(HotBadgeRed),
        ) {
            Icon(
                imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                contentDescription = if (isRecording) "Dừng" else "Quay video",
                tint = Color.White,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun CameraPermissionPrompt(
    onRequestPermission: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(28.dp),
    ) {
        Text(
            text = "Cần quyền Camera để chơi AR",
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Mọi xử lý nhận diện tay, mắt, đầu và miệng đều chạy 100% trực tiếp trên máy bạn, không tải video lên máy chủ.",
            color = TextSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onRequestPermission,
            colors = ButtonDefaults.buttonColors(containerColor = NeonViolet),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("Cấp quyền Camera", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("Quay lại", color = TextPrimary)
        }
    }
}
