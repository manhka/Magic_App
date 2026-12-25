package com.example.handtrackingmagiceffect.engine.tracking

import android.content.Context
import android.util.Log
import com.example.handtrackingmagiceffect.domain.model.FaceExpression
import com.example.handtrackingmagiceffect.domain.model.NormalizedPoint
import com.example.handtrackingmagiceffect.domain.model.TrackedFace
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Bộ bọc MediaPipe [FaceLandmarker] chạy on-device hỗ trợ tối đa 2 khuôn mặt kèm 52 Blendshapes.
 * Trích xuất tọa độ con ngươi (Mắt), tâm miệng (Miệng), trán (Đầu), cùng mức độ nháy mắt/mở mắt/há miệng.
 */
class FaceLandmarkerHelper(
    context: Context,
    private val onResult: (List<TrackedFace>, Long) -> Unit,
    private val onError: (Throwable) -> Unit,
) {
    private var landmarker: FaceLandmarker? = null

    init {
        landmarker = createLandmarker(context, Delegate.GPU)
            ?: createLandmarker(context, Delegate.CPU)
    }

    private fun createLandmarker(context: Context, delegate: Delegate): FaceLandmarker? {
        return try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(MODEL_ASSET_PATH)
                .setDelegate(delegate)
                .build()

            val options = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumFaces(MAX_FACES)
                .setOutputFaceBlendshapes(true)
                .setMinFaceDetectionConfidence(0.45f)
                .setMinFacePresenceConfidence(0.45f)
                .setMinTrackingConfidence(0.45f)
                .setResultListener { result, _ -> handleResult(result) }
                .setErrorListener { e -> onError(e) }
                .build()

            FaceLandmarker.createFromOptions(context, options)
        } catch (t: Throwable) {
            Log.w(TAG, "Không thể khởi tạo FaceLandmarker với delegate=$delegate: ${t.message}")
            null
        }
    }

    fun detectAsync(mpImage: MPImage, timestampMs: Long) {
        try {
            landmarker?.detectAsync(mpImage, timestampMs)
        } catch (t: Throwable) {
            onError(t)
        }
    }

    fun close() {
        try {
            landmarker?.close()
        } catch (_: Throwable) {
        } finally {
            landmarker = null
        }
    }

    private fun handleResult(result: FaceLandmarkerResult) {
        val blendshapesAll = result.faceBlendshapes().orElse(emptyList())
        val faces = result.faceLandmarks().mapIndexedNotNull { idx, landmarks ->
            if (landmarks.size < 468) return@mapIndexedNotNull null
            val pts = landmarks.map { NormalizedPoint(it.x(), it.y(), it.z()) }

            // Chỉ số chuẩn 478 điểm MediaPipe Face Mesh:
            // 468 = con ngươi trái, 473 = con ngươi phải (dự phòng lấy trung điểm khóe mắt nếu thiếu)
            val leftIris = pts.getOrNull(468) ?: midpoint(pts[33], pts[133])
            val rightIris = pts.getOrNull(473) ?: midpoint(pts[362], pts[263])
            val mouthCenter = midpoint(pts[13], pts[14])
            val foreheadCenter = pts[10]
            val faceScale = hypot(pts[234].x - pts[454].x, pts[234].y - pts[454].y).coerceAtLeast(0.05f)

            // Đọc các hệ số biểu cảm (Blendshapes) cho Mắt & Miệng
            val scores = blendshapesAll.getOrNull(idx)
                ?.associate { it.categoryName() to it.score() }
                .orEmpty()

            val leftBlink = scores["eyeBlinkLeft"] ?: 0f
            val rightBlink = scores["eyeBlinkRight"] ?: 0f
            val eyesWide = maxOf(scores["eyeWideLeft"] ?: 0f, scores["eyeWideRight"] ?: 0f)
            val mouthOpen = scores["jawOpen"] ?: computeGeometricMouthOpen(pts, faceScale)

            // Ước lượng góc nghiêng đầu (roll) và độ quay ngang (yaw) từ hai mắt & sống mũi
            val rollRad = atan2((rightIris.y - leftIris.y).toDouble(), (rightIris.x - leftIris.x).toDouble()).toFloat()
            val eyeMidX = (leftIris.x + rightIris.x) * 0.5f
            val noseTipX = pts[1].x
            val yawNorm = ((noseTipX - eyeMidX) / faceScale).coerceIn(-1f, 1f)

            TrackedFace(
                landmarks = pts,
                leftIris = leftIris,
                rightIris = rightIris,
                mouthCenter = mouthCenter,
                foreheadCenter = foreheadCenter,
                faceScale = faceScale,
                expression = FaceExpression(
                    leftEyeBlink = leftBlink,
                    rightEyeBlink = rightBlink,
                    eyesWide = eyesWide,
                    mouthOpen = mouthOpen,
                    headTiltRollRad = rollRad,
                    headYawNormalized = yawNorm,
                ),
            )
        }
        onResult(faces, result.timestampMs())
    }

    private fun computeGeometricMouthOpen(pts: List<NormalizedPoint>, faceScale: Float): Float {
        val gap = hypot(pts[13].x - pts[14].x, pts[13].y - pts[14].y)
        return (gap / (faceScale * 0.35f)).coerceIn(0f, 1f)
    }

    private fun midpoint(a: NormalizedPoint, b: NormalizedPoint): NormalizedPoint =
        NormalizedPoint((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f, (a.z + b.z) * 0.5f)

    private companion object {
        const val TAG = "FaceLandmarkerHelper"
        const val MODEL_ASSET_PATH = "face_landmarker.task"
        const val MAX_FACES = 2
    }
}
