// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalTestApi::class)

package io.github.suqi8.coui.kmp.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.anim.BezierGravityPathGeometry
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.overlay.OverlayNavigationPopupMenu
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.darkColorScheme
import io.github.suqi8.coui.kmp.theme.lightColorScheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Verifies the press-following spotlight on popup menus matches COUI-Kit's foreground compositing:
 * `BlendMode.Overlay` evaluated in an isolated transparent layer collapses to `SrcOver` onto the
 * blurred panel surface, keeping dark-mode glow clearly visible, moving with drags, extinguishing
 * on release, and staying active for static-backdrop glass popups.
 */
@OptIn(ExperimentalTestApi::class)
class ListPopupSpotLightRenderTest {

    @Test
    fun darkGlassMenuEmitsVisibleSpotlightFollowsDragAndExtinguishes() = runSkikoComposeUiTest(
        size = Size(500f, 500f),
        density = Density(1f),
    ) {
        setContent {
            SpotlightMenuScene(dark = true, backdropColor = Color(0xFF1A1A1A), glass = true)
        }
        waitForIdle()
        val row0 = onNodeWithTag("row-0").fetchSemanticsNode().boundsInRoot
        val row2 = onNodeWithTag("row-2").fetchSemanticsNode().boundsInRoot
        val rest = onRoot().captureToImage().toPixelMap()
        val x0 = row0.center.x.toInt()
        val y0 = row0.center.y.toInt()
        val x2 = row2.center.x.toInt()
        val y2 = row2.center.y.toInt()

        mainClock.autoAdvance = false
        onRoot().performTouchInput { down(row0.center) }
        mainClock.advanceTimeBy(400)
        val pressedTop = onRoot().captureToImage().toPixelMap()
        val nearDelta = (pressedTop[x0, y0].red - rest[x0, y0].red) * 255f
        val farDelta = (pressedTop[x2, y2].red - rest[x2, y2].red) * 255f
        println("DARK_GLASS nearDelta=$nearDelta farDelta=$farDelta restFar=${rest[x2, y2].red * 255} pressedFar=${pressedTop[x2, y2].red * 255}")
        assertTrue(farDelta > 15f, "Dark glass menu spotlight halo on row 2 must be clearly visible: farDelta=$farDelta")

        // Drag onto row 2: the halo shifts so row 2 grows brighter than row 0 relative to rest.
        onRoot().performTouchInput { moveTo(row2.center, delayMillis = 32) }
        mainClock.advanceTimeBy(400)
        val draggedBottom = onRoot().captureToImage().toPixelMap()
        val bottomDeltaAt2 = (draggedBottom[x2, y2].red - rest[x2, y2].red) * 255f
        val bottomDeltaAt0 = (draggedBottom[x0, y0].red - rest[x0, y0].red) * 255f
        println("DARK_GLASS_DRAG bottomDeltaAt0=$bottomDeltaAt0 bottomDeltaAt2=$bottomDeltaAt2")
        assertTrue(bottomDeltaAt2 > bottomDeltaAt0 + 8f, "Spotlight must follow drag to row 2: at0=$bottomDeltaAt0 at2=$bottomDeltaAt2")

        onRoot().performTouchInput { up() }
        mainClock.advanceTimeBy(1_500)
        val released = onRoot().captureToImage().toPixelMap()
        assertTrue(abs(released[x2, y2].red - rest[x2, y2].red) < 0.01f, "Spotlight must extinguish after release")
    }

    @Test
    fun lightGlassMenuOverDarkBackdropEmitsBrightSpotlight() = runSkikoComposeUiTest(
        size = Size(500f, 500f),
        density = Density(1f),
    ) {
        setContent {
            SpotlightMenuScene(dark = false, backdropColor = Color(0xFF203040), glass = true)
        }
        waitForIdle()
        val row0 = onNodeWithTag("row-0").fetchSemanticsNode().boundsInRoot
        val row2 = onNodeWithTag("row-2").fetchSemanticsNode().boundsInRoot
        val rest = onRoot().captureToImage().toPixelMap()
        val x2 = row2.center.x.toInt()
        val y2 = row2.center.y.toInt()

        mainClock.autoAdvance = false
        onRoot().performTouchInput { down(row0.center) }
        mainClock.advanceTimeBy(400)
        val pressed = onRoot().captureToImage().toPixelMap()
        val farDelta = (pressed[x2, y2].red - rest[x2, y2].red) * 255f
        println("LIGHT_DARK_BG restFar=${rest[x2, y2].red * 255} pressedFar=${pressed[x2, y2].red * 255} farDelta=$farDelta")
        onRoot().performTouchInput { up() }
        mainClock.advanceTimeBy(1_500)
        assertTrue(farDelta > 20f, "Light glass menu over dark backdrop must emit a visible spotlight halo: farDelta=$farDelta")
    }

