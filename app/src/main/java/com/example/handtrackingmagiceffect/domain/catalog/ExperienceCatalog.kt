package com.example.handtrackingmagiceffect.domain.catalog

import com.example.handtrackingmagiceffect.domain.model.EffectCategory
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.domain.model.GestureStep
import com.example.handtrackingmagiceffect.domain.model.GestureType
import com.example.handtrackingmagiceffect.domain.model.LoadoutOption
import com.example.handtrackingmagiceffect.domain.model.LoadoutSlot
import com.example.handtrackingmagiceffect.domain.model.ModeBehavior
import com.example.handtrackingmagiceffect.domain.model.PlayerSupport
import com.example.handtrackingmagiceffect.domain.model.TrackingRequirement

/**
 * Danh mục trung tâm chứa toàn bộ 16 chế độ AR (Mini-Game 1P/2P, Hiệu ứng Anime,
 * Mắt/Miệng/Đầu, Nhân vật ngón tay, Ma thuật) cùng kho Nhân vật & Vật phẩm đi kèm.
 */
object ExperienceCatalog {

    // =========================================================================
    // KHO NHÂN VẬT & VẬT PHẨM (CHARACTERS & ITEMS)
    // =========================================================================

    private val fighterCharactersP1 = listOf(
        LoadoutOption("ninja_wind", "Ninja Gió", LoadoutSlot.CHARACTER_P1, 0xFF00E5FF, 0xFF1E88E5, "GIÓ", "Đòn đánh nhanh, sóng xung kích xanh"),
        LoadoutOption("flame_dragon", "Hỏa Long", LoadoutSlot.CHARACTER_P1, 0xFFFF6D2D, 0xFFFFD54F, "LỬA", "Đấm bùng cháy, sát thương rực lửa"),
        LoadoutOption("volt_striker", "Chiến Binh Sét", LoadoutSlot.CHARACTER_P1, 0xFFFFEA00, 0xFF00B0FF, "SÉT", "Tia chớp giật liên hoàn khi áp sát"),
        LoadoutOption("void_sorcerer", "Pháp Sư Hư Không", LoadoutSlot.CHARACTER_P1, 0xFFB388FF, 0xFFFF2E63, "HƯ KHÔNG", "Quả cầu năng lượng tím bùng nổ"),
    )

    private val fighterCharactersP2 = listOf(
        LoadoutOption("flame_dragon", "Hỏa Long", LoadoutSlot.CHARACTER_P2, 0xFFFF6D2D, 0xFFFFD54F, "LỬA", "Đấm bùng cháy, sát thương rực lửa"),
        LoadoutOption("void_sorcerer", "Pháp Sư Hư Không", LoadoutSlot.CHARACTER_P2, 0xFFB388FF, 0xFFFF2E63, "HƯ KHÔNG", "Quả cầu năng lượng tím bùng nổ"),
        LoadoutOption("ninja_wind", "Ninja Gió", LoadoutSlot.CHARACTER_P2, 0xFF00E5FF, 0xFF1E88E5, "GIÓ", "Đòn đánh nhanh, sóng xung kích xanh"),
        LoadoutOption("volt_striker", "Chiến Binh Sét", LoadoutSlot.CHARACTER_P2, 0xFFFFEA00, 0xFF00B0FF, "SÉT", "Tia chớp giật liên hoàn khi áp sát"),
    )

    private val blastElements = listOf(
        LoadoutOption("kame_blue", "Kamehameha", LoadoutSlot.ELEMENT, 0xFF00E5FF, 0xFF2979FF, "XANH", "Tia chưởng năng lượng xanh kinh điển"),
        LoadoutOption("rasen_cyan", "Rasengan", LoadoutSlot.ELEMENT, 0xFF18FFFF, 0xFF80D8FF, "XOÁY", "Cầu xoáy chakra tốc độ cao"),
        LoadoutOption("fire_nova", "Cầu Lửa", LoadoutSlot.ELEMENT, 0xFFFF6D2D, 0xFFFFD600, "LỬA", "Cầu lửa bùng nổ tia lửa lớn"),
        LoadoutOption("hollow_purple", "Hư Không Tím", LoadoutSlot.ELEMENT, 0xFFD500F9, 0xFF651FFF, "TÍM", "Năng lượng hủy diệt tím-trắng"),
        LoadoutOption("golden_thunder", "Sét Hoàng Kim", LoadoutSlot.ELEMENT, 0xFFFFEA00, 0xFFFF9100, "VÀNG", "Chùm sét hoàng kim chói lòa"),
    )

