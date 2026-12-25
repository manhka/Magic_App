package com.example.handtrackingmagiceffect.engine.vfx

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import com.example.handtrackingmagiceffect.domain.game.BeamClashEngine
import com.example.handtrackingmagiceffect.domain.game.CarnivalHudSnapshot
import com.example.handtrackingmagiceffect.domain.game.FingerFighterEngine
import com.example.handtrackingmagiceffect.domain.game.GameSoundEvent
import com.example.handtrackingmagiceffect.domain.game.GoalkeeperGameEngine
import com.example.handtrackingmagiceffect.domain.game.MiniGameHudSummary
import com.example.handtrackingmagiceffect.domain.game.MouthCatchGameEngine
import com.example.handtrackingmagiceffect.domain.game.NinjaBalloonGameEngine
import com.example.handtrackingmagiceffect.domain.game.SoccerGameEngine
import com.example.handtrackingmagiceffect.domain.game.SportsHudSnapshot
import com.example.handtrackingmagiceffect.domain.gesture.GestureSequenceEngine
import com.example.handtrackingmagiceffect.domain.gesture.HandGestureClassifier
import com.example.handtrackingmagiceffect.domain.gesture.SequenceProgress
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.domain.model.GestureType
import com.example.handtrackingmagiceffect.domain.model.ModeBehavior
import com.example.handtrackingmagiceffect.domain.model.SelectedLoadout
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import com.example.handtrackingmagiceffect.engine.sprite.FighterAnimState
import com.example.handtrackingmagiceffect.engine.sprite.FighterSpritePack
import com.example.handtrackingmagiceffect.engine.sprite.SoccerSpritePack

/**
 * Kết quả tổng hợp sau mỗi khung hình vẽ để cập nhật lên giao diện Compose HUD và phát âm thanh.
 */
data class ArFrameUpdate(
    val detectedGesture: GestureType,
    val sequenceProgress: SequenceProgress,
    val miniGameHud: MiniGameHudSummary?,
    val carnivalHud: CarnivalHudSnapshot? = null,
    val sportsHud: SportsHudSnapshot? = null,
    val soundEvents: List<GameSoundEvent>,
    val handCount: Int,
    val faceCount: Int,
)

/**
 * Bộ điều phối trung tâm của toàn bộ cảnh AR (VFX + 5 Mini-Game + Chuỗi kết ấn + Khung xương Debug).
 * Được gọi trực tiếp trong CameraX `OverlayEffect` để hiệu ứng hiện lên cả Preview lẫn Video đang quay.
 */
class ArSceneRenderer {

    private val drawUtils = VfxDrawingUtils()
    private val particlePool = ParticlePool(ParticlePool.DEFAULT_CAPACITY)
    private val smoother = LandmarkSmoother()
    private val classifier = HandGestureClassifier()
    private val vfxRenderer = MagicAndAnimeVfxRenderer(drawUtils, particlePool, smoother, classifier)
    private val carnivalRenderer = CarnivalCanvasRenderer(drawUtils, particlePool)
    private val stadiumSportsRenderer = StadiumSportsRenderer(drawUtils, particlePool)
    private val miniGameRenderer = MiniGameCanvasRenderer(drawUtils, particlePool)
    private val skeletonRenderer = SkeletonDebugRenderer()

    // 6 Engine Mini-Game độc lập, được reset sạch mỗi khi đổi chế độ hoặc bấm Chơi lại
    private val ninjaBalloonEngine = NinjaBalloonGameEngine(classifier)
    private val fingerFighterEngine = FingerFighterEngine(classifier)
    private val beamClashEngine = BeamClashEngine()
    private val goalkeeperEngine = GoalkeeperGameEngine()
    private val soccerEngine = SoccerGameEngine()
    private val mouthCatchEngine = MouthCatchGameEngine()

    @Volatile
    private var ninjaSpritePack: FighterSpritePack? = null

    @Volatile
    private var soccerSpritePack: SoccerSpritePack? = null

    @Volatile
    private var useVirtualBackground: Boolean = true

    fun setNinjaSpritePack(pack: FighterSpritePack?) {
        ninjaSpritePack = pack
    }

