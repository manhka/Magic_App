package com.example.handtrackingmagiceffect.data.repository

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.handtrackingmagiceffect.domain.catalog.ExperienceCatalog
import com.example.handtrackingmagiceffect.domain.model.RecordedVideo
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Kho quản lý các video AR đã quay (lưu cục bộ trong Bộ sưu tập, xuất sang Thư viện ảnh, chia sẻ).
 */
interface VideoRepository {
    val videos: StateFlow<List<RecordedVideo>>
    fun createRecordingFile(effectId: String): File
    suspend fun refresh()
    suspend fun deleteVideo(videoId: String): Boolean
    suspend fun exportToGallery(filePath: String, hdTag: Boolean): Result<Uri>
    fun getShareUri(filePath: String): Uri?
}

/**
 * Triển khai lưu trữ video cục bộ dạng file-backed tại `filesDir/recordings/`.
 * Hỗ trợ tiêm phụ thuộc ([recordingsDir], [durationExtractor], [ioDispatcher]) để dễ kiểm thử JVM 100%.
 */
class LocalVideoRepository(
    private val recordingsDir: File,
    private val durationExtractor: (File) -> Long,
    private val galleryExporter: (File, Boolean) -> Result<Uri>,
    private val shareUriProvider: (File) -> Uri?,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : VideoRepository {

    private val _videos = MutableStateFlow<List<RecordedVideo>>(emptyList())
    override val videos: StateFlow<List<RecordedVideo>> = _videos.asStateFlow()

    override fun createRecordingFile(effectId: String): File {
        if (!recordingsDir.exists()) recordingsDir.mkdirs()
        val safeEffect = effectId.replace(Regex("[^a-zA-Z0-9_]"), "_")
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return File(recordingsDir, "magic__${safeEffect}__${stamp}.mp4")
    }

    override suspend fun refresh() = withContext(ioDispatcher) {
        if (!recordingsDir.exists()) {
            _videos.value = emptyList()
            return@withContext
        }

        val validVideos = mutableListOf<RecordedVideo>()
        val files = recordingsDir.listFiles().orEmpty()
        for (file in files) {
            if (!file.isFile || !file.name.endsWith(".mp4", ignoreCase = true)) continue

            // Tự động dọn các file 0-byte bị hỏng do dừng đột ngột khi quay
            if (file.length() <= 0L) {
                file.delete()
                continue
            }

            val effectId = parseEffectIdFromFileName(file.name)
            val displayName = ExperienceCatalog.byId(effectId)?.title ?: "Hand Magic AR"
            validVideos += RecordedVideo(
                id = file.name,
                filePath = file.absolutePath,
                displayName = displayName,
                effectId = effectId,
                durationMs = durationExtractor(file),
                createdAtMs = file.lastModified(),
            )
        }

        _videos.value = validVideos.sortedByDescending { it.createdAtMs }
    }

    override suspend fun deleteVideo(videoId: String): Boolean = withContext(ioDispatcher) {
        val target = File(recordingsDir, videoId)
        val deleted = if (target.exists()) target.delete() else false
        refresh()
        deleted
    }

    override suspend fun exportToGallery(filePath: String, hdTag: Boolean): Result<Uri> =
        withContext(ioDispatcher) {
            val file = File(filePath)
            if (!file.exists() || file.length() <= 0L) {
                return@withContext Result.failure(IllegalStateException("Video không tồn tại hoặc bị trống."))
            }
            galleryExporter(file, hdTag)
        }

    override fun getShareUri(filePath: String): Uri? {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) return null
        return shareUriProvider(file)
    }

    private fun parseEffectIdFromFileName(name: String): String {
        val parts = name.removeSuffix(".mp4").split("__")
        return parts.getOrNull(1).orEmpty()
    }

    companion object {
        /** Tạo instance thực tế gắn với Android Context, MediaStore và FileProvider. */
        fun createAndroid(context: Context): LocalVideoRepository {
            val dir = File(context.filesDir, "recordings")
            return LocalVideoRepository(
                recordingsDir = dir,
                durationExtractor = { file -> extractDurationMs(file) },
                galleryExporter = { file, hdTag -> saveToMediaStoreGallery(context, file, hdTag) },
                shareUriProvider = { file ->
                    runCatching {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    }.getOrNull()
                },
            )
        }

        private fun extractDurationMs(file: File): Long {
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(file.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } catch (_: Throwable) {
                0L
            } finally {
                runCatching { retriever.release() }
            }
        }

        /** Xuất file MP4 vào thư mục Movies/HandMagicAR trên máy (hỗ trợ cả API 24–28 và API 29+). */
        private fun saveToMediaStoreGallery(context: Context, source: File, hdTag: Boolean): Result<Uri> {
            return runCatching {
                val suffix = if (hdTag) "_HD" else ""
                val outName = "${source.nameWithoutExtension}${suffix}.mp4"
                val resolver = context.contentResolver

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, outName)
                        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/HandMagicAR")
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("Không thể tạo mục MediaStore mới.")
                    resolver.openOutputStream(uri)?.use { out ->
                        source.inputStream().use { input -> input.copyTo(out) }
                    } ?: error("Không thể mở luồng ghi MediaStore.")

                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    uri
                } else {
                    @Suppress("DEPRECATION")
                    val moviesDir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                        "HandMagicAR",
                    ).apply { mkdirs() }
                    val dest = File(moviesDir, outName)
                    source.copyTo(dest, overwrite = true)
                    Uri.fromFile(dest)
                }
            }
        }
    }
}
