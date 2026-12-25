package com.example.handtrackingmagiceffect.engine.vfx

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.handtrackingmagiceffect.domain.catalog.ExperienceCatalog
import com.example.handtrackingmagiceffect.domain.game.BeamClashState
import com.example.handtrackingmagiceffect.domain.game.FallingItemKind
import com.example.handtrackingmagiceffect.domain.game.FingerFighterState
import com.example.handtrackingmagiceffect.domain.game.GoalkeeperState
import com.example.handtrackingmagiceffect.domain.game.KunaiProjectile
import com.example.handtrackingmagiceffect.domain.game.MouthCatchState
import com.example.handtrackingmagiceffect.domain.game.SoccerGameState
import com.example.handtrackingmagiceffect.domain.gesture.ChargeBlastPhase
import com.example.handtrackingmagiceffect.domain.gesture.HandCoordinateMapper
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.domain.model.SelectedLoadout
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import com.example.handtrackingmagiceffect.engine.sprite.FighterAnimState
import com.example.handtrackingmagiceffect.engine.sprite.FighterSpritePack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Bộ vẽ đồ họa AR trực tiếp lên Canvas cho cả 5 Mini-Game tương tác:
 * - Đấu Sĩ Ngón Tay (1P / 2P)
 * - Vo Tròn Xì Chưởng (1P) & Đọ Chưởng (2P)
 * - Bắt Gôn AR (Thủ môn 2 tay)
 * - Đá Bóng & Đánh Đầu AR
 * - Há Miệng Ăn Đồ Rơi (1P / 2P)
 */
