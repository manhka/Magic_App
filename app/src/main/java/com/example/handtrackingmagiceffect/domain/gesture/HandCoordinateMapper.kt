package com.example.handtrackingmagiceffect.domain.gesture

import com.example.handtrackingmagiceffect.domain.model.NormalizedPoint
import kotlin.math.hypot
import kotlin.math.max

/**
 * Các chỉ số điểm mốc quan trọng trong chuẩn 21 điểm của MediaPipe HandLandmarker.
 */
object HandLandmarkIndex {
    const val WRIST = 0
    const val THUMB_MCP = 2
    const val THUMB_TIP = 4
    const val INDEX_MCP = 5
    const val INDEX_PIP = 6
    const val INDEX_TIP = 8
    const val MIDDLE_MCP = 9
    const val MIDDLE_PIP = 10
    const val MIDDLE_TIP = 12
    const val RING_MCP = 13
    const val RING_PIP = 14
    const val RING_TIP = 16
    const val PINKY_MCP = 17
    const val PINKY_PIP = 18
    const val PINKY_TIP = 20

    val FINGERTIPS = intArrayOf(THUMB_TIP, INDEX_TIP, MIDDLE_TIP, RING_TIP, PINKY_TIP)

    /** Danh sách các cạnh nối để vẽ khung xương bàn tay (Debug Skeleton). */
    val CONNECTIONS = listOf(
        0 to 1, 1 to 2, 2 to 3, 3 to 4,
        0 to 5, 5 to 6, 6 to 7, 7 to 8,
        5 to 9, 9 to 10, 10 to 11, 11 to 12,
        9 to 13, 13 to 14, 14 to 15, 15 to 16,
        13 to 17, 0 to 17, 17 to 18, 18 to 19, 19 to 20,
    )
}

/**
 * Tiện ích chuyển đổi tọa độ chuẩn hóa [0..1] sang tọa độ pixel trên Canvas
 * và tính các đại lượng hình học bất biến theo khoảng cách (tâm lòng bàn tay, tỷ lệ bàn tay).
 */
object HandCoordinateMapper {

    /**
     * Chiếu điểm chuẩn hóa sang tọa độ pixel màn hình.
     * Khi dùng camera trước ([mirrorX] = true), trục X được lật gương (1f - x)
     * để hiệu ứng bám đúng chiều bàn tay người dùng nhìn thấy trên màn hình.
     */
    fun toCanvasPoint(
        point: NormalizedPoint,
        canvasWidth: Float,
        canvasHeight: Float,
        mirrorX: Boolean,
    ): Pair<Float, Float> {
        val mappedX = if (mirrorX) 1f - point.x else point.x
        return Pair(mappedX * canvasWidth, point.y * canvasHeight)
    }

    /**
     * Tính tâm lòng bàn tay bằng trung bình cộng cổ tay và 4 khớp gốc ngón tay (MCP).
     * Cách tính này ổn định hơn nhiều so với chỉ dùng một điểm đơn lẻ.
     */
    fun palmCenter(landmarks: List<NormalizedPoint>): NormalizedPoint {
        if (landmarks.size < 21) return NormalizedPoint(0.5f, 0.5f, 0f)
        val indices = intArrayOf(
            HandLandmarkIndex.WRIST,
            HandLandmarkIndex.INDEX_MCP,
            HandLandmarkIndex.MIDDLE_MCP,
            HandLandmarkIndex.RING_MCP,
            HandLandmarkIndex.PINKY_MCP,
        )
        var sumX = 0f
        var sumY = 0f
        var sumZ = 0f
        for (i in indices) {
            val p = landmarks[i]
            sumX += p.x
            sumY += p.y
            sumZ += p.z
        }
        val count = indices.size.toFloat()
        return NormalizedPoint(sumX / count, sumY / count, sumZ / count)
    }

    /**
     * Tính kích thước chuẩn hóa của bàn tay (khoảng cách từ cổ tay tới gốc ngón giữa).
     * Dùng làm mẫu số để mọi ngưỡng nhận diện cử chỉ không phụ thuộc tay gần hay xa camera.
     */
    fun palmScale(landmarks: List<NormalizedPoint>): Float {
        if (landmarks.size < 21) return 0.001f
        val d = distance2D(landmarks[HandLandmarkIndex.WRIST], landmarks[HandLandmarkIndex.MIDDLE_MCP])
        return max(d, 0.001f)
    }

    /** Khoảng cách Euclid 2D giữa hai điểm chuẩn hóa. */
    fun distance2D(a: NormalizedPoint, b: NormalizedPoint): Float =
        hypot(a.x - b.x, a.y - b.y)
}
