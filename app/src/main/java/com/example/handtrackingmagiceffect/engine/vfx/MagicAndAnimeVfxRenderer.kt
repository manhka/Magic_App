package com.example.handtrackingmagiceffect.engine.vfx

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.example.handtrackingmagiceffect.domain.catalog.ExperienceCatalog
import com.example.handtrackingmagiceffect.domain.gesture.HandCoordinateMapper
import com.example.handtrackingmagiceffect.domain.gesture.HandGestureClassifier
import com.example.handtrackingmagiceffect.domain.gesture.HandLandmarkIndex
import com.example.handtrackingmagiceffect.domain.gesture.SequenceProgress
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.domain.model.GestureType
import com.example.handtrackingmagiceffect.domain.model.ModeBehavior
import com.example.handtrackingmagiceffect.domain.model.SelectedLoadout
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Bộ vẽ hiệu ứng AR trực tiếp lên Canvas cho các nhóm:
 * - **Anime kết ấn** (Rasenshuriken & Chidori, Amaterasu & Sharingan, Gojo Hollow Purple, Rasengan Shuriken)
 * - **Mắt & Miệng** (Mắt Laser & Nhãn Thuật, Hơi Thở Rồng)
 * - **Nhân vật Ngón tay** (Finger Heroes, Ngũ Hành Ngón Tay)
 * - **Ma thuật & Vệt sáng** (Fireball, Lightning Surge, Mystic Portal & Neon Trails)
 */
