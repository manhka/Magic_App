package com.example.handtrackingmagiceffect.engine.sprite

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log

/**
 * Bộ ảnh Sprite 2D sắc nét cho các game Bóng Đá (**Bắt Gôn AR** & **Đá Bóng Sút Phạt 11m**):
 * - `keeper_idle.png`: Thủ môn đứng thủ sẵn sàng ở giữa khung thành.
 * - `keeper_dive.png`: Thủ môn bay người toàn thân bắt bóng.
 * - `striker_idle.png`: Tiền đạo số 10 đứng lấy đà & chạy lên chấm phạt đền.
 * - `striker_kick.png`: Tiền đạo số 10 vung chân sút bóng đầy uy lực.
 * - `soccer_ball.png`: Quả bóng đá 3D sắc nét tỷ lệ chuẩn.
 * - `goal_frame.png`: Khung thành 2.5D cột trắng + lưới kim cương trong suốt.
 */
class SoccerSpritePack(
    val keeperIdle: Bitmap?,
    val keeperDive: Bitmap?,
    val strikerIdle: Bitmap?,
    val strikerKick: Bitmap?,
    val soccerBall: Bitmap?,
    val goalFrame: Bitmap?,
) {
    fun release() {
        listOf(keeperIdle, keeperDive, strikerIdle, strikerKick, soccerBall, goalFrame).forEach { bmp ->
            if (bmp?.isRecycled == false) bmp.recycle()
        }
    }

    companion object {
        private const val TAG = "SoccerSpritePack"

        fun loadFromAssets(context: Context): SoccerSpritePack {
            return SoccerSpritePack(
                keeperIdle = decode(context, "sprites/soccer/keeper_idle.png"),
                keeperDive = decode(context, "sprites/soccer/keeper_dive.png"),
                strikerIdle = decode(context, "sprites/soccer/striker_idle.png"),
                strikerKick = decode(context, "sprites/soccer/striker_kick.png"),
                soccerBall = decode(context, "sprites/soccer/soccer_ball.png"),
                goalFrame = decode(context, "sprites/soccer/goal_frame.png"),
            )
        }

        private fun decode(context: Context, path: String): Bitmap? = runCatching {
            val opts = BitmapFactory.Options().apply { inScaled = false }
            context.assets.open(path).use { BitmapFactory.decodeStream(it, null, opts) }
        }.onFailure {
            Log.w(TAG, "Không thể nạp sprite $path: ${it.message}")
        }.getOrNull()
    }
}