    @Test
    fun lightGlassMenuOverWhiteBackdropEmitsVisibleSpotlight() = runSkikoComposeUiTest(
        size = Size(500f, 500f),
        density = Density(1f),
    ) {
        setContent {
            SpotlightMenuScene(dark = false, backdropColor = Color.White, glass = true)
        }
        waitForIdle()
        val row0 = onNodeWithTag("row-0").fetchSemanticsNode().boundsInRoot
        val row2 = onNodeWithTag("row-2").fetchSemanticsNode().boundsInRoot
        val rest = onRoot().captureToImage().toPixelMap()
        val x2 = row2.center.x.toInt()
        val y2 = row2.center.y.toInt()

        mainClock.autoAdvance = false
        onRoot().performTouchInput { down(row0.center) }
        mainClock.advanceTimeBy(400)
        val pressed = onRoot().captureToImage().toPixelMap()
        val farDelta = (pressed[x2, y2].red - rest[x2, y2].red) * 255f
        println("LIGHT_WHITE_BG restFar=${rest[x2, y2].red * 255} pressedFar=${pressed[x2, y2].red * 255} farDelta=$farDelta")
        onRoot().performTouchInput { up() }
        mainClock.advanceTimeBy(1_500)
        assertTrue(farDelta > 5f, "Light glass menu over white backdrop must emit a visible spotlight halo within white headroom: farDelta=$farDelta")
    }

    @Test
    fun staticBackdropMenuAlsoEmitsSpotlight() = runSkikoComposeUiTest(
        size = Size(500f, 500f),
        density = Density(1f),
    ) {
        val snapshot = ImageBitmap(125, 125).also { bitmap ->
            val canvas = Canvas(bitmap)
            canvas.drawRect(
                left = 0f,
                top = 0f,
                right = 125f,
                bottom = 125f,
                paint = Paint().apply { color = Color(0xFF1A1A1A) },
            )
        }
        setContent {
            SpotlightMenuScene(
                dark = true,
                backdropColor = Color(0xFF1A1A1A),
                glass = false,
                staticBackdrop = snapshot,
                staticBackdropWindowSize = IntSize(500, 500),
            )
        }
        waitForIdle()
        val row0 = onNodeWithTag("row-0").fetchSemanticsNode().boundsInRoot
        val row2 = onNodeWithTag("row-2").fetchSemanticsNode().boundsInRoot
        val rest = onRoot().captureToImage().toPixelMap()
        val x2 = row2.center.x.toInt()
        val y2 = row2.center.y.toInt()

        mainClock.autoAdvance = false
        onRoot().performTouchInput { down(row0.center) }
        mainClock.advanceTimeBy(400)
        val pressed = onRoot().captureToImage().toPixelMap()
        val farDelta = (pressed[x2, y2].red - rest[x2, y2].red) * 255f
        println("STATIC_BG restFar=${rest[x2, y2].red * 255} pressedFar=${pressed[x2, y2].red * 255} farDelta=$farDelta")
        onRoot().performTouchInput { up() }
        mainClock.advanceTimeBy(1_500)
        assertTrue(farDelta > 15f, "Static-backdrop glass menu must also emit spotlight: farDelta=$farDelta")
    }

    @Test
    fun flatMenuWithoutBackdropSkipsSpotlight() = runSkikoComposeUiTest(
        size = Size(500f, 500f),
        density = Density(1f),
    ) {
        setContent {
            SpotlightMenuScene(dark = true, backdropColor = Color(0xFF1A1A1A), glass = false)
        }
        waitForIdle()
        val row0 = onNodeWithTag("row-0").fetchSemanticsNode().boundsInRoot
        val row2 = onNodeWithTag("row-2").fetchSemanticsNode().boundsInRoot
        val rest = onRoot().captureToImage().toPixelMap()
        val x2 = row2.center.x.toInt()
        val y2 = row2.center.y.toInt()

        mainClock.autoAdvance = false
        onRoot().performTouchInput { down(row0.center) }
        mainClock.advanceTimeBy(400)
        val pressed = onRoot().captureToImage().toPixelMap()
        val farDelta = abs(pressed[x2, y2].red - rest[x2, y2].red) * 255f
        onRoot().performTouchInput { up() }
        assertTrue(farDelta <= 1f, "Flat menu without backdrop must skip spotlight: farDelta=$farDelta")
    }

