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
import com.example.handtrackingmagiceffect.domain.game.BalloonEntity
import com.example.handtrackingmagiceffect.domain.game.BalloonKind
import com.example.handtrackingmagiceffect.domain.game.CarnivalBoardFrame
import com.example.handtrackingmagiceffect.domain.game.CarnivalBoardLayout
import com.example.handtrackingmagiceffect.domain.game.FingerFlickVisual
import com.example.handtrackingmagiceffect.domain.game.HandMotionTrail
import com.example.handtrackingmagiceffect.domain.game.NinjaBalloonState
import com.example.handtrackingmagiceffect.domain.game.ShieldBlocker
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.domain.model.SelectedLoadout
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import com.example.handtrackingmagiceffect.engine.sprite.FighterSpritePack
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Bộ vẽ đồ họa cao cấp & tối ưu 60 FPS tuyệt đối cho **Ninja Phi Bóng Hội Chợ**:
 * - **Pre-render Bitmap Cache (0 Shader allocation mỗi frame):**
 *   - Mọi quả bóng bay hình giọt lệ 3D chuẩn thực tế (cong Bezier, bóng loáng hình lưỡi liềm,
 *     ánh phản xạ viền, nút buộc cao su, ruy-băng vàng, giáp thép, ngòi bom) đều được dựng sẵn 1 lần
 *     thành Sprite sắc nét -> vẽ cực đẹp mà KHÔNG gây lag hay giật khung hình!
 *   - Khung gian hàng nhung xanh hoàng gia viền đồng ánh kim + mái rạp vải uốn lượn có bóng đổ
 *     và Bánh Xe Vòng Quay 360° cũng được dựng sẵn thành Bitmap cache -> chỉ 1 lệnh `drawBitmap` mỗi frame!
 */
