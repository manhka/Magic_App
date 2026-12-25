package com.example.handtrackingmagiceffect.domain.game

import com.example.handtrackingmagiceffect.domain.gesture.HandCoordinateMapper
import com.example.handtrackingmagiceffect.domain.gesture.HandGestureClassifier
import com.example.handtrackingmagiceffect.domain.model.GestureType
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import com.example.handtrackingmagiceffect.engine.sprite.FighterAnimState
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Trạng thái một đấu sĩ Ninja trong sàn đấu AR (có đủ hoạt ảnh Sprite Sheet, hướng nhìn, HP, đỡ đòn).
 */
data class FighterEntity(
    val playerIndex: Int,
    val x: Float,
    val y: Float,
    val hp: Int,
    val maxHp: Int = 100,
    val facingRight: Boolean,
    val animState: FighterAnimState,
    val animElapsedMs: Long,
    val isAttacking: Boolean,
    val isGuarding: Boolean,
    val hitFlash: Float,
    val isAiControlled: Boolean,
)

/**
 * Toàn bộ trạng thái sàn đấu **Đấu Sĩ Ngón Tay** (nâng cấp hoàn chỉnh với hoạt ảnh Ninja,
 * phi tiêu Kunai tầm xa, số sát thương nổi và rung màn hình khi trúng đòn!).
 */
data class FingerFighterState(
    val p1: FighterEntity,
    val p2: FighterEntity,
    val kunais: List<KunaiProjectile> = emptyList(),
    val floatingTexts: List<FloatingCombatText> = emptyList(),
    val lastImpactX: Float = 0.5f,
    val lastImpactY: Float = 0.5f,
    val impactFlash: Float = 0f,
    val screenShake: Float = 0f,
    val winnerText: String? = null,
    val events: List<GameSoundEvent> = emptyList(),
) {
    fun toHud(): MiniGameHudSummary = MiniGameHudSummary(
        leftLabel = "P1 HP",
        leftValue = "${p1.hp}",
        rightLabel = if (p2.isAiControlled) "BOT HP" else "P2 HP",
        rightValue = "${p2.hp}",
        centerBanner = when {
            winnerText != null -> winnerText
            p2.isAiControlled -> "Nắm=Chém • Trỏ=Ném Kunai • Xòe=Đỡ (Đưa 2 tay để đấu 1v1!)"
            else -> "1v1! Nắm=Chém kiếm • Trỏ=Ném Kunai • Xòe=Khiên đỡ"
        },
        isGameOver = winnerText != null,
        winnerBanner = winnerText,
    )
}

/**
 * Engine game **Đấu Sĩ Ngón Tay (Finger Fighter 1P / 2P)** tích hợp hoạt ảnh Ninja 8 trạng thái:
 * - Di chuyển tay → **RUN**; đứng yên → **IDLE**.
 * - **Nắm đấm (`CLOSED_FIST`)** hoặc lao nhanh áp sát → **ATTACK** chém kiếm cận chiến (20 HP).
 * - **Chỉ ngón trỏ (`INDEX_POINT`)** / **Chữ V** → **THROW** phóng phi tiêu **Kunai** tầm xa (14 HP).
 * - **Xòe bàn tay (`OPEN_PALM`)** → **SLIDE** + Khiên năng lượng giảm 50% sát thương.
 * - Hết máu → **DEAD** gục ngã KO!
 */