    @Test
    fun darkCascadingSubmenuEmitsVisibleSpotlight() = runSkikoComposeUiTest(
        size = Size(420f, 760f),
        density = Density(1f),
    ) {
        setContent {
            COUITheme(colors = darkColorScheme()) {
                val backdrop = rememberLayerBackdrop { drawContent() }
                CompositionLocalProvider(LocalBackdrop provides backdrop) {
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .layerBackdrop(backdrop)
                                .background(Color(0xFF1A1A1A)),
                        )
                        Scaffold(containerColor = Color.Transparent) {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.BottomStart) {
                                Box(Modifier.size(56.dp)) {
                                    OverlayNavigationPopupMenu(
                                        expanded = true,
                                        entries = listOf(
                                            DropdownEntry(
                                                items = listOf(
                                                    DropdownItem(text = "Local"),
                                                    DropdownItem(
                                                        text = "More",
                                                        children = listOf(
                                                            DropdownItem(text = "Child A"),
                                                            DropdownItem(text = "Child B"),
                                                            DropdownItem(text = "Child C"),
                                                        ),
                                                    ),
                                                ),
                                            ),
                                        ),
                                        onDismissRequest = {},
                                        alignment = PopupPositionProvider.Align.BottomStart,
                                        collapseOnSelection = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        onNodeWithText("More").performClick()
        mainClock.advanceTimeBy(700)
        val placedA = onAllNodesWithText("Child A").fetchSemanticsNodes().maxBy { it.boundsInRoot.top }.boundsInRoot
        val placedC = onAllNodesWithText("Child C").fetchSemanticsNodes().maxBy { it.boundsInRoot.top }.boundsInRoot
        assertEquals(2, onAllNodesWithText("Child A").fetchSemanticsNodes().size)
        val sampleC = Offset(placedC.right - 20f, placedC.center.y)
        val rest = onRoot().captureToImage().toPixelMap()
        onRoot().performTouchInput { down(placedA.center) }
        mainClock.advanceTimeBy(400)
        val pressed = onRoot().captureToImage().toPixelMap()
        val farDelta = (pressed[sampleC.x.toInt(), sampleC.y.toInt()].red - rest[sampleC.x.toInt(), sampleC.y.toInt()].red) * 255f
        println("SUBMENU_DARK rest=${rest[sampleC.x.toInt(), sampleC.y.toInt()].red * 255} pressed=${pressed[sampleC.x.toInt(), sampleC.y.toInt()].red * 255} farDelta=$farDelta")
        onRoot().performTouchInput { up() }
        mainClock.advanceTimeBy(1_500)
        assertTrue(farDelta > 15f, "Dark cascading submenu must emit a clearly visible spotlight halo: farDelta=$farDelta")
    }
}

@Composable
private fun SpotlightMenuScene(
    dark: Boolean,
    backdropColor: Color,
    glass: Boolean,
    staticBackdrop: ImageBitmap? = null,
    staticBackdropWindowSize: IntSize = IntSize.Zero,
) {
    COUITheme(colors = if (dark) darkColorScheme() else lightColorScheme()) {
        val backdrop = rememberLayerBackdrop { drawContent() }
        CompositionLocalProvider(LocalBackdrop provides if (glass) backdrop else null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (glass) Modifier.layerBackdrop(backdrop) else Modifier)
                        .background(backdropColor)
                        .drawBehind { drawRect(backdropColor) },
                )
                ListPopupContent(
                    popupContentSize = IntSize.Zero,
                    onPopupContentSizeChange = {},
                    fractionProgress = { 1f },
                    alphaProgress = { 1f },
                    pathProgress = { 1f },
                    gravityPath = BezierGravityPathGeometry(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
                    popupLayoutPosition = PopupLayoutPosition(showBelow = true, showAbove = false, isRightAligned = true),
                    localTransformOrigin = TransformOrigin(1f, 0f),
                    modifier = Modifier.width(236.dp),
                    enableGlass = glass,
                    staticBackdrop = staticBackdrop,
                    staticBackdropWindowSize = staticBackdropWindowSize,
                ) {
                    ListPopupColumn {
                        repeat(3) { index ->
                            DropdownImpl(
                                item = DropdownItem(text = " "),
                                optionSize = 3,
                                isSelected = false,
                                index = index,
                                modifier = Modifier.testTag("row-$index"),
                                groupKey = "spot",
                                onSelectedIndexChange = {},
                            )
                        }
                    }
                }
            }
        }
    }
}
