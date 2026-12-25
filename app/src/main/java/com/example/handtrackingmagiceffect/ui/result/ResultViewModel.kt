package com.example.handtrackingmagiceffect.ui.result

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.handtrackingmagiceffect.data.repository.VideoRepository
import com.example.handtrackingmagiceffect.domain.catalog.ExperienceCatalog
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ResultOneShotEvent {
    data class ShowSnackbar(val message: String) : ResultOneShotEvent
    data class LaunchShareSheet(val uri: Uri) : ResultOneShotEvent
}

data class ResultUiState(
    val videoPath: String,
    val modeTitle: String,
    val isExporting: Boolean = false,
)

/**
 * ViewModel cho màn hình **Kết quả** sau khi quay: xuất video ra Thư viện (HD/Chuẩn) và Chia sẻ.
 */
class ResultViewModel(
    private val videoPath: String,
    modeId: String,
    private val videoRepository: VideoRepository,
) : ViewModel() {

    private val modeTitle = ExperienceCatalog.byId(modeId)?.title ?: "Hand Magic AR"

    private val _uiState = MutableStateFlow(ResultUiState(videoPath = videoPath, modeTitle = modeTitle))
    val uiState: StateFlow<ResultUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ResultOneShotEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<ResultOneShotEvent> = _events.asSharedFlow()

    fun exportToGallery(hdTag: Boolean) {
        if (_uiState.value.isExporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val result = videoRepository.exportToGallery(videoPath, hdTag)
            _uiState.update { it.copy(isExporting = false) }
            val msg = result.fold(
                onSuccess = {
                    if (hdTag) "Đã lưu video HD vào Thư viện (Movies/HandMagicAR)!"
                    else "Đã lưu video vào Thư viện!"
                },
                onFailure = { "Lỗi xuất video: ${it.message}" },
            )
            _events.emit(ResultOneShotEvent.ShowSnackbar(msg))
        }
    }

    fun shareVideo() {
        val uri = videoRepository.getShareUri(videoPath)
        if (uri != null) {
            _events.tryEmit(ResultOneShotEvent.LaunchShareSheet(uri))
        } else {
            _events.tryEmit(ResultOneShotEvent.ShowSnackbar("Không tìm thấy tệp video để chia sẻ."))
        }
    }
}
