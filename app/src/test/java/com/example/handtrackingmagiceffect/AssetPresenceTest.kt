package com.example.handtrackingmagiceffect

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Xác minh 2 file model MediaPipe on-device đã được đóng gói đầy đủ trong assets/.
 */
class AssetPresenceTest {
    @Test
    fun mediaPipeHandAndFaceTaskAssetsExistAndAreValid() {
        val handModel = File("src/main/assets/hand_landmarker.task")
        val faceModel = File("src/main/assets/face_landmarker.task")

        assertTrue("Thiếu file hand_landmarker.task trong app/src/main/assets", handModel.exists())
        assertTrue("File hand_landmarker.task phải lớn hơn 1MB", handModel.length() > 1_000_000L)

        assertTrue("Thiếu file face_landmarker.task trong app/src/main/assets", faceModel.exists())
        assertTrue("File face_landmarker.task phải lớn hơn 1MB", faceModel.length() > 1_000_000L)
    }

    @Test
    fun ninjaSpriteSheetsAndKunaiExistInAssets() {
        val requiredFiles = listOf(
            "idle.png", "run.png", "attack.png", "throw.png",
            "jump.png", "jump_attack.png", "slide.png", "dead.png", "kunai.png",
        )
        for (name in requiredFiles) {
            val f = File("src/main/assets/sprites/fighters/ninja/$name")
            assertTrue("Thiếu sprite sheet $name trong assets/sprites/fighters/ninja/", f.exists() && f.length() > 500L)
        }
    }
}
