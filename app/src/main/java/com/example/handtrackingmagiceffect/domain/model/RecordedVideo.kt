package com.example.handtrackingmagiceffect.domain.model

/**
 * Thông tin một video AR đã quay và lưu cục bộ trong Bộ sưu tập.
 */
data class RecordedVideo(
    val id: String,
    val filePath: String,
    val displayName: String,
    val effectId: String,
    val durationMs: Long,
    val createdAtMs: Long,
)

/**
 * Chất lượng video xuất ra khi quay AR.
 */
enum class VideoQuality(val labelVi: String) {
    HD_720P("HD 720p (Mượt nhất)"),
    FHD_1080P("Full HD 1080p (Sắc nét)"),
}

/**
 * Cấu hình người dùng được lưu bền vững trong SettingsRepository.
 */
data class AppSettings(
    val videoQuality: VideoQuality = VideoQuality.HD_720P,
    val defaultFrontCamera: Boolean = true,
    val showHandSkeleton: Boolean = false,
    val soundEnabled: Boolean = true,
)
