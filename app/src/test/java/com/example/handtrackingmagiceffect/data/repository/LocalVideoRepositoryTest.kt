package com.example.handtrackingmagiceffect.data.repository

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Kiểm thử LocalVideoRepository: tự dọn file 0-byte hỏng, sắp xếp mới nhất trước và xóa video.
 */
class LocalVideoRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun refreshCleansZeroByteFilesAndSortsValidVideosNewestFirst() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dir = tempFolder.newFolder("recordings")
        val repo = LocalVideoRepository(
            recordingsDir = dir,
            durationExtractor = { 6_500L },
            galleryExporter = { _, _ -> Result.failure(UnsupportedOperationException()) },
            shareUriProvider = { null },
            ioDispatcher = dispatcher,
        )

        // Tạo 1 file hỏng 0-byte và 2 file hợp lệ có mốc thời gian khác nhau
        val broken = File(dir, "magic__gojo_satoru__001.mp4").apply { createNewFile() }
        val older = File(dir, "magic__game_goalkeeper__002.mp4").apply {
            writeBytes(ByteArray(128) { 1 })
            setLastModified(1_000L)
        }
        val newer = File(dir, "magic__game_finger_fighter__003.mp4").apply {
            writeBytes(ByteArray(256) { 2 })
            setLastModified(5_000L)
        }

        repo.refresh()
        val list = repo.videos.value

        assertFalse("File 0-byte hỏng phải bị xóa tự động", broken.exists())
        assertEquals(2, list.size)
        assertEquals(newer.name, list[0].id)
        assertEquals(older.name, list[1].id)
        assertEquals("Đấu Sĩ Ngón Tay", list[0].displayName)
        assertEquals(6_500L, list[0].durationMs)

        // Kiểm tra xóa video
        assertTrue(repo.deleteVideo(newer.name))
        assertEquals(1, repo.videos.value.size)
    }
}
