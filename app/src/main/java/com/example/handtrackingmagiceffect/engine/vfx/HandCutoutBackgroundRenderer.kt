package com.example.handtrackingmagiceffect.engine.vfx

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.example.handtrackingmagiceffect.domain.gesture.HandCoordinateMapper
import com.example.handtrackingmagiceffect.domain.gesture.HandLandmarkIndex
import com.example.handtrackingmagiceffect.domain.model.TrackedHand
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Bộ dựng **Nền Võ Đường (`bg.png`) + Tách Nền Chỉ Hiển Thị Bàn Tay Thật**:
 * - Vẽ ảnh nền võ đường full-screen (tự cắt giữa center-crop & cache 1 lần theo kích thước màn hình -> 0 lag!).
 * - Dùng 21 mốc khớp bàn tay MediaPipe để **đục một cửa sổ trong suốt mềm mại (`DST_OUT`)**
 *   đúng theo hình dáng bàn tay + cổ tay trên lớp `OverlayEffect`.
 * - Vì `OverlayEffect` nằm ngay phía trên luồng camera thật, chỗ bị đục trong suốt sẽ để lộ
 *   **DUY NHẤT bàn tay thật từ camera ở 60 FPS**, còn khuôn mặt và phông nền phòng thật bị che 100%!
 */
class HandCutoutBackgroundRenderer {

