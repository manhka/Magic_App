package com.example.handtrackingmagiceffect.di

import android.content.Context
import com.example.handtrackingmagiceffect.data.audio.SoundFeedbackPlayer
import com.example.handtrackingmagiceffect.data.repository.LocalVideoRepository
import com.example.handtrackingmagiceffect.data.repository.SettingsRepository
import com.example.handtrackingmagiceffect.data.repository.SharedPrefsSettingsRepository
import com.example.handtrackingmagiceffect.data.repository.VideoRepository

/**
 * Bộ chứa Dependency Injection gọn nhẹ cấp ứng dụng (Application-scoped).
 * Giúp mọi màn hình chia sẻ chung một nguồn dữ liệu duy nhất mà không cần cấu hình phức tạp.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val videoRepository: VideoRepository = LocalVideoRepository.createAndroid(appContext)
    val settingsRepository: SettingsRepository = SharedPrefsSettingsRepository.create(appContext)
    val soundFeedbackPlayer: SoundFeedbackPlayer = SoundFeedbackPlayer()
}
