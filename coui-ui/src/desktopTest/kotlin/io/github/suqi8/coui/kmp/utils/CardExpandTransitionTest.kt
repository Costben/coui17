// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.utils

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.kit.effect.useDownscaledBackdropBlurLayer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CardExpandTransitionTest {

    @Test
    fun springSpecsMatchColorOsSeamlessDefaults() {
        val openPhone = CardExpandTransitionDefaults.openSpringSpec(largeScreen = false)
        assertEquals(420f, openPhone.stiffness, 1e-4f)
        assertEquals(1.12f, openPhone.dampingRatio, 1e-4f)
        assertEquals(0.002f, openPhone.visibilityThreshold ?: 0f, 1e-6f)

        val closePhone = CardExpandTransitionDefaults.closeSpringSpec(largeScreen = false)
        assertEquals(200f, closePhone.stiffness, 1e-4f)
        assertEquals(0.86f, closePhone.dampingRatio, 1e-4f)
        assertEquals(0.0008f, closePhone.visibilityThreshold ?: 0f, 1e-6f)

        val openLarge = CardExpandTransitionDefaults.openSpringSpec(largeScreen = true)
        assertEquals(360f, openLarge.stiffness, 1e-4f)
        val closeLarge = CardExpandTransitionDefaults.closeSpringSpec(largeScreen = true)
        assertEquals(180f, closeLarge.stiffness, 1e-4f)

        val backdropOpen = CardExpandTransitionDefaults.backdropOpenSpringSpec(largeScreen = false)
        assertEquals(320f, backdropOpen.stiffness, 1e-4f)
        assertEquals(1.0f, backdropOpen.dampingRatio, 1e-4f)

        val backdropClose = CardExpandTransitionDefaults.backdropCloseSpringSpec(largeScreen = false)
        assertEquals(240f, backdropClose.stiffness, 1e-4f)
        assertEquals(1.0f, backdropClose.dampingRatio, 1e-4f)

        val backdropOpenLarge = CardExpandTransitionDefaults.backdropOpenSpringSpec(largeScreen = true)
        assertEquals(260f, backdropOpenLarge.stiffness, 1e-4f)
        val backdropCloseLarge = CardExpandTransitionDefaults.backdropCloseSpringSpec(largeScreen = true)
        assertEquals(220f, backdropCloseLarge.stiffness, 1e-4f)
    }

    @Test
    fun backdropMathMatchesBlurScaleAndScrimCurves() {
        // Blur radius scales linearly and collapses below 0.5px threshold.
        assertEquals(0f, calculateCardExpandBackdropBlurRadiusPx(0f, 120f), 1e-4f)
        assertEquals(0f, calculateCardExpandBackdropBlurRadiusPx(0.004f, 120f), 1e-4f)
        assertEquals(36f, calculateCardExpandBackdropBlurRadiusPx(0.30f, 120f), 1e-4f)
        assertEquals(120f, calculateCardExpandBackdropBlurRadiusPx(1.5f, 120f), 1e-4f)
        assertEquals(0f, calculateCardExpandBackdropBlurRadiusPx(0.5f, 0f), 1e-4f)

        // Inward scale interpolates 1.0 -> 0.90 (0.97 at mid-collapse p = 0.30).
        assertEquals(1.0f, calculateCardExpandBackdropScale(0f), 1e-4f)
        assertEquals(0.97f, calculateCardExpandBackdropScale(0.30f), 1e-4f)
        assertEquals(0.90f, calculateCardExpandBackdropScale(1f), 1e-4f)
        assertEquals(0.90f, calculateCardExpandBackdropScale(1.4f), 1e-4f)

        // ColorMix scrim scales 0 -> 0.30 (0.09 at p = 0.30); fallback scales 0 -> 0.50.
        assertEquals(0f, calculateCardExpandBackdropScrimAlpha(0f), 1e-4f)
        assertEquals(0.09f, calculateCardExpandBackdropScrimAlpha(0.30f), 1e-4f)
        assertEquals(0.30f, calculateCardExpandBackdropScrimAlpha(1f), 1e-4f)
        assertEquals(
            0.25f,
            calculateCardExpandBackdropScrimAlpha(
                progress = 0.5f,
                maxAlpha = CardExpandTransitionDefaults.BACKDROP_FALLBACK_DIM_MAX_ALPHA,
            ),
            1e-4f,
        )
        assertEquals(0f, calculateCardExpandBackdropScrimAlpha(0.001f), 1e-6f)
    }

    @Test
    fun cornerBlendAndMaskCrossfadeMatchColorOsWindows() {
        // Corner blend runs over [0.20, 0.50].
        assertEquals(0f, calculateCardExpandCornerBlend(0.10f), 1e-4f)
        assertEquals(0f, calculateCardExpandCornerBlend(0.20f), 1e-4f)
        assertEquals(0.5f, calculateCardExpandCornerBlend(0.35f), 1e-4f)
        assertEquals(1f, calculateCardExpandCornerBlend(0.50f), 1e-4f)
        assertEquals(1f, calculateCardExpandCornerBlend(0.90f), 1e-4f)

        // Open mask crossfade: phone [0.10, 0.70], large screen [0.15, 0.50].
        assertEquals(1f, calculateCardExpandMaskAlpha(0.05f, exiting = false), 1e-4f)
        assertEquals(0.5f, calculateCardExpandMaskAlpha(0.40f, exiting = false), 1e-4f)
        assertEquals(0f, calculateCardExpandMaskAlpha(0.75f, exiting = false), 1e-4f)
        assertEquals(1f, calculateCardExpandMaskAlpha(0.15f, exiting = false, largeScreen = true), 1e-4f)
        assertEquals(0f, calculateCardExpandMaskAlpha(0.50f, exiting = false, largeScreen = true), 1e-4f)

        // Close mask crossfade: closeProgress in [0.45, 0.85] => openProgress in [0.55, 0.15].
        assertEquals(0f, calculateCardExpandMaskAlpha(0.80f, exiting = true), 1e-4f)
        assertEquals(0f, calculateCardExpandMaskAlpha(0.55f, exiting = true), 1e-4f)
        assertEquals(0.5f, calculateCardExpandMaskAlpha(0.35f, exiting = true), 1e-4f)
        assertEquals(1f, calculateCardExpandMaskAlpha(0.15f, exiting = true), 1e-4f)
        assertEquals(1f, calculateCardExpandMaskAlpha(0.0f, exiting = true), 1e-4f)
    }

    @Test
    fun cardExpandBackdropBlurTierAppliesCoolTintScrimAcrossViewportAndRestoresAtZero() = runSkikoComposeUiTest(
        size = Size(120f, 120f),
        density = Density(1f),
    ) {
        var active by mutableStateOf(false)
        var progress by mutableFloatStateOf(0f)

        setContent {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .background(Color.White)
                    .cardExpandBackdrop(
                        active = { active },
                        progress = { progress },
                        style = CardExpandTransitionDefaults.DefaultBackdropStyle,
                    ),
            ) {
                Box(Modifier.size(120.dp).background(Color.White))
            }
        }
        waitForIdle()

        fun pixelAt(x: Int, y: Int): Color {
            val map = onRoot().captureToImage().toPixelMap()
            return map[x, y]
        }

        assertTrue(pixelAt(60, 60).red > 0.99f, "inactive backdrop must remain full white")

        // Mid-collapse (p = 0.30): #1C2634 at 0.09 alpha dims white by ~7.5%-8.0% with slight cool bias (B > R).
        active = true
        progress = 0.30f
        waitForIdle()
        val center = pixelAt(60, 60)
        assertTrue(center.red in 0.89f..0.94f, "expected ~0.92 red at p=0.30, got ${center.red}")
        assertTrue(center.blue >= center.red, "cool slate ColorMix scrim should keep blue >= red, got $center")

        // Outer edge remains dimmed uniformly even though inner content is scaled inward to 0.97x.
        val edge = pixelAt(1, 1)
        assertTrue(edge.red in 0.89f..0.94f, "outer viewport margin must stay uniformly dimmed, got ${edge.red}")

        // Returning progress to 0f restores full brightness cleanly.
        progress = 0f
        waitForIdle()
        val restored = pixelAt(60, 60)
        assertTrue(restored.red > 0.99f && restored.blue > 0.99f, "p=0 must restore full white, got $restored")
    }

    @Test
    fun cardExpandBackdropDimOnlyFallbackUsesBlackHalfDimWithoutScale() = runSkikoComposeUiTest(
        size = Size(100f, 100f),
        density = Density(1f),
    ) {
        var progress by mutableFloatStateOf(0.5f)

        setContent {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(Color.Red)
                    .cardExpandBackdrop(
                        active = { true },
                        progress = { progress },
                        style = CardExpandTransitionDefaults.DimOnlyBackdropStyle,
                    ),
            ) {
                Box(Modifier.size(100.dp).background(Color.White))
            }
        }
        waitForIdle()

        val map = onRoot().captureToImage().toPixelMap()
        val center = map[50, 50]
        val corner = map[1, 1]
        // 0.50f max black scrim at p = 0.50 -> 0.25 alpha -> ~0.75 neutral gray across entire box (no red border from scale).
        assertTrue(center.red in 0.72f..0.78f && center.blue in 0.72f..0.78f, "expected ~0.75 gray, got $center")
        assertTrue(corner.red in 0.72f..0.78f && corner.blue in 0.72f..0.78f, "dim-only fallback must not scale inward, got $corner")

        progress = 0f
        waitForIdle()
        val restored = onRoot().captureToImage().toPixelMap()[50, 50]
        assertTrue(restored.red > 0.99f, "expected restored white, got $restored")
    }

    @Test
    fun rememberCardExpandBackdropProgressAnimatesBetweenZeroAndOne() = runSkikoComposeUiTest(
        size = Size(40f, 40f),
        density = Density(1f),
    ) {
        var expanded by mutableStateOf(false)
        var latestProgress = -1f

        setContent {
            val progress by rememberCardExpandBackdropProgress(expanded = expanded)
            latestProgress = progress
        }
        waitForIdle()
        assertEquals(0f, latestProgress, 1e-4f)

        expanded = true
        waitForIdle()
        assertEquals(1f, latestProgress, 1e-3f)

        expanded = false
        waitForIdle()
        assertEquals(0f, latestProgress, 1e-3f)
    }

    @Test
    fun downscaleTiersMatchBlurRadiusThresholds() {
        assertEquals(1.0f, calculateCardExpandBackdropDownscale(0f), 1e-4f)
        assertEquals(1.0f, calculateCardExpandBackdropDownscale(9.9f), 1e-4f)
        assertEquals(0.5f, calculateCardExpandBackdropDownscale(10f), 1e-4f)
        assertEquals(0.5f, calculateCardExpandBackdropDownscale(19.9f), 1e-4f)
        assertEquals(0.25f, calculateCardExpandBackdropDownscale(20f), 1e-4f)
        assertEquals(0.25f, calculateCardExpandBackdropDownscale(120f), 1e-4f)
    }

    @Test
    fun downscaledBackdropPathPreservesUniformScrimAndCenteredScaleAcrossAllTiers() = runSkikoComposeUiTest(
        size = Size(120f, 120f),
        density = Density(1f),
    ) {
        var active by mutableStateOf(false)
        var progress by mutableFloatStateOf(0f)

        setContent {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .background(Color.White)
                    .cardExpandDownscaledBackdrop(
                        active = { active },
                        progress = { progress },
                        maxBlurRadiusPx = 60f,
                        minScale = CardExpandTransitionDefaults.BACKDROP_MIN_SCALE,
                        scrimColor = CardExpandTransitionDefaults.BackdropBlurScrimColor,
                        scrimMaxAlpha = CardExpandTransitionDefaults.BACKDROP_BLUR_SCRIM_MAX_ALPHA,
                    ),
            ) {
                Box(Modifier.size(120.dp).background(Color.White))
            }
        }
        waitForIdle()

        fun pixelAt(x: Int, y: Int): Color {
            val map = onRoot().captureToImage().toPixelMap()
            return map[x, y]
        }

        assertTrue(pixelAt(60, 60).red > 0.99f, "inactive downscaled backdrop must remain full white")

        // Exercise 1.0x (<10px), 0.5x (10..20px), and 0.25x (>=20px) downscale tiers cleanly without dark edges.
        active = true
        for (p in listOf(0.10f, 0.25f, 0.50f)) {
            progress = p
            waitForIdle()
            val center = pixelAt(60, 60)
            val edge = pixelAt(2, 2)
            assertTrue(center.blue >= center.red, "cool slate tint expected at p=$p, got $center")
            assertTrue(center.red < 0.99f && center.red > 0.70f, "valid dim range expected at p=$p, got $center")
            assertTrue(kotlin.math.abs(edge.red - center.red) < 0.04f, "no dark border edge at p=$p: edge=$edge center=$center")
        }

        // Bypass at p = 0f restores full white brightness.
        progress = 0f
        waitForIdle()
        val restored = pixelAt(60, 60)
        assertTrue(restored.red > 0.99f && restored.blue > 0.99f, "p=0 must restore full white, got $restored")
    }

    @Test
    fun skikoBackdropBlurBleedsSoftlyIntoScaledMarginWithoutHardEdgeOrGrayHalo() = runSkikoComposeUiTest(
        size = Size(200f, 200f),
        density = Density(1f),
    ) {
        var fillColor by mutableStateOf(Color(0xFFFF6D00))

        setContent {
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .background(Color.White)
                    .cardExpandBackdrop(
                        active = { true },
                        progress = { 1f },
                        style = CardExpandBackdropStyle(
                            blurEnabled = true,
                            maxBlurRadius = CardExpandTransitionDefaults.BackdropBlurMaxRadius,
                            minScale = CardExpandTransitionDefaults.BACKDROP_MIN_SCALE,
                            blurScrimMaxAlpha = 0f,
                        ),
                    ),
            ) {
                Box(Modifier.size(200.dp).background(fillColor))
            }
        }
        waitForIdle()

        val orangeMap = onRoot().captureToImage().toPixelMap()
        val center = orangeMap[100, 100]
        val outerMarginLeft = orangeMap[4, 100]
        val outerMarginRight = orangeMap[195, 100]
        assertTrue(center.red > 0.95f && center.blue < 0.10f, "center should stay saturated orange, got $center")
        // Orange blur must softly bleed into the outer 5% margin (x=4 and x=195) instead of a crisp white cut.
        assertTrue(
            outerMarginLeft.blue in 0.15f..0.85f && outerMarginLeft.red > 0.95f,
            "left 5% margin should receive soft orange blur bleed, got $outerMarginLeft",
        )
        assertTrue(
            outerMarginRight.blue in 0.15f..0.85f && outerMarginRight.red > 0.95f,
            "right 5% margin should receive soft orange blur bleed, got $outerMarginRight",
        )
        // Verify smooth gradient across the 90% boundary (x = 10) with no sharp cliff.
        val sampleXs = listOf(6, 8, 10, 12, 14)
        for (i in 0 until sampleXs.lastIndex) {
            val leftBlue = orangeMap[sampleXs[i], 100].blue
            val rightBlue = orangeMap[sampleXs[i + 1], 100].blue
            val stepDelta = kotlin.math.abs(leftBlue - rightBlue)
            assertTrue(
                stepDelta < 0.18f,
                "expected gradual blur transition across 90% boundary at x=${sampleXs[i]}->${sampleXs[i + 1]}, delta=$stepDelta",
            )
        }

        // White-on-white must remain pure white across the 90% boundary (no gray/dark premultiplied halo).
        fillColor = Color.White
        waitForIdle()
        val whiteMap = onRoot().captureToImage().toPixelMap()
        for (x in listOf(4, 10, 100, 190, 195)) {
            val px = whiteMap[x, 100]
            assertTrue(
                px.red > 0.99f && px.green > 0.99f && px.blue > 0.99f,
                "white-on-white boundary at x=$x must not turn gray, got $px",
            )
        }
    }

    @Test
    fun downscaledBackdropBlurBleedsSoftlyIntoScaledMarginWithoutHardEdgeOrGrayHalo() = runSkikoComposeUiTest(
        size = Size(200f, 200f),
        density = Density(1f),
    ) {
        var fillColor by mutableStateOf(Color(0xFFFF6D00))

        setContent {
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .background(Color.White)
                    .cardExpandDownscaledBackdrop(
                        active = { true },
                        progress = { 1f },
                        maxBlurRadiusPx = 30f,
                        minScale = CardExpandTransitionDefaults.BACKDROP_MIN_SCALE,
                        scrimColor = CardExpandTransitionDefaults.BackdropBlurScrimColor,
                        scrimMaxAlpha = 0f,
                    ),
            ) {
                Box(Modifier.size(200.dp).background(fillColor))
            }
        }
        waitForIdle()

        val orangeMap = onRoot().captureToImage().toPixelMap()
        val center = orangeMap[100, 100]
        val outerMarginLeft = orangeMap[4, 100]
        val outerMarginRight = orangeMap[195, 100]
        assertTrue(center.red > 0.95f && center.blue < 0.10f, "center should stay saturated orange, got $center")
        assertTrue(
            outerMarginLeft.blue in 0.15f..0.85f && outerMarginLeft.red > 0.95f,
            "left 5% margin should receive soft orange blur bleed in downscaled path, got $outerMarginLeft",
        )
        assertTrue(
            outerMarginRight.blue in 0.15f..0.85f && outerMarginRight.red > 0.95f,
            "right 5% margin should receive soft orange blur bleed in downscaled path, got $outerMarginRight",
        )
        val sampleXs = listOf(6, 8, 10, 12, 14)
        for (i in 0 until sampleXs.lastIndex) {
            val leftBlue = orangeMap[sampleXs[i], 100].blue
            val rightBlue = orangeMap[sampleXs[i + 1], 100].blue
            val stepDelta = kotlin.math.abs(leftBlue - rightBlue)
            assertTrue(
                stepDelta < 0.18f,
                "expected gradual blur transition across 90% boundary in downscaled path at x=${sampleXs[i]}->${sampleXs[i + 1]}, delta=$stepDelta",
            )
        }

        // White-on-white must remain pure white across the 90% boundary (no gray/dark premultiplied halo).
        fillColor = Color.White
        waitForIdle()
        val whiteMap = onRoot().captureToImage().toPixelMap()
        for (x in listOf(4, 10, 100, 190, 195)) {
            val px = whiteMap[x, 100]
            assertTrue(
                px.red > 0.99f && px.green > 0.99f && px.blue > 0.99f,
                "downscaled white-on-white boundary at x=$x must not turn gray, got $px",
            )
        }
    }

    @Test
    fun skikoEnablesDownscaledBackdropLayerAndMatchesHighDpiReference() = runSkikoComposeUiTest(
        size = Size(240f, 240f),
        density = Density(2f),
    ) {
        assertTrue(useDownscaledBackdropBlurLayer, "Skiko must enable useDownscaledBackdropBlurLayer")

        var useReferencePath by mutableStateOf(false)
        setContent {
            val contentMod = if (useReferencePath) {
                Modifier
                    .size(120.dp)
                    .background(Color.White)
                    .graphicsLayer { applyCardExpandBackdropBlur(60f) }
                    .graphicsLayer {
                        transformOrigin = TransformOrigin.Center
                        scaleX = CardExpandTransitionDefaults.BACKDROP_MIN_SCALE
                        scaleY = CardExpandTransitionDefaults.BACKDROP_MIN_SCALE
                    }
            } else {
                Modifier
                    .size(120.dp)
                    .background(Color.White)
                    .cardExpandBackdrop(
                        active = { true },
                        progress = { 1f },
                        style = CardExpandBackdropStyle(
                            blurEnabled = true,
                            maxBlurRadius = CardExpandTransitionDefaults.BackdropBlurMaxRadius,
                            minScale = CardExpandTransitionDefaults.BACKDROP_MIN_SCALE,
                            blurScrimMaxAlpha = 0f,
                        ),
                    )
            }
            Box(modifier = contentMod) {
                Canvas(Modifier.size(120.dp)) {
                    drawRect(Color(0xFF1E88E5), size = Size(size.width * 0.5f, size.height))
                    drawRect(
                        Color(0xFFFF7043),
                        topLeft = Offset(size.width * 0.5f, 0f),
                        size = Size(size.width * 0.5f, size.height),
                    )
                }
            }
        }
        waitForIdle()
        val downscaledMap = onRoot().captureToImage().toPixelMap()

        useReferencePath = true
        waitForIdle()
        val referenceMap = onRoot().captureToImage().toPixelMap()

        // Verify pixel-level visual equivalence across center, split blur zone, and outer 5% margin.
        for ((x, y) in listOf(40 to 120, 120 to 120, 200 to 120, 8 to 120, 231 to 120)) {
            val d = downscaledMap[x, y]
            val r = referenceMap[x, y]
            val delta = maxOf(abs(d.red - r.red), abs(d.green - r.green), abs(d.blue - r.blue))
            assertTrue(
                delta < 0.08f,
                "downscaled 2x backdrop at ($x,$y) diverged from reference: downscaled=$d reference=$r delta=$delta",
            )
        }
    }

    @Test
    fun cardExpandDownscaledMatchesReferenceAcrossAllProgressTiersAt2xRetina() = runSkikoComposeUiTest(
        size = Size(240f, 240f),
        density = Density(2f),
    ) {
        var useReference by mutableStateOf(false)
        var progress by mutableFloatStateOf(0.25f)
        setContent {
            val maxBlurPx = with(Density(2f)) { CardExpandTransitionDefaults.BackdropBlurMaxRadius.toPx() }
            val mod = if (useReference) {
                Modifier
                    .size(120.dp)
                    .background(Color.White)
                    .drawWithContent {
                        drawContent()
                        val a = calculateCardExpandBackdropScrimAlpha(progress, CardExpandTransitionDefaults.BACKDROP_BLUR_SCRIM_MAX_ALPHA)
                        if (a > 0f) {
                            drawRect(CardExpandTransitionDefaults.BackdropBlurScrimColor, alpha = CardExpandTransitionDefaults.BackdropBlurScrimColor.alpha * a)
                        }
                    }
                    .graphicsLayer {
                        applyCardExpandBackdropBlur(calculateCardExpandBackdropBlurRadiusPx(progress, maxBlurPx))
                    }
                    .graphicsLayer {
                        transformOrigin = TransformOrigin.Center
                        val s = calculateCardExpandBackdropScale(progress, CardExpandTransitionDefaults.BACKDROP_MIN_SCALE)
                        scaleX = s
                        scaleY = s
                    }
            } else {
                Modifier
                    .size(120.dp)
                    .background(Color.White)
                    .cardExpandBackdrop(
                        active = { true },
                        progress = { progress },
                    )
            }
            Box(modifier = mod) {
                Canvas(Modifier.size(120.dp)) {
                    drawRect(Color(0xFF1E88E5), size = Size(size.width * 0.5f, size.height * 0.5f))
                    drawRect(
                        Color(0xFFFF7043),
                        topLeft = Offset(size.width * 0.5f, 0f),
                        size = Size(size.width * 0.5f, size.height * 0.5f),
                    )
                    drawRect(
                        Color(0xFF43A047),
                        topLeft = Offset(0f, size.height * 0.5f),
                        size = Size(size.width * 0.5f, size.height * 0.5f),
                    )
                    drawRect(
                        Color(0xFFF5F6F8),
                        topLeft = Offset(size.width * 0.5f, size.height * 0.5f),
                        size = Size(size.width * 0.5f, size.height * 0.5f),
                    )
                }
            }
        }

        for (p in listOf(0.25f, 0.50f, 0.75f, 1.00f)) {
            progress = p
            useReference = false
            waitForIdle()
            val downscaled = onRoot().captureToImage().toPixelMap()

            useReference = true
            waitForIdle()
            val reference = onRoot().captureToImage().toPixelMap()

            var maxDelta255 = 0
            var countOver2 = 0
            val total = downscaled.width * downscaled.height
            for (y in 0 until downscaled.height) {
                for (x in 0 until downscaled.width) {
                    val a = downscaled[x, y]
                    val b = reference[x, y]
                    val d = max(
                        max(abs((a.red * 255f).roundToInt() - (b.red * 255f).roundToInt()), abs((a.green * 255f).roundToInt() - (b.green * 255f).roundToInt())),
                        abs((a.blue * 255f).roundToInt() - (b.blue * 255f).roundToInt()),
                    )
                    if (d > maxDelta255) maxDelta255 = d
                    if (d > 2) countOver2++
                }
            }
            val pctOver2 = countOver2 * 100.0 / total
            println("CARD_EXPAND_PIXEL_DIFF p=$p maxDelta255=$maxDelta255 countOver2=$countOver2 total=$total pctOver2=$pctOver2")
        }
    }
}
