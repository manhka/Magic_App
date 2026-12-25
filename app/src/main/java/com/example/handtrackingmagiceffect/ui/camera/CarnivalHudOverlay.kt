package com.example.handtrackingmagiceffect.ui.camera

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.handtrackingmagiceffect.domain.game.CarnivalHudSnapshot
import com.example.handtrackingmagiceffect.domain.game.CarnivalPhase
import com.example.handtrackingmagiceffect.ui.common.ArcadeGlowButton
import com.example.handtrackingmagiceffect.ui.theme.BorderSubtle
import com.example.handtrackingmagiceffect.ui.theme.FlameOrange
import com.example.handtrackingmagiceffect.ui.theme.GoldAccent
import com.example.handtrackingmagiceffect.ui.theme.HotBadgeRed
import com.example.handtrackingmagiceffect.ui.theme.NeonCyan
import com.example.handtrackingmagiceffect.ui.theme.NeonViolet
import com.example.handtrackingmagiceffect.ui.theme.TextPrimary
import com.example.handtrackingmagiceffect.ui.theme.TextSecondary
import kotlin.math.abs

private val GlossBlueTop = Color(0xDB1C2B68)
private val GlossBlueBot = Color(0xDF0E173C)
private val RimSkyBlue = Color(0xFF53D2FF)
private val ScoreYellow = Color(0xFFFFE04B)

/**
 * Thanh HUD trên cùng chuẩn phong cách ảnh mẫu (siêu gọn & trong trẻo, 0% lag):
 * - Góc trái: Thẻ tròn xanh phát sáng + Ngôi sao vàng `Score` (hoặc `P1` ở 2P)
 * - Giữa: Thẻ tròn xanh phát sáng + Đồng hồ/Màn `Màn X • N bóng` (hoặc `LƯỢT P1/P2` ở 2P)
 * - Góc phải: Nút tròn `||` Tạm dừng (mở bảng menu gọn chứa Quay video, Đổi camera, Đổi nền, Thoát)
 */
@Composable
fun CarnivalGlassTopHud(
    hud: CarnivalHudSnapshot,
    isRecording: Boolean,
    formattedTimer: String,
    onHelpClick: () -> Unit,
    onPauseClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillBg = remember { Brush.verticalGradient(listOf(GlossBlueTop, GlossBlueBot)) }
    val p1Turn = !hud.isTwoPlayer || hud.activeTurnPlayer == 1

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            // 1. Góc trên trái: Ngôi sao vàng + Điểm (Score / P1)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(pillBg)
                    .border(
                        width = if (hud.isTwoPlayer && p1Turn) 2.2.dp else 1.6.dp,
                        color = if (hud.isTwoPlayer && p1Turn) NeonCyan else RimSkyBlue,
                        shape = RoundedCornerShape(24.dp),
                    )
                    .padding(start = 8.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0x66FFD54F), Color.Transparent))),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = ScoreYellow,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.width(5.dp))
                Column {
                    Text(
                        text = if (hud.isTwoPlayer) "P1 • Tiêu ${hud.kunaiLeft}" else "Score",
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${hud.score}",
                        color = ScoreYellow,
                        fontSize = 20.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            // 2. Giữa trên: Đồng hồ / Màn & Số bóng còn lại (hoặc Lượt P1/P2 ở 2P)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(pillBg)
                    .border(
                        width = 1.8.dp,
                        color = when {
                            hud.isPiercingReady -> ScoreYellow
                            hud.isTwoPlayer && hud.activeTurnPlayer == 2 -> FlameOrange
                            else -> RimSkyBlue
                        },
                        shape = RoundedCornerShape(24.dp),
                    )
                    .padding(start = 10.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(Modifier.width(6.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (hud.isTwoPlayer) "LƯỢT P${hud.activeTurnPlayer}" else "Màn ${hud.stageNumber}",
                        color = if (hud.isTwoPlayer) {
                            if (p1Turn) NeonCyan else FlameOrange
                        } else {
                            Color.White.copy(alpha = 0.88f)
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = if (isRecording) formattedTimer else "${hud.targetsRemaining} bóng",
                        color = Color.White,
                        fontSize = 17.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            // 3. Góc trên phải: Nút Hướng dẫn (?) + Nút Tạm dừng (||) tròn phát sáng!
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(1.8.dp, ScoreYellow.copy(alpha = 0.85f), CircleShape)
                        .clickable(onClick = onHelpClick),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QuestionMark,
                        contentDescription = "Hướng dẫn cách chơi",
                        tint = ScoreYellow,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(1.8.dp, if (isRecording) HotBadgeRed else RimSkyBlue, CircleShape)
                        .clickable(onClick = onPauseClick),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = "Tạm dừng",
                        tint = Color.White,
                        modifier = Modifier.size(23.dp),
                    )
                    if (isRecording) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(HotBadgeRed),
                        )
                    }
                }
            }
        }

        // Hàng nhỏ bên dưới chỉ hiện Tim (1P) / Sét Xuyên Thấu / Gió / Thông báo ngắn
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 6.dp),
        ) {
            if (!hud.isTwoPlayer) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x990D1438))
                        .border(1.dp, RimSkyBlue.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    repeat(CarnivalHudSnapshot.MAX_LIVES) { i ->
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = if (i < hud.lives) HotBadgeRed else Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }

            if (hud.isPiercingReady) {
                MiniStatusChip(
                    icon = Icons.Rounded.Bolt,
                    text = "SÉT XUYÊN THẤU!",
                    bg = Brush.horizontalGradient(listOf(GoldAccent, FlameOrange)),
                    fg = Color.Black,
                )
            }
            if (abs(hud.windForce) > 0.05f) {
                val dir = if (hud.windForce > 0f) "Gió →" else "← Gió"
                MiniStatusChip(
                    icon = Icons.Rounded.Air,
                    text = dir,
                    bg = Brush.horizontalGradient(listOf(Color(0xDD0D47A1), Color(0xDD00838F))),
                    fg = Color.White,
                )
            }
            val toast = hud.toastBanner
            if (!toast.isNullOrBlank() && !hud.isPiercingReady) {
                Text(
                    text = toast,
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xCC121B46))
                        .border(1.2.dp, ScoreYellow.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 3.5.dp),
                )
            }
        }
    }
}

