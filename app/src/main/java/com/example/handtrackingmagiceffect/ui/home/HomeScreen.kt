package com.example.handtrackingmagiceffect.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.handtrackingmagiceffect.domain.catalog.ExperienceCatalog
import com.example.handtrackingmagiceffect.domain.model.EffectCategory
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.domain.model.PlayerSupport
import com.example.handtrackingmagiceffect.domain.model.SelectedLoadout
import com.example.handtrackingmagiceffect.ui.common.AmbientArcadeBackground
import com.example.handtrackingmagiceffect.ui.common.ArcadeGlowButton
import com.example.handtrackingmagiceffect.ui.common.rememberNinjaUiSprites
import com.example.handtrackingmagiceffect.ui.theme.BorderSubtle
import com.example.handtrackingmagiceffect.ui.theme.FlameOrange
import com.example.handtrackingmagiceffect.ui.theme.GoldAccent
import com.example.handtrackingmagiceffect.ui.theme.HotBadgeRed
import com.example.handtrackingmagiceffect.ui.theme.NeonCyan
import com.example.handtrackingmagiceffect.ui.theme.NeonViolet
import com.example.handtrackingmagiceffect.ui.theme.SurfaceCard
import com.example.handtrackingmagiceffect.ui.theme.TextPrimary
import com.example.handtrackingmagiceffect.ui.theme.TextSecondary

/**
 * Route kết nối [HomeViewModel] với giao diện sảnh game Neon Arcade [HomeScreen].
 */
@Composable
fun HomeRouteScreen(
    viewModel: HomeViewModel,
    onOpenSettings: () -> Unit,
    onOpenCollection: () -> Unit,
    onLaunchMode: (ExperienceMode, SelectedLoadout, Boolean) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    HomeScreen(
        state = state,
        onOpenSettings = onOpenSettings,
        onOpenCollection = onOpenCollection,
        onGamesHeroClick = viewModel::onGamesHeroClick,
        onFaceMagicHeroClick = viewModel::onFaceMagicHeroClick,
        onSelectCategory = viewModel::selectCategory,
        onModeClick = viewModel::openModeDialog,
        onDismissDialog = viewModel::dismissDialog,
        onSelectPlayerMode = viewModel::selectPlayerMode,
        onSelectSoccerRole = viewModel::selectSoccerRole,
        onSelectPrimaryLoadout = viewModel::selectPrimaryLoadout,
        onSelectSecondaryLoadout = viewModel::selectSecondaryLoadout,
        onPlayNow = {
            val mode = state.dialogMode ?: return@HomeScreen
            val loadout = state.dialogLoadout
            val twoPlayer = state.dialogTwoPlayer
            viewModel.dismissDialog()
            onLaunchMode(mode, loadout, twoPlayer)
        },
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onOpenSettings: () -> Unit,
    onOpenCollection: () -> Unit,
    onGamesHeroClick: () -> Unit,
    onFaceMagicHeroClick: () -> Unit,
    onSelectCategory: (EffectCategory) -> Unit,
    onModeClick: (ExperienceMode) -> Unit,
    onDismissDialog: () -> Unit,
    onSelectPlayerMode: (Boolean) -> Unit,
    onSelectSoccerRole: (Boolean) -> Unit,
    onSelectPrimaryLoadout: (String) -> Unit,
    onSelectSecondaryLoadout: (String) -> Unit,
    onPlayNow: () -> Unit,
) {
    val spotlightMode = ExperienceCatalog.allModes.firstOrNull { it.id == "game_ninja_balloon" }
        ?: ExperienceCatalog.allModes.first()

    Box(modifier = Modifier.fillMaxSize()) {
        // Nền không gian cực quang + sao lấp lánh sống động 60 FPS
        AmbientArcadeBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Thanh Header sảnh game sang trọng: Cài đặt | Logo HAND MAGIC AR | Bộ sưu tập
            ArcadeTopHeader(
                onOpenSettings = onOpenSettings,
                onOpenCollection = onOpenCollection,
            )

            // Lưới nội dung chính: Banner Tiêu Điểm + 2 Thẻ Truy Cập Nhanh + Bộ lọc + Lưới Game 2 cột
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                // 1. BANNER TIÊU ĐIỂM ĐỘNG (Featured Spotlight) cho Game #1: Ninja Phi Bóng Hội Chợ!
                item(span = { GridItemSpan(2) }) {
                    FeaturedNinjaSpotlightCard(
                        onPlayClick = { onModeClick(spotlightMode) },
                    )
                }

                // 2. Hai thẻ truy cập nhanh chế độ Game AR 1P/2P & Phép Thuật Mắt/Miệng
                item(span = { GridItemSpan(2) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HeroFeatureCard(
                            title = "Game AR 1P/2P",
                            subtitle = "Đấu sĩ, Bắt gôn, Chưởng lực",
                            icon = Icons.Rounded.SportsEsports,
                            gradient = listOf(Color(0xFF4A148C), Color(0xFF0091EA)),
                            rimColor = NeonCyan,
                            onClick = onGamesHeroClick,
                            modifier = Modifier.weight(1.08f),
                        )
                        HeroFeatureCard(
                            title = "Mắt & Miệng",
                            subtitle = "Laser mắt, Hơi thở rồng",
                            icon = Icons.Rounded.AutoAwesome,
                            gradient = listOf(Color(0xFFE65100), HotBadgeRed),
                            rimColor = GoldAccent,
                            onClick = onFaceMagicHeroClick,
                            modifier = Modifier.weight(0.95f),
                        )
                    }
                }

                // 3. Hàng chip lọc danh mục phát sáng
                item(span = { GridItemSpan(2) }) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 2.dp),
                    ) {
                        items(EffectCategory.entries, key = { it.name }) { category ->
                            val selected = category == state.selectedCategory
                            val chipShape = RoundedCornerShape(22.dp)
                            Box(
                                modifier = Modifier
                                    .clip(chipShape)
                                    .background(
                                        if (selected) {
                                            Brush.horizontalGradient(listOf(NeonViolet, NeonCyan))
                                        } else {
                                            Brush.horizontalGradient(listOf(Color(0xCC161A2E), Color(0xCC1A1F38)))
                                        },
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) Color.White.copy(alpha = 0.65f) else BorderSubtle,
                                        shape = chipShape,
                                    )
                                    .clickable { onSelectCategory(category) }
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                            ) {
                                Text(
                                    text = category.labelVi,
                                    color = if (selected) Color.White else TextSecondary,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                }

                // 4. Lưới 2 cột các thẻ Game & Hiệu Ứng AR kiểu Poster cao cấp
                items(state.modes, key = { it.id }) { mode ->
                    ExperienceGridCard(
                        mode = mode,
                        onClick = { onModeClick(mode) },
                    )
                }
            }
        }
    }

    // Phòng chọn chế độ 1P/2P & Skin nhân vật trực quan trước khi vào chơi
    val dialogMode = state.dialogMode
    if (dialogMode != null) {
        ModeDetailDialog(
            mode = dialogMode,
            selectedLoadout = state.dialogLoadout,
            isTwoPlayer = state.dialogTwoPlayer,
            onSelectPlayerMode = onSelectPlayerMode,
            onSelectSoccerRole = onSelectSoccerRole,
            onSelectPrimary = onSelectPrimaryLoadout,
            onSelectSecondary = onSelectSecondaryLoadout,
            onDismiss = onDismissDialog,
            onPlayNow = onPlayNow,
        )
    }
}

