// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.kit.effect.CouiFloatingSurface
import io.github.suqi8.coui.kmp.kit.effect.bakeFloatingStaticHighlightPixels
import io.github.suqi8.coui.kmp.kit.effect.isAnalyticFloatingStaticShapeSupported
import io.github.suqi8.coui.kmp.kit.effect.isDarkFloatingStaticMaterial
import io.github.suqi8.coui.kmp.kit.segmentbutton.CouiSegmentedControlDefaults
import io.github.suqi8.coui.kmp.kit.shape.CouiCapsuleShape
import io.github.suqi8.coui.kmp.kit.shape.CouiShape
import io.github.suqi8.coui.kmp.kit.topappbar.CouiTopAppBarButtonDefaults
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AndroidFastGlassOptimizationTest {

    @Test
    fun analyticSegmentCapsuleRoundRectsMatchContinuousCurveWithinSubPixelTolerance() {
        // Circle & rounded rectangle stay single-RRect with zero error.
        val circleRect = Rect(0f, 0f, 142f, 142f)
        assertEquals(1, buildAnalyticSegmentCapsuleRoundRects(circleRect, 71f).size)
        val roundedRect = Rect(0f, 0f, 300f, 142f)
        assertEquals(1, buildAnalyticSegmentCapsuleRoundRects(roundedRect, 24f).size)

        // Horizontal capsules match addSegmentCapsule's continuous-curvature SDF within <= 0.25px.
        for (radius in listOf(48f, 71f, 96f)) {
            for (ratio in listOf(1.5f, 2.5f, 4.5f)) {
                val hw = radius * ratio
                val rect = Rect(-hw, -radius, hw, radius)
                val rrects = buildAnalyticSegmentCapsuleRoundRects(rect, radius)
                assertEquals(3, rrects.size)
                var maxErr = 0f
                for (k in 1 until 200) {
                    val s = k * (hw / 200f)
                    val x = hw - s
                    val yInter = rrects.minOf { rrectUpperY(it, x) }
                    val err = abs(segmentCapsuleSdf(x, yInter, hw, radius))
                    if (err > maxErr) maxErr = err
                }
                assertTrue(
                    maxErr <= 0.26f,
                    "SegmentCapsule 3-RRect error $maxErr exceeded 0.26px for R=$radius ratio=$ratio",
                )
            }
        }
    }

    @Test
    fun analyticCouiCapsuleRoundRectsMatchSdCapsuleWithinSubPixelTolerance() {
        val radius = 71f
        for (ratio in listOf(1.5f, 2.5f, 4.5f)) {
            val hw = radius * ratio
            val rect = Rect(-hw, -radius, hw, radius)
            val rrects = buildAnalyticCouiCapsuleRoundRects(rect)
            assertEquals(3, rrects.size)
            var maxErr = 0f
            for (k in 1 until 200) {
                val s = k * (hw / 200f)
                val x = hw - s
                val yInter = rrects.minOf { rrectUpperY(it, x) }
                val err = abs(couiCapsuleSdf(x, yInter, hw, radius))
                if (err > maxErr) maxErr = err
            }
            assertTrue(
                maxErr <= 0.28f,
                "CouiCapsuleShape 3-RRect error $maxErr exceeded 0.28px for ratio=$ratio",
            )
        }

        // Vertical capsule is symmetric and also produces 3 valid RRects.
        val vertRect = Rect(0f, 0f, 100f, 300f)
        val vertRRects = buildAnalyticCouiCapsuleRoundRects(vertRect)
        assertEquals(3, vertRRects.size)
        vertRRects.forEach { rr ->
            assertTrue(rr.topLeftCornerRadius.x <= rr.width * 0.5f + 0.01f)
            assertTrue(rr.topLeftCornerRadius.y <= rr.height * 0.5f + 0.01f)
        }
    }

    @Test
    fun floatingStaticShapeSupportGatesAnalyticShapesSafely() {
        val capsuleNode = CouiFloatingSurface(Rect(0f, 0f, 645f, 142f), cornerWeight = 1f)
        val stubbyNode = CouiFloatingSurface(Rect(0f, 0f, 160f, 142f), cornerWeight = 1f)
        val circleNode = CouiFloatingSurface(Rect(0f, 0f, 142f, 142f), cornerWeight = 2f)
        val squircleNode = CouiFloatingSurface(Rect(0f, 0f, 200f, 142f), cornerWeight = 2.5f)

        assertTrue(isAnalyticFloatingStaticShapeSupported(capsuleNode, CouiCapsuleShape))
        assertFalse(isAnalyticFloatingStaticShapeSupported(stubbyNode, CouiCapsuleShape))
        assertTrue(isAnalyticFloatingStaticShapeSupported(circleNode, CouiTopAppBarButtonDefaults.circleShape))
        assertFalse(isAnalyticFloatingStaticShapeSupported(squircleNode, CouiShape(24.dp, 2.5f)))
    }

    @Test
    fun bakedStaticFloatingHighlightMatchesShaderInLightAndDarkModes() {
        // 1. SegmentedControl capsule (645x142) in light and dark modes
        for (dark in listOf(false, true)) {
            val material = CouiSegmentedControlDefaults.material(dark)
            assertEquals(dark, isDarkFloatingStaticMaterial(material))
            val w = 645
            val h = 142
            val pixels = bakeFloatingStaticHighlightPixels(
                widthPx = w.toFloat(),
                heightPx = h.toFloat(),
                cornerRadius = 71f,
                cornerWeight = 1f,
                density = 3f,
                material = material,
                contourGlowEnabled = true,
                isDarkGlass = dark,
            )
            // Outer corners outside capsule must remain fully transparent.
            assertEquals(0, (pixels[0] ushr 24) and 0xFF)
            assertEquals(0, (pixels[w - 1] ushr 24) and 0xFF)
            assertEquals(0, (pixels[(h - 1) * w] ushr 24) and 0xFF)
            assertEquals(0, (pixels[h * w - 1] ushr 24) and 0xFF)

            // Top edge highlight near top-left shoulder must be brighter than center interior.
            val topEdgeAlpha = (0 until 4).maxOf { y -> (pixels[y * w + 120] ushr 24) and 0xFF }
            val centerAlpha = (pixels[(h / 2) * w + (w / 2)] ushr 24) and 0xFF
            assertTrue(
                topEdgeAlpha > centerAlpha + 12,
                "Expected visible directional edge highlight (dark=$dark): topEdge=$topEdgeAlpha center=$centerAlpha",
            )
        }

        // 2. TopAppBarSearchButton circle (142x142) in light and dark modes
        for (dark in listOf(false, true)) {
            val material = CouiTopAppBarButtonDefaults.material(dark, capsule = false, search = false)
            assertEquals(dark, isDarkFloatingStaticMaterial(material))
            val size = 142
            val pixels = bakeFloatingStaticHighlightPixels(
                widthPx = size.toFloat(),
                heightPx = size.toFloat(),
                cornerRadius = 71f,
                cornerWeight = 2f,
                density = 3f,
                material = material,
                contourGlowEnabled = true,
                isDarkGlass = dark,
            )
            assertEquals(0, (pixels[0] ushr 24) and 0xFF)
            assertEquals(0, (pixels[size * size - 1] ushr 24) and 0xFF)
            val topArcAlpha = (0 until 5).maxOf { y -> (pixels[y * size + 71] ushr 24) and 0xFF }
            assertTrue(topArcAlpha > 5, "Expected visible circular rim highlight (dark=$dark), got $topArcAlpha")
        }

        // 3. Disabled contour glow produces zero pixels.
        val empty = bakeFloatingStaticHighlightPixels(
            widthPx = 142f,
            heightPx = 142f,
            cornerRadius = 71f,
            cornerWeight = 2f,
            density = 3f,
            material = CouiTopAppBarButtonDefaults.material(dark = false, capsule = false),
            contourGlowEnabled = false,
            isDarkGlass = false,
        )
        assertTrue(empty.all { it == 0 })
    }

    @Test
    fun progressiveAppBarGaussianRecurrenceAndQuarterResolutionMatchHalfBaseline() {
        // 1. Exact 1-exp Gaussian recurrence matches exp(k^2 * inv2s2) within 1e-5 across all radii.
        var maxWeightErr = 0f
        for (rad10 in 5..170) {
            val rad = rad10 * 0.1f
            val sEff = rad * 0.5f + 0.5f
            val inv2s2 = -1f / (2f * sEff * sEff)
            val q = exp(inv2s2)
            val q2 = q * q
            var g = q
            var gStep = q * q2
            for (j in 0 until 9) {
                val a = (2 * j + 1).toFloat()
                val b = a + 1f
                val waRef = exp(a * a * inv2s2)
                maxWeightErr = max(maxWeightErr, abs(g - waRef))
                g *= gStep
                gStep *= q2
                val wbRef = exp(b * b * inv2s2)
                maxWeightErr = max(maxWeightErr, abs(g - wbRef))
                g *= gStep
                gStep *= q2
            }
        }
        assertTrue(maxWeightErr < 1e-5f, "Gaussian recurrence drifted by $maxWeightErr")

        // 2. 0.25x progressive blur (steps 16, 24, 32) matches 0.5x baseline closely on both
        // natural card/photo gradients (<= 2.5/255 RMSE) and high-contrast fine text (<= 7.0/255).
        val compH = 370
        val cardScene = FloatArray(400) { y ->
            if ((y / 40) % 2 == 0) 0.15f else 0.90f
        }
        val textScene = FloatArray(400) { y ->
            when {
                y % 60 < 20 -> if (y % 8 < 3) 0.1f else 0.95f
                y % 60 < 40 -> 0.2f
                else -> 0.95f
            }
        }
        for ((label, scene, maxRmse) in listOf(
            Triple("card", cardScene, 2.5),
            Triple("text", textScene, 7.0),
        )) {
            val half = downsample2x(scene)
            val quarter = downsample2x(half)
            for (step in listOf(16, 24, 32)) {
                val maxSigma1x = 30f * 0.57735f * (step / 32f)
                val rHalf = simulateProgressive1D(scene, half, compH, ds = 2, impliedVar = 3.0265f, mwThresh = 2.70633f, maxSigma1x)
                val rQuarter = simulateProgressive1D(scene, quarter, compH, ds = 4, impliedVar = 3.9167f, mwThresh = 3.80f, maxSigma1x)
                var sumSq = 0.0
                for (y in 0 until compH) {
                    val diff = (rQuarter[y] - rHalf[y]) * 255.0
                    sumSq += diff * diff
                }
                val rmse = sqrt(sumSq / compH)
                assertTrue(
                    rmse <= maxRmse,
                    "0.25x vs 0.5x progressive blur ($label) RMSE=$rmse exceeded $maxRmse/255 at step=$step",
                )
                // Bottom-most row must fade smoothly back to sharp scene without a visible seam.
                assertTrue(abs(rQuarter[compH - 1] - scene[compH - 1]) * 255f <= 2f)
            }
        }
    }
}

