package com.example.handtrackingmagiceffect.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.handtrackingmagiceffect.domain.model.VideoQuality
import com.example.handtrackingmagiceffect.ui.theme.BorderSubtle
import com.example.handtrackingmagiceffect.ui.theme.NeonCyan
import com.example.handtrackingmagiceffect.ui.theme.NeonViolet
import com.example.handtrackingmagiceffect.ui.theme.ObsidianBg
import com.example.handtrackingmagiceffect.ui.theme.SurfaceCard
import com.example.handtrackingmagiceffect.ui.theme.SurfaceElevated
import com.example.handtrackingmagiceffect.ui.theme.TextPrimary
import com.example.handtrackingmagiceffect.ui.theme.TextSecondary

/**
 * Màn hình **Cài đặt**: chất lượng quay video, camera mặc định, khung xương debug, âm thanh & bảo mật.
 */
@Composable
fun SettingsRouteScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(42.dp)
                    .background(SurfaceCard, CircleShape),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = TextPrimary)
            }
            Spacer(Modifier.size(12.dp))
            Text("Cài đặt", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(10.dp))

        // Chất lượng video
        SectionCard(title = "Chất lượng quay video") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                VideoQuality.entries.forEach { q ->
                    val selected = settings.videoQuality == q
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) NeonViolet.copy(alpha = 0.25f) else SurfaceElevated)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) NeonViolet else BorderSubtle,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { viewModel.setVideoQuality(q) }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                    ) {
                        Text(
                            text = if (q == VideoQuality.HD_720P) "HD 720p" else "FHD 1080p",
                            color = if (selected) NeonCyan else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                        Text(
                            text = if (q == VideoQuality.HD_720P) "60 FPS mượt nhất" else "Sắc nét cao",
                            color = TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Các công tắc tùy chọn AR
        SectionCard(title = "Trải nghiệm AR") {
            SettingToggleRow(
                title = "Mở bằng Camera trước",
                subtitle = "Phù hợp tự quay hiệu ứng & chơi game 1P/2P trước màn hình",
                checked = settings.defaultFrontCamera,
                onCheckedChange = viewModel::setDefaultFrontCamera,
            )
            Spacer(Modifier.height(10.dp))
            SettingToggleRow(
                title = "Âm thanh phản hồi",
                subtitle = "Phát tín hiệu âm thanh khi kết ấn, tung chưởng, ghi bàn hoặc KO",
                checked = settings.soundEnabled,
                onCheckedChange = viewModel::setSoundEnabled,
            )
            Spacer(Modifier.height(10.dp))
            SettingToggleRow(
                title = "Hiển thị khung xương bàn tay & mặt",
                subtitle = "Bật lớp 21 điểm tay + điểm mắt/miệng để kiểm tra độ chính xác tracking",
                checked = settings.showHandSkeleton,
                onCheckedChange = viewModel::setShowHandSkeleton,
            )
        }

        Spacer(Modifier.height(12.dp))

        SectionCard(title = "Quyền riêng tư & Thông tin") {
            Text(
                text = "100% nhận diện bàn tay, mắt, đầu và miệng được xử lý trực tiếp trên thiết bị bằng MediaPipe. Không tải hình ảnh hay dữ liệu sinh trắc học lên máy chủ.",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Phiên bản: Hand Magic AR 1.0.0",
                color = NeonCyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceCard)
            .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
            .padding(16.dp),
    ) {
        Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = NeonViolet,
            ),
        )
    }
}