    fun setSoccerSpritePack(pack: SoccerSpritePack?) {
        soccerSpritePack = pack
    }

    @Synchronized
    fun setDojoBackground(bitmap: Bitmap?) {
        carnivalRenderer.setDojoBackground(bitmap)
    }

    fun setUseVirtualBackground(enabled: Boolean) {
        useVirtualBackground = enabled
    }

    /** Chuyển sang màn tiếp theo (hỗ trợ Ninja Phi Bóng, Bắt Gôn và Đá Bóng). */
    @Synchronized
    fun advanceCarnivalStage() {
        particlePool.clear()
        when (activeMode?.behavior) {
            ModeBehavior.GAME_GOALKEEPER -> goalkeeperEngine.advanceToNextStage()
            ModeBehavior.GAME_SOCCER_KICK -> soccerEngine.advanceToNextStage()
            else -> ninjaBalloonEngine.advanceToNextStage()
        }
    }

    /** Thử lại màn hiện tại (hỗ trợ Ninja Phi Bóng, Bắt Gôn và Đá Bóng). */
    @Synchronized
    fun retryCarnivalStage() {
        particlePool.clear()
        when (activeMode?.behavior) {
            ModeBehavior.GAME_GOALKEEPER -> goalkeeperEngine.retryCurrentStage()
            ModeBehavior.GAME_SOCCER_KICK -> soccerEngine.retryCurrentStage()
            else -> ninjaBalloonEngine.retryCurrentStage()
        }
    }

    @Volatile
    private var activeMode: ExperienceMode? = null

    @Volatile
    private var activeLoadout: SelectedLoadout = SelectedLoadout("")

    @Volatile
    private var showSkeleton: Boolean = false

    private var sequenceEngine = GestureSequenceEngine(emptyList())
    private var lastFrameMs: Long = 0L

    /** Đổi chế độ AR đang chạy và đặt lại toàn bộ hạt/chuỗi kết ấn/mini-game. */
    @Synchronized
    fun configure(mode: ExperienceMode, loadout: SelectedLoadout, showSkeleton: Boolean, isTwoPlayer: Boolean = false) {
        val modeChanged = activeMode?.id != mode.id
        activeMode = mode
        activeLoadout = loadout
        this.showSkeleton = showSkeleton
        ninjaBalloonEngine.setTwoPlayerMode(isTwoPlayer)
        goalkeeperEngine.setTwoPlayerMode(isTwoPlayer)
        soccerEngine.setTwoPlayerMode(isTwoPlayer)

        if (modeChanged) {
            sequenceEngine = GestureSequenceEngine(mode.sequence)
            resetRuntimeState()
        }
    }

    @Synchronized
    fun updateLoadout(loadout: SelectedLoadout) {
        activeLoadout = loadout
    }

    @Synchronized
    fun setShowSkeleton(enabled: Boolean) {
        showSkeleton = enabled
    }

    /** Chơi lại ván mini-game hoặc đặt lại chuỗi kết ấn ngay lập tức. */
    @Synchronized
    fun resetRuntimeState() {
        particlePool.clear()
        smoother.reset()
        vfxRenderer.clearTrails()
        sequenceEngine.reset()
        ninjaBalloonEngine.reset()
        fingerFighterEngine.reset()
        beamClashEngine.reset()
        goalkeeperEngine.reset()
        soccerEngine.reset()
        mouthCatchEngine.reset()
    }

