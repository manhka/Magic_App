package com.example.handtrackingmagiceffect.engine.vfx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Kiểm thử hồ hạt cố định bộ nhớ và bộ làm mượt tọa độ.
 */
class ParticlePoolAndSmootherTest {

    @Test
    fun particlePoolCapsActiveCountAndNeverProducesNaNOnExtremeDt() {
        val pool = ParticlePool(maxCapacity = 600)

        // Phát vượt quá dung lượng -> vẫn kẹp ở mức tối đa 600 hạt
        repeat(1_000) { idx ->
            pool.emit(
                x = idx.toFloat(),
                y = 100f,
                vx = 10f,
                vy = -20f,
                size = 8f,
                lifetime = 0.5f,
                color = 0xFF00E5FF.toInt(),
            )
        }
        assertEquals(600, pool.activeCount)

        // Kẹp dt=0, dt âm, và dt nhảy vọt 10 giây sau khi pause
        pool.update(0f)
        pool.update(-1f)
        pool.update(10f)
        pool.forEachActive { p ->
            assertTrue(p.x.isFinite())
            assertTrue(p.y.isFinite())
        }

        // Cập nhật đủ lâu để tất cả hạt hết vòng đời và được thu hồi
        repeat(15) { pool.update(0.05f) }
        assertEquals(0, pool.activeCount)
    }

    @Test
    fun landmarkSmootherInitializesImmediatelyAndSmoothsSubsequentSamples() {
        val smoother = LandmarkSmoother(alpha = 0.5f)
        val first = smoother.smooth("tip_8", 200f, 300f)
        assertEquals(200f, first.first, 0.01f)
        assertEquals(300f, first.second, 0.01f)

        val second = smoother.smooth("tip_8", 300f, 500f)
        assertEquals(250f, second.first, 0.01f)
        assertEquals(400f, second.second, 0.01f)
    }
}
