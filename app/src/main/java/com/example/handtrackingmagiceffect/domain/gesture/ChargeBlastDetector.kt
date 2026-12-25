package com.example.handtrackingmagiceffect.domain.gesture

import com.example.handtrackingmagiceffect.domain.model.GestureType
import com.example.handtrackingmagiceffect.domain.model.NormalizedPoint
import com.example.handtrackingmagiceffect.domain.model.TrackedHand
import kotlin.math.abs

/**
 * Các giai đoạn của cơ chế "Vo tròn -> Xì chưởng" (Charge & Blast).
 */
enum class ChargeBlastPhase {
    IDLE,
    CHARGING,
    BLASTING,
}

/**
 * Trạng thái chi tiết của một người chơi khi thực hiện "Vo tròn tụ cầu -> Bung tay xì chưởng".
 *
 * @property phase Trạng thái hiện tại (Đứng chờ, Đang vo tròn tụ lực, Đang xì chưởng).
 * @property chargeLevel Mức năng lượng đã tụ [0f..1f].
 * @property blastPower Sức mạnh cú xì chưởng khi bung ra [0f..1f].
 * @property blastProgress Tiến trình kéo dài của luồng chưởng [0f..1f] (0 = vừa bắn, 1 = sắp tắt).
 * @property origin Tâm quả cầu / điểm phát chưởng trong tọa độ chuẩn hóa [0..1].
 */
data class ChargeBlastState(
    val phase: ChargeBlastPhase = ChargeBlastPhase.IDLE,
    val chargeLevel: Float = 0f,
    val blastPower: Float = 0f,
    val blastProgress: Float = 0f,
    val origin: NormalizedPoint = NormalizedPoint(0.5f, 0.55f),
)

/**
 * Bộ phát hiện động tác "Vo tròn tụ cầu năng lượng rồi bung tay xì chưởng".
 *
 * Hỗ trợ tự nhiên cả 2 cách chơi:
 * - **2 bàn tay (chuẩn nhất):** Đưa 2 lòng bàn tay lại gần và xoay/nhấp nhẹ ("vo tròn") ->
 *   năng lượng tăng nhanh (thưởng tốc độ khi có chuyển động vo tròn). Khi tách nhanh 2 tay hoặc
 *   xòe bung tay -> kích hoạt BLAST cực mạnh!
 * - **1 bàn tay (dự phòng khi cầm máy 1 tay):** Nắm đấm để tụ lực -> Xòe bung bàn tay để xì chưởng!
 */
