package com.example.handtrackingmagiceffect.engine.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.PorterDuff
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.effects.OverlayEffect
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.handtrackingmagiceffect.domain.model.ExperienceMode
import com.example.handtrackingmagiceffect.domain.model.SelectedLoadout
import com.example.handtrackingmagiceffect.domain.model.TrackedFace
import com.example.handtrackingmagiceffect.domain.model.TrackedHand
import com.example.handtrackingmagiceffect.domain.model.TrackingRequirement
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import com.example.handtrackingmagiceffect.domain.model.VideoQuality
import com.example.handtrackingmagiceffect.engine.sprite.FighterSpritePack
import com.example.handtrackingmagiceffect.engine.sprite.SoccerSpritePack
import com.example.handtrackingmagiceffect.engine.tracking.FaceLandmarkerHelper
import com.example.handtrackingmagiceffect.engine.tracking.HandLandmarkerHelper
import com.example.handtrackingmagiceffect.engine.vfx.ArFrameUpdate
import com.example.handtrackingmagiceffect.engine.vfx.ArSceneRenderer
import com.google.mediapipe.framework.image.BitmapImageBuilder
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Sự kiện vòng đời quay video MP4 trả về cho [CameraArViewModel].
 */
sealed interface RecordingCallbackEvent {
    data object Started : RecordingCallbackEvent
    data class Finalized(val outputFile: File, val errorMessage: String?) : RecordingCallbackEvent
}

/**
 * Bộ điều khiển CameraX tích hợp đồng thời:
 * 1. `Preview` hiển thị trực tiếp lên [PreviewView]
 * 2. `ImageAnalysis` (RGBA_8888, giới hạn 640x480 để camera sau 200MP không bị cạn bộ đệm)
 * 3. `VideoCapture<Recorder>` quay MP4 chất lượng HD/FHD
 * 4. `OverlayEffect(PREVIEW or VIDEO_CAPTURE)` tự động xoay & bù lật gương theo `frame.rotationDegrees`
 *    và `frame.isMirroring`, đảm bảo hiệu ứng đứng thẳng, chữ không ngược và bám đúng chiều tay trên cả camera trước & sau!
 */
