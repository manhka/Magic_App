package com.example.handtrackingmagiceffect.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.ui.common.ArcadeGlowButton
import com.example.handtrackingmagiceffect.ui.theme.GoldAccent
import com.example.handtrackingmagiceffect.ui.theme.NeonCyan
import com.example.handtrackingmagiceffect.ui.theme.NeonViolet
import com.example.handtrackingmagiceffect.ui.theme.TextPrimary
import com.example.handtrackingmagiceffect.ui.theme.TextSecondary

private data class GuideStepItem(
    val badge: String,
    val title: String,
    val detail: String,
    val accent: Color,
)

/**
 * Bảng **HƯỚNG DẪN CÁCH CHƠI (`?`)** gọn đẹp hiển thị ngay trên màn hình chơi khi người dùng ấn dấu `?` ở góc trên.
 * Nội dung tự động thích ứng theo đúng game đang mở và chế độ 1 Người / 2 Người!
 */
@Composable
fun GameHelpGuideOverlay(
    mode: ExperienceMode,
    isTwoPlayer: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val steps = remember(mode.id, isTwoPlayer) { buildGuideSteps(mode, isTwoPlayer) }
    val subtitle = when {
        mode.id == "game_goalkeeper" && isTwoPlayer -> "2 Người Chơi • P1 Thủ Môn vs P2 Tiền Đạo"
        mode.id == "game_goalkeeper" -> "1 Người Chơi • Thủ Môn Đấu Bot"
        mode.id == "game_soccer_kick" && isTwoPlayer -> "2 Người Chơi • Luân Lưu 11m"
        mode.id == "game_soccer_kick" -> "1 Người Chơi • Chinh Phục Sút Phạt 11m"
        mode.id == "game_ninja_balloon" && isTwoPlayer -> "2 Người Chơi • Luân Phiên 1 Tiêu / Lượt"
        mode.id == "game_ninja_balloon" -> "1 Người Chơi • Phi Tiêu Hội Chợ"
        else -> mode.title
    }
    val cardShape = RoundedCornerShape(26.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xB8060A18))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 20.dp),
    ) {
        Surface(
            shape = cardShape,
            color = Color(0xF5111834),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.8.dp,
                    brush = Brush.verticalGradient(listOf(NeonCyan, NeonViolet.copy(alpha = 0.65f))),
                    shape = cardShape,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                // Tiêu đề + nút đóng (X)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(NeonCyan, Color(0xFF2962FF)))),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QuestionMark,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "HƯỚNG DẪN CÁCH CHƠI",
                                color = GoldAccent,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.6.sp,
                            )
                            Text(
                                text = subtitle,
                                color = Color(0xFFBFD8FF),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF))
                            .clickable(onClick = onDismiss),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    steps.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x991A2347))
                                .border(1.dp, item.accent.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(item.accent.copy(alpha = 0.20f)),
                            ) {
                                Text(text = item.badge, fontSize = 17.sp)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = TextPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = item.detail,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.5.sp,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                ArcadeGlowButton(
                    onClick = onDismiss,
                    gradient = listOf(Color(0xFF00C853), NeonCyan, Color(0xFF2979FF)),
                    glowColor = NeonCyan,
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "ĐÃ HIỂU • CHƠI TIẾP ▶",
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                    )
                }
            }
        }
    }
}

