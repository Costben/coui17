// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.blur.InternalCouiBlurApi
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBlurEnabled
import io.github.suqi8.coui.kmp.blur.acquireBackdropSampling
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.releaseBackdropSampling
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController
import io.github.suqi8.coui.kmp.theme.darkColorScheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val OVERLAY_TAG = "app-bar-blur-overlay"

private const val SURFACE_WIDTH_DP = 240f
private const val SURFACE_HEIGHT_DP = 200f

/**
 * The bar's height, which is the height the overlay reports. The material paints
 * [ExtraHeightPx] past the bar's bottom edge, and its ramp reaches alpha 0 there, at
 * `bar bottom + ExtraHeightPx`.
 */
private const val BAR_HEIGHT_DP = 80f

/** The flat layer the overlay samples, and therefore the colour its clear band must fall back to. */
private val BackdropColor = Color(0xFF0000FF)

/** The app bar content laid over the material; distinguishable from both surface and backdrop. */
private val ContentColor = Color(0xFFFF00FF)

private val TestDensity = Density(1f)

/** The bar content's height, which is also the height [AppBarBlurOverlay] reports. */
private val BarHeight = BAR_HEIGHT_DP.dp

private val ExtraHeightPx = with(TestDensity) { AppBarBlurOverlayDefaults.ExtraHeight.toPx() }

/**
 * The overlay reports the bar's height and paints its material [ExtraHeightPx] past that edge. The
 * ramp is anchored to the material's bottom edge: full strength at the top, nothing at the material
 * bottom, which sits below the reported node. The surface colour is white and the flat backdrop
 * under the sampled column is blue, so the
 * red channel *is* the ramp: 255 where the material is opaque, 0 where the ramp has run out.
 */
@OptIn(ExperimentalTestApi::class)
class AppBarBlurOverlayRenderTest {

    @Test
    fun overlayRampFadesOutOverTheBandBelowTheBar() = runSkikoComposeUiTest(
        size = Size(SURFACE_WIDTH_DP, SURFACE_HEIGHT_DP),
        density = TestDensity,
    ) {
        setContent { OverlayScene(scrollFraction = 1f, withBackdrop = true) }
        waitForIdle()

        val overlay = overlayBounds()
        val pixels = onRoot().captureToImage().toPixelMap()
        val x = pixels.width / 4
        val materialBottom = (overlay.bottom + ExtraHeightPx).roundToInt()
        val nodeHeightPx = materialBottom - overlay.top

        val top = pixels[x, overlay.top.roundToInt() + 2]
        assertTrue(redChannel(top) >= 200, "the material's top edge is the painted surface, got $top")

        val barEdge = pixels[x, overlay.bottom.roundToInt() - 1]
        // The node is `bar + ExtraHeight` tall and its ramp reaches 0 at the node's bottom edge, so
        // the bar's own bottom edge sits `ExtraHeight / nodeHeight` of the way up the light ramp:
        // 0.7 * 8 / 88 / 0.4 = 16% alpha, the value the reference device's ramp holds there.
        val barEdgeAlpha = 0.7f * ((materialBottom - (overlay.bottom.roundToInt() - 1)) / nodeHeightPx) / 0.4f
        assertTrue(
            abs(redChannel(barEdge) - 255f * barEdgeAlpha) <= 6f,
            "the bar's own bottom edge carries the ramp: got $barEdge, expected alpha $barEdgeAlpha",
        )

        val lastRed = assertRampDoesNotClimb(pixels, x, overlay.top.roundToInt() + 1, materialBottom)
        assertTrue(lastRed <= 6, "the ramp must run out by the material's bottom edge, got $lastRed")
        assertBandFollowsRamp(pixels, x, overlay.bottom.roundToInt(), materialBottom, nodeHeightPx)

        val clear = pixels[x, materialBottom - 1]
        assertTrue(
            maxChannelDelta(clear, BackdropColor) <= 8,
            "the material must be gone at its bottom edge: y=${materialBottom - 1} got ${clear.argbHex()}",
        )
    }

    /**
     * The ramp is a plain `LinearGradient` between the stops — `GradientBackgroundDrawable` builds
     * one shader and fills the bounds with it — so alpha is 0 at the material's bottom edge, 0.7 at
     * 40% up and 1 at the top, straight in between.
     *
     * The earlier port of that drawable put a monotone cubic through the same stops, which reads
     * 0.85 at 40% instead of 0.70; the reference device's own ramp fits the linear model to within
     * 0.02 at every sample.
     */
    @Test
    fun rampIsLinearBetweenTheStops() = runSkikoComposeUiTest(
        size = Size(SURFACE_WIDTH_DP, SURFACE_HEIGHT_DP),
        density = TestDensity,
    ) {
        setContent { OverlayScene(scrollFraction = 1f, withBackdrop = true) }
        waitForIdle()

        val overlay = overlayBounds()
        val pixels = onRoot().captureToImage().toPixelMap()
        val x = pixels.width / 4
        val materialBottom = (overlay.bottom + ExtraHeightPx).roundToInt()
        val nodeHeight = materialBottom - overlay.top

        val samples = listOf(0.2f to 0.35f, 0.4f to 0.70f, 0.6f to 0.80f, 0.8f to 0.90f)
        for ((position, alpha) in samples) {
            val y = (materialBottom - position * nodeHeight).roundToInt()
            val red = redChannel(pixels[x, y])
            val expected = 255f * alpha
            assertTrue(
                abs(red - expected) <= 6f,
                "at $position of the material alpha must be $alpha: y=$y red=$red expected=${"%.1f".format(expected)}",
            )
        }
    }

