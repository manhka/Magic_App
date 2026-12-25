package com.example.handtrackingmagiceffect.engine.vfx

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.handtrackingmagiceffect.domain.catalog.ExperienceCatalog
import com.example.handtrackingmagiceffect.domain.game.AiKeeperState
import com.example.handtrackingmagiceffect.domain.game.DivingKeeperActor
import com.example.handtrackingmagiceffect.domain.game.GoalCornerTarget
import com.example.handtrackingmagiceffect.domain.game.GoalkeeperState
import com.example.handtrackingmagiceffect.domain.game.KeeperPose
import com.example.handtrackingmagiceffect.domain.game.KeeperRoundPhase
import com.example.handtrackingmagiceffect.domain.game.ShotKind
import com.example.handtrackingmagiceffect.domain.game.SoccerGameState
import com.example.handtrackingmagiceffect.domain.game.SportsPopEvent
import com.example.handtrackingmagiceffect.domain.game.StrikerActorState
import com.example.handtrackingmagiceffect.domain.game.WallBlocker
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.domain.model.SelectedLoadout
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import com.example.handtrackingmagiceffect.engine.sprite.SoccerSpritePack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Bộ vẽ đồ họa 60 FPS chuyên biệt cho cả 2 game Thể Thao (**Bắt Gôn AR** & **Đá Bóng Sút Phạt 11m**):
 * - Dựng sẵn (Pre-render Bitmap Cache) **Sân Vận Động Cúp C1 Ban Đêm** có dàn đèn pha & thảm cỏ sọc 3D,
 *   kết hợp [HandCutoutBackgroundRenderer] để CHỈ để lộ bàn tay thật khi bật chế độ Nền Sân Vận Động!
 * - Dựng sẵn **Sprite Bóng Đá 3D** (Cổ Điển lục giác, Lửa, Plasma, Vàng, Bẫy Gai Đỏ) và **Găng Tay Thủ Môn 3D**
 *   (Neon, Rồng, Băng) -> 0 cấp phát Shader mỗi khung hình, mượt tuyệt đối không giật lag!
 */
