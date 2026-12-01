package jp.hayashida.musecal

import androidx.compose.ui.MotionDurationScale
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
    private fun scale(f: Float) = object : MotionDurationScale { override val scaleFactor = f }

    // 端数 2px を 6 行周期の先頭 2 行に配る（MuseCalApp の行高と同じ規則）
    private val rows = { i: Int -> 100 + if (i % 6 < 2) 1 else 0 }

    @Test fun animationsDisabled_followsDeviceDurationScale() {
        assertTrue(scale(0f).animationsDisabled())
        assertFalse(scale(1f).animationsDisabled())
        assertFalse(scale(0.5f).animationsDisabled())
        // スケールが渡っていない文脈（既定 1）はアニメーションする
        assertFalse(EmptyCoroutineContext.animationsDisabled())
    }

    @Test fun nearMonth_animatesExactDistanceToTargetTop() {
        // 0 行目の 30px 下から 5 行先へ：行 0..4 の高さの和 − 30
        val plan = planMonthScroll(firstIndex = 0, firstOffsetPx = 30, target = 5, rowHeight = rows)
        assertNull(plan.jumpTo)
        assertEquals((101 + 101 + 100 + 100 + 100 - 30).toFloat(), plan.distancePx, 0f)
    }

    @Test fun previousMonth_scrollsUp() {
        val plan = planMonthScroll(firstIndex = 10, firstOffsetPx = 0, target = 6, rowHeight = rows)
        assertNull(plan.jumpTo)
        // 行 6..9 の高さ（6,7 は +1）
        assertEquals(-(101 + 101 + 100 + 100).toFloat(), plan.distancePx, 0f)
    }

    @Test fun farMonth_jumpsNearThenAnimatesBoundedDistance() {
        val forward = planMonthScroll(firstIndex = 0, firstOffsetPx = 40, target = 60, rowHeight = rows)
        assertEquals(60 - Motion.MaxAnimatedWeeks, forward.jumpTo)
        assertEquals((60 - Motion.MaxAnimatedWeeks until 60).sumOf(rows).toFloat(), forward.distancePx, 0f)

        val back = planMonthScroll(firstIndex = 60, firstOffsetPx = 0, target = 0, rowHeight = rows)
        assertEquals(Motion.MaxAnimatedWeeks, back.jumpTo)
        assertEquals(-(0 until Motion.MaxAnimatedWeeks).sumOf(rows).toFloat(), back.distancePx, 0f)
    }

    @Test fun sameWeek_onlyRemovesPartialOffset() {
        val plan = planMonthScroll(firstIndex = 3, firstOffsetPx = 12, target = 3, rowHeight = rows)
        assertEquals(-12f, plan.distancePx, 0f)
    }
}
