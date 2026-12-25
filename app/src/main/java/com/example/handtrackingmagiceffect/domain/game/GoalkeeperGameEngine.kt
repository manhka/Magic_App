package com.example.handtrackingmagiceffect.domain.game

import com.example.handtrackingmagiceffect.domain.gesture.HandCoordinateMapper
import com.example.handtrackingmagiceffect.domain.gesture.HandLandmarkIndex
import com.example.handtrackingmagiceffect.domain.model.NormalizedPoint
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Loại cú sút bay về khung thành trong game **Bắt Gôn AR**. */
enum class ShotKind {
    /** Bóng thường: bắt dính +10đ x Combo. */
    NORMAL,
    /** Cú sút xoáy lửa (từ Màn 2+): bẻ cong quỹ đạo giữa không trung, bắt dính +20đ x Combo! */
    CURVE_FIRE,
    /** Bóng Vàng thưởng: bắt dính +30đ và hồi +1♥ tim! */
    GOLDEN,
    /** Bóng Bẫy Gai Đỏ (từ Màn 3+): PHẢI NÉ! Bắt nhầm bị nổ mất -1♥ tim, né thành công +15đ! */
    TRAP_BOMB,
}

/** Tư thế hiện tại của nhân vật Thủ Môn trong khung thành. */
enum class KeeperPose {
    IDLE,
    DIVING,
    RECOVERING,
}

/** Chu kỳ từng lượt sút Penalty khi chơi Thủ Môn vs Bot (hoặc 2P): Chọn góc -> (2P: Xác nhận & P2 gẩy tay sút) -> Cầu thủ chạy đà sút -> Bóng bay & Thủ môn bay -> Kết quả! */
enum class KeeperRoundPhase {
    /** Người chơi trỏ ngón tay chọn vị trí bay người trong khung thành (1P đếm ngược cố định; 2P bấm nút Xác Nhận để khóa kín góc!). */
    CHOOSING_DIVE,
    /** Chế độ 2P: P1 đã bấm Xác Nhận khóa kín góc bay -> tới lượt P2 đưa tay trước camera gẩy ngón tay hướng lên để sút! */
    WAITING_P2_KICK,
    /** Cầu thủ số 10 chạy đà lên chấm phạt đền và vung chân sút bóng! */
    STRIKER_RUNUP,
    /** Bóng bay về khung thành và Thủ môn bay người ra hướng đã chọn! */
    SHOT_IN_FLIGHT,
    /** Tạm nghỉ ngắn hiện kết quả Cản Phá / Lọt Lưới rồi vào lượt mới. */
    ROUND_RESULT,
}

/** Trạng thái nhân vật Thủ Môn bay người theo vị trí trỏ ngón tay. */
data class DivingKeeperActor(
    val x: Float = 0.50f,
    val y: Float = 0.44f,
    val targetX: Float = 0.50f,
    val targetY: Float = 0.44f,
    val pose: KeeperPose = KeeperPose.IDLE,
    val facingRight: Boolean = true,
    val diveTiltDeg: Float = 0f,
    val diveProgress: Float = 0f,
)

/** Trạng thái nhân vật Tiền Đạo số 10 chạy đà & vung chân sút ở chấm 11m. */
data class StrikerActorState(
    val x: Float = 0.43f,
    val y: Float = 0.87f,
    val isRunning: Boolean = false,
    val isKicking: Boolean = false,
    val facingRight: Boolean = true,
    val runProgress: Float = 0f,
)

/** Vòng sóng gợn tại điểm người chơi chọn hướng bay. */
data class DiveTapRipple(
    val id: Int,
    val x: Float,
    val y: Float,
    val ageSeconds: Float = 0f,
    val lifetimeSeconds: Float = 0.50f,
)

/** Quả bóng đang bay về khung thành với quỹ đạo parabol (sút bổng) hoặc lướt sát mặt cỏ (sút sệt). */
data class IncomingShot(
    val id: Int,
    val startX: Float,
    val startY: Float,
    val targetX: Float,
    val targetY: Float,
    val depth: Float,
    val speed: Float,
    val kind: ShotKind = ShotKind.NORMAL,
    val curveAmp: Float = 0f,
    val arcHeight: Float = 0.12f,
    /** `true` = cú **Sút sệt** lăn sát mặt cỏ vào góc thấp (bóng đổ dính sát quả bóng + vệt bụi sân!). */
    val isLowDriven: Boolean = false,
    val saved: Boolean = false,
) {
    /** Vị trí X thực tế trên màn hình (đã cộng độ xoáy ngang). */
    val x: Float
        get() = startX + (targetX - startX) * depth + sin(depth * Math.PI).toFloat() * curveAmp

    /** Vị trí Y trên mặt cỏ (dùng để vẽ bóng đổ dưới chân bóng -> tạo chiều sâu 3D rõ giữa sút sệt & sút bổng!). */
    val groundY: Float
        get() = startY + (targetY - startY) * depth

    /** Vị trí Y thực tế của quả bóng (trừ độ vồng `arcHeight` so với mặt cỏ). */
    val y: Float
        get() = groundY - sin(depth * Math.PI).toFloat() * arcHeight
}

/** Quả bóng đã bị thủ môn đấm/bắt bật ngược ra ngoài. */
data class DeflectedBall(
    val id: Int,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val kind: ShotKind,
    val ageSeconds: Float = 0f,
    val lifetimeSeconds: Float = 0.60f,
)

/** Vệt vuốt sút bóng (của Bot hoặc Người thứ 2). */
data class StrikerSwipeVisual(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val ageSeconds: Float = 0f,
    val lifetimeSeconds: Float = 0.45f,
)

/** Chữ nổi & vụ nổ tia lửa khi bắt dính / lọt lưới. */
data class SportsPopEvent(
    val x: Float,
    val y: Float,
    val colorHex: Long,
    val isBad: Boolean = false,
)

enum class SportsStagePhase {
    PLAYING,
    STAGE_CLEARED,
    GAME_OVER,
}

/** Snapshot HUD chuẩn cho cả 2 game Thể Thao (**Bắt Gôn** & **Đá Bóng**). */
data class SportsHudSnapshot(
    val isGoalkeeper: Boolean,
    val isTwoPlayer: Boolean = false,
    val activeTurnPlayer: Int = 1,
    val stageNumber: Int = 1,
    val stageTitle: String = "Màn 1 • Khởi Động",
    val score: Int = 0,
    val p2Score: Int = 0,
    val bestScore: Int = 0,
    val primaryCounter: Int = 0,
    val primaryTarget: Int = 6,
    val orbValue: Int = 5,
    val p2OrbValue: Int = 5,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val lives: Int = 5,
    val starsEarned: Int = 0,
    val phase: SportsStagePhase = SportsStagePhase.PLAYING,
    val toastBanner: String? = null,
    val resultSubtitle: String? = null,
)

