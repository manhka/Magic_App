package com.example.handtrackingmagiceffect.domain.game

/**
 * Sự kiện gameplay tức thời để kích hoạt hiệu ứng âm thanh, rung nhẹ và nổ hạt VFX.
 */
enum class GameSoundEvent {
    HIT,
    KO,
    CHARGE_READY,
    BLAST,
    SAVE,
    GOAL,
    EAT,
    BOMB,
}

/**
 * Tóm tắt bảng điểm HUD dùng chung cho mọi Mini-Game để hiển thị gọn trên màn hình Camera AR.
 */
data class MiniGameHudSummary(
    val leftLabel: String = "",
    val leftValue: String = "",
    val rightLabel: String = "",
    val rightValue: String = "",
    val centerBanner: String? = null,
    val isGameOver: Boolean = false,
    val winnerBanner: String? = null,
)
