package com.example.handtrackingmagiceffect.ui.settings

import androidx.lifecycle.ViewModel
import com.example.handtrackingmagiceffect.data.repository.SettingsRepository
import com.example.handtrackingmagiceffect.domain.model.AppSettings
import com.example.handtrackingmagiceffect.domain.model.VideoQuality
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel điều khiển màn hình **Cài đặt**.
 */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings

    fun setVideoQuality(quality: VideoQuality) = settingsRepository.setVideoQuality(quality)
    fun setDefaultFrontCamera(front: Boolean) = settingsRepository.setDefaultFrontCamera(front)
    fun setShowHandSkeleton(show: Boolean) = settingsRepository.setShowHandSkeleton(show)
    fun setSoundEnabled(enabled: Boolean) = settingsRepository.setSoundEnabled(enabled)
}