/** Trạng thái đầy đủ của mini-game **Bắt Gôn AR (Trỏ Ngón Tay Chọn Góc -> Cầu Thủ Chạy Đà Sút -> Thủ Môn Bay)**. */
data class GoalkeeperState(
    val keeper: DivingKeeperActor = DivingKeeperActor(),
    val striker: StrikerActorState = StrikerActorState(),
    val roundPhase: KeeperRoundPhase = KeeperRoundPhase.CHOOSING_DIVE,
    val chooseSecondsLeft: Float = 0f,
    val hasSelectedDive: Boolean = false,
    val selectedDiveX: Float = 0.50f,
    val selectedDiveY: Float = 0.44f,
    val diveLocked: Boolean = false,
    val showSpotBall: Boolean = true,
    val shots: List<IncomingShot> = emptyList(),
    val deflectedBalls: List<DeflectedBall> = emptyList(),
    val tapRipples: List<DiveTapRipple> = emptyList(),
    val strikerSwipes: List<StrikerSwipeVisual> = emptyList(),
    val handTrail: List<Pair<Float, Float>> = emptyList(),
    val gloves: List<NormalizedPoint> = emptyList(),
    val floatingTexts: List<FloatingCombatText> = emptyList(),
    val popEvents: List<SportsPopEvent> = emptyList(),
    val saves: Int = 0,
    val stageSaves: Int = 0,
    val stageTarget: Int = 6,
    val stageNumber: Int = 1,
    val score: Int = 0,
    val p2Goals: Int = 0,
    val combo: Int = 0,
    val lives: Int = MAX_LIVES,
    val netRipple: Float = 0f,
    val screenShake: Float = 0f,
    val banner: String? = null,
    val isGameOver: Boolean = false,
    val hud: SportsHudSnapshot = SportsHudSnapshot(isGoalkeeper = true),
    val events: List<GameSoundEvent> = emptyList(),
) {
    fun toHud(): MiniGameHudSummary = MiniGameHudSummary(
        leftLabel = if (hud.isTwoPlayer) "THỦ MÔN" else "CỨU THUA",
        leftValue = "$saves",
        rightLabel = if (hud.isTwoPlayer) "TIỀN ĐẠO" else "MẠNG",
        rightValue = if (hud.isTwoPlayer) "$p2Goals" else "♥".repeat(lives.coerceAtLeast(0)),
        centerBanner = if (isGameOver) "HẾT LƯỢT! Tổng cứu thua: $saves" else banner ?: "Trỏ ngón tay chọn góc bay!",
        isGameOver = isGameOver,
        winnerBanner = hud.resultSubtitle,
    )

    companion object {
        const val MAX_LIVES = 5
    }
}

/**
 * Engine game **Bắt Gôn AR Theo Lượt Penalty Thực Tế**:
 * 1. **CHỌN GÓC BẮT (`CHOOSING_DIVE` — 3 giây):** Người chơi trỏ ngón tay vào vị trí bất kỳ trên khung thành
 *    để chọn hướng bay (giữ yên 0.75s là khóa góc ngay). Nếu hết giờ mà không trỏ -> Thủ môn **đứng yên ở giữa**!
 * 2. **CẦU THỦ CHẠY ĐÀ & SÚT (`STRIKER_RUNUP` — 0.65 giây):** Tiền đạo số 10 chạy đà từ phía sau lên chấm 11m
 *    rồi vung chân sút bóng!
 * 3. **BÓNG BAY & THỦ MÔN BAY NGƯỜI (`SHOT_IN_FLIGHT`):** Bóng bay mượt vào khung thành, Thủ môn tung người
 *    bay ra đúng vị trí đã chọn để cản phá!
 * - Hỗ trợ thêm chế độ **2P**: Người 1 trỏ tay chọn góc bắt, Người 2 gẩy ngón tay lên để chọn hướng sút!
 */
