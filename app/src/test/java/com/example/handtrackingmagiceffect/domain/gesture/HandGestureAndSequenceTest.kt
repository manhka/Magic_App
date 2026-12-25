package com.example.handtrackingmagiceffect.domain.gesture

import com.example.handtrackingmagiceffect.domain.model.GestureStep
import com.example.handtrackingmagiceffect.domain.model.GestureType
import com.example.handtrackingmagiceffect.domain.model.NormalizedPoint
import com.example.handtrackingmagiceffect.domain.model.TrackedHand
import com.example.handtrackingmagiceffect.domain.model.TrackingSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bộ kiểm thử cho hệ thống ánh xạ tọa độ, nhận diện cử chỉ, chuỗi kết ấn và cơ chế Vo tròn xì chưởng.
 */
class HandGestureAndSequenceTest {

    /** Tạo nhanh một bàn tay giả lập 21 điểm chuẩn hóa theo trạng thái duỗi/co từng ngón. */
    private fun fakeHand(
        centerX: Float = 0.5f,
        centerY: Float = 0.6f,
        indexUp: Boolean = false,
        middleUp: Boolean = false,
        ringUp: Boolean = false,
        pinkyUp: Boolean = false,
        pinch: Boolean = false,
    ): TrackedHand {
        val pts = MutableList(21) { NormalizedPoint(centerX, centerY) }
        pts[HandLandmarkIndex.WRIST] = NormalizedPoint(centerX, centerY + 0.12f)
        pts[HandLandmarkIndex.MIDDLE_MCP] = NormalizedPoint(centerX, centerY)
        pts[HandLandmarkIndex.INDEX_MCP] = NormalizedPoint(centerX - 0.04f, centerY)
        pts[HandLandmarkIndex.RING_MCP] = NormalizedPoint(centerX + 0.04f, centerY)
        pts[HandLandmarkIndex.PINKY_MCP] = NormalizedPoint(centerX + 0.08f, centerY + 0.02f)

        // Đặt PIP ở giữa, TIP xa cổ tay nếu duỗi hoặc gần cổ tay nếu co
        fun setFinger(pipIdx: Int, tipIdx: Int, xOffset: Float, extended: Boolean) {
            pts[pipIdx] = NormalizedPoint(centerX + xOffset, centerY - 0.05f)
            pts[tipIdx] = if (extended) {
                NormalizedPoint(centerX + xOffset, centerY - 0.16f)
            } else {
                NormalizedPoint(centerX + xOffset, centerY + 0.03f)
            }
        }

        setFinger(HandLandmarkIndex.INDEX_PIP, HandLandmarkIndex.INDEX_TIP, -0.04f, indexUp)
        setFinger(HandLandmarkIndex.MIDDLE_PIP, HandLandmarkIndex.MIDDLE_TIP, 0.0f, middleUp)
        setFinger(HandLandmarkIndex.RING_PIP, HandLandmarkIndex.RING_TIP, 0.04f, ringUp)
        setFinger(HandLandmarkIndex.PINKY_PIP, HandLandmarkIndex.PINKY_TIP, 0.08f, pinkyUp)

        pts[HandLandmarkIndex.THUMB_TIP] = if (pinch) {
            pts[HandLandmarkIndex.INDEX_TIP]
        } else {
            NormalizedPoint(centerX - 0.14f, centerY + 0.02f)
        }
        return TrackedHand(landmarks = pts, isRightHand = true)
    }

    @Test
    fun coordinateMapperMirrorsXOnlyForFrontCamera() {
        val p = NormalizedPoint(0.2f, 0.3f)
        val (frontX, frontY) = HandCoordinateMapper.toCanvasPoint(p, 1000f, 2000f, mirrorX = true)
        val (backX, backY) = HandCoordinateMapper.toCanvasPoint(p, 1000f, 2000f, mirrorX = false)

        assertEquals(800f, frontX, 0.01f)
        assertEquals(600f, frontY, 0.01f)
        assertEquals(200f, backX, 0.01f)
        assertEquals(600f, backY, 0.01f)
    }

