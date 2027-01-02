// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalTestApi::class)

package io.github.suqi8.coui.kmp.layout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.overlay.OverlayCascadingListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CascadingDynamicSubmenuTest {
    @Test
    fun expandedSubmenuRefreshesInPlaceAndSurvivesEntriesShrinkOnCollapse() = runSkikoComposeUiTest(
        size = Size(420f, 760f),
        density = Density(1f),
    ) {
        var clickedLatency by mutableStateOf("")
        var entries by mutableStateOf(
            listOf(
                DropdownEntry(
                    items = listOf(
                        DropdownItem(text = "Quality"),
                        DropdownItem(
                            text = "Switch CDN",
                            summary = "Idle",
                            children = listOf(
                                DropdownItem(
                                    text = "Node 1",
                                    summary = "Pending",
                                    onClick = { clickedLatency = "old" },
                                ),
                                DropdownItem(text = "Node 2", summary = "Pending"),
                            ),
                        ),
                    ),
                ),
            ),
        )

        setContent {
            COUITheme {
                Scaffold {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.BottomEnd) {
                        Box(Modifier.size(48.dp)) {
                            OverlayCascadingListPopup(
                                show = true,
                                entries = entries,
                                onDismissRequest = {},
                                alignment = PopupPositionProvider.Align.BottomEnd,
                                collapseOnSelection = false,
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()

        onNodeWithText("Switch CDN").performClick()
        mainClock.advanceTimeBy(600)
        assertEquals(2, onAllNodesWithText("Pending").fetchSemanticsNodes().size / 2)

        // Mutate entries with new DropdownItem instances (new text/summary/hint/onClick).
        entries = listOf(
            DropdownEntry(
                items = listOf(
                    DropdownItem(text = "Quality"),
                    DropdownItem(
                        text = "Switch CDN",
                        summary = "Fastest 28ms",
                        children = listOf(
                            DropdownItem(
                                text = "Node 1",
                                summary = "28ms",
                                hint = { Text("Fast") },
                                onClick = { clickedLatency = "28ms" },
                            ),
                            DropdownItem(text = "Node 2", summary = "95ms"),
                        ),
                    ),
                ),
            ),
        )
        waitForIdle()

        // Both probe and placed secondary reflect the updated summary and hint without collapsing.
        assertEquals(2, onAllNodesWithText("28ms").fetchSemanticsNodes().size)
        assertEquals(2, onAllNodesWithText("95ms").fetchSemanticsNodes().size)
        assertEquals(2, onAllNodesWithText("Fast").fetchSemanticsNodes().size)

        // Clicking the placed row invokes the newly updated callback.
        val placedNode1 = onAllNodesWithText("Node 1").fetchSemanticsNodes().maxBy { it.boundsInRoot.top }
        onRoot().performTouchInput {
            down(placedNode1.boundsInRoot.center)
            up()
        }
        waitForIdle()
        assertEquals("28ms", clickedLatency)

        // Start collapsing by tapping outside the popup and shrink entries mid-collapse:
        // LastDisplayedTrigger fallback must keep the collapse animation finishing cleanly.
        mainClock.autoAdvance = false
        onRoot().performTouchInput {
            down(Offset(10f, 10f))
            advanceEventTime(50)
            up()
        }
        mainClock.advanceTimeBy(80)
        entries = listOf(DropdownEntry(items = listOf(DropdownItem(text = "Quality"))))
        mainClock.advanceTimeBy(1_200)
        assertEquals(0, onAllNodesWithText("28ms").fetchSemanticsNodes().size)
    }

    @Test
    fun secondaryMinWidthAndStickyHeaderTrailingPinHeaderAndAlignTrailingSlot() = runSkikoComposeUiTest(
        size = Size(420f, 520f),
        density = Density(1f),
    ) {
        var speedTestClicks by mutableIntStateOf(0)
        val cdnChildren = (1..21).map { i ->
            DropdownItem(
                text = "CDN Line $i",
                summary = if (i == 1) "42ms" else null,
                selected = i == 1,
            )
        }
        var entries by mutableStateOf(
            listOf(
                DropdownEntry(
                    items = listOf(
                        DropdownItem(
                            text = "Switch CDN",
                            summary = "Very long live speed test status text that should ellipsize cleanly",
                            children = cdnChildren,
                        ),
                        DropdownItem(
                            text = "Aspect Ratio",
                            children = listOf(
                                DropdownItem(text = "Fit"),
                                DropdownItem(text = "Fill"),
                            ),
                        ),
                    ),
                ),
            ),
        )

        setContent {
            COUITheme {
                Scaffold {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.BottomEnd) {
                        Box(Modifier.size(48.dp)) {
                            OverlayCascadingListPopup(
                                show = true,
                                entries = entries,
                                onDismissRequest = {},
                                alignment = PopupPositionProvider.Align.BottomEnd,
                                collapseOnSelection = false,
                                maxHeight = 300.dp,
                                secondaryMinWidth = { trigger ->
                                    if (trigger.text == "Switch CDN") ListPopupDefaults.MaxWidth else null
                                },
                                secondaryHeaderTrailing = { trigger ->
                                    if (trigger.text == "Switch CDN") {
                                        {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .testTag("speed_test_btn")
                                                    .semantics { contentDescription = "SpeedTest" }
                                                    .clickable(
                                                        interactionSource = null,
                                                        indication = null,
                                                        onClick = { speedTestClicks++ },
                                                    ),
                                            )
                                        }
                                    } else {
                                        null
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()

        // Expand CDN submenu.
        onNodeWithText("Switch CDN").performClick()
        mainClock.advanceTimeBy(600)

        // Probe skips invoking the caller's trailing composable, so only one button exists.
        val trailingBoundsBefore = onNodeWithTag("speed_test_btn").fetchSemanticsNode().boundsInRoot
        assertEquals(24f, trailingBoundsBefore.width, 0.5f)
        assertEquals(24f, trailingBoundsBefore.height, 0.5f)

        // Placed child row has exact 256dp width (ListPopupDefaults.MaxWidth) and trailing button
        // right edge sits at row.right - InsideHorizontalPadding (20dp).
        val placedRow1Bounds = onAllNodesWithText("CDN Line 1")
            .fetchSemanticsNodes()
            .maxBy { it.boundsInRoot.top }
            .boundsInRoot
        assertEquals(256f, placedRow1Bounds.width, 0.5f)
        val expectedTrailingCenterX = placedRow1Bounds.right - 20f - 12f
        assertTrue(
            abs(trailingBoundsBefore.center.x - expectedTrailingCenterX) < 1f,
            "Trailing slot centerX (${trailingBoundsBefore.center.x}) must align with check column ($expectedTrailingCenterX)",
        )

        // Tapping the trailing action button triggers it without collapsing the submenu.
        onNodeWithContentDescription("SpeedTest").performClick()
        waitForIdle()
        assertEquals(1, speedTestClicks)
        assertTrue(onAllNodesWithText("CDN Line 1").fetchSemanticsNodes().isNotEmpty())

        // Scroll the 21-item list downward; header & trailing button stay pinned at the exact same Y.
        val listCenter = Offset(placedRow1Bounds.center.x, placedRow1Bounds.bottom + 40f)
        onRoot().performTouchInput {
            swipeUp(
                startY = listCenter.y + 80f,
                endY = listCenter.y - 120f,
            )
        }
        waitForIdle()
        val trailingBoundsAfterScroll = onNodeWithTag("speed_test_btn").fetchSemanticsNode().boundsInRoot
        assertEquals(trailingBoundsBefore.top, trailingBoundsAfterScroll.top, 0.5f)

        // Updating summaries keeps the scroll position and the 256dp card width stable with zero
        // horizontal jitter (CDN Line 1 stays scrolled above the viewport while visible rows below
        // reflect the updated latency in place).
        val visibleIndexAfterScroll = (1..21).first { i ->
            onAllNodesWithText("CDN Line $i")
                .fetchSemanticsNodes()
                .any { it.boundsInRoot.width > 0f && it.boundsInRoot.top > trailingBoundsAfterScroll.bottom }
        }
        assertTrue(visibleIndexAfterScroll > 1, "Swipe must scroll past CDN Line 1")

        entries = listOf(
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = "Switch CDN",
                        summary = "Done 21/21 · 18ms",
                        children = cdnChildren.mapIndexed { idx, child ->
                            child.copy(summary = "${18 + idx * 5}ms")
                        },
                    ),
                    DropdownItem(
                        text = "Aspect Ratio",
                        children = listOf(
                            DropdownItem(text = "Fit"),
                            DropdownItem(text = "Fill"),
                        ),
                    ),
                ),
            ),
        )
        waitForIdle()
        val expectedSummary = "${18 + (visibleIndexAfterScroll - 1) * 5}ms"
        val placedRowAfterUpdate = onAllNodesWithText(expectedSummary)
            .fetchSemanticsNodes()
            .filter { it.boundsInRoot.width > 0f }
            .maxBy { it.boundsInRoot.top }
        assertEquals(256f, placedRowAfterUpdate.boundsInRoot.width, 0.5f)
        assertEquals(
            placedRow1Bounds.left,
            placedRowAfterUpdate.boundsInRoot.left,
            0.5f,
        )
        // Scroll position must not reset back to row 1 on live entries update.
        val row1StillHidden = onAllNodesWithText("CDN Line 1")
            .fetchSemanticsNodes()
            .none { it.boundsInRoot.width > 0f && it.boundsInRoot.top > trailingBoundsAfterScroll.bottom }
        assertTrue(row1StillHidden, "Live entries update must preserve submenu scroll position")
    }
}