class FingerFighterEngine(
    private val classifier: HandGestureClassifier = HandGestureClassifier(),
) {
    private var p1X = 0.28f
    private var p1Y = 0.58f
    private var p2X = 0.72f
    private var p2Y = 0.58f
    private var p1Initialized = false
    private var p2Initialized = false
    private var p1Hp = MAX_HP
    private var p2Hp = MAX_HP
    private var p1HitFlash = 0f
    private var p2HitFlash = 0f
    private var p1CooldownMs = 0L
    private var p2CooldownMs = 0L
    private var p1ThrowCooldownMs = 0L
    private var p2ThrowCooldownMs = 0L
    private var p1Anim = FighterAnimState.IDLE
    private var p2Anim = FighterAnimState.IDLE
    private var p1AnimStartMs = 0L
    private var p2AnimStartMs = 0L
    private var p1AnimLockUntilMs = 0L
    private var p2AnimLockUntilMs = 0L

    private val kunais = mutableListOf<KunaiProjectile>()
    private val floatingTexts = mutableListOf<FloatingCombatText>()
    private var nextId = 1

    private var lastTimestampMs = 0L
    private var impactFlash = 0f
    private var screenShake = 0f
    private var lastImpactX = 0.5f
    private var lastImpactY = 0.5f
    private var winnerText: String? = null

    fun update(snapshot: TrackingSnapshot): FingerFighterState {
        val now = snapshot.timestampMs
        val dt = if (lastTimestampMs == 0L) 0.016f else ((now - lastTimestampMs) / 1000f).coerceIn(0f, 0.08f)
        lastTimestampMs = now

        p1HitFlash = (p1HitFlash - dt * 3.5f).coerceAtLeast(0f)
        p2HitFlash = (p2HitFlash - dt * 3.5f).coerceAtLeast(0f)
        impactFlash = (impactFlash - dt * 3.0f).coerceAtLeast(0f)
        screenShake = (screenShake - dt * 4.5f).coerceAtLeast(0f)

        val mappedHands = snapshot.hands.mapNotNull { hand ->
            if (hand.landmarks.size < 21) return@mapNotNull null
            val palm = HandCoordinateMapper.palmCenter(hand.landmarks)
            val screenX = if (snapshot.isFrontCamera) 1f - palm.x else palm.x
            val gesture = classifier.classifySingleHand(hand.landmarks)
            Triple(screenX, palm.y, gesture)
        }.sortedBy { it.first }

        var p1Speed = 0f
        var p2Speed = 0f
        var p1Gesture = GestureType.NONE
        var p2Gesture = GestureType.NONE
        var p2IsAi = true

        if (mappedHands.isNotEmpty()) {
            val (nx, ny, g) = mappedHands.first()
            p1Speed = if (p1Initialized) hypot(nx - p1X, ny - p1Y) / dt.coerceAtLeast(0.01f) else 0f
            p1X = nx
            p1Y = ny
            p1Initialized = true
            p1Gesture = g
        } else {
            p1Initialized = false
        }

        if (mappedHands.size >= 2) {
            p2IsAi = false
            val (nx, ny, g) = mappedHands.last()
            p2Speed = if (p2Initialized) hypot(nx - p2X, ny - p2Y) / dt.coerceAtLeast(0.01f) else 0f
            p2X = nx
            p2Y = ny
            p2Initialized = true
            p2Gesture = g
        } else {
            p2Initialized = false
            if (p2Hp > 0) {
                val targetX = (0.70f + sin(now / 700.0).toFloat() * 0.14f).coerceIn(0.42f, 0.85f)
                val targetY = (0.56f + sin(now / 950.0).toFloat() * 0.10f).coerceIn(0.35f, 0.75f)
                p2Speed = hypot(targetX - p2X, targetY - p2Y) / dt.coerceAtLeast(0.01f)
                p2X += (targetX - p2X) * (dt * 4f).coerceAtMost(1f)
                p2Y += (targetY - p2Y) * (dt * 4f).coerceAtMost(1f)
                p2Gesture = when {
                    abs(p2X - p1X) < HIT_DISTANCE && (now / 1200L) % 3L == 0L -> GestureType.CLOSED_FIST
                    abs(p2X - p1X) > 0.32f && (now / 1800L) % 2L == 1L -> GestureType.INDEX_POINT
                    else -> GestureType.NONE
                }
            }
        }

        val p1FacingRight = p1X <= p2X
        val p2FacingRight = p2X < p1X

        val p1Guarding = p1Gesture == GestureType.OPEN_PALM && p1Speed < ATTACK_SPEED_THRESHOLD
        val p2Guarding = p2Gesture == GestureType.OPEN_PALM && p2Speed < ATTACK_SPEED_THRESHOLD
        val p1Attacking = p1Gesture == GestureType.CLOSED_FIST || p1Speed >= ATTACK_SPEED_THRESHOLD
        val p2Attacking = p2Gesture == GestureType.CLOSED_FIST || p2Speed >= ATTACK_SPEED_THRESHOLD
        val p1Throwing = p1Gesture == GestureType.INDEX_POINT || p1Gesture == GestureType.PEACE_VICTORY
        val p2Throwing = p2Gesture == GestureType.INDEX_POINT || p2Gesture == GestureType.PEACE_VICTORY

        val events = mutableListOf<GameSoundEvent>()

        if (winnerText == null) {
            // 1. Ném phi tiêu Kunai tầm xa
            if (p1Throwing && now - p1ThrowCooldownMs >= THROW_COOLDOWN_MS) {
                p1ThrowCooldownMs = now
                spawnKunai(1, p1X, p1Y, p1FacingRight)
                setP1Anim(FighterAnimState.THROW, now, lockMs = 450L)
                events += GameSoundEvent.HIT
            }
            if (p2Throwing && now - p2ThrowCooldownMs >= THROW_COOLDOWN_MS) {
                p2ThrowCooldownMs = now
                spawnKunai(2, p2X, p2Y, p2FacingRight)
                setP2Anim(FighterAnimState.THROW, now, lockMs = 450L)
                events += GameSoundEvent.HIT
            }

            // 2. Chém kiếm cận chiến khi áp sát
            val dist = hypot(p1X - p2X, p1Y - p2Y)
            if (dist <= HIT_DISTANCE) {
                if (p1Attacking && now - p1CooldownMs >= ATTACK_COOLDOWN_MS) {
                    val baseDmg = if (p1Gesture == GestureType.CLOSED_FIST) HEAVY_DAMAGE else LIGHT_DAMAGE
                    val finalDmg = if (p2Guarding) baseDmg / 2 else baseDmg
                    p2Hp = (p2Hp - finalDmg).coerceAtLeast(0)
                    p2HitFlash = 1f
                    p1CooldownMs = now
                    setP1Anim(FighterAnimState.ATTACK, now, lockMs = 420L)
                    recordImpact((p1X + p2X) * 0.5f, (p1Y + p2Y) * 0.5f, finalDmg, p2Guarding, events)
                }
                if (p2Attacking && now - p2CooldownMs >= ATTACK_COOLDOWN_MS && p2Hp > 0) {
                    val baseDmg = if (p2Gesture == GestureType.CLOSED_FIST) HEAVY_DAMAGE else LIGHT_DAMAGE
                    val finalDmg = if (p1Guarding) baseDmg / 2 else baseDmg
                    p1Hp = (p1Hp - finalDmg).coerceAtLeast(0)
                    p1HitFlash = 1f
                    p2CooldownMs = now
                    setP2Anim(FighterAnimState.ATTACK, now, lockMs = 420L)
                    recordImpact((p1X + p2X) * 0.5f, (p1Y + p2Y) * 0.5f, finalDmg, p1Guarding, events)
                }
            }

            // 3. Cập nhật phi tiêu Kunai đang bay & kiểm tra trúng đối thủ
            val kIter = kunais.listIterator()
            while (kIter.hasNext()) {
                val k = kIter.next()
                val moved = k.copy(x = k.x + k.vx * dt)
                if (moved.x < -0.1f || moved.x > 1.1f) {
                    kIter.remove()
                    continue
                }
                if (moved.ownerPlayer == 1 && hypot(moved.x - p2X, moved.y - p2Y) <= KUNAI_HIT_RADIUS) {
                    val dmg = if (p2Guarding) KUNAI_DAMAGE / 2 else KUNAI_DAMAGE
                    p2Hp = (p2Hp - dmg).coerceAtLeast(0)
                    p2HitFlash = 1f
                    recordImpact(p2X, p2Y, dmg, p2Guarding, events)
                    kIter.remove()
                } else if (moved.ownerPlayer == 2 && hypot(moved.x - p1X, moved.y - p1Y) <= KUNAI_HIT_RADIUS) {
                    val dmg = if (p1Guarding) KUNAI_DAMAGE / 2 else KUNAI_DAMAGE
                    p1Hp = (p1Hp - dmg).coerceAtLeast(0)
                    p1HitFlash = 1f
                    recordImpact(p1X, p1Y, dmg, p1Guarding, events)
                    kIter.remove()
                } else {
                    kIter.set(moved)
                }
            }

            if (p1Hp <= 0 || p2Hp <= 0) {
                winnerText = when {
                    p2Hp <= 0 && p1Hp <= 0 -> "HÒA NHAU! (DOUBLE KO)"
                    p2Hp <= 0 -> "P1 CHIẾN THẮNG! (KO)"
                    else -> if (p2IsAi) "BOT CHIẾN THẮNG!" else "P2 CHIẾN THẮNG! (KO)"
                }
                if (p1Hp <= 0) setP1Anim(FighterAnimState.DEAD, now, lockMs = 60_000L)
                if (p2Hp <= 0) setP2Anim(FighterAnimState.DEAD, now, lockMs = 60_000L)
                events += GameSoundEvent.KO
            }
        }

        // Cập nhật trạng thái hoạt ảnh liên tục (Idle / Run / Slide / Attack / Dead)
        updateContinuousAnim(isP1 = true, hp = p1Hp, attacking = p1Attacking, guarding = p1Guarding, speed = p1Speed, now = now)
        updateContinuousAnim(isP1 = false, hp = p2Hp, attacking = p2Attacking, guarding = p2Guarding, speed = p2Speed, now = now)

        // Cập nhật chữ sát thương bay lên và mờ dần
        val tIter = floatingTexts.listIterator()
        while (tIter.hasNext()) {
            val ft = tIter.next()
            val next = ft.copy(y = ft.y - dt * 0.16f, ageSeconds = ft.ageSeconds + dt)
            if (next.ageSeconds >= next.lifetimeSeconds) tIter.remove() else tIter.set(next)
        }

        return FingerFighterState(
            p1 = FighterEntity(
                playerIndex = 1, x = p1X, y = p1Y, hp = p1Hp, maxHp = MAX_HP,
                facingRight = p1FacingRight, animState = p1Anim, animElapsedMs = (now - p1AnimStartMs).coerceAtLeast(0L),
                isAttacking = p1Attacking, isGuarding = p1Guarding, hitFlash = p1HitFlash, isAiControlled = false,
            ),
            p2 = FighterEntity(
                playerIndex = 2, x = p2X, y = p2Y, hp = p2Hp, maxHp = MAX_HP,
                facingRight = p2FacingRight, animState = p2Anim, animElapsedMs = (now - p2AnimStartMs).coerceAtLeast(0L),
                isAttacking = p2Attacking, isGuarding = p2Guarding, hitFlash = p2HitFlash, isAiControlled = p2IsAi,
            ),
            kunais = kunais.toList(),
            floatingTexts = floatingTexts.toList(),
            lastImpactX = lastImpactX,
            lastImpactY = lastImpactY,
            impactFlash = impactFlash,
            screenShake = screenShake,
            winnerText = winnerText,
            events = events,
        )
    }

    fun reset() {
        p1Hp = MAX_HP
        p2Hp = MAX_HP
        p1Initialized = false
        p2Initialized = false
        p1HitFlash = 0f
        p2HitFlash = 0f
        impactFlash = 0f
        screenShake = 0f
        p1CooldownMs = 0L
        p2CooldownMs = 0L
        p1ThrowCooldownMs = 0L
        p2ThrowCooldownMs = 0L
        p1Anim = FighterAnimState.IDLE
        p2Anim = FighterAnimState.IDLE
        p1AnimStartMs = 0L
        p2AnimStartMs = 0L
        p1AnimLockUntilMs = 0L
        p2AnimLockUntilMs = 0L
        kunais.clear()
        floatingTexts.clear()
        winnerText = null
    }

    private fun updateContinuousAnim(
        isP1: Boolean,
        hp: Int,
        attacking: Boolean,
        guarding: Boolean,
        speed: Float,
        now: Long,
    ) {
        if (hp <= 0) return
        val lockedUntil = if (isP1) p1AnimLockUntilMs else p2AnimLockUntilMs
        if (now < lockedUntil) return

        val desired = when {
            attacking -> FighterAnimState.ATTACK
            guarding -> FighterAnimState.SLIDE
            speed > 0.20f -> FighterAnimState.RUN
            else -> FighterAnimState.IDLE
        }
        val current = if (isP1) p1Anim else p2Anim
        if (current != desired) {
            if (isP1) setP1Anim(desired, now, lockMs = if (desired == FighterAnimState.ATTACK) 380L else 0L)
            else setP2Anim(desired, now, lockMs = if (desired == FighterAnimState.ATTACK) 380L else 0L)
        }
    }

    private fun setP1Anim(state: FighterAnimState, now: Long, lockMs: Long) {
        p1Anim = state
        p1AnimStartMs = now
        p1AnimLockUntilMs = now + lockMs
    }

    private fun setP2Anim(state: FighterAnimState, now: Long, lockMs: Long) {
        p2Anim = state
        p2AnimStartMs = now
        p2AnimLockUntilMs = now + lockMs
    }

    private fun spawnKunai(owner: Int, x: Float, y: Float, facingRight: Boolean) {
        val dir = if (facingRight) 1f else -1f
        kunais += KunaiProjectile(
            id = nextId++,
            ownerPlayer = owner,
            x = x + dir * 0.06f,
            y = y - 0.01f,
            vx = dir * KUNAI_SPEED,
            facingRight = facingRight,
        )
    }

    private fun recordImpact(
        x: Float,
        y: Float,
        damage: Int,
        wasGuarded: Boolean,
        events: MutableList<GameSoundEvent>,
    ) {
        lastImpactX = x
        lastImpactY = y
        impactFlash = 1f
        screenShake = if (wasGuarded) 0.45f else 1.0f
        floatingTexts += FloatingCombatText(
            id = nextId++,
            text = if (wasGuarded) "ĐỠ -$damage" else "-$damage!",
            x = x,
            y = y - 0.08f,
            color = if (wasGuarded) 0xFF00E5FF.toInt() else 0xFFFFEA00.toInt(),
            ageSeconds = 0f,
        )
        events += GameSoundEvent.HIT
    }

    private companion object {
        const val MAX_HP = 100
        const val HIT_DISTANCE = 0.24f
        const val KUNAI_HIT_RADIUS = 0.11f
        const val ATTACK_SPEED_THRESHOLD = 0.65f
        const val LIGHT_DAMAGE = 12
        const val HEAVY_DAMAGE = 20
        const val KUNAI_DAMAGE = 14
        const val ATTACK_COOLDOWN_MS = 450L
        const val THROW_COOLDOWN_MS = 650L
        const val KUNAI_SPEED = 1.25f
    }
}
