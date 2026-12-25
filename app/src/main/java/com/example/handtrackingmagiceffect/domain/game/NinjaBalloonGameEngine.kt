package com.example.handtrackingmagiceffect.domain.game

import com.example.handtrackingmagiceffect.domain.gesture.HandGestureClassifier
import com.example.handtrackingmagiceffect.domain.gesture.HandLandmarkIndex
import com.example.handtrackingmagiceffect.domain.model.GestureType
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import com.example.handtrackingmagiceffect.engine.sprite.FighterAnimState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Các loại bóng bay ghim trực tiếp trên khung bảng hội chợ (mọi phần thưởng & quà bí ẩn đều nằm trong bóng!).
 */
enum class BalloonKind {
    /** Bóng màu hội chợ: +10 điểm x Combo. */
    NORMAL,
    /** Bóng Phần Thưởng (màu xanh ngọc-vàng): chắc chắn thưởng +2 Kunai & +25 điểm! */
    REWARD,
    /** Bóng Quà Bí Ẩn Random (?): có thể Cộng tiêu, Trừ tiêu, Sét Xuyên, hoặc Cướp tiêu/điểm đối thủ (2P)! */
    MYSTERY,
    /** Bóng Vàng Ngôi Sao: +30 điểm x Combo + thưởng +1 Kunai! */
    GOLDEN,
    /** Bóng Giáp Bạc (từ Màn 4+): 2 máu — phát đầu vỡ giáp, phát hai nổ (+25 điểm). */
    ARMORED,
    /** Bóng Bom Đen (bẫy): bắn trúng mất 1 tim (-1♥) và đứt Combo! */
    BOMB,
}

enum class CarnivalBoardLayout {
    STATIC_GRID,
    SPINNING_WHEEL,
    MOVING_GRID,
}

data class BalloonEntity(
    val id: Int,
    val x: Float,
    val y: Float,
    val localOffsetX: Float,
    val localOffsetY: Float,
    val wheelRadius: Float = 0f,
    val wheelBaseAngleRad: Float = 0f,
    val radius: Float,
    val colorHex: Long,
    val kind: BalloonKind,
    val hp: Int = 1,
    val maxHp: Int = 1,
    val phase: Float = 0f,
)

data class ShieldBlocker(
    val id: Int,
    val x: Float,
    val y: Float,
    val halfWidth: Float,
    val halfHeight: Float,
    val speed: Float,
    val minX: Float,
    val maxX: Float,
    val hitFlash: Float = 0f,
)

data class CarnivalBoardFrame(
    val left: Float = 0.08f,
    val top: Float = 0.16f,
    val right: Float = 0.92f,
    val bottom: Float = 0.56f,
    val layout: CarnivalBoardLayout = CarnivalBoardLayout.STATIC_GRID,
    val wheelAngleRad: Float = 0f,
    val stageNumber: Int = 1,
    val stageTitle: String = "Màn 1 • Khai Hội",
) {
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
}

data class BalloonKunai(
    val id: Int,
    val ownerPlayer: Int,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val flightAngleDeg: Float,
    val isPiercing: Boolean = false,
    val piercedBalloonIds: Set<Int> = emptySet(),
    val deflected: Boolean = false,
)

data class StuckKunai(
    val id: Int,
    val localOffsetX: Float,
    val localOffsetY: Float,
    val x: Float,
    val y: Float,
    val angleDeg: Float,
    val ageSeconds: Float = 0f,
)

data class BalloonPopBurst(
    val x: Float,
    val y: Float,
    val colorHex: Long,
    val isBomb: Boolean,
    val isArmorCrack: Boolean = false,
)

data class FingerFlickVisual(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val ownerPlayer: Int,
    val ageSeconds: Float,
    val lifetimeSeconds: Float = 0.50f,
    val points: List<Pair<Float, Float>> = emptyList(),
)

/** Vệt quỹ đạo chuyển động trực tiếp của bàn tay / ngón trỏ trước camera (vẽ hiệu ứng vuốt theo tay thật!). */
data class HandMotionTrail(
    val ownerPlayer: Int,
    val points: List<Pair<Float, Float>>,
    val speed: Float,
    val isMyTurn: Boolean,
)

data class StationaryNinjaActor(
    val index: Int,
    val x: Float,
    val y: Float,
    val facingRight: Boolean,
    val animState: FighterAnimState,
    val animElapsedMs: Long,
    val aimAngleRad: Float,
    val hasHandTracking: Boolean,
    val fingerTipX: Float,
    val fingerTipY: Float,
    val kunaiLeft: Int,
    val score: Int,
    val isMyTurn: Boolean = true,
)

enum class CarnivalPhase {
    PLAYING,
    STAGE_CLEARED,
    GAME_OVER,
}

data class CarnivalHudSnapshot(
    val stageNumber: Int = 1,
    val stageTitle: String = "Màn 1 • Khai Hội",
    val isTwoPlayer: Boolean = false,
    val activeTurnPlayer: Int = 1,
    val score: Int = 0,
    val p2Score: Int = 0,
    val bestScore: Int = 0,
    val kunaiLeft: Int = 14,
    val p2KunaiLeft: Int = 14,
    val maxKunai: Int = 14,
    val targetsRemaining: Int = 12,
    val lives: Int = MAX_LIVES,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val feverProgress: Float = 0f,
    val isPiercingReady: Boolean = false,
    val windForce: Float = 0f,
    val accuracyPercent: Int = 100,
    val starsEarned: Int = 0,
    val phase: CarnivalPhase = CarnivalPhase.PLAYING,
    val failReason: String? = null,
    val winnerLabel: String? = null,
    val toastBanner: String? = null,
) {
    companion object {
        const val MAX_LIVES = 3
    }
}

data class NinjaBalloonState(
    val board: CarnivalBoardFrame = CarnivalBoardFrame(),
    val actors: List<StationaryNinjaActor> = emptyList(),
    val balloons: List<BalloonEntity> = emptyList(),
    val shields: List<ShieldBlocker> = emptyList(),
    val kunais: List<BalloonKunai> = emptyList(),
    val stuckKunais: List<StuckKunai> = emptyList(),
    val popBursts: List<BalloonPopBurst> = emptyList(),
    val handTrails: List<HandMotionTrail> = emptyList(),
    val flickVisuals: List<FingerFlickVisual> = emptyList(),
    val floatingTexts: List<FloatingCombatText> = emptyList(),
    val hud: CarnivalHudSnapshot = CarnivalHudSnapshot(),
    val screenShake: Float = 0f,
    val events: List<GameSoundEvent> = emptyList(),
) {
    fun toHud(): MiniGameHudSummary = MiniGameHudSummary(
        leftLabel = if (hud.isTwoPlayer) "P1" else "ĐIỂM",
        leftValue = "${hud.score}",
        rightLabel = if (hud.isTwoPlayer) "P2" else "KUNAI",
        rightValue = if (hud.isTwoPlayer) "${hud.p2Score}" else "${hud.kunaiLeft}",
        centerBanner = hud.toastBanner,
        isGameOver = hud.phase != CarnivalPhase.PLAYING,
        winnerBanner = hud.winnerLabel ?: hud.failReason,
    )

    companion object {
        const val SOLO_NINJA_X = 0.50f
        const val NINJA_FIXED_Y = 0.80f
    }
}