private fun rrectUpperY(rr: RoundRect, x: Float): Float {
    val cx = (rr.left + rr.right) * 0.5f
    val hw = rr.width * 0.5f
    val hh = rr.height * 0.5f
    val rx = rr.topLeftCornerRadius.x
    val ry = rr.topLeftCornerRadius.y
    val dx = abs(x - cx)
    val straightHalfX = hw - rx
    if (dx <= straightHalfX) return hh
    if (dx >= hw) return 0f
    val u = (dx - straightHalfX) / rx
    return (hh - ry) + ry * sqrt((1f - u * u).coerceAtLeast(0f))
}

private fun segmentCapsuleSdf(x: Float, y: Float, hw: Float, r: Float): Float {
    val ax = abs(x)
    val ay = abs(y)
    val qx = ax - hw + r
    val qy = ay
    var d = min(max(qx, qy), 0f) + hypot(max(qx, 0f), max(qy, 0f)) - r
    if (hw > r) {
        val s = hw - ax
        val tail = min(1.5f, hw / r)
        val s0 = 0.2250555f * r
        val s1 = tail * r
        if (s > s0 && s < s1) {
            val u = (s - s0) / (s1 - s0)
            val u21u2 = u * u * (1f - u) * (1f - u)
            d += u21u2 * (0.003318f + u * (1.529298f - 1.888829f * u)) * r
        }
    }
    return d
}

