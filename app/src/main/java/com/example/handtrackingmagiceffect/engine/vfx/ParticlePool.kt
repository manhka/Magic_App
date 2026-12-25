package com.example.handtrackingmagiceffect.engine.vfx

/**
 * Một hạt hiệu ứng (lửa, tia điện, tàn lửa, ngôi sao, sóng năng lượng) được tái sử dụng
 * trong [ParticlePool] để tránh tạo rác bộ nhớ (zero-allocation) ở tốc độ 60 FPS.
 */
class Particle {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var gravityY: Float = 0f
    var size: Float = 8f
    var endSize: Float = 1f
    var age: Float = 0f
    var lifetime: Float = 0.6f
    var color: Int = 0xFFFFFFFF.toInt()

    /** Tiến trình sống của hạt từ 0f (mới sinh) đến 1f (sắp biến mất). */
    val normalizedAge: Float
        get() = if (lifetime <= 0f) 1f else (age / lifetime).coerceIn(0f, 1f)
}

/**
 * Hồ chứa hạt có dung lượng cố định (mặc định 600 hạt).
 * Đảm bảo bộ nhớ không bao giờ phình to khi người dùng quay video dài 60+ giây.
 */
class ParticlePool(
    val maxCapacity: Int = DEFAULT_CAPACITY,
) {
    private val pool = Array(maxCapacity) { Particle() }
    private var nextCursor = 0

    /** Đếm số hạt đang hoạt động (chủ yếu phục vụ kiểm thử và theo dõi hiệu năng). */
    val activeCount: Int
        get() = pool.count { it.active }

    /**
     * Phát ra một hạt mới bằng cách ghi đè lên ô trống (hoặc ô vòng tròn kế tiếp khi hồ đầy).
     */
    fun emit(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        size: Float,
        endSize: Float = 1f,
        lifetime: Float = 0.6f,
        color: Int,
        gravityY: Float = 0f,
    ) {
        if (!x.isFinite() || !y.isFinite()) return

        // Ưu tiên tìm ô trống trước; nếu đã đầy dung lượng thì tái sử dụng kiểu vòng tròn (ring buffer)
        var target: Particle? = null
        for (i in 0 until maxCapacity) {
            val idx = (nextCursor + i) % maxCapacity
            if (!pool[idx].active) {
                target = pool[idx]
                nextCursor = (idx + 1) % maxCapacity
                break
            }
        }
        val p = target ?: pool[nextCursor].also {
            nextCursor = (nextCursor + 1) % maxCapacity
        }

        p.active = true
        p.x = x
        p.y = y
        p.vx = vx
        p.vy = vy
        p.gravityY = gravityY
        p.size = size
        p.endSize = endSize
        p.age = 0f
        p.lifetime = lifetime.coerceAtLeast(0.05f)
        p.color = color
    }

    /**
     * Cập nhật vị trí, vận tốc và vòng đời tất cả hạt.
     * Kẹp [dtSeconds] trong khoảng [0f..0.05f] để không bị nổ tọa độ sau khi app tạm dừng (pause).
     */
    fun update(dtSeconds: Float) {
        val dt = if (dtSeconds.isFinite()) dtSeconds.coerceIn(0f, MAX_DT_SECONDS) else 0f
        if (dt <= 0f) return

        for (p in pool) {
            if (!p.active) continue
            p.age += dt
            if (p.age >= p.lifetime) {
                p.active = false
                continue
            }
            p.vy += p.gravityY * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
    }

    /** Duyệt qua tất cả hạt đang sống mà không tạo List tạm. */
    fun forEachActive(action: (Particle) -> Unit) {
        for (p in pool) {
            if (p.active) action(p)
        }
    }

    /** Xóa sạch toàn bộ hạt (gọi khi chuyển chế độ hiệu ứng). */
    fun clear() {
        for (p in pool) p.active = false
        nextCursor = 0
    }

    companion object {
        const val DEFAULT_CAPACITY = 600
        const val MAX_DT_SECONDS = 0.05f
    }
}
