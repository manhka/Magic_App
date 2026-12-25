package com.example.handtrackingmagiceffect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.handtrackingmagiceffect.ui.navigation.AppNavHost
import com.example.handtrackingmagiceffect.ui.theme.HandTrackingMagicEffectTheme

/**
 * Activity duy nhất (Single-Activity Architecture) ở chế độ toàn màn hình (ẩn thanh điều hướng hệ thống)
 * giúp người chơi vuốt & trải nghiệm AR rộng rãi không bị chạm nhầm nút điều hướng đáy.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemNavigationBar()
        val container = (application as HandMagicApplication).container
        setContent {
            HandTrackingMagicEffectTheme {
                AppNavHost(container = container)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemNavigationBar()
    }

    private fun hideSystemNavigationBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.navigationBars())
    }
}
