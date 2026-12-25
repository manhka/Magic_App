package com.example.handtrackingmagiceffect

import android.app.Application
import com.example.handtrackingmagiceffect.di.AppContainer

/**
 * Điểm khởi chạy cấp Application, khởi tạo [AppContainer] duy nhất cho toàn vòng đời ứng dụng.
 */
class HandMagicApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
