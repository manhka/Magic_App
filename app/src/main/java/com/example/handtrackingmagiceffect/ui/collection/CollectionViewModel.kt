package com.example.handtrackingmagiceffect.ui.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.handtrackingmagiceffect.data.repository.VideoRepository
import com.example.handtrackingmagiceffect.domain.model.RecordedVideo
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel cho tab **Bộ sưu tập** quản lý danh sách video đã quay cục bộ.
 */
class CollectionViewModel(
    private val videoRepository: VideoRepository,
) : ViewModel() {

    val videos: StateFlow<List<RecordedVideo>> = videoRepository.videos

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch { videoRepository.refresh() }
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch { videoRepository.deleteVideo(videoId) }
    }
}