class MagicAndAnimeVfxRenderer(
    private val drawUtils: VfxDrawingUtils,
    private val particlePool: ParticlePool,
    private val smoother: LandmarkSmoother,
    private val classifier: HandGestureClassifier = HandGestureClassifier(),
) {
    private val trailBuffer = ArrayDeque<Pair<Float, Float>>(MAX_TRAIL_POINTS)
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val trailPath = Path()
    private val random = Random(99)

    fun clearTrails() {
        trailBuffer.clear()
    }

    fun render(
        canvas: Canvas,
        width: Float,
        height: Float,
        mode: ExperienceMode,
        loadout: SelectedLoadout,
        snapshot: TrackingSnapshot,
        progress: SequenceProgress,
        nowMs: Long,
    ) {
        val primaryOption = ExperienceCatalog.findLoadoutOption(mode, loadout.primaryId)
        val primaryColor = (primaryOption?.primaryColorHex ?: mode.primaryColorHex).toInt()
        val secondaryColor = (primaryOption?.secondaryColorHex ?: mode.secondaryColorHex).toInt()
        val angleDeg = (nowMs % 3600L) * 0.35f

        when (mode.behavior) {
            ModeBehavior.VFX_RASENSHURIKEN_CHIDORI -> renderRasenshurikenAndChidori(
                canvas, width, height, snapshot, progress, angleDeg, primaryColor,
            )
            ModeBehavior.VFX_AMATERASU_SHARINGAN -> renderAmaterasuAndSharingan(
                canvas, width, height, snapshot, progress, angleDeg, primaryOption?.id ?: "eye_sharingan", primaryColor,
            )
            ModeBehavior.VFX_GOJO_HOLLOW_PURPLE -> renderGojoHollowPurple(
                canvas, width, height, snapshot, progress, angleDeg,
            )
            ModeBehavior.VFX_RASENGAN_SHURIKEN -> renderRasenganShuriken(
                canvas, width, height, snapshot, progress, angleDeg,
            )
            ModeBehavior.VFX_LASER_EYES -> renderLaserEyes(
                canvas, width, height, snapshot, angleDeg, primaryOption?.id ?: "eye_laser_red", primaryColor,
            )
            ModeBehavior.VFX_DRAGON_BREATH -> renderDragonBreath(
                canvas, width, height, snapshot, primaryColor, secondaryColor,
            )
            ModeBehavior.VFX_FINGER_HEROES -> renderFingerHeroes(
                canvas, width, height, snapshot, primaryOption?.id ?: "pack_anime", nowMs,
            )
            ModeBehavior.VFX_ELEMENTAL_FINGER_ORBS -> renderElementalFingerOrbs(
                canvas, width, height, snapshot, nowMs,
            )
            ModeBehavior.VFX_FIREBALL -> renderFireball(
                canvas, width, height, snapshot, primaryColor, secondaryColor,
            )
            ModeBehavior.VFX_LIGHTNING_SURGE -> renderLightningSurge(
                canvas, width, height, snapshot, primaryColor,
            )
            ModeBehavior.VFX_MYSTIC_PORTAL -> renderMysticPortalAndTrails(
                canvas, width, height, snapshot, angleDeg, primaryColor,
            )
            else -> Unit
        }
    }

    private fun renderRasenshurikenAndChidori(
        canvas: Canvas,
        width: Float,
        height: Float,
        snapshot: TrackingSnapshot,
        progress: SequenceProgress,
        angleDeg: Float,
        primaryColor: Int,
    ) {
        snapshot.hands.forEachIndexed { idx, hand ->
            val (px, py) = smoothedPalm(idx, hand.landmarks, width, height, snapshot.isFrontCamera)
            val handRadius = (HandCoordinateMapper.palmScale(hand.landmarks) * width * 0.95f).coerceIn(60f, 190f)

            if (!progress.isUltimateActive) {
                // Đang kết ấn các bước 1–2: hiện hào quang tích tụ chakra quanh bàn tay
                drawUtils.drawGlowingOrb(canvas, px, py, handRadius * 0.45f, primaryColor, Color.WHITE, 0.7f)
                emitRadialSparks(px, py, 3, primaryColor, 140f)
            } else if (idx % 2 == 0) {
                // Tay 1: Rasenshuriken 4 cánh xoay siêu tốc
                drawUtils.drawSpinningShuriken(canvas, px, py - handRadius * 0.2f, handRadius * 1.15f, angleDeg * 2.2f, 0xFF00E5FF.toInt())
                emitRadialSparks(px, py, 6, 0xFF80D8FF.toInt(), 240f)
            } else {
                // Tay 2: Chidori cầu điện + tia sét phóng tua tủa
                drawUtils.drawGlowingOrb(canvas, px, py, handRadius * 0.55f, 0xFF2979FF.toInt(), Color.WHITE)
                repeat(5) {
                    val a = random.nextFloat() * 2f * PI.toFloat()
                    val dist = handRadius * (0.9f + random.nextFloat() * 0.65f)
                    drawUtils.drawLightningBolt(canvas, px, py, px + cos(a) * dist, py + sin(a) * dist, 0xFF40C4FF.toInt(), 7f, 6, 26f, random)
                }
            }
        }
    }

    private fun renderAmaterasuAndSharingan(
        canvas: Canvas,
        width: Float,
        height: Float,
        snapshot: TrackingSnapshot,
        progress: SequenceProgress,
        angleDeg: Float,
        eyeSkinId: String,
        primaryColor: Int,
    ) {
        // 1. Gắn Sharingan xoay trên cả hai mắt (FaceLandmarker)
        for (face in snapshot.faces) {
            val eyeRadius = (face.faceScale * width * 0.085f).coerceIn(14f, 44f)
            val (lx, ly) = HandCoordinateMapper.toCanvasPoint(face.leftIris, width, height, snapshot.isFrontCamera)
            val (rx, ry) = HandCoordinateMapper.toCanvasPoint(face.rightIris, width, height, snapshot.isFrontCamera)
            drawUtils.drawEyeOverlay(canvas, lx, ly, eyeRadius, eyeSkinId, angleDeg, primaryColor)
            drawUtils.drawEyeOverlay(canvas, rx, ry, eyeRadius, eyeSkinId, -angleDeg, primaryColor)
        }

        // 2. Bùng ngọn lửa đen viền đỏ thẫm Amaterasu khi kết ấn xong (hoặc tích lửa quanh tay)
        snapshot.hands.forEachIndexed { idx, hand ->
            val (px, py) = smoothedPalm(idx, hand.landmarks, width, height, snapshot.isFrontCamera)
            val r = (HandCoordinateMapper.palmScale(hand.landmarks) * width * 0.7f).coerceIn(55f, 150f)
            val count = if (progress.isUltimateActive) 10 else 3
            drawUtils.drawGlowingOrb(canvas, px, py, r * 0.65f, 0xFFD50000.toInt(), 0xFF140008.toInt())
            repeat(count) {
                particlePool.emit(
                    x = px + (random.nextFloat() - 0.5f) * r,
                    y = py + (random.nextFloat() - 0.5f) * r * 0.5f,
                    vx = (random.nextFloat() - 0.5f) * 90f,
                    vy = -180f - random.nextFloat() * 260f,
                    size = 14f + random.nextFloat() * 14f,
                    endSize = 2f,
                    lifetime = 0.65f,
                    color = if (random.nextBoolean()) 0xFF1A0010.toInt() else 0xFFFF1744.toInt(),
                )
            }
        }
    }

    private fun renderGojoHollowPurple(
        canvas: Canvas,
        width: Float,
        height: Float,
        snapshot: TrackingSnapshot,
        progress: SequenceProgress,
        angleDeg: Float,
    ) {
        // Đôi mắt Lục Nhãn (Six Eyes) xanh phát sáng nếu thấy khuôn mặt
        for (face in snapshot.faces) {
            val eyeRadius = (face.faceScale * width * 0.08f).coerceIn(13f, 40f)
            val (lx, ly) = HandCoordinateMapper.toCanvasPoint(face.leftIris, width, height, snapshot.isFrontCamera)
            val (rx, ry) = HandCoordinateMapper.toCanvasPoint(face.rightIris, width, height, snapshot.isFrontCamera)
            drawUtils.drawEyeOverlay(canvas, lx, ly, eyeRadius, "eye_six_eyes", angleDeg, 0xFF00E5FF.toInt())
            drawUtils.drawEyeOverlay(canvas, rx, ry, eyeRadius, "eye_six_eyes", angleDeg, 0xFF00E5FF.toInt())
        }

        // Bước 0/1 = Thương (Blue), Bước 2 = Hách (Red), Ultimate = Hư Thức Tử (Hollow Purple)
        snapshot.hands.forEachIndexed { idx, hand ->
            val (px, py) = smoothedPalm(idx, hand.landmarks, width, height, snapshot.isFrontCamera)
            val r = (HandCoordinateMapper.palmScale(hand.landmarks) * width * 0.85f).coerceIn(60f, 180f)
            when {
                progress.isUltimateActive -> {
                    drawUtils.drawGlowingOrb(canvas, px, py, r * 1.15f, 0xFFD500F9.toInt(), Color.WHITE)
                    drawUtils.drawMysticPortalRing(canvas, px, py, r * 1.3f, angleDeg * 1.8f, 0xFFE040FB.toInt())
                    emitRadialSparks(px, py, 8, 0xFFE040FB.toInt(), 300f)
                }
                progress.completedCount == 1 -> {
                    drawUtils.drawGlowingOrb(canvas, px, py, r * 0.7f, 0xFF00B0FF.toInt(), Color.WHITE)
                    emitRadialSparks(px, py, 4, 0xFF40C4FF.toInt(), 160f)
                }
                progress.completedCount >= 2 -> {
                    drawUtils.drawGlowingOrb(canvas, px, py, r * 0.85f, 0xFFFF1744.toInt(), Color.WHITE)
                    emitRadialSparks(px, py, 5, 0xFFFF5252.toInt(), 200f)
                }
                else -> {
                    drawUtils.drawGlowingOrb(canvas, px, py, r * 0.45f, 0xFF00E5FF.toInt(), Color.WHITE, 0.75f)
                }
            }
        }
    }

    private fun renderRasenganShuriken(
        canvas: Canvas,
        width: Float,
        height: Float,
        snapshot: TrackingSnapshot,
        progress: SequenceProgress,
        angleDeg: Float,
    ) {
        snapshot.hands.forEachIndexed { idx, hand ->
            val (px, py) = smoothedPalm(idx, hand.landmarks, width, height, snapshot.isFrontCamera)
            val r = (HandCoordinateMapper.palmScale(hand.landmarks) * width * 0.9f).coerceIn(65f, 185f)
            if (progress.isUltimateActive) {
                drawUtils.drawSpinningShuriken(canvas, px, py, r * 1.15f, angleDeg * 2.5f, 0xFF18FFFF.toInt())
                emitRadialSparks(px, py, 7, 0xFF84FFFF.toInt(), 260f)
            } else {
                drawUtils.drawGlowingOrb(canvas, px, py, r * 0.55f, 0xFF00B0FF.toInt(), Color.WHITE)
                emitRadialSparks(px, py, 3, 0xFF00E5FF.toInt(), 120f)
            }
        }
    }

    private fun renderLaserEyes(
        canvas: Canvas,
        width: Float,
        height: Float,
        snapshot: TrackingSnapshot,
        angleDeg: Float,
        eyeSkinId: String,
        primaryColor: Int,
    ) {
        for (face in snapshot.faces) {
            val eyeRadius = (face.faceScale * width * 0.088f).coerceIn(14f, 44f)
            val (lx, ly) = HandCoordinateMapper.toCanvasPoint(face.leftIris, width, height, snapshot.isFrontCamera)
            val (rx, ry) = HandCoordinateMapper.toCanvasPoint(face.rightIris, width, height, snapshot.isFrontCamera)

            drawUtils.drawEyeOverlay(canvas, lx, ly, eyeRadius, eyeSkinId, angleDeg, primaryColor)
            drawUtils.drawEyeOverlay(canvas, rx, ry, eyeRadius, eyeSkinId, -angleDeg, primaryColor)

            // Mở to mắt hoặc nháy mắt -> bắn chùm tia Laser xuống phía trước kèm tia điện!
            val fireLaser = face.expression.isEyesWide || face.expression.isWinking || face.expression.isMouthOpen
            if (fireLaser) {
                val targetX = (lx + rx) * 0.5f + face.expression.headYawNormalized * width * 0.6f
                val targetY = height * 0.95f
                drawUtils.drawLightningBolt(canvas, lx, ly, targetX - 45f, targetY, primaryColor, 14f, 5, 10f, random)
                drawUtils.drawLightningBolt(canvas, rx, ry, targetX + 45f, targetY, primaryColor, 14f, 5, 10f, random)
                emitRadialSparks(lx, ly, 4, primaryColor, 180f)
                emitRadialSparks(rx, ry, 4, primaryColor, 180f)
            }
        }
    }

    private fun renderDragonBreath(
        canvas: Canvas,
        width: Float,
        height: Float,
        snapshot: TrackingSnapshot,
        primaryColor: Int,
        secondaryColor: Int,
    ) {
        for (face in snapshot.faces) {
            val (mx, my) = HandCoordinateMapper.toCanvasPoint(face.mouthCenter, width, height, snapshot.isFrontCamera)
            val openness = face.expression.mouthOpen

            if (openness >= 0.25f) {
                val intensity = ((openness - 0.2f) / 0.6f).coerceIn(0.3f, 1.3f)
                drawUtils.drawGlowingOrb(canvas, mx, my, 36f * intensity, primaryColor, secondaryColor, 0.85f)
                val emitCount = (12 * intensity).toInt().coerceIn(4, 18)
                val yawVx = face.expression.headYawNormalized * 420f
                repeat(emitCount) {
                    particlePool.emit(
                        x = mx + (random.nextFloat() - 0.5f) * 24f,
                        y = my + (random.nextFloat() - 0.5f) * 18f,
                        vx = yawVx + (random.nextFloat() - 0.5f) * 220f,
                        vy = 260f + random.nextFloat() * 340f * intensity,
                        size = 16f + random.nextFloat() * 18f * intensity,
                        endSize = 3f,
                        lifetime = 0.55f + random.nextFloat() * 0.25f,
                        color = if (random.nextBoolean()) primaryColor else secondaryColor,
                    )
                }
            }
        }
    }

    private fun renderFingerHeroes(
        canvas: Canvas,
        width: Float,
        height: Float,
        snapshot: TrackingSnapshot,
        packId: String,
        nowMs: Long,
    ) {
        val names = when (packId) {
            "pack_pets" -> listOf("MÈO", "RỒNG", "CÁO", "THỎ", "CÚ")
            "pack_cyber" -> listOf("BOT-1", "BOT-2", "BOT-3", "BOT-4", "BOT-5")
            else -> listOf("NINJA", "LỬA", "SÉT", "BĂNG", "SAO")
        }
        val colors = intArrayOf(
            0xFFFF5252.toInt(),
            0xFF00E5FF.toInt(),
            0xFFFFD600.toInt(),
            0xFF69F0AE.toInt(),
            0xFFD500F9.toInt(),
        )

        snapshot.hands.forEachIndexed { hIdx, hand ->
            if (hand.landmarks.size < 21) return@forEachIndexed
            val baseRadius = (HandCoordinateMapper.palmScale(hand.landmarks) * width * 0.19f).coerceIn(22f, 46f)
            HandLandmarkIndex.FINGERTIPS.forEachIndexed { fIdx, landmarkIdx ->
                val raw = HandCoordinateMapper.toCanvasPoint(hand.landmarks[landmarkIdx], width, height, snapshot.isFrontCamera)
                val (sx, sy) = smoother.smooth("fh_${hIdx}_$fIdx", raw.first, raw.second)
                val bounce = sin((nowMs / 180.0) + fIdx * 1.1).toFloat() * 9f
                drawUtils.drawChibiCharacter(
                    canvas = canvas,
                    cx = sx,
                    cy = sy - baseRadius * 0.85f + bounce,
                    radius = baseRadius,
                    primaryColor = colors[fIdx % colors.size],
                    secondaryColor = Color.WHITE,
                    label = names[fIdx],
                )
            }
        }
    }

    private fun renderElementalFingerOrbs(
        canvas: Canvas,
        width: Float,
        height: Float,
        snapshot: TrackingSnapshot,
        nowMs: Long,
    ) {
        val elemColors = intArrayOf(
            0xFFFF5722.toInt(), // Lửa
            0xFF00E5FF.toInt(), // Băng
            0xFFFFEA00.toInt(), // Sét
            0xFF69F0AE.toInt(), // Gió
            0xFFD500F9.toInt(), // Hư không
        )
        snapshot.hands.forEachIndexed { hIdx, hand ->
            if (hand.landmarks.size < 21) return@forEachIndexed
            val r = (HandCoordinateMapper.palmScale(hand.landmarks) * width * 0.14f).coerceIn(16f, 34f)
            HandLandmarkIndex.FINGERTIPS.forEachIndexed { fIdx, landmarkIdx ->
                val raw = HandCoordinateMapper.toCanvasPoint(hand.landmarks[landmarkIdx], width, height, snapshot.isFrontCamera)
                val (sx, sy) = smoother.smooth("orb_${hIdx}_$fIdx", raw.first, raw.second)
                val orbitAngle = nowMs / 240.0 + fIdx * 1.25
                val ox = sx + cos(orbitAngle).toFloat() * r * 0.45f
                val oy = sy - r + sin(orbitAngle).toFloat() * r * 0.45f
                drawUtils.drawGlowingOrb(canvas, ox, oy, r, elemColors[fIdx], Color.WHITE)
            }
        }
    }

    private fun renderFireball(
        canvas: Canvas,
        width: Float,
        height: Float,
        snapshot: TrackingSnapshot,
        primaryColor: Int,
        secondaryColor: Int,
    ) {
        snapshot.hands.forEachIndexed { idx, hand ->
            val (px, py) = smoothedPalm(idx, hand.landmarks, width, height, snapshot.isFrontCamera)
            val gesture = classifier.classifySingleHand(hand.landmarks)
            val r = (HandCoordinateMapper.palmScale(hand.landmarks) * width * 0.62f).coerceIn(48f, 130f)

            if (gesture == GestureType.CLOSED_FIST) {
                // Nắm tay kích nổ tia lửa tứ phía
                drawUtils.drawGlowingOrb(canvas, px, py, r * 0.9f, secondaryColor, Color.WHITE)
                emitRadialSparks(px, py, 10, primaryColor, 340f)
            } else {
                drawUtils.drawGlowingOrb(canvas, px, py - r * 0.25f, r * 0.72f, primaryColor, secondaryColor)
                repeat(8) {
                    particlePool.emit(
                        x = px + (random.nextFloat() - 0.5f) * r * 0.8f,
                        y = py + (random.nextFloat() - 0.5f) * r * 0.4f,
                        vx = (random.nextFloat() - 0.5f) * 80f,
                        vy = -170f - random.nextFloat() * 260f,
                        size = 12f + random.nextFloat() * 14f,
                        endSize = 2f,
                        lifetime = 0.55f,
                        color = if (random.nextBoolean()) primaryColor else secondaryColor,
                    )
                }
            }
        }
    }

    private fun renderLightningSurge(
        canvas: Canvas,
        width: Float,
        height: Float,
        snapshot: TrackingSnapshot,
        primaryColor: Int,
    ) {
        val palmPoints = snapshot.hands.mapIndexed { idx, hand ->
            smoothedPalm(idx, hand.landmarks, width, height, snapshot.isFrontCamera)
        }

        // Hồ quang sét phóng giữa 2 lòng bàn tay khi giơ 2 tay
        if (palmPoints.size >= 2) {
            val (x1, y1) = palmPoints[0]
            val (x2, y2) = palmPoints[1]
            repeat(3) {
                drawUtils.drawLightningBolt(canvas, x1, y1, x2, y2, primaryColor, 9f, 9, 42f, random)
            }
        }

        // Tia sét nhảy giữa ngón cái và ngón trỏ trên mỗi bàn tay
        snapshot.hands.forEach { hand ->
            if (hand.landmarks.size >= 21) {
                val (tx, ty) = HandCoordinateMapper.toCanvasPoint(hand.landmarks[HandLandmarkIndex.THUMB_TIP], width, height, snapshot.isFrontCamera)
                val (ix, iy) = HandCoordinateMapper.toCanvasPoint(hand.landmarks[HandLandmarkIndex.INDEX_TIP], width, height, snapshot.isFrontCamera)
                drawUtils.drawLightningBolt(canvas, tx, ty, ix, iy, primaryColor, 7f, 6, 22f, random)
                drawUtils.drawGlowingOrb(canvas, ix, iy, 20f, primaryColor, Color.WHITE)
            }
        }
    }

    private fun renderMysticPortalAndTrails(
        canvas: Canvas,
        width: Float,
        height: Float,
        snapshot: TrackingSnapshot,
        angleDeg: Float,
        primaryColor: Int,
    ) {
        var addedTrailPoint = false
        snapshot.hands.forEachIndexed { idx, hand ->
            if (hand.landmarks.size < 21) return@forEachIndexed
            val gesture = classifier.classifySingleHand(hand.landmarks)
            if (gesture == GestureType.INDEX_POINT) {
                val raw = HandCoordinateMapper.toCanvasPoint(hand.landmarks[HandLandmarkIndex.INDEX_TIP], width, height, snapshot.isFrontCamera)
                val pt = smoother.smooth("trail_$idx", raw.first, raw.second)
                if (trailBuffer.size >= MAX_TRAIL_POINTS) trailBuffer.removeFirst()
                trailBuffer.addLast(pt)
                addedTrailPoint = true
                emitRadialSparks(pt.first, pt.second, 3, 0xFF00E5FF.toInt(), 110f)
            } else {
                val (px, py) = smoothedPalm(idx, hand.landmarks, width, height, snapshot.isFrontCamera)
                val r = (HandCoordinateMapper.palmScale(hand.landmarks) * width * 0.95f).coerceIn(70f, 195f)
                drawUtils.drawMysticPortalRing(canvas, px, py, r, angleDeg * 1.4f, primaryColor)
                // Bắn tàn lửa tiếp tuyến quanh vòng tròn cổng ma thuật
                repeat(5) {
                    val a = random.nextFloat() * 2f * PI.toFloat()
                    particlePool.emit(
                        x = px + cos(a) * r,
                        y = py + sin(a) * r,
                        vx = -sin(a) * 200f,
                        vy = cos(a) * 200f,
                        size = 8f,
                        endSize = 1f,
                        lifetime = 0.45f,
                        color = 0xFFFFAB00.toInt(),
                        gravityY = 240f,
                    )
                }
            }
        }

        if (!addedTrailPoint && trailBuffer.isNotEmpty()) {
            trailBuffer.removeFirst()
        }

        // Vẽ dải sáng Neon nối các điểm trong bộ đệm vệt sáng ngón trỏ
        if (trailBuffer.size >= 2) {
            trailPath.reset()
            val pts = trailBuffer.toList()
            trailPath.moveTo(pts[0].first, pts[0].second)
            for (i in 1 until pts.size) {
                trailPath.lineTo(pts[i].first, pts[i].second)
            }
            trailPaint.color = drawUtils.withAlpha(0xFF00E5FF.toInt(), 120)
            trailPaint.strokeWidth = 26f
            canvas.drawPath(trailPath, trailPaint)

            trailPaint.color = Color.WHITE
            trailPaint.strokeWidth = 9f
            canvas.drawPath(trailPath, trailPaint)
        }
    }

    private fun smoothedPalm(
        handIdx: Int,
        landmarks: List<com.example.handtrackingmagiceffect.domain.model.NormalizedPoint>,
        width: Float,
        height: Float,
        mirrorX: Boolean,
    ): Pair<Float, Float> {
        val raw = HandCoordinateMapper.toCanvasPoint(HandCoordinateMapper.palmCenter(landmarks), width, height, mirrorX)
        return smoother.smooth("palm_$handIdx", raw.first, raw.second)
    }

    private fun emitRadialSparks(cx: Float, cy: Float, count: Int, color: Int, speed: Float) {
        repeat(count) {
            val a = random.nextFloat() * 2f * PI.toFloat()
            val v = speed * (0.4f + random.nextFloat() * 0.8f)
            particlePool.emit(
                x = cx,
                y = cy,
                vx = cos(a) * v,
                vy = sin(a) * v,
                size = 7f + random.nextFloat() * 6f,
                endSize = 1f,
                lifetime = 0.45f,
                color = color,
            )
        }
    }

    private companion object {
        const val MAX_TRAIL_POINTS = 26
    }
}
