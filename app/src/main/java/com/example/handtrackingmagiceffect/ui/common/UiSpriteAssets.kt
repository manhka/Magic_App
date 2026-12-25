package com.example.handtrackingmagiceffect.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.handtrackingmagiceffect.ui.theme.FlameOrange
import com.example.handtrackingmagiceffect.ui.theme.GoldAccent
import com.example.handtrackingmagiceffect.ui.theme.HotBadgeRed
import com.example.handtrackingmagiceffect.ui.theme.NeonCyan
import com.example.handtrackingmagiceffect.ui.theme.NeonViolet
import com.example.handtrackingmagiceffect.ui.theme.ObsidianBg

/**
 * Bộ ảnh Sprite nhân vật được cắt sẵn 1 khung hình đẹp nhất và cache trong RAM
 * để dùng mượt ở 60–120 FPS trên Trang chủ, Ảnh bìa thẻ game và Phòng chọn nhân vật.
 */
data class NinjaUiSprites(
    val idlePose: ImageBitmap?,
    val throwPose: ImageBitmap?,
    val attackPose: ImageBitmap?,
    val kunai: ImageBitmap?,
)

object UiSpriteCache {
    @Volatile
    private var cachedNinja: NinjaUiSprites? = null

    fun getNinjaSprites(context: Context): NinjaUiSprites {
        cachedNinja?.let { return it }
        synchronized(this) {
            cachedNinja?.let { return it }
            val loaded = NinjaUiSprites(
                idlePose = loadSheetFrame(context, "sprites/fighters/ninja/idle.png", frameIndex = 0, totalFrames = 10),
                throwPose = loadSheetFrame(context, "sprites/fighters/ninja/throw.png", frameIndex = 4, totalFrames = 10),
                attackPose = loadSheetFrame(context, "sprites/fighters/ninja/attack.png", frameIndex = 4, totalFrames = 10),
                kunai = loadSingleBitmap(context, "sprites/fighters/ninja/kunai.png"),
            )
            cachedNinja = loaded
            return loaded
        }
    }

    private fun loadSheetFrame(
        context: Context,
        assetPath: String,
        frameIndex: Int,
        totalFrames: Int,
    ): ImageBitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        val sheet = context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return null
        val frameW = (sheet.width / totalFrames.coerceAtLeast(1)).coerceAtLeast(1)
        val safeIdx = frameIndex.coerceIn(0, totalFrames - 1)
        val frame = Bitmap.createBitmap(sheet, safeIdx * frameW, 0, frameW, sheet.height)
        sheet.recycle()
        frame.asImageBitmap()
    }.getOrNull()

    private fun loadSingleBitmap(context: Context, assetPath: String): ImageBitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }?.asImageBitmap()
    }.getOrNull()
}

@Composable
fun rememberNinjaUiSprites(): NinjaUiSprites {
    val context = LocalContext.current.applicationContext
    return remember(context) { UiSpriteCache.getNinjaSprites(context) }
}

/**
 * Nền không gian Neon Arcade sâu và mượt tuyệt đối (dùng `drawWithCache` chỉ dựng shader 1 lần,
 * KHÔNG vẽ lại 60fps mỗi khung hình nên cuộn trang siêu mượt không bao giờ giật lag!).
 */
@Composable
fun AmbientArcadeBackground(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val orb1Center = Offset(w * 0.16f, h * 0.12f)
                val orb2Center = Offset(w * 0.88f, h * 0.30f)
                val orb3Center = Offset(w * 0.45f, h * 0.88f)

                val orb1 = Brush.radialGradient(
                    colors = listOf(NeonViolet.copy(alpha = 0.26f), Color.Transparent),
                    center = orb1Center,
                    radius = w * 0.72f,
                )
                val orb2 = Brush.radialGradient(
                    colors = listOf(NeonCyan.copy(alpha = 0.18f), Color.Transparent),
                    center = orb2Center,
                    radius = w * 0.62f,
                )
                val orb3 = Brush.radialGradient(
                    colors = listOf(HotBadgeRed.copy(alpha = 0.15f), Color.Transparent),
                    center = orb3Center,
                    radius = w * 0.72f,
                )

                onDrawBehind {
                    drawCircle(brush = orb1, radius = w * 0.72f, center = orb1Center)
                    drawCircle(brush = orb2, radius = w * 0.62f, center = orb2Center)
                    drawCircle(brush = orb3, radius = w * 0.72f, center = orb3Center)

                    for (i in 0 until 18) {
                        val sx = ((i * 197 + 43) % 100) / 100f * w
                        val sy = ((i * 313 + 29) % 100) / 100f * h
                        val starColor = when (i % 3) {
                            0 -> GoldAccent
                            1 -> NeonCyan
                            else -> Color.White
                        }
                        drawCircle(
                            color = starColor.copy(alpha = 0.32f),
                            radius = if (i % 4 == 0) 2.6f else 1.6f,
                            center = Offset(sx, sy),
                        )
                    }
                }
            },
    )
}

/**
 * Nút bấm phong cách Arcade 3D bóng loáng (tối ưu hiệu năng 0% giật lag — không dùng animated shadow!).
 */
@Composable
fun ArcadeGlowButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 54.dp,
    gradient: List<Color> = listOf(NeonViolet, HotBadgeRed, FlameOrange),
    glowColor: Color = NeonViolet,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val bgBrush = remember(gradient) { Brush.horizontalGradient(gradient) }
    val rimBrush = remember(glowColor) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.65f), glowColor.copy(alpha = 0.35f)))
    }
    val glossBrush = remember {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent))
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(bgBrush)
            .border(width = 1.5.dp, brush = rimBrush, shape = shape)
            .clickable(onClick = onClick),
    ) {
        // Lớp phản chiếu bóng loáng 3D nửa trên nút
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(height * 0.44f)
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 24.dp, bottomEnd = 24.dp))
                .background(glossBrush),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}