class MiniGameCanvasRenderer(
    private val drawUtils: VfxDrawingUtils,
    private val particlePool: ParticlePool,
) {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val random = Random(2026)

    /** Vẽ sàn đấu Đấu Sĩ Ngón Tay bằng Sprite Sheet Ninja thật + Kunai + số sát thương nổi + rung màn hình. */
    fun renderFingerFighter(
        canvas: Canvas,
        width: Float,
        height: Float,
        mode: ExperienceMode,
        loadout: SelectedLoadout,
        state: FingerFighterState,
        spritePack: FighterSpritePack? = null,
    ) {
        val p1Char = ExperienceCatalog.findLoadoutOption(mode, loadout.primaryId)
        val p2Char = ExperienceCatalog.findLoadoutOption(mode, loadout.secondaryId)
        val p1Color = (p1Char?.primaryColorHex ?: 0xFF00E5FF).toInt()
        val p1Sec = (p1Char?.secondaryColorHex ?: 0xFF2979FF).toInt()
        val p2Color = (p2Char?.primaryColorHex ?: 0xFFFF6D2D).toInt()
        val p2Sec = (p2Char?.secondaryColorHex ?: 0xFFFFD54F).toInt()

        // Rung nhẹ màn hình khi có đòn trúng mạnh!
        canvas.save()
        if (state.screenShake > 0.05f) {
            val mag = state.screenShake * 18f
            canvas.translate((random.nextFloat() - 0.5f) * mag, (random.nextFloat() - 0.5f) * mag)
        }

        val shortSide = minOf(width, height)
        val fighterSize = (shortSide * 0.20f).coerceIn(125f, 200f)
        val p1x = state.p1.x * width
        val p1y = state.p1.y * height
        val p2x = state.p2.x * width
        val p2y = state.p2.y * height

        // Vẽ P1 và P2 bằng Ninja Sprite Sheet thật (P1 giữ màu gốc hoặc tint nhẹ, P2 nhuộm sắc tương phản)
        drawFighterEntity(
            canvas = canvas,
            cx = p1x,
            cy = p1y,
            sizePx = fighterSize,
            entity = state.p1,
            primaryColor = p1Color,
            secondaryColor = p1Sec,
            label = "P1 ${p1Char?.shortBadge ?: ""}",
            tintColor = if (p1Char?.id == "ninja_wind") null else p1Color,
            spritePack = spritePack,
        )
        drawFighterEntity(
            canvas = canvas,
            cx = p2x,
            cy = p2y,
            sizePx = fighterSize,
            entity = state.p2,
            primaryColor = p2Color,
            secondaryColor = p2Sec,
            label = if (state.p2.isAiControlled) "BOT" else "P2 ${p2Char?.shortBadge ?: ""}",
            tintColor = p2Color,
            spritePack = spritePack,
        )

        // Vẽ phi tiêu Kunai đang bay giữa 2 đấu sĩ
        drawKunaiProjectiles(canvas, width, height, state.kunais, spritePack, p1Color)

        // Sóng va chạm + tia lửa nổ khi 2 đấu sĩ ra đòn trúng nhau
        if (state.impactFlash > 0.05f) {
            val ix = state.lastImpactX * width
            val iy = state.lastImpactY * height
            val shockRadius = fighterSize * 0.35f * (1.1f + (1f - state.impactFlash) * 1.6f)
            strokePaint.color = drawUtils.withAlpha(0xFFFFEA00.toInt(), (state.impactFlash * 255).toInt())
            strokePaint.strokeWidth = 10f
            canvas.drawCircle(ix, iy, shockRadius, strokePaint)

            if (state.impactFlash > 0.85f) {
                repeat(12) {
                    val a = random.nextFloat() * 2f * PI.toFloat()
                    particlePool.emit(ix, iy, cos(a) * 320f, sin(a) * 320f, 11f, 2f, 0.45f, 0xFFFFEA00.toInt())
                }
            }
        }

        // Vẽ số sát thương nổi (`-20!`, `ĐỠ -10`) bay lên mờ dần
        for (ft in state.floatingTexts) {
            val alpha = ((1f - ft.ageSeconds / ft.lifetimeSeconds) * 255f).toInt().coerceIn(0, 255)
            textPaint.color = drawUtils.withAlpha(ft.color, alpha)
            textPaint.textSize = 44f
            canvas.drawText(ft.text, ft.x * width, ft.y * height, textPaint)
        }

        canvas.restore()

        // Thanh HP đôi ở phần trên khung hình (vừa hiển thị trực tiếp, vừa in luôn vào video quay!)
        val barWidth = width * 0.38f
        val barHeight = 30f
        val topY = height * 0.14f
        drawUtils.drawHpBar(canvas, width * 0.05f, topY, barWidth, barHeight, state.p1.hp / 100f, p1Color, "P1: ${state.p1.hp}")
        drawUtils.drawHpBar(canvas, width * 0.57f, topY, barWidth, barHeight, state.p2.hp / 100f, p2Color, "${if (state.p2.isAiControlled) "BOT" else "P2"}: ${state.p2.hp}")
    }

    private fun drawFighterEntity(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        sizePx: Float,
        entity: com.example.handtrackingmagiceffect.domain.game.FighterEntity,
        primaryColor: Int,
        secondaryColor: Int,
        label: String,
        tintColor: Int?,
        spritePack: FighterSpritePack?,
    ) {
        if (entity.isGuarding) {
            strokePaint.color = drawUtils.withAlpha(0xFF00E5FF.toInt(), 210)
            strokePaint.strokeWidth = 7f
            canvas.drawCircle(cx, cy, sizePx * 0.48f, strokePaint)
        }

        if (spritePack != null && spritePack.isReady) {
            drawUtils.drawGlowingOrb(canvas, cx, cy, sizePx * 0.28f, primaryColor, secondaryColor, 0.45f)
            spritePack.drawCharacter(
                canvas = canvas,
                state = entity.animState,
                elapsedInStateMs = entity.animElapsedMs,
                cx = cx,
                cy = cy,
                sizePx = sizePx,
                facingRight = entity.facingRight,
                hueTintColor = tintColor,
                hitFlash = entity.hitFlash,
            )
            if (entity.animState == FighterAnimState.ATTACK) {
                drawKatanaSlashArc(canvas, cx, cy, sizePx * 0.48f, entity.facingRight, primaryColor)
            }
            textPaint.color = Color.WHITE
            textPaint.textSize = 26f
            canvas.drawText(label, cx, cy + sizePx * 0.54f, textPaint)
        } else {
            drawUtils.drawChibiCharacter(
                canvas, cx, cy, sizePx * 0.30f, primaryColor, secondaryColor,
                label = label,
                isAttacking = entity.isAttacking,
                isGuarding = entity.isGuarding,
                hitFlash = entity.hitFlash,
            )
        }
    }

    private fun drawKatanaSlashArc(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        facingRight: Boolean,
        color: Int,
    ) {
        val offsetX = if (facingRight) radius * 0.45f else -radius * 0.45f
        val startAngle = if (facingRight) -65f else 115f
        strokePaint.color = drawUtils.withAlpha(color, 180)
        strokePaint.strokeWidth = 18f
        canvas.drawArc(
            cx + offsetX - radius,
            cy - radius,
            cx + offsetX + radius,
            cy + radius,
            startAngle,
            130f,
            false,
            strokePaint,
        )
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = 6f
        canvas.drawArc(
            cx + offsetX - radius,
            cy - radius,
            cx + offsetX + radius,
            cy + radius,
            startAngle,
            130f,
            false,
            strokePaint,
        )
    }

    private fun drawKunaiProjectiles(
        canvas: Canvas,
        width: Float,
        height: Float,
        kunais: List<KunaiProjectile>,
        spritePack: FighterSpritePack?,
        trailColor: Int,
    ) {
        val kunaiLen = (minOf(width, height) * 0.085f).coerceIn(52f, 92f)
        for (k in kunais) {
            val kx = k.x * width
            val ky = k.y * height
            val tailDir = if (k.facingRight) -1f else 1f
            // Vệt gió phát sáng phía sau phi tiêu
            strokePaint.color = drawUtils.withAlpha(trailColor, 175)
            strokePaint.strokeWidth = 8f
            canvas.drawLine(kx, ky, kx + tailDir * kunaiLen * 0.85f, ky, strokePaint)

            if (spritePack?.kunaiBitmap != null) {
                spritePack.drawKunai(canvas, kx, ky, kunaiLen, k.facingRight)
            } else {
                drawUtils.drawGlowingOrb(canvas, kx, ky, 18f, trailColor, Color.WHITE)
            }
        }
    }

    /** Vẽ hiệu ứng Vo Tròn Xì Chưởng (1P) và Đọ Chưởng (2P Beam Clash). */
    fun renderBeamClash(
        canvas: Canvas,
        width: Float,
        height: Float,
        mode: ExperienceMode,
        loadout: SelectedLoadout,
        state: BeamClashState,
        snapshot: TrackingSnapshot,
        nowMs: Long,
    ) {
        val elem = ExperienceCatalog.findLoadoutOption(mode, loadout.primaryId)
        val primaryColor = (elem?.primaryColorHex ?: 0xFF00E5FF).toInt()
        val secondaryColor = (elem?.secondaryColorHex ?: 0xFF7C4DFF).toInt()
        val angleDeg = (nowMs % 3600L) * 0.45f

        if (state.isTwoPlayerClash) {
            val x1 = state.p1Origin.x * width
            val y1 = state.p1Origin.y * height
            val x2 = state.p2Origin.x * width
            val y2 = state.p2Origin.y * height
            val clashX = state.clashPointX * width
            val clashY = (y1 + y2) * 0.5f

            // Luồng chưởng P1 (Xanh Cyan) và P2 (Cam Đỏ) đâm vào điểm va chạm ở giữa
            drawBeamLine(canvas, x1, y1, clashX, clashY, 0xFF00E5FF.toInt(), 36f + state.p1Power * 24f)
            drawBeamLine(canvas, x2, y2, clashX, clashY, 0xFFFF5722.toInt(), 36f + state.p2Power * 24f)
            drawUtils.drawGlowingOrb(canvas, clashX, clashY, 68f, 0xFFFFEA00.toInt(), Color.WHITE)
            repeat(6) {
                val a = random.nextFloat() * 2f * PI.toFloat()
                particlePool.emit(clashX, clashY, cos(a) * 300f, sin(a) * 300f, 9f, 2f, 0.4f, 0xFFFFEA00.toInt())
            }
            return
        }

        // Chế độ 1P Vo Tròn -> Xì Chưởng
        val solo = state.soloState
        val (ox, oy) = HandCoordinateMapper.toCanvasPoint(solo.origin, width, height, snapshot.isFrontCamera)

        when (solo.phase) {
            ChargeBlastPhase.CHARGING -> {
                val orbRadius = (32f + solo.chargeLevel * width * 0.17f)
                drawUtils.drawGlowingOrb(canvas, ox, oy, orbRadius, primaryColor, Color.WHITE)
                drawUtils.drawMysticPortalRing(canvas, ox, oy, orbRadius * 1.18f, angleDeg * 1.6f, secondaryColor)

                // Hạt năng lượng bị HÚT từ xung quanh vào tâm quả cầu khi đang vo tròn!
                repeat(6) {
                    val a = random.nextFloat() * 2f * PI.toFloat()
                    val dist = orbRadius * 2.2f
                    val sx = ox + cos(a) * dist
                    val sy = oy + sin(a) * dist
                    particlePool.emit(sx, sy, (ox - sx) * 3.2f, (oy - sy) * 3.2f, 8f, 2f, 0.32f, primaryColor)
                }
            }
            ChargeBlastPhase.BLASTING -> {
                val decay = 1f - solo.blastProgress
                val blastRadius = width * (0.24f + solo.blastPower * 0.34f) * (0.5f + solo.blastProgress * 0.8f)

                // Quả cầu bùng nổ cực đại + sóng xung kích lan toàn màn hình + chùm sét
                drawUtils.drawGlowingOrb(canvas, ox, oy, blastRadius * 0.65f, primaryColor, Color.WHITE, decay)
                strokePaint.color = drawUtils.withAlpha(secondaryColor, (decay * 240).toInt())
                strokePaint.strokeWidth = 16f * decay
                canvas.drawCircle(ox, oy, blastRadius, strokePaint)

                // Luồng chưởng bắn dọc mạnh mẽ lên phía trên khung hình
                drawBeamLine(canvas, ox, oy, ox, 0f, primaryColor, (44f + solo.blastPower * 54f) * decay)

                repeat(10) {
                    val a = random.nextFloat() * 2f * PI.toFloat()
                    particlePool.emit(ox, oy, cos(a) * 520f, sin(a) * 520f, 14f, 2f, 0.55f, if (it % 2 == 0) primaryColor else secondaryColor)
                }
            }
            ChargeBlastPhase.IDLE -> Unit
        }
    }

    /** Vẽ mini-game Bắt Gôn AR: khung thành, bóng phóng to dần theo độ sâu, và găng tay thủ môn. */
    fun renderGoalkeeper(
        canvas: Canvas,
        width: Float,
        height: Float,
        mode: ExperienceMode,
        loadout: SelectedLoadout,
        state: GoalkeeperState,
        nowMs: Long,
    ) {
        val ballOpt = ExperienceCatalog.findLoadoutOption(mode, loadout.primaryId)
        val gloveOpt = ExperienceCatalog.findLoadoutOption(mode, loadout.secondaryId)
        val ballPrimary = (ballOpt?.primaryColorHex ?: 0xFFFFFFFF).toInt()
        val ballSec = (ballOpt?.secondaryColorHex ?: 0xFF263238).toInt()
        val glovePrimary = (gloveOpt?.primaryColorHex ?: 0xFF00E676).toInt()
        val gloveSec = (gloveOpt?.secondaryColorHex ?: 0xFF00E5FF).toInt()

        // Khung thành chiếm vùng giữa-trên màn hình
        drawUtils.drawNeonGoal(canvas, width * 0.10f, height * 0.22f, width * 0.90f, height * 0.70f, glovePrimary)

        // Vẽ găng tay thủ môn theo vị trí lòng bàn tay
        val gloveRadius = (width * 0.095f).coerceIn(58f, 110f)
        for (g in state.gloves) {
            drawUtils.drawGoalkeeperGlove(canvas, g.x * width, g.y * height, gloveRadius, glovePrimary, gloveSec)
        }

        // Vẽ từng quả bóng đang bay tới (bán kính phóng to dần theo depth)
        val spin = (nowMs % 3600L) * 0.5f
        for (shot in state.shots) {
            val bx = shot.x * width
            val by = shot.y * height
            val r = (width * (0.03f + shot.depth * 0.075f)).coerceIn(22f, 92f)
            drawUtils.drawSoccerBall(canvas, bx, by, r, ballOpt?.id ?: "ball_classic", ballPrimary, ballSec, spin)

            // Vòng cảnh báo đỏ khi bóng tiến sát vùng bắt
            if (shot.depth >= 0.65f) {
                strokePaint.color = drawUtils.withAlpha(0xFFFFEA00.toInt(), 220)
                strokePaint.strokeWidth = 5f
                canvas.drawCircle(bx, by, r * 1.25f, strokePaint)
            }
        }
    }

    /** Vẽ mini-game Đá Bóng & Đánh Đầu AR: khung thành di chuyển trên đỉnh + quả bóng vật lý + vòng đánh đầu. */
    fun renderSoccerKick(
        canvas: Canvas,
        width: Float,
        height: Float,
        mode: ExperienceMode,
        loadout: SelectedLoadout,
        state: SoccerGameState,
        snapshot: TrackingSnapshot,
        nowMs: Long,
    ) {
        val ballOpt = ExperienceCatalog.findLoadoutOption(mode, loadout.primaryId)
        val ballPrimary = (ballOpt?.primaryColorHex ?: 0xFFFFFFFF).toInt()
        val ballSec = (ballOpt?.secondaryColorHex ?: 0xFF263238).toInt()

        // Khung thành di chuyển phía trên màn hình
        val goalLeft = (state.goalCenterX - state.goalHalfWidth) * width
        val goalRight = (state.goalCenterX + state.goalHalfWidth) * width
        drawUtils.drawNeonGoal(canvas, goalLeft, height * 0.06f, goalRight, height * 0.18f, 0xFF00E676.toInt())

        // Vòng sáng nhỏ trên trán người chơi để dễ căn đánh đầu
        for (face in snapshot.faces) {
            val (fx, fy) = HandCoordinateMapper.toCanvasPoint(face.foreheadCenter, width, height, snapshot.isFrontCamera)
            strokePaint.color = drawUtils.withAlpha(0xFFFFD54F.toInt(), 180)
            strokePaint.strokeWidth = 5f
            canvas.drawCircle(fx, fy, 42f, strokePaint)
        }

        val bx = state.ballX * width
        val by = state.ballY * height
        val ballRadius = (width * 0.075f).coerceIn(48f, 88f)
        val spin = (nowMs % 3600L) * 0.45f
        drawUtils.drawSoccerBall(canvas, bx, by, ballRadius, ballOpt?.id ?: "ball_classic", ballPrimary, ballSec, spin)

        // Vệt lửa/điện sau quả bóng khi bay nhanh
        if (ballOpt?.id != "ball_classic") {
            particlePool.emit(bx, by, -state.ballVx * 90f, -state.ballVy * 90f, 12f, 2f, 0.35f, ballPrimary)
        }
    }

    /** Vẽ mini-game Há Miệng Ăn Đồ Rơi (1P / 2P): vật phẩm rơi + vòng sáng quanh miệng mở. */
    fun renderMouthCatch(
        canvas: Canvas,
        width: Float,
        height: Float,
        mode: ExperienceMode,
        loadout: SelectedLoadout,
        state: MouthCatchState,
        snapshot: TrackingSnapshot,
    ) {
        val theme = ExperienceCatalog.findLoadoutOption(mode, loadout.primaryId)
        val foodColor = (theme?.primaryColorHex ?: 0xFFFF7043).toInt()
        val accentColor = (theme?.secondaryColorHex ?: 0xFFFFD54F).toInt()

        // Vẽ vòng mục tiêu quanh miệng người chơi (sáng xanh khi đang há miệng ăn)
        for (face in snapshot.faces) {
            val (mx, my) = HandCoordinateMapper.toCanvasPoint(face.mouthCenter, width, height, snapshot.isFrontCamera)
            val open = face.expression.isMouthOpen
            strokePaint.color = if (open) 0xFF00E676.toInt() else drawUtils.withAlpha(Color.WHITE, 120)
            strokePaint.strokeWidth = if (open) 8f else 4f
            canvas.drawCircle(mx, my, if (open) 56f else 36f, strokePaint)
        }

        // Vẽ từng vật phẩm đang rơi (Đồ ăn / Sao vàng / Bom đen)
        val itemRadius = (width * 0.055f).coerceIn(34f, 64f)
        for (item in state.items) {
            val ix = item.x * width
            val iy = item.y * height
            when (item.kind) {
                FallingItemKind.FOOD -> {
                    drawUtils.drawGlowingOrb(canvas, ix, iy, itemRadius * 0.9f, foodColor, accentColor, 0.75f)
                    fillPaint.color = foodColor
                    canvas.drawCircle(ix, iy, itemRadius * 0.85f, fillPaint)
                    textPaint.color = Color.WHITE
                    textPaint.textSize = itemRadius * 0.72f
                    val symbol = when (theme?.id) {
                        "food_fruit" -> listOf("🍓", "🍉", "🍊")[item.variantIndex]
                        "food_candy" -> listOf("🍭", "🍩", "🧁")[item.variantIndex]
                        else -> listOf("🍣", "🥟", "🍜")[item.variantIndex]
                    }
                    canvas.drawText(symbol, ix, iy + itemRadius * 0.28f, textPaint)
                }
                FallingItemKind.GOLDEN_BONUS -> {
                    drawUtils.drawGlowingOrb(canvas, ix, iy, itemRadius * 1.15f, 0xFFFFD740.toInt(), Color.WHITE)
                    textPaint.color = Color.WHITE
                    textPaint.textSize = itemRadius * 0.85f
                    canvas.drawText("⭐", ix, iy + itemRadius * 0.30f, textPaint)
                }
                FallingItemKind.BOMB -> {
                    drawUtils.drawGlowingOrb(canvas, ix, iy, itemRadius, 0xFFFF1744.toInt(), 0xFF212121.toInt(), 0.7f)
                    fillPaint.color = 0xFF1C1C26.toInt()
                    canvas.drawCircle(ix, iy, itemRadius * 0.85f, fillPaint)
                    textPaint.color = Color.WHITE
                    textPaint.textSize = itemRadius * 0.82f
                    canvas.drawText("💣", ix, iy + itemRadius * 0.28f, textPaint)
                }
            }
        }
    }

    private fun drawBeamLine(
        canvas: Canvas,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        color: Int,
        widthPx: Float,
    ) {
        strokePaint.color = drawUtils.withAlpha(color, 110)
        strokePaint.strokeWidth = widthPx * 1.6f
        canvas.drawLine(x1, y1, x2, y2, strokePaint)

        strokePaint.color = drawUtils.withAlpha(color, 210)
        strokePaint.strokeWidth = widthPx
        canvas.drawLine(x1, y1, x2, y2, strokePaint)

        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = widthPx * 0.38f
        canvas.drawLine(x1, y1, x2, y2, strokePaint)
    }
}