class ChargeBlastDetector(
    private val classifier: HandGestureClassifier = HandGestureClassifier(),
) {
    private var chargeLevel: Float = 0f
    private var blastPower: Float = 0f
    private var blastStartMs: Long = -1L
    private var lastOrigin: NormalizedPoint = NormalizedPoint(0.5f, 0.55f)
    private var lastHandSeparation: Float = 0f
    private var lastTimestampMs: Long = 0L

    fun update(hands: List<TrackedHand>, timestampMs: Long): ChargeBlastState {
        val dt = if (lastTimestampMs == 0L) 0.016f else ((timestampMs - lastTimestampMs) / 1000f).coerceIn(0f, 0.1f)
        lastTimestampMs = timestampMs

        // Nếu đang trong pha bắn chưởng, tiếp tục phát luồng năng lượng trong 1.5 giây
        if (blastStartMs >= 0L) {
            val elapsed = timestampMs - blastStartMs
            if (elapsed < BLAST_DURATION_MS) {
                if (hands.isNotEmpty()) {
                    lastOrigin = computeHandsCenter(hands)
                }
                return ChargeBlastState(
                    phase = ChargeBlastPhase.BLASTING,
                    chargeLevel = 0f,
                    blastPower = blastPower,
                    blastProgress = (elapsed.toFloat() / BLAST_DURATION_MS).coerceIn(0f, 1f),
                    origin = lastOrigin,
                )
            } else {
                blastStartMs = -1L
                blastPower = 0f
            }
        }

        if (hands.isEmpty()) {
            chargeLevel = (chargeLevel - dt * 0.8f).coerceAtLeast(0f)
            return ChargeBlastState(
                phase = if (chargeLevel > 0.05f) ChargeBlastPhase.CHARGING else ChargeBlastPhase.IDLE,
                chargeLevel = chargeLevel,
                origin = lastOrigin,
            )
        }

        lastOrigin = computeHandsCenter(hands)

        // Trường hợp 1: Người chơi dùng 2 bàn tay để vo tròn tụ cầu rồi bung tay xì chưởng
        if (hands.size >= 2) {
            val c0 = HandCoordinateMapper.palmCenter(hands[0].landmarks)
            val c1 = HandCoordinateMapper.palmCenter(hands[1].landmarks)
            val avgScale = (HandCoordinateMapper.palmScale(hands[0].landmarks) +
                HandCoordinateMapper.palmScale(hands[1].landmarks)) * 0.5f
            val separation = HandCoordinateMapper.distance2D(c0, c1)
            val normalizedSep = separation / avgScale.coerceAtLeast(0.001f)
            val sepDelta = separation - lastHandSeparation
            lastHandSeparation = separation

            // Khi 2 tay ở gần nhau: đang "vo tròn" tụ lực; có dao động nhỏ càng tăng lực nhanh!
            if (normalizedSep <= CHARGE_SEPARATION_RATIO) {
                val rubBonus = (abs(sepDelta) * 8f).coerceIn(0f, 0.7f)
                chargeLevel = (chargeLevel + dt * (0.62f + rubBonus)).coerceIn(0f, 1f)
                return ChargeBlastState(
                    phase = ChargeBlastPhase.CHARGING,
                    chargeLevel = chargeLevel,
                    origin = lastOrigin,
                )
            }

            // Khi đã tụ đủ lực (>= 30%) và tách mạnh 2 tay ra -> XÌ CHƯỞNG!
            if (chargeLevel >= MIN_CHARGE_TO_BLAST && normalizedSep >= RELEASE_SEPARATION_RATIO) {
                return triggerBlast(timestampMs)
            }
        } else {
            // Trường hợp 2: Dự phòng 1 bàn tay (Nắm tay tụ lực -> Xòe bung bàn tay để xì chưởng)
            val gesture = classifier.classifySingleHand(hands[0].landmarks)
            if (gesture == GestureType.CLOSED_FIST || gesture == GestureType.PINCH) {
                chargeLevel = (chargeLevel + dt * 0.65f).coerceIn(0f, 1f)
                return ChargeBlastState(
                    phase = ChargeBlastPhase.CHARGING,
                    chargeLevel = chargeLevel,
                    origin = lastOrigin,
                )
            }
            if (chargeLevel >= MIN_CHARGE_TO_BLAST && gesture == GestureType.OPEN_PALM) {
                return triggerBlast(timestampMs)
            }
        }

        // Hạ lực từ từ nếu ngừng vo tròn
        chargeLevel = (chargeLevel - dt * 0.45f).coerceAtLeast(0f)
        return ChargeBlastState(
            phase = if (chargeLevel > 0.05f) ChargeBlastPhase.CHARGING else ChargeBlastPhase.IDLE,
            chargeLevel = chargeLevel,
            origin = lastOrigin,
        )
    }

    fun reset() {
        chargeLevel = 0f
        blastPower = 0f
        blastStartMs = -1L
        lastHandSeparation = 0f
        lastTimestampMs = 0L
    }

    private fun triggerBlast(timestampMs: Long): ChargeBlastState {
        blastPower = chargeLevel.coerceIn(MIN_CHARGE_TO_BLAST, 1f)
        chargeLevel = 0f
        blastStartMs = timestampMs
        return ChargeBlastState(
            phase = ChargeBlastPhase.BLASTING,
            chargeLevel = 0f,
            blastPower = blastPower,
            blastProgress = 0f,
            origin = lastOrigin,
        )
    }

    private fun computeHandsCenter(hands: List<TrackedHand>): NormalizedPoint {
        var sx = 0f
        var sy = 0f
        for (h in hands) {
            val c = HandCoordinateMapper.palmCenter(h.landmarks)
            sx += c.x
            sy += c.y
        }
        return NormalizedPoint(sx / hands.size, sy / hands.size)
    }

    companion object {
        const val CHARGE_SEPARATION_RATIO = 2.1f
        const val RELEASE_SEPARATION_RATIO = 2.7f
        const val MIN_CHARGE_TO_BLAST = 0.30f
        const val BLAST_DURATION_MS = 1_500L
    }
}