    private var rawBackground: Bitmap? = null
    private var scaledCache: Bitmap? = null
    private var cachedW: Int = 0
    private var cachedH: Int = 0

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    // 3 lớp bút đục lỗ DST_OUT tạo viền mềm mại (feathered edge) siêu mượt mà không cần BlurMaskFilter nặng CPU!
    private val cutOuterFeather = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        color = 0x4CFFFFFF
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val cutMidFeather = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        color = 0xB8FFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val cutSolidStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val cutSolidFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val cutOuterFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        color = 0x55FFFFFF
        style = Paint.Style.FILL
    }

    private val palmPath = Path()
    private val ptX = FloatArray(21)
    private val ptY = FloatArray(21)

    fun setBackgroundBitmap(bitmap: Bitmap?) {
        if (rawBackground === bitmap) return
        rawBackground = bitmap
        scaledCache?.recycle()
        scaledCache = null
        cachedW = 0
        cachedH = 0
    }

    /**
     * Vẽ ảnh nền võ đường full-screen rồi đục lỗ trong suốt đúng hình bàn tay đang giơ trước camera.
     */
    fun render(
        canvas: Canvas,
        width: Float,
        height: Float,
        hands: List<TrackedHand>,
        isFrontCamera: Boolean,
    ) {
        val wInt = width.roundToInt().coerceAtLeast(64)
        val hInt = height.roundToInt().coerceAtLeast(64)
        val bg = ensureScaledBackground(wInt, hInt)
        if (bg != null) {
            canvas.drawBitmap(bg, 0f, 0f, bgPaint)
        } else {
            // Dự phòng tông hoàng hôn võ đường nếu chưa nạp được file ảnh
            canvas.drawColor(0xFF1D1328.toInt())
        }

        // Đục lỗ trong suốt mềm mại đúng theo 21 điểm khớp của mỗi bàn tay -> chỉ hiện bàn tay thật!
        for (hand in hands) {
            if (hand.landmarks.size < 21) continue
            punchHandCutout(canvas, width, height, hand, isFrontCamera)
        }
    }

    private fun punchHandCutout(
        canvas: Canvas,
        width: Float,
        height: Float,
        hand: TrackedHand,
        isFrontCamera: Boolean,
    ) {
        for (i in 0 until 21) {
            val (cx, cy) = HandCoordinateMapper.toCanvasPoint(hand.landmarks[i], width, height, isFrontCamera)
            ptX[i] = cx
            ptY[i] = cy
        }

        // Tính kích thước bàn tay thực tế trên khung hình để độ dày ngón tay/lòng bàn tay tự co giãn chuẩn
        val palmLen = hypot(
            ptX[HandLandmarkIndex.MIDDLE_MCP] - ptX[HandLandmarkIndex.WRIST],
            ptY[HandLandmarkIndex.MIDDLE_MCP] - ptY[HandLandmarkIndex.WRIST],
        ).coerceIn(48f, minOf(width, height) * 0.48f)

        val fingerThick = (palmLen * 0.25f).coerceIn(18f, 68f)
        val thumbThick = fingerThick * 1.18f
        val palmRim = (palmLen * 0.34f).coerceIn(24f, 90f)

        // Dựng đa giác lòng bàn tay khép kín (Cổ tay -> Ngón cái -> 4 khớp gốc ngón tay)
        palmPath.reset()
        palmPath.moveTo(ptX[HandLandmarkIndex.WRIST], ptY[HandLandmarkIndex.WRIST])
        palmPath.lineTo(ptX[1], ptY[1]) // THUMB_CMC
        palmPath.lineTo(ptX[HandLandmarkIndex.THUMB_MCP], ptY[HandLandmarkIndex.THUMB_MCP])
        palmPath.lineTo(ptX[HandLandmarkIndex.INDEX_MCP], ptY[HandLandmarkIndex.INDEX_MCP])
        palmPath.lineTo(ptX[HandLandmarkIndex.MIDDLE_MCP], ptY[HandLandmarkIndex.MIDDLE_MCP])
        palmPath.lineTo(ptX[HandLandmarkIndex.RING_MCP], ptY[HandLandmarkIndex.RING_MCP])
        palmPath.lineTo(ptX[HandLandmarkIndex.PINKY_MCP], ptY[HandLandmarkIndex.PINKY_MCP])
        palmPath.close()

        // Điểm kéo dài tự nhiên xuống cổ tay/cẳng tay để bàn tay không bị cắt cụt
        val wx = ptX[HandLandmarkIndex.WRIST]
        val wy = ptY[HandLandmarkIndex.WRIST]
        val mx = ptX[HandLandmarkIndex.MIDDLE_MCP]
        val my = ptY[HandLandmarkIndex.MIDDLE_MCP]
        val dx = (wx - mx) / palmLen
        val dy = (wy - my) / palmLen
        val armX = wx + dx * palmLen * 0.85f
        val armY = wy + dy * palmLen * 0.85f
        val armThick = (palmLen * 0.68f).coerceIn(44f, 165f)

        // Pass 1: Viền mờ ngoài cùng (soft outer feather)
        drawHandSkeletonCut(canvas, cutOuterFeather, thumbThick * 1.48f, fingerThick * 1.48f, palmRim * 1.38f, armThick * 1.24f, wx, wy, armX, armY)
        canvas.drawPath(palmPath, cutOuterFill)

        // Pass 2: Viền bán trong suốt giữa
        drawHandSkeletonCut(canvas, cutMidFeather, thumbThick * 1.24f, fingerThick * 1.24f, palmRim * 1.18f, armThick * 1.12f, wx, wy, armX, armY)

        // Pass 3: Lõi bàn tay trong suốt 100% (hiện rõ từng chi tiết bàn tay thật từ camera!)
        canvas.drawPath(palmPath, cutSolidFill)
        drawHandSkeletonCut(canvas, cutSolidStroke, thumbThick, fingerThick, palmRim, armThick, wx, wy, armX, armY)
    }

    private fun drawHandSkeletonCut(
        canvas: Canvas,
        paint: Paint,
        thumbW: Float,
        fingerW: Float,
        palmRimW: Float,
        armW: Float,
        wx: Float,
        wy: Float,
        armX: Float,
        armY: Float,
    ) {
        // Cổ tay & phần cẳng tay nối xuống mép dưới
        paint.strokeWidth = armW
        canvas.drawLine(wx, wy, armX, armY, paint)

        // Khung viền ngoài lòng bàn tay (làm đầy các rìa mu/cạnh bàn tay)
        paint.strokeWidth = palmRimW
        canvas.drawPath(palmPath, paint)

        // Ngón cái (dày hơn các ngón khác một chút)
        paint.strokeWidth = thumbW
        canvas.drawLine(ptX[1], ptY[1], ptX[2], ptY[2], paint)
        canvas.drawLine(ptX[2], ptY[2], ptX[3], ptY[3], paint)
        paint.strokeWidth = thumbW * 0.88f
        canvas.drawLine(ptX[3], ptY[3], ptX[4], ptY[4], paint)

        // 4 ngón tay: Trỏ, Giữa, Áp út, Út (thon dần từ gốc ra đầu ngón)
        for (base in FINGER_BASES) {
            val scale = if (base == 17) 0.84f else 1f
            paint.strokeWidth = fingerW * scale * 1.06f
            canvas.drawLine(ptX[base], ptY[base], ptX[base + 1], ptY[base + 1], paint)
            paint.strokeWidth = fingerW * scale * 0.94f
            canvas.drawLine(ptX[base + 1], ptY[base + 1], ptX[base + 2], ptY[base + 2], paint)
            paint.strokeWidth = fingerW * scale * 0.84f
            canvas.drawLine(ptX[base + 2], ptY[base + 2], ptX[base + 3], ptY[base + 3], paint)
        }
    }

    private fun ensureScaledBackground(targetW: Int, targetH: Int): Bitmap? {
        val raw = rawBackground ?: return null
        if (raw.isRecycled) return null
        if (scaledCache != null && cachedW == targetW && cachedH == targetH) {
            return scaledCache
        }
        scaledCache?.recycle()

        // Center-crop ảnh ngang võ đường vào đúng khung hình dọc điện thoại (giữ trọn cửa sổ hoàng hôn + 2 chiếu tatami!)
        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val srcRatio = raw.width.toFloat() / raw.height.toFloat()
        val dstRatio = targetW.toFloat() / targetH.toFloat()
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (raw.height * dstRatio).roundToInt().coerceIn(1, raw.width)
            val left = (raw.width - cropW) / 2
            Rect(left, 0, left + cropW, raw.height)
        } else {
            val cropH = (raw.width / dstRatio).roundToInt().coerceIn(1, raw.height)
            val top = (raw.height - cropH) / 2
            Rect(0, top, raw.width, top + cropH)
        }
        val dstRect = RectF(0f, 0f, targetW.toFloat(), targetH.toFloat())
        c.drawBitmap(raw, srcRect, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

        // Phủ vignette tối dịu trên đỉnh & đáy giúp HUD xanh neon và bóng bay 3D nổi bật rõ nét hơn
        val topVig = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, targetH * 0.24f, 0x700A0D1E, 0x00000000, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, targetW.toFloat(), targetH * 0.24f, topVig)

        val botVig = Paint().apply {
            shader = LinearGradient(0f, targetH * 0.78f, 0f, targetH.toFloat(), 0x00000000, 0x660A0D1E, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, targetH * 0.78f, targetW.toFloat(), targetH.toFloat(), botVig)

        scaledCache = bmp
        cachedW = targetW
        cachedH = targetH
        return bmp
    }

    private companion object {
        val FINGER_BASES = intArrayOf(5, 9, 13, 17)
    }
}