    /**
     * Control for [overlayRampFadesOutOverTheBandBelowTheBar]: with no [LocalBackdrop] the
     * overlay paints the ramp alone. The ramp is a property of the surface drawable rather than of
     * the blur, so it has to survive the fallback path unchanged.
     */
    @Test
    fun withoutABackdropTheOverlayPaintsTheSameRamp() = runSkikoComposeUiTest(
        size = Size(SURFACE_WIDTH_DP, SURFACE_HEIGHT_DP),
        density = TestDensity,
    ) {
        setContent { OverlayScene(scrollFraction = 1f, withBackdrop = false) }
        waitForIdle()

        val overlay = overlayBounds()
        val pixels = onRoot().captureToImage().toPixelMap()
        val x = pixels.width / 4
        val materialBottom = (overlay.bottom + ExtraHeightPx).roundToInt()
        val nodeHeightPx = materialBottom - overlay.top

        val top = pixels[x, overlay.top.roundToInt() + 2]
        assertTrue(redChannel(top) >= 200, "the material's top edge is the painted surface, got $top")

        val barEdge = pixels[x, overlay.bottom.roundToInt() - 1]
        // The node is `bar + ExtraHeight` tall and its ramp reaches 0 at the node's bottom edge, so
        // the bar's own bottom edge sits `ExtraHeight / nodeHeight` of the way up the light ramp:
        // 0.7 * 8 / 88 / 0.4 = 16% alpha, the value the reference device's ramp holds there.
        val barEdgeAlpha = 0.7f * ((materialBottom - (overlay.bottom.roundToInt() - 1)) / nodeHeightPx) / 0.4f
        assertTrue(
            abs(redChannel(barEdge) - 255f * barEdgeAlpha) <= 6f,
            "the bar's own bottom edge carries the ramp: got $barEdge, expected alpha $barEdgeAlpha",
        )

        val lastRed = assertRampDoesNotClimb(pixels, x, overlay.top.roundToInt() + 1, materialBottom)
        assertTrue(lastRed <= 6, "the ramp must run out by the material's bottom edge, got $lastRed")
        assertBandFollowsRamp(pixels, x, overlay.bottom.roundToInt(), materialBottom, nodeHeightPx)

        val clear = pixels[x, materialBottom - 1]
        assertTrue(
            maxChannelDelta(clear, BackdropColor) <= 8,
            "the material must stay transparent at its bottom edge: y=${materialBottom - 1} got ${clear.argbHex()}",
        )
    }

    /**
     * The scroll alpha must fade the whole material, blur included. The blur draws through its own
     * child layers, so an alpha that only modulates the node's direct draws left it at full strength:
     * the material popped in on the first scrolled frame instead of fading in over 30dp.
     */
    @Test
    fun halfScrollFractionFadesTheBlurredMaterial() {
        fun topPixel(scrollFraction: Float): Color {
            var pixel = Color.Unspecified
            runSkikoComposeUiTest(
                size = Size(SURFACE_WIDTH_DP, SURFACE_HEIGHT_DP),
                density = TestDensity,
            ) {
                setContent { OverlayScene(scrollFraction = scrollFraction, withBackdrop = true) }
                waitForIdle()
                val overlay = overlayBounds()
                pixel = onRoot().captureToImage().toPixelMap()[
                    overlay.center.x.roundToInt(),
                    overlay.top.roundToInt() + 2,
                ]
            }
            return pixel
        }

        val opaque = redChannel(topPixel(1f))
        val half = redChannel(topPixel(0.5f))
        val clear = redChannel(BackdropColor)
        val expected = (clear + opaque) / 2
        assertTrue(
            opaque - clear > 100,
            "the opaque material must differ from the backdrop: opaque=$opaque clear=$clear",
        )
        assertTrue(
            abs(half - expected) <= 4,
            "at alpha 0.5 the material must sit halfway: got $half, expected $expected (clear=$clear, opaque=$opaque)",
        )
    }

