package com.example.handtrackingmagiceffect.ui.home

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.handtrackingmagiceffect.domain.catalog.ExperienceCatalog
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.domain.model.LoadoutOption
import com.example.handtrackingmagiceffect.domain.model.LoadoutSlot
import com.example.handtrackingmagiceffect.domain.model.ModeBehavior
import com.example.handtrackingmagiceffect.domain.model.PlayerSupport
import com.example.handtrackingmagiceffect.domain.model.SelectedLoadout
import com.example.handtrackingmagiceffect.domain.model.TrackingRequirement
import com.example.handtrackingmagiceffect.ui.common.ArcadeGlowButton
import com.example.handtrackingmagiceffect.ui.common.rememberNinjaUiSprites
import com.example.handtrackingmagiceffect.ui.theme.BorderSubtle
import com.example.handtrackingmagiceffect.ui.theme.FlameOrange
import com.example.handtrackingmagiceffect.ui.theme.GoldAccent
import com.example.handtrackingmagiceffect.ui.theme.HotBadgeRed
import com.example.handtrackingmagiceffect.ui.theme.NeonCyan
import com.example.handtrackingmagiceffect.ui.theme.NeonViolet
import com.example.handtrackingmagiceffect.ui.theme.SuccessGreen
import com.example.handtrackingmagiceffect.ui.theme.SurfaceElevated
import com.example.handtrackingmagiceffect.ui.theme.TextPrimary
import com.example.handtrackingmagiceffect.ui.theme.TextSecondary

/**
 * Phòng Chờ Chọn Nhân Vật & Chế Độ (Pre-Game Arcade Lobby):
 * - Sân khấu xem trước Ninja TRỰC TIẾP theo skin vừa chọn (hiện P1 vs P2 khi chọn 2 Người Chơi!).
 * - Chọn 1 Người / 2 Người rõ ràng với hiệu ứng viền sáng 3D.
 * - Thẻ chọn Skin có hình xem trước nhân vật/nguyên tố + nút `VÀO CHƠI NGAY ▶` phát sáng rực rỡ.
 */
