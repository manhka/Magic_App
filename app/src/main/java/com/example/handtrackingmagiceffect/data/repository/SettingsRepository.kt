package com.example.handtrackingmagiceffect.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.handtrackingmagiceffect.domain.model.AppSettings
import com.example.handtrackingmagiceffect.domain.model.VideoQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Kho lưu trữ cài đặt ứng dụng (chất lượng video, camera mặc định, khung xương debug, âm thanh).
 */
interface SettingsRepository {
    val settings: StateFlow<AppSettings>
    fun setVideoQuality(quality: VideoQuality)
    fun setDefaultFrontCamera(front: Boolean)
    fun setShowHandSkeleton(show: Boolean)
    fun setSoundEnabled(enabled: Boolean)
}

/**
 * Triển khai lưu cài đặt bằng [SharedPreferences] kèm luồng phản ứng [StateFlow].
 */
class SharedPrefsSettingsRepository(
    private val prefs: SharedPreferences,
) : SettingsRepository {

    private val _settings = MutableStateFlow(loadInitial())
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override fun setVideoQuality(quality: VideoQuality) {
        prefs.edit().putString(KEY_VIDEO_QUALITY, quality.name).apply()
        _settings.value = _settings.value.copy(videoQuality = quality)
    }

    override fun setDefaultFrontCamera(front: Boolean) {
        prefs.edit().putBoolean(KEY_FRONT_CAMERA, front).apply()
        _settings.value = _settings.value.copy(defaultFrontCamera = front)
    }

    override fun setShowHandSkeleton(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_SKELETON, show).apply()
        _settings.value = _settings.value.copy(showHandSkeleton = show)
    }

    override fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(soundEnabled = enabled)
    }

    private fun loadInitial(): AppSettings {
        val qualityName = prefs.getString(KEY_VIDEO_QUALITY, VideoQuality.HD_720P.name)
        val quality = runCatching { VideoQuality.valueOf(qualityName.orEmpty()) }
            .getOrDefault(VideoQuality.HD_720P)
        return AppSettings(
            videoQuality = quality,
            defaultFrontCamera = prefs.getBoolean(KEY_FRONT_CAMERA, true),
            showHandSkeleton = prefs.getBoolean(KEY_SHOW_SKELETON, false),
            soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true),
        )
    }

    companion object {
        private const val PREFS_NAME = "hand_magic_ar_settings"
        private const val KEY_VIDEO_QUALITY = "video_quality"
        private const val KEY_FRONT_CAMERA = "default_front_camera"
        private const val KEY_SHOW_SKELETON = "show_hand_skeleton"
        private const val KEY_SOUND_ENABLED = "sound_enabled"

        fun create(context: Context): SharedPrefsSettingsRepository =
            SharedPrefsSettingsRepository(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }
}
