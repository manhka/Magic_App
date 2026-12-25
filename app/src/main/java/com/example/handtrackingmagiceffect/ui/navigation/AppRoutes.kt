package com.example.handtrackingmagiceffect.ui.navigation

import kotlinx.serialization.Serializable

/**
 * Các tuyến điều hướng an toàn kiểu (Type-Safe Navigation Compose 2.9+).
 */
@Serializable
data object HomeRoute

@Serializable
data object CollectionRoute

@Serializable
data class CameraArRoute(
    val modeId: String,
    val primaryLoadoutId: String,
    val secondaryLoadoutId: String? = null,
    val isTwoPlayer: Boolean = false,
)

@Serializable
data class ResultRoute(
    val videoPath: String,
    val modeId: String,
)

@Serializable
data object SettingsRoute
