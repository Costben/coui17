// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ChipTabBlurSelectionReproTest {

    @Test
    fun secondRowChipsRetainTheBarVeilAndBlurFineStripes() = runSkikoComposeUiTest(
        size = Size(360f, 160f),
        density = Density(1f),
    ) {
        var stripes by mutableStateOf(false)
        setContent {
            COUITheme(controller = ThemeController(ColorSchemeMode.Light)) {
                val page = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().layerBackdrop(page)) {
                        drawRect(Color.Black)
                        if (stripes) {
                            for (x in 0 until size.width.toInt() step 8) {
                                drawRect(Color.White, Offset(x.toFloat(), 0f), Size(4f, size.height))
                            }
                        }
                    }
                    CompositionLocalProvider(LocalEdgeToEdge provides true) {
                        TwoRowTopAppBar(
                            backdrop = page,
                            containerColor = Color.White,
                            platformRenderer = false,
                            secondRow = {
                                ChipTabGroup(
                                    tabs = listOf(ChipTabData("Posts"), ChipTabData("Recent")),
                                    selectedIndex = 0,
                                    onSelectedChange = {},
                                    backdrop = LocalBackdrop.current,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            },
                        ) {}
                    }
                }
            }
        }
        waitForIdle()
        val tab = onNodeWithText("Recent").getBoundsInRoot()
        val x = ((tab.left.value + tab.right.value) / 2f).roundToInt()
        val y = ((tab.top.value + tab.bottom.value) / 2f).roundToInt() - 10
        fun sample(): List<Float> {
            val image = onRoot().captureToImage().toPixelMap()
            return (x - 8 until x + 8).map { image[it, y].red }
        }
        val black = sample().average()
        assertTrue(black > 0.4, "Missing bar veil over black: $black")
        runOnIdle { stripes = true }
        waitForIdle()
        val pattern = sample()
        assertTrue(pattern.average() > black + 0.05, "Chip did not pick up the new background")
        assertTrue(pattern.max() - pattern.min() < 0.1f, "Sharp stripes leaked through the chip: $pattern")
    }

    @Test
    fun standaloneChipRowPicksUpVeilWhenBlackBackdropBecomesReady() = runSkikoComposeUiTest(
        size = Size(360f, 96f),
        density = Density(1f),
    ) {
        var attached by mutableStateOf(false)
        var scrolled by mutableStateOf(false)
        setContent {
            COUITheme(controller = ThemeController(ColorSchemeMode.Light)) {
                val page = rememberLayerBackdrop()
                val chips = rememberAppBarVeiledBackdrop(
                    scrollFraction = { if (scrolled) 1f else 0f },
                    containerColor = Color.White,
                    backdrop = page,
                )
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().then(if (attached) Modifier.layerBackdrop(page) else Modifier)) {
                        drawRect(Color.Black)
                    }
                    ChipTabGroup(
                        tabs = listOf(ChipTabData("Posts"), ChipTabData("Recent")),
                        selectedIndex = 0,
                        onSelectedChange = {},
                        backdrop = chips,
                        modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth(),
                    )
                }
            }
        }
        waitForIdle()
        val tab = onNodeWithText("Recent").getBoundsInRoot()
        val x = ((tab.left.value + tab.right.value) / 2f).roundToInt()
        fun fill() = onRoot().captureToImage().toPixelMap()[x, 38].red
        runOnIdle { attached = true }
        waitForIdle()
        val unscrolled = fill()
        runOnIdle { scrolled = true }
        waitForIdle()
        val lifted = fill()
        assertTrue(lifted > 0.4f && lifted > unscrolled + 0.25f, "Expected a visible veil over black: $unscrolled -> $lifted")
        runOnIdle { scrolled = false }
        waitForIdle()
        assertTrue(abs(fill() - unscrolled) < 0.05f)
    }

    @Test
    fun switchingChipTabSelectionBrightensNewlySelectedPillFillOverBackdrop() = runSkikoComposeUiTest(
        size = Size(360f, 96f),
        density = Density(1f),
    ) {
        val tabs = listOf(
            ChipTabData("动态"),
            ChipTabData("应用"),
            ChipTabData("游戏"),
        )
        var selected by mutableIntStateOf(0)
        setContent {
            COUITheme(controller = ThemeController(ColorSchemeMode.Light)) {
                val backdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                        drawRect(Color(0xFFEDEDEF))
                    }
                    ChipTabGroup(
                        tabs = tabs,
                        selectedIndex = selected,
                        onSelectedChange = { selected = it },
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        backdrop = backdrop,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(),
                    )
                }
            }
        }
        waitForIdle()
        val initialPixels = onRoot().captureToImage().toPixelMap()

        // Sample the top-center interior of each pill (away from both the 1px rim and text glyphs).
        fun averageLuma(pixels: androidx.compose.ui.graphics.PixelMap, xRange: IntRange, yRange: IntRange): Float {
            var sum = 0f
            var count = 0
            for (y in yRange) {
                for (x in xRange) {
                    val c = pixels[x, y]
                    sum += 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
                    count++
                }
            }
            return sum / count
        }

        val yBand = 36..40
        // Tab 0 starts at x=16, width ~60 -> interior x=24..64; Tab 1 starts around x=84 -> x=94..134
        val tab0Initial = averageLuma(initialPixels, 26..62, yBand)
        val tab1Initial = averageLuma(initialPixels, 94..130, yBand)
        assertTrue(
            tab0Initial > tab1Initial + 0.03f,
            "Initially selected tab 0 ($tab0Initial) must be brighter than unselected tab 1 ($tab1Initial)",
        )

        selected = 1
        waitForIdle()
        val switchedPixels = onRoot().captureToImage().toPixelMap()
        val tab0After = averageLuma(switchedPixels, 26..62, yBand)
        val tab1After = averageLuma(switchedPixels, 94..130, yBand)
        assertTrue(
            tab1After > tab0After + 0.03f,
            "Newly selected tab 1 ($tab1After) must brighten above deselected tab 0 ($tab0After)",
        )
        assertTrue(
            tab1After >= tab0Initial - 0.015f,
            "Newly selected tab 1 ($tab1After) must reach initial selected brightness ($tab0Initial)",
        )
    }

    @Test
    fun batchedSkikoChipRowBlurRendersAllEightChipsCleanlyOverColorfulBackdrop() = runSkikoComposeUiTest(
        size = Size(540f, 120f),
        density = Density(1f),
    ) {
        val tabs = List(8) { idx -> ChipTabData("Filter$idx") }
        var selected by mutableIntStateOf(0)
        setContent {
            COUITheme(controller = ThemeController(ColorSchemeMode.Light)) {
                val backdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                        // Alternating dark navy and bright amber bands so unselected chips both
                        // blur across edges and lift dark bands via ColorDodge + Luminosity.
                        drawRect(Color(0xFF102030), size = Size(size.width / 2f, size.height))
                        drawRect(
                            Color(0xFFFFB74D),
                            topLeft = androidx.compose.ui.geometry.Offset(size.width / 2f, 0f),
                            size = Size(size.width / 2f, size.height),
                        )
                    }
                    ChipTabGroup(
                        tabs = tabs,
                        selectedIndex = selected,
                        onSelectedChange = { selected = it },
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        backdrop = backdrop,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(),
                    )
                }
            }
        }
        waitForIdle()
        val leftChip = onNodeWithText("Filter1").getBoundsInRoot()
        val rightChip = onNodeWithText("Filter5").getBoundsInRoot()
        val pixels = onRoot().captureToImage().toPixelMap()
        val leftX = ((leftChip.left.value + leftChip.right.value) * 0.5f).roundToInt()
        val leftY = (leftChip.top.value + 4f).roundToInt()
        val rightX = ((rightChip.left.value + rightChip.right.value) * 0.5f).roundToInt()
        val rightY = (rightChip.top.value + 4f).roundToInt()
        val rawLeft = pixels[leftX, 10]
        val rawRight = pixels[rightX, 10]
        val frostedLeft = pixels[leftX, leftY]
        val frostedRight = pixels[rightX, rightY]
        assertTrue(
            frostedLeft.red > rawLeft.red + 0.015f ||
                frostedLeft.green > rawLeft.green + 0.015f ||
                frostedLeft.blue > rawLeft.blue + 0.015f,
            "left unselected chip must lift/frost the dark navy backdrop: frosted=$frostedLeft raw=$rawLeft",
        )
        assertTrue(
            abs(frostedRight.red - rawRight.red) > 0.008f ||
                abs(frostedRight.green - rawRight.green) > 0.008f ||
                abs(frostedRight.blue - rawRight.blue) > 0.008f,
            "right unselected chip must frost the amber backdrop: frosted=$frostedRight raw=$rawRight",
        )
        assertTrue(
            frostedLeft.blue > frostedLeft.red + 0.08f && frostedRight.red > frostedRight.blue + 0.25f,
            "left ($frostedLeft) and right ($frostedRight) unselected chips must reflect their respective backdrops",
        )
    }

    @Test
    fun batchedEightChipRowMatchesPerChipBlurPixelForPixelAt2xRetina() = runSkikoComposeUiTest(
        size = Size(540f, 120f),
        density = Density(2f),
    ) {
        val tabs = List(8) { idx -> ChipTabData("Tab$idx") }
        var forcePerChip by mutableIntStateOf(0)
        setContent {
            debugForcePerChipRowBlurForTest = forcePerChip != 0
            COUITheme(controller = ThemeController(ColorSchemeMode.Light)) {
                val backdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Canvas(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                        val stripeW = size.width / 8f
                        val colors = listOf(
                            Color(0xFF1565C0),
                            Color(0xFFFF7043),
                            Color(0xFF2E7D32),
                            Color(0xFF6A1B9A),
                            Color(0xFFF9A825),
                            Color(0xFF00838F),
                            Color(0xFFC62828),
                            Color(0xFF37474F),
                        )
                        colors.forEachIndexed { idx, color ->
                            drawRect(
                                color = color,
                                topLeft = androidx.compose.ui.geometry.Offset(idx * stripeW, 0f),
                                size = Size(stripeW, size.height),
                            )
                        }
                    }
                    ChipTabGroup(
                        tabs = tabs,
                        selectedIndex = 0,
                        onSelectedChange = {},
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        backdrop = backdrop,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(),
                    )
                }
            }
        }
        try {
            waitForIdle()
            val batchedMap = onRoot().captureToImage().toPixelMap()

            forcePerChip = 1
            waitForIdle()
            val perChipMap = onRoot().captureToImage().toPixelMap()

            var maxDelta255 = 0
            var countOver2 = 0
            val totalPixels = batchedMap.width * batchedMap.height
            for (y in 0 until batchedMap.height) {
                for (x in 0 until batchedMap.width) {
                    val a = batchedMap[x, y]
                    val b = perChipMap[x, y]
                    val d = max(
                        max(abs((a.red * 255f).roundToInt() - (b.red * 255f).roundToInt()), abs((a.green * 255f).roundToInt() - (b.green * 255f).roundToInt())),
                        abs((a.blue * 255f).roundToInt() - (b.blue * 255f).roundToInt()),
                    )
                    if (d > maxDelta255) maxDelta255 = d
                    if (d > 2) countOver2++
                }
            }
            val pctOver2 = countOver2 * 100.0 / totalPixels
            println("CHIPTAB_PIXEL_DIFF maxDelta255=$maxDelta255 countOver2=$countOver2 total=$totalPixels pctOver2=$pctOver2")
            assertTrue(
                maxDelta255 <= 4 && pctOver2 < 0.5,
                "batched ChipTabGroup differed from per-chip: maxDelta255=$maxDelta255 pctOver2=$pctOver2%",
            )
        } finally {
            debugForcePerChipRowBlurForTest = false
        }
    }
}
