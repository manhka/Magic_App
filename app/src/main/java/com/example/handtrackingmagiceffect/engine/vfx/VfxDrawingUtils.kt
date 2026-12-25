package com.example.handtrackingmagiceffect.engine.vfx

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Thư viện các hàm vẽ Canvas dùng chung (quả cầu năng lượng, tia sét đệ quy,
 * phi tiêu Rasenshuriken, đồng tử Sharingan, đấu sĩ mini, bóng đá, găng thủ môn, đồ ăn/bom).
 * Tái sử dụng các đối tượng [Paint] và [Path] để tối ưu tốc độ khung hình.
 */
class VfxDrawingUtils {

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
    private val sharedPath = Path()

    /** Vẽ toàn bộ các hạt đang hoạt động trong [ParticlePool] kèm hiệu ứng phát sáng 2 lớp. */
    fun drawParticles(canvas: Canvas, pool: ParticlePool) {
        pool.forEachActive { p ->
            val t = p.normalizedAge
            val alpha = ((1f - t) * 255f).toInt().coerceIn(0, 255)
            val radius = (p.size * (1f - t) + p.endSize * t).coerceAtLeast(1f)

            // Lớp hào quang ngoài dịu
            fillPaint.shader = null
            fillPaint.color = withAlpha(p.color, (alpha * 0.35f).toInt())
            canvas.drawCircle(p.x, p.y, radius * 2.1f, fillPaint)

            // Lõi hạt rực rỡ bên trong
            fillPaint.color = withAlpha(p.color, alpha)
            canvas.drawCircle(p.x, p.y, radius, fillPaint)
        }
    }

    /** Vẽ quả cầu năng lượng phát sáng nhiều tầng (dùng cho Rasengan, Fireball, Hollow Purple, Charge Ball). */
    fun drawGlowingOrb(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        outerColor: Int,
        innerColor: Int = Color.WHITE,
        alphaScale: Float = 1f,
    ) {
        if (radius <= 2f) return
        val glowRadius = radius * 1.9f
        fillPaint.shader = RadialGradient(
            cx,
            cy,
            glowRadius,
            intArrayOf(
                withAlpha(innerColor, (245 * alphaScale).toInt()),
                withAlpha(outerColor, (205 * alphaScale).toInt()),
                withAlpha(outerColor, (80 * alphaScale).toInt()),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.36f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, glowRadius, fillPaint)
        fillPaint.shader = null
    }

    /** Vẽ tia sét gấp khúc giữa hai điểm (x1, y1) -> (x2, y2) bằng kỹ thuật dịch chuyển trung điểm. */
    fun drawLightningBolt(
        canvas: Canvas,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        color: Int,
        thickness: Float = 8f,
        segments: Int = 8,
        jitter: Float = 36f,
        random: Random = Random.Default,
    ) {
        sharedPath.reset()
        sharedPath.moveTo(x1, y1)
        val dx = x2 - x1
        val dy = y2 - y1
        for (i in 1 until segments) {
            val t = i.toFloat() / segments
            val offsetX = (random.nextFloat() - 0.5f) * 2f * jitter
            val offsetY = (random.nextFloat() - 0.5f) * 2f * jitter
            sharedPath.lineTo(x1 + dx * t + offsetX, y1 + dy * t + offsetY)
        }
        sharedPath.lineTo(x2, y2)

        // Lớp hào quang điện ngoài
        strokePaint.color = withAlpha(color, 115)
        strokePaint.strokeWidth = thickness * 2.6f
        canvas.drawPath(sharedPath, strokePaint)

        // Lõi sét trắng chói bên trong
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = thickness * 0.75f
        canvas.drawPath(sharedPath, strokePaint)
    }

    /** Vẽ 4 cánh phi tiêu gió xoay (Rasenshuriken / Rasengan Shuriken). */
    fun drawSpinningShuriken(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        angleDeg: Float,
        bladeColor: Int,
    ) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg)

        for (i in 0 until 4) {
            canvas.rotate(90f)
            sharedPath.reset()
            sharedPath.moveTo(0f, 0f)
            sharedPath.quadTo(radius * 0.45f, -radius * 0.35f, radius, 0f)
            sharedPath.quadTo(radius * 0.35f, radius * 0.16f, 0f, 0f)

            fillPaint.shader = null
            fillPaint.color = withAlpha(bladeColor, 175)
            canvas.drawPath(sharedPath, fillPaint)

            strokePaint.color = withAlpha(Color.WHITE, 215)
            strokePaint.strokeWidth = (radius * 0.045f).coerceAtLeast(3f)
            canvas.drawPath(sharedPath, strokePaint)
        }
        canvas.restore()