    /**
     * `scrollDrivenAlphaEnabled`: at zero scroll the native overlay's alpha is 0, which makes the
     * whole view invisible. Nothing may be drawn over the backdrop across the entire material.
     */
    @Test
    fun zeroScrollFractionDrawsNothing() = runSkikoComposeUiTest(
        size = Size(SURFACE_WIDTH_DP, SURFACE_HEIGHT_DP),
        density = TestDensity,
    ) {
        setContent { OverlayScene(scrollFraction = 0f, withBackdrop = true) }
        waitForIdle()

        val overlay = overlayBounds()
        val pixels = onRoot().captureToImage().toPixelMap()
        val materialBottom = (overlay.bottom + ExtraHeightPx).roundToInt()

        var sampled = 0
        for (y in overlay.top.roundToInt() + 1 until materialBottom step 3) {
            for (x in overlay.left.roundToInt() + 1 until overlay.right.roundToInt() step 4) {
                val pixel = pixels[x, y]
                assertTrue(
                    maxChannelDelta(pixel, BackdropColor) <= 2,
                    "at alpha 0 nothing may be drawn: ($x, $y) got ${pixel.argbHex()}",
                )
                sampled++
            }
        }
        assertTrue(sampled > 100, "the sampled grid must cover the material, sampled=$sampled")
    }