@Composable
fun ModeDetailDialog(
    mode: ExperienceMode,
    selectedLoadout: SelectedLoadout,
    isTwoPlayer: Boolean,
    onSelectPlayerMode: (Boolean) -> Unit,
    onSelectSoccerRole: (Boolean) -> Unit = {},
    onSelectPrimary: (String) -> Unit,
    onSelectSecondary: (String) -> Unit,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit,
) {
    val accent = Color(mode.primaryColorHex)
    val dialogShape = RoundedCornerShape(28.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(
                    width = 1.6.dp,
                    brush = Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.8f), NeonViolet.copy(alpha = 0.45f), BorderSubtle),
                    ),
                    shape = dialogShape,
                ),
            shape = dialogShape,
            color = Color(0xF5111426),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                // 1. Sân khấu xem trước trực tiếp (hiện Ninja thật cập nhật theo Skin & 1P/2P!)
                LobbyStageBanner(
                    mode = mode,
                    selectedLoadout = selectedLoadout,
                    isTwoPlayer = isTwoPlayer,
                    onDismiss = onDismiss,
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = mode.description,
                    color = TextPrimary,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x991C213D))
                        .border(1.dp, NeonCyan.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Mẹo chơi: ${mode.howToPlay}",
                        color = Color(0xFFD6E4FF),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }

                // 2. Chuỗi kết ấn (cho các hiệu ứng Anime)
                if (mode.sequence.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    SectionHeading("CHUỖI KẾT ẤN (SEQUENCE)")
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        mode.sequence.forEach { step ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceElevated)
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .background(Brush.linearGradient(listOf(NeonViolet, NeonCyan)), CircleShape),
                                ) {
                                    Text("${step.order}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(step.label, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    Text(
                                        text = "Cử chỉ: ${step.requiredGesture.labelVi}",
                                        color = TextSecondary,
                                        fontSize = 11.5.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Bộ chọn chế độ 1 Người / 2 Người kiểu Arcade 3D
                val isSoccerFamily = mode.behavior == ModeBehavior.GAME_GOALKEEPER || mode.behavior == ModeBehavior.GAME_SOCCER_KICK
                if (mode.playerSupport == PlayerSupport.VERSUS_OR_COOP) {
                    Spacer(Modifier.height(14.dp))
                    SectionHeading("CHẾ ĐỘ CHƠI")
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PlayerModeArcadeTile(
                            title = "1 Người Chơi",
                            subtitle = if (isSoccerFamily) "Đấu với Bot" else "Chinh phục 3⭐",
                            icon = Icons.Rounded.Person,
                            selected = !isTwoPlayer,
                            accent = NeonCyan,
                            onClick = { onSelectPlayerMode(false) },
                            modifier = Modifier.weight(1f),
                        )
                        PlayerModeArcadeTile(
                            title = "2 Người Chơi",
                            subtitle = if (isSoccerFamily) "Sút vs Bắt Gôn" else "Đổi lượt & Cướp tiêu",
                            icon = Icons.Rounded.Groups,
                            selected = isTwoPlayer,
                            accent = FlameOrange,
                            onClick = { onSelectPlayerMode(true) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // 3B. Bộ chọn Vai Trò: Người Bắt (Thủ Môn) hoặc Người Sút (Tiền Đạo) trước khi vào game Bóng Đá!
                if (isSoccerFamily && !isTwoPlayer) {
                    val isKeeperSelected = mode.behavior == ModeBehavior.GAME_GOALKEEPER
                    Spacer(Modifier.height(14.dp))
                    SectionHeading("CHỌN VAI TRÒ CỦA BẠN")
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PlayerModeArcadeTile(
                            title = "Người Bắt",
                            subtitle = "Chấm góc bay bắt",
                            icon = Icons.Rounded.PanTool,
                            selected = isKeeperSelected,
                            accent = SuccessGreen,
                            onClick = { onSelectSoccerRole(true) },
                            modifier = Modifier.weight(1f),
                        )
                        PlayerModeArcadeTile(
                            title = "Người Sút",
                            subtitle = "Vuốt sút góc chữ A",
                            icon = Icons.Rounded.SportsSoccer,
                            selected = !isKeeperSelected,
                            accent = GoldAccent,
                            onClick = { onSelectSoccerRole(false) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // 4. Chọn Nhân vật / Vật phẩm chính (có hình xem trước nhân vật trực quan!)
                if (mode.primaryLoadoutOptions.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    val primarySlot = mode.primaryLoadoutOptions.first().slot
                    LoadoutShowcaseRow(
                        title = "CHỌN ${primarySlot.labelVi.uppercase()}",
                        options = mode.primaryLoadoutOptions,
                        selectedId = selectedLoadout.primaryId,
                        isCharacterSlot = primarySlot == LoadoutSlot.CHARACTER_P1 || primarySlot == LoadoutSlot.CHARACTER_P2,
                        onSelect = onSelectPrimary,
                    )
                }

                // 5. Chọn Nhân vật P2 (hiện khi chọn 2P) hoặc vật phẩm phụ
                val showSecondary = mode.secondaryLoadoutOptions.isNotEmpty() && (
                    mode.secondaryLoadoutOptions.first().slot != LoadoutSlot.CHARACTER_P2 || isTwoPlayer
                    )
                if (showSecondary) {
                    Spacer(Modifier.height(12.dp))
                    val secondarySlot = mode.secondaryLoadoutOptions.first().slot
                    LoadoutShowcaseRow(
                        title = "CHỌN ${secondarySlot.labelVi.uppercase()}",
                        options = mode.secondaryLoadoutOptions,
                        selectedId = selectedLoadout.secondaryId.orEmpty(),
                        isCharacterSlot = secondarySlot == LoadoutSlot.CHARACTER_P1 || secondarySlot == LoadoutSlot.CHARACTER_P2,
                        onSelect = onSelectSecondary,
                    )
                }

                Spacer(Modifier.height(18.dp))

                // 6. Nút VÀO CHƠI NGAY phát sáng 3D cuốn hút
                ArcadeGlowButton(
                    onClick = onPlayNow,
                    height = 54.dp,
                    gradient = if (isTwoPlayer) {
                        listOf(FlameOrange, HotBadgeRed, NeonViolet)
                    } else {
                        listOf(NeonViolet, HotBadgeRed, FlameOrange)
                    },
                    glowColor = if (isTwoPlayer) FlameOrange else HotBadgeRed,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(6.dp))
                    val playLabel = when {
                        isTwoPlayer && isSoccerFamily -> "VÀO ĐẤU PENALTY 2P"
                        isTwoPlayer -> "VÀO ĐẤU 2 NGƯỜI NGAY"
                        mode.behavior == ModeBehavior.GAME_GOALKEEPER -> "VÀO LÀM THỦ MÔN NGAY"
                        mode.behavior == ModeBehavior.GAME_SOCCER_KICK -> "VÀO SÚT PHẠT NGAY"
                        else -> "VÀO CHƠI NGAY"
                    }
                    Text(
                        text = playLabel,
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                    )
                }
            }
        }
    }
}

/**
 * Sân khấu xem trước trực tiếp trên đầu Lobby:
 * - Với game Ninja / Đấu sĩ: hiển thị Ninja thật đứng trên bục sáng (đổi màu sống động theo Skin chọn!)
 *   và tự bật cảnh đối đầu `P1 VS P2` khi bật chế độ 2 Người Chơi!
 */
@Composable
private fun LobbyStageBanner(
    mode: ExperienceMode,
    selectedLoadout: SelectedLoadout,
    isTwoPlayer: Boolean,
    onDismiss: () -> Unit,
) {
    val isNinjaStage = mode.behavior == ModeBehavior.GAME_NINJA_BALLOON || mode.behavior == ModeBehavior.GAME_FINGER_FIGHTER
    val sprites = rememberNinjaUiSprites()
    val p1Opt = ExperienceCatalog.findLoadoutOption(mode, selectedLoadout.primaryId)
    val p2Opt = ExperienceCatalog.findLoadoutOption(mode, selectedLoadout.secondaryId)
    val p1Color = Color(p1Opt?.primaryColorHex ?: mode.primaryColorHex)
    val p2Color = Color(p2Opt?.primaryColorHex ?: 0xFFFF6D2D)

    val bannerShape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(bannerShape)
            .border(1.2.dp, Color.White.copy(alpha = 0.16f), bannerShape),
    ) {
        if (isNinjaStage && sprites.throwPose != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF121029), p1Color.copy(alpha = 0.25f), Color(0xFF191234), p2Color.copy(alpha = if (isTwoPlayer) 0.28f else 0.12f)),
                        ),
                    )
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val p1Glow = Brush.radialGradient(listOf(p1Color.copy(alpha = 0.55f), Color.Transparent), Offset(w * 0.28f, h * 0.62f), h * 0.65f)
                        val p2Glow = Brush.radialGradient(listOf(p2Color.copy(alpha = 0.55f), Color.Transparent), Offset(w * 0.72f, h * 0.62f), h * 0.65f)
                        val soloGlow = Brush.radialGradient(listOf(p1Color.copy(alpha = 0.62f), GoldAccent.copy(alpha = 0.16f), Color.Transparent), Offset(w * 0.5f, h * 0.58f), h * 0.78f)
                        onDrawBehind {
                            if (isTwoPlayer) {
                                drawCircle(brush = p1Glow, radius = h * 0.65f, center = Offset(w * 0.28f, h * 0.62f))
                                drawCircle(brush = p2Glow, radius = h * 0.65f, center = Offset(w * 0.72f, h * 0.62f))
                            } else {
                                drawCircle(brush = soloGlow, radius = h * 0.78f, center = Offset(w * 0.5f, h * 0.58f))
                            }
                        }
                    },
            ) {
                val pose = if (mode.behavior == ModeBehavior.GAME_NINJA_BALLOON) sprites.throwPose else (sprites.attackPose ?: sprites.throwPose)
                val p1Tint = if (p1Opt?.id == "ninja_wind") null else ColorFilter.tint(p1Color.copy(alpha = 0.45f), BlendMode.SrcAtop)
                val p2Tint = ColorFilter.tint(p2Color.copy(alpha = 0.48f), BlendMode.SrcAtop)

                if (isTwoPlayer) {
                    Image(
                        bitmap = pose,
                        contentDescription = "Ninja P1",
                        contentScale = ContentScale.Fit,
                        colorFilter = p1Tint,
                        modifier = Modifier
                            .size(116.dp)
                            .align(Alignment.BottomStart)
                            .offset(x = 22.dp, y = (-16).dp),
                    )
                    Image(
                        bitmap = pose,
                        contentDescription = "Ninja P2",
                        contentScale = ContentScale.Fit,
                        colorFilter = p2Tint,
                        modifier = Modifier
                            .size(116.dp)
                            .align(Alignment.BottomEnd)
                            .offset(x = (-22).dp, y = (-16).dp)
                            .graphicsLayer(scaleX = -1f),
                    )
                    Text(
                        text = "VS",
                        color = GoldAccent,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(CircleShape)
                            .background(Color(0xD6120B24))
                            .border(2.dp, GoldAccent, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                } else {
                    Image(
                        bitmap = pose,
                        contentDescription = "Ninja P1",
                        contentScale = ContentScale.Fit,
                        colorFilter = p1Tint,
                        modifier = Modifier
                            .size(126.dp)
                            .align(Alignment.Center)
                            .offset(y = (-4).dp),
                    )
                }
            }
        } else {
            ModePreviewArt(mode = mode, modifier = Modifier.matchParentSize())
        }

        // Phủ tối dưới chân ảnh để tiêu đề sắc nét
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.60f to Color.Transparent,
                        1.0f to Color(0xE00A0C18),
                    ),
                ),
        )

        // Nhãn cảm biến & chế độ góc trên trái
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SmallBadge(text = mode.playerSupport.badgeText, bg = NeonCyan, fg = Color.Black)
            val trackLabel = when (mode.trackingRequirement) {
                TrackingRequirement.HAND_ONLY -> "Cử chỉ bàn tay"
                TrackingRequirement.FACE_ONLY -> "Mắt • Miệng • Đầu"
                TrackingRequirement.HAND_AND_FACE -> "Tay + Mặt"
            }
            SmallBadge(text = trackLabel, bg = Color(0xCC0D1022), fg = Color.White)
        }

        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(34.dp)
                .background(Color(0xB80A0C18), CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = Color.White, modifier = Modifier.size(18.dp))
        }

        Text(
            text = mode.title,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        color = GoldAccent,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.sp,
    )
}