private fun couiCapsuleSdf(x: Float, y: Float, hw: Float, hh: Float): Float {
    val qx = hypot(x, 1f)
    val qy = hypot(y, 1f)
    val r = hh
    val a = max(hw - r, 0f)
    val s = qx - a
    val hard = max(s, 0f)
    val k = r / 80f * 26.6f
    val soft = 0.5f * (s + sqrt(s * s + k * k))
    val wx = 1f - testSmoothstep(0f, max(r / 80f * 70f, 1e-3f), abs(s))
    val wy = testSmoothstep(r - max(r / 80f * 60f, 1e-3f), r, qy)
    return hypot(hard + (soft - hard) * (wx * wy).coerceIn(0f, 1f), qy) - r
}

private fun testSmoothstep(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun downsample2x(src: FloatArray): FloatArray = FloatArray((src.size + 1) / 2) { i ->
    val a = src[min(2 * i, src.lastIndex)]
    val b = src[min(2 * i + 1, src.lastIndex)]
    0.5f * (a + b)
}

private fun sampleLinear(arr: FloatArray, coord: Float): Float {
    val x = coord.coerceIn(0.5f, arr.size - 0.5f) - 0.5f
    val i0 = floor(x).toInt().coerceIn(0, arr.lastIndex)
    val i1 = min(i0 + 1, arr.lastIndex)
    val f = x - i0
    return arr[i0] * (1f - f) + arr[i1] * f
}

private fun simulateProgressive1D(
    sharp: FloatArray,
    src: FloatArray,
    compH: Int,
    ds: Int,
    impliedVar: Float,
    mwThresh: Float,
    maxSigma1x: Float,
): FloatArray {
    val n = src.size
    val projFull = 0.20f * compH / ds
    val projZero = compH.toFloat() / ds
    val outC = FloatArray(n)
    val outA = FloatArray(n)
    for (i in 0 until n) {
        val y = i + 0.5f
        val raw = ((y - projFull) / (projZero - projFull)).coerceIn(0f, 1f)
        val rs = raw * raw * (3f - 2f * raw)
        val s1 = maxSigma1x * (1f - if (rs > 0f) rs.pow(2f) else 0f)
        val mw = testSmoothstep(0f, mwThresh, s1)
        if (mw <= 0.001f) continue
        val resVar = max(s1 * s1 - impliedVar, 0f) / (ds * ds)
        val rad = max(2f * sqrt(resVar) - 1f, 0f)
        val c = if (rad <= 0.001f) {
            sampleLinear(src, y)
        } else {
            val sEff = rad * 0.5f + 0.5f
            val inv2s2 = -1f / (2f * sEff * sEff)
            val q = exp(inv2s2)
            val q2 = q * q
            var g = q
            var gStep = q * q2
            var sum = sampleLinear(src, y)
            var total = 1f
            for (j in 0 until 9) {
                val a = (2 * j + 1).toFloat()
                val ra = (rad - a + 1f).coerceIn(0f, 1f)
                if (ra <= 0f) break
                val b = a + 1f
                val wa = g * ra
                g *= gStep
                gStep *= q2
                val wb = g * (rad - b + 1f).coerceIn(0f, 1f)
                g *= gStep
                gStep *= q2
                val wsum = wa + wb
                val oy = (a * wa + b * wb) / wsum
                sum += (sampleLinear(src, y + oy) + sampleLinear(src, y - oy)) * wsum
                total += 2f * wsum
            }
            sum / max(total, 0.0001f)
        }
        outC[i] = c * mw
        outA[i] = mw
    }
    return FloatArray(compH) { y ->
        val coord = (y + 0.5f) / ds
        sampleLinear(outC, coord) + sharp[y] * (1f - sampleLinear(outA, coord))
    }
}
