package com.example.handtrackingmagiceffect.domain.gesture

import com.example.handtrackingmagiceffect.domain.model.GestureStep
import com.example.handtrackingmagiceffect.domain.model.GestureType

/**
 * Ảnh chụp tiến trình hoàn thành chuỗi kết ấn (dùng cho cả HUD hiển thị lẫn VFX Engine).
 *
 * @property steps Danh sách toàn bộ bước kết ấn của hiệu ứng.
 * @property completedCount Số bước đã hoàn thành (0..steps.size).
 * @property currentHoldProgress Phần trăm giữ ấn hiện tại [0f..1f] để vẽ vòng tiến trình.
 * @property isUltimateActive Đã kích hoạt tuyệt chiêu cuối hay chưa.
 * @property lastCompletedLabel Tên bước vừa hoàn thành gần nhất (vd: "Ushi (Ox)").
 */
data class SequenceProgress(
    val steps: List<GestureStep>,
    val completedCount: Int,
    val currentHoldProgress: Float,
    val isUltimateActive: Boolean,
    val lastCompletedLabel: String?,
)

/**
 * Máy trạng thái theo dõi chuỗi kết ấn nhiều bước có chống nhiễu (debounce).
 *
 * Cơ chế chống nhiễu:
 * - Người chơi phải giữ đúng cử chỉ ít nhất [holdDurationMs] (mặc định 350ms) để chốt bước.
 * - Cho phép mất tay tạm thời dưới [handLostGraceMs] (250ms) mà không bị reset bước đang giữ.
 * - Sau khi hoàn thành toàn bộ chuỗi, tuyệt chiêu duy trì suốt khi còn tay và thêm [ultimateDecayMs] (2000ms).
 */
class GestureSequenceEngine(
    private val steps: List<GestureStep>,
    private val holdDurationMs: Long = DEFAULT_HOLD_MS,
    private val handLostGraceMs: Long = DEFAULT_HAND_LOST_GRACE_MS,
    private val sequenceTimeoutMs: Long = DEFAULT_SEQUENCE_TIMEOUT_MS,
    private val ultimateDecayMs: Long = DEFAULT_ULTIMATE_DECAY_MS,
) {
    private var completedCount: Int = 0
    private var holdStartMs: Long? = null
    private var lastMatchTimeMs: Long = 0L
    private var lastStepCompletedMs: Long = 0L
    private var lastHandSeenMs: Long = 0L
    private var isUltimateActive: Boolean = false
    private var lastCompletedLabel: String? = null

    /**
     * Cập nhật máy trạng thái theo cử chỉ hiện tại và mốc thời gian xác định [timestampMs].
     */
    fun update(
        detectedGesture: GestureType,
        hasHand: Boolean,
        timestampMs: Long,
    ): SequenceProgress {
        if (hasHand) {
            lastHandSeenMs = timestampMs
        }

        // Với hiệu ứng không cần chuỗi kết ấn (Magic/Finger/Filter), kích hoạt ngay khi có tay
        if (steps.isEmpty()) {
            val active = hasHand || (lastHandSeenMs > 0L && timestampMs - lastHandSeenMs <= ultimateDecayMs)
            return SequenceProgress(
                steps = emptyList(),
                completedCount = 0,
                currentHoldProgress = if (active) 1f else 0f,
                isUltimateActive = active,
                lastCompletedLabel = null,
            )
        }

        // Nếu tuyệt chiêu đã bật, giữ bật khi còn thấy tay hoặc trong thời gian tắt dần
        if (isUltimateActive) {
            if (!hasHand && timestampMs - lastHandSeenMs > ultimateDecayMs) {
                reset()
            }
            return snapshot(currentHold = if (isUltimateActive) 1f else 0f)
        }

        // Nếu chuỗi đang dở dang quá lâu không hoàn tất thì tự đặt lại từ bước 1
        if (completedCount > 0 && timestampMs - lastStepCompletedMs > sequenceTimeoutMs) {
            reset()
        }

        val currentStep = steps[completedCount]
        val matchesTarget = hasHand && (
            detectedGesture == currentStep.requiredGesture ||
                (currentStep.fallbackGesture != null && detectedGesture == currentStep.fallbackGesture)
            )

        if (matchesTarget) {
            if (holdStartMs == null) {
                holdStartMs = timestampMs
            }
            lastMatchTimeMs = timestampMs
            val heldMs = (timestampMs - (holdStartMs ?: timestampMs)).coerceAtLeast(0L)
            val progress = (heldMs.toFloat() / holdDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)

            if (heldMs >= holdDurationMs) {
                // Hoàn thành bước hiện tại!
                lastCompletedLabel = currentStep.label
                completedCount += 1
                lastStepCompletedMs = timestampMs
                holdStartMs = null
                if (completedCount >= steps.size) {
                    isUltimateActive = true
                }
                return snapshot(currentHold = if (isUltimateActive) 1f else 0f)
            }
            return snapshot(currentHold = progress)
        }

        // Cho phép nhiễu/mất nhận diện thoáng qua (< handLostGraceMs) mà không mất tiến trình giữ
        val start = holdStartMs
        if (start != null && timestampMs - lastMatchTimeMs <= handLostGraceMs) {
            val progress = ((lastMatchTimeMs - start).coerceAtLeast(0L).toFloat() / holdDurationMs).coerceIn(0f, 1f)
            return snapshot(currentHold = progress)
        }

        holdStartMs = null
        return snapshot(currentHold = 0f)
    }

    /** Đặt lại toàn bộ tiến trình kết ấn về ban đầu. */
    fun reset() {
        completedCount = 0
        holdStartMs = null
        lastMatchTimeMs = 0L
        lastStepCompletedMs = 0L
        isUltimateActive = false
        lastCompletedLabel = null
    }

    private fun snapshot(currentHold: Float) = SequenceProgress(
        steps = steps,
        completedCount = completedCount,
        currentHoldProgress = currentHold,
        isUltimateActive = isUltimateActive,
        lastCompletedLabel = lastCompletedLabel,
    )

    companion object {
        const val DEFAULT_HOLD_MS = 350L
        const val DEFAULT_HAND_LOST_GRACE_MS = 250L
        const val DEFAULT_SEQUENCE_TIMEOUT_MS = 5_000L
        const val DEFAULT_ULTIMATE_DECAY_MS = 2_000L
    }
}
