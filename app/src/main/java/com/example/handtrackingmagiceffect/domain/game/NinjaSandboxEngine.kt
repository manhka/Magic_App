package com.example.handtrackingmagiceffect.domain.game

import com.example.handtrackingmagiceffect.domain.gesture.HandCoordinateMapper
import com.example.handtrackingmagiceffect.domain.gesture.HandGestureClassifier
import com.example.handtrackingmagiceffect.domain.gesture.HandLandmarkIndex
import com.example.handtrackingmagiceffect.domain.model.GestureType
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import com.example.handtrackingmagiceffect.engine.sprite.FighterAnimState
import kotlin.math.abs

/**
 * Phi tiêu Kunai đang bay trên màn hình AR (dùng chung cho Sandbox và Đấu Sĩ Ngón Tay).
 */
data class KunaiProjectile(
    val id: Int,
    val ownerPlayer: Int,
    val x: Float,
    val y: Float,
    val vx: Float,
    val facingRight: Boolean,
)

/**
 * Dòng chữ sát thương / trạng thái bay nổi lên trên màn hình khi trúng đòn (`-20!`, `ĐỠ -10`, `KO!`).
 */
data class FloatingCombatText(
    val id: Int,
    val text: String,
    val x: Float,
    val y: Float,
    val color: Int,
    val ageSeconds: Float,
    val lifetimeSeconds: Float = 0.85f,
)

/**
 * Trạng thái một nhân vật Ninja trong màn Test Chuyển Động.
 */
data class SandboxNinjaActor(
    val index: Int,
    val x: Float,
    val y: Float,
    val facingRight: Boolean,
    val animState: FighterAnimState,
    val animElapsedMs: Long,
    val detectedGesture: GestureType,
)

/**
 * Trạng thái toàn màn hình **Test Chuyển Động Ninja bằng Ngón Tay**.
 */
data class NinjaSandboxState(
    val actors: List<SandboxNinjaActor> = emptyList(),
    val kunais: List<KunaiProjectile> = emptyList(),
    val primaryAnimState: FighterAnimState = FighterAnimState.IDLE,
    val primaryGesture: GestureType = GestureType.NONE,
    val primaryFacingRight: Boolean = true,
    val events: List<GameSoundEvent> = emptyList(),
) {
    fun toHud(): MiniGameHudSummary = MiniGameHudSummary(
        leftLabel = "ĐỘNG TÁC",
        leftValue = "${primaryAnimState.name} (${if (primaryFacingRight) "→" else "←"})",
        rightLabel = "CỬ CHỈ",
        rightValue = primaryGesture.labelVi,
        centerBanner = "Di tay trái/phải=Chạy • Nắm=Chém • Trỏ=Kunai • Chữ V=Nhảy chém • Xòe yên=Lướt",
    )
}

/**
 * Engine cho màn **Test Chuyển Động Ninja bằng Ngón Tay (Finger Motion Sandbox)**:
 * - Bám mượt theo bàn tay/ngón tay (dùng khớp gốc ngón giữa `MIDDLE_MCP` để vừa nhạy khi vẩy ngón vừa không giật khi co nắm tay).
 * - Tính vận tốc ngang đã lọc mượt ([smoothVx]) nên Ninja xoay mặt Trái/Phải và chạy (`RUN`) cực nhạy theo đúng hướng tay di chuyển!
 * - Hỗ trợ 1 tay hoặc 2 tay cùng lúc + thanh nút bấm test thủ công.
 */
