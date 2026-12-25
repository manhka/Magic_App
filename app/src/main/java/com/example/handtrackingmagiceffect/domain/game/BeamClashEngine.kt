package com.example.handtrackingmagiceffect.domain.game

import com.example.handtrackingmagiceffect.domain.gesture.ChargeBlastDetector
import com.example.handtrackingmagiceffect.domain.gesture.ChargeBlastPhase
import com.example.handtrackingmagiceffect.domain.gesture.ChargeBlastState
import com.example.handtrackingmagiceffect.domain.gesture.HandCoordinateMapper
import com.example.handtrackingmagiceffect.domain.model.NormalizedPoint
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import kotlin.math.roundToInt

/**
 * Trạng thái chế độ **Vo Tròn Xì Chưởng (1P)** & **Đọ Chưởng (2P)**.
 */
data class BeamClashState(
    val isTwoPlayerClash: Boolean = false,
    val soloState: ChargeBlastState = ChargeBlastState(),
    val bestBlastPercent: Int = 0,
    val blastCount: Int = 0,
    // Dữ liệu cho chế độ Đọ Chưởng 2P (khi có >= 3 bàn tay hoặc 2 người chơi đối đầu)
    val p1Origin: NormalizedPoint = NormalizedPoint(0.2f, 0.55f),
    val p2Origin: NormalizedPoint = NormalizedPoint(0.8f, 0.55f),
    val clashPointX: Float = 0.5f,
    val p1Power: Float = 0.5f,
    val p2Power: Float = 0.5f,
    val winnerText: String? = null,
    val events: List<GameSoundEvent> = emptyList(),
) {
    fun toHud(): MiniGameHudSummary = if (isTwoPlayerClash) {
        MiniGameHudSummary(
            leftLabel = "P1 LỰC",
            leftValue = "${(clashPointX * 100).roundToInt()}%",
            rightLabel = "P2 LỰC",
            rightValue = "${((1f - clashPointX) * 100).roundToInt()}%",
            centerBanner = winnerText ?: "ĐỌ CHƯỞNG 2P! Đẩy mạnh tay về phía đối thủ!",
            isGameOver = winnerText != null,
            winnerBanner = winnerText,
        )
    } else {
        val banner = when (soloState.phase) {
            ChargeBlastPhase.IDLE -> "Chụm 2 tay vo tròn tụ cầu → Bung tay xì chưởng!"
            ChargeBlastPhase.CHARGING -> "Đang tụ lực ${(soloState.chargeLevel * 100).roundToInt()}%... Bung tay để bắn!"
            ChargeBlastPhase.BLASTING -> "XÌ CHƯỞNG ${(soloState.blastPower * 100).roundToInt()}%!!"
        }
        MiniGameHudSummary(
            leftLabel = "NĂNG LƯỢNG",
            leftValue = "${(soloState.chargeLevel * 100).roundToInt()}%",
            rightLabel = "KỶ LỤC",
            rightValue = "$bestBlastPercent%",
            centerBanner = banner,
        )
    }
}

/**
 * Engine hỗ trợ liền mạch cả 2 trải nghiệm:
 * 1. **1P Vo tròn → Xì chưởng:** Dùng [ChargeBlastDetector] đo lực tụ cầu và độ bùng nổ khi bung tay.
 * 2. **2P Đọ Chưởng (Beam Clash):** Khi phát hiện >= 3 bàn tay (2 người cùng đưa 2 tay vào khung hình),
 *    tự động kích hoạt cuộc đọ chưởng kiểu Dragon Ball — đẩy tâm va chạm năng lượng sang sân đối phương!
 */