/**
 * Hai góc đáy giống hệt ảnh mẫu (để trống hoàn toàn khoảng giữa cho bàn tay & Ninja!):
 * - Góc dưới trái: Cúp vàng `High Score` (hoặc điểm `P2` ở chế độ 2 Người Chơi)
 * - Góc dưới phải: Quả cầu năng lượng xoáy xanh dương phát sáng + huy hiệu `x N` số Kunai còn lại!
 */
@Composable
fun CarnivalBottomCornersHud(
    hud: CarnivalHudSnapshot,
    modifier: Modifier = Modifier,
) {
    val pillBg = remember { Brush.verticalGradient(listOf(GlossBlueTop, GlossBlueBot)) }
    val p2Turn = hud.isTwoPlayer && hud.activeTurnPlayer == 2
    val activeAmmo = if (p2Turn) hud.p2KunaiLeft else hud.kunaiLeft

    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        // Góc dưới trái: Cúp vàng High Score (1P) hoặc Bảng điểm P2 (2P)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(pillBg)
                .border(
                    width = if (p2Turn) 2.2.dp else 1.5.dp,
                    color = if (p2Turn) FlameOrange else RimSkyBlue,
                    shape = RoundedCornerShape(22.dp),
                )
                .padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Icon(
                imageVector = if (hud.isTwoPlayer) Icons.Rounded.Star else Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = if (hud.isTwoPlayer) FlameOrange else ScoreYellow,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text(
                    text = if (hud.isTwoPlayer) "P2 • Tiêu ${hud.p2KunaiLeft}" else "High Score",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${if (hud.isTwoPlayer) hud.p2Score else hud.bestScore}",
                    color = ScoreYellow,
                    fontSize = 18.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        // Góc dưới phải: Quả cầu xoáy năng lượng xanh dương + nhãn "x N" số Kunai còn lại!
        EnergyVortexAmmoOrb(
            ammoCount = activeAmmo,
            isPiercingReady = hud.isPiercingReady,
            isP2Turn = p2Turn,
        )
    }
}

/** Quả cầu xoáy chakra xanh dương phát sáng góc dưới phải kèm huy hiệu `x N` (dùng `drawWithCache` 0% lag!). */
@Composable
private fun EnergyVortexAmmoOrb(
    ammoCount: Int,
    isPiercingReady: Boolean,
    isP2Turn: Boolean,
) {
    val outerColor = when {
        isPiercingReady -> ScoreYellow
        isP2Turn -> FlameOrange
        else -> Color(0xFF1E88E5)
    }
    val innerColor = when {
        isPiercingReady -> Color(0xFFFFF59D)
        isP2Turn -> Color(0xFFFFB74D)
        else -> Color(0xFF40E8FF)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(76.dp),
    ) {
        Box(
            modifier = Modifier
                .size(66.dp)
                .align(Alignment.TopCenter)
                .clip(CircleShape)
                .border(2.2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                .drawWithCache {
                    val c = Offset(size.width * 0.5f, size.height * 0.5f)
                    val r = size.minDimension * 0.5f
                    val orbGrad = Brush.radialGradient(
                        colors = listOf(Color.White, innerColor, outerColor, Color(0xFF0A1440)),
                        center = c,
                        radius = r,
                    )
                    onDrawBehind {
                        drawCircle(brush = orbGrad, radius = r, center = c)
                        // Các vòng xoáy Rasengan tinh tế tạo cảm giác cầu năng lượng giống ảnh mẫu
                        for (i in 0 until 3) {
                            val arcR = r * (0.36f + i * 0.21f)
                            drawArc(
                                color = Color.White.copy(alpha = 0.72f - i * 0.16f),
                                startAngle = i * 115f,
                                sweepAngle = 210f,
                                useCenter = false,
                                topLeft = Offset(c.x - arcR, c.y - arcR),
                                size = androidx.compose.ui.geometry.Size(arcR * 2f, arcR * 2f),
                                style = Stroke(width = 4.2f - i * 0.8f, cap = StrokeCap.Round),
                            )
                        }
                    }
                },
        )

        // Nhãn "x N" nổi bật ở đáy quả cầu
        Text(
            text = "x $ammoCount",
            color = if (ammoCount <= 3) HotBadgeRed else Color.White,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xEA0B1230))
                .border(1.4.dp, if (ammoCount <= 3) HotBadgeRed else RimSkyBlue, RoundedCornerShape(12.dp))
                .padding(horizontal = 11.dp, vertical = 2.dp),
        )
    }
}