class StadiumSportsRenderer(
    private val drawUtils: VfxDrawingUtils,
    private val particlePool: ParticlePool,
) {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dstRect = RectF()
    private val chalkPath = Path()
    private val chalkArcRect = RectF()
    private val random = Random(3030)

    private val handCutout = HandCutoutBackgroundRenderer()
    private var cachedStadiumBg: Bitmap? = null
    private var cachedBgW = 0
    private var cachedBgH = 0

    private val ballCache = HashMap<String, Bitmap>(8)
    private val gloveCache = HashMap<String, Bitmap>(4)

    // =========================================================================
    // 1. RENDER GAME BẮT GÔN AR (GOALKEEPER)
    // =========================================================================

    fun renderGoalkeeper(
        canvas: Canvas,
        width: Float,
        height: Float,
        mode: ExperienceMode,
        loadout: SelectedLoadout,
        state: GoalkeeperState,
        snapshot: TrackingSnapshot,
        soccerSprites: SoccerSpritePack?,
        useVirtualBackground: Boolean,
        nowMs: Long,
    ) {
        val ballOpt = ExperienceCatalog.findLoadoutOption(mode, loadout.primaryId)
        val gloveOpt = ExperienceCatalog.findLoadoutOption(mode, loadout.secondaryId)
        val ballSkinId = ballOpt?.id ?: "ball_classic"
        val glovePrimary = (gloveOpt?.primaryColorHex ?: 0xFF00E676).toInt()
        val shortSide = minOf(width, height)

        // 0. Tùy chọn Nền Sân Vận Động Đêm (mặc định tắt để hiện trực tiếp trên camera thật!)
        if (useVirtualBackground) {
            ensureStadiumBackground(width.roundToInt(), height.roundToInt())
            handCutout.render(canvas, width, height, snapshot.hands, snapshot.isFrontCamera)
        }

        emitSportsPops(width, height, state.popEvents)

        canvas.save()
        if (state.screenShake > 0.05f) {
            val mag = state.screenShake * 15f
            canvas.translate((random.nextFloat() - 0.5f) * mag, (random.nextFloat() - 0.5f) * mag)
        }

        // 1. Khung thành 2.5D thu gọn nằm trọn trong vùng hiển thị an toàn (thấy rõ đủ 2 cột dọc + xà ngang!)
        val goalW = width * 0.56f
        val goalH = (goalW / GOAL_ASPECT_RATIO).coerceIn(height * 0.22f, height * 0.34f)
        val gLeft = (width - goalW) * 0.5f
        val gRight = gLeft + goalW
        val gTop = height * 0.22f
        val gBot = gTop + goalH

        // 1A. Vạch vôi sân cỏ 2.5D (Vạch cầu môn, vùng 5m50, 16m50, cung chữ D & chấm phạt đền 11m!)
        drawPitchChalkLines(
            canvas = canvas,
            width = width,
            height = height,
            shortSide = shortSide,
            gLeft = gLeft,
            gRight = gRight,
            gBot = gBot,
            spotY = height * 0.76f,
        )

        drawGoalSpriteOrFallback(
            canvas = canvas,
            left = gLeft,
            top = gTop,
            right = gRight,
            bottom = gBot,
            ripple = state.netRipple,
            accentColor = glovePrimary,
            goalBitmap = soccerSprites?.goalFrame,
            nowMs = nowMs,
        )

        // 2. Tâm ngắm góc bay của Thủ môn:
        //    - Ở 1P: hiện cả lúc chọn góc & chạy đà.
        //    - Ở 2P: CHỈ hiện khi P1 đang chọn góc (`CHOOSING_DIVE`), ẨN KÍN ngay sau khi P1 bấm Xác Nhận để P2 không nhìn lén!
        val showReticle = state.roundPhase == KeeperRoundPhase.CHOOSING_DIVE ||
            (!state.hud.isTwoPlayer && state.roundPhase == KeeperRoundPhase.STRIKER_RUNUP)
        if (showReticle) {
            if (state.hasSelectedDive) {
                val sx = state.selectedDiveX * width
                val sy = state.selectedDiveY * height
                val retColor = if (state.diveLocked) 0xFFFFEA00.toInt() else 0xFF00E5FF.toInt()
                val rPulse = (shortSide * 0.048f) * (1f + sin(nowMs / 160.0).toFloat() * 0.10f)
                strokePaint.color = retColor
                strokePaint.strokeWidth = 5f
                canvas.drawCircle(sx, sy, rPulse, strokePaint)
                canvas.drawLine(sx - rPulse * 1.3f, sy, sx - rPulse * 0.45f, sy, strokePaint)
                canvas.drawLine(sx + rPulse * 0.45f, sy, sx + rPulse * 1.3f, sy, strokePaint)
                canvas.drawLine(sx, sy - rPulse * 1.3f, sx, sy - rPulse * 0.45f, strokePaint)
                canvas.drawLine(sx, sy + rPulse * 0.45f, sx, sy + rPulse * 1.3f, strokePaint)
                fillPaint.color = Color.WHITE
                canvas.drawCircle(sx, sy, 6f, fillPaint)
            }
            // Vòng đếm ngược gọn đẹp ở giữa khung thành (chỉ ở 1P vs Bot)
            if (state.roundPhase == KeeperRoundPhase.CHOOSING_DIVE && !state.hud.isTwoPlayer) {
                val frac = (state.chooseSecondsLeft / 3.0f).coerceIn(0f, 1f)
                val cx = width * 0.50f
                val cy = gTop - 26f
                val r = 20f
                strokePaint.color = 0x55FFFFFF
                strokePaint.strokeWidth = 5f
                canvas.drawCircle(cx, cy, r, strokePaint)
                strokePaint.color = if (state.hasSelectedDive) 0xFFFFEA00.toInt() else 0xFF00E5FF.toInt()
                canvas.drawArc(cx - r, cy - r, cx + r, cy + r, -90f, 360f * frac, false, strokePaint)
            }
        }

        // 2A. Vệt di chuyển ngón tay của P2 khi đến lượt vuốt sút (`WAITING_P2_KICK`)!
        if (state.roundPhase == KeeperRoundPhase.WAITING_P2_KICK && state.handTrail.size >= 2) {
            val trailColor = 0xFFFF6D2D.toInt()
            for (i in 1 until state.handTrail.size) {
                val t = i.toFloat() / state.handTrail.size
                val (x0, y0) = state.handTrail[i - 1]
                val (x1, y1) = state.handTrail[i]
                strokePaint.color = drawUtils.withAlpha(trailColor, (t * 200f).toInt())
                strokePaint.strokeWidth = 4f + t * 14f
                canvas.drawLine(x0 * width, y0 * height, x1 * width, y1 * height, strokePaint)
                strokePaint.color = drawUtils.withAlpha(Color.WHITE, (t * 235f).toInt())
                strokePaint.strokeWidth = 2f + t * 5f
                canvas.drawLine(x0 * width, y0 * height, x1 * width, y1 * height, strokePaint)
            }
            val (lx, ly) = state.handTrail.last()
            drawUtils.drawGlowingOrb(canvas, lx * width, ly * height, 22f, trailColor, Color.WHITE, 0.72f)
        }

        // 2B. Vòng sóng chấm tay (Tap Ripple) khi khóa góc bay!
        for (rip in state.tapRipples) {
            val p = (rip.ageSeconds / rip.lifetimeSeconds).coerceIn(0f, 1f)
            val alpha = ((1f - p) * 230f).toInt().coerceIn(0, 255)
            val rx = rip.x * width
            val ry = rip.y * height
            strokePaint.color = drawUtils.withAlpha(0xFF00E5FF.toInt(), alpha)
            strokePaint.strokeWidth = 6f * (1f - p * 0.5f)
            canvas.drawCircle(rx, ry, 18f + p * 56f, strokePaint)
            fillPaint.color = drawUtils.withAlpha(Color.WHITE, (alpha * 0.6f).toInt())
            canvas.drawCircle(rx, ry, 8f * (1f - p), fillPaint)
        }

        // 3. Vòng tâm ngắm dự báo điểm rơi của từng cú sút (chỉ hiện khi bóng đã bay)
        for (shot in state.shots) {
            val tx = shot.targetX * width
            val ty = shot.targetY * height
            val ringR = (shortSide * (0.056f - shot.depth * 0.018f)).coerceIn(18f, 48f)
            val ringColor = when (shot.kind) {
                ShotKind.TRAP_BOMB -> 0xFFFF1744.toInt()
                ShotKind.GOLDEN -> 0xFFFFD54F.toInt()
                ShotKind.CURVE_FIRE -> 0xFFFF6D2D.toInt()
                ShotKind.NORMAL -> 0xFF00E5FF.toInt()
            }
            strokePaint.color = drawUtils.withAlpha(ringColor, (80 + shot.depth * 145).toInt().coerceIn(0, 225))
            strokePaint.strokeWidth = if (shot.depth >= 0.62f) 4.5f else 2.5f
            canvas.drawCircle(tx, ty, ringR, strokePaint)
        }

        // 4. NHÂN VẬT THỦ MÔN BAY NGƯỜI (`keeper_idle.png` / `keeper_dive.png`) đứng ngang vạch vôi cầu môn!
        drawSpriteGoalkeeper(
            canvas = canvas,
            width = width,
            height = height,
            shortSide = shortSide,
            goalBottomY = gBot,
            keeper = state.keeper,
            sprites = soccerSprites,
            nowMs = nowMs,
        )

        // 5. Vệt vuốt sút ở chấm 11m
        for (sw in state.strikerSwipes) {
            val p = (sw.ageSeconds / sw.lifetimeSeconds).coerceIn(0f, 1f)
            val alpha = ((1f - p) * 240f).toInt().coerceIn(0, 255)
            strokePaint.color = drawUtils.withAlpha(0xFFFF6D2D.toInt(), (alpha * 0.55f).toInt())
            strokePaint.strokeWidth = 20f * (1f - p * 0.4f)
            canvas.drawLine(sw.startX * width, sw.startY * height, sw.endX * width, sw.endY * height, strokePaint)
            strokePaint.color = drawUtils.withAlpha(Color.WHITE, alpha)
            strokePaint.strokeWidth = 6f * (1f - p * 0.4f)
            canvas.drawLine(sw.startX * width, sw.startY * height, sw.endX * width, sw.endY * height, strokePaint)
        }

        // Quả bóng nhỏ gọn sắc nét nằm trên chấm 11m trong lúc chọn góc & Tiền đạo chạy đà!
        val spin = (nowMs % 3600L) * 0.55f
        val spotBallR = (shortSide * 0.044f).coerceIn(22f, 44f)
        if (state.showSpotBall) {
            val spotX = width * 0.50f
            val spotY = height * 0.76f
            fillPaint.color = 0x55000000
            canvas.drawOval(spotX - spotBallR * 0.85f, spotY + spotBallR * 0.65f, spotX + spotBallR * 0.85f, spotY + spotBallR * 1.05f, fillPaint)
            drawCachedBall(canvas, spotX, spotY, spotBallR, ballSkinId, (nowMs % 3600L) * 0.08f, soccerSprites?.soccerBall)
        }

        // 6. Quả bóng đã bị thủ môn bay người đấm bật ra ngoài
        for (db in state.deflectedBalls) {
            val skin = skinForShotKind(db.kind, ballSkinId)
            val alpha = ((1f - db.ageSeconds / db.lifetimeSeconds) * 255f).toInt().coerceIn(0, 255)
            bitmapPaint.alpha = alpha
            drawCachedBall(canvas, db.x * width, db.y * height, (shortSide * 0.036f).coerceIn(18f, 38f), skin, spin * 1.4f, soccerSprites?.soccerBall)
            bitmapPaint.alpha = 255
        }

        // 7. Các quả bóng đang bay về khung thành (có bóng đổ 3D tách rõ Sút sệt sát cỏ & Sút bổng trên không!)
        for (shot in state.shots) {
            val bx = shot.x * width
            val by = shot.y * height
            val groundY = shot.groundY * height
            val r = (shortSide * (0.046f - shot.depth * 0.015f)).coerceIn(19f, 46f)
            val skin = skinForShotKind(shot.kind, ballSkinId)

            // Bóng đổ trên mặt sân: sút sệt dính sát đáy bóng; sút bổng tách xa dưới đất để thấy rõ độ cao!
            val heightGap = ((groundY - by) / (height * 0.14f)).coerceIn(0f, 1f)
            val shadowScale = (1f - heightGap * 0.38f).coerceIn(0.55f, 1f)
            val shadowAlpha = (120 - heightGap * 55).toInt().coerceIn(50, 130)
            fillPaint.color = Color.argb(shadowAlpha, 0, 0, 0)
            canvas.drawOval(
                bx - r * 0.88f * shadowScale,
                groundY + r * 0.52f,
                bx + r * 0.88f * shadowScale,
                groundY + r * 0.92f,
                fillPaint,
            )

            // Vệt lướt cỏ & tia bụi trắng-xanh cho cú SÚT SỆT!
            if (shot.isLowDriven) {
                val tailX = bx + (width * 0.50f - bx) * 0.22f
                val tailY = groundY + (height * 0.76f - groundY) * 0.22f
                strokePaint.color = 0x88B2FF59.toInt()
                strokePaint.strokeWidth = r * 0.55f
                canvas.drawLine(tailX, tailY + r * 0.45f, bx, groundY + r * 0.45f, strokePaint)
                strokePaint.color = 0xCCFFFFFF.toInt()
                strokePaint.strokeWidth = r * 0.22f
                canvas.drawLine(tailX, tailY + r * 0.48f, bx, groundY + r * 0.48f, strokePaint)
            }

            if (shot.kind == ShotKind.CURVE_FIRE || shot.kind == ShotKind.GOLDEN) {
                val trailCol = if (shot.kind == ShotKind.GOLDEN) 0xFFFFD54F.toInt() else 0xFFFF6D2D.toInt()
                drawUtils.drawGlowingOrb(canvas, bx, by, r * 1.45f, trailCol, Color.WHITE, 0.52f)
            }

            drawCachedBall(canvas, bx, by, r, skin, if (shot.isLowDriven) spin * 1.45f else spin, soccerSprites?.soccerBall)

            if (shot.depth >= 0.62f && shot.kind == ShotKind.TRAP_BOMB) {
                strokePaint.color = drawUtils.withAlpha(0xFFFF1744.toInt(), 230)
                strokePaint.strokeWidth = 4f
                canvas.drawCircle(bx, by, r * 1.28f, strokePaint)
            }
        }

        // 8. Nhân vật Tiền Đạo số 10 đứng lấy đà & vung chân sút ở chấm phạt đền phía dưới!
        drawSpriteStriker(
            canvas = canvas,
            width = width,
            height = height,
            shortSide = shortSide,
            striker = state.striker,
            sprites = soccerSprites,
            nowMs = nowMs,
        )

        // 9. Chữ nổi điểm & combo hoạt hình vàng-đỏ
        drawFloatingTexts(canvas, width, height, shortSide, state.floatingTexts)

        canvas.restore()
    }

    // =========================================================================
    // 2. RENDER GAME ĐÁ BÓNG SÚT PHẠT & ĐÁNH ĐẦU (SOCCER KICK 1P/2P)
    // =========================================================================

    fun renderSoccerKick(
        canvas: Canvas,
        width: Float,
        height: Float,
        mode: ExperienceMode,
        loadout: SelectedLoadout,
        state: SoccerGameState,
        snapshot: TrackingSnapshot,
        soccerSprites: SoccerSpritePack?,
        useVirtualBackground: Boolean,
        nowMs: Long,
    ) {
        val ballOpt = ExperienceCatalog.findLoadoutOption(mode, loadout.primaryId)
        val ballSkinId = ballOpt?.id ?: "ball_classic"
        val trailColor = (ballOpt?.primaryColorHex ?: 0xFF00E5FF).toInt()
        val shortSide = minOf(width, height)

        if (useVirtualBackground) {
            ensureStadiumBackground(width.roundToInt(), height.roundToInt())
            handCutout.render(canvas, width, height, snapshot.hands, snapshot.isFrontCamera)
        }

        emitSportsPops(width, height, state.popEvents)

        canvas.save()
        if (state.screenShake > 0.05f) {
            val mag = state.screenShake * 15f
            canvas.translate((random.nextFloat() - 0.5f) * mag, (random.nextFloat() - 0.5f) * mag)
        }

        // 1. Khung thành 2.5D thu gọn nằm trọn trong vùng hiển thị an toàn (vạch vôi ổn định tại ~0.38..0.41 -> bóng qua hẳn vạch vôi mới tính vào!)
        val goalW = (state.goalHalfWidth * 2f) * width
        val goalH = (goalW / GOAL_ASPECT_RATIO).coerceIn(height * 0.21f, height * 0.24f)
        val gLeft = state.goalCenterX * width - goalW * 0.5f
        val gRight = gLeft + goalW
        val gTop = height * 0.17f
        val gBot = gTop + goalH

        // 1A. Vạch vôi sân cỏ 2.5D (Vạch cầu môn, vùng 5m50, 16m50, cung chữ D & chấm phạt đền 11m!)
        drawPitchChalkLines(
            canvas = canvas,
            width = width,
            height = height,
            shortSide = shortSide,
            gLeft = gLeft,
            gRight = gRight,
            gBot = gBot,
            spotY = height * 0.76f,
        )

        drawGoalSpriteOrFallback(
            canvas = canvas,
            left = gLeft,
            top = gTop,
            right = gRight,
            bottom = gBot,
            ripple = state.netRipple,
            accentColor = 0xFF00E676.toInt(),
            goalBitmap = soccerSprites?.goalFrame,
            nowMs = nowMs,
        )

        // 2. Bia thưởng Góc Chữ A (+30đ • +1⚽) trong khung thành
        for (t in state.cornerTargets) {
            drawCornerBullseye(canvas, t.x * width, t.y * height, (t.radius * shortSide).coerceIn(28f, 52f), nowMs)
        }

        // 3. Thủ môn AI đứng canh ngang vạch vôi & chỉ bay người đoán góc khi bạn sút!
        if (state.keeper.active) {
            drawAiSpriteGoalkeeper(canvas, width, height, shortSide, gBot, state.keeper, soccerSprites, nowMs)
        }

        // 4. Hàng rào cầu thủ trượt ngang (Màn 3+)
        for (wall in state.walls) {
            drawWallBlocker(canvas, width, height, wall)
        }

        // 5. Dải sáng bám theo chuyển động bàn tay khi gẩy sút
        if (state.handTrail.size >= 2) {
            val accent = if (state.hud.isTwoPlayer && state.hud.activeTurnPlayer == 2) 0xFFFF6D2D.toInt() else 0xFF00E5FF.toInt()
            val cnt = state.handTrail.size - 1
            for (i in 0 until cnt) {
                val frac = (i + 1).toFloat() / cnt
                val p0 = state.handTrail[i]
                val p1 = state.handTrail[i + 1]
                strokePaint.color = drawUtils.withAlpha(accent, (frac * 190).toInt())
                strokePaint.strokeWidth = 18f * frac
                canvas.drawLine(p0.first * width, p0.second * height, p1.first * width, p1.second * height, strokePaint)
                strokePaint.color = drawUtils.withAlpha(Color.WHITE, (frac * 230).toInt())
                strokePaint.strokeWidth = 5f * frac
                canvas.drawLine(p0.first * width, p0.second * height, p1.first * width, p1.second * height, strokePaint)
            }
        }

        // 6. Vòng sáng đánh đầu trên trán người chơi (khi thấy khuôn mặt ở chế độ Camera AR)
        if (!useVirtualBackground) {
            for (face in snapshot.faces) {
                val fx = (if (snapshot.isFrontCamera) 1f - face.foreheadCenter.x else face.foreheadCenter.x) * width
                val fy = face.foreheadCenter.y * height
                strokePaint.color = 0xAA00E676.toInt()
                strokePaint.strokeWidth = 4f
                canvas.drawCircle(fx, fy, 34f, strokePaint)
            }
        }

        // 7. Vệt bóng sút bay vút lên khung thành + Quả bóng 3D thu nhỏ dần theo chiều sâu!
        if (state.ballTrail.size >= 2) {
            val cnt = state.ballTrail.size - 1
            for (i in 0 until cnt) {
                val frac = (i + 1).toFloat() / cnt
                val p0 = state.ballTrail[i]
                val p1 = state.ballTrail[i + 1]
                strokePaint.color = drawUtils.withAlpha(trailColor, (frac * 185).toInt())
                strokePaint.strokeWidth = 26f * frac * (1f - state.ballDepth * 0.4f)
                canvas.drawLine(p0.first * width, p0.second * height, p1.first * width, p1.second * height, strokePaint)
                strokePaint.color = drawUtils.withAlpha(Color.WHITE, (frac * 220).toInt())
                strokePaint.strokeWidth = 8f * frac * (1f - state.ballDepth * 0.4f)
                canvas.drawLine(p0.first * width, p0.second * height, p1.first * width, p1.second * height, strokePaint)
            }
        }

        val bx = state.ballX * width
        val groundBy = state.ballY * height
        val visualBy = groundBy - state.ballElevation * height
        val ballRadius = (shortSide * (0.046f - state.ballDepth * 0.017f)).coerceIn(18f, 45f)

        // Bóng đổ trên mặt sân: đứng yên & sút sệt dính sát đáy bóng; sút bổng tách rõ phía dưới để thấy độ cao!
        val elevFrac = (state.ballElevation / 0.09f).coerceIn(0f, 1f)
        val shadowScale = (1f - elevFrac * 0.35f).coerceIn(0.58f, 1f)
        fillPaint.color = Color.argb((115 - elevFrac * 50).toInt().coerceIn(50, 120), 0, 0, 0)
        canvas.drawOval(
            bx - ballRadius * 0.88f * shadowScale,
            groundBy + ballRadius * 0.62f,
            bx + ballRadius * 0.88f * shadowScale,
            groundBy + ballRadius * 1.00f,
            fillPaint,
        )
        if (!state.isBallInFlight) {
            strokePaint.color = 0x77FFFFFF
            strokePaint.strokeWidth = 2.5f
            canvas.drawOval(bx - ballRadius * 1.18f, groundBy + ballRadius * 0.58f, bx + ballRadius * 1.18f, groundBy + ballRadius * 1.12f, strokePaint)
        } else if (state.isLowShot) {
            // Vệt lướt sát cỏ xanh-trắng cho cú SÚT SỆT!
            val tailX = bx + (width * 0.50f - bx) * 0.24f
            val tailY = groundBy + (height * 0.76f - groundBy) * 0.24f
            strokePaint.color = 0x88B2FF59.toInt()
            strokePaint.strokeWidth = ballRadius * 0.52f
            canvas.drawLine(tailX, tailY + ballRadius * 0.45f, bx, groundBy + ballRadius * 0.45f, strokePaint)
            strokePaint.color = 0xCCFFFFFF.toInt()
            strokePaint.strokeWidth = ballRadius * 0.20f
            canvas.drawLine(tailX, tailY + ballRadius * 0.48f, bx, groundBy + ballRadius * 0.48f, strokePaint)
        }

        val spin = (nowMs % 3600L) * when {
            state.isBallInFlight && state.isLowShot -> 1.45f
            state.isBallInFlight -> 0.9f
            else -> 0.12f
        }
        drawCachedBall(canvas, bx, visualBy, ballRadius, ballSkinId, spin, soccerSprites?.soccerBall)

        // 7B. Nhân vật Tiền Đạo số 10 đứng cạnh chấm 11m & vung chân sút bóng!
        drawSpriteStriker(
            canvas = canvas,
            width = width,
            height = height,
            shortSide = shortSide,
            striker = state.striker,
            sprites = soccerSprites,
            nowMs = nowMs,
        )

        // 8. Chữ điểm & VÀOOO!! nổi rực rỡ
        drawFloatingTexts(canvas, width, height, shortSide, state.floatingTexts)

        canvas.restore()
    }

    // =========================================================================
    // 3. CÁC THÀNH PHẦN ĐỒ HỌA DỰNG SẴN (PRE-RENDERED BITMAPS - 0 LAG!)
    // =========================================================================

    private fun ensureStadiumBackground(w: Int, h: Int) {
        val safeW = w.coerceAtLeast(64)
        val safeH = h.coerceAtLeast(64)
        if (cachedStadiumBg != null && cachedBgW == safeW && cachedBgH == safeH) return
        cachedStadiumBg?.recycle()
        cachedStadiumBg = createNightStadiumBitmap(safeW, safeH)
        cachedBgW = safeW
        cachedBgH = safeH
        handCutout.setBackgroundBitmap(cachedStadiumBg)
    }

    /** Dựng 1 lần duy nhất nền Sân Vận Động Cúp C1 Ban Đêm (bầu trời sao, 4 dàn đèn pha, khán đài bokeh, cỏ sọc 3D!). */
    private fun createNightStadiumBitmap(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val horizonY = hf * 0.44f

        val pf = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val ps = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        // 1. Bầu trời đêm sân vận động xanh tím đậm
        pf.shader = LinearGradient(0f, 0f, 0f, horizonY, 0xFF070C20.toInt(), 0xFF142454.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, wf, horizonY, pf)
        pf.shader = null

        // 2. 4 chùm sáng đèn pha sân vận động tỏa xuống sân
        for (fx in floatArrayOf(0.14f, 0.36f, 0.64f, 0.86f)) {
            val lx = wf * fx
            val ly = hf * 0.14f
            pf.shader = RadialGradient(lx, ly, wf * 0.45f, intArrayOf(0x55B3E5FC, 0x1800E5FF, 0x00000000), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(lx, ly, wf * 0.45f, pf)
            pf.shader = null
            pf.color = 0xFFFFFFFF.toInt()
            c.drawRoundRect(lx - 18f, ly - 7f, lx + 18f, ly + 7f, 4f, 4f, pf)
        }

        // 3. Khán đài tối & đốm sáng khán giả bokeh lung linh
        pf.color = 0xFF0E1530.toInt()
        c.drawRect(0f, horizonY - hf * 0.14f, wf, horizonY, pf)
        val crowdColors = intArrayOf(0x66FFD54F, 0x5500E5FF, 0x55FF5252, 0x55FFFFFF)
        val rng = Random(100)
        for (i in 0 until 75) {
            pf.color = crowdColors[i % crowdColors.size]
            c.drawCircle(rng.nextFloat() * wf, horizonY - hf * 0.12f + rng.nextFloat() * hf * 0.10f, 2.5f + rng.nextFloat() * 3.5f, pf)
        }

        // 4. Bảng quảng cáo điện tử xanh neon dọc chân khán đài
        pf.shader = LinearGradient(0f, horizonY - 12f, wf, horizonY, 0xFF00B0FF.toInt(), 0xFF00E676.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, horizonY - 10f, wf, horizonY, pf)
        pf.shader = null

        // 5. Thảm cỏ sân vận động sọc xanh đậm/nhạt 3D
        val pitchH = hf - horizonY
        val bands = 8
        for (i in 0 until bands) {
            val y0 = horizonY + pitchH * (i.toFloat() / bands)
            val y1 = horizonY + pitchH * ((i + 1).toFloat() / bands)
            pf.color = if (i % 2 == 0) 0xFF1B6B36.toInt() else 0xFF228243.toInt()
            c.drawRect(0f, y0, wf, y1 + 1f, pf)
        }

        // Phủ ánh sáng rọi giữa sân & tối nhẹ 2 bên mép
        pf.shader = RadialGradient(wf * 0.5f, horizonY + pitchH * 0.35f, wf * 0.78f, intArrayOf(0x30FFFFFF, 0x00000000, 0x5504120A), floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, horizonY, wf, hf, pf)
        pf.shader = null

        // 6. Vạch vôi trắng vòng cấm địa 3D chuẩn sân bóng
        ps.color = 0xAAFFFFFF.toInt()
        ps.strokeWidth = 4.5f
        c.drawLine(0f, horizonY + 8f, wf, horizonY + 8f, ps)
        val boxPath = Path().apply {
            moveTo(wf * 0.14f, horizonY + 8f)
            lineTo(wf * 0.04f, horizonY + pitchH * 0.42f)
            lineTo(wf * 0.96f, horizonY + pitchH * 0.42f)
            lineTo(wf * 0.86f, horizonY + 8f)
        }
        c.drawPath(boxPath, ps)
        c.drawArc(
            RectF(wf * 0.30f, horizonY + pitchH * 0.30f, wf * 0.70f, horizonY + pitchH * 0.56f),
            12f, 156f, false, ps,
        )

        return bmp
    }

    /**
     * Vẽ hệ thống **vạch vôi sân cỏ 2.5D** sắc nét nổi rõ ngay cả trên nền Camera AR thật:
     * - Vạch vôi ngang cầu môn (Goal Line) khớp đúng chân 2 cột dọc.
     * - Vùng cấm nhỏ 5m50 & Vùng cấm lớn 16m50 theo phối cảnh xa-gần.
     * - Cung tròn chữ D ngoài vòng cấm + Chấm phạt đền 11m màu trắng rõ nét!
     */
    private fun drawPitchChalkLines(
        canvas: Canvas,
        width: Float,
        height: Float,
        shortSide: Float,
        gLeft: Float,
        gRight: Float,
        gBot: Float,
        spotY: Float,
    ) {
        val goalW = gRight - gLeft
        val cx = (gLeft + gRight) * 0.5f
        val lineY = gBot - shortSide * 0.008f

        // 1. Vùng cấm nhỏ 5m50 (hình thang phối cảnh nối từ vạch cầu môn)
        val box6TopL = (gLeft - goalW * 0.14f).coerceAtLeast(width * 0.08f)
        val box6TopR = (gRight + goalW * 0.14f).coerceAtMost(width * 0.92f)
        val box6BotY = lineY + (spotY - lineY) * 0.34f
        val box6BotL = (box6TopL - width * 0.06f).coerceAtLeast(width * 0.04f)
        val box6BotR = (box6TopR + width * 0.06f).coerceAtMost(width * 0.96f)

        // 2. Vùng cấm lớn 16m50 (bao trọn chấm phạt đền 11m!)
        val box18TopL = (gLeft - goalW * 0.36f).coerceAtLeast(width * 0.04f)
        val box18TopR = (gRight + goalW * 0.36f).coerceAtMost(width * 0.96f)
        val box18BotY = (spotY + height * 0.095f).coerceAtMost(height * 0.89f)
        val box18BotL = (box18TopL - width * 0.14f).coerceAtLeast(width * 0.01f)
        val box18BotR = (box18TopR + width * 0.14f).coerceAtMost(width * 0.99f)

        chalkPath.reset()
        // Vạch vôi ngang cầu môn
        chalkPath.moveTo(width * 0.03f, lineY)
        chalkPath.lineTo(width * 0.97f, lineY)
        // Khung 5m50
        chalkPath.moveTo(box6TopL, lineY)
        chalkPath.lineTo(box6BotL, box6BotY)
        chalkPath.lineTo(box6BotR, box6BotY)
        chalkPath.lineTo(box6TopR, lineY)
        // Khung 16m50
        chalkPath.moveTo(box18TopL, lineY)
        chalkPath.lineTo(box18BotL, box18BotY)
        chalkPath.lineTo(box18BotR, box18BotY)
        chalkPath.lineTo(box18TopR, lineY)

        // Cung tròn chữ D ngoài vòng 16m50
        val arcHalfW = width * 0.24f
        val arcHalfH = height * 0.055f
        chalkArcRect.set(cx - arcHalfW, box18BotY - arcHalfH * 0.35f, cx + arcHalfW, box18BotY + arcHalfH * 1.45f)

        // Pass 1: Đổ bóng tối nhẹ dưới vạch vôi để nhìn rõ trên nền sáng của camera thật
        canvas.save()
        canvas.translate(0f, 2.5f)
        strokePaint.color = 0x58000000
        strokePaint.strokeWidth = 9.5f
        canvas.drawPath(chalkPath, strokePaint)
        canvas.drawArc(chalkArcRect, 14f, 152f, false, strokePaint)
        canvas.restore()

        // Pass 2: Viền phấn trắng tán nhẹ
        strokePaint.color = 0x80FFFFFF.toInt()
        strokePaint.strokeWidth = 7f
        canvas.drawPath(chalkPath, strokePaint)
        canvas.drawArc(chalkArcRect, 14f, 152f, false, strokePaint)

        // Pass 3: Lõi vạch vôi trắng sắc nét
        strokePaint.color = 0xEEFFFFFF.toInt()
        strokePaint.strokeWidth = 3.6f
        canvas.drawPath(chalkPath, strokePaint)
        canvas.drawArc(chalkArcRect, 14f, 152f, false, strokePaint)

        // 3. Chấm phạt đền 11m (oval trắng phối cảnh ngay dưới quả bóng!)
        val spotCenterY = spotY + shortSide * 0.034f
        val spotRx = shortSide * 0.024f
        val spotRy = shortSide * 0.011f
        fillPaint.color = 0x66000000
        canvas.drawOval(cx - spotRx * 1.25f, spotCenterY - spotRy * 1.25f + 2f, cx + spotRx * 1.25f, spotCenterY + spotRy * 1.25f + 2f, fillPaint)
        fillPaint.color = 0xF2FFFFFF.toInt()
        canvas.drawOval(cx - spotRx, spotCenterY - spotRy, cx + spotRx, spotCenterY + spotRy, fillPaint)
    }

    private fun drawCachedBall(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        skinId: String,
        spinDeg: Float,
        spriteBall: Bitmap? = null,
    ) {
        // Dùng ảnh Sprite bóng đá 3D sắc nét `soccer_ball.png` làm lõi chính (riêng bóng gai đỏ dùng sprite cảnh báo!)
        val bmp = if (skinId != "ball_bomb" && spriteBall != null && !spriteBall.isRecycled) {
            if (skinId == "ball_fire" || skinId == "ball_plasma" || skinId == "ball_gold") {
                val aura = when (skinId) {
                    "ball_fire" -> 0xFFFF6D00.toInt()
                    "ball_plasma" -> 0xFF00E5FF.toInt()
                    else -> 0xFFFFD54F.toInt()
                }
                drawUtils.drawGlowingOrb(canvas, cx, cy, radius * 1.38f, aura, Color.WHITE, 0.58f)
            }
            spriteBall
        } else {
            ballCache.getOrPut(skinId) { createStudioBallBitmap(skinId) }
        }
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(spinDeg)
        dstRect.set(-radius, -radius, radius, radius)
        canvas.drawBitmap(bmp, null, dstRect, bitmapPaint)
        canvas.restore()
    }

    /** Dựng sẵn Sprite Bóng Đá 3D sắc nét 128x128 (lục giác đen-trắng, lửa, plasma, vàng, bẫy gai đỏ). */
    private fun createStudioBallBitmap(skinId: String): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size * 0.5f
        val cy = size * 0.5f
        val r = 56f

        val pf = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val ps = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        if (skinId == "ball_bomb") {
            // Bóng Bẫy Gai Đỏ (rất dễ nhận ra để né!)
            pf.color = 0xFFD50000.toInt()
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                val sx = cx + cos(a).toFloat() * (r + 5f)
                val sy = cy + sin(a).toFloat() * (r + 5f)
                val a1 = a - 0.22
                val a2 = a + 0.22
                val spike = Path().apply {
                    moveTo(sx, sy)
                    lineTo(cx + cos(a1).toFloat() * (r * 0.78f), cy + sin(a1).toFloat() * (r * 0.78f))
                    lineTo(cx + cos(a2).toFloat() * (r * 0.78f), cy + sin(a2).toFloat() * (r * 0.78f))
                    close()
                }
                c.drawPath(spike, pf)
            }
            pf.shader = RadialGradient(cx - 18f, cy - 18f, r * 1.4f, intArrayOf(0xFFFF5252.toInt(), 0xFFB71C1C.toInt(), 0xFF3E0000.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r * 0.85f, pf)
            pf.shader = null
            ps.color = 0xFFFFEA00.toInt()
            ps.strokeWidth = 7f
            c.drawLine(cx - 18f, cy - 18f, cx + 18f, cy + 18f, ps)
            c.drawLine(cx + 18f, cy - 18f, cx - 18f, cy + 18f, ps)
            return bmp
        }

        val (cLight, cMid, cDark, panelCol) = when (skinId) {
            "ball_fire" -> arrayOf(0xFFFFF59D.toInt(), 0xFFFF6D00.toInt(), 0xFFBF360C.toInt(), 0xFF3E1200.toInt())
            "ball_plasma" -> arrayOf(0xFFE0F7FA.toInt(), 0xFF00E5FF.toInt(), 0xFF311B92.toInt(), 0xFF0D47A1.toInt())
            "ball_gold" -> arrayOf(0xFFFFFDE7.toInt(), 0xFFFFCA28.toInt(), 0xFFE65100.toInt(), 0xFF8D4E00.toInt())
            else -> arrayOf(0xFFFFFFFF.toInt(), 0xFFECEFF1.toInt(), 0xFF90A4AE.toInt(), 0xFF1A222E.toInt())
        }

        // Thân bóng cầu 3D
        pf.shader = RadialGradient(cx - r * 0.32f, cy - r * 0.34f, r * 1.5f, intArrayOf(cLight, cMid, cDark), floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, pf)
        pf.shader = null

        // Vẽ các ô ngũ giác bóng đá cổ điển cắt gọn bên trong quả bóng
        c.save()
        val clip = Path().apply { addCircle(cx, cy, r - 1f, Path.Direction.CW) }
        c.clipPath(clip)

        pf.color = panelCol
        drawPentagon(c, cx, cy, r * 0.34f, pf)
        ps.color = drawUtils.withAlpha(panelCol, 150)
        ps.strokeWidth = 2.5f
        for (i in 0 until 5) {
            val a = Math.toRadians(i * 72.0 - 90.0)
            val mx = cx + cos(a).toFloat() * r * 0.86f
            val my = cy + sin(a).toFloat() * r * 0.86f
            c.drawLine(cx + cos(a).toFloat() * r * 0.32f, cy + sin(a).toFloat() * r * 0.32f, mx, my, ps)
            drawPentagon(c, mx, my, r * 0.28f, pf)
        }

        // Điểm bóng loáng trên vai bóng
        pf.color = 0xAAFFFFFF.toInt()
        c.drawOval(cx - r * 0.56f, cy - r * 0.58f, cx - r * 0.14f, cy - r * 0.26f, pf)
        c.restore()

        ps.color = 0x88000000.toInt()
        ps.strokeWidth = 3f
        c.drawCircle(cx, cy, r, ps)

        return bmp
    }

    private fun drawPentagon(c: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val p = Path()
        for (i in 0 until 5) {
            val a = Math.toRadians(i * 72.0 - 90.0)
            val px = cx + cos(a).toFloat() * r
            val py = cy + sin(a).toFloat() * r
            if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
        c.drawPath(p, paint)
    }

    private fun drawCachedGlove(canvas: Canvas, cx: Float, cy: Float, sizePx: Float, skinId: String, primary: Int, secondary: Int) {
        val bmp = gloveCache.getOrPut(skinId) { createStudioGloveBitmap(primary, secondary) }
        val half = sizePx * 0.5f
        dstRect.set(cx - half, cy - half, cx + half, cy + half)
        canvas.drawBitmap(bmp, null, dstRect, bitmapPaint)
    }

    /** Dựng sẵn Sprite Găng Tay Thủ Môn 3D có 4 ngón đệm, ngón cái, cổ tay & huy hiệu phát sáng. */
    private fun createStudioGloveBitmap(primary: Int, secondary: Int): Bitmap {
        val size = 148
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size * 0.5f
        val cy = size * 0.54f

        val pf = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val ps = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        // Hào quang năng lượng quanh găng
        pf.shader = RadialGradient(cx, cy, 70f, intArrayOf(drawUtils.withAlpha(primary, 95), 0x00000000), floatArrayOf(0.45f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, 70f, pf)
        pf.shader = null

        // 4 ngón tay đệm trên cùng
        pf.color = Color.WHITE
        ps.color = primary
        ps.strokeWidth = 3.5f
        val fingerOffsets = floatArrayOf(-30f, -10f, 10f, 30f)
        val fingerTops = floatArrayOf(26f, 18f, 20f, 30f)
        for (i in 0 until 4) {
            val fx = cx + fingerOffsets[i]
            val rect = RectF(fx - 10f, fingerTops[i], fx + 10f, cy + 4f)
            c.drawRoundRect(rect, 10f, 10f, pf)
            c.drawRoundRect(rect, 10f, 10f, ps)
        }

        // Ngón cái chìa sang bên trái
        c.save()
        c.rotate(-32f, cx - 38f, cy + 10f)
        val thumbRect = RectF(cx - 56f, cy - 16f, cx - 30f, cy + 20f)
        c.drawRoundRect(thumbRect, 12f, 12f, pf)
        c.drawRoundRect(thumbRect, 12f, 12f, ps)
        c.restore()

        // Lòng bàn tay đệm găng to chắc chắn
        pf.shader = LinearGradient(cx, cy - 16f, cx, cy + 44f, Color.WHITE, 0xFFCFD8DC.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(cx - 42f, cy - 16f, cx + 42f, cy + 42f, 22f, 22f, pf)
        pf.shader = null
        ps.color = primary
        ps.strokeWidth = 4.5f
        c.drawRoundRect(cx - 42f, cy - 16f, cx + 42f, cy + 42f, 22f, 22f, ps)

        // Dây đai dán cổ tay màu nổi
        pf.color = primary
        c.drawRoundRect(cx - 32f, cy + 36f, cx + 32f, cy + 54f, 8f, 8f, pf)
        ps.color = Color.WHITE
        ps.strokeWidth = 2.5f
        c.drawRoundRect(cx - 32f, cy + 36f, cx + 32f, cy + 54f, 8f, 8f, ps)

        // Huy hiệu năng lượng phát sáng ngay giữa lòng găng
        pf.color = secondary
        c.drawCircle(cx, cy + 12f, 15f, pf)
        pf.color = Color.WHITE
        c.drawCircle(cx, cy + 12f, 7f, pf)

        return bmp
    }

    /** Vẽ ảnh Khung Thành 2.5D trong suốt (`goal_frame.png`) có rung nhẹ khi bóng vào lưới. */
    private fun drawGoalSpriteOrFallback(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        ripple: Float,
        accentColor: Int,
        goalBitmap: Bitmap?,
        nowMs: Long,
    ) {
        if (goalBitmap != null && !goalBitmap.isRecycled) {
            val shakeX = if (ripple > 0.05f) sin(nowMs / 32.0).toFloat() * ripple * 10f else 0f
            val shakeY = if (ripple > 0.05f) cos(nowMs / 40.0).toFloat() * ripple * 5f else 0f
            dstRect.set(left + shakeX, top + shakeY, right + shakeX, bottom + shakeY)
            canvas.drawBitmap(goalBitmap, null, dstRect, bitmapPaint)
        } else {
            draw3dGoalFrame(canvas, left, top, right, bottom, ripple, accentColor, nowMs)
        }
    }

    /** Vẽ nhân vật Thủ Môn (đứng canh ngang vạch vôi `keeper_idle.png` hoặc bay người toàn thân `keeper_dive.png` có vệt gió!). */
    private fun drawSpriteGoalkeeper(
        canvas: Canvas,
        width: Float,
        height: Float,
        shortSide: Float,
        goalBottomY: Float,
        keeper: DivingKeeperActor,
        sprites: SoccerSpritePack?,
        nowMs: Long,
    ) {
        val cx = keeper.x * width
        val isDiving = keeper.pose == KeeperPose.DIVING
        val bmp = if (isDiving) sprites?.keeperDive else sprites?.keeperIdle
        val goalLineY = goalBottomY - shortSide * 0.008f

        if (bmp != null && !bmp.isRecycled) {
            val goalW = width * 0.56f
            val drawW = (goalW * if (isDiving) 0.52f else 0.35f).coerceIn(115f, 270f)
            val drawH = drawW * (bmp.height.toFloat() / bmp.width.toFloat())
            val breathY = if (!isDiving) sin(nowMs / 240.0).toFloat() * 3.5f else 0f
            // Khi đứng canh: đặt đôi giày Thủ môn đứng đúng ngang vạch vôi cầu môn (`goalLineY`)!
            val standCenterY = goalLineY - drawH * 0.44f
            val cy = if (isDiving) keeper.y * height else standCenterY

            // Vệt gió & dư ảnh khi Thủ môn lao bay người bắt bóng
            if (isDiving) {
                val homeX = width * 0.50f
                val homeY = standCenterY
                strokePaint.color = 0x5500E5FF
                strokePaint.strokeWidth = (shortSide * 0.065f).coerceIn(30f, 60f)
                canvas.drawLine(homeX, homeY, cx, cy, strokePaint)
                strokePaint.color = 0xAAFFFFFF.toInt()
                strokePaint.strokeWidth = 8f
                canvas.drawLine(homeX, homeY, cx, cy, strokePaint)

                val ghostX = homeX + (cx - homeX) * 0.55f
                val ghostY = homeY + (cy - homeY) * 0.55f
                bitmapPaint.alpha = 95
                canvas.save()
                canvas.translate(ghostX, ghostY)
                if (!keeper.facingRight) {
                    canvas.scale(-1f, 1f)
                    canvas.rotate(-keeper.diveTiltDeg)
                } else {
                    canvas.rotate(keeper.diveTiltDeg)
                }
                dstRect.set(-drawW * 0.46f, -drawH * 0.46f, drawW * 0.46f, drawH * 0.46f)
                canvas.drawBitmap(bmp, null, dstRect, bitmapPaint)
                canvas.restore()
                bitmapPaint.alpha = 255
            } else {
                // Bóng đổ nằm gọn ngay trên vạch vôi dưới chân Thủ môn
                fillPaint.color = 0x60000000
                canvas.drawOval(cx - drawW * 0.34f, goalLineY - 4f, cx + drawW * 0.34f, goalLineY + 12f, fillPaint)
            }

            canvas.save()
            canvas.translate(cx, cy + breathY)
            if (isDiving) {
                if (!keeper.facingRight) {
                    canvas.scale(-1f, 1f)
                    canvas.rotate(-keeper.diveTiltDeg)
                } else {
                    canvas.rotate(keeper.diveTiltDeg)
                }
            }
            dstRect.set(-drawW * 0.5f, -drawH * 0.5f, drawW * 0.5f, drawH * 0.5f)
            canvas.drawBitmap(bmp, null, dstRect, bitmapPaint)
            canvas.restore()
        } else {
            drawAiGoalkeeper(canvas, width, height, shortSide, AiKeeperState(active = true, x = keeper.x, y = keeper.y, diveDir = if (isDiving) (if (keeper.facingRight) 1f else -1f) else 0f))
        }
    }

    /** Vẽ Nhân Vật Tiền Đạo số 10 (`striker_idle.png` / `striker_kick.png`) đứng lấy đà và vung chân sút ở chấm 11m! */
    private fun drawSpriteStriker(
        canvas: Canvas,
        width: Float,
        height: Float,
        shortSide: Float,
        striker: StrikerActorState,
        sprites: SoccerSpritePack?,
        nowMs: Long,
    ) {
        val bmp = if (striker.isKicking) sprites?.strikerKick else sprites?.strikerIdle
        if (bmp == null || bmp.isRecycled) return

        val cx = striker.x * width
        val cy = striker.y * height
        val drawH = (shortSide * if (striker.isKicking) 0.27f else 0.25f).coerceIn(130f, 240f)
        val drawW = drawH * (bmp.width.toFloat() / bmp.height.toFloat())
        val runHop = if (striker.isRunning) -kotlin.math.abs(sin(striker.runProgress * PI * 3.0).toFloat()) * 14f else 0f
        val bobY = when {
            striker.isKicking -> -8f
            striker.isRunning -> runHop
            else -> sin(nowMs / 260.0).toFloat() * 3f
        }

        // Bụi cỏ bay nhẹ dưới gót giày khi Tiền Đạo đang chạy đà lên sút!
        if (striker.isRunning && random.nextFloat() < 0.45f) {
            particlePool.emit(
                x = cx,
                y = cy + drawH * 0.44f,
                vx = (random.nextFloat() - 0.5f) * 65f,
                vy = 45f + random.nextFloat() * 45f,
                size = 7f,
                endSize = 1.5f,
                lifetime = 0.24f,
                color = 0xCCFFF8E1.toInt(),
                gravityY = 120f,
            )
        }

        // Bóng đổ trên mặt sân dưới chân Tiền Đạo
        fillPaint.color = 0x55000000
        canvas.drawOval(cx - drawW * 0.38f, cy + drawH * 0.42f, cx + drawW * 0.38f, cy + drawH * 0.52f, fillPaint)

        // Vầng sáng vàng bùng lên ngay mũi giày khi Tiền Đạo vung chân sút!
        if (striker.isKicking) {
            val footX = cx + (if (striker.facingRight) drawW * 0.36f else -drawW * 0.36f)
            val footY = cy - drawH * 0.08f
            drawUtils.drawGlowingOrb(canvas, footX, footY, 34f, 0xFFFFD54F.toInt(), Color.WHITE, 0.78f)
        }

        canvas.save()
        canvas.translate(cx, cy + bobY)
        if (!striker.facingRight) {
            canvas.scale(-1f, 1f)
        }
        dstRect.set(-drawW * 0.5f, -drawH * 0.5f, drawW * 0.5f, drawH * 0.5f)
        canvas.drawBitmap(bmp, null, dstRect, bitmapPaint)
        canvas.restore()
    }

    /** Vẽ Thủ Môn AI trong game Đá Bóng: đứng canh ngang vạch vôi cầu môn & chỉ bay người đoán góc khi bạn sút! */
    private fun drawAiSpriteGoalkeeper(
        canvas: Canvas,
        width: Float,
        height: Float,
        shortSide: Float,
        goalBottomY: Float,
        keeper: AiKeeperState,
        sprites: SoccerSpritePack?,
        nowMs: Long,
    ) {
        val isDiving = kotlin.math.abs(keeper.diveDir) > 0.2f
        val bmp = if (isDiving) sprites?.keeperDive else sprites?.keeperIdle
        val goalLineY = goalBottomY - shortSide * 0.008f
        if (bmp != null && !bmp.isRecycled) {
            val cx = keeper.x * width
            val goalW = width * 0.56f
            val drawW = (goalW * if (isDiving) 0.50f else 0.33f).coerceIn(110f, 250f)
            val drawH = drawW * (bmp.height.toFloat() / bmp.width.toFloat())
            val breathY = if (!isDiving) sin(nowMs / 220.0).toFloat() * 3f else 0f
            // Đặt đôi giày Thủ môn đứng đúng ngang vạch vôi (`goalLineY`) khi đứng canh!
            val standCenterY = goalLineY - drawH * 0.44f
            val cy = if (isDiving) keeper.y * height else standCenterY

            if (isDiving) {
                val homeX = width * 0.50f
                val homeY = standCenterY
                strokePaint.color = 0x5500E5FF
                strokePaint.strokeWidth = 28f
                canvas.drawLine(homeX, homeY, cx, cy, strokePaint)

                // Dư ảnh mờ sau lưng khi thủ môn AI bay người đoán góc!
                val ghostX = homeX + (cx - homeX) * 0.52f
                val ghostY = homeY + (cy - homeY) * 0.52f
                bitmapPaint.alpha = 90
                canvas.save()
                canvas.translate(ghostX, ghostY)
                if (keeper.diveDir < 0f) {
                    canvas.scale(-1f, 1f)
                    canvas.rotate(-keeper.diveTiltDeg)
                } else {
                    canvas.rotate(keeper.diveTiltDeg)
                }
                dstRect.set(-drawW * 0.46f, -drawH * 0.46f, drawW * 0.46f, drawH * 0.46f)
                canvas.drawBitmap(bmp, null, dstRect, bitmapPaint)
                canvas.restore()
                bitmapPaint.alpha = 255
            } else {
                // Bóng đổ nằm gọn ngay trên vạch vôi dưới chân Thủ môn AI
                fillPaint.color = 0x60000000
                canvas.drawOval(cx - drawW * 0.34f, goalLineY - 4f, cx + drawW * 0.34f, goalLineY + 12f, fillPaint)
            }

            canvas.save()
            canvas.translate(cx, cy + breathY)
            if (isDiving) {
                if (keeper.diveDir < 0f) {
                    canvas.scale(-1f, 1f)
                    canvas.rotate(-keeper.diveTiltDeg)
                } else {
                    canvas.rotate(keeper.diveTiltDeg)
                }
            }
            dstRect.set(-drawW * 0.5f, -drawH * 0.5f, drawW * 0.5f, drawH * 0.5f)
            canvas.drawBitmap(bmp, null, dstRect, bitmapPaint)
            canvas.restore()
        } else {
            drawAiGoalkeeper(canvas, width, height, shortSide, keeper)
        }
    }

    /** Vẽ Khung Thành 3D nhôm trắng + lưới kim cương rung nhẹ khi bóng vào lưới. */
    private fun draw3dGoalFrame(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        ripple: Float,
        accentColor: Int,
        nowMs: Long,
    ) {
        val w = right - left
        val h = bottom - top
        val rippleOff = if (ripple > 0.05f) sin(nowMs / 35.0).toFloat() * ripple * 11f else 0f

        // Nền tối nhẹ bên trong khung thành để lưới trắng nổi bật
        fillPaint.color = 0x36080D1F
        canvas.drawRect(left, top, right, bottom, fillPaint)

        // Lưới khung thành (rung mềm theo ripple)
        strokePaint.color = if (ripple > 0.2f) drawUtils.withAlpha(0xFFFFEA00.toInt(), 180) else 0x55FFFFFF
        strokePaint.strokeWidth = 2f
        val cols = 9
        for (i in 1 until cols) {
            val gx = left + w * (i.toFloat() / cols) + rippleOff * (if (i % 2 == 0) 1f else -0.6f)
            canvas.drawLine(gx, top, gx, bottom, strokePaint)
        }
        val rows = 5
        for (j in 1 until rows) {
            val gy = top + h * (j.toFloat() / rows) + rippleOff * 0.5f
            canvas.drawLine(left, gy, right, gy, strokePaint)
        }

        // Hào quang viền khung thành
        strokePaint.color = drawUtils.withAlpha(accentColor, 110)
        strokePaint.strokeWidth = 18f
        canvas.drawLine(left, bottom, left, top, strokePaint)
        canvas.drawLine(left, top, right, top, strokePaint)
        canvas.drawLine(right, top, right, bottom, strokePaint)

        // Cột dọc & xà ngang nhôm trắng sắc nét
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = 10f
        canvas.drawLine(left, bottom, left, top, strokePaint)
        canvas.drawLine(left, top, right, top, strokePaint)
        canvas.drawLine(right, top, right, bottom, strokePaint)
    }

    /** Vẽ Bia Thưởng Góc Chữ A (+30đ • +1⚽) treo ở 2 góc trên khung thành. */
    private fun drawCornerBullseye(canvas: Canvas, cx: Float, cy: Float, radius: Float, nowMs: Long) {
        val pulse = 1f + sin(nowMs / 240.0).toFloat() * 0.06f
        val r = radius * pulse
        fillPaint.color = 0xE6D50000.toInt()
        canvas.drawCircle(cx, cy, r, fillPaint)
        fillPaint.color = Color.WHITE
        canvas.drawCircle(cx, cy, r * 0.68f, fillPaint)
        fillPaint.color = 0xFFFFD54F.toInt()
        canvas.drawCircle(cx, cy, r * 0.36f, fillPaint)
        strokePaint.color = 0xFFFFEA00.toInt()
        strokePaint.strokeWidth = 3.5f
        canvas.drawCircle(cx, cy, r, strokePaint)
    }

    /** Vẽ Thủ Môn AI đứng canh / bay người cản bóng trong khung thành (Màn 2+ & 2P Luân Lưu). */
    private fun drawAiGoalkeeper(canvas: Canvas, width: Float, height: Float, shortSide: Float, keeper: AiKeeperState) {
        val cx = keeper.x * width
        val cy = keeper.y * height
        val s = (shortSide * 0.11f).coerceIn(54f, 102f)

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(keeper.diveDir * 24f)

        // Áo thủ môn màu cam-vàng nổi bật
        fillPaint.color = 0xFFFF6D00.toInt()
        canvas.drawRoundRect(-s * 0.32f, -s * 0.18f, s * 0.32f, s * 0.42f, 14f, 14f, fillPaint)
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = 3f
        canvas.drawRoundRect(-s * 0.32f, -s * 0.18f, s * 0.32f, s * 0.42f, 14f, 14f, strokePaint)

        // Đầu & tóc thủ môn
        fillPaint.color = 0xFFFFCC80.toInt()
        canvas.drawCircle(0f, -s * 0.42f, s * 0.24f, fillPaint)
        fillPaint.color = 0xFF263238.toInt()
        canvas.drawArc(-s * 0.25f, -s * 0.66f, s * 0.25f, -s * 0.26f, 180f, 180f, true, fillPaint)

        // 2 cánh tay dang rộng đeo găng xanh neon!
        strokePaint.color = 0xFFFF6D00.toInt()
        strokePaint.strokeWidth = s * 0.16f
        canvas.drawLine(-s * 0.30f, -s * 0.05f, -s * 0.72f, -s * 0.22f, strokePaint)
        canvas.drawLine(s * 0.30f, -s * 0.05f, s * 0.72f, -s * 0.22f, strokePaint)

        fillPaint.color = 0xFF00E676.toInt()
        canvas.drawCircle(-s * 0.76f, -s * 0.24f, s * 0.18f, fillPaint)
        canvas.drawCircle(s * 0.76f, -s * 0.24f, s * 0.18f, fillPaint)
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = 3f
        canvas.drawCircle(-s * 0.76f, -s * 0.24f, s * 0.18f, strokePaint)
        canvas.drawCircle(s * 0.76f, -s * 0.24f, s * 0.18f, strokePaint)

        canvas.restore()
    }

    /** Vẽ Hàng Rào Cầu Thủ trượt ngang chắn trước khung thành (Màn 3+). */
    private fun drawWallBlocker(canvas: Canvas, width: Float, height: Float, wall: WallBlocker) {
        val l = (wall.x - wall.halfWidth) * width
        val r = (wall.x + wall.halfWidth) * width
        val t = (wall.y - wall.halfHeight) * height
        val b = (wall.y + wall.halfHeight) * height

        fillPaint.color = 0xDD1565C0.toInt()
        canvas.drawRoundRect(l, t, r, b, 18f, 18f, fillPaint)
        strokePaint.color = 0xFF80D8FF.toInt()
        strokePaint.strokeWidth = 4f
        canvas.drawRoundRect(l, t, r, b, 18f, 18f, strokePaint)

        // 2 hình nộm cầu thủ trên thanh hàng rào
        val midY = (t + b) * 0.5f
        val d1 = l + (r - l) * 0.30f
        val d2 = l + (r - l) * 0.70f
        fillPaint.color = Color.WHITE
        canvas.drawCircle(d1, midY - 6f, 11f, fillPaint)
        canvas.drawCircle(d2, midY - 6f, 11f, fillPaint)
    }

    private fun drawFloatingTexts(
        canvas: Canvas,
        width: Float,
        height: Float,
        shortSide: Float,
        texts: List<com.example.handtrackingmagiceffect.domain.game.FloatingCombatText>,
    ) {
        for (ft in texts) {
            val alpha = ((1f - ft.ageSeconds / ft.lifetimeSeconds) * 255f).toInt().coerceIn(0, 255)
            val tx = ft.x * width
            val ty = ft.y * height
            val size = (shortSide * 0.054f).coerceIn(30f, 50f)
            textPaint.textSize = size
            textPaint.style = Paint.Style.STROKE
            textPaint.strokeWidth = 8f
            textPaint.color = drawUtils.withAlpha(0xFF8E1600.toInt(), alpha)
            canvas.drawText(ft.text, tx, ty, textPaint)

            textPaint.style = Paint.Style.FILL
            textPaint.color = drawUtils.withAlpha(if (ft.text.startsWith("+") || ft.text.startsWith("VÀO")) 0xFFFFEA00.toInt() else ft.color, alpha)
            canvas.drawText(ft.text, tx, ty, textPaint)
        }
    }

    private fun emitSportsPops(width: Float, height: Float, pops: List<SportsPopEvent>) {
        for (pop in pops) {
            val bx = pop.x * width
            val by = pop.y * height
            val count = if (pop.isBad) 18 else 14
            val color = pop.colorHex.toInt()
            repeat(count) { i ->
                val a = random.nextFloat() * 2f * PI.toFloat()
                val speed = 170f + random.nextFloat() * 310f
                particlePool.emit(
                    x = bx, y = by,
                    vx = cos(a) * speed,
                    vy = sin(a) * speed - 60f,
                    size = if (pop.isBad) 12f else 9f,
                    endSize = 2f,
                    lifetime = 0.45f + random.nextFloat() * 0.16f,
                    color = if (i % 3 == 0) Color.WHITE else color,
                    gravityY = 420f,
                )
            }
        }
    }

    private fun skinForShotKind(kind: ShotKind, selectedBallSkin: String): String = when (kind) {
        ShotKind.TRAP_BOMB -> "ball_bomb"
        ShotKind.GOLDEN -> "ball_gold"
        ShotKind.CURVE_FIRE -> "ball_fire"
        ShotKind.NORMAL -> selectedBallSkin
    }

    private companion object {
        const val GOAL_ASPECT_RATIO = 1.875f // Tỷ lệ chuẩn của goal_frame.png (900x480)
    }
}