        // Lõi cầu xoáy ở chính giữa
        drawGlowingOrb(canvas, cx, cy, radius * 0.36f, bladeColor, Color.WHITE)
    }

    /** Vẽ vòng tròn cổng ma thuật Doctor Strange xoay với các tia rune vàng. */
    fun drawMysticPortalRing(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        angleDeg: Float,
        color: Int,
    ) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg)

        strokePaint.color = withAlpha(color, 110)
        strokePaint.strokeWidth = (radius * 0.14f).coerceAtLeast(8f)
        canvas.drawCircle(0f, 0f, radius, strokePaint)

        strokePaint.color = withAlpha(0xFFFFF59D.toInt(), 235)
        strokePaint.strokeWidth = (radius * 0.04f).coerceAtLeast(3f)
        canvas.drawCircle(0f, 0f, radius, strokePaint)
        canvas.drawCircle(0f, 0f, radius * 0.78f, strokePaint)

        // Vẽ 12 vạch rune đối xứng quanh vòng ma thuật
        for (i in 0 until 12) {
            val rad = (i * 30.0) * PI / 180.0
            val c = cos(rad).toFloat()
            val s = sin(rad).toFloat()
            canvas.drawLine(c * radius * 0.78f, s * radius * 0.78f, c * radius, s * radius, strokePaint)
        }
        canvas.restore()
    }

    /** Vẽ đồng tử Nhãn Thuật (Sharingan 3 phẩy / Six Eyes / Mắt Rồng / Laser Đỏ) chính xác lên mắt. */
    fun drawEyeOverlay(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        skinId: String,
        angleDeg: Float,
        primaryColor: Int,
    ) {
        drawGlowingOrb(canvas, cx, cy, radius * 1.15f, primaryColor, primaryColor, alphaScale = 0.85f)

        fillPaint.shader = null
        fillPaint.color = when (skinId) {
            "eye_six_eyes" -> 0xFF00E5FF.toInt()
            "eye_dragon_gold" -> 0xFFFFD600.toInt()
            else -> 0xFFE5002B.toInt()
        }
        canvas.drawCircle(cx, cy, radius, fillPaint)

        // Đồng tử giữa
        fillPaint.color = if (skinId == "eye_six_eyes") Color.WHITE else Color.BLACK
        canvas.drawCircle(cx, cy, radius * 0.34f, fillPaint)

        // Vòng xoay 3 dấu phẩy cho Sharingan
        if (skinId == "eye_sharingan") {
            strokePaint.color = Color.BLACK
            strokePaint.strokeWidth = (radius * 0.10f).coerceAtLeast(2f)
            canvas.drawCircle(cx, cy, radius * 0.64f, strokePaint)
            fillPaint.color = Color.BLACK
            for (i in 0 until 3) {
                val rad = Math.toRadians(angleDeg.toDouble() + i * 120.0)
                val tx = cx + cos(rad).toFloat() * radius * 0.64f
                val ty = cy + sin(rad).toFloat() * radius * 0.64f
                canvas.drawCircle(tx, ty, radius * 0.17f, fillPaint)
            }
        }
    }

    /**
     * Vẽ nhân vật mini (đấu sĩ / anh hùng đầu ngón tay) bằng đồ họa vector sắc nét,
     * đổi màu theo nhân vật/skin đã chọn, kèm trạng thái tấn công/đỡ đòn/trúng đòn.
     */
    fun drawChibiCharacter(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        primaryColor: Int,
        secondaryColor: Int,
        label: String,
        isAttacking: Boolean = false,
        isGuarding: Boolean = false,
        hitFlash: Float = 0f,
    ) {
        // Khiên năng lượng khi đỡ đòn
        if (isGuarding) {
            strokePaint.color = withAlpha(0xFF00E5FF.toInt(), 210)
            strokePaint.strokeWidth = 7f
            canvas.drawCircle(cx, cy, radius * 1.38f, strokePaint)
        }

        // Hào quang phát sáng xung quanh nhân vật
        val auraColor = if (hitFlash > 0.2f) Color.WHITE else primaryColor
        drawGlowingOrb(canvas, cx, cy, radius * (if (isAttacking) 1.35f else 1.05f), auraColor, secondaryColor, 0.9f)

        // Thân nhân vật chibi
        fillPaint.shader = null
        fillPaint.color = if (hitFlash > 0.35f) Color.WHITE else primaryColor
        canvas.drawCircle(cx, cy, radius, fillPaint)

        // Dải băng trán / mũ giáp màu phụ
        strokePaint.color = secondaryColor
        strokePaint.strokeWidth = (radius * 0.22f).coerceAtLeast(4f)
        canvas.drawArc(
            cx - radius * 0.85f,
            cy - radius * 0.85f,
            cx + radius * 0.85f,
            cy + radius * 0.85f,
            205f,
            130f,
            false,
            strokePaint,
        )

        // Đôi mắt anime biểu cảm
        fillPaint.color = Color.WHITE
        canvas.drawCircle(cx - radius * 0.28f, cy - radius * 0.06f, radius * 0.20f, fillPaint)
        canvas.drawCircle(cx + radius * 0.28f, cy - radius * 0.06f, radius * 0.20f, fillPaint)
        fillPaint.color = 0xFF101322.toInt()
        canvas.drawCircle(cx - radius * 0.25f, cy - radius * 0.06f, radius * 0.10f, fillPaint)
        canvas.drawCircle(cx + radius * 0.25f, cy - radius * 0.06f, radius * 0.10f, fillPaint)

        // Nhãn tên nhỏ dưới chân nhân vật
        if (label.isNotEmpty()) {
            textPaint.color = Color.WHITE
            textPaint.textSize = (radius * 0.42f).coerceIn(18f, 36f)
            canvas.drawText(label, cx, cy + radius * 1.45f, textPaint)
        }
    }

    /** Vẽ quả bóng đá theo vật phẩm/skin người dùng chọn (Classic, Lửa, Plasma, Vàng). */
    fun drawSoccerBall(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        ballSkinId: String,
        primaryColor: Int,
        secondaryColor: Int,
        spinAngleDeg: Float,
    ) {
        if (ballSkinId != "ball_classic") {
            drawGlowingOrb(canvas, cx, cy, radius * 1.25f, primaryColor, secondaryColor, 0.85f)
        }
        fillPaint.shader = null
        fillPaint.color = primaryColor
        canvas.drawCircle(cx, cy, radius, fillPaint)

        // Họa tiết ngũ giác xoay tạo cảm giác bóng đang lăn/xoáy thật
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(spinAngleDeg)
        fillPaint.color = secondaryColor
        canvas.drawCircle(0f, 0f, radius * 0.28f, fillPaint)
        for (i in 0 until 5) {
            val rad = Math.toRadians(i * 72.0)
            canvas.drawCircle(
                cos(rad).toFloat() * radius * 0.68f,
                sin(rad).toFloat() * radius * 0.68f,
                radius * 0.18f,
                fillPaint,
            )
        }
        canvas.restore()

        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = 3f
        canvas.drawCircle(cx, cy, radius, strokePaint)
    }

    /** Vẽ găng tay thủ môn năng lượng tại vị trí bàn tay. */
    fun drawGoalkeeperGlove(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        primaryColor: Int,
        secondaryColor: Int,
    ) {
        drawGlowingOrb(canvas, cx, cy, radius, primaryColor, secondaryColor, 0.55f)
        strokePaint.color = primaryColor
        strokePaint.strokeWidth = 7f
        canvas.drawCircle(cx, cy, radius, strokePaint)

        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = 3f
        canvas.drawCircle(cx, cy, radius * 0.72f, strokePaint)
    }

    /** Vẽ khung thành neon (dùng chung cho cả Bắt Gôn AR và Đá Bóng AR). */
    fun drawNeonGoal(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        accentColor: Int = 0xFF00E5FF.toInt(),
    ) {
        // Lưới khung thành mờ
        strokePaint.color = withAlpha(Color.WHITE, 65)
        strokePaint.strokeWidth = 2f
        val cols = 6
        val rows = 3
        for (i in 1 until cols) {
            val x = left + (right - left) * i / cols
            canvas.drawLine(x, top, x, bottom, strokePaint)
        }
        for (j in 1 until rows) {
            val y = top + (bottom - top) * j / rows
            canvas.drawLine(left, y, right, y, strokePaint)
        }

        // Cột dọc và xà ngang phát sáng
        strokePaint.color = withAlpha(accentColor, 140)
        strokePaint.strokeWidth = 14f
        canvas.drawLine(left, bottom, left, top, strokePaint)
        canvas.drawLine(left, top, right, top, strokePaint)
        canvas.drawLine(right, top, right, bottom, strokePaint)

        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = 5f
        canvas.drawLine(left, bottom, left, top, strokePaint)
        canvas.drawLine(left, top, right, top, strokePaint)
        canvas.drawLine(right, top, right, bottom, strokePaint)
    }

    /** Vẽ một thanh máu HP có viền neon trên Canvas (dành cho Đấu Sĩ Ngón Tay). */
    fun drawHpBar(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        hpRatio: Float,
        fillColor: Int,
        label: String,
    ) {
        fillPaint.shader = null
        fillPaint.color = 0xAA101322.toInt()
        canvas.drawRoundRect(left, top, left + width, top + height, height / 2f, height / 2f, fillPaint)

        val clamped = hpRatio.coerceIn(0f, 1f)
        fillPaint.color = fillColor
        canvas.drawRoundRect(left, top, left + width * clamped, top + height, height / 2f, height / 2f, fillPaint)

        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = 3f
        canvas.drawRoundRect(left, top, left + width, top + height, height / 2f, height / 2f, strokePaint)

        textPaint.color = Color.WHITE
        textPaint.textSize = height * 0.72f
        canvas.drawText(label, left + width / 2f, top + height * 0.78f, textPaint)
    }

    fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)
}
