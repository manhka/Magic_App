package com.example.handtrackingmagiceffect.domain.game

import com.example.handtrackingmagiceffect.domain.gesture.HandCoordinateMapper
import com.example.handtrackingmagiceffect.domain.gesture.HandLandmarkIndex
import com.example.handtrackingmagiceffect.domain.model.NormalizedPoint
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Bia thưởng góc chữ A treo trong khung thành (bắn trúng cộng điểm khủng & thêm bóng!). */
data class GoalCornerTarget(
    val id: Int,
    val x: Float,
    val y: Float,
    val radius: Float = 0.052f,
    val bonusPoints: Int = 30,
)

/** Hàng rào cầu thủ trượt ngang chắn trước khung thành (từ Màn 3+). */
data class WallBlocker(
    val id: Int,
    val x: Float,
    val y: Float,
    val halfWidth: Float,
    val halfHeight: Float,
    val speed: Float,
    val minX: Float,
    val maxX: Float,
)

/** Trạng thái thủ môn AI đứng canh ngay giữa vạch vôi và chỉ bay người đoán góc khi bạn sút! */
data class AiKeeperState(
    val active: Boolean = false,
    val x: Float = 0.5f,
    val y: Float = 0.36f,
    val halfWidth: Float = 0.068f,
    val halfHeight: Float = 0.068f,
    val diveDir: Float = 0f, // -1 = bay trái, 0 = đứng canh ở giữa vạch vôi, +1 = bay phải
    val diveTiltDeg: Float = 0f,
)

/**
 * Trạng thái mini-game **Đá Bóng Sút Phạt & Đánh Đầu AR (1P Chinh Phục / 2P Luân Lưu 11m)**.
 */
data class SoccerGameState(
    val ballX: Float = 0.5f,
    val ballY: Float = 0.74f,
    val ballVx: Float = 0f,
    val ballVy: Float = 0f,
    val ballDepth: Float = 0f,
    val isBallInFlight: Boolean = false,
    /** `true` = cú **Sút sệt** lướt sát mặt cỏ vào góc thấp; `false` = sút bổng lên góc chữ A. */
    val isLowShot: Boolean = false,
    /** Độ cao 3D giả lập của bóng so với mặt cỏ (sút sệt ≈ 0, sút bổng vồng cao rõ bóng đổ!). */
    val ballElevation: Float = 0f,
    val striker: StrikerActorState = StrikerActorState(),
    val ballTrail: List<Pair<Float, Float>> = emptyList(),
    val handTrail: List<Pair<Float, Float>> = emptyList(),
    val goalCenterX: Float = 0.5f,
    val goalHalfWidth: Float = 0.34f,
    val keeper: AiKeeperState = AiKeeperState(),
    val cornerTargets: List<GoalCornerTarget> = emptyList(),
    val walls: List<WallBlocker> = emptyList(),
    val floatingTexts: List<FloatingCombatText> = emptyList(),
    val popEvents: List<SportsPopEvent> = emptyList(),
    val goals: Int = 0,
    val juggles: Int = 0,
    val score: Int = 0,
    val p2Score: Int = 0,
    val netRipple: Float = 0f,
    val screenShake: Float = 0f,
    val banner: String? = null,
    val hud: SportsHudSnapshot = SportsHudSnapshot(isGoalkeeper = false),
    val events: List<GameSoundEvent> = emptyList(),
) {
    fun toHud(): MiniGameHudSummary = MiniGameHudSummary(
        leftLabel = if (hud.isTwoPlayer) "P1" else "BÀN THẮNG",
        leftValue = if (hud.isTwoPlayer) "${hud.score}" else "$goals",
        rightLabel = if (hud.isTwoPlayer) "P2" else "TÂNG BÓNG",
        rightValue = if (hud.isTwoPlayer) "${hud.p2Score}" else "$juggles",
        centerBanner = banner ?: "Gẩy tay sút góc chữ A hoặc dùng ĐẦU đánh bóng!",
        isGameOver = hud.phase != SportsStagePhase.PLAYING,
        winnerBanner = hud.resultSubtitle,
    )
}

/**
 * Engine vật lý 3D-lite cho mini-game **Đá Bóng Sút Phạt & Đánh Đầu AR**:
 * - **Hỗ trợ 1P (nhiều màn leo cấp)** và **2P (Đá Luân Lưu 11m luân phiên từng cú sút P1 ↔ P2)**.
 * - **Sút đa dạng:** Gẩy bàn tay nhanh hướng lên để sút phạt góc chữ A, chạm bóng trực tiếp để tâng/sút,
 *   hoặc đưa trán đánh đầu siêu lực!
 * - **Thử thách leo thang:** Bia góc chữ A `+30đ +1 bóng` (Màn 1+), Thủ môn AI bay người cản phá (Màn 2+),
 *   Hàng rào cầu thủ trượt ngang (Màn 3+).
 */