class NinjaSandboxEngine(
    private val classifier: HandGestureClassifier = HandGestureClassifier(),
) {
    private class ActorSlot(val index: Int, var x: Float, var y: Float) {
        var initialized = false
        var facingRight = index == 0
        var smoothVx = 0f
        var lastTargetX = x
        var state = FighterAnimState.IDLE
        var stateStartMs = 0L
        var lockedUntilMs = 0L
        var lastThrowMs = 0L
    }

    private val slots = listOf(ActorSlot(0, 0.50f, 0.60f), ActorSlot(1, 0.72f, 0.60f))
    private val kunais = mutableListOf<KunaiProjectile>()
    private var nextKunaiId = 1
    private var lastTimestampMs = 0L
    private var manualOverrideState: FighterAnimState? = null
    private var manualOverrideUntilMs: Long = 0L

    /** Cho phép người dùng bấm trực tiếp các nút trên HUD để xem thử ngay một hoạt ảnh cụ thể. */
    fun triggerManualAction(state: FighterAnimState, nowMs: Long) {
        manualOverrideState = state
        manualOverrideUntilMs = nowMs + 1_100L
        val slot = slots[0]
        slot.state = state
        slot.stateStartMs = nowMs
        if (state == FighterAnimState.THROW) {
            spawnKunai(slot)
        }
    }

    fun update(snapshot: TrackingSnapshot): NinjaSandboxState {
        val now = snapshot.timestampMs
        val dt = if (lastTimestampMs == 0L) 0.016f else ((now - lastTimestampMs) / 1000f).coerceIn(0.004f, 0.08f)
        lastTimestampMs = now
        val events = mutableListOf<GameSoundEvent>()

        // Chuyển tọa độ các bàn tay sang không gian người nhìn (lật gương X cho camera trước)
        val mappedHands = snapshot.hands.take(2).mapNotNull { hand ->
            if (hand.landmarks.size < 21) return@mapNotNull null
            // Neo vào khớp gốc ngón giữa (MIDDLE_MCP) để theo tay cực nhạy mà không bị nhảy khi co ngón
            val anchor = hand.landmarks[HandLandmarkIndex.MIDDLE_MCP]
            val sx = if (snapshot.isFrontCamera) 1f - anchor.x else anchor.x
            val gesture = classifier.classifySingleHand(hand.landmarks)
            Triple(sx, anchor.y, gesture)
        }.sortedBy { it.first }

        val activeActors = mutableListOf<SandboxNinjaActor>()

        if (mappedHands.isEmpty()) {
            val slot = slots[0]
            slot.initialized = false
            slot.smoothVx = 0f
            val targetState = if (manualOverrideState != null && now <= manualOverrideUntilMs) {
                manualOverrideState!!
            } else {
                manualOverrideState = null
                FighterAnimState.IDLE
            }
            if (slot.state != targetState) {
                slot.state = targetState
                slot.stateStartMs = now
            }
            activeActors += SandboxNinjaActor(
                index = 0,
                x = slot.x,
                y = slot.y,
                facingRight = slot.facingRight,
                animState = slot.state,
                animElapsedMs = (now - slot.stateStartMs).coerceAtLeast(0L),
                detectedGesture = GestureType.NONE,
            )
        } else {
            mappedHands.forEachIndexed { idx, (nx, ny, gesture) ->
                val slot = slots[idx]
                if (!slot.initialized) {
                    slot.x = nx
                    slot.y = ny
                    slot.lastTargetX = nx
                    slot.smoothVx = 0f
                    slot.initialized = true
                } else {
                    // Tính vận tốc ngang từ vị trí mục tiêu (không bị triệt tiêu ở tốc độ 60Hz khi MediaPipe 20Hz)
                    val targetDx = nx - slot.lastTargetX
                    if (abs(targetDx) > 0.002f) {
                        val instantVx = (targetDx / dt).coerceIn(-3f, 3f)
                        slot.smoothVx = slot.smoothVx * 0.45f + instantVx * 0.55f
                        slot.lastTargetX = nx
                    } else {
                        // Suy giảm mượt vận tốc khi tay dừng hẳn
                        slot.smoothVx *= (1f - dt * 6.5f).coerceIn(0f, 1f)
                    }

                    // Làm mượt vị trí bám theo tay
                    val followAlpha = (dt * 18f).coerceIn(0.25f, 0.72f)
                    slot.x += (nx - slot.x) * followAlpha
                    slot.y += (ny - slot.y) * followAlpha
                }

                // Tự động xoay mặt ngay lập tức theo chiều tay di chuyển trái/phải!
                if (abs(slot.smoothVx) > TURN_SPEED_THRESHOLD) {
                    slot.facingRight = slot.smoothVx > 0f
                }

                val isManual = idx == 0 && manualOverrideState != null && now <= manualOverrideUntilMs
                if (isManual) {
                    val override = manualOverrideState!!
                    if (slot.state != override) {
                        slot.state = override
                        slot.stateStartMs = now
                    }
                } else {
                    if (idx == 0) manualOverrideState = null
                    updateSlotStateFromGesture(slot, gesture, slot.smoothVx, now, events)
                }

                activeActors += SandboxNinjaActor(
                    index = idx,
                    x = slot.x,
                    y = slot.y,
                    facingRight = slot.facingRight,
                    animState = slot.state,
                    animElapsedMs = (now - slot.stateStartMs).coerceAtLeast(0L),
                    detectedGesture = gesture,
                )
            }
        }

        // Cập nhật tất cả phi tiêu Kunai đang bay
        val iter = kunais.listIterator()
        while (iter.hasNext()) {
            val k = iter.next()
            val moved = k.copy(x = k.x + k.vx * dt)
            if (moved.x < -0.1f || moved.x > 1.1f) {
                iter.remove()
            } else {
                iter.set(moved)
            }
        }

        val primary = activeActors.firstOrNull()
        return NinjaSandboxState(
            actors = activeActors,
            kunais = kunais.toList(),
            primaryAnimState = primary?.animState ?: FighterAnimState.IDLE,
            primaryGesture = primary?.detectedGesture ?: GestureType.NONE,
            primaryFacingRight = primary?.facingRight ?: true,
            events = events,
        )
    }

    private fun updateSlotStateFromGesture(
        slot: ActorSlot,
        gesture: GestureType,
        smoothVx: Float,
        now: Long,
        events: MutableList<GameSoundEvent>,
    ) {
        if (now < slot.lockedUntilMs) return

        val isMovingFast = abs(smoothVx) > RUN_SPEED_THRESHOLD

        // Ưu tiên hành động tấn công chủ động -> sau đó ưu tiên CHẠY khi đang di chuyển tay -> đứng yên mới Slide/Idle
        val desired = when {
            gesture == GestureType.CLOSED_FIST -> FighterAnimState.ATTACK
            gesture == GestureType.INDEX_POINT -> FighterAnimState.THROW
            gesture == GestureType.PEACE_VICTORY -> FighterAnimState.JUMP_ATTACK
            gesture == GestureType.ROCK_HORNS -> FighterAnimState.DEAD
            isMovingFast -> FighterAnimState.RUN
            gesture == GestureType.OPEN_PALM -> FighterAnimState.SLIDE
            else -> FighterAnimState.IDLE
        }

        val isOneShotAction = desired == FighterAnimState.ATTACK ||
            desired == FighterAnimState.THROW ||
            desired == FighterAnimState.JUMP_ATTACK

        if (desired == FighterAnimState.THROW && now - slot.lastThrowMs >= THROW_COOLDOWN_MS) {
            slot.state = FighterAnimState.THROW
            slot.stateStartMs = now
            slot.lockedUntilMs = now + ACTION_LOCK_MS
            slot.lastThrowMs = now
            spawnKunai(slot)
            events += GameSoundEvent.HIT
        } else if (isOneShotAction && (slot.state != desired || now >= slot.lockedUntilMs)) {
            slot.state = desired
            slot.stateStartMs = now
            slot.lockedUntilMs = now + ACTION_LOCK_MS
            events += GameSoundEvent.HIT
        } else if (slot.state != desired) {
            slot.state = desired
            slot.stateStartMs = now
        }
    }

    private fun spawnKunai(slot: ActorSlot) {
        val dir = if (slot.facingRight) 1f else -1f
        kunais += KunaiProjectile(
            id = nextKunaiId++,
            ownerPlayer = slot.index + 1,
            x = slot.x + dir * 0.05f,
            y = slot.y - 0.01f,
            vx = dir * KUNAI_SPEED,
            facingRight = slot.facingRight,
        )
    }

    fun reset() {
        kunais.clear()
        manualOverrideState = null
        manualOverrideUntilMs = 0L
        slots.forEach {
            it.initialized = false
            it.smoothVx = 0f
            it.state = FighterAnimState.IDLE
            it.stateStartMs = 0L
            it.lockedUntilMs = 0L
            it.lastThrowMs = 0L
        }
    }

    private companion object {
        const val TURN_SPEED_THRESHOLD = 0.06f
        const val RUN_SPEED_THRESHOLD = 0.14f
        const val ACTION_LOCK_MS = 460L
        const val THROW_COOLDOWN_MS = 520L
        const val KUNAI_SPEED = 1.35f
    }
}
