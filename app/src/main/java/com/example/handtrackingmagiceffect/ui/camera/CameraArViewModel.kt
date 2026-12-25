package com.example.handtrackingmagiceffect.ui.camera

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.handtrackingmagiceffect.data.audio.SoundFeedbackPlayer
import com.example.handtrackingmagiceffect.data.repository.SettingsRepository
import com.example.handtrackingmagiceffect.data.repository.VideoRepository
import com.example.handtrackingmagiceffect.domain.catalog.ExperienceCatalog
import com.example.handtrackingmagiceffect.domain.game.CarnivalHudSnapshot
import com.example.handtrackingmagiceffect.domain.game.MiniGameHudSummary
import com.example.handtrackingmagiceffect.domain.game.SportsHudSnapshot
import com.example.handtrackingmagiceffect.domain.gesture.SequenceProgress
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.domain.model.GestureType
import com.example.handtrackingmagiceffect.domain.model.SelectedLoadout
import com.example.handtrackingmagiceffect.domain.model.VideoQuality
import com.example.handtrackingmagiceffect.engine.vfx.ArFrameUpdate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * Sự kiện một lần (one-shot) phát từ [CameraArViewModel] sang giao diện.
 */
sealed interface CameraArOneShotEvent {
    data class OpenResult(val videoPath: String, val modeId: String) : CameraArOneShotEvent
    data class ShowMessage(val text: String) : CameraArOneShotEvent
}

/**
 * Trạng thái hiển thị đầy đủ cho màn hình Camera AR (lúc chờ quay và lúc đang quay).
 */
data class CameraArUiState(
    val mode: ExperienceMode,
    val loadout: SelectedLoadout,
    val isTwoPlayer: Boolean,
    val useFrontCamera: Boolean,
    val showSkeleton: Boolean,
    val videoQuality: VideoQuality,
    val soundEnabled: Boolean,
    val isRecording: Boolean = false,
    val elapsedSeconds: Int = 0,
    val detectedGesture: GestureType = GestureType.NONE,
    val sequenceProgress: SequenceProgress = SequenceProgress(emptyList(), 0, 0f, false, null),
    val miniGameHud: MiniGameHudSummary? = null,
    val carnivalHud: CarnivalHudSnapshot? = null,
    val sportsHud: SportsHudSnapshot? = null,
    val handCount: Int = 0,
    val faceCount: Int = 0,
) {
    /** Đồng hồ định dạng MM:SS (ví dụ: 00:06) giống giao diện app mẫu. */
    val formattedTimer: String
        get() = String.format(Locale.US, "%02d:%02d", elapsedSeconds / 60, elapsedSeconds % 60)
}

/**
 * ViewModel quản lý vòng đời quay video, bộ đếm giờ, chuyển camera, chọn nhanh Nhân vật/Vật phẩm,
 * và phát âm thanh phản hồi khi hoàn thành bước kết ấn / sự kiện mini-game.
 */
class CameraArViewModel(
    modeId: String,
    initialLoadout: SelectedLoadout,
    isTwoPlayer: Boolean,
    private val videoRepository: VideoRepository,
    private val settingsRepository: SettingsRepository,
    private val soundPlayer: SoundFeedbackPlayer,
) : ViewModel() {

    private val mode: ExperienceMode = ExperienceCatalog.byId(modeId) ?: ExperienceCatalog.allModes.first()
    private val initialSettings = settingsRepository.settings.value

    private val _uiState = MutableStateFlow(
        CameraArUiState(
            mode = mode,
            loadout = initialLoadout,
            isTwoPlayer = isTwoPlayer,
            useFrontCamera = initialSettings.defaultFrontCamera,
            showSkeleton = initialSettings.showHandSkeleton,
            videoQuality = initialSettings.videoQuality,
            soundEnabled = initialSettings.soundEnabled,
            sequenceProgress = SequenceProgress(mode.sequence, 0, 0f, false, null),
        ),
    )
    val uiState: StateFlow<CameraArUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<CameraArOneShotEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<CameraArOneShotEvent> = _events.asSharedFlow()

    private var timerJob: Job? = null
    private var lastCompletedSteps = 0
    private var wasUltimateActive = false

    fun createOutputFile(): File = videoRepository.createRecordingFile(mode.id)

    fun toggleCameraLens() {
        if (_uiState.value.isRecording) return
        _uiState.update { it.copy(useFrontCamera = !it.useFrontCamera) }
    }

    fun toggleSkeleton() {
        val next = !_uiState.value.showSkeleton
        settingsRepository.setShowHandSkeleton(next)
        _uiState.update { it.copy(showSkeleton = next) }
    }

    fun selectPrimaryLoadout(optionId: String) {
        _uiState.update { it.copy(loadout = it.loadout.copy(primaryId = optionId)) }
    }

    fun selectSecondaryLoadout(optionId: String) {
        _uiState.update { it.copy(loadout = it.loadout.copy(secondaryId = optionId)) }
    }

    fun onRecordingStarted() {
        _uiState.update { it.copy(isRecording = true, elapsedSeconds = 0) }
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }

    fun onRecordingFinalized(outputFile: File, errorMessage: String?) {
        timerJob?.cancel()
        timerJob = null
        _uiState.update { it.copy(isRecording = false) }

        if (errorMessage != null || !outputFile.exists() || outputFile.length() <= 0L) {
            outputFile.delete()
            _events.tryEmit(CameraArOneShotEvent.ShowMessage(errorMessage ?: "Không thể lưu video."))
            return
        }

        viewModelScope.launch {
            videoRepository.refresh()
            _events.emit(CameraArOneShotEvent.OpenResult(outputFile.absolutePath, mode.id))
        }
    }

    fun onCameraError(message: String) {
        _events.tryEmit(CameraArOneShotEvent.ShowMessage(message))
    }

    /** Nhận dữ liệu cập nhật từ [ArSceneRenderer] mỗi khung hình và kích hoạt âm thanh khi có cột mốc mới. */
    fun onFrameUpdate(update: ArFrameUpdate) {
        val soundOn = _uiState.value.soundEnabled
        if (soundOn) {
            if (update.sequenceProgress.isUltimateActive && !wasUltimateActive && mode.sequence.isNotEmpty()) {
                soundPlayer.playUltimateActivated()
            } else if (update.sequenceProgress.completedCount > lastCompletedSteps) {
                soundPlayer.playStepCompleted()
            }
            for (event in update.soundEvents) {
                soundPlayer.playGameEvent(event)
            }
        }
        lastCompletedSteps = update.sequenceProgress.completedCount
        wasUltimateActive = update.sequenceProgress.isUltimateActive

        _uiState.update { state ->
            // Chỉ phát cập nhật UI khi HUD hoặc chuỗi kết ấn thực sự thay đổi (tránh recompose Compose 60 lần/giây!)
            if (state.sequenceProgress == update.sequenceProgress &&
                state.miniGameHud == update.miniGameHud &&
                state.carnivalHud == update.carnivalHud &&
                state.sportsHud == update.sportsHud
            ) {
                state
            } else {
                state.copy(
                    detectedGesture = update.detectedGesture,
                    sequenceProgress = update.sequenceProgress,
                    miniGameHud = update.miniGameHud,
                    carnivalHud = update.carnivalHud,
                    sportsHud = update.sportsHud,
                    handCount = update.handCount,
                    faceCount = update.faceCount,
                )
            }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}