    private val soccerBallItems = listOf(
        LoadoutOption("ball_classic", "Bóng Cổ Điển", LoadoutSlot.ITEM, 0xFFFFFFFF, 0xFF263238, "CLASSIC", "Bóng đá tiêu chuẩn độ nảy cân bằng"),
        LoadoutOption("ball_fire", "Bóng Lửa", LoadoutSlot.ITEM, 0xFFFF5722, 0xFFFFD54F, "LỬA", "Để lại vệt lửa rực cháy khi sút"),
        LoadoutOption("ball_plasma", "Bóng Điện", LoadoutSlot.ITEM, 0xFF00E5FF, 0xFF7C4DFF, "PLASMA", "Tốc độ cao, phóng tia điện khi va chạm"),
        LoadoutOption("ball_gold", "Bóng Vàng", LoadoutSlot.ITEM, 0xFFFFD740, 0xFFFF8F00, "VÀNG", "Bóng ngôi sao lấp lánh cộng điểm thưởng"),
    )

    private val goalkeeperGloves = listOf(
        LoadoutOption("glove_neon", "Găng Neon", LoadoutSlot.SKIN, 0xFF00E676, 0xFF00E5FF, "NEON", "Vòng chắn năng lượng sáng rõ"),
        LoadoutOption("glove_dragon", "Găng Rồng", LoadoutSlot.SKIN, 0xFFFF5252, 0xFFFFAB40, "RỒNG", "Găng rực lửa phát sóng xung kích khi bắt"),
        LoadoutOption("glove_frost", "Găng Băng", LoadoutSlot.SKIN, 0xFF80D8FF, 0xFFE1F5FE, "BĂNG", "Đóng băng bóng với tinh thể tuyết"),
    )

    private val foodThemes = listOf(
        LoadoutOption("food_sushi", "Sushi & Ramen", LoadoutSlot.ITEM, 0xFFFF7043, 0xFFFFD54F, "SUSHI", "Hứng sushi & bánh bao, né bom đen"),
        LoadoutOption("food_fruit", "Trái Cây", LoadoutSlot.ITEM, 0xFF69F0AE, 0xFFFF4081, "FRUIT", "Dâu tây, dưa hấu, cam tươi mọng"),
        LoadoutOption("food_candy", "Kẹo Ngọt", LoadoutSlot.ITEM, 0xFFFF80AB, 0xFF80D8FF, "CANDY", "Kẹo mút, donut, sao vàng lấp lánh"),
    )

    private val eyeSkins = listOf(
        LoadoutOption("eye_sharingan", "Sharingan", LoadoutSlot.ELEMENT, 0xFFFF1744, 0xFF1A0005, "ĐỎ", "3 phẩy xoay đỏ rực + tia lửa đen"),
        LoadoutOption("eye_laser_red", "Laser Đỏ", LoadoutSlot.ELEMENT, 0xFFFF2E63, 0xFFFF9100, "LASER", "Tia laser công suất cao từ 2 mắt"),
        LoadoutOption("eye_six_eyes", "Six Eyes", LoadoutSlot.ELEMENT, 0xFF00E5FF, 0xFFE0F7FA, "XANH", "Đồng tử xanh ngọc phát sáng ma thuật"),
        LoadoutOption("eye_dragon_gold", "Mắt Rồng", LoadoutSlot.ELEMENT, 0xFFFFD600, 0xFFFF6D00, "RỒNG", "Đôi mắt rồng hoàng kim rực lửa"),
    )

    private val breathElements = listOf(
        LoadoutOption("breath_fire", "Lửa Rồng", LoadoutSlot.ELEMENT, 0xFFFF5722, 0xFFFFEA00, "LỬA", "Phun luồng lửa rực cháy khi há miệng"),
        LoadoutOption("breath_ice", "Băng Giá", LoadoutSlot.ELEMENT, 0xFF00E5FF, 0xFFE1F5FE, "BĂNG", "Thổi luồng băng tuyết lấp lánh"),
        LoadoutOption("breath_plasma", "Tia Plasma", LoadoutSlot.ELEMENT, 0xFFD500F9, 0xFF00E5FF, "PLASMA", "Tia năng lượng tím-xanh siêu tốc"),
    )