class BeamClashEngine(
    private val soloDetector: ChargeBlastDetector = ChargeBlastDetector(),
) {
    private var bestBlastPercent = 0
    private var blastCount = 0
    private var wasBlasting = false
    private var clashPointX = 0.5f
    private var winnerText: String? = null
    private var lastTimestampMs = 0L

    fun update(snapshot: TrackingSnapshot): BeamClashState {
        val now = snapshot.timestampMs
        val dt = if (lastTimestampMs == 0L) 0.016f else ((now - lastTimestampMs) / 1000f).coerceIn(0f, 0.08f)
        lastTimestampMs = now
        val events = mutableListOf<GameSoundEvent>()

        // Chế độ Đọ Chưởng 2P tự bật khi có 3–4 bàn tay (2 người chơi ngồi 2 bên khung hình)
        if (snapshot.hands.size >= 3) {
            val leftHands = snapshot.hands.filter {
                val sx = if (snapshot.isFrontCamera) 1f - HandCoordinateMapper.palmCenter(it.landmarks).x else HandCoordinateMapper.palmCenter(it.landmarks).x
                sx < 0.5f
            }
            val rightHands = snapshot.hands.filter {
                val sx = if (snapshot.isFrontCamera) 1f - HandCoordinateMapper.palmCenter(it.landmarks).x else HandCoordinateMapper.palmCenter(it.landmarks).x
                sx >= 0.5f
            }

            if (leftHands.isNotEmpty() && rightHands.isNotEmpty()) {
                val p1Origin = avgScreenOrigin(leftHands.map { HandCoordinateMapper.palmCenter(it.landmarks) }, snapshot.isFrontCamera)
                val p2Origin = avgScreenOrigin(rightHands.map { HandCoordinateMapper.palmCenter(it.landmarks) }, snapshot.isFrontCamera)

                // Lực đẩy tỷ lệ thuận với độ lớn bàn tay (đưa tay tiến gần camera = đẩy chưởng mạnh hơn!)
                val p1Push = leftHands.map { HandCoordinateMapper.palmScale(it.landmarks) }.average().toFloat()
                val p2Push = rightHands.map { HandCoordinateMapper.palmScale(it.landmarks) }.average().toFloat()

                if (winnerText == null) {
                    val delta = (p1Push - p2Push) * 2.2f * dt
                    clashPointX = (clashPointX + delta).coerceIn(0.12f, 0.88f)
                    if (clashPointX >= 0.85f) {
                        winnerText = "P1 THẮNG ĐỌ CHƯỞNG!"
                        events += GameSoundEvent.KO
                    } else if (clashPointX <= 0.15f) {
                        winnerText = "P2 THẮNG ĐỌ CHƯỞNG!"
                        events += GameSoundEvent.KO
                    }
                }

                return BeamClashState(
                    isTwoPlayerClash = true,
                    bestBlastPercent = bestBlastPercent,
                    blastCount = blastCount,
                    p1Origin = p1Origin,
                    p2Origin = p2Origin,
                    clashPointX = clashPointX,
                    p1Power = p1Push.coerceIn(0.2f, 1f),
                    p2Power = p2Push.coerceIn(0.2f, 1f),
                    winnerText = winnerText,
                    events = events,
                )
            }
        }

        // Chế độ 1P Vo tròn → Xì chưởng
        val solo = soloDetector.update(snapshot.hands, now)
        val isNowBlasting = solo.phase == ChargeBlastPhase.BLASTING
        if (isNowBlasting && !wasBlasting) {
            val pct = (solo.blastPower * 100).roundToInt()
            if (pct > bestBlastPercent) bestBlastPercent = pct
            blastCount += 1
            events += GameSoundEvent.BLAST
        }
        wasBlasting = isNowBlasting

        return BeamClashState(
            isTwoPlayerClash = false,
            soloState = solo,
            bestBlastPercent = bestBlastPercent,
            blastCount = blastCount,
            events = events,
        )
    }

    fun reset() {
        soloDetector.reset()
        wasBlasting = false
        clashPointX = 0.5f
        winnerText = null
    }

    private fun avgScreenOrigin(points: List<NormalizedPoint>, mirrorX: Boolean): NormalizedPoint {
        var sx = 0f
        var sy = 0f
        for (p in points) {
            sx += if (mirrorX) 1f - p.x else p.x
            sy += p.y
        }
        return NormalizedPoint(sx / points.size, sy / points.size)
    }
}