private fun buildGuideSteps(mode: ExperienceMode, isTwoPlayer: Boolean): List<GuideStepItem> = when {
    mode.id == "game_goalkeeper" && isTwoPlayer -> listOf(
        GuideStepItem(
            badge = "✋",
            title = "P1 (Thủ Môn) • Rê tay chọn góc bắt",
            detail = "Xòe bàn tay di chuyển trước camera để đưa tâm ngắm vào góc khung thành muốn bay người.",
            accent = NeonCyan,
        ),
        GuideStepItem(
            badge = "✊",
            title = "P1 • Nắm bàn tay lại để khóa kín góc",
            detail = "Vừa nắm bàn tay vào là khóa ngay góc bắt (tâm ngắm tự ẩn đi để P2 không nhìn lén!). Nắm ở giữa nếu muốn đứng yên.",
            accent = GoldAccent,
        ),
        GuideStepItem(
            badge = "👆",
            title = "P2 (Tiền Đạo) • Vuốt ngón tay để sút",
            detail = "Kéo ngón tay LÊN = Sút bổng góc cao • Kéo ngón tay XUỐNG = Sút sệt sát cỏ. Nghiêng trái/phải theo đúng hướng đầu ngón tay!",
            accent = Color(0xFFFF6D2D),
        ),
        GuideStepItem(
            badge = "🏆",
            title = "Luật tính điểm 10 lượt",
            detail = "Bóng qua hẳn vạch vôi tính bàn cho P2; Thủ môn bay đúng góc cản được tính điểm cho P1!",
            accent = Color(0xFF00E676),
        ),
    )

    mode.id == "game_goalkeeper" -> listOf(
        GuideStepItem(
            badge = "✋",
            title = "Xòe tay chọn góc bay trên khung thành",
            detail = "Đưa bàn tay mở trước camera để di chuyển tâm ngắm vào góc trái, phải, trên hoặc sát vạch vôi.",
            accent = NeonCyan,
        ),
        GuideStepItem(
            badge = "✊",
            title = "Nắm bàn tay lại để chốt góc bắt",
            detail = "Nắm tay lại là khóa ngay góc bay (Bot sẽ lập tức chạy đà sút). Nếu hết 3 giây không nắm tay, thủ môn sẽ đứng yên ở giữa!",
            accent = GoldAccent,
        ),
        GuideStepItem(
            badge = "🔥",
            title = "Bóng đặc biệt & Combo",
            detail = "Bắt Bóng Vàng để hồi +1♥ tim; né Bóng Gai Đỏ (Màn 3+) để không bị mất mạng!",
            accent = Color(0xFFFF6D2D),
        ),
    )

    mode.id == "game_soccer_kick" -> listOf(
        GuideStepItem(
            badge = "👆",
            title = "Kéo ngón tay LÊN → Sút bổng góc cao",
            detail = "Vuốt nhanh đầu ngón tay hướng lên trước camera để sút bổng vào góc chữ A (phá bia góc thưởng +30đ & +1⚽!).",
            accent = NeonCyan,
        ),
        GuideStepItem(
            badge = "👇",
            title = "Kéo ngón tay XUỐNG → Sút sệt sát cỏ",
            detail = "Kéo nhanh đầu ngón tay hướng xuống (chéo trái/phải) để tung cú sút sệt lăn qua vạch vôi đánh lừa thủ môn!",
            accent = Color(0xFF76FF03),
        ),
        GuideStepItem(
            badge = "🎯",
            title = "Lái bóng theo hướng đầu ngón tay",
            detail = "Góc nghiêng trái/phải của đường vuốt quyết định hướng bóng bay. Thủ môn AI đứng canh vạch vôi và chỉ bay đoán góc khi bạn sút!",
            accent = GoldAccent,
        ),
        GuideStepItem(
            badge = "🗣️",
            title = if (isTwoPlayer) "Luân lưu 2P luân phiên" else "Đánh đầu & vượt Hàng Rào",
            detail = if (isTwoPlayer) {
                "P1 và P2 luân phiên mỗi người 1 cú sút (mỗi người 5 bóng) — ai nhiều điểm hơn sẽ vô địch!"
            } else {
                "Có thể đưa trán chạm bóng để đánh đầu siêu lực; từ Màn 3+ cần sút tránh Hàng Rào cầu thủ!"
            },
            accent = Color(0xFFFF6D2D),
        ),
    )

    mode.id == "game_ninja_balloon" -> listOf(
        GuideStepItem(
            badge = "👆",
            title = "Gẩy đầu ngón tay hướng lên để phi tiêu",
            detail = "Đưa tay trước camera rồi gẩy nhanh hướng lên trái/giữa/phải — tiêu Kunai sẽ phóng đúng hướng đầu ngón tay!",
            accent = NeonCyan,
        ),
        GuideStepItem(
            badge = "🎁",
            title = "Bóng Quà (?) & Bóng Vàng",
            detail = "Bắn vỡ Bóng Quà để nhận thưởng ngẫu nhiên (cộng tiêu, nhân điểm, hoặc cướp tiêu đối thủ ở chế độ 2P). Tránh bắn Bóng Bom đen!",
            accent = GoldAccent,
        ),
        GuideStepItem(
            badge = "⚔️",
            title = if (isTwoPlayer) "Chế độ 2P: Mỗi lượt 1 tiêu" else "Vượt màn & tích Sét Xuyên Thấu",
            detail = if (isTwoPlayer) {
                "P1 và P2 luân phiên mỗi người phóng đúng 1 tiêu mỗi lượt!"
            } else {
                "Bắn trúng liên tiếp 3 quả để nạp Tiêu Sét Xuyên Thấu phá nhiều bóng cùng lúc!"
            },
            accent = Color(0xFFFF6D2D),
        ),
    )

    else -> listOf(
        GuideStepItem(
            badge = "✨",
            title = mode.title,
            detail = mode.howToPlay,
            accent = NeonCyan,
        ),
        GuideStepItem(
            badge = "🎥",
            title = "Ghi hình & Đổi camera",
            detail = "Đưa bàn tay hoặc khuôn mặt rõ nét vào khung hình camera để kích hoạt hiệu ứng mượt nhất.",
            accent = GoldAccent,
        ),
    )
}
