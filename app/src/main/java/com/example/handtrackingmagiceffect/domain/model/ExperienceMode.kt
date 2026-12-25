package com.example.handtrackingmagiceffect.domain.model

/**
 * Loại hành vi lõi quyết định chế độ chạy Mini-Game Engine hay VFX Renderer nào.
 */
enum class ModeBehavior {
    // --- Game hoàn chỉnh #1: Ninja Phi Bóng Bay ---
    GAME_NINJA_BALLOON,

    // --- Kho AR Mini-Games tương tác (1P & 2P) ---
    GAME_FINGER_FIGHTER,
    GAME_CHARGE_BLAST,
    GAME_GOALKEEPER,
    GAME_SOCCER_KICK,
    GAME_MOUTH_CATCH,

    // --- Hiệu ứng Anime kết ấn ---
    VFX_RASENSHURIKEN_CHIDORI,
    VFX_AMATERASU_SHARINGAN,
    VFX_GOJO_HOLLOW_PURPLE,
    VFX_RASENGAN_SHURIKEN,

    // --- Hiệu ứng Mắt, Miệng & Đầu ---
    VFX_LASER_EYES,
    VFX_DRAGON_BREATH,

    // --- Nhân vật Ngón tay ---
    VFX_FINGER_HEROES,
    VFX_ELEMENTAL_FINGER_ORBS,

    // --- Ma thuật & Filter ---
    VFX_FIREBALL,
    VFX_LIGHTNING_SURGE,
    VFX_MYSTIC_PORTAL,
}

/**
 * Mô tả đầy đủ một chế độ chơi hoặc hiệu ứng AR trong ứng dụng.
 */
data class ExperienceMode(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val howToPlay: String,
    val category: EffectCategory,
    val behavior: ModeBehavior,
    val trackingRequirement: TrackingRequirement,
    val playerSupport: PlayerSupport,
    val isHot: Boolean,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val sequence: List<GestureStep> = emptyList(),
    val primaryLoadoutOptions: List<LoadoutOption> = emptyList(),
    val secondaryLoadoutOptions: List<LoadoutOption> = emptyList(),
) {
    /** Kiểm tra chế độ này có phải là Mini-Game có tính điểm/HP hay không. */
    val isMiniGame: Boolean
        get() = behavior in setOf(
            ModeBehavior.GAME_NINJA_BALLOON,
            ModeBehavior.GAME_FINGER_FIGHTER,
            ModeBehavior.GAME_CHARGE_BLAST,
            ModeBehavior.GAME_GOALKEEPER,
            ModeBehavior.GAME_SOCCER_KICK,
            ModeBehavior.GAME_MOUTH_CATCH,
        )

    /** Trả về bộ chọn mặc định (phần tử đầu tiên của mỗi slot). */
    fun defaultLoadout(): SelectedLoadout = SelectedLoadout(
        primaryId = primaryLoadoutOptions.firstOrNull()?.id.orEmpty(),
        secondaryId = secondaryLoadoutOptions.firstOrNull()?.id,
    )
}
