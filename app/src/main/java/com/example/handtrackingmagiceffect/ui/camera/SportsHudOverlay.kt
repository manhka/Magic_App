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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.handtrackingmagiceffect.domain.game.GoalkeeperState
import com.example.handtrackingmagiceffect.domain.game.SportsHudSnapshot
import com.example.handtrackingmagiceffect.domain.game.SportsStagePhase
import com.example.handtrackingmagiceffect.ui.common.ArcadeGlowButton
import com.example.handtrackingmagiceffect.ui.theme.BorderSubtle
import com.example.handtrackingmagiceffect.ui.theme.FlameOrange
import com.example.handtrackingmagiceffect.ui.theme.GoldAccent
import com.example.handtrackingmagiceffect.ui.theme.HotBadgeRed
import com.example.handtrackingmagiceffect.ui.theme.NeonCyan
import com.example.handtrackingmagiceffect.ui.theme.NeonViolet
import com.example.handtrackingmagiceffect.ui.theme.SuccessGreen
import com.example.handtrackingmagiceffect.ui.theme.TextPrimary
import com.example.handtrackingmagiceffect.ui.theme.TextSecondary

private val SportsBlueTop = Color(0xDB1C2B68)
private val SportsBlueBot = Color(0xDF0E173C)
private val SportsRimCyan = Color(0xFF53D2FF)
private val SportsYellow = Color(0xFFFFE04B)

/**
 * HUD đồng bộ phong cách sạch đẹp giống ảnh mẫu cho **Bắt Gôn AR** & **Đá Bóng Sút Phạt 11m**:
 * - Trên cùng: `⭐ Score` (trái) | `⏱ Màn & Mục tiêu` hoặc `LƯỢT P1/P2` (giữa) | Nút tròn `||` Pause (phải).
 * - Góc dưới: `🏆 High Score` (trái) | Quả cầu năng lượng hiển thị `x N` bóng / mạng (phải).
 */