    @Test
    fun classifierRecognizesAllCoreHandGesturesAndTwoHandClasp() {
        val classifier = HandGestureClassifier()

        assertEquals(GestureType.OPEN_PALM, classifier.classifySingleHand(fakeHand(indexUp = true, middleUp = true, ringUp = true, pinkyUp = true).landmarks))
        assertEquals(GestureType.CLOSED_FIST, classifier.classifySingleHand(fakeHand().landmarks))
        assertEquals(GestureType.INDEX_POINT, classifier.classifySingleHand(fakeHand(indexUp = true).landmarks))
        assertEquals(GestureType.PEACE_VICTORY, classifier.classifySingleHand(fakeHand(indexUp = true, middleUp = true).landmarks))
        assertEquals(GestureType.ROCK_HORNS, classifier.classifySingleHand(fakeHand(indexUp = true, pinkyUp = true).landmarks))
        assertEquals(GestureType.PINCH, classifier.classifySingleHand(fakeHand(indexUp = true, pinch = true).landmarks))
        assertEquals(GestureType.NONE, classifier.classifySingleHand(emptyList()))

        val clasped = TrackingSnapshot(
            hands = listOf(fakeHand(centerX = 0.48f), fakeHand(centerX = 0.52f)),
            timestampMs = 100L,
        )
        assertEquals(GestureType.TWO_HAND_CLASP, classifier.classifyFrame(clasped))
    }

    @Test
    fun sequenceEngineRequiresHoldDebounceAndSurvivesBriefTrackingDrop() {
        val steps = listOf(
            GestureStep(1, "Ushi (Ox)", GestureType.ROCK_HORNS),
            GestureStep(2, "U (Hare)", GestureType.PEACE_VICTORY),
        )
        val engine = GestureSequenceEngine(steps = steps, holdDurationMs = 350L, handLostGraceMs = 250L)

        // Giữ chưa đủ 350ms -> chưa qua bước 1
        val p1 = engine.update(GestureType.ROCK_HORNS, hasHand = true, timestampMs = 1000L)
        assertEquals(0, p1.completedCount)
        val p2 = engine.update(GestureType.ROCK_HORNS, hasHand = true, timestampMs = 1200L)
        assertEquals(0, p2.completedCount)
        assertTrue(p2.currentHoldProgress > 0.5f)

        // Mất tracking thoáng qua 150ms (< 250ms grace) -> không bị xóa tiến trình
        val drop = engine.update(GestureType.NONE, hasHand = false, timestampMs = 1350L)
        assertTrue(drop.currentHoldProgress > 0.5f)

        // Giữ tiếp đủ 350ms -> hoàn thành bước 1
        val done1 = engine.update(GestureType.ROCK_HORNS, hasHand = true, timestampMs = 1400L)
        assertEquals(1, done1.completedCount)
        assertEquals("Ushi (Ox)", done1.lastCompletedLabel)
        assertFalse(done1.isUltimateActive)

        // Hoàn thành bước 2 -> bật Ultimate
        engine.update(GestureType.PEACE_VICTORY, hasHand = true, timestampMs = 1500L)
        val done2 = engine.update(GestureType.PEACE_VICTORY, hasHand = true, timestampMs = 1900L)
        assertEquals(2, done2.completedCount)
        assertTrue(done2.isUltimateActive)
    }

    @Test
    fun chargeBlastDetectorChargesWithTwoCloseHandsAndBlastsOnRapidSeparation() {
        val detector = ChargeBlastDetector()
        var time = 0L

        // Đưa 2 tay sát nhau vo tròn trong ~800ms để tụ lực
        var state = ChargeBlastState()
        repeat(10) {
            time += 90L
            val offset = if (it % 2 == 0) 0.04f else 0.06f
            state = detector.update(
                hands = listOf(fakeHand(centerX = 0.5f - offset), fakeHand(centerX = 0.5f + offset)),
                timestampMs = time,
            )
        }
        assertEquals(ChargeBlastPhase.CHARGING, state.phase)
        assertTrue("Phải tụ được trên 50% năng lượng", state.chargeLevel >= 0.5f)

        // Tách rộng 2 tay đột ngột -> Xì chưởng!
        time += 50L
        val blastState = detector.update(
            hands = listOf(fakeHand(centerX = 0.15f), fakeHand(centerX = 0.85f)),
            timestampMs = time,
        )
        assertEquals(ChargeBlastPhase.BLASTING, blastState.phase)
        assertTrue(blastState.blastPower >= 0.5f)
    }
}