    /**
     * Cập nhật mô phỏng vật lý/hạt và vẽ toàn bộ cảnh AR lên [canvas] của CameraX OverlayEffect.
     */
    @Synchronized
    fun renderFrame(
        canvas: Canvas,
        width: Float,
        height: Float,
        snapshot: TrackingSnapshot,
        nowMs: Long,
    ): ArFrameUpdate {
        val dt = if (lastFrameMs == 0L) 0.016f else ((nowMs - lastFrameMs) / 1000f).coerceIn(0f, 0.05f)
        lastFrameMs = nowMs

        val mode = activeMode
        val detectedGesture = classifier.classifyFrame(snapshot)
        val seqProgress = sequenceEngine.update(detectedGesture, snapshot.hands.isNotEmpty(), nowMs)
        var hud: MiniGameHudSummary? = null
        var carnivalHud: CarnivalHudSnapshot? = null
        var sportsHud: SportsHudSnapshot? = null
        val soundEvents = mutableListOf<GameSoundEvent>()

        if (mode != null) {
            val snapshotWithTime = snapshot.copy(timestampMs = nowMs)
            when (mode.behavior) {
                ModeBehavior.GAME_NINJA_BALLOON -> {
                    val state = ninjaBalloonEngine.update(snapshotWithTime)
                    carnivalRenderer.render(
                        canvas = canvas,
                        width = width,
                        height = height,
                        mode = mode,
                        loadout = activeLoadout,
                        state = state,
                        snapshot = snapshotWithTime,
                        spritePack = ninjaSpritePack,
                        useVirtualBackground = useVirtualBackground,
                        nowMs = nowMs,
                    )
                    hud = state.toHud()
                    carnivalHud = state.hud
                    soundEvents += state.events
                }
                ModeBehavior.GAME_FINGER_FIGHTER -> {
                    val state = fingerFighterEngine.update(snapshotWithTime)
                    miniGameRenderer.renderFingerFighter(canvas, width, height, mode, activeLoadout, state, ninjaSpritePack)
                    hud = state.toHud()
                    soundEvents += state.events
                }
                ModeBehavior.GAME_CHARGE_BLAST -> {
                    val state = beamClashEngine.update(snapshotWithTime)
                    miniGameRenderer.renderBeamClash(canvas, width, height, mode, activeLoadout, state, snapshotWithTime, nowMs)
                    hud = state.toHud()
                    soundEvents += state.events
                }
                ModeBehavior.GAME_GOALKEEPER -> {
                    val state = goalkeeperEngine.update(snapshotWithTime)
                    stadiumSportsRenderer.renderGoalkeeper(
                        canvas = canvas,
                        width = width,
                        height = height,
                        mode = mode,
                        loadout = activeLoadout,
                        state = state,
                        snapshot = snapshotWithTime,
                        soccerSprites = soccerSpritePack,
                        useVirtualBackground = useVirtualBackground,
                        nowMs = nowMs,
                    )
                    hud = state.toHud()
                    sportsHud = state.hud
                    soundEvents += state.events
                }
                ModeBehavior.GAME_SOCCER_KICK -> {
                    val state = soccerEngine.update(snapshotWithTime)
                    stadiumSportsRenderer.renderSoccerKick(
                        canvas = canvas,
                        width = width,
                        height = height,
                        mode = mode,
                        loadout = activeLoadout,
                        state = state,
                        snapshot = snapshotWithTime,
                        soccerSprites = soccerSpritePack,
                        useVirtualBackground = useVirtualBackground,
                        nowMs = nowMs,
                    )
                    hud = state.toHud()
                    sportsHud = state.hud
                    soundEvents += state.events
                }
                ModeBehavior.GAME_MOUTH_CATCH -> {
                    val state = mouthCatchEngine.update(snapshotWithTime)
                    miniGameRenderer.renderMouthCatch(canvas, width, height, mode, activeLoadout, state, snapshotWithTime)
                    hud = state.toHud()
                    soundEvents += state.events
                }
                else -> {
                    vfxRenderer.render(canvas, width, height, mode, activeLoadout, snapshotWithTime, seqProgress, nowMs)
                }
            }
        }

        // Cập nhật & vẽ toàn bộ hạt phát sáng sau cùng để tạo độ sâu nổi bật
        particlePool.update(dt)
        drawUtils.drawParticles(canvas, particlePool)

        if (showSkeleton) {
            skeletonRenderer.draw(canvas, width, height, snapshot)
        }

        return ArFrameUpdate(
            detectedGesture = detectedGesture,
            sequenceProgress = seqProgress,
            miniGameHud = hud,
            carnivalHud = carnivalHud,
            sportsHud = sportsHud,
            soundEvents = soundEvents,
            handCount = snapshot.hands.size,
            faceCount = snapshot.faces.size,
        )
    }
}