class SoccerGameEngine(
    private val random: Random = Random(2026),
) {
    private data class TipSample(val x: Float, val y: Float, val timestampMs: Long)
    private data class QueuedFlickKick(val vx: Float, val vy: Float, val isHeader: Boolean, val isLowShot: Boolean)

    private var queuedKick: QueuedFlickKick? = null
    private var strikerRunupTimer = 0f
    private var currentShotIsLow = false
    private var currentGoalLineY = GOAL_LINE_HIGH_Y
    private var ballElevation = 0f

    private var isTwoPlayerMode = false
    private var activeTurnPlayer = 1
    private var turnKickInFlight = false

    private var stageNumber = 1
    private var stageTitle = "Màn 1 • Sút Phạt Góc Chữ A"
    private var stageGoalTarget = 4
    private var stageGoals = 0

    private var ballX = 0.5f
    private var ballY = SPOT_Y
    private var ballVx = 0f
    private var ballVy = 0f
    private var ballDepth = 0f
    private var isBallInFlight = false
    private var shotActive = false

    private var goals = 0
    private var juggles = 0
    private var p1Score = 0
    private var p2Score = 0
    private var bestScore = 0
    private var p1BallsLeft = 7
    private var p2BallsLeft = 5
    private var combo = 0
    private var maxCombo = 0
    private var phase = SportsStagePhase.PLAYING
    private var starsEarned = 0
    private var resultSubtitle: String? = null

    private var keeper = AiKeeperState()
    private var keeperGuessTargetX = 0.50f
    private var keeperGuessTargetY = KEEPER_LINE_Y
    private var keeperGuessDir = 0f
    private var keeperGuessTiltDeg = 0f
    private var keeperDiveTriggered = false
    private var keeperDiveElapsed = 0f
    private var keeperDiveHoldTimer = 0f
    private var strikerKickTimer = 0f
    private var strikerFacingRight = true
    private val cornerTargets = mutableListOf<GoalCornerTarget>()
    private val walls = mutableListOf<WallBlocker>()
    private val ballTrail = ArrayDeque<Pair<Float, Float>>(14)
    private val tipHistory = ArrayDeque<TipSample>(10)
    private val visualHandTrail = ArrayDeque<TipSample>(14)
    private val floatingTexts = mutableListOf<FloatingCombatText>()

    private var nextId = 1
    private var handVisible = false
    private var handAppearedMs = 0L
    private var flickArmed = true
    private var lastTouchMs = 0L
    private var lastTimestampMs = 0L
    private var netRipple = 0f
    private var screenShake = 0f
    private var banner: String? = null
    private var bannerUntilMs = 0L
    private var initialized = false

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
        setupStage(stageNumber)
    }

    fun reset() {
        goals = 0
        juggles = 0
        p1Score = 0
        p2Score = 0
        combo = 0
        maxCombo = 0
        stageNumber = 1
        initialized = false
        setupStage(1)
    }

    private fun setupStage(stage: Int) {
        walls.clear()
        cornerTargets.clear()
        ballTrail.clear()
        floatingTexts.clear()
        tipHistory.clear()
        visualHandTrail.clear()
        stageGoals = 0
        activeTurnPlayer = 1
        turnKickInFlight = false
        phase = SportsStagePhase.PLAYING
        starsEarned = 0
        resultSubtitle = null
        netRipple = 0f
        screenShake = 0f
        respawnBallAtSpot()

        if (isTwoPlayerMode) {
            stageTitle = "Luân Lưu 11m • 2 Người Chơi"
            stageGoalTarget = 10
            p1BallsLeft = 5
            p2BallsLeft = 5
            keeper = AiKeeperState(active = true, x = 0.50f, y = KEEPER_LINE_Y, halfWidth = 0.068f)
            resetKeeperToLine()
            spawnCornerTargets()
            return
        }

        when (stage) {
            1 -> {
                stageTitle = "Màn 1 • Sút Phạt Góc Chữ A"
                stageGoalTarget = 4
                p1BallsLeft = 7
                keeper = AiKeeperState(active = true, x = 0.50f, y = KEEPER_LINE_Y, halfWidth = 0.060f)
                resetKeeperToLine()
                spawnCornerTargets()
            }
            2 -> {
                stageTitle = "Màn 2 • Vượt Thủ Môn AI"
                stageGoalTarget = 5
                p1BallsLeft = 8
                keeper = AiKeeperState(active = true, x = 0.50f, y = KEEPER_LINE_Y, halfWidth = 0.064f)
                resetKeeperToLine()
                spawnCornerTargets()
            }
            3 -> {
                stageTitle = "Màn 3 • Hàng Rào Sút Phạt"
                stageGoalTarget = 5
                p1BallsLeft = 9
                keeper = AiKeeperState(active = true, x = 0.50f, y = KEEPER_LINE_Y, halfWidth = 0.066f)
                resetKeeperToLine()
                walls += WallBlocker(nextId++, x = 0.50f, y = 0.52f, halfWidth = 0.095f, halfHeight = 0.048f, speed = 0.26f, minX = 0.28f, maxX = 0.72f)
                spawnCornerTargets()
            }
            else -> {
                stageTitle = "Màn $stage • Siêu Cúp Chấm 11m"
                stageGoalTarget = 5 + (stage - 3)
                p1BallsLeft = 9 + (stage - 3)
                keeper = AiKeeperState(active = true, x = 0.50f, y = KEEPER_LINE_Y, halfWidth = 0.068f)
                resetKeeperToLine()
                walls += WallBlocker(nextId++, x = 0.38f, y = 0.52f, halfWidth = 0.095f, halfHeight = 0.048f, speed = 0.32f, minX = 0.28f, maxX = 0.72f)
                spawnCornerTargets()
            }
        }
    }

    private fun spawnCornerTargets() {
        cornerTargets.clear()
        cornerTargets += GoalCornerTarget(nextId++, x = 0.29f, y = 0.24f, radius = 0.045f, bonusPoints = 30)
        cornerTargets += GoalCornerTarget(nextId++, x = 0.71f, y = 0.24f, radius = 0.045f, bonusPoints = 30)
    }

    fun update(snapshot: TrackingSnapshot): SoccerGameState {
        val now = snapshot.timestampMs
        if (!initialized) {
            initialized = true
            setupStage(stageNumber)
            banner = stageTitle
            bannerUntilMs = now + 1_500L
        }
        val dt = if (lastTimestampMs == 0L) 0.016f else ((now - lastTimestampMs) / 1000f).coerceIn(0.004f, 0.06f)
        lastTimestampMs = now

        val events = mutableListOf<GameSoundEvent>()
        val popEvents = mutableListOf<SportsPopEvent>()
        netRipple = (netRipple - dt * 2.5f).coerceAtLeast(0f)
        screenShake = (screenShake - dt * 4.5f).coerceAtLeast(0f)

        val goalCenterX = 0.50f
        val goalHalfWidth = 0.28f

        if (phase != SportsStagePhase.PLAYING) {
            updateVisualTimers(dt)
            return buildState(goalCenterX, goalHalfWidth, popEvents, events)
        }

        // 1. Cập nhật Thủ Môn AI & Hàng Rào cầu thủ
        updateKeeperAndWalls(dt, goalCenterX, goalHalfWidth)

        // 2. Xử lý cử chỉ tay (Gẩy hướng lên để sút góc chữ A!) & Đánh đầu (Trán chạm bóng)
        val primaryHand = snapshot.hands.firstOrNull { it.landmarks.size >= 21 }
        if (primaryHand != null) {
            val tip = primaryHand.landmarks[HandLandmarkIndex.INDEX_TIP]
            val tx = if (snapshot.isFrontCamera) 1f - tip.x else tip.x
            val ty = tip.y
            if (!handVisible) {
                handVisible = true
                handAppearedMs = now
                tipHistory.clear()
                visualHandTrail.clear()
                flickArmed = true
            }
            val sample = TipSample(tx, ty, now)
            tipHistory.addLast(sample)
            while (tipHistory.size > 1 && now - tipHistory.first().timestampMs > FLICK_WINDOW_MS) {
                tipHistory.removeFirst()
            }
            val lastV = visualHandTrail.lastOrNull()
            if (lastV == null || hypot(tx - lastV.x, ty - lastV.y) >= 0.008f) {
                if (visualHandTrail.size >= 14) visualHandTrail.removeFirst()
                visualHandTrail.addLast(sample)
            }
            while (visualHandTrail.size > 1 && now - visualHandTrail.first().timestampMs > 240L) {
                visualHandTrail.removeFirst()
            }

            // Kiểm tra gẩy tay hướng lên để sút phạt mạnh về phía khung thành!
            if (!shotActive && canCurrentPlayerShoot() && now - handAppearedMs >= 200L && now - lastTouchMs >= 420L) {
                detectHandFlickKick(now, events, popEvents)
            }
        } else {
            handVisible = false
            tipHistory.clear()
            visualHandTrail.clear()
            flickArmed = true
        }

        // Nếu Tiền đạo đang chạy đà -> hết 0.38s là vung chân sút bóng đi ngay!
        if (queuedKick != null && !shotActive) {
            strikerRunupTimer = (strikerRunupTimer - dt).coerceAtLeast(0f)
            if (strikerRunupTimer <= 0f) {
                val q = queuedKick!!
                queuedKick = null
                launchShot(q.vx, q.vy, q.isHeader, q.isLowShot, now, events, popEvents)
            }
        }

        // Kiểm tra chạm bóng trực tiếp bằng trán (ĐÁNH ĐẦU); riêng bàn tay CHỈ sút khi gẩy dứt khoát hướng lên (tránh tự sút!)
        if (!shotActive && queuedKick == null && canCurrentPlayerShoot() && now - lastTouchMs >= TOUCH_COOLDOWN_MS) {
            for (face in snapshot.faces) {
                val fh = face.foreheadCenter
                val fx = if (snapshot.isFrontCamera) 1f - fh.x else fh.x
                val fy = fh.y
                val dist = hypot(ballX - fx, ballY - fy)
                if (dist <= KICK_RADIUS) {
                    val dirX = ((ballX - fx) / dist.coerceAtLeast(0.01f)).coerceIn(-0.75f, 0.75f)
                    launchShot(
                        vx = dirX * 0.56f,
                        vy = -0.96f,
                        isHeader = true,
                        isLowShot = false,
                        now = now,
                        events = events,
                        popEvents = popEvents,
                    )
                    break
                }
            }
        }

        // 3. Cập nhật vật lý bóng đang bay hướng vào khung thành (hỗ trợ cả Sút sệt sát cỏ & Sút bổng góc cao!)
        if (shotActive) {
            val gravScale = if (currentShotIsLow) 0.14f else 0.55f
            ballVy += GRAVITY * dt * gravScale
            ballX += ballVx * dt
            ballY += ballVy * dt
            ballDepth = ((SPOT_Y - ballY) / (SPOT_Y - currentGoalLineY)).coerceIn(0f, 1.1f)
            ballElevation = if (currentShotIsLow) {
                0.004f
            } else {
                (sin(ballDepth.coerceIn(0f, 1f) * PI).toFloat() * 0.085f)
            }

            if (ballTrail.size >= 14) ballTrail.removeFirst()
            ballTrail.addLast(ballX to ballY)

            // Va chạm Hàng Rào cầu thủ ở khoảng giữa sân
            val hitWall = walls.firstOrNull { w ->
                abs(ballX - w.x) <= w.halfWidth + 0.03f && abs(ballY - w.y) <= w.halfHeight + 0.025f && ballVy < 0f
            }
            val keeperIntercepts = keeper.active &&
                ballDepth >= 0.78f &&
                ballY <= currentGoalLineY + 0.055f &&
                ballY >= currentGoalLineY - 0.03f &&
                abs(ballX - keeper.x) <= keeper.halfWidth + 0.036f &&
                abs(ballY - keeper.y) <= keeper.halfHeight + 0.055f

            val crossedGoalLine = ballY <= currentGoalLineY
            val insidePosts = ballX in (goalCenterX - goalHalfWidth + 0.02f)..(goalCenterX + goalHalfWidth - 0.02f)

            if (hitWall != null) {
                combo = 0
                screenShake = 0.45f
                banner = "TRÚNG HÀNG RÀO!"
                bannerUntilMs = now + 900L
                popEvents += SportsPopEvent(ballX, ballY, 0xFFFFAB40, isBad = true)
                floatingTexts += FloatingCombatText(nextId++, "TRÚNG RÀO!", ballX, ballY - 0.04f, 0xFFFFAB40.toInt(), 0f)
                events += GameSoundEvent.HIT
                finishCurrentKick(now)
            } else if (keeperIntercepts) {
                // Bị Thủ Môn AI cản phá!
                combo = 0
                screenShake = 0.55f
                banner = "THỦ MÔN CẢN PHÁ!"
                bannerUntilMs = now + 950L
                popEvents += SportsPopEvent(ballX, ballY, 0xFFFF5252, isBad = true)
                floatingTexts += FloatingCombatText(nextId++, "BỊ CẢN!", ballX, ballY - 0.04f, 0xFFFF5252.toInt(), 0f)
                events += GameSoundEvent.SAVE
                finishCurrentKick(now)
            } else if (crossedGoalLine && insidePosts) {
                // VÀOOO!! Kiểm tra xem có trúng luôn Bia Góc Chữ A không!
                val targetIdx = cornerTargets.indexOfFirst { t ->
                    hypot(ballX - t.x, ballY - t.y) <= t.radius + 0.045f
                }
                val hitCorner = targetIdx >= 0
                val bonus = if (hitCorner) {
                    val t = cornerTargets.removeAt(targetIdx)
                    if (activeTurnPlayer == 1) p1BallsLeft += 1 else p2BallsLeft += 1
                    t.bonusPoints
                } else {
                    0
                }
                goals += 1
                stageGoals += 1
                combo += 1
                if (combo > maxCombo) maxCombo = combo
                val pts = (20 + bonus) * (if (combo >= 3) 2 else 1)
                if (activeTurnPlayer == 1) p1Score += pts else p2Score += pts
                val top = maxOf(p1Score, p2Score)
                if (top > bestScore) bestScore = top

                netRipple = 1.0f
                screenShake = if (hitCorner) 0.75f else 0.45f
                val msg = when {
                    hitCorner -> "SIÊU PHẨM GÓC CHỮ A! +$pts (+1⚽)"
                    isTwoPlayerMode -> "P$activeTurnPlayer VÀOOO!! +$pts"
                    combo >= 3 -> "VÀOOO x$combo!! +$pts"
                    else -> "VÀOOO!! +$pts"
                }
                banner = msg
                bannerUntilMs = now + 1_200L
                popEvents += SportsPopEvent(ballX, ballY, if (hitCorner) 0xFFFFEA00 else 0xFF00E676, isBad = false)
                floatingTexts += FloatingCombatText(
                    nextId++,
                    if (hitCorner) "GÓC CHỮ A +$pts!" else "VÀOOO +$pts!",
                    ballX,
                    ballY + 0.04f,
                    0xFFFFEA00.toInt(),
                    0f,
                )
                events += GameSoundEvent.GOAL
                finishCurrentKick(now)
            } else if (crossedGoalLine || ballX < 0.02f || ballX > 0.98f || ballY < 0.06f || ballY > 0.95f) {
                // Qua ngang đường cầu môn nhưng chệch ra ngoài 2 cột dọc -> RA NGOÀI!
                combo = 0
                banner = "RA NGOÀI!"
                bannerUntilMs = now + 850L
                floatingTexts += FloatingCombatText(nextId++, "TRƯỢT!", ballX.coerceIn(0.15f, 0.85f), ballY.coerceIn(0.18f, 0.65f), 0xFFFF8A80.toInt(), 0f)
                events += GameSoundEvent.BOMB
                finishCurrentKick(now)
            }
        } else {
            // Bóng nằm chờ êm ái ở chấm phạt đền (11m) để người chơi ngắm & gẩy tay sút!
            ballX = 0.50f
            ballY = SPOT_Y + sin(now / 380.0).toFloat() * 0.008f
            ballDepth = 0f
            ballTrail.clear()
        }

        // 4. Kiểm tra Thắng Màn / Hết Lượt Luân Lưu
        checkStageCompletion(events)

        if (now > bannerUntilMs) banner = null
        updateVisualTimers(dt)

        return buildState(goalCenterX, goalHalfWidth, popEvents, events)
    }

    private fun detectHandFlickKick(
        now: Long,
        events: MutableList<GameSoundEvent>,
        popEvents: MutableList<SportsPopEvent>,
    ) {
        if (tipHistory.size < 2) return
        val oldest = tipHistory.first()
        val newest = tipHistory.last()
        val elapsedSec = ((newest.timestampMs - oldest.timestampMs) / 1000f).coerceAtLeast(0.02f)
        val dx = newest.x - oldest.x
        val dy = newest.y - oldest.y
        val dist = hypot(dx, dy)
        val speed = dist / elapsedSec

        if (!flickArmed) {
            if (speed < 0.45f) flickArmed = true
            return
        }

        // Kéo đầu ngón tay XUỐNG (dy > 0) -> SÚT SỆT sát mặt cỏ!
        // Kéo đầu ngón tay LÊN (dy < 0) -> SÚT BỔNG lên góc cao / góc chữ A!
        // Bóng bay chính xác theo hướng ngang (dx / |dy|) mà đầu ngón tay vừa vuốt!
        if (dist >= 0.085f && speed >= 0.95f && abs(dy) >= 0.038f && queuedKick == null) {
            flickArmed = false
            val isLowShot = dy > 0f
            val goalY = if (isLowShot) GOAL_LINE_LOW_Y else GOAL_LINE_HIGH_Y
            val gravScale = if (isLowShot) 0.14f else 0.55f
            val travelSec = if (isLowShot) {
                (0.50f - (speed - 0.95f) * 0.06f).coerceIn(0.38f, 0.50f)
            } else {
                (0.58f - (speed - 0.95f) * 0.07f).coerceIn(0.44f, 0.58f)
            }
            // Tính tọa độ đích theo đúng độ nghiêng (dx / |dy|) của đường vuốt đầu ngón tay:
            // vuốt thẳng -> giữa gôn (0.50); vuốt chéo trái/phải 45° -> sát cột dọc (0.24 / 0.76); quá gắt -> ra ngoài!
            val slopeX = (dx / abs(dy).coerceAtLeast(0.035f)).coerceIn(-1.35f, 1.35f)
            val targetX = (0.50f + slopeX * 0.25f).coerceIn(0.14f, 0.86f)
            val vx = (targetX - 0.50f) / travelSec
            val vy = -((SPOT_Y - goalY) / travelSec) - 0.5f * GRAVITY * gravScale * travelSec
            strikerFacingRight = vx >= 0f
            queuedKick = QueuedFlickKick(vx, vy, isHeader = false, isLowShot = isLowShot)
            strikerRunupTimer = STRIKER_RUNUP_SEC
            banner = if (isLowShot) "CHẠY ĐÀ SÚT SỆT!" else "CHẠY ĐÀ SÚT BỔNG!"
            bannerUntilMs = now + 600L
            tipHistory.clear()
            tipHistory.addLast(newest)
        }
    }

    private fun launchShot(
        vx: Float,
        vy: Float,
        isHeader: Boolean,
        isLowShot: Boolean,
        now: Long,
        events: MutableList<GameSoundEvent>,
        popEvents: MutableList<SportsPopEvent>,
    ) {
        if (!canCurrentPlayerShoot()) return
        if (activeTurnPlayer == 1) p1BallsLeft -= 1 else p2BallsLeft -= 1
        ballVx = vx
        ballVy = vy
        currentShotIsLow = isLowShot
        currentGoalLineY = if (isLowShot) GOAL_LINE_LOW_Y else GOAL_LINE_HIGH_Y
        ballElevation = 0f
        shotActive = true
        isBallInFlight = true
        turnKickInFlight = true
        strikerKickTimer = 0.65f
        strikerFacingRight = vx >= 0f
        juggles += 1
        lastTouchMs = now

        // Ngay lúc sút -> Thủ môn AI đoán 1 góc để chuẩn bị bay người cản phá!
        chooseAiKeeperDiveGuess(vx, vy, isLowShot)

        popEvents += SportsPopEvent(ballX, ballY, if (isLowShot) 0xFF76FF03 else 0xFF00E5FF, isBad = false)
        banner = when {
            isHeader -> "ĐÁNH ĐẦU TUYỆT ĐẸP!"
            isLowShot -> "SÚT SỆT SÁT CỎ!"
            else -> "SÚT BỔNG GÓC CAO!"
        }
        bannerUntilMs = now + 750L
        events += GameSoundEvent.HIT
    }

    /**
     * Thủ môn AI đoán góc ngay thời điểm người chơi vung chân sút:
     * - Đoán đúng hướng (tỷ lệ tăng dần theo Màn): bay đúng về phía góc sút để cản phá!
     * - Đoán sai hướng: bay ngược sang góc còn lại hoặc đứng yên ở giữa để bóng vào lưới!
     */
    private fun chooseAiKeeperDiveGuess(vx: Float, vy: Float, isLowShot: Boolean) {
        val travelSec = ((SPOT_Y - currentGoalLineY) / abs(vy).coerceAtLeast(0.4f)).coerceIn(0.35f, 1.2f)
        val predictedX = (0.50f + vx * travelSec).coerceIn(0.25f, 0.75f)
        val guessRightChance = when {
            isTwoPlayerMode -> 0.30f
            stageNumber == 1 -> 0.26f
            stageNumber == 2 -> 0.35f
            else -> 0.42f
        }
        val guessedCorrectly = random.nextFloat() < guessRightChance
        val targetX: Float
        val targetY: Float
        if (guessedCorrectly) {
            targetX = predictedX.coerceIn(0.28f, 0.72f)
            targetY = if (isLowShot) GOAL_LINE_LOW_Y - 0.01f else GOAL_LINE_HIGH_Y + 0.04f
        } else {
            // Đoán sai góc: bay ngược phía bóng hoặc đứng yên giữa gôn!
            val roll = random.nextFloat()
            targetX = when {
                roll < 0.20f -> 0.50f
                predictedX >= 0.50f -> 0.29f + random.nextFloat() * 0.06f
                else -> 0.65f + random.nextFloat() * 0.06f
            }
            targetY = if (random.nextBoolean()) GOAL_LINE_LOW_Y - 0.01f else GOAL_LINE_HIGH_Y + 0.05f
        }

        keeperGuessTargetX = targetX
        keeperGuessTargetY = targetY
        keeperGuessDir = when {
            targetX > 0.54f -> 1f
            targetX < 0.46f -> -1f
            else -> 0f
        }
        keeperGuessTiltDeg = if (keeperGuessDir == 0f) 0f else if (targetY < 0.30f) -18f else 14f
        keeperDiveTriggered = false
        keeperDiveElapsed = 0f
    }

    private fun resetKeeperToLine() {
        keeperGuessTargetX = 0.50f
        keeperGuessTargetY = KEEPER_LINE_Y
        keeperGuessDir = 0f
        keeperGuessTiltDeg = 0f
        keeperDiveTriggered = false
        keeperDiveElapsed = 0f
        keeperDiveHoldTimer = 0f
        keeper = keeper.copy(x = 0.50f, y = KEEPER_LINE_Y, diveDir = 0f, diveTiltDeg = 0f)
    }

    private fun finishCurrentKick(now: Long) {
        shotActive = false
        isBallInFlight = false
        respawnBallAtSpot()

        if (isTwoPlayerMode && turnKickInFlight) {
            turnKickInFlight = false
            val other = if (activeTurnPlayer == 1) 2 else 1
            val otherBalls = if (other == 1) p1BallsLeft else p2BallsLeft
            if (otherBalls > 0) {
                activeTurnPlayer = other
                tipHistory.clear()
                visualHandTrail.clear()
                handAppearedMs = now
                flickArmed = true
                if (banner == null) {
                    banner = "LƯỢT SÚT P$activeTurnPlayer!"
                    bannerUntilMs = now + 1_000L
                }
            }
        }
    }

    private fun checkStageCompletion(events: MutableList<GameSoundEvent>) {
        if (shotActive) return
        if (isTwoPlayerMode) {
            if (p1BallsLeft <= 0 && p2BallsLeft <= 0) {
                phase = SportsStagePhase.STAGE_CLEARED
                starsEarned = 3
                resultSubtitle = when {
                    p1Score > p2Score -> "P1 VÔ ĐỊCH LUÂN LƯU ($p1Score - $p2Score)!"
                    p2Score > p1Score -> "P2 VÔ ĐỊCH LUÂN LƯU ($p2Score - $p1Score)!"
                    else -> "HÒA NHAU ($p1Score - $p2Score)!"
                }
                events += GameSoundEvent.GOAL
            }
        } else {
            if (stageGoals >= stageGoalTarget) {
                phase = SportsStagePhase.STAGE_CLEARED
                p1Score += 60 + p1BallsLeft * 15
                if (p1Score > bestScore) bestScore = p1Score
                starsEarned = when {
                    p1BallsLeft >= 2 -> 3
                    p1BallsLeft >= 1 -> 2
                    else -> 1
                }
                resultSubtitle = stageTitle
                events += GameSoundEvent.GOAL
            } else if (p1BallsLeft <= 0) {
                phase = SportsStagePhase.GAME_OVER
                resultSubtitle = "HẾT BÓNG! Ghi được $stageGoals/$stageGoalTarget bàn"
                events += GameSoundEvent.KO
            }
        }
    }

    private fun updateKeeperAndWalls(dt: Float, goalCenterX: Float, goalHalfWidth: Float) {
        if (keeper.active) {
            val minK = goalCenterX - goalHalfWidth + keeper.halfWidth + 0.01f
            val maxK = goalCenterX + goalHalfWidth - keeper.halfWidth - 0.01f
            if (shotActive && ballVy < 0f && ballDepth >= 0.22f) {
                // Chỉ bắt đầu bay người đoán góc SAU KHI bóng đã vút rời chân (bóng luôn nhanh hơn đà bay của thủ môn!)
                keeperDiveTriggered = true
                keeperDiveElapsed += dt
                val launchT = (keeperDiveElapsed / KEEPER_DIVE_SEC).coerceIn(0f, 1f)
                val eased = 1f - (1f - launchT) * (1f - launchT) * (1f - launchT)
                val nextX = (0.50f + (keeperGuessTargetX - 0.50f) * eased).coerceIn(minK, maxK)
                val nextY = KEEPER_LINE_Y + (keeperGuessTargetY - KEEPER_LINE_Y) * eased -
                    (if (keeperGuessDir != 0f) sin(launchT * PI).toFloat() * 0.045f else 0f)
                keeper = keeper.copy(
                    x = nextX,
                    y = nextY,
                    diveDir = keeperGuessDir,
                    diveTiltDeg = keeperGuessTiltDeg,
                )
                keeperDiveHoldTimer = 0.68f
            } else if (keeperDiveHoldTimer > 0f) {
                // Giữ dáng bay người thêm 0.68s sau cú sút để người chơi nhìn rõ pha bay đoán góc của thủ môn!
                keeperDiveHoldTimer = (keeperDiveHoldTimer - dt).coerceAtLeast(0f)
            } else {
                // Trước khi sút: Thủ môn đứng canh yên ở giữa khung thành ngang vạch vôi (không chạy qua lại!)
                val nx = keeper.x + (0.50f - keeper.x) * (dt * 9f).coerceAtMost(1f)
                val ny = keeper.y + (KEEPER_LINE_Y - keeper.y) * (dt * 9f).coerceAtMost(1f)
                keeper = keeper.copy(x = nx, y = ny, diveDir = 0f, diveTiltDeg = 0f)
            }
        }

        for (i in walls.indices) {
            val w = walls[i]
            var nx = w.x + w.speed * dt
            var spd = w.speed
            if (nx < w.minX) {
                nx = w.minX
                spd = abs(w.speed)
            } else if (nx > w.maxX) {
                nx = w.maxX
                spd = -abs(w.speed)
            }
            walls[i] = w.copy(x = nx, speed = spd)
        }
    }

    private fun updateVisualTimers(dt: Float) {
        strikerKickTimer = (strikerKickTimer - dt).coerceAtLeast(0f)
        val tIter = floatingTexts.listIterator()
        while (tIter.hasNext()) {
            val ft = tIter.next()
            val next = ft.copy(y = ft.y - dt * 0.14f, ageSeconds = ft.ageSeconds + dt)
            if (next.ageSeconds >= next.lifetimeSeconds) tIter.remove() else tIter.set(next)
        }
    }

    private fun canCurrentPlayerShoot(): Boolean =
        if (activeTurnPlayer == 1) p1BallsLeft > 0 else p2BallsLeft > 0

    private fun respawnBallAtSpot() {
        ballX = 0.50f
        ballY = SPOT_Y
        ballVx = 0f
        ballVy = 0f
        ballDepth = 0f
        ballElevation = 0f
        currentShotIsLow = false
        currentGoalLineY = GOAL_LINE_HIGH_Y
        ballTrail.clear()
    }

    private fun buildState(
        goalCenterX: Float,
        goalHalfWidth: Float,
        popEvents: List<SportsPopEvent>,
        events: List<GameSoundEvent>,
    ): SoccerGameState = SoccerGameState(
        ballX = ballX,
        ballY = ballY,
        ballVx = ballVx,
        ballVy = ballVy,
        ballDepth = ballDepth,
        isBallInFlight = isBallInFlight,
        isLowShot = currentShotIsLow,
        ballElevation = ballElevation,
        striker = StrikerActorState(
            x = if (strikerFacingRight) 0.42f else 0.58f,
            y = if (queuedKick != null) {
                val rp = (1f - strikerRunupTimer / STRIKER_RUNUP_SEC).coerceIn(0f, 1f)
                0.86f + (0.78f - 0.86f) * rp
            } else if (strikerKickTimer > 0f) {
                0.78f
            } else {
                0.85f
            },
            isRunning = queuedKick != null,
            isKicking = strikerKickTimer > 0f,
            facingRight = strikerFacingRight,
            runProgress = if (queuedKick != null) (1f - strikerRunupTimer / STRIKER_RUNUP_SEC).coerceIn(0f, 1f) else 0f,
        ),
        ballTrail = ballTrail.toList(),
        handTrail = visualHandTrail.map { it.x to it.y },
        goalCenterX = goalCenterX,
        goalHalfWidth = goalHalfWidth,
        keeper = keeper,
        cornerTargets = cornerTargets.toList(),
        walls = walls.toList(),
        floatingTexts = floatingTexts.toList(),
        popEvents = popEvents,
        goals = goals,
        juggles = juggles,
        score = p1Score,
        p2Score = p2Score,
        netRipple = netRipple,
        screenShake = screenShake,
        banner = banner,
        hud = SportsHudSnapshot(
            isGoalkeeper = false,
            isTwoPlayer = isTwoPlayerMode,
            activeTurnPlayer = activeTurnPlayer,
            stageNumber = stageNumber,
            stageTitle = stageTitle,
            score = p1Score,
            p2Score = p2Score,
            bestScore = bestScore,
            primaryCounter = stageGoals,
            primaryTarget = stageGoalTarget,
            orbValue = p1BallsLeft,
            p2OrbValue = p2BallsLeft,
            combo = combo,
            maxCombo = maxCombo,
            starsEarned = starsEarned,
            phase = phase,
            toastBanner = banner,
            resultSubtitle = resultSubtitle ?: stageTitle,
        ),
        events = events,
    )

    private companion object {
        const val GRAVITY = 0.45f
        const val KICK_RADIUS = 0.145f
        const val TOUCH_COOLDOWN_MS = 180L
        const val FLICK_WINDOW_MS = 170L
        const val STRIKER_RUNUP_SEC = 0.38f
        const val KEEPER_DIVE_SEC = 0.54f
        const val KEEPER_LINE_Y = 0.36f
        const val GOAL_LINE_HIGH_Y = 0.22f
        /** Đích sút sệt nằm hẳn PHÍA SAU vạch vôi (0.376) bên trong lưới -> bóng qua vạch vôi mới tính vào! */
        const val GOAL_LINE_LOW_Y = 0.335f
        const val SPOT_Y = 0.76f
    }
}