class CameraArController(
    private val context: Context,
    private val onFrameUpdate: (ArFrameUpdate) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val sceneRenderer = ArSceneRenderer()

    private val latestHands = AtomicReference<List<TrackedHand>>(emptyList())
    private val latestFaces = AtomicReference<List<TrackedFace>>(emptyList())
    private val loggedFirstFrame = AtomicBoolean(false)

    private var handHelper: HandLandmarkerHelper? = null
    private var faceHelper: FaceLandmarkerHelper? = null
    private var ninjaSpritePack: FighterSpritePack? = null
    private var soccerSpritePack: SoccerSpritePack? = null
    private var dojoBgBitmap: Bitmap? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var activeOverlayEffect: OverlayEffect? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null

    @Volatile
    private var isFrontCamera: Boolean = true

    @Volatile
    private var currentRequirement: TrackingRequirement = TrackingRequirement.HAND_ONLY

    @Volatile
    private var lastUiDispatchMs: Long = 0L

    /** Cập nhật chế độ AR, chế độ 1P/2P, nhân vật/vật phẩm đang chọn và tùy chọn khung xương debug. */
    fun configureScene(mode: ExperienceMode, loadout: SelectedLoadout, showSkeleton: Boolean, isTwoPlayer: Boolean = false) {
        currentRequirement = mode.trackingRequirement
        sceneRenderer.configure(mode, loadout, showSkeleton, isTwoPlayer)
        latestHands.set(emptyList())
        latestFaces.set(emptyList())
    }

    fun updateLoadout(loadout: SelectedLoadout) {
        sceneRenderer.updateLoadout(loadout)
    }

    fun setShowSkeleton(show: Boolean) {
        sceneRenderer.setShowSkeleton(show)
    }

    fun resetGame() {
        sceneRenderer.resetRuntimeState()
    }

    fun advanceCarnivalStage() {
        sceneRenderer.advanceCarnivalStage()
    }

    fun retryCarnivalStage() {
        sceneRenderer.retryCarnivalStage()
    }

    /** Bật/tắt chế độ Nền Võ Đường (chỉ hiện bàn tay thật, ẩn khuôn mặt và phông nền phòng). */
    fun setUseVirtualBackground(enabled: Boolean) {
        sceneRenderer.setUseVirtualBackground(enabled)
    }

    /** Khởi động CameraX và gắn toàn bộ UseCase + OverlayEffect vào vòng đời màn hình. */
    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        useFrontCamera: Boolean,
        videoQuality: VideoQuality,
    ) {
        isFrontCamera = useFrontCamera
        loggedFirstFrame.set(false)
        latestHands.set(emptyList())
        latestFaces.set(emptyList())
        ensureTrackersInitialized()

        if (ninjaSpritePack == null) {
            ninjaSpritePack = FighterSpritePack.loadFromAssets(context, "ninja")
            sceneRenderer.setNinjaSpritePack(ninjaSpritePack)
        }
        if (soccerSpritePack == null) {
            soccerSpritePack = SoccerSpritePack.loadFromAssets(context)
            sceneRenderer.setSoccerSpritePack(soccerSpritePack)
        }
        if (dojoBgBitmap == null) {
            dojoBgBitmap = runCatching {
                val opts = BitmapFactory.Options().apply { inScaled = false }
                context.assets.open("sprites/fighters/ninja/bg.png").use { BitmapFactory.decodeStream(it, null, opts) }
            }.getOrNull()
            sceneRenderer.setDojoBackground(dojoBgBitmap)
        }

        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                // QUAN TRỌNG: Đóng OverlayEffect cũ và unbind sạch trước khi đổi sang Camera sau
                // để không bị rò rỉ bề mặt EGL làm kẹt bộ đệm CamX HAL trên Snapdragon/Xiaomi!
                activeOverlayEffect?.clearOnDrawListener()
                activeOverlayEffect?.close()
                activeOverlayEffect = null
                provider.unbindAll()

                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                // Giới hạn độ phân giải phân tích 640x480 giúp camera sau mượt 60 FPS & MediaPipe chạy nhanh hơn
                val analysisResolution = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(640, 480),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        ),
                    )
                    .build()

                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(analysisResolution)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                    .also { useCase ->
                        useCase.setAnalyzer(analysisExecutor) { proxy ->
                            analyzeCameraFrame(proxy)
                        }
                    }

                val preferredQuality = when (videoQuality) {
                    VideoQuality.HD_720P -> Quality.HD
                    VideoQuality.FHD_1080P -> Quality.FHD
                }
                val recorder = Recorder.Builder()
                    .setQualitySelector(
                        QualitySelector.from(
                            preferredQuality,
                            FallbackStrategy.lowerQualityOrHigherThan(Quality.SD),
                        ),
                    )
                    .build()
                val capture = VideoCapture.withOutput(recorder)
                videoCapture = capture

                // OverlayEffect gắn chung cho cả PREVIEW và VIDEO_CAPTURE -> VFX tự động in vào video!
                val overlayEffect = createOverlayEffect()
                activeOverlayEffect = overlayEffect

                try {
                    val groupBuilder = UseCaseGroup.Builder()
                        .addUseCase(preview)
                        .addUseCase(analysis)
                        .addUseCase(capture)
                        .addEffect(overlayEffect)
                    previewView.viewPort?.let { groupBuilder.setViewPort(it) }
                    provider.bindToLifecycle(lifecycleOwner, selector, groupBuilder.build())
                } catch (streamEx: IllegalArgumentException) {
                    // Dự phòng cho máy có giới hạn số luồng phần cứng ở camera sau: chỉ gắn Preview + Analysis + Overlay
                    Log.w(TAG, "Camera không đủ luồng đồng thời với VideoCapture, fallback Preview+Analysis", streamEx)
                    videoCapture = null
                    provider.unbindAll()
                    val fallbackEffect = createOverlayEffect(targets = CameraEffect.PREVIEW)
                    activeOverlayEffect?.close()
                    activeOverlayEffect = fallbackEffect
                    val fallbackGroup = UseCaseGroup.Builder()
                        .addUseCase(preview)
                        .addUseCase(analysis)
                        .addEffect(fallbackEffect)
                    previewView.viewPort?.let { fallbackGroup.setViewPort(it) }
                    provider.bindToLifecycle(lifecycleOwner, selector, fallbackGroup.build())
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Không thể mở CameraX", t)
                onError("Không thể khởi động camera: ${t.message}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun createOverlayEffect(
        targets: Int = CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE,
    ): OverlayEffect = OverlayEffect(
        targets,
        0,
        mainHandler,
    ) { throwable ->
        Log.e(TAG, "Lỗi CameraX OverlayEffect", throwable)
        onError("Lỗi dựng hiệu ứng camera: ${throwable.message}")
    }.apply {
        setOnDrawListener { frame ->
            val canvas = frame.overlayCanvas
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

            val bufW = canvas.width.toFloat()
            val bufH = canvas.height.toFloat()
            val rot = frame.rotationDegrees
            val mirroring = frame.isMirroring

            if (loggedFirstFrame.compareAndSet(false, true)) {
                Log.d(TAG, "OverlayEffect active: front=$isFrontCamera size=${bufW.toInt()}x${bufH.toInt()} rot=$rot mirroring=$mirroring")
            }

            // Chuyển Canvas từ không gian bộ đệm camera sang không gian màn hình đứng (upright user view):
            // 1. Đưa gốc về tâm buffer -> 2. Xoay ngược -rot -> 3. Bù lật gương nếu PreviewView mirror
            // -> 4. Đưa gốc về góc trên trái (0, 0) của kích thước đứng (uprightW x uprightH)
            val isSwapped = rot == 90 || rot == 270
            val uprightW = if (isSwapped) bufH else bufW
            val uprightH = if (isSwapped) bufW else bufH

            canvas.save()
            canvas.translate(bufW * 0.5f, bufH * 0.5f)
            if (rot != 0) {
                canvas.rotate(-rot.toFloat())
            }
            if (mirroring) {
                canvas.scale(-1f, 1f)
            }
            canvas.translate(-uprightW * 0.5f, -uprightH * 0.5f)

            val nowMs = SystemClock.uptimeMillis()
            val snapshot = TrackingSnapshot(
                hands = latestHands.get(),
                faces = latestFaces.get(),
                timestampMs = nowMs,
                isFrontCamera = isFrontCamera,
            )
            val update = sceneRenderer.renderFrame(
                canvas = canvas,
                width = uprightW,
                height = uprightH,
                snapshot = snapshot,
                nowMs = nowMs,
            )
            canvas.restore()

            if (update.soundEvents.isNotEmpty() || nowMs - lastUiDispatchMs >= UI_THROTTLE_MS) {
                lastUiDispatchMs = nowMs
                mainHandler.post { onFrameUpdate(update) }
            }
            true
        }
    }

    /**
     * Bắt đầu quay video MP4 có nhúng sẵn hiệu ứng AR.
     * Tự động kiểm tra quyền `RECORD_AUDIO`: nếu người dùng từ chối micro thì quay không tiếng, không crash.
     */
    @Suppress("MissingPermission")
    fun startRecording(
        outputFile: File,
        wantAudio: Boolean,
        onEvent: (RecordingCallbackEvent) -> Unit,
    ) {
        val capture = videoCapture ?: run {
            onError("Camera chưa sẵn sàng để quay video.")
            return
        }
        if (activeRecording != null) return

        val outputOptions = FileOutputOptions.Builder(outputFile).build()
        val hasAudioPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        var pending = capture.output.prepareRecording(context, outputOptions)
        if (wantAudio && hasAudioPerm) {
            pending = pending.withAudioEnabled()
        }

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { recordEvent ->
            when (recordEvent) {
                is VideoRecordEvent.Start -> onEvent(RecordingCallbackEvent.Started)
                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    val err = if (recordEvent.hasError()) {
                        "Lỗi lưu video (mã ${recordEvent.error})"
                    } else {
                        null
                    }
                    onEvent(RecordingCallbackEvent.Finalized(outputFile, err))
                }
            }
        }
    }

    /** Dừng phiên quay hiện tại (kết quả sẽ trả về qua callback Finalized). */
    fun stopRecording() {
        activeRecording?.stop()
        activeRecording = null
    }

    /** Giải phóng toàn bộ CameraX, OverlayEffect, MediaPipe và Sprite khi đóng màn hình. */
    fun release() {
        stopRecording()
        activeOverlayEffect?.clearOnDrawListener()
        activeOverlayEffect?.close()
        activeOverlayEffect = null
        cameraProvider?.unbindAll()
        handHelper?.close()
        faceHelper?.close()
        handHelper = null
        faceHelper = null
        sceneRenderer.setNinjaSpritePack(null)
        ninjaSpritePack?.release()
        ninjaSpritePack = null
        sceneRenderer.setSoccerSpritePack(null)
        soccerSpritePack?.release()
        soccerSpritePack = null
        sceneRenderer.setDojoBackground(null)
        dojoBgBitmap?.recycle()
        dojoBgBitmap = null
        analysisExecutor.shutdown()
    }

    private fun ensureTrackersInitialized() {
        val req = currentRequirement
        if ((req == TrackingRequirement.HAND_ONLY || req == TrackingRequirement.HAND_AND_FACE) && handHelper == null) {
            handHelper = HandLandmarkerHelper(
                context = context,
                onResult = { hands, _ -> latestHands.set(hands) },
                onError = { err -> Log.w(TAG, "HandLandmarker error: ${err.message}") },
            )
        }
        if ((req == TrackingRequirement.FACE_ONLY || req == TrackingRequirement.HAND_AND_FACE) && faceHelper == null) {
            faceHelper = FaceLandmarkerHelper(
                context = context,
                onResult = { faces, _ -> latestFaces.set(faces) },
                onError = { err -> Log.w(TAG, "FaceLandmarker error: ${err.message}") },
            )
        }
    }

    private fun analyzeCameraFrame(imageProxy: ImageProxy) {
        try {
            val rawBitmap = imageProxy.toBitmap()
            val rotation = imageProxy.imageInfo.rotationDegrees
            val uprightBitmap = if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
            } else {
                rawBitmap
            }

            val mpImage = BitmapImageBuilder(uprightBitmap).build()
            val timestampMs = SystemClock.uptimeMillis()

            when (currentRequirement) {
                TrackingRequirement.HAND_ONLY -> {
                    handHelper?.detectAsync(mpImage, timestampMs)
                    latestFaces.set(emptyList())
                }
                TrackingRequirement.FACE_ONLY -> {
                    faceHelper?.detectAsync(mpImage, timestampMs)
                    latestHands.set(emptyList())
                }
                TrackingRequirement.HAND_AND_FACE -> {
                    handHelper?.detectAsync(mpImage, timestampMs)
                    faceHelper?.detectAsync(mpImage, timestampMs)
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Bỏ qua khung hình lỗi: ${t.message}")
        } finally {
            imageProxy.close()
        }
    }

    private companion object {
        const val TAG = "CameraArController"
        const val UI_THROTTLE_MS = 65L
    }
}
