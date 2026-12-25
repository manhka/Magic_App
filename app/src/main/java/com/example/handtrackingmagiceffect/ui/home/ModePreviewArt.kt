package com.example.handtrackingmagiceffect.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.domain.model.ModeBehavior
import com.example.handtrackingmagiceffect.ui.common.rememberNinjaUiSprites
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ảnh bìa nghệ thuật 3D Neon Arcade cho từng chế độ AR & Mini-Game:
 * - Kết hợp đồ họa vector tạo khối đa lớp (ánh sáng sân khấu, bóng 3D RadialGradient, tia năng lượng)
 *   với ảnh Sprite Ninja & Kunai thật cho các game chiến đấu/phi tiêu!
 */
@Composable
fun ModePreviewArt(
    mode: ExperienceMode,
    modifier: Modifier = Modifier,
) {
    val primary = Color(mode.primaryColorHex)
    val secondary = Color(mode.secondaryColorHex)
    val ninjaSprites = rememberNinjaUiSprites()

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFF0E1022),
                    primary.copy(alpha = 0.28f),
                    Color(0xFF141730),
                    secondary.copy(alpha = 0.32f),
                ),
            ),
        ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.46f
            val r = minOf(w, h) * 0.28f

            // Luồng sáng sân khấu chéo nhẹ từ góc trên tạo chiều sâu điện ảnh
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.55f), secondary.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(cx, cy * 0.92f),
                    radius = maxOf(w, h) * 0.72f,
                ),
            )

            // Họa tiết lưới năng lượng mờ tinh tế phía sau
            val gridStep = (w / 6f).coerceAtLeast(24f)
            var gx = gridStep
            while (gx < w) {
                drawLine(Color.White.copy(alpha = 0.045f), Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                gx += gridStep
            }

            when (mode.behavior) {
                ModeBehavior.GAME_NINJA_BALLOON -> {
                    // Gian hàng bảng gỗ hội chợ + mái hiên sọc Đỏ-Kem + bóng bay 3D bóng loáng
                    val bLeft = w * 0.12f
                    val bTop = h * 0.17f
                    val bWidth = w * 0.76f
                    val bHeight = h * 0.44f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF5A331C), Color(0xFF2D160B))),
                        topLeft = Offset(bLeft, bTop),
                        size = Size(bWidth, bHeight),
                        cornerRadius = CornerRadius(14f, 14f),
                    )
                    drawRoundRect(
                        color = Color(0xFFFFCA28),
                        topLeft = Offset(bLeft, bTop),
                        size = Size(bWidth, bHeight),
                        cornerRadius = CornerRadius(14f, 14f),
                        style = Stroke(width = 4.5f),
                    )

                    // Mái hiên sọc Đỏ-Kem trên đỉnh khung bảng
                    val stripes = 6
                    val sw = bWidth / stripes
                    for (i in 0 until stripes) {
                        val sx = bLeft + i * sw
                        val c = if (i % 2 == 0) Color(0xFFE53935) else Color(0xFFFFF8E1)
                        drawRect(c, topLeft = Offset(sx, bTop - 10f), size = Size(sw + 1f, 12f))
                        drawCircle(c, radius = sw * 0.5f, center = Offset(sx + sw * 0.5f, bTop + 2f))
                    }

                    // 8 quả bóng 3D tạo khối bằng RadialGradient
                    val balloonPalette = listOf(
                        Color(0xFFFF2E63), Color(0xFF00E5FF), Color(0xFFFFD54F), Color(0xFFD500F9),
                        Color(0xFF00E676), Color(0xFFFF6D2D), Color(0xFF00BFA5), Color(0xFFFF4081),
                    )
                    for (row in 0 until 2) {
                        for (col in 0 until 4) {
                            val idx = row * 4 + col
                            val bx = bLeft + bWidth * (0.16f + col * 0.225f)
                            val by = bTop + bHeight * (0.34f + row * 0.40f)
                            draw3dMiniBalloon(bx, by, r * 0.27f, balloonPalette[idx])
                        }
                    }

                    // Vệt chém năng lượng Cyan vút lên khung bóng
                    drawLine(
                        brush = Brush.linearGradient(listOf(Color.Transparent, Color(0xFF00E5FF), Color.White)),
                        start = Offset(w * 0.28f, h * 0.85f),
                        end = Offset(w * 0.66f, h * 0.48f),
                        strokeWidth = 9f,
                        cap = StrokeCap.Round,
                    )
                }

                ModeBehavior.GAME_FINGER_FIGHTER -> {
                    // Tia sét va chạm chéo bùng nổ giữa 2 đấu sĩ
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFEA00), FlameBurstOrange, Color.Transparent),
                            center = Offset(cx, cy),
                            radius = r * 1.15f,
                        ),
                        radius = r * 1.15f,
                        center = Offset(cx, cy),
                    )
                    drawLine(primary, Offset(cx - r * 1.2f, cy - r * 0.5f), Offset(cx + r * 1.2f, cy + r * 0.5f), strokeWidth = 5f, cap = StrokeCap.Round)
                    drawLine(secondary, Offset(cx + r * 1.2f, cy - r * 0.5f), Offset(cx - r * 1.2f, cy + r * 0.5f), strokeWidth = 5f, cap = StrokeCap.Round)
                    drawCircle(Color.White, radius = r * 0.22f, center = Offset(cx, cy))
                }

                ModeBehavior.GAME_CHARGE_BLAST -> {
                    // Cột chưởng năng lượng cực đại bắn thẳng lên bầu trời
                    drawLine(
                        brush = Brush.verticalGradient(listOf(primary.copy(alpha = 0.2f), primary, Color.White)),
                        start = Offset(cx, 0f),
                        end = Offset(cx, cy),
                        strokeWidth = r * 1.05f,
                        cap = StrokeCap.Round,
                    )
                    drawLine(Color.White, Offset(cx, 0f), Offset(cx, cy), strokeWidth = r * 0.40f, cap = StrokeCap.Round)
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color.White, secondary, primary, Color.Transparent), Offset(cx, cy), r * 1.35f),
                        radius = r * 1.35f,
                        center = Offset(cx, cy),
                    )
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = r * 0.92f, center = Offset(cx, cy), style = Stroke(width = 3.5f))
                }

                ModeBehavior.GAME_GOALKEEPER, ModeBehavior.GAME_SOCCER_KICK -> {
                    // Khung thành sân vận động neon + lưới chéo + bóng phát sáng 3D
                    val gLeft = w * 0.14f
                    val gTop = h * 0.18f
                    val gW = w * 0.72f
                    val gH = h * 0.42f
                    for (i in 1..5) {
                        val lx = gLeft + gW * (i / 6f)
                        drawLine(Color.White.copy(alpha = 0.18f), Offset(lx, gTop), Offset(lx, gTop + gH), strokeWidth = 1.8f)
                    }
                    for (j in 1..2) {
                        val ly = gTop + gH * (j / 3f)
                        drawLine(Color.White.copy(alpha = 0.18f), Offset(gLeft, ly), Offset(gLeft + gW, ly), strokeWidth = 1.8f)
                    }
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(gLeft, gTop),
                        size = Size(gW, gH),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = 6f),
                    )
                    val ballC = Offset(cx, cy + r * 0.56f)
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color.White, Color(0xFFCFD8DC), Color(0xFF455A64)), ballC - Offset(r * 0.15f, r * 0.15f), r * 0.65f),
                        radius = r * 0.50f,
                        center = ballC,
                    )
                    drawCircle(secondary, radius = r * 0.58f, center = ballC, style = Stroke(width = 3.5f))
                }

                ModeBehavior.GAME_MOUTH_CATCH -> {
                    // Các viên kẹo/trái cây 3D rơi xuống vòng phát sáng
                    draw3dMiniBalloon(cx - r * 0.65f, cy - r * 0.62f, r * 0.30f, Color(0xFFFFD54F))
                    draw3dMiniBalloon(cx + r * 0.52f, cy - r * 0.32f, r * 0.33f, primary)
                    draw3dMiniBalloon(cx - r * 0.10f, cy - r * 0.05f, r * 0.25f, Color(0xFFFF4081))
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFF00E676).copy(alpha = 0.35f), Color.Transparent), Offset(cx, cy + r * 0.65f), r * 0.9f),
                        radius = r * 0.9f,
                        center = Offset(cx, cy + r * 0.65f),
                    )
                    drawCircle(Color(0xFF00E676), radius = r * 0.62f, center = Offset(cx, cy + r * 0.65f), style = Stroke(width = 6f))
                }

                ModeBehavior.VFX_LASER_EYES, ModeBehavior.VFX_AMATERASU_SHARINGAN -> {
                    // Đôi mắt Sharingan / Laser rực cháy với vòng đồng tử nhiều lớp
                    for (side in listOf(-1f, 1f)) {
                        val ex = cx + side * r * 0.68f
                        drawCircle(
                            brush = Brush.radialGradient(listOf(Color.White, primary, Color(0xFF4A0010)), Offset(ex, cy), r * 0.54f),
                            radius = r * 0.50f,
                            center = Offset(ex, cy),
                        )
                        drawCircle(Color.Black, radius = r * 0.26f, center = Offset(ex, cy), style = Stroke(width = 3f))
                        drawCircle(Color.Black, radius = r * 0.14f, center = Offset(ex, cy))
                        for (k in 0 until 3) {
                            val a = Math.toRadians(k * 120.0 - 30.0)
                            drawCircle(
                                Color.Black,
                                radius = r * 0.07f,
                                center = Offset(ex + cos(a).toFloat() * r * 0.26f, cy + sin(a).toFloat() * r * 0.26f),
                            )
                        }
                    }
                }

                ModeBehavior.VFX_FINGER_HEROES, ModeBehavior.VFX_ELEMENTAL_FINGER_ORBS -> {
                    // 5 quả cầu nguyên tố phát sáng theo hình vòng cung 5 đầu ngón tay
                    val colors = listOf(Color(0xFFFF5252), Color(0xFF00E5FF), Color(0xFFFFD600), Color(0xFF69F0AE), Color(0xFFD500F9))
                    colors.forEachIndexed { idx, c ->
                        val angle = Math.toRadians(195.0 + idx * 38.0)
                        val px = cx + cos(angle).toFloat() * r * 1.15f
                        val py = cy + sin(angle).toFloat() * r * 0.85f + r * 0.22f
                        drawCircle(
                            brush = Brush.radialGradient(listOf(Color.White, c, Color.Transparent), Offset(px, py), r * 0.52f),
                            radius = r * 0.52f,
                            center = Offset(px, py),
                        )
                    }
                }

                else -> {
                    // Vòng tròn ma thuật đa tầng + ngôi sao năng lượng
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color.White, primary, Color.Transparent), Offset(cx, cy), r * 1.25f),
                        radius = r * 1.25f,
                        center = Offset(cx, cy),
                    )
                    drawCircle(primary, radius = r * 0.96f, center = Offset(cx, cy), style = Stroke(width = 6f))
                    drawCircle(secondary, radius = r * 0.66f, center = Offset(cx, cy), style = Stroke(width = 3.5f))
                    drawSparkleStar(cx, cy, r * 0.55f, Color.White)
                }
            }
        }

        // Chồng ảnh Sprite Ninja thật siêu sắc nét cho các game Ninja!
        when (mode.behavior) {
            ModeBehavior.GAME_NINJA_BALLOON -> {
                ninjaSprites.throwPose?.let { pose ->
                    Image(
                        bitmap = pose,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(72.dp)
                            .align(Alignment.BottomStart)
                            .offset(x = 8.dp, y = (-2).dp),
                    )
                }
                ninjaSprites.kunai?.let { kunai ->
                    Image(
                        bitmap = kunai,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(34.dp)
                            .align(Alignment.Center)
                            .offset(x = 18.dp, y = 16.dp)
                            .rotate(32f),
                    )
                }
            }
            ModeBehavior.GAME_FINGER_FIGHTER -> {
                ninjaSprites.attackPose?.let { pose ->
                    Image(
                        bitmap = pose,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(74.dp)
                            .align(Alignment.CenterStart)
                            .offset(x = 6.dp, y = 8.dp),
                    )
                    Image(
                        bitmap = pose,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(secondary.copy(alpha = 0.55f), BlendMode.SrcAtop),
                        modifier = Modifier
                            .size(74.dp)
                            .align(Alignment.CenterEnd)
                            .offset(x = (-6).dp, y = 8.dp)
                            .graphicsLayer(scaleX = -1f),
                    )
                }
            }
            else -> Unit
        }

        // Phủ bóng tối mượt ở mép dưới để tiêu đề & thẻ game đọc rõ như poster game
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.08f),
                        0.32f to Color.Transparent,
                        0.72f to Color.Transparent,
                        1.0f to Color(0xCC0D0F1E),
                    ),
                ),
        )
    }
}

private val FlameBurstOrange = Color(0xFFFF6D2D)

private fun DrawScope.draw3dMiniBalloon(cx: Float, cy: Float, r: Float, color: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.85f), color, color.copy(alpha = 0.55f)),
            center = Offset(cx - r * 0.30f, cy - r * 0.32f),
            radius = r * 1.4f,
        ),
        radius = r,
        center = Offset(cx, cy),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.72f),
        radius = r * 0.22f,
        center = Offset(cx - r * 0.30f, cy - r * 0.30f),
    )
}

private fun DrawScope.drawSparkleStar(cx: Float, cy: Float, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(cx, cy - radius)
        lineTo(cx + radius * 0.24f, cy - radius * 0.24f)
        lineTo(cx + radius, cy)
        lineTo(cx + radius * 0.24f, cy + radius * 0.24f)
        lineTo(cx, cy + radius)
        lineTo(cx - radius * 0.24f, cy + radius * 0.24f)
        lineTo(cx - radius, cy)
        lineTo(cx - radius * 0.24f, cy - radius * 0.24f)
        close()
    }
    drawPath(path, color = color)
}
