package com.example.handtrackingmagiceffect.engine.sprite

/**
 * Các trạng thái hoạt ảnh chuẩn của một nhân vật đấu sĩ 2D (tương ứng từng file Sprite Sheet).
 */
enum class FighterAnimState(
    val fileName: String,
    val fps: Float,
    val loop: Boolean,
    val labelVi: String,
) {
    IDLE("idle.png", fps = 10f, loop = true, labelVi = "Đứng thở (Idle)"),
    RUN("run.png", fps = 16f, loop = true, labelVi = "Chạy (Run)"),
    ATTACK("attack.png", fps = 20f, loop = false, labelVi = "Chém kiếm (Attack)"),
    THROW("throw.png", fps = 20f, loop = false, labelVi = "Ném Kunai (Throw)"),
    JUMP("jump.png", fps = 14f, loop = false, labelVi = "Nhảy (Jump)"),
    JUMP_ATTACK("jump_attack.png", fps = 20f, loop = false, labelVi = "Nhảy chém (Jump Attack)"),
    SLIDE("slide.png", fps = 15f, loop = true, labelVi = "Lướt / Đỡ (Slide)"),
    DEAD("dead.png", fps = 14f, loop = false, labelVi = "Gục ngã (Dead)"),
}
