package com.example.handtrackingmagiceffect.domain.model

/**
 * Điểm tọa độ chuẩn hóa trong không gian [0f..1f] từ MediaPipe.
 * Trục X từ trái sang phải, trục Y từ trên xuống dưới, trục Z biểu thị độ sâu tương đối.
 */
data class NormalizedPoint(
    val x: Float,
    val y: Float,
    val z: Float = 0f,
)

/**
 * Dữ liệu của một bàn tay (gồm đúng 21 điểm mốc theo chuẩn MediaPipe HandLandmarker).
 */
data class TrackedHand(
    val landmarks: List<NormalizedPoint>,
    val isRightHand: Boolean,
    val confidence: Float = 1f,
)

/**
 * Trạng thái biểu cảm khuôn mặt trích xuất từ FaceLandmarker (blendshapes + hình học).
 * Tất cả hệ số biểu cảm nằm trong khoảng [0f..1f].
 */
data class FaceExpression(
    val leftEyeBlink: Float = 0f,
    val rightEyeBlink: Float = 0f,
    val eyesWide: Float = 0f,
    val mouthOpen: Float = 0f,
    val headTiltRollRad: Float = 0f,
    val headYawNormalized: Float = 0f,
) {
    /** Miệng đang há đủ rộng để phun lửa hoặc ăn vật phẩm. */
    val isMouthOpen: Boolean get() = mouthOpen >= 0.36f

    /** Đang nháy một bên mắt (chỉ một mắt nhắm, mắt kia mở). */
    val isWinking: Boolean get() = (leftEyeBlink >= 0.55f) xor (rightEyeBlink >= 0.55f)

    /** Cả hai mắt đang mở to để bắn Laser hoặc kích hoạt nhãn thuật. */
    val isEyesWide: Boolean get() = eyesWide >= 0.42f && leftEyeBlink < 0.35f && rightEyeBlink < 0.35f
}

/**
 * Dữ liệu khuôn mặt đã chuẩn hóa cho các game/hiệu ứng dùng Mắt, Đầu, Miệng.
 */
data class TrackedFace(
    val landmarks: List<NormalizedPoint>,
    val leftIris: NormalizedPoint,
    val rightIris: NormalizedPoint,
    val mouthCenter: NormalizedPoint,
    val foreheadCenter: NormalizedPoint,
    val faceScale: Float,
    val expression: FaceExpression,
)

/**
 * Ảnh chụp trạng thái tracking đa phương thức tại một khung hình (hỗ trợ tối đa 4 tay & 2 mặt).
 */
data class TrackingSnapshot(
    val hands: List<TrackedHand> = emptyList(),
    val faces: List<TrackedFace> = emptyList(),
    val timestampMs: Long = 0L,
    val isFrontCamera: Boolean = true,
)