class GoalkeeperGameEngine(
    private val random: Random = Random(42),
) {
    private data class TipSample(val x: Float, val y: Float, val timestampMs: Long)
    private data class QueuedShotSpec(
        val targetX: Float,
        val targetY: Float,
        val speed: Float,
        val kind: ShotKind,
        val curveAmp: Float,
        val arcHeight: Float,
        val isLowDriven: Boolean = false,
    )

    private val activeShots = mutableListOf<IncomingShot>()
    private val deflectedBalls = mutableListOf<DeflectedBall>()
    private val tapRipples = mutableListOf<DiveTapRipple>()
    private val strikerSwipes = mutableListOf<StrikerSwipeVisual>()
    private val floatingTexts = mutableListOf<FloatingCombatText>()
    private val p2TipHistory = ArrayDeque<TipSample>(10)
    private val p2VisualHandTrail = ArrayDeque<TipSample>(14)
    private var roundStartedMs = 0L
    private var p2TurnStartedMs = 0L

    private var isTwoPlayerMode = false
    private var p2ShotsRemaining = TWO_PLAYER_SHOTS
    private var p2Goals = 0

    // Trạng thái chu kỳ lượt Penalty
    private var roundPhase = KeeperRoundPhase.CHOOSING_DIVE
    private var phaseTimer = CHOOSE_DURATION_SEC
    private var hasSelectedDive = false
    private var diveLocked = false
    private var stayStillThisRound = true
    private var selectedDiveX = KEEPER_HOME_X
    private var selectedDiveY = KEEPER_HOME_Y
    private var holdAnchorX = 0.5f
    private var holdAnchorY = 0.5f
    private var fistHoldSec = 0f
    private var queuedShot: QueuedShotSpec? = null
    private var diveTriggeredForShot = false

    // Chuyển động nhân vật Thủ Môn
    private var keeperX = KEEPER_HOME_X
    private var keeperY = KEEPER_HOME_Y
    private var diveStartX = KEEPER_HOME_X
    private var diveStartY = KEEPER_HOME_Y
    private var diveTargetX = KEEPER_HOME_X
    private var diveTargetY = KEEPER_HOME_Y
    private var keeperPose = KeeperPose.IDLE
    private var keeperFacingRight = true
    private var keeperDiveTiltDeg = 0f
    private var diveElapsed = 0f

    // Chuyển động nhân vật Tiền Đạo số 10 (đứng xa -> chạy đà lên chấm 11m -> vung chân sút!)
    private var strikerX = 0.42f
    private var strikerY = STRIKER_START_Y
    private var strikerKickTimer = 0f
    private var strikerFacingRight = true

    private var nextId = 1
    private var stageNumber = 1
    private var stageTitle = "Màn 1 • Khởi Động"
    private var stageTarget = 6
    private var stageSaves = 0

    private var saves = 0
    private var score = 0
    private var bestScore = 0
    private var combo = 0
    private var maxCombo = 0
    private var lives = GoalkeeperState.MAX_LIVES
    private var phase = SportsStagePhase.PLAYING
    private var starsEarned = 0
    private var failReason: String? = null

    private var lastTimestampMs = 0L
    private var netRipple = 0f
    private var screenShake = 0f
    private var banner: String? = null
    private var bannerUntilMs = 0L

    fun setTwoPlayerMode(twoPlayer: Boolean) {
        if (isTwoPlayerMode != twoPlayer) {
            isTwoPlayerMode = twoPlayer
            reset()
        }
    }

    /** API chọn hướng bay trực tiếp: trỏ 1 cái là khóa góc bắt luôn (1P -> Bot chạy đà; 2P -> ẩn góc & chờ P2 vuốt sút!). */
    fun enqueueKeeperDive(normX: Float, normY: Float) {
        if (phase != SportsStagePhase.PLAYING) return
        val cx = normX.coerceIn(0.24f, 0.76f)
        val cy = normY.coerceIn(0.24f, 0.43f)
        selectedDiveX = cx
        selectedDiveY = cy
        hasSelectedDive = true
        stayStillThisRound = hypot(cx - KEEPER_HOME_X, cy - KEEPER_HOME_Y) < CENTER_STAY_RADIUS
        diveLocked = true
        tapRipples += DiveTapRipple(nextId++, cx, cy)
        if (roundPhase == KeeperRoundPhase.CHOOSING_DIVE) {
            if (isTwoPlayerMode) {
                lockP1CornerForTwoPlayer(lastTimestampMs)
            } else {
                beginStrikerRunup(lastTimestampMs)
            }
        } else if (roundPhase == KeeperRoundPhase.SHOT_IN_FLIGHT) {
            triggerKeeperDive(cx, cy)
        }
    }

    private fun lockP1CornerForTwoPlayer(now: Long) {
        diveLocked = true
        p2TipHistory.clear()
        p2VisualHandTrail.clear()
        p2TurnStartedMs = now
        roundPhase = KeeperRoundPhase.WAITING_P2_KICK
        banner = "ĐÃ KHÓA GÓC BẮT! TỚI LƯỢT P2 GẨY TAY SÚT!"
        bannerUntilMs = now + 1_500L
    }

    /** API nhận hướng sút từ người thứ 2 (kéo xuống = sút sệt, kéo lên = sút bổng). */
    fun enqueueStrikerSwipe(startX: Float, startY: Float, endX: Float, endY: Float) {
        if (phase != SportsStagePhase.PLAYING) return
        val dy = endY - startY
        val dist = hypot(endX - startX, dy)
        if (dist < 0.05f || abs(dy) < 0.02f) return
        if ((roundPhase == KeeperRoundPhase.WAITING_P2_KICK || roundPhase == KeeperRoundPhase.CHOOSING_DIVE) && p2ShotsRemaining > 0) {
            p2ShotsRemaining -= 1
            queuedShot = buildShotFromVector(endX - startX, dy, dist)
            strikerSwipes += StrikerSwipeVisual(startX, startY, endX, endY)
            beginStrikerRunup(lastTimestampMs)
        }
    }

    fun advanceToNextStage() {
        stageNumber += 1
        setupStage(stageNumber)
    }

    fun retryCurrentStage() {
        lives = GoalkeeperState.MAX_LIVES
        setupStage(stageNumber)
    }

    fun reset() {
        saves = 0
        p2Goals = 0
        score = 0
        combo = 0
        maxCombo = 0
        lives = GoalkeeperState.MAX_LIVES
        stageNumber = 1
        setupStage(1)
    }

    private fun setupStage(stage: Int) {
        activeShots.clear()
        deflectedBalls.clear()
        tapRipples.clear()
        strikerSwipes.clear()
        floatingTexts.clear()
        p2TipHistory.clear()
        p2VisualHandTrail.clear()
        stageSaves = 0
        p2ShotsRemaining = TWO_PLAYER_SHOTS
        p2Goals = 0
        phase = SportsStagePhase.PLAYING
        starsEarned = 0
        failReason = null
        netRipple = 0f
        screenShake = 0f
        startNextPenaltyRound()

        stageTitle = when {
            isTwoPlayerMode -> "2P • P1 Trỏ Góc Bắt vs P2 Gẩy Tay Sút!"
            stage == 1 -> "Màn 1 • Bot Sút Phạt"
            stage == 2 -> "Màn 2 • Bot Sút Xoáy Lửa"
            stage == 3 -> "Màn 3 • Bóng Bẫy Gai Đỏ"
            else -> "Màn $stage • Siêu Cúp Thủ Môn"
        }
        stageTarget = when {
            isTwoPlayerMode -> TWO_PLAYER_SHOTS
            stage == 1 -> 6
            stage == 2 -> 8
            stage == 3 -> 10
            else -> 10 + (stage - 3) * 2
        }
        banner = stageTitle
        bannerUntilMs = lastTimestampMs + 1_400L
    }

    private fun startNextPenaltyRound() {
        activeShots.clear()
        resetKeeperToHome()
        roundPhase = KeeperRoundPhase.CHOOSING_DIVE
        phaseTimer = CHOOSE_DURATION_SEC
        hasSelectedDive = false
        diveLocked = false
        stayStillThisRound = true
        selectedDiveX = KEEPER_HOME_X
        selectedDiveY = KEEPER_HOME_Y
        fistHoldSec = 0f
        queuedShot = null
        diveTriggeredForShot = false
        roundStartedMs = lastTimestampMs
        p2TipHistory.clear()
        p2VisualHandTrail.clear()
        strikerX = 0.42f
        strikerY = STRIKER_START_Y
        strikerKickTimer = 0f
        strikerFacingRight = true
    }

    private fun beginStrikerRunup(now: Long) {
        if (queuedShot == null) {
            queuedShot = buildBotShotSpec(stageNumber)
        }
        val spec = queuedShot!!
        strikerFacingRight = spec.targetX >= 0.48f
        strikerX = if (strikerFacingRight) 0.42f else 0.58f
        strikerY = STRIKER_START_Y
        roundPhase = KeeperRoundPhase.STRIKER_RUNUP
        phaseTimer = RUNUP_DURATION_SEC
        banner = when {
            isTwoPlayerMode -> "P2 CHẠY ĐÀ SÚT!"
            stayStillThisRound -> "ĐỨNG YÊN BẮT GIỮA! BOT CHẠY ĐÀ..."
            else -> "BOT CHẠY ĐÀ SÚT!"
        }
        bannerUntilMs = now + 900L
    }

    fun update(snapshot: TrackingSnapshot): GoalkeeperState {
        val now = snapshot.timestampMs
        val dt = if (lastTimestampMs == 0L) 0.016f else ((now - lastTimestampMs) / 1000f).coerceIn(0.004f, 0.08f)
        lastTimestampMs = now

        val events = mutableListOf<GameSoundEvent>()
        val popEvents = mutableListOf<SportsPopEvent>()
        netRipple = (netRipple - dt * 2.5f).coerceAtLeast(0f)
        screenShake = (screenShake - dt * 4.5f).coerceAtLeast(0f)

        // Ánh xạ tọa độ đầu ngón trỏ & lòng bàn tay từ camera
        val mappedTips = snapshot.hands.mapNotNull { hand ->
            if (hand.landmarks.size < 21) return@mapNotNull null
            val tip = hand.landmarks[HandLandmarkIndex.INDEX_TIP]
            NormalizedPoint(if (snapshot.isFrontCamera) 1f - tip.x else tip.x, tip.y)
        }.sortedBy { it.x }

        val gloves = snapshot.hands.mapNotNull { hand ->
            if (hand.landmarks.size < 21) return@mapNotNull null
            val c = HandCoordinateMapper.palmCenter(hand.landmarks)
            NormalizedPoint(if (snapshot.isFrontCamera) 1f - c.x else c.x, c.y)
        }

        if (phase != SportsStagePhase.PLAYING) {
            updateVisualTimers(dt)
            return buildState(gloves, popEvents, events)
        }

        // Cập nhật chuyển động Thủ môn
        updateKeeperMotion(dt)

        when (roundPhase) {
            KeeperRoundPhase.CHOOSING_DIVE -> {
                // Rê bàn tay mở để di chuyển tâm ngắm chọn góc trên khung thành -> NẮM BÀN TAY VÀO là khóa ngay góc bắt đó!
                // Dùng tâm lòng bàn tay (palmCenter) để khi chuyển từ xòe sang nắm, vị trí góc bắt KHÔNG bị nhảy lệch!
                val canAcceptKeeper = !isTwoPlayerMode || roundStartedMs == 0L || (now - roundStartedMs >= ROUND_WARMUP_MS)
                val primaryHand = snapshot.hands.firstOrNull { it.landmarks.size >= 21 }
                if (canAcceptKeeper && primaryHand != null) {
                    val palm = HandCoordinateMapper.palmCenter(primaryHand.landmarks)
                    val px = if (snapshot.isFrontCamera) 1f - palm.x else palm.x
                    val py = palm.y
                    if (py in 0.08f..0.78f) {
                        val tx = px.coerceIn(0.24f, 0.76f)
                        val ty = py.coerceIn(0.24f, 0.43f)
                        selectedDiveX = tx
                        selectedDiveY = ty
                        hasSelectedDive = true

                        if (isClosedFist(primaryHand.landmarks)) {
                            fistHoldSec += dt
                            if (fistHoldSec >= FIST_LOCK_SEC) {
                                stayStillThisRound = hypot(tx - KEEPER_HOME_X, ty - KEEPER_HOME_Y) < CENTER_STAY_RADIUS
                                diveLocked = true
                                tapRipples += DiveTapRipple(nextId++, tx, ty)
                                events += GameSoundEvent.HIT
                                if (isTwoPlayerMode) {
                                    lockP1CornerForTwoPlayer(now)
                                } else {
                                    beginStrikerRunup(now)
                                }
                            }
                        } else {
                            fistHoldSec = 0f
                        }
                    } else {
                        fistHoldSec = 0f
                    }
                } else {
                    fistHoldSec = 0f
                }

                // Đếm ngược chọn hướng (chỉ ở 1P vs Bot: hết 3 giây mà không nắm tay chọn góc -> Thủ môn đứng yên ở giữa!)
                if (!isTwoPlayerMode && roundPhase == KeeperRoundPhase.CHOOSING_DIVE) {
                    phaseTimer = (phaseTimer - dt).coerceAtLeast(0f)
                    if (phaseTimer <= 0f) {
                        stayStillThisRound = true
                        hasSelectedDive = false
                        selectedDiveX = KEEPER_HOME_X
                        selectedDiveY = KEEPER_HOME_Y
                        beginStrikerRunup(now)
                    }
                }
            }

            KeeperRoundPhase.WAITING_P2_KICK -> {
                // Chế độ 2P: P1 vừa trỏ khóa kín góc bay -> tới lượt P2 gẩy ngón tay hướng lên trước camera để sút!
                val p2Tip = mappedTips.firstOrNull()
                if (p2Tip != null && p2ShotsRemaining > 0) {
                    val sample = TipSample(p2Tip.x, p2Tip.y, now)
                    val lastV = p2VisualHandTrail.lastOrNull()
                    if (lastV == null || hypot(p2Tip.x - lastV.x, p2Tip.y - lastV.y) >= 0.008f) {
                        if (p2VisualHandTrail.size >= 14) p2VisualHandTrail.removeFirst()
                        p2VisualHandTrail.addLast(sample)
                    }
                    while (p2VisualHandTrail.size > 1 && now - p2VisualHandTrail.first().timestampMs > 240L) {
                        p2VisualHandTrail.removeFirst()
                    }

                    // Chờ 450ms sau khi P1 vừa trỏ khóa góc để tay P1 rút ra không bị nhận nhầm thành cú sút của P2!
                    if (now - p2TurnStartedMs >= P2_TURN_GRACE_MS) {
                        p2TipHistory.addLast(sample)
                        while (p2TipHistory.size > 1 && now - p2TipHistory.first().timestampMs > 170L) {
                            p2TipHistory.removeFirst()
                        }
                        if (p2TipHistory.size >= 2) {
                            val oldest = p2TipHistory.first()
                            val newest = p2TipHistory.last()
                            val dx = newest.x - oldest.x
                            val dy = newest.y - oldest.y
                            val dist = hypot(dx, dy)
                            val spd = dist / ((newest.timestampMs - oldest.timestampMs) / 1000f).coerceAtLeast(0.02f)
                            // Kéo xuống (dy > 0) = SÚT SỆT • Kéo lên (dy < 0) = SÚT BỔNG!
                            if (dist >= 0.085f && spd >= 0.95f && abs(dy) >= 0.040f) {
                                p2ShotsRemaining -= 1
                                queuedShot = buildShotFromVector(dx, dy, dist)
                                strikerSwipes += StrikerSwipeVisual(oldest.x, oldest.y, newest.x, newest.y)
                                p2TipHistory.clear()
                                p2VisualHandTrail.clear()
                                events += GameSoundEvent.HIT
                                beginStrikerRunup(now)
                            }
                        }
                    }
                } else {
                    p2TipHistory.clear()
                    p2VisualHandTrail.clear()
                }
            }

            KeeperRoundPhase.STRIKER_RUNUP -> {
                // Hiệu ứng Tiền Đạo số 10 chạy đà tiến sát lên quả bóng rồi vung chân sút!
                phaseTimer = (phaseTimer - dt).coerceAtLeast(0f)
                val p = (1f - phaseTimer / RUNUP_DURATION_SEC).coerceIn(0f, 1f)
                strikerY = STRIKER_START_Y + (STRIKER_KICK_Y - STRIKER_START_Y) * p
                if (phaseTimer <= 0f) {
                    // Vung chân sút & phóng bóng!
                    val spec = queuedShot ?: buildBotShotSpec(stageNumber)
                    strikerKickTimer = STRIKER_KICK_SEC
                    popEvents += SportsPopEvent(0.50f, SPOT_Y, 0xFFFFD54F, isBad = false)
                    val swipeEndX = 0.50f + (spec.targetX - 0.50f) * 0.45f
                    strikerSwipes += StrikerSwipeVisual(0.50f, SPOT_Y, swipeEndX, 0.64f)
                    activeShots += IncomingShot(
                        id = nextId++,
                        startX = 0.50f,
                        startY = SPOT_Y,
                        targetX = spec.targetX,
                        targetY = spec.targetY,
                        depth = 0.05f,
                        speed = spec.speed,
                        kind = spec.kind,
                        curveAmp = spec.curveAmp,
                        arcHeight = spec.arcHeight,
                        isLowDriven = spec.isLowDriven,
                    )
                    if (spec.isLowDriven) {
                        banner = if (isTwoPlayerMode) "P2 SÚT SỆT!" else "BOT SÚT SỆT!"
                        bannerUntilMs = now + 900L
                    }
                    diveTriggeredForShot = false
                    roundPhase = KeeperRoundPhase.SHOT_IN_FLIGHT
                    events += GameSoundEvent.HIT
                }
            }

            KeeperRoundPhase.SHOT_IN_FLIGHT -> {
                // Ngay khi bóng vừa rời chân sút -> Thủ môn bay người ra đúng hướng đã nắm tay (nếu không chọn thì đứng yên!)
                val leadShot = activeShots.firstOrNull()
                if (!diveTriggeredForShot && leadShot != null && leadShot.depth >= 0.18f) {
                    diveTriggeredForShot = true
                    if (!stayStillThisRound) {
                        triggerKeeperDive(selectedDiveX, selectedDiveY)
                    }
                }

                val iterator = activeShots.listIterator()
                while (iterator.hasNext()) {
                    val shot = iterator.next()
                    val updated = shot.copy(depth = shot.depth + shot.speed * dt)

                    val catchRadius = if (keeperPose == KeeperPose.DIVING) KEEPER_DIVE_REACH else KEEPER_IDLE_REACH
                    val caughtByKeeper = updated.depth >= CATCHABLE_MIN_DEPTH &&
                        hypot(keeperX - updated.x, keeperY - updated.y) <= catchRadius
                    // Ở 2P không tính tay P2 (vừa vuốt sút) bắt bóng hộ P1; chỉ tính nhân vật Thủ môn!
                    val caughtByHand = !isTwoPlayerMode && updated.depth >= CATCHABLE_MIN_DEPTH && gloves.any { g ->
                        hypot(g.x - updated.x, g.y - updated.y) <= GLOVE_CATCH_RADIUS
                    }

                    if (caughtByKeeper || caughtByHand) {
                        if (updated.kind == ShotKind.TRAP_BOMB) {
                            lives = (lives - 1).coerceAtLeast(0)
                            combo = 0
                            screenShake = 1.0f
                            banner = "TRÚNG BẪY! -1♥"
                            bannerUntilMs = now + 1_000L
                            popEvents += SportsPopEvent(updated.x, updated.y, 0xFFFF1744, isBad = true)
                            floatingTexts += FloatingCombatText(nextId++, "BÙM! -1♥", updated.x, updated.y, 0xFFFF1744.toInt(), 0f)
                            events += GameSoundEvent.BOMB
                        } else {
                            saves += 1
                            stageSaves += 1
                            combo += 1
                            if (combo > maxCombo) maxCombo = combo
                            val basePts = when (updated.kind) {
                                ShotKind.GOLDEN -> 30
                                ShotKind.CURVE_FIRE -> 20
                                else -> if (keeperPose == KeeperPose.DIVING) 20 else 15
                            }
                            val pts = basePts * comboMultiplier(combo)
                            score += pts
                            if (score > bestScore) bestScore = score
                            if (updated.kind == ShotKind.GOLDEN && lives < GoalkeeperState.MAX_LIVES) lives += 1
                            screenShake = 0.42f

                            val label = when {
                                isTwoPlayerMode -> "THỦ MÔN CẢN PHÁ!"
                                updated.kind == ShotKind.GOLDEN -> "+$pts • +1♥!"
                                keeperPose == KeeperPose.DIVING -> "BAY BẮT ĐỈNH! +$pts"
                                else -> "BẮT DÍNH +$pts!"
                            }
                            banner = label
                            bannerUntilMs = now + 1_000L
                            val popColor = when (updated.kind) {
                                ShotKind.GOLDEN -> 0xFFFFD54F
                                ShotKind.CURVE_FIRE -> 0xFFFF6D2D
                                else -> 0xFF00E676
                            }
                            popEvents += SportsPopEvent(updated.x, updated.y, popColor, isBad = false)
                            floatingTexts += FloatingCombatText(nextId++, label, updated.x, updated.y - 0.04f, popColor.toInt(), 0f)

                            val bounceVx = (if (updated.x < 0.5f) -0.90f else 0.90f)
                            deflectedBalls += DeflectedBall(nextId++, updated.x, updated.y, bounceVx, -0.70f, updated.kind)
                            events += if (updated.kind == ShotKind.GOLDEN) GameSoundEvent.GOAL else GameSoundEvent.SAVE
                        }
                        iterator.remove()
                    } else if (updated.depth >= 1.0f) {
                        if (updated.kind == ShotKind.TRAP_BOMB) {
                            score += 15
                            if (score > bestScore) bestScore = score
                            floatingTexts += FloatingCombatText(nextId++, "NÉ CHUẨN +15", updated.x, updated.y, 0xFF00E5FF.toInt(), 0f)
                        } else {
                            if (isTwoPlayerMode) {
                                p2Goals += 1
                                banner = "TIỀN ĐẠO VÀOOO! ($p2Goals)"
                                floatingTexts += FloatingCombatText(nextId++, "VÀOOO!!", updated.x, updated.y, 0xFFFFEA00.toInt(), 0f)
                                events += GameSoundEvent.GOAL
                            } else {
                                lives = (lives - 1).coerceAtLeast(0)
                                banner = "LỌT LƯỚI! -1♥"
                                floatingTexts += FloatingCombatText(nextId++, "LỌT LƯỚI -1♥", updated.x, updated.y, 0xFFFF2E63.toInt(), 0f)
                                events += GameSoundEvent.BOMB
                            }
                            combo = 0
                            netRipple = 1.0f
                            screenShake = 0.72f
                            bannerUntilMs = now + 1_000L
                            popEvents += SportsPopEvent(updated.x, updated.y, 0xFFFF2E63, isBad = true)
                        }
                        iterator.remove()
                    } else {
                        iterator.set(updated)
                    }
                }

                if (activeShots.isEmpty()) {
                    roundPhase = KeeperRoundPhase.ROUND_RESULT
                    phaseTimer = ROUND_RESULT_SEC
                }
            }

            KeeperRoundPhase.ROUND_RESULT -> {
                phaseTimer = (phaseTimer - dt).coerceAtLeast(0f)
                if (phaseTimer <= 0f) {
                    checkStageEnd(events)
                    if (phase == SportsStagePhase.PLAYING) {
                        startNextPenaltyRound()
                    }
                }
            }
        }

        if (now > bannerUntilMs) banner = null
        updateVisualTimers(dt)

        return buildState(gloves, popEvents, events)
    }

    private fun checkStageEnd(events: MutableList<GameSoundEvent>) {
        if (isTwoPlayerMode) {
            if (p2ShotsRemaining <= 0) {
                phase = SportsStagePhase.STAGE_CLEARED
                starsEarned = 3
                failReason = when {
                    saves > p2Goals -> "THỦ MÔN THẮNG ($saves cản phá - $p2Goals bàn)!"
                    p2Goals > saves -> "TIỀN ĐẠO THẮNG ($p2Goals bàn - $saves cản phá)!"
                    else -> "HÒA KỊCH TÍNH ($saves - $p2Goals)!"
                }
                events += GameSoundEvent.GOAL
            }
        } else {
            if (lives <= 0) {
                phase = SportsStagePhase.GAME_OVER
                failReason = "ĐỂ LỌT LƯỚI QUÁ NHIỀU!"
                events += GameSoundEvent.KO
            } else if (stageSaves >= stageTarget) {
                phase = SportsStagePhase.STAGE_CLEARED
                score += 80 + lives * 20
                if (score > bestScore) bestScore = score
                starsEarned = when {
                    lives >= GoalkeeperState.MAX_LIVES -> 3
                    lives >= 3 -> 2
                    else -> 1
                }
                events += GameSoundEvent.GOAL
            }
        }
    }

    private fun triggerKeeperDive(tx: Float, ty: Float) {
        diveStartX = keeperX
        diveStartY = keeperY
        diveTargetX = tx
        diveTargetY = ty
        keeperFacingRight = tx >= keeperX
        keeperDiveTiltDeg = ((ty - 0.42f) * 50f).coerceIn(-22f, 22f)
        keeperPose = KeeperPose.DIVING
        diveElapsed = 0f
    }

    private fun updateKeeperMotion(dt: Float) {
        when (keeperPose) {
            KeeperPose.IDLE -> {
                keeperX += (KEEPER_HOME_X - keeperX) * (dt * 7f).coerceAtMost(1f)
                keeperY += (KEEPER_HOME_Y - keeperY) * (dt * 7f).coerceAtMost(1f)
                keeperDiveTiltDeg = 0f
            }
            KeeperPose.DIVING -> {
                diveElapsed += dt
                val launchT = (diveElapsed / DIVE_LAUNCH_SEC).coerceIn(0f, 1f)
                val eased = 1f - (1f - launchT) * (1f - launchT) * (1f - launchT)
                keeperX = diveStartX + (diveTargetX - diveStartX) * eased
                keeperY = diveStartY + (diveTargetY - diveStartY) * eased - sin(launchT * PI).toFloat() * 0.062f
                if (diveElapsed >= DIVE_LAUNCH_SEC + DIVE_HOLD_SEC) {
                    keeperPose = KeeperPose.RECOVERING
                    diveElapsed = 0f
                }
            }
            KeeperPose.RECOVERING -> {
                diveElapsed += dt
                val t = (diveElapsed / DIVE_RECOVER_SEC).coerceIn(0f, 1f)
                keeperX += (KEEPER_HOME_X - keeperX) * (dt * 8f).coerceAtMost(1f)
                keeperY += (KEEPER_HOME_Y - keeperY) * (dt * 8f).coerceAtMost(1f)
                keeperDiveTiltDeg *= (1f - t)
                if (t >= 1f || hypot(keeperX - KEEPER_HOME_X, keeperY - KEEPER_HOME_Y) < 0.018f) {
                    resetKeeperToHome()
                }
            }
        }
    }

    private fun resetKeeperToHome() {
        keeperX = KEEPER_HOME_X
        keeperY = KEEPER_HOME_Y
        diveStartX = KEEPER_HOME_X
        diveStartY = KEEPER_HOME_Y
        diveTargetX = KEEPER_HOME_X
        diveTargetY = KEEPER_HOME_Y
        keeperPose = KeeperPose.IDLE
        keeperDiveTiltDeg = 0f
        diveElapsed = 0f
    }

    private fun buildShotFromVector(dx: Float, dy: Float, dist: Float): QueuedShotSpec {
        // Kéo đầu ngón tay XUỐNG (dy > 0) -> SÚT SỆT qua vạch vôi vào đáy lưới!
        // Kéo đầu ngón tay LÊN (dy < 0) -> SÚT BỔNG qua vạch vôi lên góc cao!
        // Hướng trái/phải bám chính xác theo góc nghiêng (dx / |dy|) của đầu ngón tay vuốt!
        val isLowDriven = dy > 0f
        val slopeX = (dx / abs(dy).coerceAtLeast(0.035f)).coerceIn(-1.15f, 1.15f)
        val targetX = (0.50f + slopeX * 0.24f).coerceIn(0.24f, 0.76f)
        // Đích cuối nằm hẳn PHÍA SAU vạch vôi (0.435) bên trong khung thành -> bóng phải qua vạch vôi mới tính vào!
        val targetY = if (isLowDriven) {
            (0.385f + random.nextFloat() * 0.025f).coerceIn(0.38f, 0.415f)
        } else {
            val angle = atan2(dy.toDouble(), dx.toDouble())
            (0.36f + sin(angle).toFloat() * 0.11f).coerceIn(0.24f, 0.34f)
        }
        val speed = (0.96f + dist * 0.42f).coerceIn(0.96f, 1.24f)
        val curve = if (isLowDriven) 0f else (dx * 0.14f).coerceIn(-0.07f, 0.07f)
        return QueuedShotSpec(
            targetX = targetX,
            targetY = targetY,
            speed = speed,
            kind = if (!isLowDriven && abs(curve) > 0.055f) ShotKind.CURVE_FIRE else ShotKind.NORMAL,
            curveAmp = curve,
            arcHeight = if (isLowDriven) 0.008f else 0.125f,
            isLowDriven = isLowDriven,
        )
    }

    private fun buildBotShotSpec(stage: Int): QueuedShotSpec {
        val targetX = 0.26f + random.nextFloat() * 0.48f
        val isLowDriven = random.nextFloat() < 0.38f
        // Đích sút sệt (0.385..0.415) nằm hẳn phía sau vạch vôi (0.435) bên trong lưới!
        val targetY = if (isLowDriven) {
            0.385f + random.nextFloat() * 0.03f
        } else {
            0.25f + random.nextFloat() * 0.12f
        }
        val roll = random.nextFloat()
        val kind = when {
            stage >= 3 && roll < 0.16f -> ShotKind.TRAP_BOMB
            roll > 0.88f -> ShotKind.GOLDEN
            stage >= 2 && roll < 0.48f -> ShotKind.CURVE_FIRE
            else -> ShotKind.NORMAL
        }
        // Tốc độ bóng đủ căng (bay ~0.78-0.98s) để bóng luôn nhanh hơn pha đổ người của thủ môn!
        val baseSpeed = (0.94f + (stage - 1) * 0.08f + stageSaves * 0.012f).coerceAtMost(1.24f)
        val speed = when {
            isLowDriven -> (baseSpeed * 1.08f).coerceAtMost(1.28f)
            kind == ShotKind.CURVE_FIRE -> (baseSpeed * 1.05f).coerceAtMost(1.26f)
            kind == ShotKind.GOLDEN -> baseSpeed * 0.94f
            else -> baseSpeed
        }
        val curveAmp = when {
            isLowDriven -> (random.nextFloat() - 0.5f) * 0.03f
            kind == ShotKind.CURVE_FIRE -> (if (random.nextBoolean()) 1f else -1f) * (0.12f + random.nextFloat() * 0.05f)
            kind == ShotKind.NORMAL -> if (stage >= 2) (random.nextFloat() - 0.5f) * 0.06f else 0f
            else -> 0f
        }
        return QueuedShotSpec(
            targetX = targetX,
            targetY = targetY,
            speed = speed,
            kind = kind,
            curveAmp = curveAmp,
            arcHeight = if (isLowDriven) 0.008f else (0.11f + random.nextFloat() * 0.05f),
            isLowDriven = isLowDriven,
        )
    }

    private fun updateVisualTimers(dt: Float) {
        strikerKickTimer = (strikerKickTimer - dt).coerceAtLeast(0f)
        val dIter = deflectedBalls.listIterator()
        while (dIter.hasNext()) {
            val d = dIter.next()
            val next = d.copy(x = d.x + d.vx * dt, y = d.y + d.vy * dt, vy = d.vy + 2.2f * dt, ageSeconds = d.ageSeconds + dt)
            if (next.ageSeconds >= next.lifetimeSeconds) dIter.remove() else dIter.set(next)
        }
        val rIter = tapRipples.listIterator()
        while (rIter.hasNext()) {
            val r = rIter.next()
            val next = r.copy(ageSeconds = r.ageSeconds + dt)
            if (next.ageSeconds >= next.lifetimeSeconds) rIter.remove() else rIter.set(next)
        }
        val sIter = strikerSwipes.listIterator()
        while (sIter.hasNext()) {
            val s = sIter.next()
            val next = s.copy(ageSeconds = s.ageSeconds + dt)
            if (next.ageSeconds >= next.lifetimeSeconds) sIter.remove() else sIter.set(next)
        }
        val tIter = floatingTexts.listIterator()
        while (tIter.hasNext()) {
            val ft = tIter.next()
            val next = ft.copy(y = ft.y - dt * 0.14f, ageSeconds = ft.ageSeconds + dt)
            if (next.ageSeconds >= next.lifetimeSeconds) tIter.remove() else tIter.set(next)
        }
    }

    private fun buildState(
        gloves: List<NormalizedPoint>,
        popEvents: List<SportsPopEvent>,
        events: List<GameSoundEvent>,
    ): GoalkeeperState {
        val activeToast = when {
            banner != null -> banner
            roundPhase == KeeperRoundPhase.CHOOSING_DIVE && !isTwoPlayerMode -> {
                val sec = ceil(phaseTimer.toDouble()).toInt().coerceAtLeast(1)
                "RÊ TAY & NẮM LẠI ĐỂ KHÓA GÓC (${sec}s)"
            }
            roundPhase == KeeperRoundPhase.CHOOSING_DIVE && isTwoPlayerMode -> "LƯỢT P1 • RÊ TAY & NẮM LẠI ĐỂ KHÓA GÓC!"
            roundPhase == KeeperRoundPhase.WAITING_P2_KICK -> "LƯỢT P2 • KÉO XUỐNG SÚT SỆT • KÉO LÊN SÚT BỔNG!"
            else -> null
        }

        val activePlayer = if (isTwoPlayerMode && (roundPhase == KeeperRoundPhase.WAITING_P2_KICK || roundPhase == KeeperRoundPhase.STRIKER_RUNUP)) 2 else 1

        return GoalkeeperState(
            keeper = DivingKeeperActor(
                x = keeperX,
                y = keeperY,
                targetX = diveTargetX,
                targetY = diveTargetY,
                pose = keeperPose,
                facingRight = keeperFacingRight,
                diveTiltDeg = keeperDiveTiltDeg,
                diveProgress = if (keeperPose == KeeperPose.DIVING) (diveElapsed / DIVE_LAUNCH_SEC).coerceIn(0f, 1f) else 0f,
            ),
            striker = StrikerActorState(
                x = strikerX,
                y = strikerY,
                isRunning = roundPhase == KeeperRoundPhase.STRIKER_RUNUP,
                isKicking = strikerKickTimer > 0f,
                facingRight = strikerFacingRight,
                runProgress = if (roundPhase == KeeperRoundPhase.STRIKER_RUNUP) (1f - phaseTimer / RUNUP_DURATION_SEC).coerceIn(0f, 1f) else 0f,
            ),
            roundPhase = roundPhase,
            chooseSecondsLeft = if (roundPhase == KeeperRoundPhase.CHOOSING_DIVE) phaseTimer else 0f,
            hasSelectedDive = hasSelectedDive,
            selectedDiveX = selectedDiveX,
            selectedDiveY = selectedDiveY,
            diveLocked = diveLocked,
            showSpotBall = roundPhase == KeeperRoundPhase.CHOOSING_DIVE ||
                roundPhase == KeeperRoundPhase.WAITING_P2_KICK ||
                roundPhase == KeeperRoundPhase.STRIKER_RUNUP,
            shots = activeShots.toList(),
            deflectedBalls = deflectedBalls.toList(),
            tapRipples = tapRipples.toList(),
            strikerSwipes = strikerSwipes.toList(),
            handTrail = p2VisualHandTrail.map { it.x to it.y },
            gloves = gloves,
            floatingTexts = floatingTexts.toList(),
            popEvents = popEvents,
            saves = saves,
            stageSaves = stageSaves,
            stageTarget = stageTarget,
            stageNumber = stageNumber,
            score = score,
            p2Goals = p2Goals,
            combo = combo,
            lives = lives,
            netRipple = netRipple,
            screenShake = screenShake,
            banner = activeToast,
            isGameOver = phase == SportsStagePhase.GAME_OVER,
            hud = SportsHudSnapshot(
                isGoalkeeper = true,
                isTwoPlayer = isTwoPlayerMode,
                activeTurnPlayer = activePlayer,
                stageNumber = stageNumber,
                stageTitle = stageTitle,
                score = if (isTwoPlayerMode) saves else score,
                p2Score = p2Goals,
                bestScore = bestScore,
                primaryCounter = stageSaves,
                primaryTarget = stageTarget,
                orbValue = if (isTwoPlayerMode) p2ShotsRemaining else lives,
                p2OrbValue = p2ShotsRemaining,
                combo = combo,
                maxCombo = maxCombo,
                lives = lives,
                starsEarned = starsEarned,
                phase = phase,
                toastBanner = activeToast,
                resultSubtitle = failReason ?: stageTitle,
            ),
            events = events,
        )
    }

    /**
     * Nhận diện cử chỉ **NẮM BÀN TAY (Closed Fist)** chính xác dựa trên 4 ngón tay chính
     * (không bị nhầm sang PINCH khi ngón cái chạm vào ngón trỏ lúc nắm tay chặt!).
     */
    private fun isClosedFist(landmarks: List<NormalizedPoint>): Boolean {
        if (landmarks.size < 21) return false
        val wrist = landmarks[HandLandmarkIndex.WRIST]
        fun curled(pipIdx: Int, tipIdx: Int): Boolean {
            val pipD = HandCoordinateMapper.distance2D(wrist, landmarks[pipIdx])
            val tipD = HandCoordinateMapper.distance2D(wrist, landmarks[tipIdx])
            return tipD <= pipD * FIST_CURLED_RATIO
        }
        return curled(HandLandmarkIndex.INDEX_PIP, HandLandmarkIndex.INDEX_TIP) &&
            curled(HandLandmarkIndex.MIDDLE_PIP, HandLandmarkIndex.MIDDLE_TIP) &&
            curled(HandLandmarkIndex.RING_PIP, HandLandmarkIndex.RING_TIP) &&
            curled(HandLandmarkIndex.PINKY_PIP, HandLandmarkIndex.PINKY_TIP)
    }

    private fun comboMultiplier(c: Int): Int = when {
        c >= 6 -> 3
        c >= 3 -> 2
        else -> 1
    }

    private companion object {
        const val KEEPER_HOME_X = 0.50f
        const val KEEPER_HOME_Y = 0.44f
        const val CENTER_STAY_RADIUS = 0.055f
        const val SPOT_Y = 0.76f
        const val STRIKER_START_Y = 0.87f
        const val STRIKER_KICK_Y = 0.78f

        const val CHOOSE_DURATION_SEC = 3.0f
        const val FIST_LOCK_SEC = 0.05f
        const val FIST_CURLED_RATIO = 1.12f
        const val ROUND_WARMUP_MS = 350L
        const val P2_TURN_GRACE_MS = 450L
        const val RUNUP_DURATION_SEC = 0.65f
        const val ROUND_RESULT_SEC = 0.95f

        const val DIVE_LAUNCH_SEC = 0.62f
        const val DIVE_HOLD_SEC = 0.55f
        const val DIVE_RECOVER_SEC = 0.32f
        const val STRIKER_KICK_SEC = 0.58f
        const val TWO_PLAYER_SHOTS = 10

        const val CATCHABLE_MIN_DEPTH = 0.72f
        const val KEEPER_DIVE_REACH = 0.175f
        const val KEEPER_IDLE_REACH = 0.125f
        const val GLOVE_CATCH_RADIUS = 0.145f
    }
}
