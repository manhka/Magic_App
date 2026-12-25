package com.example.handtrackingmagiceffect.engine.tracking

import android.content.Context
import android.util.Log
import com.example.handtrackingmagiceffect.domain.model.NormalizedPoint
import com.example.handtrackingmagiceffect.domain.model.TrackedHand
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

/**
 * Bộ bọc MediaPipe [HandLandmarker] chạy 100% on-device ở chế độ [RunningMode.LIVE_STREAM].
 * Hỗ trợ tối đa 4 bàn tay cùng lúc để phục vụ chế độ 2 người chơi (Đấu Sĩ, Đọ Chưởng 2P).
 * Tự động hạ từ GPU xuống CPU nếu thiết bị không tương thích GPU delegate.
 */
class HandLandmarkerHelper(
    context: Context,
    private val onResult: (List<TrackedHand>, Long) -> Unit,
    private val onError: (Throwable) -> Unit,
) {
    private var landmarker: HandLandmarker? = null

    init {
        landmarker = createLandmarker(context, Delegate.GPU)
            ?: createLandmarker(context, Delegate.CPU)
    }

    private fun createLandmarker(context: Context, delegate: Delegate): HandLandmarker? {
        return try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(MODEL_ASSET_PATH)
                .setDelegate(delegate)
                .build()

            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumHands(MAX_HANDS)
                .setMinHandDetectionConfidence(0.45f)
                .setMinHandPresenceConfidence(0.45f)
                .setMinTrackingConfidence(0.45f)
                .setResultListener { result, _ -> handleResult(result) }
                .setErrorListener { e -> onError(e) }
                .build()

            HandLandmarker.createFromOptions(context, options)
        } catch (t: Throwable) {
            Log.w(TAG, "Không thể khởi tạo HandLandmarker với delegate=$delegate: ${t.message}")
            null
        }
    }

    /** Đẩy ảnh khung hình hiện tại vào pipeline nhận diện bất đồng bộ của MediaPipe. */
    fun detectAsync(mpImage: MPImage, timestampMs: Long) {
        try {
            landmarker?.detectAsync(mpImage, timestampMs)
        } catch (t: Throwable) {
            onError(t)
        }
    }

    /** Giải phóng bộ nhớ native của MediaPipe khi rời khỏi màn hình Camera. */
    fun close() {
        try {
            landmarker?.close()
        } catch (_: Throwable) {
        } finally {
            landmarker = null
        }
    }

    private fun handleResult(result: HandLandmarkerResult) {
        val hands = result.landmarks().mapIndexed { idx, landmarkList ->
            val points = landmarkList.map { lm -> NormalizedPoint(lm.x(), lm.y(), lm.z()) }
            val handednessCategory = result.handednesses().getOrNull(idx)?.firstOrNull()
            val isRight = handednessCategory?.categoryName()?.equals("Right", ignoreCase = true) ?: (idx % 2 == 1)
            val score = handednessCategory?.score() ?: 1f
            TrackedHand(landmarks = points, isRightHand = isRight, confidence = score)
        }
        onResult(hands, result.timestampMs())
    }

    private companion object {
        const val TAG = "HandLandmarkerHelper"
        const val MODEL_ASSET_PATH = "hand_landmarker.task"
        const val MAX_HANDS = 4
    }
}