/**
 * Menu Tạm Dừng gọn gàng khi bấm nút `||` góc trên phải:
 * Gom toàn bộ nút phụ (Quay video, Bật/tắt Nền Võ Đường, Đổi Camera, Chơi lại, Thoát) để màn chơi sạch 100%!
 */
@Composable
fun CarnivalPauseOverlay(
    isRecording: Boolean,
    useVirtualBackground: Boolean,
    virtualBgTitle: String = "Võ Đường",
    onResume: () -> Unit,
    onResetGame: () -> Unit,
    onToggleRecord: () -> Unit,
    onToggleVirtualBackground: () -> Unit,
    onFlipCamera: () -> Unit,
    onExit: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA070A18))
            .clickable(onClick = onResume),
    ) {
        val cardShape = RoundedCornerShape(26.dp)
        Surface(
            shape = cardShape,
            color = Color(0xF6111733),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .border(1.8.dp, RimSkyBlue.copy(alpha = 0.8f), cardShape)
                .clickable(enabled = false) {},
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(20.dp),
            ) {
                Text(
                    text = "TẠM DỪNG",
                    color = ScoreYellow,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )

                ArcadeGlowButton(
                    onClick = onResume,
                    height = 48.dp,
                    gradient = listOf(Color(0xFF00B0FF), Color(0xFF00E5FF)),
                    glowColor = NeonCyan,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black)
                    Spacer(Modifier.width(6.dp))
                    Text("TIẾP TỤC CHƠI", color = Color.Black, fontWeight = FontWeight.Black)
                }

                PauseMenuItem(
                    icon = Icons.Rounded.Image,
                    label = if (useVirtualBackground) "Nền: $virtualBgTitle (Chỉ hiện tay)" else "Nền: Camera AR thật",
                    accent = NeonCyan,
                    onClick = onToggleVirtualBackground,
                )
                PauseMenuItem(
                    icon = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                    label = if (isRecording) "Dừng & Lưu video MP4" else "Quay video màn chơi",
                    accent = HotBadgeRed,
                    onClick = {
                        onToggleRecord()
                        onResume()
                    },
                )
                PauseMenuItem(
                    icon = Icons.Rounded.Cameraswitch,
                    label = "Đổi Camera (Trước / Sau)",
                    accent = ScoreYellow,
                    onClick = {
                        onFlipCamera()
                        onResume()
                    },
                )
                PauseMenuItem(
                    icon = Icons.Rounded.Refresh,
                    label = "Chơi lại từ Màn 1",
                    accent = Color.White,
                    onClick = {
                        onResetGame()
                        onResume()
                    },
                )
                PauseMenuItem(
                    icon = Icons.AutoMirrored.Rounded.ExitToApp,
                    label = "Thoát về Trang chủ",
                    accent = FlameOrange,
                    onClick = onExit,
                )
            }
        }
    }
}

