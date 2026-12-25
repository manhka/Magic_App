package com.example.handtrackingmagiceffect.engine.sprite

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log

/**
 * Một dải Sprite Sheet ngang gồm [frameCount] khung hình liền nhau (ví dụ: 10 frame x 220x220 = 2200x220).
 * Tái sử dụng [Rect] và [RectF] để vẽ ở 60 FPS mà không cấp phát rác bộ nhớ.
 */
class SpriteAnimationClip(
    val bitmap: Bitmap,
    val frameCount: Int,
    val fps: Float,
    val loop: Boolean,
) {
    val frameWidth: Int = (bitmap.width / frameCount.coerceAtLeast(1)).coerceAtLeast(1)
    val frameHeight: Int = bitmap.height

    /** Thời lượng trọn vẹn 1 chu kỳ hoạt ảnh (tính bằng mili-giây). */
    val durationMs: Long = ((frameCount / fps.coerceAtLeast(1f)) * 1000f).toLong().coerceAtLeast(100L)

    /** Tính chỉ số frame hiện tại (0..frameCount-1) theo thời gian [elapsedMs] kể từ lúc bắt đầu trạng thái. */
    fun frameIndexAt(elapsedMs: Long): Int {
        val raw = ((elapsedMs.coerceAtLeast(0L) / 1000f) * fps).toInt()
        return if (loop) raw % frameCount else raw.coerceAtMost(frameCount - 1)
    }

    fun release() {
        if (!bitmap.isRecycled) bitmap.recycle()
    }
}

/**
 * Bộ quản lý toàn bộ hoạt ảnh & vũ khí (Kunai) của một nhân vật tải từ `assets/sprites/fighters/<packId>/`.
 * Hỗ trợ vẽ lật trái/phải (`facingRight`), nhuộm màu phân biệt P1/P2 và hiệu ứng chớp trắng khi trúng đòn!
 */