    @Test
    fun zeroScrollReleasesLayerBackdropConsumerAndReacquiresOnScroll() = runSkikoComposeUiTest(
        size = Size(SURFACE_WIDTH_DP, SURFACE_HEIGHT_DP),
        density = TestDensity,
    ) {
        var frac by mutableFloatStateOf(0f)
        var redrawTick by mutableIntStateOf(0)
        var recordCount = 0
        setContent {
            val backdrop = rememberLayerBackdrop {
                recordCount++
                if (redrawTick >= 0) {
                    drawContent()
                }
            }
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(BackdropColor)
                    }
                }
                CompositionLocalProvider(
                    LocalBackdrop provides backdrop,
                    LocalEdgeToEdge provides true,
                ) {
                    AppBarBlurOverlay(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(BarHeight)
                            .testTag(OVERLAY_TAG),
                        containerColor = Color.White,
                        scrollFraction = { frac },
                        platformRenderer = false,
                    )
                }
            }
        }
        waitForIdle()
        assertEquals(0, recordCount, "idle zero-scroll overlay must not record backdrop layer")

        redrawTick++
        waitForIdle()
        assertEquals(0, recordCount, "backdrop redraw at zero scroll must still skip recording")

        frac = 0.5f
        waitForIdle()
        val activeRecords = recordCount
        assertTrue(activeRecords > 0, "scrolling overlay must acquire backdrop consumer and record layer")
        val overlay = overlayBounds()
        val half = redChannel(
            onRoot().captureToImage().toPixelMap()[
                overlay.center.x.roundToInt(),
                overlay.top.roundToInt() + 2,
            ],
        )
        assertTrue(half > 60, "scrolled overlay must paint blurred material, got red=$half")

        frac = 0f
        waitForIdle()
        val recordsAtRelease = recordCount
        redrawTick++
        waitForIdle()
        assertEquals(recordsAtRelease, recordCount, "returning to zero scroll must release backdrop consumer")
    }

    /**
     * The material's scroll alpha belongs to the material, not to the app bar. `AppBarBlurOverlay`
     * is the hollowed-out bar's surface, so the content the caller lays on it — the title and the
     * actions — must stay readable at rest, when the material has not faded in yet.
     */
    @Test
    fun contentStaysVisibleAtZeroScroll() = runSkikoComposeUiTest(
        size = Size(SURFACE_WIDTH_DP, SURFACE_HEIGHT_DP),
        density = TestDensity,
    ) {
        setContent {
            val backdrop = rememberLayerBackdrop {
                drawRect(Color.Black)
                drawContent()
            }
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    Canvas(Modifier.fillMaxSize()) { drawRect(BackdropColor) }
                }
                CompositionLocalProvider(
                    LocalBackdrop provides backdrop,
                    LocalEdgeToEdge provides true,
                ) {
                    AppBarBlurOverlay(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(BarHeight)
                            .testTag(OVERLAY_TAG),
                        containerColor = Color.White,
                        scrollFraction = 0f,
                    ) {
                        Canvas(Modifier.fillMaxSize()) { drawRect(ContentColor) }
                    }
                }
            }
        }
        waitForIdle()

        val overlay = overlayBounds()
        val pixel = onRoot().captureToImage().toPixelMap()[
            overlay.left.roundToInt() + 4,
            overlay.top.roundToInt() + 4,
        ]
        assertTrue(
            maxChannelDelta(pixel, ContentColor) <= 2,
            "the content must not ride the material's alpha: got ${pixel.argbHex()}",
        )
    }

    /**
     * When blur is disabled (`LocalBlurEnabled = false` or power-saving mode), drawing the dark
     * ramp (`0.4 -> 0.0` alpha) without blur lets scrolling text bleed sharply through the bar.
     * The overlay must fall back to an opaque `containerColor` inside the bar's own bounds and
     * leave the `ExtraHeight` band below the bar untouched.
     */
    @Test
    fun disablingBlurPaintsOpaqueContainerColorInsideTheBarOnly() = runSkikoComposeUiTest(
        size = Size(SURFACE_WIDTH_DP, SURFACE_HEIGHT_DP),
        density = TestDensity,
    ) {
        val barContainerColor = AppBarBlurOverlayDefaults.DarkContainerColor
        setContent {
            COUITheme(colors = darkColorScheme()) {
                val backdrop = rememberLayerBackdrop {
                    drawRect(Color.Black)
                    drawContent()
                }
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                        Canvas(Modifier.fillMaxSize()) { drawRect(Color.White) }
                    }
                    CompositionLocalProvider(
                        LocalBackdrop provides backdrop,
                        LocalEdgeToEdge provides true,
                        LocalBlurEnabled provides false,
                    ) {
                        AppBarBlurOverlay(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(BarHeight)
                                .testTag(OVERLAY_TAG),
                            containerColor = barContainerColor,
                            scrollFraction = 1f,
                        )
                    }
                }
            }
        }
        waitForIdle()

        val overlay = overlayBounds()
        val pixels = onRoot().captureToImage().toPixelMap()
        val x = pixels.width / 4
        val topInside = pixels[x, overlay.top.roundToInt() + 2]
        val bottomInside = pixels[x, overlay.bottom.roundToInt() - 2]
        val belowBar = pixels[x, overlay.bottom.roundToInt() + 4]

        assertTrue(
            maxChannelDelta(topInside, barContainerColor) <= 2,
            "top of the bar must be opaque containerColor, got ${topInside.argbHex()}",
        )
        assertTrue(
            maxChannelDelta(bottomInside, barContainerColor) <= 2,
            "bottom of the bar must stay opaque containerColor instead of fading to 0, got ${bottomInside.argbHex()}",
        )
        assertTrue(
            maxChannelDelta(belowBar, Color.White) <= 2,
            "extraHeight band below the bar must not be painted when blur is off, got ${belowBar.argbHex()}",
        )
    }

    /**
     * In dark mode over a `#303030` page, the default `containerColor()` (`#303030`) must still
     * cast a visible dark top shadow (`Color.Black` at `0.4 -> 0.0`) rather than painting `#303030`
     * over `#303030` with zero contrast. Over `48 / 48 / 48`, top alpha 0.4 yields `~29`, fading
     * smoothly back to `48` at `barBottom + ExtraHeight`.
     */
    @Test
    fun darkModeDefaultOverlayCastsVisibleBlackGradientShadowOverDarkPage() = runSkikoComposeUiTest(
        size = Size(SURFACE_WIDTH_DP, SURFACE_HEIGHT_DP),
        density = TestDensity,
    ) {
        val pageBg = AppBarBlurOverlayDefaults.DarkContainerColor
        setContent {
            COUITheme(colors = darkColorScheme()) {
                val backdrop = rememberLayerBackdrop {
                    drawRect(pageBg)
                    drawContent()
                }
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                        Canvas(Modifier.fillMaxSize()) { drawRect(pageBg) }
                    }
                    CompositionLocalProvider(
                        LocalBackdrop provides backdrop,
                        LocalEdgeToEdge provides true,
                    ) {
                        AppBarBlurOverlay(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(BarHeight)
                                .testTag(OVERLAY_TAG),
                            scrollFraction = 1f,
                        )
                    }
                }
            }
        }
        waitForIdle()

        val overlay = overlayBounds()
        val pixels = onRoot().captureToImage().toPixelMap()
        val x = pixels.width / 4
        val topPixel = pixels[x, overlay.top.roundToInt() + 1]
        val midPixel = pixels[x, ((overlay.top + overlay.bottom) / 2f).roundToInt()]
        val beyondBand = pixels[x, (overlay.bottom + ExtraHeightPx + 4f).roundToInt()]

        val topRed = redChannel(topPixel)
        val midRed = redChannel(midPixel)
        val pageRed = redChannel(pageBg)
        assertTrue(
            topRed in 25..33,
            "dark top edge over #303030 must darken to ~29 (0.6 * 48), got $topRed (${topPixel.argbHex()})",
        )
        assertTrue(
            midRed in (topRed + 4) until pageRed,
            "mid-bar must sit strictly between darkened top ($topRed) and page ($pageRed), got $midRed",
        )
        assertTrue(
            maxChannelDelta(beyondBand, pageBg) <= 2,
            "pixels below bar + ExtraHeight must return to #303030, got ${beyondBand.argbHex()}",
        )
    }

    @Test
    fun resolveAppBarGradientColorRemapsNeutralDarkOnly() {
        assertEquals(Color.Black, resolveAppBarGradientColor(AppBarBlurOverlayDefaults.DarkContainerColor, isDarkTheme = true))
        assertEquals(Color.Black, resolveAppBarGradientColor(Color(0xFF1E1E1E), isDarkTheme = true))
        assertEquals(Color.Black.copy(alpha = 0.5f), resolveAppBarGradientColor(Color(0xFF303030).copy(alpha = 0.5f), isDarkTheme = true))
        assertEquals(Color.Transparent, resolveAppBarGradientColor(Color.Transparent, isDarkTheme = true))
        val chromaticDark = Color(0xFF1A237E)
        assertEquals(chromaticDark, resolveAppBarGradientColor(chromaticDark, isDarkTheme = true))
        assertEquals(Color(0xFFF0F1F2), resolveAppBarGradientColor(Color(0xFFF0F1F2), isDarkTheme = false))
    }

    @Test
    fun shouldUsePlatformAppBarMaterialDisablesInsideSquircleClippedHost() {
        assertTrue(
            shouldUsePlatformAppBarMaterial(
                platformRenderer = true,
                platformLocalEnabled = true,
                squircleClippedHost = false,
                blurEnabled = true,
                hasDefaultRamp = true,
                hasBackdrop = true,
            ),
        )
        assertFalse(
            shouldUsePlatformAppBarMaterial(
                platformRenderer = true,
                platformLocalEnabled = true,
                squircleClippedHost = true,
                blurEnabled = true,
                hasDefaultRamp = true,
                hasBackdrop = true,
            ),
        )
        assertFalse(
            shouldUsePlatformAppBarMaterial(
                platformRenderer = true,
                platformLocalEnabled = true,
                squircleClippedHost = true,
                blurEnabled = true,
                hasDefaultRamp = true,
                hasBackdrop = false,
            ),
        )
        assertFalse(
            shouldUsePlatformAppBarMaterial(
                platformRenderer = true,
                platformLocalEnabled = false,
                squircleClippedHost = false,
                blurEnabled = true,
                hasDefaultRamp = true,
                hasBackdrop = true,
            ),
        )
        assertTrue(
            shouldUsePlatformAppBarMaterial(
                platformRenderer = true,
                platformLocalEnabled = true,
                squircleClippedHost = false,
                blurEnabled = true,
                hasDefaultRamp = false,
                hasBackdrop = true,
            ),
        )
        assertFalse(
            shouldUsePlatformAppBarMaterial(
                platformRenderer = false,
                platformLocalEnabled = true,
                squircleClippedHost = false,
                blurEnabled = true,
                hasDefaultRamp = false,
                hasBackdrop = true,
            ),
        )
        assertFalse(
            shouldUsePlatformAppBarMaterial(
                platformRenderer = true,
                platformLocalEnabled = true,
                squircleClippedHost = false,
                blurEnabled = false,
                hasDefaultRamp = true,
                hasBackdrop = true,
            ),
        )
    }

    @Test
    fun appBarBlurOverlayColorStopsHoldMidAlphaForTwoRowRamp() {
        val lightStops = appBarBlurOverlayColorStops(Color.White, dark = false, alphaMidFraction = 0.6f)
        assertEquals(6, lightStops.size)
        assertEquals(0f, lightStops.first().first, 1e-4f)
        assertEquals(1f, lightStops.first().second.alpha, 1e-4f)
        assertEquals(0.6f, lightStops[1].first, 1e-4f)
        assertEquals(0.74f, lightStops[1].second.alpha, 1e-2f)
        assertEquals(1f, lightStops.last().first, 1e-4f)
        assertEquals(0f, lightStops.last().second.alpha, 1e-4f)

        val darkStops = appBarBlurOverlayColorStops(Color.Black, dark = true, alphaMidFraction = 0.6f)
        assertEquals(6, darkStops.size)
        assertEquals(0.40f, darkStops.first().second.alpha, 1e-2f)
        assertEquals(0.6f, darkStops[1].first, 1e-4f)
        assertEquals(0.38f, darkStops[1].second.alpha, 1e-2f)
        assertEquals(0f, darkStops.last().second.alpha, 1e-4f)
    }

    @OptIn(InternalCouiBlurApi::class)
    @Test
    fun recordedAppBarMaterialCapturesVeilWithoutDuplicatingBlur() = runSkikoComposeUiTest(
        size = Size(SURFACE_WIDTH_DP, SURFACE_HEIGHT_DP),
        density = TestDensity,
    ) {
        setContent {
            COUITheme {
                val pageBackdrop = rememberLayerBackdrop()
                val recordedMaterial = rememberLayerBackdrop(upstream = pageBackdrop)
                DisposableEffect(recordedMaterial) {
                    recordedMaterial.acquireBackdropSampling()
                    onDispose { recordedMaterial.releaseBackdropSampling() }
                }
                Box(Modifier.fillMaxSize()) {
                    // Blue backdrop behind the bar so recording progressiveTextureBlur into
                    // recordedMaterial would carry blue pixels even at the bar's bottom edge.
                    Canvas(Modifier.fillMaxSize().layerBackdrop(pageBackdrop)) {
                        drawRect(BackdropColor)
                    }
                    CompositionLocalProvider(
                        LocalEdgeToEdge provides true,
                        LocalBackdrop provides pageBackdrop,
                    ) {
                        ProvideAppBarMaterialRecorder(recordedMaterial) {
                            AppBarBlurOverlay(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(BarHeight)
                                    .testTag(OVERLAY_TAG),
                                containerColor = Color.White,
                                scrollFraction = 1f,
                            )
                        }
                    }
                    // Replay recordedMaterial alone over a flat green probe surface below the bar.
                    // If blur were recorded into recordedMaterial, the probe's upper band would
                    // turn blue; with veil-only recording, it stays pure green at the clear edge
                    // and blends only white veil near the top.
                    Box(
                        Modifier
                            .padding(top = 100.dp)
                            .fillMaxWidth()
                            .height(BarHeight + AppBarBlurOverlayDefaults.ExtraHeight),
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawRect(Color.Green)
                            if (recordedMaterial.graphicsLayer.size.height > 0) {
                                drawLayer(recordedMaterial.graphicsLayer)
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()

        val overlay = overlayBounds()
        val pixels = onRoot().captureToImage().toPixelMap()
        val x = pixels.width / 4
        val top = pixels[x, overlay.top.roundToInt() + 2]
        assertTrue(redChannel(top) >= 245, "top edge of split recorded bar must stay opaque white veil, got ${top.argbHex()}")
        val bottomEdge = pixels[x, (overlay.bottom + ExtraHeightPx).roundToInt() - 1]
        assertTrue(
            maxChannelDelta(bottomEdge, BackdropColor) <= 6,
            "bottom of split recorded bar must fade to pure backdrop, got ${bottomEdge.argbHex()}",
        )
        // Probe at y = 102 (top of replayed recordedMaterial over green): pure white veil (no blue!).
        val probeTop = pixels[x, 102]
        assertTrue(
            redChannel(probeTop) >= 245 && (probeTop.blue * 255f).roundToInt() >= 245,
            "replayed recordedMaterial top edge must be white veil without blue blur, got ${probeTop.argbHex()}",
        )
        // Probe at y = 187 (bottom edge of replayed recordedMaterial over green): pure green (no blue blur!).
        val probeBottom = pixels[x, 187]
        assertTrue(
            maxChannelDelta(probeBottom, Color.Green) <= 6,
            "replayed recordedMaterial clear edge must stay pure green with zero recorded blur, got ${probeBottom.argbHex()}",
        )
        // Mid-bar probe at y = 150: white veil over green keeps R == B (no blue blur leaked).
        val probeMid = pixels[x, 150]
        assertTrue(
            abs(redChannel(probeMid) - (probeMid.blue * 255f).roundToInt()) <= 2,
            "replayed recordedMaterial must only blend white veil (R == B), got ${probeMid.argbHex()}",
        )
    }

    /**
     * Regression for circular glass toolbar buttons inside [AppBarBlurOverlay] /
     * `SmallTopAppBar(gradientGlass = true)` over dark scrolling content:
     *
     * Without veiling the child backdrop inside [AppBarMaterialLayout], `HighlightedIconButton`'s
     * `ColorDodge + Luminosity` over raw black drops below the surrounding blurred light top bar,
     * reading as a dark punched-out hole. With [AppBarVeiledBackdrop], the button samples the
     * bar's aligned translucent veil inside its existing local pass (zero double blur):
     * - at `scrollFraction = 1f` over pure black, the button disc stays brighter than the
     *   surrounding bar (no dark hole);
     * - at `scrollFraction = 0f`, no veil is applied so the button reflects the raw backdrop;
     * - toggling `scrollFraction` `0f -> 1f` updates the button in the draw phase automatically.
     */
    @Test
    fun highlightedIconButtonInsideAppBarBlurOverlayMatchesBarVeilOverBlackContent() = runSkikoComposeUiTest(
        size = Size(240f, 180f),
        density = TestDensity,
    ) {
        var scrollFraction by mutableFloatStateOf(0f)
        setContent {
            COUITheme {
                val backdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                        drawRect(Color.Black)
                    }
                    CompositionLocalProvider(
                        LocalBackdrop provides backdrop,
                        LocalEdgeToEdge provides true,
                    ) {
                        AppBarBlurOverlay(
                            scrollFraction = { scrollFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 44.dp),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                HighlightedIconButton(onClick = {}) {}
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()

        // Button is 40dp centered at x = 120, y = 44..84 (center y = 64).
        val zeroPixels = onRoot().captureToImage().toPixelMap()
        val zeroButtonRed = redChannel(zeroPixels[120, 64])

        scrollFraction = 1f
        waitForIdle()

        val scrolledPixels = onRoot().captureToImage().toPixelMap()
        val barTopRed = redChannel(scrolledPixels[24, 52])
        val barCenterRed = redChannel(scrolledPixels[24, 64])
        val buttonTopRed = redChannel(scrolledPixels[120, 52])
        val buttonCenterRed = redChannel(scrolledPixels[120, 64])

        assertTrue(
            buttonCenterRed >= barCenterRed + 12,
            "veiled glass button at center must stay brighter than surrounding bar over black " +
                "(buttonCenter=$buttonCenterRed barCenter=$barCenterRed zeroButton=$zeroButtonRed)",
        )
        assertTrue(
            buttonTopRed >= barTopRed,
            "veiled glass button upper half must not punch darker than surrounding bar over black " +
                "(buttonTop=$buttonTopRed barTop=$barTopRed)",
        )
        assertTrue(
            buttonCenterRed >= zeroButtonRed + 35,
            "toggling scrollFraction 0 -> 1 must lift button brightness via aligned veil " +
                "(zeroButton=$zeroButtonRed scrolledButton=$buttonCenterRed)",
        )
    }

    /**
     * Standalone [rememberAppBarVeiledBackdrop] (for custom sibling bars outside
     * [AppBarBlurOverlay]) must keep its upstream [LayerBackdrop] recording through
     * `DelegatingBackdrop` consumer propagation and reflect live backdrop updates.
     */
    @Test
    fun standaloneRememberAppBarVeiledBackdropKeepsUpstreamLayerRecordingAndAppliesVeil() = runSkikoComposeUiTest(
        size = Size(200f, 160f),
        density = TestDensity,
    ) {
        var useRed by mutableStateOf(false)
        setContent {
            COUITheme {
                val pageBackdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().layerBackdrop(pageBackdrop)) {
                        drawRect(if (useRed) Color(0xFFFF2222) else Color.Black)
                    }
                    val veiled = rememberAppBarVeiledBackdrop(
                        scrollFraction = { 1f },
                        backdrop = pageBackdrop,
                    )
                    CompositionLocalProvider(LocalBackdrop provides veiled) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            HighlightedIconButton(onClick = {}) {}
                        }
                    }
                }
            }
        }
        waitForIdle()

        val blackPixels = onRoot().captureToImage().toPixelMap()
        val veiledOverBlack = blackPixels[100, 80]
        assertTrue(
            redChannel(veiledOverBlack) >= 200,
            "standalone veiled button over black must stay bright frosted glass, got ${veiledOverBlack.argbHex()}",
        )

        useRed = true
        waitForIdle()

        val redPixels = onRoot().captureToImage().toPixelMap()
        val veiledOverRed = redPixels[100, 80]
        assertTrue(
            redChannel(veiledOverRed) > (veiledOverRed.blue * 255f).roundToInt() + 10,
            "standalone veiled button must keep upstream LayerBackdrop live and show warm tint over red, " +
                "got ${veiledOverRed.argbHex()}",
        )
    }

    @Test
    @OptIn(InternalCouiBlurApi::class)
    fun veiledBackdropCoversFullConsumerWhenRecordedThroughQuarterScaleLayer() = runSkikoComposeUiTest(
        size = Size(240f, 160f),
        density = TestDensity,
    ) {
        var useStandalone by mutableStateOf(false)
        setContent {
            COUITheme(controller = ThemeController(ColorSchemeMode.Light)) {
                val pageBackdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().layerBackdrop(pageBackdrop)) {
                        drawRect(Color.Black)
                    }
                    if (!useStandalone) {
                        CompositionLocalProvider(LocalEdgeToEdge provides true) {
                            TwoRowTopAppBar(
                                backdrop = pageBackdrop,
                                containerColor = Color.White,
                                platformRenderer = false,
                                secondRow = { Box(Modifier.fillMaxWidth().height(32.dp)) },
                            ) {
                                QuarterScaleBackdropSampleBox(Modifier.testTag("quarter-bar-child"))
                            }
                        }
                    } else {
                        val veiled = rememberAppBarVeiledBackdrop(
                            scrollFraction = { 1f },
                            containerColor = Color.White,
                            backdrop = pageBackdrop,
                        )
                        if (veiled != null) {
                            DisposableEffect(veiled) {
                                veiled.acquireBackdropSampling()
                                onDispose { veiled.releaseBackdropSampling() }
                            }
                        }
                        CompositionLocalProvider(LocalBackdrop provides veiled) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                QuarterScaleBackdropSampleBox(Modifier.padding(top = 6.dp).testTag("quarter-standalone-child"))
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()

        fun assertAllQuadrantsVeiled(tag: String, minRed: Float) {
            val bounds = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val pixels = onRoot().captureToImage().toPixelMap()
            val xs = listOf(
                (bounds.left + bounds.width * 0.2f).roundToInt(),
                (bounds.left + bounds.width * 0.8f).roundToInt(),
            )
            val ys = listOf(
                (bounds.top + bounds.height * 0.2f).roundToInt(),
                (bounds.top + bounds.height * 0.8f).roundToInt(),
            )
            for (y in ys) {
                for (x in xs) {
                    val pixel = pixels[x, y]
                    assertTrue(
                        pixel.red > minRed,
                        "$tag quadrant ($x, $y) must remain veiled under 0.25x recording: got ${pixel.argbHex()} (minRed=$minRed)",
                    )
                }
            }
        }

        assertAllQuadrantsVeiled("quarter-bar-child", minRed = 0.7f)

        useStandalone = true
        waitForIdle()

        assertAllQuadrantsVeiled("quarter-standalone-child", minRed = 0.5f)
    }
}

@Composable
private fun QuarterScaleBackdropSampleBox(modifier: Modifier = Modifier) {
    val backdrop = LocalBackdrop.current
    val quarterLayer = rememberGraphicsLayer()
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier = modifier
            .width(160.dp)
            .height(40.dp)
            .onGloballyPositioned { coords = it }
            .drawWithContent {
                val activeBackdrop = backdrop ?: return@drawWithContent
                val targetCoords = coords ?: return@drawWithContent
                quarterLayer.setRectOutline(Offset.Zero, Size(40f, 10f))
                quarterLayer.clip = true
                quarterLayer.record(size = IntSize(40, 10)) {
                    scale(0.25f, 0.25f, Offset.Zero) {
                        with(activeBackdrop) {
                            drawBackdrop(
                                density = this@drawWithContent,
                                coordinates = targetCoords,
                                layerBlock = null,
                                downscaleFactor = 1,
                            )
                        }
                    }
                }
                scale(4f, 4f, Offset.Zero) {
                    drawLayer(quarterLayer)
                }
            },
    )
}

/**
 * A flat [BackdropColor] layer recorded as the backdrop, with the overlay pinned across the top of
 * the surface. The overlay reports the bar content's height and paints its material past that edge;
 * the material fades to alpha 0 at its own bottom edge, below the reported node.
 */
@Composable
private fun OverlayScene(scrollFraction: Float, withBackdrop: Boolean) {
    val backdrop = rememberLayerBackdrop {
        drawRect(Color.Black)
        drawContent()
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
        ) {
            Canvas(Modifier.fillMaxSize()) { drawRect(BackdropColor) }
        }
        val overlay = Modifier
            .fillMaxWidth()
            .height(BarHeight)
            .testTag(OVERLAY_TAG)
        // The material is only painted for edge-to-edge content; these scenes put the overlay over
        // a full-surface backdrop, so declare it.
        CompositionLocalProvider(LocalEdgeToEdge provides true) {
            if (withBackdrop) {
                CompositionLocalProvider(LocalBackdrop provides backdrop) {
                    AppBarBlurOverlay(
                        modifier = overlay,
                        containerColor = Color.White,
                        scrollFraction = scrollFraction,
                    )
                }
            } else {
                AppBarBlurOverlay(
                    modifier = overlay,
                    containerColor = Color.White,
                    backdrop = null,
                    scrollFraction = scrollFraction,
                )
            }
        }
    }
}

/** The overlay node's bounds in the captured image. */
@OptIn(ExperimentalTestApi::class)
private fun SkikoComposeUiTest.overlayBounds(): Rect = onNodeWithTag(OVERLAY_TAG, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

private fun Color.argbHex(): String = "#%08X".format(toArgb())

/**
 * Walks the sampled column from [firstY] down to [bottom], asserting the alpha ramp never climbs,
 * and returns the red channel of the last row.
 *
 * The material's stops are piecewise linear and the backdrop under the column is flat, so the only
 * thing that may vary down the column is the ramp; the one-unit slack absorbs compositing rounding.
 */
private fun assertRampDoesNotClimb(pixels: PixelMap, x: Int, firstY: Int, bottom: Int): Int {
    var previousRed = redChannel(pixels[x, firstY])
    for (y in firstY + 1 until bottom) {
        val red = redChannel(pixels[x, y])
        assertTrue(
            red <= previousRed + 1,
            "the ramp must not climb: y=$y red=$red follows red=$previousRed at x=$x",
        )
        previousRed = red
    }
    return previousRed
}

/**
 * Checks every row strictly below the bar's bottom edge, down to [materialBottom], against the
 * ramp. Those rows all sit below the 40% stop, so the light ramp is linear there: alpha is
 * `0.7 * (distance to the material bottom / node height) / 0.4`, and over the flat blue backdrop
 * the red channel is `255 * alpha`.
 */
private fun assertBandFollowsRamp(
    pixels: PixelMap,
    x: Int,
    barBottom: Int,
    materialBottom: Int,
    nodeHeightPx: Float,
) {
    for (y in barBottom + 1 until materialBottom) {
        val red = redChannel(pixels[x, y])
        val expected = 255f * 0.7f * ((materialBottom - y) / nodeHeightPx) / 0.4f
        assertTrue(
            abs(red - expected) <= 6f,
            "the band must follow the ramp: y=$y measured red=$red expected=${"%.1f".format(expected)}",
        )
    }
}

private fun redChannel(color: Color): Int = color.toArgb() shr 16 and 0xFF

/** Largest per-channel distance between two pixels, alpha excluded. */
private fun maxChannelDelta(a: Color, b: Color): Int {
    val aArgb = a.toArgb()
    val bArgb = b.toArgb()
    return maxOf(
        abs((aArgb shr 16 and 0xFF) - (bArgb shr 16 and 0xFF)),
        abs((aArgb shr 8 and 0xFF) - (bArgb shr 8 and 0xFF)),
        abs((aArgb and 0xFF) - (bArgb and 0xFF)),
    )
}
