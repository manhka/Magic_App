package com.example.handtrackingmagiceffect.engine.vfx

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.handtrackingmagiceffect.domain.gesture.HandCoordinateMapper
import com.example.handtrackingmagiceffect.domain.gesture.HandLandmarkIndex
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot

/**
 * Lớp vẽ khung xương debug (21 điểm bàn tay + điểm mắt/miệng/trán) khi người dùng bật tùy chọn Debug.
 */
class SkeletonDebugRenderer {

    private val bonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCC00E5FF.toInt()
        strokeWidth = 5f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val jointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFF2E63.toInt()
        style = Paint.Style.FILL
    }

    fun draw(canvas: Canvas, width: Float, height: Float, snapshot: TrackingSnapshot) {
        // Vẽ khung xương 21 điểm cho từng bàn tay
        for (hand in snapshot.hands) {
            if (hand.landmarks.size < 21) continue
            val pts = hand.landmarks.map {
                HandCoordinateMapper.toCanvasPoint(it, width, height, snapshot.isFrontCamera)
            }
            for ((a, b) in HandLandmarkIndex.CONNECTIONS) {
                canvas.drawLine(pts[a].first, pts[a].second, pts[b].first, pts[b].second, bonePaint)
            }
            pts.forEachIndexed { idx, (x, y) ->
                val isTip = idx in HandLandmarkIndex.FINGERTIPS
                canvas.drawCircle(x, y, if (isTip) 10f else 6f, if (isTip) tipPaint else jointPaint)
            }
        }

        // Vẽ 4 mốc khuôn mặt quan trọng (2 mắt, miệng, trán)
        for (face in snapshot.faces) {
            val points = listOf(face.leftIris, face.rightIris, face.mouthCenter, face.foreheadCenter)
            for (pt in points) {
                val (x, y) = HandCoordinateMapper.toCanvasPoint(pt, width, height, snapshot.isFrontCamera)
                canvas.drawCircle(x, y, 10f, tipPaint)
            }
        }
    }
}
