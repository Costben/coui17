// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.utils

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PredictiveBackMotionTest {

    @Test
    fun trackerIgnoresLeadingZeroSentinelAndScalesDisplacement() {
        var now = 1_000L
        val tracker = PredictiveBackDragTracker(
            followFactor = 0.65f,
            pauseTimeoutMs = 90L,
            velocityWindowMs = 100L,
            clockMillis = { now },
        )

        assertEquals(Offset.Zero, tracker.record(0f, 0f, frameTimeMillis = 1_000L))
        assertEquals(Offset.Zero, tracker.record(100f, 200f, frameTimeMillis = 1_010L))

        val offset = tracker.record(200f, 100f, frameTimeMillis = 1_030L)
        assertEquals(65f, offset.x, 1e-3f)
        assertEquals(-65f, offset.y, 1e-3f)
    }

    @Test
    fun trackerComputesVelocityAndClampsToMaxSpeed() {
        var now = 2_000L
        val tracker = PredictiveBackDragTracker(
            followFactor = 0.65f,
            pauseTimeoutMs = 90L,
            velocityWindowMs = 100L,
            clockMillis = { now },
        )

        tracker.record(100f, 100f, frameTimeMillis = 1_950L)
        tracker.record(300f, 100f, frameTimeMillis = 2_000L)

        // Raw dx = 200px in 0.05s = 4000 px/s, scaled by 0.65 = 2600 px/s -> clamped to 1500.
        val clamped = tracker.velocityPxPerSec(maxSpeedPx = 1_500f)
        assertEquals(1_500f, clamped.x, 1e-2f)
        assertEquals(0f, clamped.y, 1e-2f)

        // Pausing longer than 90ms zeroes out release fling velocity.
        now = 2_120L
        assertEquals(Offset.Zero, tracker.velocityPxPerSec(maxSpeedPx = 1_500f))
    }

    @Test
    fun blurRadiusTracksProgressAndOffsetAndClearsAtZero() {
        assertEquals(
            0f,
            calculatePredictiveBackBlurRadiusPx(
                progressFraction = 0f,
                offsetDistancePx = 0f,
                maxBlurRadiusPx = 84f,
                blurOffsetSpanPx = 480f,
            ),
            1e-3f,
        )
        assertEquals(
            42f,
            calculatePredictiveBackBlurRadiusPx(
                progressFraction = 0.2f,
                offsetDistancePx = 240f,
                maxBlurRadiusPx = 84f,
                blurOffsetSpanPx = 480f,
            ),
            1e-3f,
        )
        val clamped = calculatePredictiveBackBlurRadiusPx(
            progressFraction = 1.5f,
            offsetDistancePx = 900f,
            maxBlurRadiusPx = 84f,
            blurOffsetSpanPx = 480f,
        )
        assertTrue(clamped <= 84f + 1e-3f && clamped >= 84f - 1e-3f)
    }

    @Test
    fun scrimAlphaStartsDarkAtZeroProgressAndLightensToTransparent() {
        assertEquals(0.5f, calculatePredictiveBackScrimAlpha(backProgress = 0f), 1e-4f)
        assertEquals(0.375f, calculatePredictiveBackScrimAlpha(backProgress = 0.25f), 1e-4f)
        assertEquals(0.25f, calculatePredictiveBackScrimAlpha(backProgress = 0.5f), 1e-4f)
        assertEquals(0.1f, calculatePredictiveBackScrimAlpha(backProgress = 0.8f), 1e-4f)
        assertEquals(0f, calculatePredictiveBackScrimAlpha(backProgress = 1f), 1e-4f)

        // Sub-threshold values collapse cleanly to zero.
        assertEquals(0f, calculatePredictiveBackScrimAlpha(backProgress = 0.999f), 1e-6f)

        // Out-of-range progress and maxAlpha are clamped to [0f, 1f].
        assertEquals(0.5f, calculatePredictiveBackScrimAlpha(backProgress = -0.5f), 1e-4f)
        assertEquals(0f, calculatePredictiveBackScrimAlpha(backProgress = 1.5f), 1e-4f)
        assertEquals(0.6f, calculatePredictiveBackScrimAlpha(backProgress = 0.4f, maxAlpha = 1.5f), 1e-4f)
        assertEquals(0f, calculatePredictiveBackScrimAlpha(backProgress = 0.4f, maxAlpha = -0.2f), 1e-4f)
        assertEquals(0f, calculatePredictiveBackScrimAlpha(backProgress = 0.4f, maxAlpha = 0f), 1e-4f)
    }

    @Test
    fun predictiveBackBackgroundScrimDimsAndBrightensWithProgress() = runSkikoComposeUiTest(
        size = Size(100f, 100f),
        density = Density(1f),
    ) {
        var active by mutableStateOf(false)
        var progress by mutableFloatStateOf(0f)

        setContent {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(Color.White)
                    .predictiveBackBackgroundScrim(
                        active = { active },
                        backProgress = { progress },
                        maxAlpha = 0.5f,
                    ),
            )
        }
        waitForIdle()

        fun centerRed(): Float {
            val map = onRoot().captureToImage().toPixelMap()
            return map[map.width / 2, map.height / 2].red
        }

        assertTrue(centerRed() > 0.99f, "inactive scrim must keep full brightness")

        active = true
        progress = 0.2f
        waitForIdle()
        val at20 = centerRed()
        assertTrue(at20 in 0.50f..0.70f, "expected ~0.60 at progress 0.2, got $at20")

        progress = 0.8f
        waitForIdle()
        val at80 = centerRed()
        assertTrue(at80 > at20 + 0.15f && at80 < 0.96f, "expected brighter ~0.90 at progress 0.8, got $at80")

        progress = 1f
        waitForIdle()
        val at100 = centerRed()
        assertTrue(at100 > 0.99f, "completed gesture must restore full brightness, got $at100")
    }
}
