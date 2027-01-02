// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalTestApi::class, InternalCouiBlurApi::class)

package io.github.suqi8.coui.kmp.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.anim.BezierGravityPathGeometry
import io.github.suqi8.coui.kmp.basic.DropdownColors
import io.github.suqi8.coui.kmp.basic.DropdownDefaults
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.PopupLayoutPosition
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.blur.ImageBackdrop
import io.github.suqi8.coui.kmp.blur.InternalCouiBlurApi
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.onEnclosingBackdropSampling
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.overlay.OverlayCascadingListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CascadingPopupBackdropTest {

    /**
     * When the primary cascading menu shrinks to 0.9x and shifts upward over a completely static
     * background (e.g. a paused video), its glass surface must subscribe to the enclosing scale and
     * translation so DrawBackdropNode re-samples at the latest coordinates instead of dragging the
     * previous frame's blurred texture into the new region.
     */
    @Test
    fun primaryMenuShrinkAndShiftRealignsBackdropAgainstStaticBackground() = runSkikoComposeUiTest(
        size = Size(400f, 440f),
        density = Density(1f),
    ) {
        var scale by mutableFloatStateOf(1f)
        var shiftY by mutableFloatStateOf(0f)
        var cardBounds = Rect.Zero

        setContent {
            COUITheme {
                val backdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    // Static two-band background: pure Red on the top half (0..220), pure Blue on
                    // the bottom half (220..440). Never invalidates after initial draw.
                    Column(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                        Box(Modifier.fillMaxWidth().height(220.dp).background(Color.Red))
                        Box(Modifier.fillMaxWidth().height(220.dp).background(Color.Blue))
                    }
                    CompositionLocalProvider(LocalBackdrop provides backdrop) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 260.dp)
                                .onGloballyPositioned { cardBounds = it.boundsInRoot() },
                        ) {
                            CascadingPrimaryContent(
                                entries = listOf(
                                    DropdownEntry(
                                        items = listOf(
                                            DropdownItem(text = ""),
                                            DropdownItem(text = ""),
                                        ),
                                    ),
                                ),
                                expandedPath = null,
                                onExpand = {},
                                onLeafSelected = {},
                                onAnchorBounds = { _, _ -> },
                                enterFraction = { 1f },
                                enterAlpha = { 1f },
                                pathProgress = { 1f },
                                gravityPath = BezierGravityPathGeometry(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
                                popupLayoutPosition = PopupLayoutPosition(
                                    showBelow = false,
                                    showAbove = true,
                                    isRightAligned = true,
                                ),
                                transformOrigin = TransformOrigin(1f, 1f),
                                shrinkTransformOrigin = TransformOrigin(1f, 0f),
                                minWidth = 196.dp,
                                dropdownColors = TestDropdownColors,
                                primaryScale = { scale },
                                primaryAlpha = { 1f },
                                primaryTranslationY = { shiftY },
                                onCollapseSecondary = {},
                                enableGlass = true,
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()

        // Initially placed squarely inside the Blue lower band (y >= 260).
        val initialPixels = onRoot().captureToImage().toPixelMap()
        val initialSampleX = cardBounds.center.x.toInt()
        val initialSampleY = cardBounds.center.y.toInt()
        val initialCenter = initialPixels[initialSampleX, initialSampleY]
        assertTrue(
            initialCenter.blue > initialCenter.red + 0.15f,
            "Settled primary card over Blue band must sample Blue, got $initialCenter at ($initialSampleX, $initialSampleY)",
        )

        // Shrink to 0.9x toward top-right and shift 220px upward into the Red band without touching
        // the static background.
        scale = 0.9f
        shiftY = -220f
        waitForIdle()

        val shiftedPixels = onRoot().captureToImage().toPixelMap()
        // New visual center after 0.9x scale around (right, top) and -220px translationY.
        val shiftedX = (cardBounds.right - cardBounds.width * 0.45f).toInt()
        val shiftedY = (cardBounds.top + shiftY + cardBounds.height * 0.45f).toInt()
        val shiftedCenter = shiftedPixels[shiftedX, shiftedY]
        assertTrue(
            shiftedCenter.red > shiftedCenter.blue + 0.15f,
            "Shrunk and shifted primary card over Red band must re-sample Red instead of dragging stale Blue frame, got $shiftedCenter at ($shiftedX, $shiftedY)",
        )
    }

    /**
     * When a secondary menu expands over the primary menu (OverlayCascadingListPopup / LayerBackdrop),
     * the secondary glass must composite the primary menu's rendered surface on top of the page
     * backdrop rather than penetrating straight through to the underlying page.
     */
    @Test
    fun secondaryMenuBlursPrimaryMenuOverlayInsteadOfPenetratingToPageBackdrop() {
        val redOverPrimary = renderSecondaryOverlapPixel(primaryMarkerColor = Color.Red)
        val blueOverPrimary = renderSecondaryOverlapPixel(primaryMarkerColor = Color.Blue)

        val redTintBias = redOverPrimary.red - redOverPrimary.blue
        val blueTintBias = blueOverPrimary.blue - blueOverPrimary.red
        assertTrue(
            redTintBias > 0.02f,
            "Secondary glass overlapping a Red primary surface must carry primary's Red tint " +
                "(redPrimary=$redOverPrimary vs bluePrimary=$blueOverPrimary)",
        )
        assertTrue(
            blueTintBias > 0.02f,
            "Secondary glass overlapping a Blue primary surface must carry primary's Blue tint " +
                "(redPrimary=$redOverPrimary vs bluePrimary=$blueOverPrimary)",
        )
        assertTrue(
            redOverPrimary.red - blueOverPrimary.red > 0.02f &&
                blueOverPrimary.blue - redOverPrimary.blue > 0.02f,
            "Secondary glass must shift with the primary menu's content rather than penetrating to the uniform page backdrop " +
                "(redPrimary=$redOverPrimary vs bluePrimary=$blueOverPrimary)",
        )
    }

    private fun renderSecondaryOverlapPixel(primaryMarkerColor: Color): Color {
        var result = Color.Unspecified
        runSkikoComposeUiTest(
            size = Size(420f, 640f),
            density = Density(1f),
        ) {
            setContent {
                COUITheme {
                    val pageBackdrop = rememberLayerBackdrop()
                    Box(Modifier.fillMaxSize()) {
                        // Uniform neutral gray page backdrop beneath the popup.
                        Box(
                            Modifier
                                .fillMaxSize()
                                .layerBackdrop(pageBackdrop)
                                .background(Color(0xFF404040)),
                        )
                        CompositionLocalProvider(LocalBackdrop provides pageBackdrop) {
                            Scaffold(containerColor = Color.Transparent) {
                                Box(
                                    Modifier.fillMaxSize().padding(24.dp),
                                    contentAlignment = Alignment.BottomEnd,
                                ) {
                                    Box(Modifier.size(48.dp)) {
                                        OverlayCascadingListPopup(
                                            show = true,
                                            entries = listOf(
                                                DropdownEntry(
                                                    items = listOf(
                                                        DropdownItem(
                                                            text = "Trigger",
                                                            hint = {
                                                                Box(
                                                                    Modifier
                                                                        .size(96.dp, 36.dp)
                                                                        .background(primaryMarkerColor),
                                                                )
                                                            },
                                                            children = listOf(
                                                                DropdownItem(text = ""),
                                                                DropdownItem(text = ""),
                                                                DropdownItem(text = ""),
                                                            ),
                                                        ),
                                                        DropdownItem(
                                                            text = "",
                                                            hint = {
                                                                Box(
                                                                    Modifier
                                                                        .size(96.dp, 36.dp)
                                                                        .background(primaryMarkerColor),
                                                                )
                                                            },
                                                        ),
                                                        DropdownItem(
                                                            text = "",
                                                            hint = {
                                                                Box(
                                                                    Modifier
                                                                        .size(96.dp, 36.dp)
                                                                        .background(primaryMarkerColor),
                                                                )
                                                            },
                                                        ),
                                                    ),
                                                ),
                                            ),
                                            onDismissRequest = {},
                                            alignment = PopupPositionProvider.Align.BottomEnd,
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
            onNodeWithText("Trigger").performClick()
            mainClock.advanceTimeBy(700)
            waitForIdle()

            // Sample inside the placed secondary card where it overlaps the primary menu's markers.
            val secondaryHeader = onAllNodesWithText("Trigger")
                .fetchSemanticsNodes()
                .maxBy { it.boundsInRoot.top }
                .boundsInRoot
            val pixels = onRoot().captureToImage().toPixelMap()
            val sampleX = (secondaryHeader.right - 48f).toInt().coerceIn(0, pixels.width - 1)
            val sampleY = (secondaryHeader.bottom + 24f).toInt().coerceIn(0, pixels.height - 1)
            result = pixels[sampleX, sampleY]
        }
        return result
    }

    /**
     * WindowCascadingListPopup provides an ImageBackdrop (static snapshot of the host window) rather
     * than a LayerBackdrop. Verify the layered secondary backdrop composites the primary menu over
     * the ImageBackdrop on that path as well.
     */
    @Test
    fun windowCascadingImageBackdropPathCompositesPrimaryMenuUnderSecondary() {
        val redPixel = renderWindowImageBackdropOverlapPixel(primaryMarkerColor = Color.Red)
        val greenPixel = renderWindowImageBackdropOverlapPixel(primaryMarkerColor = Color.Green)

        assertTrue(
            redPixel.red > greenPixel.red + 0.02f,
            "ImageBackdrop path must composite Red primary menu into secondary blur (red=$redPixel vs green=$greenPixel)",
        )
        assertTrue(
            greenPixel.green > redPixel.green + 0.02f,
            "ImageBackdrop path must composite Green primary menu into secondary blur (red=$redPixel vs green=$greenPixel)",
        )
    }

    private fun renderWindowImageBackdropOverlapPixel(primaryMarkerColor: Color): Color {
        var result = Color.Unspecified
        val hostImage = ImageBitmap(420, 640).apply {
            val canvas = Canvas(this)
            canvas.drawRect(
                left = 0f,
                top = 0f,
                right = 420f,
                bottom = 640f,
                paint = Paint().apply { color = Color(0xFF404040) },
            )
        }
        val imageBackdrop = ImageBackdrop(
            image = hostImage,
            sourceSize = IntSize(420, 640),
            sourceOriginOnScreen = Offset.Zero,
        )
        runSkikoComposeUiTest(
            size = Size(420f, 640f),
            density = Density(1f),
        ) {
            setContent {
                COUITheme {
                    var hostOverlay by remember { mutableStateOf<(@androidx.compose.runtime.Composable () -> Unit)?>(null) }
                    Box(Modifier.fillMaxSize().background(Color(0xFF404040))) {
                        Box(
                            Modifier.fillMaxSize().padding(24.dp),
                            contentAlignment = Alignment.BottomEnd,
                        ) {
                            Box(Modifier.size(48.dp)) {
                                CascadingListPopupLayout(
                                    show = true,
                                    popupHost = { visible, _, hostContent ->
                                        hostOverlay = if (visible) {
                                            {
                                                CompositionLocalProvider(LocalBackdrop provides imageBackdrop) {
                                                    hostContent()
                                                }
                                            }
                                        } else {
                                            null
                                        }
                                    },
                                    entries = listOf(
                                        DropdownEntry(
                                            items = listOf(
                                                DropdownItem(
                                                    text = "Trigger",
                                                    hint = {
                                                        Box(
                                                            Modifier
                                                                .size(96.dp, 36.dp)
                                                                .background(primaryMarkerColor),
                                                        )
                                                    },
                                                    children = listOf(
                                                        DropdownItem(text = ""),
                                                        DropdownItem(text = ""),
                                                        DropdownItem(text = ""),
                                                    ),
                                                ),
                                                DropdownItem(
                                                    text = "",
                                                    hint = {
                                                        Box(
                                                            Modifier
                                                                .size(96.dp, 36.dp)
                                                                .background(primaryMarkerColor),
                                                        )
                                                    },
                                                ),
                                                DropdownItem(
                                                    text = "",
                                                    hint = {
                                                        Box(
                                                            Modifier
                                                                .size(96.dp, 36.dp)
                                                                .background(primaryMarkerColor),
                                                        )
                                                    },
                                                ),
                                            ),
                                        ),
                                    ),
                                    onDismissRequest = {},
                                    dropdownColors = DropdownDefaults.dropdownColors(),
                                    alignment = PopupPositionProvider.Align.BottomEnd,
                                    collapseOnSelection = false,
                                    enableGlass = true,
                                )
                            }
                        }
                        hostOverlay?.invoke()
                    }
                }
            }
            waitForIdle()
            onNodeWithText("Trigger").performClick()
            mainClock.advanceTimeBy(700)
            waitForIdle()

            val secondaryHeader = onAllNodesWithText("Trigger")
                .fetchSemanticsNodes()
                .maxBy { it.boundsInRoot.top }
                .boundsInRoot
            val pixels = onRoot().captureToImage().toPixelMap()
            val sampleX = (secondaryHeader.right - 48f).toInt().coerceIn(0, pixels.width - 1)
            val sampleY = (secondaryHeader.bottom + 24f).toInt().coerceIn(0, pixels.height - 1)
            result = pixels[sampleX, sampleY]
        }
        return result
    }

    /**
     * While no submenu is expanded, the primary menu's capture LayerBackdrop must have zero active
     * consumers so LayerBackdropNode stays in direct drawContent() passthrough with zero offscreen
     * cost. Expanding a submenu activates it; collapsing returns it to idle.
     */
    @Test
    fun primaryCaptureLayerStaysIdleWithoutConsumersUntilSecondaryExpands() = runSkikoComposeUiTest(
        size = Size(420f, 640f),
        density = Density(1f),
    ) {
        var primaryLayerSampled by mutableStateOf(false)

        setContent {
            COUITheme {
                val pageBackdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().layerBackdrop(pageBackdrop).background(Color.White))
                    CompositionLocalProvider(LocalBackdrop provides pageBackdrop) {
                        Scaffold(containerColor = Color.Transparent) {
                            Box(
                                Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.BottomEnd,
                            ) {
                                Box(Modifier.size(48.dp)) {
                                    OverlayCascadingListPopup(
                                        show = true,
                                        entries = listOf(
                                            DropdownEntry(
                                                items = listOf(
                                                    DropdownItem(
                                                        text = "Quality",
                                                        hint = {
                                                            Box(
                                                                Modifier
                                                                    .size(8.dp)
                                                                    .testTag("sampling-probe")
                                                                    .onEnclosingBackdropSampling {
                                                                        primaryLayerSampled = it
                                                                    },
                                                            )
                                                        },
                                                    ),
                                                    DropdownItem(
                                                        text = "More",
                                                        children = listOf(
                                                            DropdownItem(text = "Option A"),
                                                            DropdownItem(text = "Option B"),
                                                        ),
                                                    ),
                                                ),
                                            ),
                                        ),
                                        onDismissRequest = {},
                                        alignment = PopupPositionProvider.Align.BottomEnd,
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

        assertFalse(
            primaryLayerSampled,
            "Primary capture LayerBackdrop must have no active consumer while submenu is collapsed",
        )

        onNodeWithText("More").performClick()
        mainClock.advanceTimeBy(700)
        waitForIdle()
        assertTrue(
            primaryLayerSampled,
            "Expanding the secondary menu must attach a consumer to the primary capture LayerBackdrop",
        )

        // Tap outside the popup to collapse the secondary menu and let the collapse spring settle.
        onRoot().performTouchInput {
            down(Offset(10f, 10f))
            up()
        }
        mainClock.advanceTimeBy(1_200)
        waitForIdle()
        assertFalse(
            primaryLayerSampled,
            "Collapsing the secondary menu must release the primary capture LayerBackdrop back to idle",
        )
    }

    /**
     * When a tall submenu pushes the primary menu upward (primaryShift.y < 0), the tight
     * PrimaryBackdropCaptureContainer must expand its top margin to include the upward shift so
     * the primary menu's top edge is neither clipped on screen nor clipped in the recorded layer.
     */
    @Test
    fun primaryMenuUpwardShiftRemainsVisibleWithoutTopClippingInCaptureLayer() = runSkikoComposeUiTest(
        size = Size(420f, 520f),
        density = Density(1f),
    ) {
        var topRowBounds = Rect.Zero
        setContent {
            COUITheme {
                val pageBackdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    // Pure Black background so the frosted white primary card stands out sharply.
                    Box(Modifier.fillMaxSize().layerBackdrop(pageBackdrop).background(Color.Black))
                    CompositionLocalProvider(LocalBackdrop provides pageBackdrop) {
                        Scaffold(containerColor = Color.Transparent) {
                            Box(
                                Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.BottomEnd,
                            ) {
                                Box(Modifier.size(48.dp)) {
                                    OverlayCascadingListPopup(
                                        show = true,
                                        entries = listOf(
                                            DropdownEntry(
                                                items = listOf(
                                                    DropdownItem(
                                                        text = "TopRow",
                                                        hint = {
                                                            Box(
                                                                Modifier
                                                                    .size(64.dp, 24.dp)
                                                                    .onGloballyPositioned {
                                                                        if (topRowBounds == Rect.Zero) {
                                                                            topRowBounds = it.boundsInRoot()
                                                                        }
                                                                    }
                                                                    .background(Color.Yellow),
                                                            )
                                                        },
                                                    ),
                                                    DropdownItem(
                                                        text = "TallSub",
                                                        children = (1..7).map { i ->
                                                            DropdownItem(text = "SubItem $i")
                                                        },
                                                    ),
                                                ),
                                            ),
                                        ),
                                        onDismissRequest = {},
                                        alignment = PopupPositionProvider.Align.BottomEnd,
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
        val initialTopY = topRowBounds.top
        assertTrue(initialTopY > 200f, "Primary top row should start in lower half, got $initialTopY")

        onNodeWithText("TallSub").performClick()
        mainClock.advanceTimeBy(700)
        waitForIdle()

        // Find the shifted TopRow bounds; a 7-item submenu pushes the 2-row primary card upward
        // above its initial top edge.
        val shiftedTopBounds = onNodeWithText("TopRow").fetchSemanticsNode().boundsInRoot
        assertTrue(
            shiftedTopBounds.top < initialTopY - 20f,
            "Tall submenu must push primary menu upward (initialTop=$initialTopY, shiftedTop=${shiftedTopBounds.top})",
        )

        // The shifted primary card's top band (above the secondary menu) must still be rendered
        // bright over the black background instead of being clipped away by the capture container.
        val pixels = onRoot().captureToImage().toPixelMap()
        val sampleX = (shiftedTopBounds.center.x).toInt().coerceIn(0, pixels.width - 1)
        val sampleY = (shiftedTopBounds.top + 8f).toInt().coerceIn(0, pixels.height - 1)
        val topCardPixel = pixels[sampleX, sampleY]
        assertTrue(
            topCardPixel.red > 0.25f && topCardPixel.green > 0.25f && topCardPixel.blue > 0.25f,
            "Shifted primary card top must remain visible and unclipped above its original top, got $topCardPixel at ($sampleX, $sampleY)",
        )
    }

    private companion object {
        val TestDropdownColors = DropdownColors(
            contentColor = Color.Black,
            summaryColor = Color.Gray,
            containerColor = Color.Transparent,
            selectedContentColor = Color.Black,
            selectedSummaryColor = Color.Black,
            selectedContainerColor = Color.Transparent,
            selectedIndicatorColor = Color.Black,
        )
    }
}