class FighterSpritePack private constructor(
    private val clips: Map<FighterAnimState, SpriteAnimationClip>,
    val kunaiBitmap: Bitmap?,
) {
    private val srcRect = Rect()
    private val dstRect = RectF()
    private val normalPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val tintedPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /** Trả về true nếu đã nạp được ít nhất trạng thái IDLE. */
    val isReady: Boolean get() = clips.containsKey(FighterAnimState.IDLE)

    fun clipOf(state: FighterAnimState): SpriteAnimationClip? =
        clips[state] ?: clips[FighterAnimState.IDLE]

    /**
     * Vẽ nhân vật lên [canvas] tại tâm dưới chân hoặc tâm thân ([cx], [cy]) với kích thước [sizePx].
     *
     * @param facingRight true = nhìn sang phải (chiều mặc định của sprite Ninja), false = lật gương sang trái.
     * @param hueTintColor Màu nhuộm nhẹ (null = giữ nguyên màu gốc của Ninja, khác null = tạo biến thể P2/nguyên tố).
     * @param hitFlash Mức chớp trắng [0f..1f] khi vừa trúng đòn.
     */
    fun drawCharacter(
        canvas: Canvas,
        state: FighterAnimState,
        elapsedInStateMs: Long,
        cx: Float,
        cy: Float,
        sizePx: Float,
        facingRight: Boolean,
        hueTintColor: Int? = null,
        hitFlash: Float = 0f,
    ) {
        val clip = clipOf(state) ?: return
        if (clip.bitmap.isRecycled) return

        val frameIdx = clip.frameIndexAt(elapsedInStateMs)
        srcRect.set(
            frameIdx * clip.frameWidth,
            0,
            (frameIdx + 1) * clip.frameWidth,
            clip.frameHeight,
        )

        val half = sizePx * 0.5f
        dstRect.set(-half, -half, half, half)

        val paint = when {
            hitFlash > 0.35f -> tintedPaint.apply {
                colorFilter = PorterDuffColorFilter(0xCCFFFFFF.toInt(), PorterDuff.Mode.SRC_ATOP)
            }
            hueTintColor != null -> tintedPaint.apply {
                colorFilter = createSubtleTintFilter(hueTintColor)
            }
            else -> normalPaint
        }

        canvas.save()
        canvas.translate(cx, cy)
        if (!facingRight) {
            canvas.scale(-1f, 1f)
        }
        canvas.drawBitmap(clip.bitmap, srcRect, dstRect, paint)
        canvas.restore()
    }

    /**
     * Vẽ phi tiêu Kunai đang bay ngang theo hướng [facingRight] (xoay +90° hoặc -90° vì ảnh gốc dựng đứng).
     */
    fun drawKunai(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        lengthPx: Float,
        facingRight: Boolean,
        tintColor: Int? = null,
    ) {
        drawKunaiAtAngle(
            canvas = canvas,
            cx = cx,
            cy = cy,
            lengthPx = lengthPx,
            flightAngleDeg = if (facingRight) 0f else 180f,
            tintColor = tintColor,
        )
    }

    /**
     * Vẽ phi tiêu Kunai xoay chuẩn theo góc bay bất kỳ [flightAngleDeg] (0° = phải, 180° = trái, ±16° = quạt 3 tia).
     */
    fun drawKunaiAtAngle(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        lengthPx: Float,
        flightAngleDeg: Float,
        tintColor: Int? = null,
    ) {
        val bmp = kunaiBitmap ?: return
        if (bmp.isRecycled) return

        val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
        val drawH = lengthPx
        val drawW = (drawH * aspect).coerceAtLeast(12f)
        dstRect.set(-drawW * 0.5f, -drawH * 0.5f, drawW * 0.5f, drawH * 0.5f)

        val paint = if (tintColor != null) {
            tintedPaint.apply { colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_ATOP) }
        } else {
            normalPaint
        }

        canvas.save()
        canvas.translate(cx, cy)
        // Ảnh gốc Kunai mũi nhọn hướng lên (-90°) -> cộng thêm +90° để khớp chính xác góc bay flightAngleDeg!
        canvas.rotate(flightAngleDeg + 90f)
        canvas.drawBitmap(bmp, null, dstRect, paint)
        canvas.restore()
    }

    /** Giải phóng toàn bộ Bitmap khỏi bộ nhớ khi thoát màn Camera. */
    fun release() {
        clips.values.forEach { it.release() }
        kunaiBitmap?.let { if (!it.isRecycled) it.recycle() }
    }

    private fun createSubtleTintFilter(color: Int): ColorMatrixColorFilter {
        // Phủ ánh sắc nhẹ theo màu nhân vật P2 mà vẫn giữ rõ mắt, kiếm và đường nét gốc
        val r = ((color shr 16) and 0xFF) / 255f
        val g = ((color shr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        val matrix = ColorMatrix(
            floatArrayOf(
                0.72f + r * 0.45f, 0f, 0f, 0f, r * 28f,
                0f, 0.72f + g * 0.45f, 0f, 0f, g * 28f,
                0f, 0f, 0.72f + b * 0.45f, 0f, b * 28f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        return ColorMatrixColorFilter(matrix)
    }

    companion object {
        private const val TAG = "FighterSpritePack"
        private const val DEFAULT_FRAME_COUNT = 10

        /**
         * Nạp trọn bộ Sprite Sheet từ `assets/sprites/fighters/<folderName>/` với `inScaled = false`
         * để giữ nguyên tọa độ pixel không bị méo khung hình trên mọi DPI màn hình.
         */
        fun loadFromAssets(context: Context, folderName: String = "ninja"): FighterSpritePack {
            val basePath = "sprites/fighters/$folderName"
            val options = BitmapFactory.Options().apply { inScaled = false }
            val clips = mutableMapOf<FighterAnimState, SpriteAnimationClip>()

            for (state in FighterAnimState.entries) {
                val bmp = decodeAssetBitmap(context, "$basePath/${state.fileName}", options)
                if (bmp != null) {
                    clips[state] = SpriteAnimationClip(
                        bitmap = bmp,
                        frameCount = DEFAULT_FRAME_COUNT,
                        fps = state.fps,
                        loop = state.loop,
                    )
                }
            }

            val kunai = decodeAssetBitmap(context, "$basePath/kunai.png", options)
            return FighterSpritePack(clips, kunai)
        }

        private fun decodeAssetBitmap(
            context: Context,
            assetPath: String,
            options: BitmapFactory.Options,
        ): Bitmap? {
            return try {
                context.assets.open(assetPath).use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Không tìm thấy sprite $assetPath: ${t.message}")
                null
            }
        }
    }
}
