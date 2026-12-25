package com.example.handtrackingmagiceffect.domain.game

import com.example.handtrackingmagiceffect.domain.gesture.HandLandmarkIndex
import com.example.handtrackingmagiceffect.domain.model.FaceExpression
import com.example.handtrackingmagiceffect.domain.model.NormalizedPoint
import com.example.handtrackingmagiceffect.domain.model.TrackedFace
import com.example.handtrackingmagiceffect.domain.model.TrackedHand
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import com.example.handtrackingmagiceffect.engine.sprite.FighterAnimState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Bộ kiểm thử cho cả 5 AR Mini-Game Engines:
 * FingerFighter, BeamClash, Goalkeeper, SoccerKick (tay + đánh đầu) và MouthCatch (1P/2P).
 */
class MiniGameEnginesTest {

    private fun simpleHand(x: Float, y: Float, fist: Boolean = true): TrackedHand {
        val pts = MutableList(21) { NormalizedPoint(x, y) }
        pts[HandLandmarkIndex.WRIST] = NormalizedPoint(x, y + 0.12f)
        pts[HandLandmarkIndex.MIDDLE_MCP] = NormalizedPoint(x, y)
        pts[HandLandmarkIndex.INDEX_MCP] = NormalizedPoint(x - 0.04f, y)
        pts[HandLandmarkIndex.RING_MCP] = NormalizedPoint(x + 0.04f, y)
        pts[HandLandmarkIndex.PINKY_MCP] = NormalizedPoint(x + 0.08f, y)
        val tipOffset = if (fist) 0.04f else -0.16f
        for (pip in intArrayOf(HandLandmarkIndex.INDEX_PIP, HandLandmarkIndex.MIDDLE_PIP, HandLandmarkIndex.RING_PIP, HandLandmarkIndex.PINKY_PIP)) {
            pts[pip] = NormalizedPoint(x, y - 0.05f)
        }
        for (tip in intArrayOf(HandLandmarkIndex.INDEX_TIP, HandLandmarkIndex.MIDDLE_TIP, HandLandmarkIndex.RING_TIP, HandLandmarkIndex.PINKY_TIP)) {
            pts[tip] = NormalizedPoint(x, y + tipOffset)
        }
        pts[HandLandmarkIndex.THUMB_TIP] = NormalizedPoint(x - 0.12f, y + 0.02f)
        return TrackedHand(pts, isRightHand = true)
    }

    private fun simpleFace(x: Float, y: Float, mouthOpen: Boolean): TrackedFace = TrackedFace(
        landmarks = emptyList(),
        leftIris = NormalizedPoint(x - 0.04f, y - 0.05f),
        rightIris = NormalizedPoint(x + 0.04f, y - 0.05f),
        mouthCenter = NormalizedPoint(x, y),
        foreheadCenter = NormalizedPoint(x, y - 0.12f),
        faceScale = 0.2f,
        expression = FaceExpression(mouthOpen = if (mouthOpen) 0.7f else 0.05f),
    )

    @Test
    fun fingerFighterDealsDamageWhenTwoFistsCollideAndReducesDamageWhenGuarding() {
        val engine = FingerFighterEngine()

        // Hai tay tiến sát nhau ở giữa màn hình: P1 nắm đấm, P2 xòe tay đỡ (giảm nửa sát thương)
        val state = engine.update(
            TrackingSnapshot(
                hands = listOf(
                    simpleHand(x = 0.55f, y = 0.55f, fist = true),  // mirrorX=true -> screenX=0.45 (P1)
                    simpleHand(x = 0.45f, y = 0.55f, fist = false), // mirrorX=true -> screenX=0.55 (P2)
                ),
                timestampMs = 1_000L,
                isFrontCamera = true,
            ),
        )

        assertTrue("P2 đang đỡ đòn nên chỉ mất một nửa sát thương (10 HP)", state.p2.hp == 90)
        assertTrue(state.events.contains(GameSoundEvent.HIT))
    }