class CarnivalCanvasRenderer(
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
    private val handCutoutRenderer = HandCutoutBackgroundRenderer()
    private val shapePath = Path()
    private val dstRect = RectF()
    private val random = Random(777)

    fun setDojoBackground(bitmap: Bitmap?) {
        handCutoutRenderer.setBackgroundBitmap(bitmap)
    }

    // Bộ đệm Bitmap dựng sẵn cho từng loại/màu bóng bay và khung sân khấu (0 GC trong vòng lặp 60fps!)
    private val balloonBitmapCache = HashMap<String, Bitmap>(16)
    private var cachedBoothBitmap: Bitmap? = null
    private var cachedBoothKey: String = ""
    private var cachedBoothPadTop: Float = 0f
    private var cachedBoothPadSide: Float = 0f

    private var cachedWheelBitmap: Bitmap? = null
    private var cachedWheelRadiusPx: Int = 0

    fun render(
        canvas: Canvas,
        width: Float,
        height: Float,
        mode: ExperienceMode,
        loadout: SelectedLoadout,
        state: NinjaBalloonState,
        snapshot: TrackingSnapshot,
        spritePack: FighterSpritePack?,
        useVirtualBackground: Boolean,
        nowMs: Long,
    ) {
        val selectedOpt = ExperienceCatalog.findLoadoutOption(mode, loadout.primaryId)
        val p2Opt = ExperienceCatalog.findLoadoutOption(mode, loadout.secondaryId)
        val accentColor = (selectedOpt?.primaryColorHex ?: 0xFF00E5FF).toInt()
        val p2AccentColor = (p2Opt?.primaryColorHex ?: 0xFFFF6D2D).toInt()
        val shortSide = minOf(width, height)
        val ninjaSize = (shortSide * 0.20f).coerceIn(124f, 200f)

        // 0. Vẽ nền Võ Đường (bg.png) và đục lỗ mềm CHỈ để lộ bàn tay thật từ camera (ẩn 100% khuôn mặt & phòng!)
        if (useVirtualBackground) {
            handCutoutRenderer.render(canvas, width, height, snapshot.hands, snapshot.isFrontCamera)
        }

        // Phát hạt vỡ bóng / vỡ giáp / tia lửa bật khiên cho khung hình hiện tại
        emitBurstParticles(width, height, state)

        canvas.save()
        if (state.screenShake > 0.05f) {
            val mag = state.screenShake * 16f
            canvas.translate((random.nextFloat() - 0.5f) * mag, (random.nextFloat() - 0.5f) * mag)
        }

        // 1. Vẽ khung gian hàng hội chợ đêm sang trọng (hoặc Bánh xe vòng quay 360°) từ Bitmap cache!
        if (state.board.layout == CarnivalBoardLayout.SPINNING_WHEEL) {
            drawSpinningCarnivalWheel(canvas, width, height, shortSide, state.board, nowMs)
        } else {
            drawLuxuryCarnivalBooth(canvas, width, height, state.board, nowMs)
        }

        // 2. Vẽ các mũi Kunai đã cắm phập vào bảng khi bắn trượt
        val stuckLen = (shortSide * 0.072f).coerceIn(44f, 76f)
        for (sk in state.stuckKunais) {
            if (spritePack?.kunaiBitmap != null) {
                spritePack.drawKunaiAtAngle(canvas, sk.x * width, sk.y * height, stuckLen, sk.angleDeg, tintColor = 0x55000000)
            }
        }

        // 3. Vẽ toàn bộ bóng bay 3D giọt lệ từ Sprite Cache (siêu nét & siêu mượt!)
        for (balloon in state.balloons) {
            drawCached3dBalloon(canvas, width, height, shortSide, balloon, nowMs)
        }

        // 4. Vẽ các tấm khiên gỗ bọc thép trượt chắn bóng (Màn 2, 4, 5+)
        for (shield in state.shields) {
            drawWoodenShield(canvas, width, height, shield)
        }

        // 5. Vẽ Ninja đứng cố định phía dưới + bảng tên rõ nét phía trên đầu
        for (actor in state.actors) {
            val cx = actor.x * width
            val cy = actor.y * height
            val actorAccent = if (actor.index == 0) accentColor else p2AccentColor
            val tint = when {
                actor.index > 0 -> actorAccent
                selectedOpt?.id == "ninja_wind" -> null
                else -> actorAccent
            }

            val isActiveTurn = !state.hud.isTwoPlayer || actor.isMyTurn
            val padColor = if (state.hud.isPiercingReady && isActiveTurn) 0xFFFFEA00.toInt() else actorAccent
            if (isActiveTurn) {
                drawUtils.drawGlowingOrb(
                    canvas,
                    cx,
                    cy + ninjaSize * 0.42f,
                    ninjaSize * if (state.hud.isTwoPlayer) 0.34f else 0.28f,
                    padColor,
                    Color.WHITE,
                    if (state.hud.isTwoPlayer) 0.58f else 0.42f,
                )
                strokePaint.color = drawUtils.withAlpha(padColor, 240)
                strokePaint.strokeWidth = if (state.hud.isTwoPlayer) 5f else 4f
            } else {
                strokePaint.color = drawUtils.withAlpha(actorAccent, 70)
                strokePaint.strokeWidth = 2.5f
            }
            canvas.drawOval(
                cx - ninjaSize * 0.32f,
                cy + ninjaSize * 0.37f,
                cx + ninjaSize * 0.32f,
                cy + ninjaSize * 0.48f,
                strokePaint,
            )

            if (spritePack != null && spritePack.isReady) {
                spritePack.drawCharacter(
                    canvas = canvas,
                    state = actor.animState,
                    elapsedInStateMs = actor.animElapsedMs,
                    cx = cx,
                    cy = cy,
                    sizePx = ninjaSize,
                    facingRight = actor.facingRight,
                    hueTintColor = tint,
                )
            } else {
                drawUtils.drawChibiCharacter(canvas, cx, cy, ninjaSize * 0.32f, actorAccent, Color.WHITE, "NINJA")
            }

            val charName = (if (actor.index == 0) selectedOpt?.name else p2Opt?.name) ?: "Ninja"
            val playerTag = if (actor.index == 0) "P1" else "P2"
            val badgeText = if (state.hud.isTwoPlayer) {
                if (actor.isMyTurn) "★ LƯỢT $playerTag • $charName" else "$playerTag • ĐỢI LƯỢT"
            } else {
                charName.uppercase()
            }
            drawNinjaNameplate(
                canvas = canvas,
                cx = cx,
                cy = cy - ninjaSize * 0.64f,
                canvasWidth = width,
                shortSide = shortSide,
                maxHalfWidth = if (state.hud.isTwoPlayer) width * 0.22f else width * 0.42f,
                label = badgeText,
                accentColor = padColor,
                isActive = isActiveTurn,
                showTurnArrow = state.hud.isTwoPlayer && actor.isMyTurn,
                nowMs = nowMs,
            )
        }

        // 6A. Dải sáng bám theo chuyển động bàn tay THẬT trong không trung
        for (trail in state.handTrails) {
            drawHandMotionRibbon(
                canvas = canvas,
                width = width,
                height = height,
                shortSide = shortSide,
                trail = trail,
                p1Accent = accentColor,
                p2Accent = p2AccentColor,
                isPiercing = state.hud.isPiercingReady,
            )
        }

        // 6B. Lưỡi chém năng lượng sắc nét khi gẩy tay phóng tiêu
        for (fv in state.flickVisuals) {
            drawProminentSwipeSlash(
                canvas = canvas,
                width = width,
                height = height,
                shortSide = shortSide,
                fv = fv,
                p1Accent = accentColor,
                p2Accent = p2AccentColor,
                isPiercing = state.hud.isPiercingReady,
            )
        }

        // 7. Phi tiêu Kunai đang bay
        val kunaiLen = (shortSide * 0.086f).coerceIn(52f, 92f)
        for (k in state.kunais) {
            val kx = k.x * width
            val ky = k.y * height
            val rad = Math.toRadians(k.flightAngleDeg.toDouble())
            val tailX = kx - cos(rad).toFloat() * kunaiLen * (if (k.isPiercing) 1.35f else 0.85f)
            val tailY = ky - sin(rad).toFloat() * kunaiLen * (if (k.isPiercing) 1.35f else 0.85f)
            val playerTrailColor = if (k.ownerPlayer == 2) p2AccentColor else accentColor

            if (k.isPiercing) {
                drawUtils.drawLightningBolt(canvas, tailX, tailY, kx, ky, 0xFFFFEA00.toInt(), 8f, 5, 14f, random)
                drawUtils.drawGlowingOrb(canvas, kx, ky, 24f, 0xFF00E5FF.toInt(), Color.WHITE, 0.82f)
            } else {
                strokePaint.color = drawUtils.withAlpha(playerTrailColor, 195)
                strokePaint.strokeWidth = 6f
                canvas.drawLine(kx, ky, tailX, tailY, strokePaint)
            }

            if (spritePack?.kunaiBitmap != null) {
                spritePack.drawKunaiAtAngle(canvas, kx, ky, kunaiLen, k.flightAngleDeg)
            } else {
                drawUtils.drawGlowingOrb(canvas, kx, ky, 15f, playerTrailColor, Color.WHITE)
            }
        }

        // 8. Chữ điểm & combo nổi rực rỡ kiểu hoạt hình (viền đỏ-cam sắc nét giống ảnh mẫu "+10"!)
        for (ft in state.floatingTexts) {
            val alpha = ((1f - ft.ageSeconds / ft.lifetimeSeconds) * 255f).toInt().coerceIn(0, 255)
            val tx = ft.x * width
            val ty = ft.y * height
            val size = (shortSide * 0.056f).coerceIn(32f, 52f)
            textPaint.textSize = size
            textPaint.style = Paint.Style.STROKE
            textPaint.strokeWidth = 8.5f
            textPaint.color = drawUtils.withAlpha(0xFF9A1B00.toInt(), alpha)
            canvas.drawText(ft.text, tx, ty, textPaint)

            textPaint.style = Paint.Style.FILL
            textPaint.color = drawUtils.withAlpha(if (ft.text.startsWith("+")) 0xFFFFEA00.toInt() else ft.color, alpha)
            canvas.drawText(ft.text, tx, ty, textPaint)
        }

        canvas.restore()
    }

    // =========================================================================
    // 1. KHUNG GIAN HÀNG NHUNG XANH HOÀNG GIA & BÁNH XE XOAY (PRE-RENDERED BITMAP)
    // =========================================================================

    private fun drawLuxuryCarnivalBooth(
        canvas: Canvas,
        width: Float,
        height: Float,
        board: CarnivalBoardFrame,
        nowMs: Long,
    ) {
        val left = board.left * width
        val top = board.top * height
        val right = board.right * width
        val bottom = board.bottom * height
        val bw = (right - left).roundToInt().coerceAtLeast(64)
        val bh = (bottom - top).roundToInt().coerceAtLeast(64)
        val key = "${bw}x${bh}"

        val bmp = if (cachedBoothBitmap != null && cachedBoothKey == key) {
            cachedBoothBitmap!!
        } else {
            cachedBoothBitmap?.recycle()
            createLuxuryBoothBitmap(bw, bh).also {
                cachedBoothBitmap = it
                cachedBoothKey = key
            }
        }

        canvas.drawBitmap(bmp, left - cachedBoothPadSide, top - cachedBoothPadTop, bitmapPaint)

        // Dãy bóng đèn lễ hội nhấp nháy ấm áp trên viền vàng (nhẹ 0 shader!)
        val blinkPhase = ((nowMs / 340L) % 2L).toInt()
        val bulbCount = 10
        for (i in 0 until bulbCount) {
            val bx = left + (right - left) * (i + 0.5f) / bulbCount
            val bright = (i % 2) == blinkPhase
            if (bright) {
                fillPaint.color = 0x55FFD54F
                canvas.drawCircle(bx, bottom - 2f, 11f, fillPaint)
                fillPaint.color = 0xFFFFF59D.toInt()
                canvas.drawCircle(bx, bottom - 2f, 5.2f, fillPaint)
            } else {
                fillPaint.color = 0xFF7B5218.toInt()
                canvas.drawCircle(bx, bottom - 2f, 3.8f, fillPaint)
            }
        }
    }

    /**
     * Dựng 1 lần duy nhất khung treo bóng kiểu Võ Đường Nhật Bản thanh thoát:
     * Lòng khung trong suốt nhẹ để giữ trọn vẻ đẹp hoàng hôn `bg.png`, bao quanh bằng viền gỗ-vàng ánh kim tinh tế!
     */
    private fun createLuxuryBoothBitmap(bw: Int, bh: Int): Bitmap {
        val padSide = 18f
        val padTop = 18f
        val padBottom = 18f
        cachedBoothPadSide = padSide
        cachedBoothPadTop = padTop

        val totalW = (bw + padSide * 2f).roundToInt()
        val totalH = (bh + padTop + padBottom).roundToInt()
        val bmp = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val l = padSide
        val t = padTop
        val r = padSide + bw
        val b = padTop + bh
        val corner = 26f

        val pFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val pStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        // Lòng khung phủ lớp kính tối cực nhẹ (alpha ~16%) để nhìn xuyên ra hoàng hôn Võ Đường mà bóng vẫn nổi bật!
        pFill.color = 0x280D1126
        c.drawRoundRect(l, t, r, b, corner, corner, pFill)

        // Dây treo ngang tinh tế cho 3 hàng bóng bay
        pStroke.color = 0x44FFE082
        pStroke.strokeWidth = 2f
        for (rowFrac in floatArrayOf(0.24f, 0.50f, 0.76f)) {
            val ry = t + bh * rowFrac
            c.drawLine(l + 14f, ry, r - 14f, ry, pStroke)
        }

        // Viền ngoài gỗ tối thanh mảnh + viền trong đồng vàng ánh kim sang trọng
        pStroke.color = 0xCC3E2012.toInt()
        pStroke.strokeWidth = 10f
        c.drawRoundRect(l, t, r, b, corner, corner, pStroke)

        pStroke.shader = LinearGradient(
            l, t, r, b,
            intArrayOf(0xFFFFF59D.toInt(), 0xFFE5A93B.toInt(), 0xFFFFD54F.toInt()),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
        pStroke.strokeWidth = 4.2f
        c.drawRoundRect(l, t, r, b, corner, corner, pStroke)
        pStroke.shader = null

        // 4 chốt vàng kim gọn đẹp ở 4 góc khung
        val corners = arrayOf(
            l + 12f to t + 12f, r - 12f to t + 12f,
            l + 12f to b - 12f, r - 12f to b - 12f,
        )
        for ((cx, cy) in corners) {
            pFill.color = 0xFFFFE082.toInt()
            c.drawCircle(cx, cy, 4.5f, pFill)
            pFill.color = Color.WHITE
            c.drawCircle(cx - 1.2f, cy - 1.2f, 1.6f, pFill)
        }

        return bmp
    }

    private fun drawSpinningCarnivalWheel(
        canvas: Canvas,
        width: Float,
        height: Float,
        shortSide: Float,
        board: CarnivalBoardFrame,
        nowMs: Long,
    ) {
        val cx = board.centerX * width
        val cy = board.centerY * height
        val wheelR = (shortSide * 0.36f).coerceIn(200f, 340f)
        val rInt = wheelR.roundToInt()

        val wheelBmp = if (cachedWheelBitmap != null && cachedWheelRadiusPx == rInt) {
            cachedWheelBitmap!!
        } else {
            cachedWheelBitmap?.recycle()
            createSpinningWheelBitmap(rInt).also {
                cachedWheelBitmap = it
                cachedWheelRadiusPx = rInt
            }
        }

        val half = wheelBmp.width * 0.5f
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(Math.toDegrees(board.wheelAngleRad.toDouble()).toFloat())
        canvas.drawBitmap(wheelBmp, -half, -half, bitmapPaint)

        // Đèn LED xoay theo vành bánh xe (không tạo shader!)
        val blink = ((nowMs / 280L) % 2L).toInt()
        for (i in 0 until 12) {
            val rad = Math.toRadians(i * 30.0)
            val lx = cos(rad).toFloat() * wheelR
            val ly = sin(rad).toFloat() * wheelR
            val bright = i % 2 == blink
            fillPaint.color = if (bright) 0xFFFFF59D.toInt() else 0xFF8C5A14.toInt()
            canvas.drawCircle(lx, ly, if (bright) 6.5f else 4f, fillPaint)
        }
        canvas.restore()
    }

    /** Dựng sẵn Vòng Xoay Chakra Nhật Bản mở thoáng (giữ nền Võ Đường xuyên qua đẹp mắt!). */
    private fun createSpinningWheelBitmap(radius: Int): Bitmap {
        val pad = 20
        val size = (radius + pad) * 2
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size * 0.5f
        val cy = size * 0.5f
        val r = radius.toFloat()

        val pFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val pStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        // Lòng vòng quay trong suốt nhẹ để giữ nền hoàng hôn võ đường
        pFill.color = 0x260D1126
        c.drawCircle(cx, cy, r, pFill)

        // 8 nan vàng ánh kim + vòng tròn đồng tâm thanh thoát
        pStroke.color = 0x88FFE082.toInt()
        pStroke.strokeWidth = 3.2f
        for (i in 0 until 8) {
            val rad = Math.toRadians(i * 45.0)
            c.drawLine(cx, cy, cx + cos(rad).toFloat() * r, cy + sin(rad).toFloat() * r, pStroke)
        }
        c.drawCircle(cx, cy, r * 0.52f, pStroke)

        // Vành gỗ tối + viền đồng vàng sắc nét
        pStroke.color = 0xCC3E2012.toInt()
        pStroke.strokeWidth = 12f
        c.drawCircle(cx, cy, r, pStroke)
        pStroke.shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, 0xFFFFF59D.toInt(), 0xFFD49B2A.toInt(), Shader.TileMode.CLAMP)
        pStroke.strokeWidth = 5f
        c.drawCircle(cx, cy, r, pStroke)
        pStroke.shader = null

        // Tâm ấn đỏ-vàng gọn đẹp ở giữa
        pFill.color = 0xFFD32F2F.toInt()
        c.drawCircle(cx, cy, r * 0.12f, pFill)
        pStroke.color = 0xFFFFE082.toInt()
        pStroke.strokeWidth = 3.5f
        c.drawCircle(cx, cy, r * 0.12f, pStroke)
        pFill.color = 0xFFFFD54F.toInt()
        c.drawCircle(cx, cy, r * 0.05f, pFill)

        return bmp
    }

    // =========================================================================
    // 2. BÓNG BAY 3D GIỌT LỆ DỰNG SẴN THÀNH BITMAP SPRITE (SIÊU ĐẸP & 0 LAG!)
    // =========================================================================

    private fun drawCached3dBalloon(
        canvas: Canvas,
        width: Float,
        height: Float,
        shortSide: Float,
        balloon: BalloonEntity,
        nowMs: Long,
    ) {
        val wobble = sin((nowMs / 360.0) + balloon.phase).toFloat() * 2.4f
        val cx = balloon.x * width + wobble
        val cy = balloon.y * height
        val rx = (balloon.radius * shortSide).coerceIn(28f, 56f)
        val cracked = balloon.kind == BalloonKind.ARMORED && balloon.hp <= 1

        val key = "${balloon.kind.name}_${balloon.colorHex}_$cracked"
        val bmp = balloonBitmapCache.getOrPut(key) {
            createStudioBalloonBitmap(balloon.kind, balloon.colorHex.toInt(), cracked)
        }

        // Căn tỷ lệ chuẩn 160x196 để tâm quả bóng khớp chính xác (cx, cy)
        val drawW = rx * 2.55f
        val drawH = drawW * (bmp.height.toFloat() / bmp.width.toFloat())
        dstRect.set(cx - drawW * 0.5f, cy - drawH * 0.45f, cx + drawW * 0.5f, cy + drawH * 0.55f)
        canvas.drawBitmap(bmp, null, dstRect, bitmapPaint)

        // Hiệu ứng động nhẹ trên bóng đặc biệt (không tạo Shader!)
        when (balloon.kind) {
            BalloonKind.BOMB -> {
                // Tia lửa xèo xèo sống động ở đầu dây ngòi bom
                val sparkX = cx + rx * 0.30f
                val sparkY = cy - rx * 1.28f
                val flicker = 0.75f + ((sin(nowMs / 55.0 + balloon.phase) + 1.0) * 0.25).toFloat()
                fillPaint.color = 0x99FF6D00.toInt()
                canvas.drawCircle(sparkX, sparkY, 9f * flicker, fillPaint)
                fillPaint.color = 0xFFFFF59D.toInt()
                canvas.drawCircle(sparkX, sparkY, 4.5f * flicker, fillPaint)
            }
            BalloonKind.GOLDEN, BalloonKind.REWARD, BalloonKind.MYSTERY -> {
                val glint = ((sin(nowMs / 210.0 + balloon.phase) + 1.0) * 0.5).toFloat()
                val gSize = rx * (0.18f + glint * 0.22f)
                val gx = cx + rx * 0.50f
                val gy = cy - rx * 0.44f
                strokePaint.color = drawUtils.withAlpha(Color.WHITE, (120 + glint * 135).toInt())
                strokePaint.strokeWidth = 2.6f
                canvas.drawLine(gx - gSize, gy, gx + gSize, gy, strokePaint)
                canvas.drawLine(gx, gy - gSize, gx, gy + gSize, strokePaint)
            }
            else -> Unit
        }
    }

    /**
     * Dựng 1 lần duy nhất ảnh Sprite Bóng Bay 3D Giọt Lệ chất lượng Studio (`160x196` px):
     * - Đường cong Bezier chuẩn quả bóng bơm căng (phồng tròn phía trên, thon mượt xuống cổ bóng + nút thắt).
     * - Phản quang 3D 4 lớp: đổ bóng mềm + gradient cầu lệch tâm + ánh phản xạ viền dưới-phải + vệt bóng loáng hình lưỡi liềm.
     */
    private fun createStudioBalloonBitmap(kind: BalloonKind, baseColor: Int, cracked: Boolean): Bitmap {
        val w = 160
        val h = 196
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val cx = w * 0.5f
        val cy = h * 0.44f
        val r = 56f

        val pFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val pStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val pText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }

        // Hào quang phát sáng nhẹ quanh bóng đặc biệt
        val haloColor = when (kind) {
            BalloonKind.GOLDEN -> 0x55FFD54F
            BalloonKind.REWARD -> 0x5500E5FF
            BalloonKind.MYSTERY -> 0x5EE040FB
            BalloonKind.BOMB -> 0x48FF1744
            else -> 0x00000000
        }
        if (haloColor != 0) {
            pFill.shader = RadialGradient(cx, cy, r * 1.45f, intArrayOf(haloColor, 0x00000000), floatArrayOf(0.45f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r * 1.45f, pFill)
            pFill.shader = null
        }

        if (kind == BalloonKind.BOMB) {
            // Bóng Bom: quả cầu đen bóng cổ đồng + dây ngòi cong + dấu X cảnh báo rực đỏ
            pFill.color = 0x66000000
            c.drawCircle(cx + 5f, cy + 8f, r * 0.94f, pFill)

            // Cổ đồng gắn ngòi nổ ở đỉnh bom
            pFill.shader = LinearGradient(cx - 14f, cy - r - 6f, cx + 14f, cy - r + 10f, 0xFFFFE082.toInt(), 0xFF8D5B1C.toInt(), Shader.TileMode.CLAMP)
            c.drawRoundRect(cx - 15f, cy - r - 6f, cx + 15f, cy - r + 10f, 5f, 5f, pFill)
            pFill.shader = null

            // Dây ngòi cong mềm mại
            val fusePath = Path().apply {
                moveTo(cx, cy - r - 6f)
                quadTo(cx + 12f, cy - r - 24f, cx + 22f, cy - r - 18f)
            }
            pStroke.color = 0xFFD7CCC8.toInt()
            pStroke.strokeWidth = 6f
            c.drawPath(fusePath, pStroke)

            // Thân bom đen bóng 3D
            pFill.shader = RadialGradient(
                cx - r * 0.34f, cy - r * 0.34f, r * 1.45f,
                intArrayOf(0xFF546E7A.toInt(), 0xFF1F2430.toInt(), 0xFF0A0C12.toInt()),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
            c.drawCircle(cx, cy, r * 0.94f, pFill)
            pFill.shader = null

            // Vệt sáng bóng trên thân bom
            pFill.color = 0x55FFFFFF
            c.save()
            c.rotate(-32f, cx - r * 0.34f, cy - r * 0.34f)
            c.drawOval(cx - r * 0.56f, cy - r * 0.52f, cx - r * 0.14f, cy - r * 0.24f, pFill)
            c.restore()

            // Dấu X đỏ phát sáng cảnh báo
            pStroke.color = 0xFFFF3D00.toInt()
            pStroke.strokeWidth = 10f
            val d = r * 0.36f
            c.drawLine(cx - d, cy - d, cx + d, cy + d, pStroke)
            c.drawLine(cx + d, cy - d, cx - d, cy + d, pStroke)
            pStroke.color = 0xFFFFCCBC.toInt()
            pStroke.strokeWidth = 3f
            c.drawLine(cx - d, cy - d, cx + d, cy + d, pStroke)
            c.drawLine(cx + d, cy - d, cx - d, cy + d, pStroke)
            return bmp
        }

        // Đường cong Bezier chuẩn hình dáng QUẢ BÓNG BAY THẬT (tròn căng đỉnh, thon dần xuống cổ)
        val topY = cy - r * 1.06f
        val bottomY = cy + r * 1.18f
        val balloonPath = Path().apply {
            moveTo(cx, topY)
            cubicTo(cx + r * 0.86f, topY, cx + r * 1.10f, cy - r * 0.30f, cx + r * 0.88f, cy + r * 0.32f)
            cubicTo(cx + r * 0.70f, cy + r * 0.82f, cx + r * 0.24f, bottomY - 6f, cx, bottomY)
            cubicTo(cx - r * 0.24f, bottomY - 6f, cx - r * 0.70f, cy + r * 0.82f, cx - r * 0.88f, cy + r * 0.32f)
            cubicTo(cx - r * 1.10f, cy - r * 0.30f, cx - r * 0.86f, topY, cx, topY)
            close()
        }

        // 1. Dây bóng uốn nhẹ + nút thắt cao su ở đáy bóng
        val stringPath = Path().apply {
            moveTo(cx, bottomY + 11f)
            cubicTo(cx - 10f, bottomY + 22f, cx + 10f, bottomY + 32f, cx - 2f, bottomY + 42f)
        }
        pStroke.color = 0xAAFFFFFF.toInt()
        pStroke.strokeWidth = 2.4f
        c.drawPath(stringPath, pStroke)

        val knotPath = Path().apply {
            moveTo(cx, bottomY - 2f)
            lineTo(cx - 11f, bottomY + 12f)
            quadTo(cx, bottomY + 16f, cx + 11f, bottomY + 12f)
            close()
        }
        pFill.color = darken(baseColor, 0.58f)
        c.drawPath(knotPath, pFill)
        pFill.color = darken(baseColor, 0.82f)
        c.drawRoundRect(cx - 7f, bottomY - 2f, cx + 7f, bottomY + 4f, 3f, 3f, pFill)

        // 2. Bóng đổ mềm phía sau quả bóng
        c.save()
        c.translate(5f, 8f)
        pFill.color = 0x55000000
        c.drawPath(balloonPath, pFill)
        c.restore()

        // 3. Thân bóng 3D 4 điểm màu (tạo độ căng mọng như bóng latex bóng loáng)
        pFill.shader = RadialGradient(
            cx - r * 0.32f,
            cy - r * 0.38f,
            r * 1.65f,
            intArrayOf(lighten(baseColor, 0.72f), baseColor, darken(baseColor, 0.52f), darken(baseColor, 0.38f)),
            floatArrayOf(0f, 0.40f, 0.84f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawPath(balloonPath, pFill)
        pFill.shader = null

        // 4. Các lớp chi tiết bên trong quả bóng (cắt gọn trong đường biên bóng)
        c.save()
        c.clipPath(balloonPath)

        // Ánh phản chiếu mềm ở cạnh dưới-phải (Rim Light tạo khối 3D cực sống động!)
        pStroke.color = drawUtils.withAlpha(lighten(baseColor, 0.55f), 115)
        pStroke.strokeWidth = 8f
        c.drawArc(RectF(cx - r * 0.85f, cy - r * 0.85f, cx + r * 0.85f, cy + r * 0.96f), 16f, 68f, false, pStroke)

        // Họa tiết riêng từng loại bóng đặc biệt
        when (kind) {
            BalloonKind.REWARD -> {
                // Ruy-băng vàng ánh satin bọc chữ thập + chữ "+2" sắc nét!
                pFill.shader = LinearGradient(cx - r, cy - 10f, cx + r, cy + 10f, 0xFFFFF59D.toInt(), 0xFFFFA000.toInt(), Shader.TileMode.CLAMP)
                c.drawRect(cx - r * 1.1f, cy - 9f, cx + r * 1.1f, cy + 9f, pFill)
                c.drawRect(cx - 9f, topY, cx + 9f, bottomY, pFill)
                pFill.shader = null

                // Huy hiệu tròn xanh đậm giữa ruy-băng chứa chữ "+2" nổi bật
                pFill.color = 0xEE004D40.toInt()
                c.drawCircle(cx, cy, 26f, pFill)
                pStroke.color = 0xFFFFEA00.toInt()
                pStroke.strokeWidth = 4f
                c.drawCircle(cx, cy, 26f, pStroke)
                pText.textSize = 31f
                pText.color = Color.WHITE
                c.drawText("+2", cx, cy + 11f, pText)
            }
            BalloonKind.MYSTERY -> {
                // Vòng phép thuật vàng + dấu "?" nổi 3D
                pStroke.color = 0xAAFFE57F.toInt()
                pStroke.strokeWidth = 4f
                c.drawCircle(cx, cy, r * 0.66f, pStroke)
                pText.textSize = 58f
                pText.style = Paint.Style.STROKE
                pText.strokeWidth = 8f
                pText.color = 0xAA4A148C.toInt()
                c.drawText("?", cx, cy + 21f, pText)
                pText.style = Paint.Style.FILL
                pText.color = 0xFFFFF59D.toInt()
                c.drawText("?", cx, cy + 21f, pText)
            }
            BalloonKind.GOLDEN -> {
                drawFivePointStarTo(c, cx, cy, r * 0.54f, 0xFFFFFDE7.toInt(), 0xFFE65100.toInt())
            }
            BalloonKind.ARMORED -> {
                if (!cracked) {
                    // Đai giáp thép bạc có đinh tán 3D
                    pFill.shader = LinearGradient(cx, cy - 16f, cx, cy + 16f, 0xFFECEFF1.toInt(), 0xFF455A64.toInt(), Shader.TileMode.CLAMP)
                    c.drawRect(cx - r * 1.1f, cy - 14f, cx + r * 1.1f, cy + 14f, pFill)
                    pFill.shader = null
                    pStroke.color = 0xFFCFD8DC.toInt()
                    pStroke.strokeWidth = 3f
                    c.drawLine(cx - r, cy - 14f, cx + r, cy - 14f, pStroke)
                    c.drawLine(cx - r, cy + 14f, cx + r, cy + 14f, pStroke)
                    for (rxOff in floatArrayOf(-34f, -12f, 12f, 34f)) {
                        pFill.color = 0xFFFFFFFF.toInt()
                        c.drawCircle(cx + rxOff, cy, 4f, pFill)
                    }
                } else {
                    // Vết nứt sáng xanh khi đã vỡ giáp (còn 1 máu!)
                    pStroke.color = 0xFFE0F7FA.toInt()
                    pStroke.strokeWidth = 5f
                    val crack = Path().apply {
                        moveTo(cx - 26f, cy - 18f)
                        lineTo(cx - 4f, cy + 2f)
                        lineTo(cx + 10f, cy - 10f)
                        lineTo(cx + 28f, cy + 16f)
                    }
                    c.drawPath(crack, pStroke)
                }
            }
            BalloonKind.NORMAL, BalloonKind.BOMB -> Unit
        }

        // 5. Vệt phản chiếu bóng loáng hình LƯỠI LIỀM uốn theo vai bóng trên-trái (chìa khóa tạo cảm giác bóng 3D thật!)
        val crescent = Path().apply {
            moveTo(cx - r * 0.58f, cy - r * 0.14f)
            cubicTo(cx - r * 0.70f, cy - r * 0.58f, cx - r * 0.36f, cy - r * 0.86f, cx - r * 0.08f, cy - r * 0.82f)
            cubicTo(cx - r * 0.24f, cy - r * 0.66f, cx - r * 0.44f, cy - r * 0.44f, cx - r * 0.42f, cy - r * 0.14f)
            close()
        }
        pFill.color = 0xB8FFFFFF.toInt()
        c.drawPath(crescent, pFill)
        c.drawCircle(cx - r * 0.48f, cy + r * 0.04f, 5.5f, pFill)

        c.restore()

        // 6. Viền mảnh tinh tế & đinh ghim bạc gắn bóng lên bảng nhung
        pStroke.color = darken(baseColor, 0.45f)
        pStroke.strokeWidth = 2.6f
        c.drawPath(balloonPath, pStroke)

        pFill.color = 0x55000000
        c.drawCircle(cx + 1.5f, topY + 13.5f, 6.5f, pFill)
        pFill.shader = RadialGradient(cx - 2f, topY + 10f, 8f, Color.WHITE, 0xFF78909C.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(cx, topY + 12f, 6f, pFill)
        pFill.shader = null

        return bmp
    }

    private fun drawFivePointStarTo(canvas: Canvas, cx: Float, cy: Float, outerR: Float, fillColor: Int, strokeColor: Int) {
        val innerR = outerR * 0.45f
        val p = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outerR else innerR
            val a = Math.toRadians((i * 36.0) - 90.0)
            val px = cx + cos(a).toFloat() * r
            val py = cy + sin(a).toFloat() * r
            if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
        val pf = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = fillColor }
        val ps = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = strokeColor; strokeWidth = 3f }
        canvas.drawPath(p, pf)
        canvas.drawPath(p, ps)
    }

    // =========================================================================
    // 3. KHIÊN GỖ, BẢNG TÊN NINJA & HIỆU ỨNG VUỐT BÁM BÀN TAY (0 SHADER ALLOC!)
    // =========================================================================

    private fun drawWoodenShield(canvas: Canvas, width: Float, height: Float, shield: ShieldBlocker) {
        val left = (shield.x - shield.halfWidth) * width
        val right = (shield.x + shield.halfWidth) * width
        val top = (shield.y - shield.halfHeight) * height
        val bottom = (shield.y + shield.halfHeight) * height
        val r = (bottom - top) * 0.45f

        fillPaint.color = 0x66000000
        canvas.drawRoundRect(left + 3f, top + 5f, right + 3f, bottom + 5f, r, r, fillPaint)

        fillPaint.color = if (shield.hitFlash > 0.2f) 0xFFFFE082.toInt() else 0xFF5D4037.toInt()
        canvas.drawRoundRect(left, top, right, bottom, r, r, fillPaint)

        strokePaint.color = if (shield.hitFlash > 0.2f) Color.WHITE else 0xFFFFD54F.toInt()
        strokePaint.strokeWidth = 4.5f
        canvas.drawRoundRect(left, top, right, bottom, r, r, strokePaint)

        fillPaint.color = 0xFFFFF8E1.toInt()
        canvas.drawCircle(left + r * 1.1f, (top + bottom) * 0.5f, 4f, fillPaint)
        canvas.drawCircle(right - r * 1.1f, (top + bottom) * 0.5f, 4f, fillPaint)
    }

    private fun drawNinjaNameplate(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        canvasWidth: Float,
        shortSide: Float,
        maxHalfWidth: Float,
        label: String,
        accentColor: Int,
        isActive: Boolean,
        showTurnArrow: Boolean,
        nowMs: Long,
    ) {
        var fontSize = (shortSide * if (isActive) 0.036f else 0.030f).coerceIn(24f, 36f)
        textPaint.textSize = fontSize
        textPaint.style = Paint.Style.FILL
        var textW = textPaint.measureText(label)
        val maxTextW = (maxHalfWidth * 2f - fontSize * 1.1f).coerceAtLeast(80f)
        if (textW > maxTextW) {
            fontSize = (fontSize * (maxTextW / textW)).coerceAtLeast(18f)
            textPaint.textSize = fontSize
            textW = textPaint.measureText(label)
        }
        val padH = fontSize * 0.58f
        val padV = fontSize * 0.36f
        val halfW = textW * 0.5f + padH
        val halfH = fontSize * 0.52f + padV
        val pillCx = cx.coerceIn(halfW + 10f, (canvasWidth - halfW - 10f).coerceAtLeast(halfW + 10f))
        val bounceY = if (showTurnArrow) sin(nowMs / 160.0).toFloat() * 5f else 0f
        val top = cy - halfH + bounceY
        val bottom = cy + halfH + bounceY
        val radius = halfH

        fillPaint.color = if (isActive) 0x99000000.toInt() else 0x55000000
        canvas.drawRoundRect(pillCx - halfW, top + 4f, pillCx + halfW, bottom + 4f, radius, radius, fillPaint)

        fillPaint.color = if (isActive) 0xE60B0E1C.toInt() else 0xB8111422.toInt()
        canvas.drawRoundRect(pillCx - halfW, top, pillCx + halfW, bottom, radius, radius, fillPaint)

        strokePaint.color = drawUtils.withAlpha(accentColor, if (isActive) 250 else 115)
        strokePaint.strokeWidth = if (isActive) 4.2f else 2.2f
        canvas.drawRoundRect(pillCx - halfW, top, pillCx + halfW, bottom, radius, radius, strokePaint)

        val baseline = (top + bottom) * 0.5f + fontSize * 0.35f
        textPaint.style = Paint.Style.STROKE
        textPaint.strokeWidth = 4f
        textPaint.color = 0xD0000000.toInt()
        canvas.drawText(label, pillCx, baseline, textPaint)

        textPaint.style = Paint.Style.FILL
        textPaint.color = if (isActive) Color.WHITE else drawUtils.withAlpha(Color.WHITE, 185)
        canvas.drawText(label, pillCx, baseline, textPaint)

        if (showTurnArrow) {
            val arrowTop = bottom + 3f
            val arrowSize = (shortSide * 0.018f).coerceIn(11f, 17f)
            shapePath.reset()
            shapePath.moveTo(cx - arrowSize, arrowTop)
            shapePath.lineTo(cx + arrowSize, arrowTop)
            shapePath.lineTo(cx, arrowTop + arrowSize * 1.05f)
            shapePath.close()
            fillPaint.color = accentColor
            canvas.drawPath(shapePath, fillPaint)
        }
    }

    private fun drawHandMotionRibbon(
        canvas: Canvas,
        width: Float,
        height: Float,
        shortSide: Float,
        trail: HandMotionTrail,
        p1Accent: Int,
        p2Accent: Int,
        isPiercing: Boolean,
    ) {
        if (trail.points.isEmpty()) return
        val baseColor = when {
            isPiercing && trail.isMyTurn -> 0xFFFFEA00.toInt()
            trail.ownerPlayer == 2 -> p2Accent
            else -> p1Accent
        }
        val activeScale = if (trail.isMyTurn) 1f else 0.35f
        val speedBoost = (trail.speed * 0.35f).coerceIn(0f, 1f)

        if (trail.points.size >= 2) {
            val count = trail.points.size - 1
            for (i in 0 until count) {
                val frac = (i + 1).toFloat() / count.toFloat()
                val p0 = trail.points[i]
                val p1 = trail.points[i + 1]
                val x0 = p0.first * width
                val y0 = p0.second * height
                val x1 = p1.first * width
                val y1 = p1.second * height

                val outerAlpha = (frac * (85f + speedBoost * 80f) * activeScale).toInt().coerceIn(0, 255)
                strokePaint.color = drawUtils.withAlpha(baseColor, outerAlpha)
                strokePaint.strokeWidth = (shortSide * 0.032f).coerceIn(18f, 34f) * frac * (0.65f + speedBoost * 0.55f)
                canvas.drawLine(x0, y0, x1, y1, strokePaint)

                val midAlpha = (frac * (185f + speedBoost * 65f) * activeScale).toInt().coerceIn(0, 255)
                strokePaint.color = drawUtils.withAlpha(baseColor, midAlpha)
                strokePaint.strokeWidth = (shortSide * 0.015f).coerceIn(9f, 16f) * frac * (0.75f + speedBoost * 0.45f)
                canvas.drawLine(x0, y0, x1, y1, strokePaint)

                if (frac > 0.35f) {
                    val coreAlpha = (frac * 240f * activeScale).toInt().coerceIn(0, 255)
                    strokePaint.color = drawUtils.withAlpha(Color.WHITE, coreAlpha)
                    strokePaint.strokeWidth = (5.5f * frac).coerceAtLeast(2f)
                    canvas.drawLine(x0, y0, x1, y1, strokePaint)
                }
            }
        }

        val tip = trail.points.last()
        val tx = tip.first * width
        val ty = tip.second * height
        val orbR = (shortSide * (0.022f + speedBoost * 0.012f)).coerceIn(14f, 30f)
        drawUtils.drawGlowingOrb(canvas, tx, ty, orbR, baseColor, Color.WHITE, (0.72f + speedBoost * 0.25f) * activeScale)
        if (trail.isMyTurn) {
            strokePaint.color = drawUtils.withAlpha(Color.WHITE, 210)
            strokePaint.strokeWidth = 3f
            canvas.drawCircle(tx, ty, orbR * 0.85f, strokePaint)

            if (trail.speed > 0.55f) {
                particlePool.emit(
                    x = tx, y = ty,
                    vx = (random.nextFloat() - 0.5f) * 90f,
                    vy = (random.nextFloat() - 0.5f) * 90f,
                    size = 6.5f, endSize = 1f, lifetime = 0.22f,
                    color = if (random.nextBoolean()) Color.WHITE else baseColor,
                    gravityY = 40f,
                )
            }
        }
    }

    private fun drawProminentSwipeSlash(
        canvas: Canvas,
        width: Float,
        height: Float,
        shortSide: Float,
        fv: FingerFlickVisual,
        p1Accent: Int,
        p2Accent: Int,
        isPiercing: Boolean,
    ) {
        val progress = (fv.ageSeconds / fv.lifetimeSeconds).coerceIn(0f, 1f)
        val fade = (1f - progress) * (1f - progress * 0.35f)
        val alpha = (fade * 255f).toInt().coerceIn(0, 255)
        if (alpha <= 4) return

        val sx = fv.startX * width
        val sy = fv.startY * height
        val ex = fv.endX * width
        val ey = fv.endY * height
        val dx = ex - sx
        val dy = ey - sy
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val ux = dx / len
        val uy = dy / len
        val px = -uy
        val py = ux

        val baseColor = when {
            isPiercing -> 0xFFFFEA00.toInt()
            fv.ownerPlayer == 2 -> p2Accent
            else -> p1Accent
        }

        if (fv.ageSeconds < 0.032f) {
            repeat(9) { i ->
                val t = (i + 1) / 10f
                val mx = sx + dx * t
                val my = sy + dy * t
                val spread = (random.nextFloat() - 0.5f) * 220f
                particlePool.emit(
                    x = mx, y = my,
                    vx = ux * (220f + random.nextFloat() * 200f) + px * spread,
                    vy = uy * (220f + random.nextFloat() * 200f) + py * spread,
                    size = 9f, endSize = 1.5f, lifetime = 0.28f + random.nextFloat() * 0.14f,
                    color = if (i % 2 == 0) Color.WHITE else baseColor,
                    gravityY = 90f,
                )
            }
        }

        val ringR = (shortSide * 0.028f) + progress * (shortSide * 0.085f)
        strokePaint.color = drawUtils.withAlpha(baseColor, (alpha * 0.80f).toInt())
        strokePaint.strokeWidth = (6.5f * (1f - progress * 0.5f)).coerceAtLeast(2f)
        canvas.drawCircle(sx, sy, ringR, strokePaint)

        if (fv.points.size >= 3) {
            shapePath.reset()
            shapePath.moveTo(fv.points.first().first * width, fv.points.first().second * height)
            for (i in 1 until fv.points.size) {
                shapePath.lineTo(fv.points[i].first * width, fv.points[i].second * height)
            }
            strokePaint.color = drawUtils.withAlpha(baseColor, (alpha * 0.42f).toInt())
            strokePaint.strokeWidth = (shortSide * 0.048f).coerceIn(28f, 48f) * (1f - progress * 0.35f)
            canvas.drawPath(shapePath, strokePaint)

            strokePaint.color = drawUtils.withAlpha(baseColor, alpha)
            strokePaint.strokeWidth = (shortSide * 0.022f).coerceIn(13f, 22f) * (1f - progress * 0.4f)
            canvas.drawPath(shapePath, strokePaint)

            strokePaint.color = drawUtils.withAlpha(Color.WHITE, alpha)
            strokePaint.strokeWidth = (7f * (1f - progress * 0.45f)).coerceAtLeast(2.4f)
            canvas.drawPath(shapePath, strokePaint)
        } else {
            strokePaint.color = drawUtils.withAlpha(baseColor, (alpha * 0.40f).toInt())
            strokePaint.strokeWidth = (shortSide * 0.044f).coerceIn(26f, 44f) * (1f - progress * 0.35f)
            canvas.drawLine(sx, sy, ex, ey, strokePaint)

            strokePaint.color = drawUtils.withAlpha(baseColor, alpha)
            strokePaint.strokeWidth = (shortSide * 0.020f).coerceIn(12f, 20f) * (1f - progress * 0.4f)
            canvas.drawLine(sx, sy, ex, ey, strokePaint)

            strokePaint.color = drawUtils.withAlpha(Color.WHITE, alpha)
            strokePaint.strokeWidth = (6.5f * (1f - progress * 0.45f)).coerceAtLeast(2.2f)
            canvas.drawLine(sx + dx * 0.15f, sy + dy * 0.15f, ex, ey, strokePaint)
        }

        val chevSize = (shortSide * 0.038f).coerceIn(24f, 38f)
        val angle = atan2(dy.toDouble(), dx.toDouble())
        val wing1 = angle + Math.toRadians(142.0)
        val wing2 = angle - Math.toRadians(142.0)

        strokePaint.color = drawUtils.withAlpha(Color.WHITE, alpha)
        strokePaint.strokeWidth = 6.5f
        canvas.drawLine(ex, ey, ex + cos(wing1).toFloat() * chevSize, ey + sin(wing1).toFloat() * chevSize, strokePaint)
        canvas.drawLine(ex, ey, ex + cos(wing2).toFloat() * chevSize, ey + sin(wing2).toFloat() * chevSize, strokePaint)

        drawUtils.drawGlowingOrb(canvas, ex, ey, (shortSide * 0.028f) * (1f - progress * 0.4f), baseColor, Color.WHITE, fade * 0.90f)
    }

    private fun emitBurstParticles(width: Float, height: Float, state: NinjaBalloonState) {
        for (burst in state.popBursts) {
            val bx = burst.x * width
            val by = burst.y * height
            val count = when {
                burst.isBomb -> 22
                burst.isArmorCrack -> 12
                else -> 15
            }
            val color = if (burst.isBomb) 0xFFFF3D00.toInt() else burst.colorHex.toInt()
            repeat(count) { i ->
                val a = random.nextFloat() * 2f * PI.toFloat()
                val speed = 180f + random.nextFloat() * 320f
                particlePool.emit(
                    x = bx, y = by,
                    vx = cos(a) * speed,
                    vy = sin(a) * speed - 70f,
                    size = if (burst.isBomb) 13f else 9f,
                    endSize = 2f,
                    lifetime = 0.48f + random.nextFloat() * 0.16f,
                    color = if (i % 3 == 0) Color.WHITE else color,
                    gravityY = 480f,
                )
            }
        }
    }

    private fun lighten(color: Int, factor: Float): Int {
        val r = ((color shr 16) and 0xFF)
        val g = ((color shr 8) and 0xFF)
        val b = (color and 0xFF)
        return Color.rgb(
            (r + (255 - r) * factor).toInt().coerceIn(0, 255),
            (g + (255 - g) * factor).toInt().coerceIn(0, 255),
            (b + (255 - b) * factor).toInt().coerceIn(0, 255),
        )
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (((color shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((color shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((color and 0xFF) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