@Composable
private fun ArcadeTopHeader(
    onOpenSettings: () -> Unit,
    onOpenCollection: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        GlassCircleAction(
            icon = Icons.Rounded.Settings,
            contentDescription = "Cài đặt",
            tint = TextPrimary,
            borderColor = Color.White.copy(alpha = 0.16f),
            onClick = onOpenSettings,
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "HAND MAGIC",
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "AR",
                    color = Color.Black,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(Brush.horizontalGradient(listOf(NeonCyan, GoldAccent)))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Text(
                text = "Tay • Mắt • Miệng • 2 Người Chơi",
                color = TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        GlassCircleAction(
            icon = Icons.Rounded.VideoLibrary,
            contentDescription = "Bộ sưu tập",
            tint = NeonCyan,
            borderColor = NeonCyan.copy(alpha = 0.45f),
            onClick = onOpenCollection,
        )
    }
}

@Composable
private fun GlassCircleAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    borderColor: Color,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color(0xC8161A2E))
            .border(1.2.dp, borderColor, CircleShape),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(21.dp))
    }
}

/**
 * Thẻ Tiêu Điểm (Featured Game Banner) đặt trên cùng sảnh chính:
 * Dùng `drawWithCache` dựng ánh sáng sân khấu & bóng 3D 1 lần nên cuộn cực kỳ mượt 0% lag!
 */
