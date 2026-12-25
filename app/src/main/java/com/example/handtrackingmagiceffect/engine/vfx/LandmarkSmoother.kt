package com.example.handtrackingmagiceffect.engine.vfx

/**
 * Bộ lọc làm mượt tọa độ theo trung bình động hàm mũ (Exponential Moving Average).
 * Giúp nhân vật ngón tay và cầu năng lượng di chuyển êm ái, không bị rung giật bởi nhiễu camera.
 *
 * @property alpha Hệ số bám nhanh [0.1f..1f]: càng nhỏ càng mượt, càng lớn càng ít trễ.
 */
class LandmarkSmoother(
    private val alpha: Float = 0.48f,
) {
    private val previousByKey = HashMap<String, Pair<Float, Float>>()

    fun smooth(key: String, rawX: Float, rawY: Float): Pair<Float, Float> {
        val prev = previousByKey[key]
        val smoothed = if (prev == null) {
            Pair(rawX, rawY)
        } else {
            Pair(
                prev.first + (rawX - prev.first) * alpha,
                prev.second + (rawY - prev.second) * alpha,
            )
        }
        previousByKey[key] = smoothed
        return smoothed
    }

    fun reset() {
        previousByKey.clear()
    }
}
