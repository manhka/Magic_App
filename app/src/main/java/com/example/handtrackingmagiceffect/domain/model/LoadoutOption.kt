package com.example.handtrackingmagiceffect.domain.model

/**
 * Vị trí trang bị/chọn lựa trước khi chơi (Nhân vật, Vật phẩm, Nguyên tố).
 */
enum class LoadoutSlot(val labelVi: String) {
    CHARACTER_P1("Nhân vật P1"),
    CHARACTER_P2("Nhân vật P2"),
    ITEM("Vật phẩm / Bóng"),
    SKIN("Găng / Skin"),
    ELEMENT("Nguyên tố / Mắt"),
}

/**
 * Một lựa chọn nhân vật, vật phẩm, hoặc nguyên tố mà người dùng có thể đổi ngay
 * trong Popup chi tiết hoặc trên thanh Dock ở màn hình Camera.
 */
data class LoadoutOption(
    val id: String,
    val name: String,
    val slot: LoadoutSlot,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val shortBadge: String,
    val perkSummary: String,
)

/**
 * Bộ nhân vật / vật phẩm đang được người chơi chọn cho chế độ hiện tại.
 * - [primaryId]: Nhân vật P1, loại bóng, bộ nhân vật ngón tay, hoặc nguyên tố chính.
 * - [secondaryId]: Nhân vật P2 (khi đấu 2 người) hoặc găng tay thủ môn.
 */
data class SelectedLoadout(
    val primaryId: String,
    val secondaryId: String? = null,
)
