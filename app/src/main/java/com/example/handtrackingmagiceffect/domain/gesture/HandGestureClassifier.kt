package com.example.handtrackingmagiceffect.domain.gesture

import com.example.handtrackingmagiceffect.domain.model.GestureType
import com.example.handtrackingmagiceffect.domain.model.NormalizedPoint
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot

/**
 * Bộ phân loại cử chỉ bàn tay thuần toán học (không phụ thuộc Android SDK),
 * hoạt động dựa trên tỷ lệ duỗi/co của từng ngón tay so với cổ tay và kích thước lòng bàn tay.
 */
class HandGestureClassifier {

    /**
     * Phân loại cử chỉ trên toàn khung hình (ưu tiên cử chỉ 2 tay như Chắp tay trước,
     * sau đó mới xét cử chỉ của từng bàn tay đơn lẻ).
     */
    fun classifyFrame(snapshot: TrackingSnapshot): GestureType {
        if (snapshot.hands.isEmpty()) return GestureType.NONE

        // Kiểm tra cử chỉ chắp 2 tay (dùng cho ấn Saru / Monkey hoặc kết ấn 2 tay)
        if (snapshot.hands.size >= 2) {
            val h0 = snapshot.hands[0].landmarks
            val h1 = snapshot.hands[1].landmarks
            if (h0.size >= 21 && h1.size >= 21) {
                val c0 = HandCoordinateMapper.palmCenter(h0)
                val c1 = HandCoordinateMapper.palmCenter(h1)
                val avgScale = (HandCoordinateMapper.palmScale(h0) + HandCoordinateMapper.palmScale(h1)) * 0.5f
                if (HandCoordinateMapper.distance2D(c0, c1) < avgScale * TWO_HAND_CLASP_RATIO) {
                    return GestureType.TWO_HAND_CLASP
                }
            }
        }

        // Trả về cử chỉ rõ ràng đầu tiên từ các bàn tay đang thấy
        for (hand in snapshot.hands) {
            val gesture = classifySingleHand(hand.landmarks)
            if (gesture != GestureType.NONE) return gesture
        }
        return GestureType.NONE
    }

    /**
     * Phân loại cử chỉ cho một bàn tay gồm đúng 21 điểm mốc.
     */
    fun classifySingleHand(landmarks: List<NormalizedPoint>): GestureType {
        if (landmarks.size < 21) return GestureType.NONE

        val wrist = landmarks[HandLandmarkIndex.WRIST]
        val scale = HandCoordinateMapper.palmScale(landmarks)

        // 1. Kiểm tra chụm ngón cái & ngón trỏ (Pinch / Ram / Hollow Purple)
        val pinchDist = HandCoordinateMapper.distance2D(
            landmarks[HandLandmarkIndex.THUMB_TIP],
            landmarks[HandLandmarkIndex.INDEX_TIP],
        )
        val middleExtended = isFingerExtended(wrist, landmarks[HandLandmarkIndex.MIDDLE_PIP], landmarks[HandLandmarkIndex.MIDDLE_TIP])
        val ringExtended = isFingerExtended(wrist, landmarks[HandLandmarkIndex.RING_PIP], landmarks[HandLandmarkIndex.RING_TIP])
        val pinkyExtended = isFingerExtended(wrist, landmarks[HandLandmarkIndex.PINKY_PIP], landmarks[HandLandmarkIndex.PINKY_TIP])
        val indexExtended = isFingerExtended(wrist, landmarks[HandLandmarkIndex.INDEX_PIP], landmarks[HandLandmarkIndex.INDEX_TIP])

        if (pinchDist < scale * PINCH_RATIO) {
            return GestureType.PINCH
        }

        // 2. Xác định tổ hợp ngón tay đang duỗi
        return when {
            indexExtended && middleExtended && ringExtended && pinkyExtended -> GestureType.OPEN_PALM
            !indexExtended && !middleExtended && !ringExtended && !pinkyExtended -> GestureType.CLOSED_FIST
            indexExtended && !middleExtended && !ringExtended && !pinkyExtended -> GestureType.INDEX_POINT
            indexExtended && middleExtended && !ringExtended && !pinkyExtended -> GestureType.PEACE_VICTORY
            indexExtended && !middleExtended && !ringExtended && pinkyExtended -> GestureType.ROCK_HORNS
            else -> GestureType.NONE
        }
    }

    /**
     * Một ngón tay được xem là "đang duỗi" khi khoảng cách từ cổ tay tới đầu ngón (TIP)
     * lớn hơn rõ rệt so với khoảng cách từ cổ tay tới khớp giữa (PIP).
     */
    private fun isFingerExtended(
        wrist: NormalizedPoint,
        pip: NormalizedPoint,
        tip: NormalizedPoint,
    ): Boolean {
        val tipDist = HandCoordinateMapper.distance2D(wrist, tip)
        val pipDist = HandCoordinateMapper.distance2D(wrist, pip)
        return tipDist > pipDist * EXTENDED_RATIO
    }

    private companion object {
        const val EXTENDED_RATIO = 1.12f
        const val PINCH_RATIO = 0.36f
        const val TWO_HAND_CLASP_RATIO = 1.45f
    }
}
