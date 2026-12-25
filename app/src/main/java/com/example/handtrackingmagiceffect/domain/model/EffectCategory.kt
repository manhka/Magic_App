package com.example.handtrackingmagiceffect.domain.model

/**
 * Các nhóm danh mục hiển thị ở thanh bộ lọc trên màn hình Trang chủ.
 */
enum class EffectCategory(val labelVi: String) {
    ALL("Tất cả"),
    GAME("Game AR"),
    ANIME("Anime"),
    FACE("Mắt & Mặt"),
    FINGER("Ngón tay"),
    MAGIC("Ma thuật"),
}

/**
 * Xác định chế độ cần chạy model MediaPipe nào để tối ưu FPS và pin.
 * - [HAND_ONLY]: Chỉ chạy HandLandmarker (tối đa 4 tay cho chơi 2 người).
 * - [FACE_ONLY]: Chỉ chạy FaceLandmarker (tối đa 2 mặt, kèm blendshapes mắt/miệng).
 * - [HAND_AND_FACE]: Chạy song song cả hai (ví dụ: Đá bóng + Đánh đầu, Amaterasu Tay + Mắt).
 */
enum class TrackingRequirement {
    HAND_ONLY,
    FACE_ONLY,
    HAND_AND_FACE,
}

/**
 * Số người chơi hỗ trợ trong cùng một khung hình camera.
 */
enum class PlayerSupport(val badgeText: String) {
    SINGLE("1P"),
    VERSUS_OR_COOP("1P / 2P"),
}