    @Test
    fun goalkeeperRecordsSaveWhenGloveInterceptsIncomingShot() {
        val engine = GoalkeeperGameEngine(random = Random(7))
        var t = 0L
        var savedCount = 0

        // Mô phỏng hết thời gian chọn góc -> Bot chạy đà sút -> găng tay chặn bóng đúng vị trí
        repeat(180) {
            t += 40L
            val probe = engine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
            val shot = probe.shots.firstOrNull()
            if (shot != null && shot.depth >= 0.66f) {
                t += 16L
                val afterSave = engine.update(
                    TrackingSnapshot(
                        hands = listOf(simpleHand(shot.x, shot.y, fist = false)),
                        timestampMs = t,
                        isFrontCamera = false,
                    ),
                )
                savedCount = afterSave.saves
            }
        }
        assertTrue("Thủ môn phải cản được ít nhất 1 cú sút", savedCount >= 1)
    }

    @Test
    fun soccerEngineSupportsBothFingerKickAndForeheadHeader() {
        val engine = SoccerGameEngine()
        val initial = engine.update(TrackingSnapshot(timestampMs = 100L, isFrontCamera = false))

        // Đưa trán (foreheadCenter) chạm đúng vị trí bóng để đánh đầu
        val header = engine.update(
            TrackingSnapshot(
                faces = listOf(simpleFace(initial.ballX, initial.ballY + 0.12f, mouthOpen = false)),
                timestampMs = 350L,
                isFrontCamera = false,
            ),
        )
        assertEquals(1, header.juggles)
        assertTrue("Đánh đầu phải hất bóng bay lên (ballVy < 0)", header.ballVy < -0.5f)
    }

    @Test
    fun mouthCatchScoresOnlyWhenMouthIsOpenAtItemPosition() {
        val engine = MouthCatchGameEngine(random = Random(123))
        var t = 0L
        var score = 0

        // Chờ một vật phẩm FOOD rơi xuống rồi đặt miệng mở đúng tọa độ vật phẩm
        repeat(50) {
            t += 50L
            val state = engine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
            val food = state.items.firstOrNull { it.kind != FallingItemKind.BOMB }
            if (food != null) {
                t += 16L
                val ate = engine.update(
                    TrackingSnapshot(
                        faces = listOf(simpleFace(food.x, food.y, mouthOpen = true)),
                        timestampMs = t,
                        isFrontCamera = false,
                    ),
                )
                score = ate.p1Score
            }
        }
        assertTrue("Phải ghi được điểm khi há miệng chạm đồ ăn", score >= 10)
    }

    @Test
    fun ninjaSandboxSwitchesAnimationsAndSpawnsKunaiOnThrow() {
        val sandbox = NinjaSandboxEngine()

        // Tạo bàn tay đang chỉ ngón trỏ (INDEX_POINT) -> kích hoạt THROW và phóng phi tiêu Kunai!
        val pts = MutableList(21) { NormalizedPoint(0.4f, 0.6f) }
        pts[HandLandmarkIndex.WRIST] = NormalizedPoint(0.4f, 0.72f)
        pts[HandLandmarkIndex.MIDDLE_MCP] = NormalizedPoint(0.4f, 0.6f)
        pts[HandLandmarkIndex.INDEX_MCP] = NormalizedPoint(0.36f, 0.6f)
        pts[HandLandmarkIndex.RING_MCP] = NormalizedPoint(0.44f, 0.6f)
        pts[HandLandmarkIndex.PINKY_MCP] = NormalizedPoint(0.48f, 0.6f)
        for (pip in intArrayOf(HandLandmarkIndex.INDEX_PIP, HandLandmarkIndex.MIDDLE_PIP, HandLandmarkIndex.RING_PIP, HandLandmarkIndex.PINKY_PIP)) {
            pts[pip] = NormalizedPoint(0.4f, 0.55f)
        }
        pts[HandLandmarkIndex.INDEX_TIP] = NormalizedPoint(0.36f, 0.42f) // Chỉ ngón trỏ duỗi
        pts[HandLandmarkIndex.MIDDLE_TIP] = NormalizedPoint(0.4f, 0.64f)
        pts[HandLandmarkIndex.RING_TIP] = NormalizedPoint(0.44f, 0.64f)
        pts[HandLandmarkIndex.PINKY_TIP] = NormalizedPoint(0.48f, 0.64f)
        pts[HandLandmarkIndex.THUMB_TIP] = NormalizedPoint(0.26f, 0.62f)

        val state = sandbox.update(
            TrackingSnapshot(
                hands = listOf(TrackedHand(pts, isRightHand = true)),
                timestampMs = 1_000L,
                isFrontCamera = false,
            ),
        )

        assertEquals(FighterAnimState.THROW, state.primaryAnimState)
        assertEquals(1, state.kunais.size)

        // Kiểm tra nút bấm thủ công chuyển ngay sang ATTACK
        sandbox.triggerManualAction(FighterAnimState.ATTACK, 2_000L)
        val afterManual = sandbox.update(TrackingSnapshot(timestampMs = 2_050L, isFrontCamera = false))
        assertEquals(FighterAnimState.ATTACK, afterManual.primaryAnimState)
    }