@Composable
private fun FeaturedNinjaSpotlightCard(
    onPlayClick: () -> Unit,
) {
    val sprites = rememberNinjaUiSprites()
    val cardShape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF28103E), Color(0xFF4C113A), Color(0xFF151C3E)),
                ),
            )
            .border(
                width = 1.6.dp,
                brush = Brush.linearGradient(
                    listOf(GoldAccent.copy(alpha = 0.85f), HotBadgeRed.copy(alpha = 0.7f), NeonCyan.copy(alpha = 0.85f)),
                ),
                shape = cardShape,
            )
            .drawWithCache {
                val w = size.width
                val h = size.height
                val glowBrush = Brush.radialGradient(
                    colors = listOf(GoldAccent.copy(alpha = 0.42f), HotBadgeRed.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(w * 0.78f, h * 0.52f),
                    radius = h * 0.85f,
                )
                val balloons = listOf(
                    Triple(Offset(w * 0.67f, h * 0.25f), 19f, HotBadgeRed),
                    Triple(Offset(w * 0.77f, h * 0.18f), 22f, GoldAccent),
                    Triple(Offset(w * 0.88f, h * 0.26f), 20f, NeonCyan),
                    Triple(Offset(w * 0.93f, h * 0.48f), 17f, Color(0xFFD500F9)),
                )
                val balloonBrushes = balloons.map { (c, rad, col) ->
                    Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.85f), col, col.copy(alpha = 0.48f)),
                        center = c - Offset(rad * 0.3f, rad * 0.3f),
                        radius = rad * 1.4f,
                    )
                }
                onDrawBehind {
                    drawCircle(brush = glowBrush, radius = h * 0.85f, center = Offset(w * 0.78f, h * 0.52f))
                    balloons.forEachIndexed { i, (center, rad, _) ->
                        drawCircle(brush = balloonBrushes[i], radius = rad, center = center)
                        drawCircle(Color.White.copy(alpha = 0.75f), radius = rad * 0.22f, center = center - Offset(rad * 0.3f, rad * 0.3f))
                    }
                }
            }
            .clickable(onClick = onPlayClick),
    ) {
        // Ảnh Ninja thật đang phi tiêu
        sprites.throwPose?.let { pose ->
            Image(
                bitmap = pose,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(124.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = (-10).dp, y = 2.dp),
            )
        }
        sprites.kunai?.let { kunai ->
            Image(
                bitmap = kunai,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(40.dp)
                    .align(Alignment.CenterEnd)
                    .offset(x = (-102).dp, y = (-14).dp)
                    .rotate(38f),
            )
        }

        // Nội dung bên trái: Badge HOT + Tiêu đề + Mô tả + Nút CHƠI NGAY phát sáng
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.horizontalGradient(listOf(GoldAccent, FlameOrange)))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = Color.Black, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("NỔI BẬT", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "1P / 2P",
                    color = NeonCyan,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xB80A0E1C))
                        .border(1.dp, NeonCyan.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

            Column(modifier = Modifier.fillMaxWidth(0.64f)) {
                Text(
                    text = "Ninja Phi Bóng\nHội Chợ",
                    color = Color.White,
                    fontSize = 20.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Gẩy tay phi Kunai • Bóng Quà & Cướp Tiêu!",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            ArcadeGlowButton(
                onClick = onPlayClick,
                height = 38.dp,
                gradient = listOf(NeonViolet, HotBadgeRed, FlameOrange),
                glowColor = HotBadgeRed,
                modifier = Modifier.width(152.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(4.dp))
                Text("CHƠI NGAY", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
            }
        }
    }
}

@Composable
private fun HeroFeatureCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: List<Color>,
    rimColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .height(92.dp)
            .clip(shape)
            .background(Brush.linearGradient(gradient))
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(listOf(rimColor.copy(alpha = 0.75f), Color.White.copy(alpha = 0.10f))),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.22f),
            modifier = Modifier
                .size(56.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 6.dp, y = 6.dp),
        )
        Column(modifier = Modifier.align(Alignment.TopStart)) {
            Text(text = title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ExperienceGridCard(
    mode: ExperienceMode,
    onClick: () -> Unit,
) {
    val accent = Color(mode.primaryColorHex)
    val cardShape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xEE181C33), SurfaceCard),
                ),
            )
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.65f), BorderSubtle, Color.White.copy(alpha = 0.12f)),
                ),
                shape = cardShape,
            )
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.90f),
        ) {
            ModePreviewArt(mode = mode, modifier = Modifier.fillMaxSize())

            // Nhãn HOT lửa rực rỡ góc trên trái
            if (mode.isHot) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Brush.horizontalGradient(listOf(HotBadgeRed, FlameOrange)))
                        .padding(horizontal = 6.dp, vertical = 2.5.dp),
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("HOT", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                }
            }

            // Nhãn 2P sáng neon góc trên phải
            if (mode.playerSupport == PlayerSupport.VERSUS_OR_COOP) {
                Text(
                    text = "1P/2P",
                    color = Color.Black,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(NeonCyan)
                        .padding(horizontal = 7.dp, vertical = 2.5.dp),
                )
            }

            // Nhãn số lượng Skin có thể tùy biến
            if (mode.primaryLoadoutOptions.isNotEmpty()) {
                Text(
                    text = "${mode.primaryLoadoutOptions.size} Skin",
                    color = GoldAccent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xCC0D1020))
                        .border(0.8.dp, GoldAccent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp)) {
            Text(
                text = mode.title,
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = mode.subtitle,
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