    private val fingerHeroPacks = listOf(
        LoadoutOption("pack_anime", "Đội Ninja & Anh Hùng", LoadoutSlot.ITEM, 0xFF9B5CFF, 0xFF00E5FF, "ANIME", "5 chiến binh mini bám trên 5 đầu ngón tay"),
        LoadoutOption("pack_pets", "Thú Cưng Phép Thuật", LoadoutSlot.ITEM, 0xFFFFAB40, 0xFFFF4081, "PETS", "Mèo sét, rồng lửa, cáo gió, thỏ băng, cú sao"),
        LoadoutOption("pack_cyber", "Biệt Đội Cyber", LoadoutSlot.ITEM, 0xFF00E676, 0xFF00B0FF, "CYBER", "5 robot mini phát sáng neon"),
    )

    // =========================================================================
    // DANH SÁCH 16 CHẾ ĐỘ CHƠI & HIỆU ỨNG
    // =========================================================================

    val allModes: List<ExperienceMode> = listOf(
        // -------------------- 0. NINJA PHI BÓNG BAY (1P / 2P) ----------------
        ExperienceMode(
            id = "game_ninja_balloon",
            title = "Ninja Phi Bóng Hội Chợ",
            subtitle = "Chọn 1P/2P • Bóng Quà Random & Cướp Tiêu ngay trên bảng!",
            description = "Bảng bóng bay hội chợ 5+ màn thử thách (Khiên gỗ, Vòng xoay 360°, Bóng giáp, Gió ngang)! Chọn chế độ 1P hoặc 2P, gẩy tay phóng Kunai nổ bóng thưởng (+2 tiêu) và bóng quà bí ẩn (?) để cộng, trừ hoặc cướp tiêu đối thủ!",
            howToPlay = "Chọn 1 Người hoặc 2 Người trước khi bấm Play Now. Gẩy nhanh ngón trỏ hướng lên để phóng Kunai! Bắn bóng Quà (?) để mở hiệu ứng random cực kịch tính!",
            category = EffectCategory.GAME,
            behavior = ModeBehavior.GAME_NINJA_BALLOON,
            trackingRequirement = TrackingRequirement.HAND_ONLY,
            playerSupport = PlayerSupport.VERSUS_OR_COOP,
            isHot = true,
            primaryColorHex = 0xFFFF2E63,
            secondaryColorHex = 0xFFFFD740,
            primaryLoadoutOptions = fighterCharactersP1,
            secondaryLoadoutOptions = fighterCharactersP2,
        ),

        // -------------------- 1. AR MINI-GAMES (1P & 2P) ---------------------
        ExperienceMode(
            id = "game_finger_fighter",
            title = "Đấu Sĩ Ngón Tay",
            subtitle = "1P tự đấu 2 tay hoặc 2P ngồi cạnh nhau",
            description = "Biến 2 bàn tay (hoặc 2 người chơi) thành 2 đấu sĩ AR thực thụ với thanh máu HP, đấm tung chiêu và hạ đo ván KO!",
            howToPlay = "Đưa 2 bàn tay vào khung hình (trái = P1, phải = P2). Di chuyển tay áp sát để tung đòn, nắm đấm để tung tuyệt chiêu mạnh hơn!",
            category = EffectCategory.GAME,
            behavior = ModeBehavior.GAME_FINGER_FIGHTER,
            trackingRequirement = TrackingRequirement.HAND_ONLY,
            playerSupport = PlayerSupport.VERSUS_OR_COOP,
            isHot = true,
            primaryColorHex = 0xFFFF2E63,
            secondaryColorHex = 0xFF00E5FF,
            primaryLoadoutOptions = fighterCharactersP1,
            secondaryLoadoutOptions = fighterCharactersP2,
        ),
        ExperienceMode(
            id = "game_charge_blast",
            title = "Vo Tròn Xì Chưởng",
            subtitle = "Tụ cầu năng lượng → Bung tay bắn chưởng / Đọ chưởng 2P",
            description = "Chụm và vo tròn 2 tay để tụ quả cầu năng lượng khổng lồ, sau đó bung mạnh tay ra để xì chưởng! Khi có 2 người sẽ tự động kích hoạt chế độ Đọ Chưởng!",
            howToPlay = "Bước 1: Đưa 2 lòng bàn tay lại gần nhau để vo tròn tích lực (0% -> 100%). Bước 2: Mở rộng hoặc tách tay thật nhanh để xì chưởng!",
            category = EffectCategory.GAME,
            behavior = ModeBehavior.GAME_CHARGE_BLAST,
            trackingRequirement = TrackingRequirement.HAND_ONLY,
            playerSupport = PlayerSupport.VERSUS_OR_COOP,
            isHot = true,
            primaryColorHex = 0xFF00E5FF,
            secondaryColorHex = 0xFF7C4DFF,
            primaryLoadoutOptions = blastElements,
        ),
        ExperienceMode(
            id = "game_goalkeeper",
            title = "Bắt Gôn AR",
            subtitle = "Chấm vào góc để Thủ môn bay • 1P vs Bot / 2P Vuốt Sút!",
            description = "Chọn 1P (Thủ môn vs Bot vuốt sút) hoặc 2P (Người 2 vuốt sút, Người 1 chấm góc cho Thủ môn bay người bắt bóng)! Chấm vào góc nào trên khung thành là Thủ môn bay thẳng ra cản phá!",
            howToPlay = "Chấm (hoặc chỉ tay) vào góc khung thành muốn Thủ môn bay người bắt bóng! Ở chế độ 2P, người thứ 2 vuốt lên từ chấm phạt đền phía dưới để sút!",
            category = EffectCategory.GAME,
            behavior = ModeBehavior.GAME_GOALKEEPER,
            trackingRequirement = TrackingRequirement.HAND_ONLY,
            playerSupport = PlayerSupport.VERSUS_OR_COOP,
            isHot = true,
            primaryColorHex = 0xFF00E676,
            secondaryColorHex = 0xFF00B0FF,
            primaryLoadoutOptions = soccerBallItems,
            secondaryLoadoutOptions = goalkeeperGloves,
        ),
        ExperienceMode(
            id = "game_soccer_kick",
            title = "Đá Bóng & Sút Phạt 11m",
            subtitle = "1P/2P Luân lưu • Gẩy tay sút góc chữ A & Đánh đầu!",
            description = "Sút phạt đẳng cấp trên sân vận động đêm: chọn 1P leo màn (vượt Thủ môn AI & Hàng rào) hoặc 2P Đá Luân Lưu luân phiên! Bắn trúng Bia Góc Chữ A nhận ngay +30đ & +1 bóng!",
            howToPlay = "Gẩy nhanh bàn tay hướng lên góc trái/phải để sút xoáy góc chữ A, hoặc dùng trán đánh đầu siêu lực vào khung thành!",
            category = EffectCategory.GAME,
            behavior = ModeBehavior.GAME_SOCCER_KICK,
            trackingRequirement = TrackingRequirement.HAND_AND_FACE,
            playerSupport = PlayerSupport.VERSUS_OR_COOP,
            isHot = true,
            primaryColorHex = 0xFFFFAB00,
            secondaryColorHex = 0xFF00E676,
            primaryLoadoutOptions = soccerBallItems,
        ),
        ExperienceMode(
            id = "game_mouth_catch",
            title = "Há Miệng Ăn Đồ Rơi",
            subtitle = "1P hoặc 2P thi há miệng ăn đồ ngon, né bom",
            description = "Đồ ăn ngon và bom sẽ rơi từ trên trời xuống! Há miệng đúng lúc để ăn ghi điểm, ngậm miệng lại để né bom nổ!",
            howToPlay = "Di chuyển đầu/miệng hứng các món ăn đang rơi và há miệng to để ăn. Cẩn thận: đừng há miệng khi chạm Bom!",
            category = EffectCategory.GAME,
            behavior = ModeBehavior.GAME_MOUTH_CATCH,
            trackingRequirement = TrackingRequirement.FACE_ONLY,
            playerSupport = PlayerSupport.VERSUS_OR_COOP,
            isHot = true,
            primaryColorHex = 0xFFFF7043,
            secondaryColorHex = 0xFFFFD54F,
            primaryLoadoutOptions = foodThemes,
        ),

        // -------------------- 2. ANIME JUTSU COMBOS --------------------------
        ExperienceMode(
            id = "rasenshuriken_chidori",
            title = "Rasenshuriken & Chidori",
            subtitle = "Kết ấn 3 bước triệu hồi song tuyệt kỹ",
            description = "Kết hợp sức mạnh sấm sét Chidori và phong độn Rasenshuriken trong cùng một đòn tấn công tối thượng.",
            howToPlay = "Thực hiện lần lượt 3 ấn tay (giữ mỗi ấn khoảng 0.4 giây) để kích hoạt tuyệt kỹ song thủ.",
            category = EffectCategory.ANIME,
            behavior = ModeBehavior.VFX_RASENSHURIKEN_CHIDORI,
            trackingRequirement = TrackingRequirement.HAND_ONLY,
            playerSupport = PlayerSupport.SINGLE,
            isHot = true,
            primaryColorHex = 0xFF00E5FF,
            secondaryColorHex = 0xFF2962FF,
            sequence = listOf(
                GestureStep(1, "Ushi (Ox)", GestureType.ROCK_HORNS),
                GestureStep(2, "U (Hare)", GestureType.PEACE_VICTORY),
                GestureStep(3, "Saru (Monkey)", GestureType.TWO_HAND_CLASP, fallbackGesture = GestureType.OPEN_PALM),
            ),
            primaryLoadoutOptions = blastElements.take(3),
        ),
        ExperienceMode(
            id = "amaterasu_sharingan",
            title = "Amaterasu & Sharingan",
            subtitle = "Kết hợp Tay + Mắt gọi ngọn lửa đen",
            description = "Kích hoạt đồng tử Sharingan xoay trên cả 2 mắt và kết ấn tay triệu hồi ngọn lửa đen Amaterasu bất diệt.",
            howToPlay = "Hướng mặt về camera để hiện Sharingan, sau đó chụm tay (Ram) rồi xòe bàn tay để bùng lửa đen!",
            category = EffectCategory.ANIME,
            behavior = ModeBehavior.VFX_AMATERASU_SHARINGAN,
            trackingRequirement = TrackingRequirement.HAND_AND_FACE,
            playerSupport = PlayerSupport.SINGLE,
            isHot = false,
            primaryColorHex = 0xFFFF1744,
            secondaryColorHex = 0xFF311B92,
            sequence = listOf(
                GestureStep(1, "Ram (Tụ ấn)", GestureType.PINCH),
                GestureStep(2, "Khai hỏa", GestureType.OPEN_PALM),
            ),
            primaryLoadoutOptions = eyeSkins,
        ),
        ExperienceMode(
            id = "gojo_satoru",
            title = "Gojo Satoru",
            subtitle = "Xanh → Đỏ → Hư Thức Tử (Hollow Purple)",
            description = "Hợp nhất Thương (Blue) và Hách (Red) thành quả cầu Hư Thức Tử hủy diệt kèm đôi mắt Lục Nhãn phát sáng.",
            howToPlay = "Bước 1: Chỉ ngón trỏ (Blue). Bước 2: Xòe tay (Red). Bước 3: Chụm ngón (Hollow Purple)!",
            category = EffectCategory.ANIME,
            behavior = ModeBehavior.VFX_GOJO_HOLLOW_PURPLE,
            trackingRequirement = TrackingRequirement.HAND_AND_FACE,
            playerSupport = PlayerSupport.SINGLE,
            isHot = true,
            primaryColorHex = 0xFFD500F9,
            secondaryColorHex = 0xFF00E5FF,
            sequence = listOf(
                GestureStep(1, "Blue (Chỉ tay)", GestureType.INDEX_POINT),
                GestureStep(2, "Red (Xòe tay)", GestureType.OPEN_PALM),
                GestureStep(3, "Hollow Purple", GestureType.PINCH),
            ),
        ),
        ExperienceMode(
            id = "rasengan_shuriken",
            title = "Rasengan Shuriken",
            subtitle = "Nắm tụ Chakra → Xòe tung phi tiêu gió",
            description = "Nén luồng chakra xoáy cực đại trong lòng bàn tay rồi bung thành 4 cánh phi tiêu gió xoay siêu tốc.",
            howToPlay = "Nắm chặt tay để tụ năng lượng, sau đó xòe bàn tay hướng về camera để bung Rasengan Shuriken.",
            category = EffectCategory.ANIME,
            behavior = ModeBehavior.VFX_RASENGAN_SHURIKEN,
            trackingRequirement = TrackingRequirement.HAND_ONLY,
            playerSupport = PlayerSupport.SINGLE,
            isHot = true,
            primaryColorHex = 0xFF18FFFF,
            secondaryColorHex = 0xFF00B0FF,
            sequence = listOf(
                GestureStep(1, "Tụ Chakra (Nắm)", GestureType.CLOSED_FIST),
                GestureStep(2, "Tung chiêu (Xòe)", GestureType.OPEN_PALM),
            ),
        ),

        // -------------------- 3. MẮT, MIỆNG & ĐẦU (FACE AR) -----------------
        ExperienceMode(
            id = "vfx_laser_eyes",
            title = "Mắt Laser & Nhãn Thuật",
            subtitle = "Mở to mắt hoặc nháy mắt bắn tia Laser",
            description = "Gắn nhãn thuật chính xác lên 2 con ngươi. Mở to mắt hoặc nháy mắt để bắn chùm tia Laser cực mạnh!",
            howToPlay = "Nhìn vào camera để hiển thị nhãn thuật. Mở to mắt hoặc nháy 1 mắt để kích hoạt tia Laser siêu cấp!",
            category = EffectCategory.FACE,
            behavior = ModeBehavior.VFX_LASER_EYES,
            trackingRequirement = TrackingRequirement.FACE_ONLY,
            playerSupport = PlayerSupport.VERSUS_OR_COOP,
            isHot = true,
            primaryColorHex = 0xFFFF1744,
            secondaryColorHex = 0xFFFF9100,
            primaryLoadoutOptions = eyeSkins,
        ),
        ExperienceMode(
            id = "vfx_dragon_breath",
            title = "Hơi Thở Rồng",
            subtitle = "Há miệng phun lửa, băng hoặc tia Plasma",
            description = "Cảm biến độ mở miệng thời gian thực: càng há miệng to, luồng lửa rồng / băng giá phun ra càng mạnh và hoành tráng!",
            howToPlay = "Há miệng trước camera để phun nguyên tố đã chọn. Xoay nhẹ đầu để quét luồng năng lượng khắp khung hình!",
            category = EffectCategory.FACE,
            behavior = ModeBehavior.VFX_DRAGON_BREATH,
            trackingRequirement = TrackingRequirement.FACE_ONLY,
            playerSupport = PlayerSupport.VERSUS_OR_COOP,
            isHot = false,
            primaryColorHex = 0xFFFF5722,
            secondaryColorHex = 0xFFFFEA00,
            primaryLoadoutOptions = breathElements,
        ),

        // -------------------- 4. NHÂN VẬT NGÓN TAY ---------------------------
        ExperienceMode(
            id = "vfx_finger_heroes",
            title = "Nhân Vật Ngón Tay",
            subtitle = "Đặt 5 chiến binh mini lên 5 đầu ngón tay",
            description = "Mỗi đầu ngón tay trở thành một sân khấu mini cho 5 nhân vật đáng yêu nhún nhảy và phát sáng theo chuyển động của bạn.",
            howToPlay = "Giơ 5 ngón tay trước camera và vẫy nhẹ để các nhân vật mini nhảy múa theo từng ngón!",
            category = EffectCategory.FINGER,
            behavior = ModeBehavior.VFX_FINGER_HEROES,
            trackingRequirement = TrackingRequirement.HAND_ONLY,
            playerSupport = PlayerSupport.VERSUS_OR_COOP,
            isHot = false,
            primaryColorHex = 0xFF9B5CFF,
            secondaryColorHex = 0xFFFF4081,
            primaryLoadoutOptions = fingerHeroPacks,
        ),
        ExperienceMode(
            id = "vfx_elemental_orbs",
            title = "Ngũ Hành Ngón Tay",
            subtitle = "5 quả cầu nguyên tố quay quanh đầu ngón tay",
            description = "Triệu hồi 5 quả cầu Lửa, Băng, Sét, Gió và Hư Không lơ lửng ngay trên 5 đầu ngón tay.",
            howToPlay = "Xòe bàn tay để kích hoạt 5 quả cầu nguyên tố, chụm các ngón lại để các quả cầu hội tụ!",
            category = EffectCategory.FINGER,
            behavior = ModeBehavior.VFX_ELEMENTAL_FINGER_ORBS,
            trackingRequirement = TrackingRequirement.HAND_ONLY,
            playerSupport = PlayerSupport.SINGLE,
            isHot = false,
            primaryColorHex = 0xFF00E5FF,
            secondaryColorHex = 0xFFFFD54F,
        ),

        // -------------------- 5. MA THUẬT & FILTER ---------------------------
        ExperienceMode(
            id = "vfx_fireball",
            title = "Cầu Lửa Ma Thuật",
            subtitle = "Xòe tay gọi lửa, nắm tay kích nổ tàn lửa",
            description = "Ngọn lửa sống động với hàng trăm hạt tàn bay bổng ngay giữa lòng bàn tay bạn.",
            howToPlay = "Xòe bàn tay để nuôi ngọn lửa lớn dần; nắm chặt tay để tạo vụ nổ tia lửa rực rỡ!",
            category = EffectCategory.MAGIC,
            behavior = ModeBehavior.VFX_FIREBALL,
            trackingRequirement = TrackingRequirement.HAND_ONLY,
            playerSupport = PlayerSupport.SINGLE,
            isHot = false,
            primaryColorHex = 0xFFFF6D2D,
            secondaryColorHex = 0xFFFFD54F,
        ),
        ExperienceMode(
            id = "vfx_lightning_surge",
            title = "Triệu Hồi Sấm Sét",
            subtitle = "Tia sét phóng giữa các đầu ngón tay & 2 bàn tay",
            description = "Tạo dòng điện cao thế giật liên tục giữa ngón cái-trỏ hoặc kéo thành hồ quang sét khổng lồ giữa 2 bàn tay!",
            howToPlay = "Đưa 1 tay (chụm/xòe) hoặc 2 tay lại gần nhau để nhìn tia sét nhảy qua lại giữa hai lòng bàn tay!",
            category = EffectCategory.MAGIC,
            behavior = ModeBehavior.VFX_LIGHTNING_SURGE,
            trackingRequirement = TrackingRequirement.HAND_ONLY,
            playerSupport = PlayerSupport.SINGLE,
            isHot = false,
            primaryColorHex = 0xFF00E5FF,
            secondaryColorHex = 0xFFE040FB,
        ),
        ExperienceMode(
            id = "vfx_mystic_portal",
            title = "Cổng Ma Thuật & Vệt Sáng",
            subtitle = "Mở vòng tròn tia lửa vàng & vẽ ánh sáng Neon",
            description = "Xòe bàn tay mở cổng không gian vàng rực rỡ kiểu phù thủy tối thượng, hoặc giơ ngón trỏ để vẽ vệt ánh sáng Neon!",
            howToPlay = "Xòe bàn tay để mở cổng vàng xoay tia lửa; chỉ ngón trỏ và di chuyển để vẽ vệt sáng cầu vồng!",
            category = EffectCategory.MAGIC,
            behavior = ModeBehavior.VFX_MYSTIC_PORTAL,
            trackingRequirement = TrackingRequirement.HAND_ONLY,
            playerSupport = PlayerSupport.SINGLE,
            isHot = false,
            primaryColorHex = 0xFFFFAB00,
            secondaryColorHex = 0xFFFF3D00,
        ),
    )

    /** Lọc danh sách chế độ theo danh mục đang chọn trên Trang chủ. */
    fun byCategory(category: EffectCategory): List<ExperienceMode> =
        if (category == EffectCategory.ALL) allModes else allModes.filter { it.category == category }

    /** Tìm chế độ theo mã định danh duy nhất. */
    fun byId(id: String): ExperienceMode? = allModes.firstOrNull { it.id == id }

    /** Tìm thông tin LoadoutOption (nhân vật / vật phẩm / nguyên tố) theo id trong một chế độ. */
    fun findLoadoutOption(mode: ExperienceMode, optionId: String?): LoadoutOption? {
        if (optionId.isNullOrBlank()) return null
        return mode.primaryLoadoutOptions.firstOrNull { it.id == optionId }
            ?: mode.secondaryLoadoutOptions.firstOrNull { it.id == optionId }
    }
}
