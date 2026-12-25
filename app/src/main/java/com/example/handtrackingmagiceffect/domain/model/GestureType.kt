package com.example.handtrackingmagiceffect.domain.model

/**
 * Các cử chỉ bàn tay hình học được nhận diện từ 21 điểm mốc MediaPipe.
 */
enum class GestureType(val labelVi: String) {
    NONE("Chưa nhận diện"),
    OPEN_PALM("Xòe bàn tay"),
    CLOSED_FIST("Nắm đấm"),
    INDEX_POINT("Chỉ ngón trỏ"),
    PEACE_VICTORY("Chữ V (2 ngón)"),
    ROCK_HORNS("Ký hiệu Sừng"),
    PINCH("Chụm ngón cái-trỏ"),
    TWO_HAND_CLASP("Chắp 2 tay"),
}

/**
 * Một bước trong chuỗi kết ấn / cử chỉ (ví dụ: 1. Ushi (Ox) -> 2. U (Hare) -> 3. Saru (Monkey)).
 *
 * @property order Thứ tự hiển thị (bắt đầu từ 1).
 * @property label Tên ấn hoặc hướng dẫn ngắn hiển thị trên HUD.
 * @property requiredGesture Cử chỉ chính để hoàn thành bước này.
 * @property fallbackGesture Cử chỉ thay thế khi người chơi chỉ đưa 1 tay trước camera.
 */
data class GestureStep(
    val order: Int,
    val label: String,
    val requiredGesture: GestureType,
    val fallbackGesture: GestureType? = null,
)