    @Test
    fun ninjaSandboxRunsAndFlipsDirectionWhenHandMovesLeftAndRight() {
        val sandbox = NinjaSandboxEngine()

        // Frame 1: đặt bàn tay xòe ở giữa (x = 0.5)
        sandbox.update(
            TrackingSnapshot(
                hands = listOf(simpleHand(0.50f, 0.60f, fist = false)),
                timestampMs = 100L,
                isFrontCamera = false,
            ),
        )

        // Frame 2: di chuyển tay sang TRÁI (x = 0.38) -> phải chuyển RUN và quay mặt sang TRÁI!
        val moveLeft = sandbox.update(
            TrackingSnapshot(
                hands = listOf(simpleHand(0.38f, 0.60f, fist = false)),
                timestampMs = 160L,
                isFrontCamera = false,
            ),
        )
        assertEquals(FighterAnimState.RUN, moveLeft.primaryAnimState)
        assertEquals(false, moveLeft.primaryFacingRight)

        // Frame 3: di chuyển tay sang PHẢI (x = 0.60) -> phải chuyển RUN và quay mặt sang PHẢI!
        val moveRight = sandbox.update(
            TrackingSnapshot(
                hands = listOf(simpleHand(0.60f, 0.60f, fist = false)),
                timestampMs = 220L,
                isFrontCamera = false,
            ),
        )
        assertEquals(FighterAnimState.RUN, moveRight.primaryAnimState)
        assertEquals(true, moveRight.primaryFacingRight)
    }

    private fun handAtTip(x: Float, y: Float): TrackedHand {
        val pts = MutableList(21) { NormalizedPoint(x, y + 0.12f) }
        pts[HandLandmarkIndex.WRIST] = NormalizedPoint(x, y + 0.20f)
        pts[HandLandmarkIndex.INDEX_MCP] = NormalizedPoint(x, y + 0.08f)
        pts[HandLandmarkIndex.MIDDLE_MCP] = NormalizedPoint(x + 0.03f, y + 0.08f)
        pts[HandLandmarkIndex.INDEX_PIP] = NormalizedPoint(x, y + 0.04f)
        pts[HandLandmarkIndex.INDEX_TIP] = NormalizedPoint(x, y)
        return TrackedHand(pts, isRightHand = true)
    }