@Composable
private fun PauseMenuItem(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xAA1B244E))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Bảng Tổng Kết Thắng Màn (Cúp Vàng + 3 Ngôi Sao Bật Nảy) hoặc Thua Màn rực rỡ kiểu game Arcade!
 */
@Composable
fun CarnivalStageResultCard(
    hud: CarnivalHudSnapshot,
    onNextStage: () -> Unit,
    onRetryStage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isVictory = hud.phase == CarnivalPhase.STAGE_CLEARED
    var revealed by remember(hud.phase, hud.stageNumber) { mutableStateOf(false) }
    LaunchedEffect(hud.phase, hud.stageNumber) { revealed = true }

    val cardScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.86f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "result_pop",
    )

    val cardShape = RoundedCornerShape(28.dp)
    val rimColor = if (isVictory) GoldAccent else HotBadgeRed

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .scale(cardScale),
        shape = cardShape,
        color = Color(0xF6111634),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .border(
                    width = 2.dp,
                    brush = Brush.verticalGradient(
                        listOf(rimColor, RimSkyBlue.copy(alpha = 0.5f), BorderSubtle),
                    ),
                    shape = cardShape,
                )
                .padding(22.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(rimColor.copy(alpha = 0.45f), rimColor.copy(alpha = 0.10f)),
                        ),
                    )
                    .border(1.5.dp, rimColor.copy(alpha = 0.8f), CircleShape),
            ) {
                Icon(
                    imageVector = if (isVictory) Icons.Rounded.EmojiEvents else Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = rimColor,
                    modifier = Modifier.size(32.dp),
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = if (isVictory) {
                    hud.winnerLabel ?: "CHINH PHỤC MÀN ${hud.stageNumber}!"
                } else {
                    "THẤT BẠI Ở MÀN ${hud.stageNumber}"
                },
                color = rimColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isVictory) hud.stageTitle else (hud.failReason ?: "Cố gắng căn góc chuẩn hơn nhé!"),
                color = TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )

            if (isVictory) {
                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (s in 1..3) {
                        val earned = s <= hud.starsEarned
                        val starScale by animateFloatAsState(
                            targetValue = if (revealed && earned) 1f else 0.72f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessLow,
                            ),
                            label = "star_$s",
                        )
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = if (earned) ScoreYellow else Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .size(if (s == 2) 52.dp else 40.dp)
                                .scale(starScale),
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0x99080C20))
                    .border(1.dp, RimSkyBlue.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(vertical = 12.dp),
            ) {
                if (hud.isTwoPlayer) {
                    StatColumn("ĐIỂM P1", "${hud.score}", NeonCyan)
                    StatColumn("ĐIỂM P2", "${hud.p2Score}", FlameOrange)
                    StatColumn("CHÍNH XÁC", "${hud.accuracyPercent}%", ScoreYellow)
                } else {
                    StatColumn("ĐIỂM", "${hud.score}", NeonCyan)
                    StatColumn("CHÍNH XÁC", "${hud.accuracyPercent}%", ScoreYellow)
                    StatColumn("COMBO MAX", "x${hud.maxCombo}", FlameOrange)
                }
            }

            Spacer(Modifier.height(18.dp))

            if (isVictory) {
                ArcadeGlowButton(
                    onClick = onNextStage,
                    height = 52.dp,
                    gradient = listOf(NeonViolet, NeonCyan),
                    glowColor = NeonCyan,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("MÀN TIẾP THEO (MÀN ${hud.stageNumber + 1})", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.5.sp)
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onRetryStage,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.09f)),
                ) {
                    Text("Chơi lại màn này kiếm 3⭐", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                ArcadeGlowButton(
                    onClick = onRetryStage,
                    height = 52.dp,
                    gradient = listOf(FlameOrange, HotBadgeRed),
                    glowColor = HotBadgeRed,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("THỬ LẠI MÀN ${hud.stageNumber}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.5.sp)
                }
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
        Spacer(Modifier.height(2.dp))
        Text(value, color = accent, fontSize = 19.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun MiniStatusChip(
    icon: ImageVector,
    text: String,
    bg: Brush,
    fg: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.Black)
    }
}
