package com.example.handtrackingmagiceffect.domain.game

import com.example.handtrackingmagiceffect.domain.model.NormalizedPoint
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Loại vật phẩm rơi trong game **Há Miệng Ăn Đồ Rơi**.
 */
enum class FallingItemKind {
    FOOD,
    GOLDEN_BONUS,
    BOMB,
}

data class FallingItem(
    val id: Int,
    val x: Float,
    val y: Float,
    val speedY: Float,
    val kind: FallingItemKind,
    val variantIndex: Int,
)

/**
 * Trạng thái game **Há Miệng Ăn Đồ Rơi** (hỗ trợ cả 1P tính mạng & 2P thi ăn đối kháng).
 */
data class MouthCatchState(
    val items: List<FallingItem> = emptyList(),
    val isTwoPlayer: Boolean = false,
    val p1Score: Int = 0,
    val p2Score: Int = 0,
    val lives: Int = MAX_LIVES,
    val banner: String? = null,
    val isGameOver: Boolean = false,
    val events: List<GameSoundEvent> = emptyList(),
) {
    fun toHud(): MiniGameHudSummary = if (isTwoPlayer) {
        MiniGameHudSummary(
            leftLabel = "P1 ĐIỂM",
            leftValue = "$p1Score",
            rightLabel = "P2 ĐIỂM",
            rightValue = "$p2Score",
            centerBanner = banner ?: "2P THI ĂN! Há miệng hứng đồ ngon, ngậm miệng né Bom!",
        )
    } else {
        MiniGameHudSummary(
            leftLabel = "ĐIỂM",
            leftValue = "$p1Score",
            rightLabel = "MẠNG",
            rightValue = "♥".repeat(lives.coerceAtLeast(0)),
            centerBanner = if (isGameOver) "KẾT THÚC! Tổng điểm: $p1Score" else banner ?: "Há miệng ăn đồ rơi • Né Bom đen!",
            isGameOver = isGameOver,
            winnerBanner = if (isGameOver) "ĐIỂM CỦA BẠN: $p1Score" else null,
        )
    }

    companion object {
        const val MAX_LIVES = 3
    }
}

/**
 * Engine game **Há Miệng Ăn Đồ Rơi (1P & 2P)** dùng FaceLandmarker Blendshapes (`mouthOpen`).
 */
class MouthCatchGameEngine(
    private val random: Random = Random(1337),
) {
    private val items = mutableListOf<FallingItem>()
    private var nextItemId = 1
    private var p1Score = 0
    private var p2Score = 0
    private var lives = MouthCatchState.MAX_LIVES
    private var lastSpawnMs = 0L
    private var lastTimestampMs = 0L
    private var banner: String? = null
    private var bannerUntilMs = 0L

    fun update(snapshot: TrackingSnapshot): MouthCatchState {
        val now = snapshot.timestampMs
        val dt = if (lastTimestampMs == 0L) 0.016f else ((now - lastTimestampMs) / 1000f).coerceIn(0f, 0.08f)
        lastTimestampMs = now
        val events = mutableListOf<GameSoundEvent>()

        // Sắp xếp khuôn mặt từ trái sang phải để gán P1 và P2 cố định trên màn hình
        val faces = snapshot.faces.map { face ->
            val mx = if (snapshot.isFrontCamera) 1f - face.mouthCenter.x else face.mouthCenter.x
            Pair(NormalizedPoint(mx, face.mouthCenter.y), face.expression.isMouthOpen)
        }.sortedBy { it.first.x }

        val isTwoPlayer = faces.size >= 2
        val isGameOver = !isTwoPlayer && lives <= 0
        if (isGameOver) {
            return MouthCatchState(
                items = emptyList(),
                isTwoPlayer = false,
                p1Score = p1Score,
                lives = 0,
                banner = "KẾT THÚC!",
                isGameOver = true,
            )
        }

        // Thả đồ ăn / sao vàng / bom mới ngay khi bắt đầu và theo nhịp đều đặn
        val spawnIntervalMs = if (isTwoPlayer) 700L else 950L
        if (lastSpawnMs == 0L || now - lastSpawnMs >= spawnIntervalMs) {
            lastSpawnMs = now
            val roll = random.nextFloat()
            val kind = when {
                roll < 0.22f -> FallingItemKind.BOMB
                roll < 0.36f -> FallingItemKind.GOLDEN_BONUS
                else -> FallingItemKind.FOOD
            }
            items += FallingItem(
                id = nextItemId++,
                x = 0.14f + random.nextFloat() * 0.72f,
                y = 0.05f,
                speedY = 0.30f + random.nextFloat() * 0.18f,
                kind = kind,
                variantIndex = random.nextInt(3),
            )
        }

        val iterator = items.listIterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            val moved = item.copy(y = item.y + item.speedY * dt)
            if (moved.y > 0.96f) {
                iterator.remove()
                continue
            }

            var consumed = false
            faces.forEachIndexed { idx, (mouthPt, mouthOpen) ->
                if (!consumed && mouthOpen && hypot(mouthPt.x - moved.x, mouthPt.y - moved.y) <= EAT_RADIUS) {
                    consumed = true
                    when (moved.kind) {
                        FallingItemKind.FOOD -> {
                            if (idx == 0) p1Score += 10 else p2Score += 10
                            banner = if (isTwoPlayer) "P${idx + 1} +10!" else "NGON QUÁ! +10"
                            events += GameSoundEvent.EAT
                        }
                        FallingItemKind.GOLDEN_BONUS -> {
                            if (idx == 0) p1Score += 25 else p2Score += 25
                            banner = if (isTwoPlayer) "P${idx + 1} SIÊU THƯỞNG +25!" else "SIÊU THƯỞNG! +25"
                            events += GameSoundEvent.EAT
                        }
                        FallingItemKind.BOMB -> {
                            if (isTwoPlayer) {
                                if (idx == 0) p1Score = (p1Score - 15).coerceAtLeast(0)
                                else p2Score = (p2Score - 15).coerceAtLeast(0)
                                banner = "P${idx + 1} TRÚNG BOM! -15"
                            } else {
                                lives = (lives - 1).coerceAtLeast(0)
                                banner = "BÙM! TRÚNG BOM -1♥"
                            }
                            events += GameSoundEvent.BOMB
                        }
                    }
                    bannerUntilMs = now + 850L
                }
            }

            if (consumed) iterator.remove() else iterator.set(moved)
        }

        if (now > bannerUntilMs) banner = null

        return MouthCatchState(
            items = items.toList(),
            isTwoPlayer = isTwoPlayer,
            p1Score = p1Score,
            p2Score = p2Score,
            lives = lives,
            banner = banner,
            isGameOver = !isTwoPlayer && lives <= 0,
            events = events,
        )
    }

    fun reset() {
        items.clear()
        p1Score = 0
        p2Score = 0
        lives = MouthCatchState.MAX_LIVES
        lastSpawnMs = 0L
        banner = null
    }

    private companion object {
        const val EAT_RADIUS = 0.115f
    }
}
