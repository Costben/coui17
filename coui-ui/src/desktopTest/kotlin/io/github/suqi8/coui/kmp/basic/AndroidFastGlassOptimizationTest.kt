// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import io.github.suqi8.coui.kmp.kit.effect.CouiFloatingMaterial
import io.github.suqi8.coui.kmp.kit.effect.CouiFloatingStaticCompositeShader
import io.github.suqi8.coui.kmp.kit.effect.STATIC_FLOATING_MASK_PAD_PX
import io.github.suqi8.coui.kmp.kit.effect.bakeFloatingStaticMaskPixels
import io.github.suqi8.coui.kmp.kit.effect.floatingEdge
import io.github.suqi8.coui.kmp.kit.effect.floatingInnerGlow
import io.github.suqi8.coui.kmp.kit.effect.floatingShadowShapeContext
import io.github.suqi8.coui.kmp.kit.effect.floatingShapeContext
import io.github.suqi8.coui.kmp.kit.effect.floatingStaticEdgeScale
import io.github.suqi8.coui.kmp.kit.effect.floatingStaticFadeAlphaX
import io.github.suqi8.coui.kmp.kit.effect.floatingStaticMaskSize
import io.github.suqi8.coui.kmp.kit.segmentbutton.CouiSegmentedControlDefaults
import io.github.suqi8.coui.kmp.kit.topappbar.CouiTopAppBarButtonDefaults
import io.github.suqi8.coui.kmp.shader.RuntimeShader
import io.github.suqi8.coui.kmp.shader.isRuntimeShaderSupported
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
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
    fun staticFloatingCompositeShaderCompilesAndMaskLayoutIsOpaqueWithZeroBorder() {
        if (isRuntimeShaderSupported()) {
            // Compiles CouiFloatingStaticCompositeShader with Skia's real SkSL compiler.
            RuntimeShader(CouiFloatingStaticCompositeShader)
        }

        val wPx = 142f
        val hPx = 142f
        val (maskW, maskH) = floatingStaticMaskSize(wPx, hPx)
        assertEquals(142 + STATIC_FLOATING_MASK_PAD_PX * 2, maskW)
        assertEquals(142 + STATIC_FLOATING_MASK_PAD_PX * 2, maskH)

        val material = CouiTopAppBarButtonDefaults.material(dark = false, capsule = false)
        val pixels = bakeFloatingStaticMaskPixels(
            widthPx = wPx,
            heightPx = hPx,
            cornerRadius = 71f,
            cornerWeight = 2f,
            density = 3f,
            material = material,
            contourGlowEnabled = true,
        )
        // Every pixel must stay opaque (A = 0xFF) so Bitmap premultiplication never truncates R/G/B.
        assertTrue(pixels.all { (it ushr 24) and 0xFF == 0xFF })
        // Entire outer 1px border must have B (cover) == 0 so CLAMP never bleeds into extension margins.
        for (x in 0 until maskW) {
            assertEquals(0, pixels[x] and 0xFF)
            assertEquals(0, pixels[(maskH - 1) * maskW + x] and 0xFF)
        }
        for (y in 0 until maskH) {
            assertEquals(0, pixels[y * maskW] and 0xFF)
            assertEquals(0, pixels[y * maskW + (maskW - 1)] and 0xFF)
        }
        // Center interior has full cover (B = 255).
        assertEquals(255, pixels[(maskH / 2) * maskW + (maskW / 2)] and 0xFF)

        // Disabled contour glow zeroes R and G while preserving exact B coverage.
        val noGlow = bakeFloatingStaticMaskPixels(
            widthPx = wPx,
            heightPx = hPx,
            cornerRadius = 71f,
            cornerWeight = 2f,
            density = 3f,
            material = material,
            contourGlowEnabled = false,
        )
        assertTrue(noGlow.all { ((it ushr 24) and 0xFF == 0xFF) && ((it ushr 16) and 0xFF == 0) && ((it ushr 8) and 0xFF == 0) })
        assertEquals(255, noGlow[(maskH / 2) * maskW + (maskW / 2)] and 0xFF)
    }

    @Test
    fun staticFloatingMaskCompositeMatchesOriginalFloatingShaderWithinOneLsb() {
        val darkBackgrounds = listOf(
            "pureDark" to floatArrayOf(0.12f, 0.12f, 0.12f),
            "darkCard" to floatArrayOf(0.20f, 0.20f, 0.20f),
            "midGray" to floatArrayOf(0.35f, 0.35f, 0.35f),
            "brightCard" to floatArrayOf(0.55f, 0.55f, 0.55f),
            "sunset" to floatArrayOf(0.55f, 0.28f, 0.18f),
            "bluePhoto" to floatArrayOf(0.15f, 0.35f, 0.65f),
        )
        val lightBackgrounds = listOf(
            "white" to floatArrayOf(0.945f, 0.945f, 0.945f),
            "lightGray" to floatArrayOf(0.78f, 0.78f, 0.78f),
            "midPhoto" to floatArrayOf(0.50f, 0.50f, 0.50f),
            "darkPhoto" to floatArrayOf(0.25f, 0.25f, 0.25f),
            "warmPhoto" to floatArrayOf(0.80f, 0.45f, 0.30f),
        )

        data class SurfaceCase(
            val name: String,
            val wPx: Float,
            val hPx: Float,
            val cornerRadius: Float,
            val cornerWeight: Float,
            val dark: Boolean,
            val material: CouiFloatingMaterial,
            val samplePoints: List<Pair<Int, Int>>,
        )

        val cases = listOf(
            SurfaceCase(
                name = "SegmentedControl-light",
                wPx = 645f,
                hPx = 142f,
                cornerRadius = 71f,
                cornerWeight = 1f,
                dark = false,
                material = CouiSegmentedControlDefaults.material(dark = false),
                samplePoints = listOf(20 to 30, 80 to 2, 160 to 1, 322 to 2, 322 to 71, 560 to 140, 625 to 110),
            ),
            SurfaceCase(
                name = "SegmentedControl-dark",
                wPx = 645f,
                hPx = 142f,
                cornerRadius = 71f,
                cornerWeight = 1f,
                dark = true,
                material = CouiSegmentedControlDefaults.material(dark = true),
                samplePoints = listOf(20 to 30, 80 to 2, 160 to 1, 322 to 2, 322 to 71, 560 to 140, 625 to 110),
            ),
            SurfaceCase(
                name = "TopAppBarButton-light",
                wPx = 142f,
                hPx = 142f,
                cornerRadius = 71f,
                cornerWeight = 2f,
                dark = false,
                material = CouiTopAppBarButtonDefaults.material(dark = false, capsule = false, search = false),
                samplePoints = listOf(22 to 22, 71 to 2, 120 to 22, 71 to 71, 22 to 120, 71 to 140, 120 to 120),
            ),
            SurfaceCase(
                name = "TopAppBarButton-dark",
                wPx = 142f,
                hPx = 142f,
                cornerRadius = 71f,
                cornerWeight = 2f,
                dark = true,
                material = CouiTopAppBarButtonDefaults.material(dark = true, capsule = false, search = false),
                samplePoints = listOf(22 to 22, 71 to 2, 120 to 22, 71 to 71, 22 to 120, 71 to 140, 120 to 120),
            ),
            SurfaceCase(
                name = "SearchCircle-light",
                wPx = 142f,
                hPx = 142f,
                cornerRadius = 71f,
                cornerWeight = 1f,
                dark = false,
                material = CouiTopAppBarButtonDefaults.material(dark = false, capsule = false, search = true),
                samplePoints = listOf(22 to 22, 71 to 2, 120 to 22, 71 to 71, 120 to 120),
            ),
            SurfaceCase(
                name = "TintedButton-dark",
                wPx = 142f,
                hPx = 142f,
                cornerRadius = 71f,
                cornerWeight = 2f,
                dark = true,
                material = CouiTopAppBarButtonDefaults.material(dark = true, capsule = false).copy(
                    lightColor = Color(0xFFFFE0B2),
                    themeTint = Color(0x334080FF),
                ),
                samplePoints = listOf(22 to 22, 71 to 2, 71 to 71, 120 to 120),
            ),
        )

        val density = 3f
        val pad = STATIC_FLOATING_MASK_PAD_PX
        for (c in cases) {
            val (maskW, _) = floatingStaticMaskSize(c.wPx, c.hPx)
            val maskPixels = bakeFloatingStaticMaskPixels(
                widthPx = c.wPx,
                heightPx = c.hPx,
                cornerRadius = c.cornerRadius,
                cornerWeight = c.cornerWeight,
                density = density,
                material = c.material,
                contourGlowEnabled = true,
            )
            val fadeAlphaX = floatingStaticFadeAlphaX(c.material, contourGlowEnabled = true)
            val edgeScale = floatingStaticEdgeScale(c.material, contourGlowEnabled = true)
            val bgs = if (c.dark) darkBackgrounds else lightBackgrounds
            var lightWhitePeak = 0

            for ((bgName, rawRgb) in bgs) {
                for ((x, y) in c.samplePoints) {
                    val refRgb = evalExactFloatingShaderPixel(
                        x = x,
                        y = y,
                        wPx = c.wPx,
                        hPx = c.hPx,
                        cornerRadius = c.cornerRadius,
                        cornerWeight = c.cornerWeight,
                        density = density,
                        material = c.material,
                        rawRgb = rawRgb,
                    )
                    val packed = maskPixels[(y + pad) * maskW + (x + pad)]
                    val staticRgb = evalStaticCompositePixel(
                        packedMask = packed,
                        fadeAlphaX = fadeAlphaX,
                        edgeScale = edgeScale,
                        material = c.material,
                        rawRgb = rawRgb,
                    )
                    for (ch in 0 until 3) {
                        val refByte = (refRgb[ch] * 255f).roundToInt().coerceIn(0, 255)
                        val staticByte = (staticRgb[ch] * 255f).roundToInt().coerceIn(0, 255)
                        val diff = abs(staticByte - refByte)
                        assertTrue(
                            diff <= 1,
                            "${c.name} bg=$bgName ($x,$y) ch=$ch: static=$staticByte ref=$refByte (diff=$diff > 1/255)",
                        )
                    }
                    if (!c.dark && bgName == "white") {
                        val peak = (staticRgb.max() * 255f).roundToInt().coerceIn(0, 255)
                        if (peak > lightWhitePeak) lightWhitePeak = peak
                    }
                }
            }

            // Light-mode 0.945 background rim highlight must saturate cleanly to pure white (255).
            if (!c.dark) {
                assertEquals(
                    255,
                    lightWhitePeak,
                    "${c.name} on light white (0.945) background failed to reach 255 rim peak (got $lightWhitePeak)",
                )
            }
        }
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

private fun testLuminosity(src: FloatArray, dst: FloatArray): FloatArray {
    val dstLum = dst[0] * 0.3f + dst[1] * 0.59f + dst[2] * 0.11f
    val srcLum = src[0] * 0.3f + src[1] * 0.59f + src[2] * 0.11f
    val d = srcLum - dstLum
    val c0 = dst[0] + d
    val c1 = dst[1] + d
    val c2 = dst[2] + d
    val minC = min(min(c0, c1), c2)
    val maxC = max(max(c0, c1), c2)
    return when {
        minC < 0f -> floatArrayOf(
            srcLum + (c0 - srcLum) * srcLum / (srcLum - minC),
            srcLum + (c1 - srcLum) * srcLum / (srcLum - minC),
            srcLum + (c2 - srcLum) * srcLum / (srcLum - minC),
        )

        maxC > 1f -> floatArrayOf(
            srcLum + (c0 - srcLum) * (1f - srcLum) / (maxC - srcLum),
            srcLum + (c1 - srcLum) * (1f - srcLum) / (maxC - srcLum),
            srcLum + (c2 - srcLum) * (1f - srcLum) / (maxC - srcLum),
        )

        else -> floatArrayOf(c0, c1, c2)
    }
}

private fun evalCouiEdgeColor(rawRgb: FloatArray, lightColor: Color): FloatArray {
    val gray = ((rawRgb[0] * 0.2126f + rawRgb[1] * 0.7152f + rawRgb[2] * 0.0722f) * 1.2f).coerceIn(0f, 1f)
    var edgeImprove = 1f - gray
    edgeImprove *= edgeImprove
    edgeImprove *= edgeImprove
    edgeImprove *= 0.1f
    val light = floatArrayOf(lightColor.red, lightColor.green, lightColor.blue)
    return FloatArray(3) { ch ->
        val c = (rawRgb[ch] + edgeImprove).coerceIn(0f, 1f)
        if (light[ch] > 0.5f) {
            2f * c * light[ch]
        } else {
            1f - 2f * (1f - c) * (1f - light[ch])
        }
    }
}

private fun evalFloatingSdf(px: Float, py: Float, ctx: FloatArray, offset: Int): Float {
    val halfX = ctx[offset]
    val halfY = ctx[offset + 1]
    val weight = ctx[offset + 2]
    val r = ctx[offset + 3]
    fun sdRR(n: Float): Float {
        val qx = abs(px) - halfX + r
        val qy = abs(py) - halfY + r
        if (qx > 0f && qy > 0f) {
            val dCorner = if (n < 2.000001f) {
                hypot(qx, qy)
            } else {
                val m = max(qx, qy)
                if (m < 1e-8f) {
                    0f
                } else {
                    val ux = (qx / m).coerceAtLeast(1e-8f)
                    val uy = (qy / m).coerceAtLeast(1e-8f)
                    m * (ux.pow(n) + uy.pow(n)).coerceAtLeast(1e-6f).pow(1f / n)
                }
            }
            return dCorner - r
        }
        return max(qx, qy) - r
    }
    fun sdCap(): Float {
        val isVert = ctx[offset + 4] > 0.5f
        val plx = if (isVert) py else px
        val ply = if (isVert) px else py
        val qx = hypot(plx, 1f)
        val qy = hypot(ply, 1f)
        val rc = ctx[offset + 6]
        val a = ctx[offset + 7]
        val kMaxEff = ctx[offset + 8]
        val xBandEff = ctx[offset + 9]
        val yBandEff = ctx[offset + 10]
        val s = qx - a
        val xHard = max(s, 0f)
        val xSoft = if (kMaxEff > 0f) 0.5f * (s + sqrt(s * s + kMaxEff * kMaxEff)) else xHard
        val wx = 1f - testSmoothstep(0f, max(xBandEff, 1e-3f), abs(s))
        val wy = testSmoothstep(rc - max(yBandEff, 1e-3f), rc, qy)
        val w = (wx * wy).coerceIn(0f, 1f)
        return hypot(xHard + (xSoft - xHard) * w, qy) - rc
    }
    return if (weight < 2f) {
        if (weight > 1.005f) {
            val t = testSmoothstep(2f, 1f, weight)
            val dG2 = sdRR(2f)
            dG2 + (sdCap() - dG2) * t
        } else {
            sdCap()
        }
    } else {
        sdRR(weight)
    }
}

private fun evalExactFloatingShaderPixel(
    x: Int,
    y: Int,
    wPx: Float,
    hPx: Float,
    cornerRadius: Float,
    cornerWeight: Float,
    density: Float,
    material: CouiFloatingMaterial,
    rawRgb: FloatArray,
): FloatArray {
    val halfW = wPx * 0.5f
    val halfH = hPx * 0.5f
    val clampedCorner = cornerRadius.coerceIn(0f, min(halfW, halfH))
    val ball = floatArrayOf(halfW, halfH, halfW, halfH, clampedCorner, cornerWeight, 1f, 1f)
    val baseCtx = floatingShapeContext(halfW, halfH, cornerWeight, clampedCorner)
    val glow = floatingInnerGlow(ball, material.innerGlowAlpha, material.strokeType, material.innerGlowScale)
    val shadowCtx = floatingShadowShapeContext(ball, glow)
    val edge = floatingEdge(ball, material.edgeWidthDp * density, material.edgeAlpha, material.strokeType)

    val px = (x + 0.5f) - halfW
    val py = halfH - (y + 0.5f)
    val sdf = evalFloatingSdf(px, py, baseCtx, 0)
    val cover = if (sdf >= 2f) {
        0f
    } else if (sdf <= -2f) {
        1f
    } else {
        val transitionPixels = if (cornerWeight < 2f) baseCtx[11] else 4f
        val cornerZone = if (cornerWeight < 2f) {
            val isVert = baseCtx[4] > 0.5f
            val plx = if (isVert) py else px
            val zoneCap = abs(plx) - baseCtx[7]
            if (cornerWeight > 1.005f) {
                val t = testSmoothstep(2f, 1f, cornerWeight)
                val zoneG2 = min(abs(px) - halfW + clampedCorner, abs(py) - halfH + clampedCorner)
                zoneG2 + (zoneCap - zoneG2) * t
            } else {
                zoneCap
            }
        } else {
            min(abs(px) - halfW + clampedCorner, abs(py) - halfH + clampedCorner)
        }
        val aaFactor = testSmoothstep(-transitionPixels - 2f, -transitionPixels * 0.2f, cornerZone)
        val fw = abs(evalFloatingSdf(px + 0.5f, py, baseCtx, 0) - evalFloatingSdf(px - 0.5f, py, baseCtx, 0)) +
            abs(evalFloatingSdf(px, py + 0.5f, baseCtx, 0) - evalFloatingSdf(px, py - 0.5f, baseCtx, 0))
        val aa = max(1e-6f, 1e-6f + (fw - 1e-6f) * aaFactor)
        1f - testSmoothstep(-aa, aa, sdf)
    }
    if (cover <= 1e-6f) return floatArrayOf(0f, 0f, 0f)
    val out = rawRgb.copyOf()

    // Exact blendShadowColor
    val gray = ((out[0] * 0.2126f + out[1] * 0.7152f + out[2] * 0.0722f - 0.6f) * 1.6f).coerceIn(0f, 1f)
    val fadeAlphaX = glow[3] * (1f - gray) * (1f - gray)
    if (fadeAlphaX > 1e-6f) {
        val fadeLine = -glow[6]
        val posNewX = px - glow[7]
        val posNewY = py - glow[8]
        if (cornerWeight < 2f || abs(posNewX) > glow[24] || abs(posNewY) > glow[25]) {
            val fadeSdf = evalFloatingSdf(posNewX, posNewY, shadowCtx, 0)
            var alpha = testSmoothstep(fadeLine, 0f, fadeSdf) * testSmoothstep(fadeLine, 0f, sdf)
            if (glow[12] > 1e-6f) {
                val p = if (alpha > 0f) alpha.pow(glow[11]) else 0f
                alpha = p * glow[12] + (1f - glow[12]) * alpha
            }
            val fadeAlpha = alpha * fadeAlphaX
            val light = floatArrayOf(material.lightColor.red, material.lightColor.green, material.lightColor.blue)
            for (ch in 0 until 3) {
                val fadeC = light[ch] + out[ch]
                out[ch] = (out[ch] + (fadeC - out[ch]) * fadeAlpha).coerceIn(0f, 1f)
            }
        }
    }

    // Exact blendEdge + unclamped couiEdgeColor
    if ((edge[7] > 1e-6f || edge[8] > 1e-6f) && sdf >= -edge[27]) {
        val len2 = px * px + py * py
        if (len2 >= 1e-6f) {
            val invLen = 1f / sqrt(len2)
            val dirX = px * invLen
            val dirY = py * invLen
            val adx = abs(dirX)
            val ady = abs(dirY)
            val posNX = min(adx * halfH / max(0.001f, ady), halfW) * sign(dirX)
            val posNY = min(ady * halfW / max(0.001f, adx), halfH) * sign(dirY)
            val flag = edge[19] * (edge[24] * posNX + edge[25] * posNY)
            val disPos = abs(posNX - halfW) + abs(posNY - halfH)
            var distNear = if (flag >= 0f) abs(edge[18] - disPos) else edge[18] + disPos
            distNear = min(edge[26] - distNear, distNear)
            var nearA = edge[7] * testSmoothstep(edge[20], edge[21], distNear)
            var farA = edge[8] * testSmoothstep(edge[22], edge[23], edge[16] - distNear)
            var nearSdf = testSmoothstep(-edge[4], -edge[3], sdf)
            var farSdf = testSmoothstep(-edge[6], -edge[5], sdf)
            if (edge[15] > 1e-6f) {
                val np = if (nearSdf > 0f) nearSdf.pow(edge[14]) else 0f
                val fp = if (farSdf > 0f) farSdf.pow(edge[14]) else 0f
                nearSdf = np * edge[15] + (1f - edge[15]) * nearSdf
                farSdf = fp * edge[15] + (1f - edge[15]) * farSdf
            }
            nearA *= nearSdf
            farA *= farSdf
            val lineAlpha = (nearA + farA).coerceIn(0f, 1f)
            val ec = evalCouiEdgeColor(rawRgb, material.lightColor)
            for (ch in 0 until 3) {
                out[ch] = out[ch] + (ec[ch] - out[ch]) * lineAlpha
            }
        }
    }

    for (ch in 0 until 3) out[ch] = out[ch].coerceIn(0f, 1f)
    if (material.themeTint.alpha > 0f) {
        val tint = floatArrayOf(material.themeTint.red, material.themeTint.green, material.themeTint.blue)
        val lum = testLuminosity(out, tint)
        for (ch in 0 until 3) {
            out[ch] = out[ch] + (lum[ch] - out[ch]) * material.themeTint.alpha
        }
    }
    for (ch in 0 until 3) out[ch] = (out[ch] * cover).coerceIn(0f, cover)
    return out
}

private fun evalStaticCompositePixel(
    packedMask: Int,
    fadeAlphaX: Float,
    edgeScale: Float,
    material: CouiFloatingMaterial,
    rawRgb: FloatArray,
): FloatArray {
    val maskR = ((packedMask ushr 16) and 0xFF) / 255f
    val maskG = ((packedMask ushr 8) and 0xFF) / 255f
    val cover = (packedMask and 0xFF) / 255f
    if (cover <= 1e-6f) return floatArrayOf(0f, 0f, 0f)

    val out = rawRgb.copyOf()
    var fadeAlpha = maskR * fadeAlphaX
    if (fadeAlpha > 1e-6f) {
        val gray = ((out[0] * 0.2126f + out[1] * 0.7152f + out[2] * 0.0722f - 0.6f) * 1.6f).coerceIn(0f, 1f)
        fadeAlpha *= (1f - gray) * (1f - gray)
        if (fadeAlpha > 1e-6f) {
            val light = floatArrayOf(material.lightColor.red, material.lightColor.green, material.lightColor.blue)
            for (ch in 0 until 3) {
                val fadeC = light[ch] + out[ch]
                out[ch] = (out[ch] + (fadeC - out[ch]) * fadeAlpha).coerceIn(0f, 1f)
            }
        }
    }
    val lineAlpha = (maskG * edgeScale).coerceIn(0f, 1f)
    if (lineAlpha > 1e-6f) {
        val ec = evalCouiEdgeColor(rawRgb, material.lightColor)
        for (ch in 0 until 3) {
            out[ch] = out[ch] + (ec[ch] - out[ch]) * lineAlpha
        }
    }
    for (ch in 0 until 3) out[ch] = out[ch].coerceIn(0f, 1f)
    if (material.themeTint.alpha > 0f) {
        val tint = floatArrayOf(material.themeTint.red, material.themeTint.green, material.themeTint.blue)
        val lum = testLuminosity(out, tint)
        for (ch in 0 until 3) {
            out[ch] = out[ch] + (lum[ch] - out[ch]) * material.themeTint.alpha
        }
    }
    for (ch in 0 until 3) out[ch] = (out[ch] * cover).coerceIn(0f, cover)
    return out
}