@Composable
private fun LoadoutShowcaseRow(
    title: String,
    options: List<LoadoutOption>,
    selectedId: String,
    isCharacterSlot: Boolean,
    onSelect: (String) -> Unit,
) {
    val sprites = rememberNinjaUiSprites()
    Column {
        SectionHeading(title)
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(options, key = { it.id }) { opt ->
                val isSelected = opt.id == selectedId
                val primary = Color(opt.primaryColorHex)
                val shape = RoundedCornerShape(16.dp)
                Box(
                    modifier = Modifier
                        .width(108.dp)
                        .clip(shape)
                        .background(
                            if (isSelected) {
                                Brush.verticalGradient(listOf(primary.copy(alpha = 0.32f), Color(0xEE181C33)))
                            } else {
                                Brush.verticalGradient(listOf(SurfaceElevated, Color(0xEE15182B)))
                            },
                        )
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) primary else BorderSubtle,
                            shape = shape,
                        )
                        .clickable { onSelect(opt.id) }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier
                                .size(16.dp)
                                .align(Alignment.TopEnd),
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // Hình xem trước nhân vật Ninja hoặc quả cầu nguyên tố phát sáng
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(listOf(primary.copy(alpha = 0.55f), Color.Transparent)),
                                ),
                        ) {
                            if (isCharacterSlot && sprites.idlePose != null) {
                                val tint = if (opt.id == "ninja_wind") null else ColorFilter.tint(primary.copy(alpha = 0.45f), BlendMode.SrcAtop)
                                Image(
                                    bitmap = sprites.idlePose,
                                    contentDescription = opt.name,
                                    contentScale = ContentScale.Fit,
                                    colorFilter = tint,
                                    modifier = Modifier.size(44.dp),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Brush.radialGradient(listOf(Color.White, primary)))
                                        .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = opt.name,
                            color = if (isSelected) Color.White else TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = opt.shortBadge,
                            color = primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerModeArcadeTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) {
                    Brush.horizontalGradient(listOf(accent.copy(alpha = 0.30f), Color(0xEE181C33)))
                } else {
                    Brush.horizontalGradient(listOf(SurfaceElevated, SurfaceElevated))
                },
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else BorderSubtle,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (selected) accent else Color.White.copy(alpha = 0.08f)),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.Black else TextSecondary,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = title,
                color = if (selected) Color.White else TextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                color = if (selected) accent else TextSecondary,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SmallBadge(text: String, bg: Color, fg: Color) {
    Text(
        text = text,
        color = fg,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