@Composable
fun SportsTopHud(
    hud: SportsHudSnapshot,
    isRecording: Boolean,
    formattedTimer: String,
    onHelpClick: () -> Unit,
    onPauseClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillBg = remember { Brush.verticalGradient(listOf(SportsBlueTop, SportsBlueBot)) }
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
            // Trái: Điểm số Score (hoặc P1 trong 2P Luân lưu)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(pillBg)
                    .border(
                        width = if (hud.isTwoPlayer && p1Turn) 2.2.dp else 1.6.dp,
                        color = if (hud.isTwoPlayer && p1Turn) NeonCyan else SportsRimCyan,
                        shape = RoundedCornerShape(24.dp),
                    )
                    .padding(start = 8.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = SportsYellow,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(5.dp))
                Column {
                    Text(
                        text = when {
                            hud.isTwoPlayer && hud.isGoalkeeper -> "Thủ Môn (P1)"
                            hud.isTwoPlayer -> "P1 • ${hud.orbValue}⚽"
                            else -> "Score"
                        },
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${hud.score}",
                        color = SportsYellow,
                        fontSize = 20.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            // Giữa: Màn & Mục tiêu (Bắt X/Y hoặc Ghi X/Y bàn) hoặc LƯỢT P1/P2
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(pillBg)
                    .border(
                        width = 1.8.dp,
                        color = if (hud.isTwoPlayer && hud.activeTurnPlayer == 2) FlameOrange else SportsRimCyan,
                        shape = RoundedCornerShape(24.dp),
                    )
                    .padding(start = 10.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
            ) {
                Icon(
                    imageVector = if (isRecording) Icons.Rounded.Timer else Icons.Rounded.SportsSoccer,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(6.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = when {
                            hud.isTwoPlayer && hud.isGoalkeeper -> "2P PENALTY"
                            hud.isTwoPlayer -> "LƯỢT P${hud.activeTurnPlayer}"
                            else -> "Màn ${hud.stageNumber}"
                        },
                        color = if (hud.isTwoPlayer) {
                            if (p1Turn) NeonCyan else FlameOrange
                        } else {
                            Color.White.copy(alpha = 0.88f)
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    val centerVal = when {
                        isRecording -> formattedTimer
                        hud.isTwoPlayer && hud.isGoalkeeper -> "Còn ${hud.orbValue} quả"
                        hud.isTwoPlayer -> "Luân Lưu"
                        hud.isGoalkeeper -> "Bắt ${hud.primaryCounter}/${hud.primaryTarget}"
                        else -> "Ghi ${hud.primaryCounter}/${hud.primaryTarget}"
                    }
                    Text(
                        text = centerVal,
                        color = Color.White,
                        fontSize = 16.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            // Phải: Nút tròn Hướng dẫn (?) + Nút tròn Tạm dừng (||)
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
                        .border(1.8.dp, SportsYellow.copy(alpha = 0.85f), CircleShape)
                        .clickable(onClick = onHelpClick),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QuestionMark,
                        contentDescription = "Hướng dẫn cách chơi",
                        tint = SportsYellow,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(1.8.dp, if (isRecording) HotBadgeRed else SportsRimCyan, CircleShape)
                        .clickable(onClick = onPauseClick),
                ) {
                    Icon(Icons.Rounded.Pause, contentDescription = "Tạm dừng", tint = Color.White, modifier = Modifier.size(23.dp))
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

        // Thanh Tim (cho Bắt Gôn) + Toast thông báo ngắn
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 6.dp),
        ) {
            if (hud.isGoalkeeper && !hud.isTwoPlayer) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x990D1438))
                        .border(1.dp, SportsRimCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    repeat(GoalkeeperState.MAX_LIVES) { i ->
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = if (i < hud.lives) HotBadgeRed else Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            val toast = hud.toastBanner
            if (!toast.isNullOrBlank()) {
                Text(
                    text = toast,
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xCC121B46))
                        .border(1.2.dp, SportsYellow.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 3.5.dp),
                )
            }
        }
    }
}

@Composable
fun SportsBottomCornersHud(
    hud: SportsHudSnapshot,
    modifier: Modifier = Modifier,
) {
    val pillBg = remember { Brush.verticalGradient(listOf(SportsBlueTop, SportsBlueBot)) }
    val p2Turn = hud.isTwoPlayer && hud.activeTurnPlayer == 2
    val orbCount = if (p2Turn) hud.p2OrbValue else hud.orbValue
    val orbColor = when {
        hud.isGoalkeeper -> SuccessGreen
        p2Turn -> FlameOrange
        else -> Color(0xFF1E88E5)
    }

    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        // Góc dưới trái: High Score (1P) hoặc điểm P2 (2P)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(pillBg)
                .border(
                    width = if (p2Turn) 2.2.dp else 1.5.dp,
                    color = if (p2Turn) FlameOrange else SportsRimCyan,
                    shape = RoundedCornerShape(22.dp),
                )
                .padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Icon(
                imageVector = if (hud.isTwoPlayer) Icons.Rounded.Star else Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = if (hud.isTwoPlayer) FlameOrange else SportsYellow,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text(
                    text = when {
                        hud.isTwoPlayer && hud.isGoalkeeper -> "Tiền Đạo (P2)"
                        hud.isTwoPlayer -> "P2 • ${hud.p2OrbValue}⚽"
                        else -> "High Score"
                    },
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${if (hud.isTwoPlayer) hud.p2Score else hud.bestScore}",
                    color = SportsYellow,
                    fontSize = 18.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        // Góc dưới phải: Quả cầu năng lượng hiển thị số bóng / mạng còn lại (`x N`)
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
                        val grad = Brush.radialGradient(
                            colors = listOf(Color.White, orbColor, Color(0xFF0A1440)),
                            center = c,
                            radius = r,
                        )
                        onDrawBehind {
                            drawCircle(brush = grad, radius = r, center = c)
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
            Text(
                text = if (hud.isGoalkeeper && !hud.isTwoPlayer) "♥ $orbCount" else "x $orbCount",
                color = if (orbCount <= 2) HotBadgeRed else Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xEA0B1230))
                    .border(1.4.dp, if (orbCount <= 2) HotBadgeRed else SportsRimCyan, RoundedCornerShape(12.dp))
                    .padding(horizontal = 11.dp, vertical = 2.dp),
            )
        }
    }
}

/** Bảng tổng kết thắng/thua màn cho Bắt Gôn & Đá Bóng (Cúp Vàng + 3 Sao bật nảy!). */
@Composable
fun SportsStageResultCard(
    hud: SportsHudSnapshot,
    onNextStage: () -> Unit,
    onRetryStage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isVictory = hud.phase == SportsStagePhase.STAGE_CLEARED
    var revealed by remember(hud.phase, hud.stageNumber) { mutableStateOf(false) }
    LaunchedEffect(hud.phase, hud.stageNumber) { revealed = true }

    val cardScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.86f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "sports_result_pop",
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
                    brush = Brush.verticalGradient(listOf(rimColor, SportsRimCyan.copy(alpha = 0.5f), BorderSubtle)),
                    shape = cardShape,
                )
                .padding(22.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(rimColor.copy(alpha = 0.45f), rimColor.copy(alpha = 0.10f))))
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
                text = when {
                    hud.isTwoPlayer && isVictory -> "KẾT THÚC LUÂN LƯU 11M!"
                    isVictory -> "THẮNG MÀN ${hud.stageNumber}!"
                    else -> "THẤT BẠI Ở MÀN ${hud.stageNumber}"
                },
                color = rimColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(4.dp))
            Text(
                text = hud.resultSubtitle ?: hud.stageTitle,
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
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = if (earned) SportsYellow else Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.size(if (s == 2) 52.dp else 40.dp),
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
                    .border(1.dp, SportsRimCyan.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(vertical = 12.dp),
            ) {
                if (hud.isTwoPlayer) {
                    SportsStatCol("ĐIỂM P1", "${hud.score}", NeonCyan)
                    SportsStatCol("ĐIỂM P2", "${hud.p2Score}", FlameOrange)
                } else {
                    SportsStatCol("ĐIỂM", "${hud.score}", NeonCyan)
                    SportsStatCol(if (hud.isGoalkeeper) "CỨU THUA" else "BÀN THẮNG", "${hud.primaryCounter}/${hud.primaryTarget}", SportsYellow)
                    SportsStatCol("COMBO MAX", "x${hud.maxCombo}", FlameOrange)
                }
            }

            Spacer(Modifier.height(18.dp))
            if (isVictory && !hud.isTwoPlayer) {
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
                    Text(
                        text = if (hud.isTwoPlayer) "ĐẤU LẠI LUÂN LƯU 11M" else "THỬ LẠI MÀN ${hud.stageNumber}",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.5.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun SportsStatCol(label: String, value: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(2.dp))
        Text(value, color = accent, fontSize = 18.sp, fontWeight = FontWeight.Black)
    }
}