    @Test
    fun carnivalStagesEnforceLimitedKunaiShieldsSpinningWheelAndArmoredBalloons() {
        val engine = NinjaBalloonGameEngine(random = Random(99))
        var t = 1_000L

        // Màn 1: 13 quả bóng gồm cả bóng Phần Thưởng (REWARD) và bóng Quà Bí Ẩn (MYSTERY), giới hạn 14 Kunai!
        val stage1 = engine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        assertEquals(1, stage1.hud.stageNumber)
        assertEquals(13, stage1.balloons.size)
        assertEquals(14, stage1.hud.kunaiLeft)
        assertTrue("Phải có bóng Phần Thưởng ghim trên bảng", stage1.balloons.any { it.kind == BalloonKind.REWARD })
        assertTrue("Phải có bóng Quà Random (?) ghim trên bảng", stage1.balloons.any { it.kind == BalloonKind.MYSTERY })
        assertEquals(CarnivalBoardLayout.STATIC_GRID, stage1.board.layout)

        // Kiểm tra chế độ 2 Người Chơi được chọn trước khi vào game -> tạo đúng 2 Ninja đứng cố định!
        val twoPlayerEngine = NinjaBalloonGameEngine(random = Random(99))
        twoPlayerEngine.setTwoPlayerMode(true)
        val twoPState = twoPlayerEngine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        assertEquals(true, twoPState.hud.isTwoPlayer)
        assertEquals(2, twoPState.actors.size)

        // Gẩy bàn tay trên camera hướng lên trái (sau warmup 220ms) -> tạo vệt tay & phóng đúng 1 Kunai!
        t += 40L
        engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.50f, 0.78f)), timestampMs = t, isFrontCamera = false))
        t += 260L
        engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.49f, 0.76f)), timestampMs = t, isFrontCamera = false))
        t += 70L
        val afterShot = engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.36f, 0.52f)), timestampMs = t, isFrontCamera = false))
        assertEquals(13, afterShot.hud.kunaiLeft)
        assertEquals(1, afterShot.kunais.size)
        assertTrue("Phải ghi nhận dải sáng theo chuyển động bàn tay", afterShot.handTrails.isNotEmpty())
        assertTrue(afterShot.kunais.first().vx < 0f && afterShot.kunais.first().vy < 0f)

        // Chuyển sang Màn 2 -> có Khiên gỗ chắn bóng!
        engine.advanceToNextStage()
        t += 40L
        val stage2 = engine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        assertEquals(2, stage2.hud.stageNumber)
        assertEquals(1, stage2.shields.size)

        // Chuyển sang Màn 3 -> Vòng Xoay Hội Chợ 360°!
        engine.advanceToNextStage()
        t += 40L
        val stage3 = engine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        assertEquals(CarnivalBoardLayout.SPINNING_WHEEL, stage3.board.layout)

        // Chuyển sang Màn 4 -> Bóng Giáp 2 máu + 2 Khiên ngược chiều + Gió ngang!
        engine.advanceToNextStage()
        t += 40L
        val stage4 = engine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        assertEquals(2, stage4.shields.size)
        assertTrue("Màn 4 phải có bóng giáp 2 máu", stage4.balloons.any { it.kind == BalloonKind.ARMORED && it.hp == 2 })
        assertTrue("Màn 4 phải có gió thổi ngang", stage4.hud.windForce != 0f)
    }

    @Test
    fun carnivalDoesNotAutoFireOnSlowAimingAndFiresOnlyOnDeliberateUpwardFlick() {
        val engine = NinjaBalloonGameEngine(random = Random(99))

        // 1. Giơ tay mới vào khung hình & di chuyển chậm ngang để ngắm -> KHÔNG ĐƯỢC tự bắn!
        var t = 1_000L
        engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.45f, 0.70f)), timestampMs = t, isFrontCamera = false))
        t += 100L
        val warmup = engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.55f, 0.68f)), timestampMs = t, isFrontCamera = false))
        assertEquals("Trong lúc ổn định tay không được tự bắn", 14, warmup.hud.kunaiLeft)

        t += 200L
        val slowAim = engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.58f, 0.67f)), timestampMs = t, isFrontCamera = false))
        assertEquals("Di chuyển chậm để ngắm không được tự bắn", 14, slowAim.hud.kunaiLeft)

        // 2. Gẩy nhanh hướng XUỐNG -> không bắn!
        t += 60L
        val flickDown = engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.58f, 0.85f)), timestampMs = t, isFrontCamera = false))
        assertEquals("Gẩy xuống không được bắn", 14, flickDown.hud.kunaiLeft)

        // 3. Gẩy dứt khoát hướng LÊN trên (sau 220ms warmup) -> PHẢI phóng đúng 1 Kunai!
        t += 180L
        engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.50f, 0.72f)), timestampMs = t, isFrontCamera = false))
        t += 70L
        val flickUp = engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.46f, 0.52f)), timestampMs = t, isFrontCamera = false))
        assertEquals("Gẩy nhanh hướng lên phải phóng đúng 1 Kunai", 13, flickUp.hud.kunaiLeft)
        assertEquals(1, flickUp.kunais.size)
        assertTrue("Phải lưu vệt chuyển động bàn tay vào flickVisuals", flickUp.flickVisuals.isNotEmpty())
    }

    @Test
    fun twoPlayerModeAlternatesOneShotPerTurnBetweenP1AndP2() {
        val engine = NinjaBalloonGameEngine(random = Random(99))
        engine.setTwoPlayerMode(true)
        var t = 1_000L

        val initial = engine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        assertEquals(1, initial.hud.activeTurnPlayer)
        assertEquals(true, initial.actors[0].isMyTurn)
        assertEquals(false, initial.actors[1].isMyTurn)
        val p1StartKunai = initial.hud.kunaiLeft
        val p2StartKunai = initial.hud.p2KunaiLeft

        // P1 giơ tay vào khung hình (warmup 220ms) rồi gẩy tay hướng lên trái -> phóng đúng 1 Kunai!
        t += 40L
        engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.27f, 0.78f)), timestampMs = t, isFrontCamera = false))
        t += 260L
        engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.27f, 0.77f)), timestampMs = t, isFrontCamera = false))
        t += 70L
        val p1Shot = engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.10f, 0.50f)), timestampMs = t, isFrontCamera = false))
        assertEquals("P1 chỉ được phi đúng 1 tiêu mỗi lượt", p1StartKunai - 1, p1Shot.hud.kunaiLeft)
        assertEquals("P2 chưa được bắn trong lượt P1", p2StartKunai, p1Shot.hud.p2KunaiLeft)
        assertEquals(1, p1Shot.kunais.size)
        assertEquals(1, p1Shot.kunais.first().ownerPlayer)
        assertEquals(1, p1Shot.hud.activeTurnPlayer)

        // Cho tiêu của P1 bay tới khi kết thúc -> tự động chuyển lượt sang P2!
        var state = p1Shot
        repeat(60) {
            if (state.kunais.isEmpty()) return@repeat
            t += 40L
            state = engine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        }
        assertTrue("Tiêu P1 phải kết thúc sau tối đa 2.4 giây", state.kunais.isEmpty())
        assertEquals("Sau phát bắn của P1 phải tự động chuyển lượt sang P2", 2, state.hud.activeTurnPlayer)
        assertEquals(false, state.actors[0].isMyTurn)
        assertEquals(true, state.actors[1].isMyTurn)

        // Đến lượt P2: giơ tay (warmup) rồi gẩy tay hướng lên phải -> phóng đúng 1 Kunai của P2!
        t += 40L
        engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.73f, 0.78f)), timestampMs = t, isFrontCamera = false))
        t += 260L
        engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.73f, 0.77f)), timestampMs = t, isFrontCamera = false))
        t += 70L
        val p2Shot = engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.90f, 0.50f)), timestampMs = t, isFrontCamera = false))
        assertEquals("Lượt P2 chỉ giảm tiêu của P2", p2StartKunai - 1, p2Shot.hud.p2KunaiLeft)
        assertEquals(1, p2Shot.kunais.size)
        assertEquals(2, p2Shot.kunais.first().ownerPlayer)

        // Sau khi tiêu P2 kết thúc -> quay lại lượt P1!
        state = p2Shot
        repeat(60) {
            if (state.kunais.isEmpty()) return@repeat
            t += 40L
            state = engine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        }
        assertTrue(state.kunais.isEmpty())
        assertEquals("Sau phát bắn của P2 phải quay lại lượt P1", 1, state.hud.activeTurnPlayer)
        assertEquals(true, state.actors[0].isMyTurn)
        assertEquals(false, state.actors[1].isMyTurn)
    }

    @Test
    fun goalkeeperProgressesStagesWithCurveFireShotsAndDeflectedBalls() {
        val engine = GoalkeeperGameEngine(random = Random(7))
        var t = 0L
        var lastState = engine.update(TrackingSnapshot(timestampMs = 100L, isFrontCamera = false))
        assertEquals(1, lastState.stageNumber)
        assertEquals(6, lastState.stageTarget)

        // Bắt 6 quả để vượt Màn 1 (chu kỳ chọn góc -> chạy đà -> sút -> cản phá)
        repeat(1_500) {
            if (lastState.hud.phase == SportsStagePhase.STAGE_CLEARED) return@repeat
            t += 40L
            val shot = lastState.shots.firstOrNull { it.kind != ShotKind.TRAP_BOMB && it.depth >= 0.64f }
            val hands = if (shot != null) listOf(simpleHand(shot.x, shot.y, fist = false)) else emptyList()
            lastState = engine.update(TrackingSnapshot(hands = hands, timestampMs = t, isFrontCamera = false))
        }
        assertEquals("Bắt đủ 6 quả phải qua Màn 1", SportsStagePhase.STAGE_CLEARED, lastState.hud.phase)
        assertTrue("Phải có điểm số khi bắt dính bóng", lastState.score > 0)

        engine.advanceToNextStage()
        val stage2 = engine.update(TrackingSnapshot(timestampMs = t + 40L, isFrontCamera = false))
        assertEquals(2, stage2.stageNumber)
        assertEquals(8, stage2.stageTarget)
    }

    @Test
    fun soccerKickSupportsHandFlickGoalAiKeeperAndTwoPlayerAlternatingShootout() {
        // 1. Kiểm tra chế độ 1P: có bia góc chữ A + Thủ Môn AI ngay từ Màn 1 + Màn 3 có Hàng Rào
        val solo = SoccerGameEngine(random = Random(11))
        val s1 = solo.update(TrackingSnapshot(timestampMs = 100L, isFrontCamera = false))
        assertEquals(2, s1.cornerTargets.size)
        assertEquals("Màn 1 phải có Thủ Môn AI", true, s1.keeper.active)

        solo.advanceToNextStage()
        val s2 = solo.update(TrackingSnapshot(timestampMs = 150L, isFrontCamera = false))
        assertEquals("Màn 2 phải có Thủ Môn AI", true, s2.keeper.active)

        solo.advanceToNextStage()
        val s3 = solo.update(TrackingSnapshot(timestampMs = 200L, isFrontCamera = false))
        assertEquals("Màn 3 phải có Hàng Rào cầu thủ", 1, s3.walls.size)

        // 2. Kiểm tra chế độ 2P Đá Luân Lưu 11m: P1 gẩy tay sút 1 phát -> tự đổi lượt sang P2!
        val shootout = SoccerGameEngine(random = Random(11))
        shootout.setTwoPlayerMode(true)
        var t = 1_000L
        val init = shootout.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        assertEquals(true, init.hud.isTwoPlayer)
        assertEquals(1, init.hud.activeTurnPlayer)
        assertEquals(5, init.hud.orbValue)

        // P1 giơ tay ổn định (200ms) rồi gẩy lên hướng góc trái -> Tiền đạo chạy đà (0.38s) rồi sút bóng!
        t += 40L
        shootout.update(TrackingSnapshot(hands = listOf(handAtTip(0.50f, 0.78f)), timestampMs = t, isFrontCamera = false))
        t += 240L
        shootout.update(TrackingSnapshot(hands = listOf(handAtTip(0.50f, 0.76f)), timestampMs = t, isFrontCamera = false))
        t += 70L
        var state = shootout.update(TrackingSnapshot(hands = listOf(handAtTip(0.32f, 0.50f)), timestampMs = t, isFrontCamera = false))
        assertTrue("Ngay sau khi gẩy tay Tiền đạo phải chạy đà", state.striker.isRunning)

        // Cho Tiền đạo chạy đà hết 0.38s để vung chân sút bóng đi
        repeat(15) {
            if (state.isBallInFlight) return@repeat
            t += 40L
            state = shootout.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        }
        assertTrue("Sau chạy đà bóng phải bay đi", state.isBallInFlight)
        assertEquals("P1 giảm 1 bóng sau cú sút", 4, state.hud.orbValue)

        // Chờ bóng kết thúc quỹ đạo -> phải tự chuyển sang lượt P2!
        repeat(90) {
            if (!state.isBallInFlight) return@repeat
            t += 40L
            state = shootout.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        }
        assertEquals("Sau cú sút của P1 phải tự đổi sang lượt P2", 2, state.hud.activeTurnPlayer)
    }

    @Test
    fun goalkeeperTimedChoiceStaysStillIfNoPointAndRunsUpBeforeKickingWhenPointed() {
        // 1. Không trỏ hướng sau 3 giây -> Bot chạy đà sút, Thủ môn ĐỨNG YÊN ở giữa!
        val idleEngine = GoalkeeperGameEngine(random = Random(55))
        var t = 1_000L
        var st = idleEngine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        assertEquals(KeeperRoundPhase.CHOOSING_DIVE, st.roundPhase)

        repeat(80) { // > 3.0s
            t += 40L
            st = idleEngine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        }
        assertTrue("Hết 3 giây phải chuyển sang chạy đà hoặc bóng bay", st.roundPhase != KeeperRoundPhase.CHOOSING_DIVE)
        repeat(35) {
            t += 40L
            st = idleEngine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        }
        assertEquals("Không trỏ hướng thì thủ môn phải ĐỨNG YÊN (IDLE)", KeeperPose.IDLE, st.keeper.pose)

        // 2. Trỏ hướng góc phải -> Tiền đạo chạy đà -> Bóng bay -> Thủ môn bay người sang phải!
        val diveEngine = GoalkeeperGameEngine(random = Random(55))
        var t2 = 1_000L
        diveEngine.update(TrackingSnapshot(timestampMs = t2, isFrontCamera = false))
        diveEngine.enqueueKeeperDive(0.74f, 0.30f)
        t2 += 40L
        var ds = diveEngine.update(TrackingSnapshot(timestampMs = t2, isFrontCamera = false))
        assertEquals("Chọn góc xong phải vào pha Tiền đạo chạy đà", KeeperRoundPhase.STRIKER_RUNUP, ds.roundPhase)
        assertEquals(true, ds.striker.isRunning)

        repeat(35) {
            t2 += 40L
            ds = diveEngine.update(TrackingSnapshot(timestampMs = t2, isFrontCamera = false))
            if (ds.keeper.pose == KeeperPose.DIVING) return@repeat
        }
        assertEquals("Khi bóng rời chân sút thủ môn phải bay người (DIVING)", KeeperPose.DIVING, ds.keeper.pose)
        assertEquals(true, ds.keeper.facingRight)
    }

    @Test
    fun goalkeeperTwoPlayerOpenPalmAimsAndClosedFistLocksCornerThenP2FlicksToKick() {
        val engine = GoalkeeperGameEngine(random = Random(99))
        engine.setTwoPlayerMode(true)
        var t = 1_000L

        // 1. P1 xòe bàn tay rê ở góc trái -> tâm ngắm bám theo nhưng CHƯA khóa góc!
        var st = engine.update(TrackingSnapshot(hands = listOf(simpleHand(0.28f, 0.34f, fist = false)), timestampMs = t, isFrontCamera = false))
        t += 120L
        st = engine.update(TrackingSnapshot(hands = listOf(simpleHand(0.28f, 0.34f, fist = false)), timestampMs = t, isFrontCamera = false))
        assertEquals("Xòe bàn tay chỉ rê chọn góc, chưa khóa", KeeperRoundPhase.CHOOSING_DIVE, st.roundPhase)
        assertEquals(true, st.hasSelectedDive)
        assertEquals(false, st.diveLocked)

        // 2. P1 NẮM BÀN TAY LẠI (fist = true) tại góc trái -> KHÓA KÍN GÓC BẮT LUÔN & chuyển sang lượt P2!
        repeat(3) {
            if (st.roundPhase == KeeperRoundPhase.WAITING_P2_KICK) return@repeat
            t += 40L
            st = engine.update(TrackingSnapshot(hands = listOf(simpleHand(0.28f, 0.34f, fist = true)), timestampMs = t, isFrontCamera = false))
        }
        assertEquals("Nắm bàn tay phải khóa góc luôn và chuyển sang WAITING_P2_KICK", KeeperRoundPhase.WAITING_P2_KICK, st.roundPhase)
        assertEquals(2, st.hud.activeTurnPlayer)
        assertEquals(true, st.diveLocked)

        // 3. Chờ hết 450ms chống chạm nhầm tay P1 rút ra -> P2 vuốt ngón tay hướng lên để sút -> Tiền đạo chạy đà & Thủ môn bay góc trái!
        t += 500L
        engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.50f, 0.78f)), timestampMs = t, isFrontCamera = false))
        t += 70L
        st = engine.update(TrackingSnapshot(hands = listOf(handAtTip(0.32f, 0.50f)), timestampMs = t, isFrontCamera = false))
        assertEquals("Sau khi P2 vuốt ngón tay phải sang pha Tiền đạo chạy đà", KeeperRoundPhase.STRIKER_RUNUP, st.roundPhase)
        assertEquals(true, st.striker.isRunning)

        repeat(40) {
            t += 40L
            st = engine.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
            if (st.keeper.pose == KeeperPose.DIVING) return@repeat
        }
        assertEquals("Khi P2 sút, Thủ môn P1 phải bay ra góc đã nắm tay", KeeperPose.DIVING, st.keeper.pose)
        assertEquals("P1 đã nắm tay ở góc trái nên phải bay sang trái", false, st.keeper.facingRight)
    }

    @Test
    fun pullDownTriggersLowDrivenShotPullUpTriggersLoftedAndKeeperStaysUntilKick() {
        // 1. Trong Đá Bóng: trước khi sút Thủ môn AI đứng yên ở giữa vạch vôi (diveDir == 0)
        val soccer = SoccerGameEngine(random = Random(33))
        var t = 1_000L
        var before = soccer.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        repeat(15) {
            t += 40L
            before = soccer.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        }
        assertEquals("Trước khi sút thủ môn phải đứng yên ở giữa vạch vôi", 0.50f, before.keeper.x, 0.01f)
        assertEquals(0f, before.keeper.diveDir, 0.001f)

        // Kéo ngón tay XUỐNG chéo phải (dy > 0) -> SÚT SỆT sát mặt cỏ!
        t += 40L
        soccer.update(TrackingSnapshot(hands = listOf(handAtTip(0.48f, 0.55f)), timestampMs = t, isFrontCamera = false))
        t += 240L
        soccer.update(TrackingSnapshot(hands = listOf(handAtTip(0.48f, 0.55f)), timestampMs = t, isFrontCamera = false))
        t += 70L
        var ss = soccer.update(TrackingSnapshot(hands = listOf(handAtTip(0.62f, 0.72f)), timestampMs = t, isFrontCamera = false))
        assertTrue("Kéo xuống phải cho tiền đạo chạy đà sút sệt", ss.striker.isRunning)

        repeat(15) {
            if (ss.isBallInFlight) return@repeat
            t += 40L
            ss = soccer.update(TrackingSnapshot(timestampMs = t, isFrontCamera = false))
        }
        assertTrue("Bóng phải đang bay sau khi chạy đà", ss.isBallInFlight)
        assertEquals("Kéo xuống phải ra cú SÚT SỆT (isLowShot = true)", true, ss.isLowShot)
        assertTrue("Kéo chéo phải phải khiến bóng bay sang PHẢI (ballVx > 0)", ss.ballVx > 0.10f)
        assertTrue("Sút sệt phải bám sát mặt cỏ (ballElevation <= 0.01)", ss.ballElevation <= 0.01f)

        // 2. Trong Bắt Gôn 2P: P1 khóa góc -> P2 kéo ngón tay XUỐNG chéo phải -> bóng bay SÚT SỆT sang PHẢI & qua hẳn vạch vôi (targetY <= 0.42)!
        val gk = GoalkeeperGameEngine(random = Random(33))
        gk.setTwoPlayerMode(true)
        var t2 = 2_000L
        gk.update(TrackingSnapshot(timestampMs = t2, isFrontCamera = false))
        gk.enqueueKeeperDive(0.72f, 0.40f)
        t2 += 500L
        gk.update(TrackingSnapshot(hands = listOf(handAtTip(0.48f, 0.55f)), timestampMs = t2, isFrontCamera = false))
        t2 += 70L
        var gs = gk.update(TrackingSnapshot(hands = listOf(handAtTip(0.62f, 0.72f)), timestampMs = t2, isFrontCamera = false))
        repeat(25) {
            if (gs.shots.isNotEmpty()) return@repeat
            t2 += 40L
            gs = gk.update(TrackingSnapshot(timestampMs = t2, isFrontCamera = false))
        }
        assertTrue("Phải sinh cú sút từ P2", gs.shots.isNotEmpty())
        assertEquals("P2 kéo xuống phải ra SÚT SỆT", true, gs.shots.first().isLowDriven)
        assertTrue("P2 kéo chéo phải thì đích bóng phải ở nửa phải (targetX > 0.58)", gs.shots.first().targetX > 0.58f)
        assertTrue("Đích bóng sút sệt phải nằm qua vạch vôi bên trong lưới (targetY <= 0.42)", gs.shots.first().targetY <= 0.42f)
        assertTrue("Sút sệt phải có độ vồng sát mặt cỏ (arcHeight <= 0.02)", gs.shots.first().arcHeight <= 0.02f)
    }
}
