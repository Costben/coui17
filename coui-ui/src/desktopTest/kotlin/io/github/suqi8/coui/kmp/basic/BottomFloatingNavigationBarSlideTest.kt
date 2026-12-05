// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.basic.Check
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.darkColorScheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Hollow square border: center `(12, 12)` stays transparent so it reads as linear/unfilled. */
private val LinearSquareIcon: ImageVector = ImageVector.Builder(
    name = "LinearSquare",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
        moveTo(0f, 0f)
        lineTo(24f, 0f)
        lineTo(24f, 24f)
        lineTo(0f, 24f)
        close()
        moveTo(4f, 4f)
        lineTo(4f, 20f)
        lineTo(20f, 20f)
        lineTo(20f, 4f)
        close()
    }
}.build()

/** Solid square: center `(12, 12)` is opaque so switching from linear to filled is observable in pixels. */
private val FilledSquareIcon: ImageVector = ImageVector.Builder(
    name = "FilledSquare",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
        moveTo(0f, 0f)
        lineTo(24f, 0f)
        lineTo(24f, 24f)
        lineTo(0f, 24f)
        close()
    }
}.build()

@OptIn(ExperimentalTestApi::class)
class BottomFloatingNavigationBarSlideTest {

    @Test
    fun slidingUnderIconsLightsUpFilledIconBeforeReleaseAndCommitsOnUp() = runSkikoComposeUiTest(
        size = Size(400f, 120f),
        density = Density(1f),
    ) {
        var selected by mutableIntStateOf(0)
        val clicks = mutableListOf<Int>()
        setContent {
            COUITheme(colors = darkColorScheme()) {
                Box(Modifier.fillMaxSize().background(Color.Blue), contentAlignment = Alignment.BottomCenter) {
                    BottomFloatingNavigationBar(
                        modifier = Modifier.testTag("bar"),
                        containerColor = Color.Blue,
                        backdrop = null,
                    ) {
                        repeat(3) { index ->
                            BottomFloatingNavigationBarItem(
                                selected = selected == index,
                                onClick = {
                                    clicks += index
                                    selected = index
                                },
                                icon = LinearSquareIcon,
                                selectedIcon = FilledSquareIcon,
                                label = "Tab $index",
                                modifier = Modifier.testTag("item$index"),
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()

        val first = onNodeWithTag("item0").getBoundsInRoot()
        val third = onNodeWithTag("item2").getBoundsInRoot()

        // Initially item 0 uses the filled icon (white center over blue capsule), item 2 uses linear (transparent center -> blue).
        assertTrue(iconCenterBrightness("item0") > 0.5f, "initial selected item must render filled icon")
        assertTrue(iconCenterBrightness("item2") < 0.2f, "initial unselected item must render hollow linear icon")

        // Slide horizontally along the lower portion of the item (below the icon, over the label/bottom margin).
        val slideY = with(density) { (first.bottom - 2.dp).toPx() }
        val startX = with(density) { ((first.left + first.right) / 2).toPx() }
        val endX = with(density) { ((third.left + third.right) / 2).toPx() }

        onRoot().performTouchInput {
            down(Offset(startX, slideY))
            moveTo(Offset((startX + endX) / 2f, slideY))
            moveTo(Offset(endX, slideY))
        }
        waitForIdle()

        // Before finger lifts: item 2 lights up (selected + filled icon) and item 0 dims back to linear.
        assertTrue(clicks.isEmpty(), "slide must not commit before release: $clicks")
        onNodeWithTag("item2").assertIsSelected()
        onNodeWithTag("item0").assertIsNotSelected()
        assertTrue(iconCenterBrightness("item2") > 0.5f, "dragged-over item must switch to filled icon before release")
        assertTrue(iconCenterBrightness("item0") < 0.2f, "previously selected item must revert to linear icon during slide")

        onRoot().performTouchInput { up() }
        waitForIdle()
        assertEquals(listOf(2), clicks)
        assertEquals(2, selected)
        onNodeWithTag("item2").assertIsSelected()
    }

    @Test
    fun aTapClicksOnceEvenWithSmallJitter() = runSkikoComposeUiTest(
        size = Size(400f, 120f),
        density = Density(1f),
    ) {
        var selected by mutableIntStateOf(0)
        val clicks = mutableListOf<Int>()
        setContent {
            COUITheme {
                Box(Modifier.width(400.dp)) {
                    BottomFloatingNavigationBar(modifier = Modifier.testTag("bar"), backdrop = null) {
                        repeat(3) { index ->
                            BottomFloatingNavigationBarItem(
                                selected = selected == index,
                                onClick = {
                                    clicks += index
                                    selected = index
                                },
                                icon = LinearSquareIcon,
                                selectedIcon = FilledSquareIcon,
                                label = "Tab $index",
                                modifier = Modifier.testTag("item$index"),
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()

        onNodeWithTag("item1").performTouchInput {
            down(center)
            moveBy(Offset(2f, 1f))
            up()
        }
        waitForIdle()
        assertEquals(listOf(1), clicks)
        onNodeWithTag("item1").assertIsSelected()
    }

    @Test
    fun slidingOverDisabledItemDoesNotSelectOrCommitIt() = runSkikoComposeUiTest(
        size = Size(400f, 120f),
        density = Density(1f),
    ) {
        var selected by mutableIntStateOf(0)
        val clicks = mutableListOf<Int>()
        setContent {
            COUITheme {
                Box(Modifier.width(400.dp)) {
                    BottomFloatingNavigationBar(modifier = Modifier.testTag("bar"), backdrop = null) {
                        repeat(3) { index ->
                            BottomFloatingNavigationBarItem(
                                selected = selected == index,
                                onClick = {
                                    clicks += index
                                    selected = index
                                },
                                icon = LinearSquareIcon,
                                selectedIcon = FilledSquareIcon,
                                label = "Tab $index",
                                enabled = index != 1,
                                modifier = Modifier.testTag("item$index"),
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()

        val first = onNodeWithTag("item0").getBoundsInRoot()
        val second = onNodeWithTag("item1").getBoundsInRoot()
        val y = with(density) { ((first.top + first.bottom) / 2).toPx() }
        onRoot().performTouchInput {
            down(Offset(with(density) { ((first.left + first.right) / 2).toPx() }, y))
            moveTo(Offset(with(density) { ((second.left + second.right) / 2).toPx() }, y))
        }
        waitForIdle()
        onNodeWithTag("item0").assertIsSelected()
        onNodeWithTag("item1").assertIsNotSelected()

        onRoot().performTouchInput { up() }
        waitForIdle()
        assertTrue(clicks.isEmpty(), "disabled item must not commit on release: $clicks")
    }

    @Test
    fun longPressOpensOverflowMenuWithoutFiringClick() = runSkikoComposeUiTest(
        size = Size(400f, 200f),
        density = Density(1f),
    ) {
        val clicks = mutableListOf<Int>()
        var menuRendered by mutableStateOf(false)
        setContent {
            COUITheme {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    BottomFloatingNavigationBar(modifier = Modifier.testTag("bar"), backdrop = null) {
                        repeat(2) { index ->
                            BottomFloatingNavigationBarItem(
                                selected = index == 0,
                                onClick = { clicks += index },
                                icon = COUIIcons.Basic.Check,
                                label = "Tab $index",
                                overflowMenu = if (index == 1) {
                                    {
                                        menuRendered = true
                                        NavigationPopupMenuItem(
                                            label = "Action",
                                            icon = COUIIcons.Basic.Check,
                                            onClick = {},
                                        )
                                    }
                                } else {
                                    null
                                },
                                modifier = Modifier.testTag("item$index"),
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()

        onNodeWithTag("item1").performTouchInput { longClick() }
        waitForIdle()
        assertTrue(menuRendered, "long press must still open overflowMenu")
        assertTrue(clicks.isEmpty(), "long press must not trigger tab click: $clicks")
    }

    @Test
    fun slideTakenOverByParentStillCommitsSelectedItem() = runSkikoComposeUiTest(
        size = Size(400f, 120f),
        density = Density(1f),
    ) {
        val clicks = mutableListOf<Int>()
        var steal = false
        setContent {
            COUITheme {
                Box(
                    Modifier
                        .width(400.dp)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (steal) event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } while (event.changes.any { it.pressed })
                            }
                        },
                ) {
                    BottomFloatingNavigationBar(modifier = Modifier.testTag("bar"), backdrop = null) {
                        repeat(3) { index ->
                            BottomFloatingNavigationBarItem(
                                selected = index == 0,
                                onClick = { clicks += index },
                                icon = LinearSquareIcon,
                                selectedIcon = FilledSquareIcon,
                                label = "Tab $index",
                                modifier = Modifier.testTag("item$index"),
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()

        val first = onNodeWithTag("item0").getBoundsInRoot()
        val second = onNodeWithTag("item1").getBoundsInRoot()
        val third = onNodeWithTag("item2").getBoundsInRoot()
        val y = with(density) { ((first.top + first.bottom) / 2).toPx() }
        onRoot().performTouchInput {
            down(Offset(with(density) { ((first.left + first.right) / 2).toPx() }, y))
            moveTo(Offset(with(density) { ((second.left + second.right) / 2).toPx() }, y))
        }
        waitForIdle()
        onNodeWithTag("item1").assertIsSelected()

        steal = true
        onRoot().performTouchInput {
            moveTo(Offset(with(density) { ((third.left + third.right) / 2).toPx() }, y))
        }
        waitForIdle()
        assertEquals(listOf(1), clicks)
    }

    @Test
    fun accessoryBarAlsoHighlightsAndCommitsOnSlide() = runSkikoComposeUiTest(
        size = Size(400f, 120f),
        density = Density(1f),
    ) {
        var selected by mutableIntStateOf(0)
        val clicks = mutableListOf<Int>()
        setContent {
            COUITheme(colors = darkColorScheme()) {
                Box(Modifier.fillMaxSize().background(Color.Blue), contentAlignment = Alignment.BottomCenter) {
                    BottomFloatingAccessoryNavigationBar(
                        modifier = Modifier.testTag("bar"),
                        containerColor = Color.Blue,
                        backdrop = null,
                        startAccessory = { Box(Modifier.fillMaxSize()) },
                    ) {
                        repeat(2) { index ->
                            BottomFloatingNavigationBarItem(
                                selected = selected == index,
                                onClick = {
                                    clicks += index
                                    selected = index
                                },
                                icon = LinearSquareIcon,
                                selectedIcon = FilledSquareIcon,
                                label = "Tab $index",
                                modifier = Modifier.testTag("item$index"),
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()

        val first = onNodeWithTag("item0").getBoundsInRoot()
        val second = onNodeWithTag("item1").getBoundsInRoot()
        val slideY = with(density) { (first.bottom - 2.dp).toPx() }
        val startX = with(density) { ((first.left + first.right) / 2).toPx() }
        val endX = with(density) { ((second.left + second.right) / 2).toPx() }

        onRoot().performTouchInput {
            down(Offset(startX, slideY))
            moveTo(Offset(endX, slideY))
        }
        waitForIdle()

        onNodeWithTag("item1").assertIsSelected()
        assertTrue(iconCenterBrightness("item1") > 0.5f, "accessory bar item must switch to filled icon during drag")
        assertTrue(clicks.isEmpty())

        onRoot().performTouchInput { up() }
        waitForIdle()
        assertEquals(listOf(1), clicks)
    }

    @Test
    fun iconCrossfadesGraduallyOnSlideWith200msEnterAnd100msExit() = runSkikoComposeUiTest(
        size = Size(400f, 120f),
        density = Density(1f),
    ) {
        var selected by mutableIntStateOf(0)
        setContent {
            COUITheme(colors = darkColorScheme()) {
                Box(Modifier.fillMaxSize().background(Color.Blue), contentAlignment = Alignment.BottomCenter) {
                    BottomFloatingNavigationBar(
                        modifier = Modifier.testTag("bar"),
                        containerColor = Color.Blue,
                        backdrop = null,
                    ) {
                        repeat(3) { index ->
                            BottomFloatingNavigationBarItem(
                                selected = selected == index,
                                onClick = { selected = index },
                                icon = LinearSquareIcon,
                                selectedIcon = FilledSquareIcon,
                                label = "Tab $index",
                                modifier = Modifier.testTag("item$index"),
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()

        val first = onNodeWithTag("item0").getBoundsInRoot()
        val third = onNodeWithTag("item2").getBoundsInRoot()
        val slideY = with(density) { (first.bottom - 2.dp).toPx() }
        val startX = with(density) { ((first.left + first.right) / 2).toPx() }
        val endX = with(density) { ((third.left + third.right) / 2).toPx() }

        mainClock.autoAdvance = false
        onRoot().performTouchInput {
            down(Offset(startX, slideY))
            moveTo(Offset(endX, slideY))
        }
        mainClock.advanceTimeByFrame()
        onNodeWithTag("item2").assertIsSelected()
        val initialTargetBrightness = iconCenterBrightness("item2")
        assertTrue(initialTargetBrightness < 0.2f, "entered item must start crossfade from 0 alpha, got $initialTargetBrightness")

        mainClock.advanceTimeBy(100L)
        mainClock.advanceTimeByFrame()
        val midEnterBrightness = iconCenterBrightness("item2")
        val exitedBrightness = iconCenterBrightness("item0")
        assertTrue(
            midEnterBrightness in 0.25f..0.7f,
            "at 100ms of 200ms enterFadeDuration, item2 center should be mid-fade, got $midEnterBrightness",
        )
        assertTrue(
            exitedBrightness < 0.2f,
            "at 100ms exitFadeDuration, outgoing item0 filled layer should have faded out, got $exitedBrightness",
        )

        mainClock.advanceTimeBy(120L)
        mainClock.advanceTimeByFrame()
        val settledBrightness = iconCenterBrightness("item2")
        assertTrue(settledBrightness > 0.7f, "after 200ms enterFadeDuration, item2 should be fully lit, got $settledBrightness")

        mainClock.autoAdvance = true
        onRoot().performTouchInput { up() }
        waitForIdle()
    }

    @Test
    fun customIconOverloadLightsUpCrossfadesAndCommitsOnSlide() = runSkikoComposeUiTest(
        size = Size(400f, 120f),
        density = Density(1f),
    ) {
        var selected by mutableIntStateOf(0)
        val clicks = mutableListOf<Int>()
        val shownStates = mutableMapOf<Int, Boolean>()
        val selectedAlphas = mutableMapOf<Int, Float>()
        val unselectedAlphas = mutableMapOf<Int, Float>()
        setContent {
            COUITheme(colors = darkColorScheme()) {
                Box(Modifier.fillMaxSize().background(Color.Blue), contentAlignment = Alignment.BottomCenter) {
                    BottomFloatingNavigationBar(
                        modifier = Modifier.testTag("bar"),
                        containerColor = Color.Blue,
                        backdrop = null,
                    ) {
                        repeat(3) { index ->
                            if (index == 1) {
                                BottomFloatingNavigationBarItem(
                                    selected = selected == index,
                                    onClick = {
                                        clicks += index
                                        selected = index
                                    },
                                    icon = LinearSquareIcon,
                                    selectedIcon = FilledSquareIcon,
                                    label = "Tab $index",
                                    modifier = Modifier.testTag("item$index"),
                                )
                            } else {
                                BottomFloatingNavigationBarItem(
                                    selected = selected == index,
                                    onClick = {
                                        clicks += index
                                        selected = index
                                    },
                                    label = "Tab $index",
                                    modifier = Modifier.testTag("item$index"),
                                ) { shownSelected, selectedAlpha, unselectedAlpha ->
                                    shownStates[index] = shownSelected
                                    selectedAlphas[index] = selectedAlpha
                                    unselectedAlphas[index] = unselectedAlpha
                                    Box(
                                        Modifier
                                            .size(BottomFloatingNavigationBarDefaults.IconSize)
                                            .graphicsLayer { alpha = unselectedAlpha }
                                            .background(Color.Blue),
                                    )
                                    Box(
                                        Modifier
                                            .size(BottomFloatingNavigationBarDefaults.IconSize)
                                            .graphicsLayer { alpha = selectedAlpha }
                                            .background(Color.White),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()

        assertEquals(true, shownStates[0])
        assertEquals(false, shownStates[2])
        assertTrue((selectedAlphas[0] ?: 0f) > 0.99f)
        assertTrue((unselectedAlphas[2] ?: 0f) > 0.99f)
        assertTrue(iconCenterBrightness("item0") > 0.7f)
        assertTrue(iconCenterBrightness("item2") < 0.2f)

        val first = onNodeWithTag("item0").getBoundsInRoot()
        val third = onNodeWithTag("item2").getBoundsInRoot()
        val slideY = with(density) { (first.bottom - 2.dp).toPx() }
        val startX = with(density) { ((first.left + first.right) / 2).toPx() }
        val endX = with(density) { ((third.left + third.right) / 2).toPx() }

        mainClock.autoAdvance = false
        onRoot().performTouchInput {
            down(Offset(startX, slideY))
            moveTo(Offset(endX, slideY))
        }
        mainClock.advanceTimeByFrame()

        assertTrue(clicks.isEmpty(), "slide must not commit before release: $clicks")
        onNodeWithTag("item2").assertIsSelected()
        onNodeWithTag("item0").assertIsNotSelected()
        assertEquals(true, shownStates[2])
        assertEquals(false, shownStates[0])
        assertTrue((selectedAlphas[2] ?: 1f) < 0.2f, "entered custom icon must start selectedAlpha near 0")
        assertTrue(iconCenterBrightness("item2") < 0.2f)

        mainClock.advanceTimeBy(100L)
        mainClock.advanceTimeByFrame()
        val midEnterAlpha = selectedAlphas[2] ?: 0f
        val midExitAlpha = selectedAlphas[0] ?: 1f
        val midUnselectedEnterAlpha = unselectedAlphas[0] ?: 0f
        assertTrue(midEnterAlpha in 0.25f..0.7f, "at 100ms, item2 selectedAlpha should be mid-fade, got $midEnterAlpha")
        assertTrue(midExitAlpha < 0.2f, "at 100ms, item0 selectedAlpha should have faded out, got $midExitAlpha")
        assertTrue(
            midUnselectedEnterAlpha in 0.25f..0.7f,
            "at 100ms, item0 unselectedAlpha should be mid-fade, got $midUnselectedEnterAlpha",
        )
        assertTrue(iconCenterBrightness("item2") in 0.25f..0.7f)
        assertTrue(iconCenterBrightness("item0") < 0.2f)

        mainClock.advanceTimeBy(120L)
        mainClock.advanceTimeByFrame()
        assertTrue((selectedAlphas[2] ?: 0f) > 0.95f, "after 200ms, item2 selectedAlpha should settle at 1")
        assertTrue((unselectedAlphas[0] ?: 0f) > 0.95f, "after 200ms, item0 unselectedAlpha should settle at 1")
        assertTrue(iconCenterBrightness("item2") > 0.7f)

        mainClock.autoAdvance = true
        onRoot().performTouchInput { up() }
        waitForIdle()
        assertEquals(listOf(2), clicks)
        assertEquals(2, selected)
        onNodeWithTag("item2").assertIsSelected()
    }

    @Test
    fun customIconOverloadLongClickUsesCallbackAndPopupContentWithoutFiringClick() = runSkikoComposeUiTest(
        size = Size(400f, 200f),
        density = Density(1f),
    ) {
        val clicks = mutableListOf<Int>()
        val longClicks = mutableListOf<Int>()
        var popupVisible by mutableStateOf(false)
        var overflowRendered by mutableStateOf(false)
        var capturedAnchorBounds by mutableStateOf<IntRect?>(null)
        setContent {
            COUITheme {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    BottomFloatingNavigationBar(modifier = Modifier.testTag("bar"), backdrop = null) {
                        BottomFloatingNavigationBarItem(
                            selected = true,
                            onClick = { clicks += 0 },
                            icon = COUIIcons.Basic.Check,
                            label = "Home",
                            modifier = Modifier.testTag("item0"),
                        )
                        BottomFloatingNavigationBarItem(
                            selected = false,
                            onClick = { clicks += 1 },
                            label = "Me",
                            modifier = Modifier.testTag("item1"),
                            overflowMenu = {
                                overflowRendered = true
                                NavigationPopupMenuItem(
                                    label = "Fallback",
                                    icon = COUIIcons.Basic.Check,
                                    onClick = {},
                                )
                            },
                            onLongClick = {
                                longClicks += 1
                                popupVisible = true
                            },
                            popupContent = {
                                if (popupVisible) {
                                    Popup(
                                        popupPositionProvider = object : PopupPositionProvider {
                                            override fun calculatePosition(
                                                anchorBounds: IntRect,
                                                windowSize: IntSize,
                                                layoutDirection: LayoutDirection,
                                                popupContentSize: IntSize,
                                            ): IntOffset {
                                                capturedAnchorBounds = anchorBounds
                                                return IntOffset(
                                                    x = anchorBounds.left,
                                                    y = (anchorBounds.top - popupContentSize.height).coerceAtLeast(0),
                                                )
                                            }
                                        },
                                    ) {
                                        Box(Modifier.testTag("customPopup").size(24.dp))
                                    }
                                }
                            },
                        ) { _, _, _ ->
                            Box(Modifier.size(BottomFloatingNavigationBarDefaults.IconSize).background(Color.Gray))
                        }
                    }
                }
            }
        }
        waitForIdle()

        val item1Bounds = onNodeWithTag("item1").getBoundsInRoot()
        onNodeWithTag("item1").performTouchInput { longClick() }
        waitForIdle()

        assertEquals(listOf(1), longClicks)
        assertTrue(clicks.isEmpty(), "long press must not trigger tab click: $clicks")
        assertFalse(overflowRendered, "popupContent/onLongClick must take precedence over overflowMenu")
        onNodeWithTag("customPopup").assertExists()
        val expectedAnchor = with(density) {
            IntRect(
                left = item1Bounds.left.toPx().roundToInt(),
                top = item1Bounds.top.toPx().roundToInt(),
                right = item1Bounds.right.toPx().roundToInt(),
                bottom = item1Bounds.bottom.toPx().roundToInt(),
            )
        }
        assertEquals(expectedAnchor, capturedAnchorBounds)

        // Subsequent tap on another tab still works normally.
        onNodeWithTag("item0").performTouchInput {
            down(center)
            up()
        }
        waitForIdle()
        assertEquals(listOf(0), clicks)
    }

    /** Samples luminance `(red + green) / 2` at the icon center `(itemCenterX, itemTop + 4dp + 12dp)` over the blue capsule. */
    private fun SkikoComposeUiTest.iconCenterBrightness(tag: String): Float {
        val bounds = onNodeWithTag(tag).getBoundsInRoot()
        val cx = with(density) { ((bounds.left + bounds.right) / 2).toPx() }.toInt()
        val cy = with(density) { (bounds.top + BottomFloatingNavigationBarDefaults.IconTopMargin + BottomFloatingNavigationBarDefaults.IconSize / 2).toPx() }.toInt()
        val pixels = onRoot().captureToImage().toPixelMap()
        // Average a 3x3 patch at the icon center; over pure blue background, white tint gives high red+green.
        var sum = 0f
        var count = 0
        for (dy in -1..1) {
            for (dx in -1..1) {
                val p = pixels[cx + dx, cy + dy]
                sum += (p.red + p.green) / 2f
                count++
            }
        }
        val avg = sum / count
        assertTrue(abs(avg) >= 0f)
        return avg
    }
}