/**
 * Engine game **Ninja Phi Bóng Hội Chợ**:
 * - Chọn trước chế độ **1 Người (1P)** hoặc **2 Người (2P)** ở ngoài màn hình trước khi bấm Play Now.
 * - Toàn bộ phần thưởng nằm **trực tiếp trong các quả bóng treo trên khung bảng**:
 *   - **Bóng Phần Thưởng (`REWARD`):** Chắc chắn cộng `+2 Kunai` & `+25đ`.
 *   - **Bóng Quà Random (`MYSTERY` — dấu `?`):** Ngẫu nhiên Cộng tiêu / Trừ tiêu / Sét Xuyên (1P)
 *     hoặc **Cướp tiêu đối thủ / Cướp điểm đối thủ / Cộng tiêu / Trừ tiêu** (2P)!
 * - Chống tự bắn tuyệt đối & 100% điều khiển bằng chuyển động bàn tay trên camera (KHÔNG tính vuốt màn hình cảm ứng):
 *   chỉ phóng tiêu khi bàn tay gẩy dứt khoát hướng lên bảng, kèm vệt năng lượng bám trực tiếp theo tay thật.
 */
class NinjaBalloonGameEngine(
    private val classifier: HandGestureClassifier = HandGestureClassifier(),
    private val random: Random = Random(2026),
) {
    private data class TipSample(val x: Float, val y: Float, val timestampMs: Long)

    private class PlayerSlot(val playerNumber: Int) {
        var facingRight = playerNumber == 1
        var aimAngleRad = (-PI / 2.0).toFloat()
        var state = FighterAnimState.IDLE
        var stateStartMs = 0L
        var throwAnimUntilMs = 0L
        var lastThrowMs = 0L
        var handAppearedMs = 0L
        var wasHandVisible = false
        var flickArmed = true
        var lastTipX = 0.5f
        var lastTipY = 0.65f
        var currentSpeed = 0f
        var kunaiLeft = 14
        var score = 0
        val tipHistory = ArrayDeque<TipSample>(10)
        val visualTrail = ArrayDeque<TipSample>(16)
    }

    private val p1Slot = PlayerSlot(1)
    private val p2Slot = PlayerSlot(2)

    private val balloons = mutableListOf<BalloonEntity>()
    private val shields = mutableListOf<ShieldBlocker>()
    private val kunais = mutableListOf<BalloonKunai>()
    private val stuckKunais = mutableListOf<StuckKunai>()
    private val flickVisuals = mutableListOf<FingerFlickVisual>()
    private val floatingTexts = mutableListOf<FloatingCombatText>()

    private var nextId = 1
    private var stageNumber = 1
    private var stageTitle = "Màn 1 • Khai Hội"
    private var layout = CarnivalBoardLayout.STATIC_GRID
    private var wheelAngleRad = 0f
    private var wheelAngularSpeed = 0f
    private var boardOffsetX = 0f
    private var windForce = 0f

    private var isTwoPlayerMode = false
    private var activeTurnPlayer = 1
    private var turnShotInFlight = false
    private var bestScore = 0
    private var maxKunaiForStage = 14
    private var shotsFiredStage = 0
    private var shotsHitStage = 0
    private var lives = CarnivalHudSnapshot.MAX_LIVES
    private var combo = 0
    private var maxCombo = 0
    private var feverMeter = 0
    private var phase = CarnivalPhase.PLAYING
    private var starsEarned = 0
    private var failReason: String? = null
    private var winnerLabel: String? = null

    private var initialized = false
    private var lastTimestampMs = 0L
    private var screenShake = 0f
    private var toastBanner: String? = null
    private var toastUntilMs = 0L

    /** Thiết lập chế độ 1P hay 2P theo lựa chọn của người chơi ở ngoài màn hình. */
    fun setTwoPlayerMode(twoPlayer: Boolean) {
        if (isTwoPlayerMode != twoPlayer) {
            isTwoPlayerMode = twoPlayer
            reset()
        }
    }

    fun advanceToNextStage() {
        stageNumber += 1
        setupStage(stageNumber)
    }

    fun retryCurrentStage() {
        lives = CarnivalHudSnapshot.MAX_LIVES
        setupStage(stageNumber)
    }

    fun reset() {
        p1Slot.score = 0
        p2Slot.score = 0
        maxCombo = 0
        lives = CarnivalHudSnapshot.MAX_LIVES
        stageNumber = 1
        initialized = false
        setupStage(1)
    }

    fun update(snapshot: TrackingSnapshot): NinjaBalloonState {
        val now = snapshot.timestampMs
        if (!initialized) {
            initialized = true
            setupStage(stageNumber)
            toastBanner = if (isTwoPlayerMode) "$stageTitle • 2 NGƯỜI CHƠI!" else stageTitle
            toastUntilMs = now + 1_600L
        }
        val dt = if (lastTimestampMs == 0L) 0.016f else ((now - lastTimestampMs) / 1000f).coerceIn(0.004f, 0.08f)
        lastTimestampMs = now

        screenShake = (screenShake - dt * 4.5f).coerceAtLeast(0f)
        if (now > toastUntilMs) toastBanner = null

        val events = mutableListOf<GameSoundEvent>()
        val popBursts = mutableListOf<BalloonPopBurst>()

        // 1. Cập nhật khung bảng (tĩnh / trượt ngang / vòng xoay 360°)
        if (phase == CarnivalPhase.PLAYING) {
            when (layout) {
                CarnivalBoardLayout.STATIC_GRID -> boardOffsetX = 0f
                CarnivalBoardLayout.MOVING_GRID -> boardOffsetX = sin(now / 850.0).toFloat() * 0.065f
                CarnivalBoardLayout.SPINNING_WHEEL -> {
                    boardOffsetX = 0f
                    val speedWave = if (stageNumber >= 5) 1f + sin(now / 1_400.0).toFloat() * 0.45f else 1f
                    wheelAngleRad += wheelAngularSpeed * speedWave * dt
                }
            }
        }

        val board = CarnivalBoardFrame(
            left = 0.08f + boardOffsetX,
            top = 0.16f,
            right = 0.92f + boardOffsetX,
            bottom = 0.56f,
            layout = layout,
            wheelAngleRad = wheelAngleRad,
            stageNumber = stageNumber,
            stageTitle = stageTitle,
        )

        syncBalloonsAndStuckKunais(board)
        updateShields(dt, phase == CarnivalPhase.PLAYING)

        // 2. Xử lý dữ liệu ngón trỏ theo đúng chế độ 1P hoặc 2P đã chọn
        val mappedHands = snapshot.hands.take(if (isTwoPlayerMode) 2 else 1).mapNotNull { hand ->
            if (hand.landmarks.size < 21) return@mapNotNull null
            val mcp = hand.landmarks[HandLandmarkIndex.INDEX_MCP]
            val tip = hand.landmarks[HandLandmarkIndex.INDEX_TIP]
            val mcpX = if (snapshot.isFrontCamera) 1f - mcp.x else mcp.x
            val tipX = if (snapshot.isFrontCamera) 1f - tip.x else tip.x
            val gesture = classifier.classifySingleHand(hand.landmarks)
            HandFingerData(mcpX, mcp.y, tipX, tip.y, gesture)
        }.sortedBy { it.tipX }

        val activeActors = mutableListOf<StationaryNinjaActor>()
        val handTrails = mutableListOf<HandMotionTrail>()

        if (!isTwoPlayerMode) {
            // Chế độ 1 Người Chơi: 1 Ninja cố định ở giữa dưới, 100% điều khiển theo chuyển động bàn tay
            val hand = mappedHands.firstOrNull()
            val fixedX = NinjaBalloonState.SOLO_NINJA_X
            val fixedY = NinjaBalloonState.NINJA_FIXED_Y
            processSlot(p1Slot, fixedX, fixedY, hand, canFire = true, now = now, events = events)
            activeActors += buildActor(p1Slot, fixedX, fixedY, now, hasHand = hand != null)
            if (p1Slot.visualTrail.isNotEmpty()) {
                handTrails += HandMotionTrail(
                    ownerPlayer = 1,
                    points = p1Slot.visualTrail.map { it.x to it.y },
                    speed = p1Slot.currentSpeed,
                    isMyTurn = true,
                )
            }
        } else {
            // Chế độ 2 Người Chơi theo lượt (mỗi người phi đúng 1 tiêu mỗi lượt bằng cử chỉ tay: P1 -> P2 -> P1...)
            val p1Hand = when {
                mappedHands.size >= 2 -> mappedHands[0]
                mappedHands.size == 1 && activeTurnPlayer == 1 -> mappedHands[0]
                else -> null
            }
            val p2Hand = when {
                mappedHands.size >= 2 -> mappedHands[1]
                mappedHands.size == 1 && activeTurnPlayer == 2 -> mappedHands[0]
                else -> null
            }

            val p1CanShoot = activeTurnPlayer == 1 && !turnShotInFlight
            val p2CanShoot = activeTurnPlayer == 2 && !turnShotInFlight

            processSlot(p1Slot, 0.27f, NinjaBalloonState.NINJA_FIXED_Y, p1Hand, canFire = p1CanShoot, now = now, events = events)
            processSlot(p2Slot, 0.73f, NinjaBalloonState.NINJA_FIXED_Y, p2Hand, canFire = p2CanShoot, now = now, events = events)

            activeActors += buildActor(p1Slot, 0.27f, NinjaBalloonState.NINJA_FIXED_Y, now, hasHand = p1Hand != null, isMyTurn = activeTurnPlayer == 1)
            activeActors += buildActor(p2Slot, 0.73f, NinjaBalloonState.NINJA_FIXED_Y, now, hasHand = p2Hand != null, isMyTurn = activeTurnPlayer == 2)

            if (p1Slot.visualTrail.isNotEmpty()) {
                handTrails += HandMotionTrail(
                    ownerPlayer = 1,
                    points = p1Slot.visualTrail.map { it.x to it.y },
                    speed = p1Slot.currentSpeed,
                    isMyTurn = activeTurnPlayer == 1,
                )
            }
            if (p2Slot.visualTrail.isNotEmpty()) {
                handTrails += HandMotionTrail(
                    ownerPlayer = 2,
                    points = p2Slot.visualTrail.map { it.x to it.y },
                    speed = p2Slot.currentSpeed,
                    isMyTurn = activeTurnPlayer == 2,
                )
            }
        }

        // 3. Cập nhật vật lý Kunai + va chạm Khiên / Bóng / Cắm Bảng
        updateKunais(dt, board, now, events, popBursts)

        // Trong chế độ 2P: khi mũi tiêu vừa phi đã giải quyết xong -> tự động chuyển lượt sang người kia!
        if (isTwoPlayerMode && turnShotInFlight && kunais.isEmpty()) {
            turnShotInFlight = false
            val otherPlayer = if (activeTurnPlayer == 1) 2 else 1
            val otherSlot = if (otherPlayer == 1) p1Slot else p2Slot
            val currentSlot = if (activeTurnPlayer == 1) p1Slot else p2Slot
            if (otherSlot.kunaiLeft > 0) {
                activeTurnPlayer = otherPlayer
                // Reset lịch sử chuyển động tay của người sắp đến lượt để tránh gẩy nhầm từ lượt trước
                otherSlot.tipHistory.clear()
                otherSlot.visualTrail.clear()
                otherSlot.handAppearedMs = now
                otherSlot.flickArmed = true
                if (phase == CarnivalPhase.PLAYING && toastBanner == null) {
                    toastBanner = "LƯỢT P$activeTurnPlayer!"
                    toastUntilMs = now + 950L
                }
            } else if (currentSlot.kunaiLeft <= 0) {
                // Cả 2 đều hết tiêu -> sẽ kết thúc ván ở bước kiểm tra ngay dưới
            }
            for (i in activeActors.indices) {
                val actor = activeActors[i]
                activeActors[i] = actor.copy(isMyTurn = (actor.index + 1) == activeTurnPlayer)
            }
        }

        // 4. Kiểm tra Thắng Màn hoặc Thua Màn
        if (phase == CarnivalPhase.PLAYING) {
            val remainingTargets = balloons.count { it.kind != BalloonKind.BOMB }
            val totalKunaiRemaining = if (isTwoPlayerMode) p1Slot.kunaiLeft + p2Slot.kunaiLeft else p1Slot.kunaiLeft

            if (remainingTargets == 0) {
                phase = CarnivalPhase.STAGE_CLEARED
                val ammoBonus = p1Slot.kunaiLeft * 15
                p1Slot.score += STAGE_CLEAR_BONUS + ammoBonus
                if (isTwoPlayerMode) p2Slot.score += p2Slot.kunaiLeft * 15
                starsEarned = computeStars()
                winnerLabel = when {
                    !isTwoPlayerMode -> "CHINH PHỤC MÀN $stageNumber!"
                    p1Slot.score > p2Slot.score -> "P1 THẮNG MÀN $stageNumber!"
                    p2Slot.score > p1Slot.score -> "P2 THẮNG MÀN $stageNumber!"
                    else -> "HÒA NHAU MÀN $stageNumber!"
                }
                toastBanner = winnerLabel
                toastUntilMs = now + 2_000L
                events += GameSoundEvent.GOAL
            } else if (lives <= 0) {
                phase = CarnivalPhase.GAME_OVER
                failReason = "TRÚNG BOM QUÁ NHIỀU!"
                events += GameSoundEvent.KO
            } else if (totalKunaiRemaining <= 0 && kunais.isEmpty()) {
                phase = CarnivalPhase.GAME_OVER
                failReason = "HẾT PHI TIÊU! Còn $remainingTargets bóng"
                events += GameSoundEvent.KO
            }
        }

        updateVisualTimers(dt)

        val topScore = maxOf(p1Slot.score, p2Slot.score)
        if (topScore > bestScore) bestScore = topScore

        val targetsLeft = balloons.count { it.kind != BalloonKind.BOMB }
        val accuracy = if (shotsFiredStage == 0) 100 else ((shotsHitStage * 100f) / shotsFiredStage).roundToInt().coerceIn(0, 100)

        return NinjaBalloonState(
            board = board,
            actors = activeActors,
            balloons = balloons.toList(),
            shields = shields.toList(),
            kunais = kunais.toList(),
            stuckKunais = stuckKunais.toList(),
            popBursts = popBursts,
            handTrails = handTrails,
            flickVisuals = flickVisuals.toList(),
            floatingTexts = floatingTexts.toList(),
            hud = CarnivalHudSnapshot(
                stageNumber = stageNumber,
                stageTitle = stageTitle,
                isTwoPlayer = isTwoPlayerMode,
                activeTurnPlayer = activeTurnPlayer,
                score = p1Slot.score,
                p2Score = p2Slot.score,
                bestScore = bestScore,
                kunaiLeft = p1Slot.kunaiLeft,
                p2KunaiLeft = p2Slot.kunaiLeft,
                maxKunai = maxKunaiForStage,
                targetsRemaining = targetsLeft,
                lives = lives,
                combo = combo,
                maxCombo = maxCombo,
                feverProgress = (feverMeter.toFloat() / FEVER_THRESHOLD).coerceIn(0f, 1f),
                isPiercingReady = feverMeter >= FEVER_THRESHOLD,
                windForce = windForce,
                accuracyPercent = accuracy,
                starsEarned = starsEarned,
                phase = phase,
                failReason = failReason,
                winnerLabel = winnerLabel,
                toastBanner = toastBanner,
            ),
            screenShake = screenShake,
            events = events,
        )
    }

    private fun processSlot(
        slot: PlayerSlot,
        fixedX: Float,
        fixedY: Float,
        hand: HandFingerData?,
        canFire: Boolean = true,
        now: Long,
        events: MutableList<GameSoundEvent>,
    ) {
        if (hand == null) {
            markHandAbsent(slot)
            if (phase == CarnivalPhase.PLAYING) {
                refreshIdleAfterThrow(slot, now)
            } else if (phase == CarnivalPhase.GAME_OVER && lives <= 0 && slot.state != FighterAnimState.DEAD) {
                slot.state = FighterAnimState.DEAD
                slot.stateStartMs = now
            }
            return
        }

        if (!slot.wasHandVisible) {
            slot.wasHandVisible = true
            slot.handAppearedMs = now
            slot.tipHistory.clear()
            slot.visualTrail.clear()
            slot.currentSpeed = 0f
            slot.flickArmed = true
        }

        val prevX = slot.lastTipX
        val prevY = slot.lastTipY
        slot.lastTipX = hand.tipX
        slot.lastTipY = hand.tipY

        val fingerDx = hand.tipX - hand.mcpX
        val fingerDy = hand.tipY - hand.mcpY
        if (hypot(fingerDx, fingerDy) > 0.025f) {
            slot.aimAngleRad = atan2(fingerDy.toDouble(), fingerDx.toDouble()).toFloat()
            slot.facingRight = fingerDx >= 0f
        }

        val sample = TipSample(hand.tipX, hand.tipY, now)
        slot.tipHistory.addLast(sample)
        while (slot.tipHistory.size > 1 && now - slot.tipHistory.first().timestampMs > FLICK_WINDOW_MS) {
            slot.tipHistory.removeFirst()
        }

        // Lưu chuỗi quỹ đạo trực tiếp theo bàn tay thật để vẽ vệt vuốt năng lượng tức thì!
        val lastVisual = slot.visualTrail.lastOrNull()
        if (lastVisual == null || hypot(hand.tipX - lastVisual.x, hand.tipY - lastVisual.y) >= 0.008f) {
            if (slot.visualTrail.size >= MAX_TRAIL_POINTS) slot.visualTrail.removeFirst()
            slot.visualTrail.addLast(sample)
        }
        while (slot.visualTrail.size > 1 && now - slot.visualTrail.first().timestampMs > TRAIL_WINDOW_MS) {
            slot.visualTrail.removeFirst()
        }

        val stepDist = hypot(hand.tipX - prevX, hand.tipY - prevY)
        slot.currentSpeed = (stepDist / 0.035f).coerceIn(0f, 6f)

        if (phase == CarnivalPhase.PLAYING) {
            if (canFire) detectDeliberateUpwardFlick(slot, fixedX, fixedY, now, events)
            refreshIdleAfterThrow(slot, now)
        } else if (phase == CarnivalPhase.GAME_OVER && lives <= 0 && slot.state != FighterAnimState.DEAD) {
            slot.state = FighterAnimState.DEAD
            slot.stateStartMs = now
        }
    }

    private fun detectDeliberateUpwardFlick(
        slot: PlayerSlot,
        ninjaX: Float,
        ninjaY: Float,
        now: Long,
        events: MutableList<GameSoundEvent>,
    ) {
        if (slot.kunaiLeft <= 0 || slot.tipHistory.size < 2) return
        if (now - slot.handAppearedMs < HAND_WARMUP_MS) return

        val oldest = slot.tipHistory.first()
        val newest = slot.tipHistory.last()
        val elapsedSec = ((newest.timestampMs - oldest.timestampMs) / 1000f).coerceAtLeast(0.02f)
        val dx = newest.x - oldest.x
        val dy = newest.y - oldest.y
        val dist = hypot(dx, dy)
        val speed = dist / elapsedSec

        if (!slot.flickArmed) {
            if (speed < FLICK_REARM_SPEED && now - slot.lastThrowMs >= FLICK_COOLDOWN_MS) {
                slot.flickArmed = true
            }
            return
        }

        if (now - slot.lastThrowMs < FLICK_COOLDOWN_MS) return

        if (dist >= FLICK_MIN_DISTANCE && speed >= FLICK_MIN_SPEED && dy <= -FLICK_MIN_UPWARD_DY) {
            val flickAngle = atan2(dy.toDouble(), dx.toDouble()).toFloat()
            val powerScale = (0.90f + (speed - FLICK_MIN_SPEED) * 0.12f).coerceIn(0.90f, 1.25f)
            slot.aimAngleRad = flickAngle
            slot.facingRight = dx >= 0f
            slot.flickArmed = false

            val slashPoints = slot.visualTrail.map { it.x to it.y }.takeLast(10)
            flickVisuals += FingerFlickVisual(
                startX = oldest.x,
                startY = oldest.y,
                endX = newest.x,
                endY = newest.y,
                ownerPlayer = slot.playerNumber,
                ageSeconds = 0f,
                points = slashPoints,
            )
            launchKunai(slot, ninjaX, ninjaY, flickAngle, powerScale, now, events)

            slot.tipHistory.clear()
            slot.tipHistory.addLast(newest)
        }
    }

    private fun setupStage(stage: Int) {
        balloons.clear()
        shields.clear()
        kunais.clear()
        stuckKunais.clear()
        flickVisuals.clear()
        floatingTexts.clear()
        p1Slot.visualTrail.clear()
        p2Slot.visualTrail.clear()
        combo = 0
        feverMeter = 0
        shotsFiredStage = 0
        shotsHitStage = 0
        starsEarned = 0
        failReason = null
        winnerLabel = null
        phase = CarnivalPhase.PLAYING
        activeTurnPlayer = 1
        turnShotInFlight = false
        wheelAngleRad = 0f
        boardOffsetX = 0f

        when (stage) {
            1 -> {
                stageTitle = "Màn 1 • Khai Hội"
                layout = CarnivalBoardLayout.STATIC_GRID
                wheelAngularSpeed = 0f
                windForce = 0f
                buildDiamondGrid(bombCount = 1, rewardCount = 1, mysteryCount = 2, goldenCount = 1, armoredCount = 0)
                maxKunaiForStage = if (isTwoPlayerMode) 10 else 14
            }
            2 -> {
                stageTitle = "Màn 2 • Khiên Gỗ Chắn"
                layout = CarnivalBoardLayout.STATIC_GRID
                wheelAngularSpeed = 0f
                windForce = 0f
                buildDiamondGrid(bombCount = 2, rewardCount = 1, mysteryCount = 2, goldenCount = 1, armoredCount = 0)
                shields += ShieldBlocker(
                    id = nextId++, x = 0.50f, y = 0.56f, halfWidth = 0.11f, halfHeight = 0.020f,
                    speed = 0.42f, minX = 0.18f, maxX = 0.82f,
                )
                maxKunaiForStage = if (isTwoPlayerMode) 10 else 15
            }
            3 -> {
                stageTitle = "Màn 3 • Vòng Xoay 360°"
                layout = CarnivalBoardLayout.SPINNING_WHEEL
                wheelAngularSpeed = 1.05f
                windForce = 0f
                buildSpinningWheel(outerCount = 8, innerCount = 4, bombCount = 2, rewardCount = 1, mysteryCount = 2, armoredCount = 0)
                maxKunaiForStage = if (isTwoPlayerMode) 10 else 14
            }
            4 -> {
                stageTitle = "Màn 4 • Bóng Giáp & Song Khiên"
                layout = CarnivalBoardLayout.MOVING_GRID
                wheelAngularSpeed = 0f
                windForce = 0.16f
                buildDiamondGrid(bombCount = 2, rewardCount = 2, mysteryCount = 2, goldenCount = 1, armoredCount = 2)
                shields += ShieldBlocker(
                    id = nextId++, x = 0.30f, y = 0.54f, halfWidth = 0.10f, halfHeight = 0.019f,
                    speed = 0.46f, minX = 0.16f, maxX = 0.84f,
                )
                shields += ShieldBlocker(
                    id = nextId++, x = 0.70f, y = 0.40f, halfWidth = 0.09f, halfHeight = 0.018f,
                    speed = -0.38f, minX = 0.18f, maxX = 0.82f,
                )
                maxKunaiForStage = if (isTwoPlayerMode) 12 else 18
            }
            else -> {
                stageTitle = "Màn $stage • Đại Hội Gió Xoáy"
                layout = CarnivalBoardLayout.SPINNING_WHEEL
                wheelAngularSpeed = (1.25f + (stage - 5) * 0.16f).coerceAtMost(2.1f) * if (stage % 2 == 0) -1f else 1f
                windForce = (0.28f + (stage - 5) * 0.05f).coerceAtMost(0.45f) * if (stage % 2 == 0) -1f else 1f
                buildSpinningWheel(outerCount = 9, innerCount = 5, bombCount = 3, rewardCount = 2, mysteryCount = 2, armoredCount = 2)
                shields += ShieldBlocker(
                    id = nextId++, x = 0.50f, y = 0.57f, halfWidth = 0.11f, halfHeight = 0.019f,
                    speed = 0.52f, minX = 0.18f, maxX = 0.82f,
                )
                maxKunaiForStage = if (isTwoPlayerMode) 12 else 18
            }
        }
        p1Slot.kunaiLeft = maxKunaiForStage
        p2Slot.kunaiLeft = maxKunaiForStage
    }

    private fun buildDiamondGrid(
        bombCount: Int,
        rewardCount: Int,
        mysteryCount: Int,
        goldenCount: Int,
        armoredCount: Int,
    ) {
        val offsets = listOf(
            -0.27f to -0.11f, -0.09f to -0.11f, 0.09f to -0.11f, 0.27f to -0.11f,
            -0.31f to 0.00f, -0.155f to 0.00f, 0.00f to 0.00f, 0.155f to 0.00f, 0.31f to 0.00f,
            -0.27f to 0.11f, -0.09f to 0.11f, 0.09f to 0.11f, 0.27f to 0.11f,
        )
        val shuffled = offsets.indices.shuffled(random)
        var cursor = 0
        val bombSet = shuffled.subList(cursor, (cursor + bombCount).coerceAtMost(shuffled.size)).toSet().also { cursor += it.size }
        val rewardSet = shuffled.subList(cursor, (cursor + rewardCount).coerceAtMost(shuffled.size)).toSet().also { cursor += it.size }
        val mysterySet = shuffled.subList(cursor, (cursor + mysteryCount).coerceAtMost(shuffled.size)).toSet().also { cursor += it.size }
        val goldenSet = shuffled.subList(cursor, (cursor + goldenCount).coerceAtMost(shuffled.size)).toSet().also { cursor += it.size }
        val armorSet = shuffled.subList(cursor, (cursor + armoredCount).coerceAtMost(shuffled.size)).toSet()

        val baseBoard = CarnivalBoardFrame(layout = layout, stageNumber = stageNumber)
        offsets.forEachIndexed { idx, (ox, oy) ->
            val kind = when {
                idx in bombSet -> BalloonKind.BOMB
                idx in rewardSet -> BalloonKind.REWARD
                idx in mysterySet -> BalloonKind.MYSTERY
                idx in goldenSet -> BalloonKind.GOLDEN
                idx in armorSet -> BalloonKind.ARMORED
                else -> BalloonKind.NORMAL
            }
            val hp = if (kind == BalloonKind.ARMORED) 2 else 1
            balloons += BalloonEntity(
                id = nextId++,
                x = baseBoard.centerX + ox,
                y = baseBoard.centerY + oy,
                localOffsetX = ox,
                localOffsetY = oy,
                radius = if (kind == BalloonKind.GOLDEN) 0.044f else 0.048f,
                colorHex = colorFor(kind, idx),
                kind = kind,
                hp = hp,
                maxHp = hp,
                phase = idx * 0.7f,
            )
        }
    }

    private fun buildSpinningWheel(
        outerCount: Int,
        innerCount: Int,
        bombCount: Int,
        rewardCount: Int,
        mysteryCount: Int,
        armoredCount: Int,
    ) {
        val total = outerCount + innerCount
        val shuffled = (0 until total).shuffled(random)
        var cursor = 0
        val bombSet = shuffled.subList(cursor, (cursor + bombCount).coerceAtMost(total)).toSet().also { cursor += it.size }
        val rewardSet = shuffled.subList(cursor, (cursor + rewardCount).coerceAtMost(total)).toSet().also { cursor += it.size }
        val mysterySet = shuffled.subList(cursor, (cursor + mysteryCount).coerceAtMost(total)).toSet().also { cursor += it.size }
        val goldenSet = shuffled.subList(cursor, (cursor + 1).coerceAtMost(total)).toSet().also { cursor += it.size }
        val armorSet = shuffled.subList(cursor, (cursor + armoredCount).coerceAtMost(total)).toSet()

        val baseBoard = CarnivalBoardFrame(layout = CarnivalBoardLayout.SPINNING_WHEEL, stageNumber = stageNumber)
        fun addRing(count: Int, ringRadius: Float, startIdx: Int) {
            for (i in 0 until count) {
                val idx = startIdx + i
                val angle = (2.0 * PI * i / count).toFloat()
                val kind = when {
                    idx in bombSet -> BalloonKind.BOMB
                    idx in rewardSet -> BalloonKind.REWARD
                    idx in mysterySet -> BalloonKind.MYSTERY
                    idx in goldenSet -> BalloonKind.GOLDEN
                    idx in armorSet -> BalloonKind.ARMORED
                    else -> BalloonKind.NORMAL
                }
                val hp = if (kind == BalloonKind.ARMORED) 2 else 1
                balloons += BalloonEntity(
                    id = nextId++,
                    x = baseBoard.centerX + cos(angle) * ringRadius,
                    y = baseBoard.centerY + sin(angle) * ringRadius * WHEEL_Y_ASPECT,
                    localOffsetX = 0f,
                    localOffsetY = 0f,
                    wheelRadius = ringRadius,
                    wheelBaseAngleRad = angle,
                    radius = if (kind == BalloonKind.GOLDEN) 0.042f else 0.046f,
                    colorHex = colorFor(kind, idx),
                    kind = kind,
                    hp = hp,
                    maxHp = hp,
                    phase = idx * 0.6f,
                )
            }
        }
        addRing(outerCount, ringRadius = 0.24f, startIdx = 0)
        addRing(innerCount, ringRadius = 0.115f, startIdx = outerCount)
    }

    private fun syncBalloonsAndStuckKunais(board: CarnivalBoardFrame) {
        for (i in balloons.indices) {
            val b = balloons[i]
            val (nx, ny) = if (board.layout == CarnivalBoardLayout.SPINNING_WHEEL) {
                val a = b.wheelBaseAngleRad + board.wheelAngleRad
                Pair(board.centerX + cos(a) * b.wheelRadius, board.centerY + sin(a) * b.wheelRadius * WHEEL_Y_ASPECT)
            } else {
                Pair(board.centerX + b.localOffsetX, board.centerY + b.localOffsetY)
            }
            balloons[i] = b.copy(x = nx, y = ny)
        }
        for (i in stuckKunais.indices) {
            val sk = stuckKunais[i]
            stuckKunais[i] = sk.copy(x = board.centerX + sk.localOffsetX, y = board.centerY + sk.localOffsetY)
        }
    }

    private fun updateShields(dt: Float, running: Boolean) {
        if (!running) return
        for (i in shields.indices) {
            val s = shields[i]
            var nx = s.x + s.speed * dt
            var nSpeed = s.speed
            if (nx < s.minX) {
                nx = s.minX
                nSpeed = abs(s.speed)
            } else if (nx > s.maxX) {
                nx = s.maxX
                nSpeed = -abs(s.speed)
            }
            shields[i] = s.copy(x = nx, speed = nSpeed, hitFlash = (s.hitFlash - dt * 4f).coerceAtLeast(0f))
        }
    }

    private fun updateKunais(
        dt: Float,
        board: CarnivalBoardFrame,
        now: Long,
        events: MutableList<GameSoundEvent>,
        popBursts: MutableList<BalloonPopBurst>,
    ) {
        val kIter = kunais.listIterator()
        while (kIter.hasNext()) {
            val k = kIter.next()
            val nextVx = k.vx + (if (k.deflected) 0f else windForce * dt)
            val nextVy = k.vy + (if (k.deflected) 2.4f * dt else KUNAI_GRAVITY * dt)
            val nx = k.x + nextVx * dt
            val ny = k.y + nextVy * dt
            val nextAngle = Math.toDegrees(atan2(nextVy.toDouble(), nextVx.toDouble())).toFloat()

            if (nx < -0.15f || nx > 1.15f || ny < -0.15f || ny > 1.15f) {
                if (!k.deflected && k.piercedBalloonIds.isEmpty()) {
                    combo = 0
                    feverMeter = 0
                }
                kIter.remove()
                continue
            }

            // 1. Va chạm tấm Khiên Gỗ chắn bóng
            if (!k.deflected && !k.isPiercing) {
                val shieldIdx = shields.indexOfFirst { s ->
                    abs(nx - s.x) <= s.halfWidth && abs(ny - s.y) <= (s.halfHeight + 0.015f)
                }
                if (shieldIdx >= 0) {
                    val s = shields[shieldIdx]
                    shields[shieldIdx] = s.copy(hitFlash = 1f)
                    combo = 0
                    feverMeter = 0
                    screenShake = 0.35f
                    popBursts += BalloonPopBurst(nx, ny, 0xFFFFD54F, isBomb = false, isArmorCrack = true)
                    floatingTexts += FloatingCombatText(
                        id = nextId++, text = "BẬT KHIÊN!", x = nx, y = ny - 0.03f,
                        color = 0xFFFFAB40.toInt(), ageSeconds = 0f,
                    )
                    events += GameSoundEvent.BOMB
                    kIter.set(
                        k.copy(
                            x = nx, y = ny,
                            vx = -nextVx * 0.55f + (if (nx < s.x) -0.4f else 0.4f),
                            vy = 0.75f,
                            flightAngleDeg = nextAngle + 140f,
                            deflected = true,
                        ),
                    )
                    continue
                }
            }

            // 2. Va chạm bóng bay trên khung bảng (Thường, Phần Thưởng, Quà Random, Vàng, Giáp, Bom)
            if (!k.deflected) {
                val hitIdx = balloons.indexOfFirst { b ->
                    b.id !in k.piercedBalloonIds && hypot(nx - b.x, ny - b.y) <= (b.radius + KUNAI_HIT_PADDING)
                }
                if (hitIdx >= 0) {
                    val hitBalloon = balloons[hitIdx]
                    shotsHitStage += 1
                    handleBalloonHit(k.ownerPlayer, hitIdx, hitBalloon, now, events, popBursts)
                    if (k.isPiercing && hitBalloon.kind != BalloonKind.BOMB) {
                        kIter.set(
                            k.copy(
                                x = nx, y = ny, vx = nextVx, vy = nextVy, flightAngleDeg = nextAngle,
                                piercedBalloonIds = k.piercedBalloonIds + hitBalloon.id,
                            ),
                        )
                    } else {
                        kIter.remove()
                    }
                    continue
                }
            }

            // 3. Cắm phập vào nền bảng gỗ nếu bắn trượt hết bóng
            val missedIntoTopBoard = !k.deflected && k.piercedBalloonIds.isEmpty() &&
                ny <= board.top + 0.05f && nx in (board.left + 0.03f)..(board.right - 0.03f)
            if (missedIntoTopBoard) {
                if (stuckKunais.size >= MAX_STUCK_KUNAIS) stuckKunais.removeAt(0)
                stuckKunais += StuckKunai(
                    id = nextId++,
                    localOffsetX = nx - board.centerX,
                    localOffsetY = ny - board.centerY,
                    x = nx, y = ny, angleDeg = nextAngle,
                )
                combo = 0
                feverMeter = 0
                events += GameSoundEvent.HIT
                kIter.remove()
                continue
            }

            kIter.set(k.copy(x = nx, y = ny, vx = nextVx, vy = nextVy, flightAngleDeg = nextAngle))
        }
    }

    private fun handleBalloonHit(
        ownerPlayer: Int,
        index: Int,
        balloon: BalloonEntity,
        now: Long,
        events: MutableList<GameSoundEvent>,
        popBursts: MutableList<BalloonPopBurst>,
    ) {
        val shooter = if (ownerPlayer == 1) p1Slot else p2Slot
        val opponent = if (ownerPlayer == 1) p2Slot else p1Slot

        if (balloon.hp > 1) {
            balloons[index] = balloon.copy(hp = balloon.hp - 1, colorHex = 0xFF00E5FF)
            combo += 1
            if (combo > maxCombo) maxCombo = combo
            popBursts += BalloonPopBurst(balloon.x, balloon.y, 0xFFE0E0E0, isBomb = false, isArmorCrack = true)
            floatingTexts += FloatingCombatText(
                id = nextId++, text = "VỠ GIÁP!", x = balloon.x, y = balloon.y,
                color = 0xFFE0F7FA.toInt(), ageSeconds = 0f,
            )
            events += GameSoundEvent.HIT
            return
        }

        balloons.removeAt(index)
        popBursts += BalloonPopBurst(balloon.x, balloon.y, balloon.colorHex, isBomb = balloon.kind == BalloonKind.BOMB)

        when (balloon.kind) {
            BalloonKind.BOMB -> {
                lives = (lives - 1).coerceAtLeast(0)
                combo = 0
                feverMeter = 0
                shooter.score = (shooter.score - 25).coerceAtLeast(0)
                screenShake = 1.0f
                floatingTexts += FloatingCombatText(
                    id = nextId++, text = "BÙM! -1♥", x = balloon.x, y = balloon.y,
                    color = 0xFFFF1744.toInt(), ageSeconds = 0f,
                )
                events += GameSoundEvent.BOMB
            }
            BalloonKind.REWARD -> {
                // Quả bóng Phần Thưởng: chắc chắn thưởng +2 Kunai & +25 điểm!
                combo += 1
                if (combo > maxCombo) maxCombo = combo
                feverMeter = (feverMeter + 1).coerceAtMost(FEVER_THRESHOLD)
                shooter.kunaiLeft += 2
                shooter.score += 25
                screenShake = 0.35f
                val msg = if (isTwoPlayerMode) "P$ownerPlayer +2 TIÊU!" else "+2 KUNAI • +25đ!"
                floatingTexts += FloatingCombatText(
                    id = nextId++, text = msg, x = balloon.x, y = balloon.y,
                    color = 0xFF00E5FF.toInt(), ageSeconds = 0f, lifetimeSeconds = 1.0f,
                )
                events += GameSoundEvent.GOAL
            }
            BalloonKind.MYSTERY -> {
                // Quả bóng Quà Random (?): Cộng, Trừ, Sét Xuyên, hoặc Cướp tiêu/điểm ở 2P!
                applyMysteryBalloonOutcome(shooter, opponent, ownerPlayer, balloon, now, events)
            }
            BalloonKind.GOLDEN -> {
                combo += 1
                if (combo > maxCombo) maxCombo = combo
                feverMeter = (feverMeter + 1).coerceAtMost(FEVER_THRESHOLD)
                shooter.kunaiLeft += 1
                val pts = 30 * comboMultiplier(combo)
                shooter.score += pts
                screenShake = 0.45f
                floatingTexts += FloatingCombatText(
                    id = nextId++, text = "+$pts • +1 TIÊU!", x = balloon.x, y = balloon.y,
                    color = 0xFFFFD740.toInt(), ageSeconds = 0f,
                )
                events += GameSoundEvent.GOAL
            }
            BalloonKind.ARMORED -> {
                combo += 1
                if (combo > maxCombo) maxCombo = combo
                feverMeter = (feverMeter + 1).coerceAtMost(FEVER_THRESHOLD)
                val pts = 25 * comboMultiplier(combo)
                shooter.score += pts
                floatingTexts += FloatingCombatText(
                    id = nextId++, text = "PHÁ GIÁP +$pts!", x = balloon.x, y = balloon.y,
                    color = 0xFF80D8FF.toInt(), ageSeconds = 0f,
                )
                events += GameSoundEvent.EAT
            }
            BalloonKind.NORMAL -> {
                combo += 1
                if (combo > maxCombo) maxCombo = combo
                feverMeter = (feverMeter + 1).coerceAtMost(FEVER_THRESHOLD)
                val pts = 10 * comboMultiplier(combo)
                shooter.score += pts
                if (combo > 0 && combo % 4 == 0) {
                    shooter.kunaiLeft += 1
                    toastBanner = "COMBO x$combo! SÉT XUYÊN THẤU!"
                    toastUntilMs = now + 1_300L
                }
                floatingTexts += FloatingCombatText(
                    id = nextId++, text = if (combo >= 3) "+$pts (x$combo)" else "+$pts",
                    x = balloon.x, y = balloon.y, color = 0xFF00E676.toInt(), ageSeconds = 0f,
                )
                events += GameSoundEvent.EAT
            }
        }
    }

    /** Mở hộp quà Random của Quả Bóng Bí Ẩn (`?`): Cộng / Trừ / Sét / Cướp tiêu đối thủ (2P)! */
    private fun applyMysteryBalloonOutcome(
        shooter: PlayerSlot,
        opponent: PlayerSlot,
        ownerPlayer: Int,
        balloon: BalloonEntity,
        now: Long,
        events: MutableList<GameSoundEvent>,
    ) {
        val roll = random.nextInt(4)
        val (text, color, sound) = if (isTwoPlayerMode) {
            when (roll) {
                0 -> {
                    val stolen = minOf(opponent.kunaiLeft, 2)
                    opponent.kunaiLeft = (opponent.kunaiLeft - stolen).coerceAtLeast(0)
                    shooter.kunaiLeft += 2
                    Triple("P$ownerPlayer CƯỚP $stolen TIÊU!", 0xFFFFEA00.toInt(), GameSoundEvent.GOAL)
                }
                1 -> {
                    val stolenPts = minOf(opponent.score, 40)
                    opponent.score = (opponent.score - stolenPts).coerceAtLeast(0)
                    shooter.score += 40
                    Triple("P$ownerPlayer CƯỚP 40 ĐIỂM!", 0xFF00E5FF.toInt(), GameSoundEvent.GOAL)
                }
                2 -> {
                    shooter.kunaiLeft += 2
                    shooter.score += 20
                    Triple("QUÀ TẶNG P$ownerPlayer +2 TIÊU!", 0xFF00E676.toInt(), GameSoundEvent.EAT)
                }
                else -> {
                    shooter.kunaiLeft = (shooter.kunaiLeft - 2).coerceAtLeast(0)
                    screenShake = 0.65f
                    Triple("XUI RỒI P$ownerPlayer! -2 TIÊU!", 0xFFFF5252.toInt(), GameSoundEvent.BOMB)
                }
            }
        } else {
            when (roll) {
                0 -> {
                    shooter.kunaiLeft += 3
                    Triple("QUÀ KHỦNG +3 TIÊU!", 0xFF00E5FF.toInt(), GameSoundEvent.GOAL)
                }
                1 -> {
                    shooter.score += 60
                    Triple("SIÊU THƯỞNG +60đ!", 0xFFFFD740.toInt(), GameSoundEvent.GOAL)
                }
                2 -> {
                    feverMeter = FEVER_THRESHOLD
                    Triple("NẠP ĐẦY SÉT XUYÊN!", 0xFFE040FB.toInt(), GameSoundEvent.BLAST)
                }
                else -> {
                    shooter.kunaiLeft = (shooter.kunaiLeft - 1).coerceAtLeast(0)
                    screenShake = 0.6f
                    Triple("XUI RỒI! -1 TIÊU!", 0xFFFF5252.toInt(), GameSoundEvent.BOMB)
                }
            }
        }

        toastBanner = text
        toastUntilMs = now + 1_300L
        floatingTexts += FloatingCombatText(
            id = nextId++,
            text = text,
            x = balloon.x,
            y = balloon.y,
            color = color,
            ageSeconds = 0f,
            lifetimeSeconds = 1.05f,
        )
        events += sound
    }

    private fun launchKunai(
        slot: PlayerSlot,
        ninjaX: Float,
        ninjaY: Float,
        angleRad: Float,
        powerScale: Float,
        now: Long,
        events: MutableList<GameSoundEvent>,
    ) {
        if (slot.kunaiLeft <= 0) return
        slot.kunaiLeft -= 1
        shotsFiredStage += 1
        if (isTwoPlayerMode) {
            turnShotInFlight = true
        }

        val isPiercing = feverMeter >= FEVER_THRESHOLD
        if (isPiercing) {
            feverMeter = 0
            events += GameSoundEvent.BLAST
        } else {
            events += GameSoundEvent.HIT
        }

        slot.lastThrowMs = now
        slot.state = FighterAnimState.THROW
        slot.stateStartMs = now
        slot.throwAnimUntilMs = now + THROW_ANIM_MS

        val speed = KUNAI_BASE_SPEED * powerScale * if (isPiercing) 1.18f else 1f
        kunais += BalloonKunai(
            id = nextId++,
            ownerPlayer = slot.playerNumber,
            x = ninjaX + cos(angleRad) * 0.035f,
            y = ninjaY - 0.02f + sin(angleRad) * 0.035f,
            vx = cos(angleRad) * speed,
            vy = sin(angleRad) * speed,
            flightAngleDeg = Math.toDegrees(angleRad.toDouble()).toFloat(),
            isPiercing = isPiercing,
        )
    }

    private fun markHandAbsent(slot: PlayerSlot) {
        slot.wasHandVisible = false
        slot.tipHistory.clear()
        slot.visualTrail.clear()
        slot.currentSpeed = 0f
        slot.flickArmed = true
    }

    private fun buildActor(
        slot: PlayerSlot,
        x: Float,
        y: Float,
        now: Long,
        hasHand: Boolean,
        isMyTurn: Boolean = true,
    ): StationaryNinjaActor = StationaryNinjaActor(
        index = slot.playerNumber - 1,
        x = x,
        y = y,
        facingRight = slot.facingRight,
        animState = slot.state,
        animElapsedMs = (now - slot.stateStartMs).coerceAtLeast(0L),
        aimAngleRad = slot.aimAngleRad,
        hasHandTracking = hasHand,
        fingerTipX = slot.lastTipX,
        fingerTipY = slot.lastTipY,
        kunaiLeft = slot.kunaiLeft,
        score = slot.score,
        isMyTurn = isMyTurn,
    )

    private fun refreshIdleAfterThrow(slot: PlayerSlot, now: Long) {
        if (slot.state != FighterAnimState.IDLE && now >= slot.throwAnimUntilMs) {
            slot.state = FighterAnimState.IDLE
            slot.stateStartMs = now
        }
    }

    private fun updateVisualTimers(dt: Float) {
        val fIter = flickVisuals.listIterator()
        while (fIter.hasNext()) {
            val fv = fIter.next()
            val next = fv.copy(ageSeconds = fv.ageSeconds + dt)
            if (next.ageSeconds >= next.lifetimeSeconds) fIter.remove() else fIter.set(next)
        }
        val tIter = floatingTexts.listIterator()
        while (tIter.hasNext()) {
            val ft = tIter.next()
            val next = ft.copy(y = ft.y - dt * 0.14f, ageSeconds = ft.ageSeconds + dt)
            if (next.ageSeconds >= next.lifetimeSeconds) tIter.remove() else tIter.set(next)
        }
    }

    private fun computeStars(): Int {
        val acc = if (shotsFiredStage == 0) 100 else (shotsHitStage * 100) / shotsFiredStage
        return when {
            acc >= 80 && lives >= CarnivalHudSnapshot.MAX_LIVES -> 3
            acc >= 60 && lives >= 2 -> 2
            else -> 1
        }
    }

    private fun colorFor(kind: BalloonKind, idx: Int): Long = when (kind) {
        BalloonKind.BOMB -> 0xFF1F222E
        BalloonKind.REWARD -> 0xFF00BFA5
        BalloonKind.MYSTERY -> 0xFFD500F9
        BalloonKind.GOLDEN -> 0xFFFFCA28
        BalloonKind.ARMORED -> 0xFF78909C
        BalloonKind.NORMAL -> CARNIVAL_COLORS[idx % CARNIVAL_COLORS.size]
    }

    private fun comboMultiplier(combo: Int): Int = when {
        combo >= 8 -> 3
        combo >= 4 -> 2
        else -> 1
    }

    private data class HandFingerData(
        val mcpX: Float,
        val mcpY: Float,
        val tipX: Float,
        val tipY: Float,
        val gesture: GestureType,
    )

    private companion object {
        val CARNIVAL_COLORS = longArrayOf(0xFFE53935, 0xFF00ACC1, 0xFF8E24AA, 0xFF43A047, 0xFFFB8C00)
        const val WHEEL_Y_ASPECT = 0.62f
        const val STAGE_CLEAR_BONUS = 100
        const val FEVER_THRESHOLD = 4
        const val MAX_STUCK_KUNAIS = 8

        const val HAND_WARMUP_MS = 220L
        const val FLICK_WINDOW_MS = 170L
        const val TRAIL_WINDOW_MS = 260L
        const val MAX_TRAIL_POINTS = 14
        const val FLICK_MIN_DISTANCE = 0.095f
        const val FLICK_MIN_SPEED = 1.15f
        const val FLICK_MIN_UPWARD_DY = 0.045f
        const val FLICK_REARM_SPEED = 0.45f
        const val FLICK_COOLDOWN_MS = 480L

        const val THROW_ANIM_MS = 380L
        const val KUNAI_BASE_SPEED = 1.60f
        const val KUNAI_GRAVITY = 0.22f
        const val KUNAI_HIT_PADDING = 0.016f
    }
}
