// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class FlowLayoutTest {

    @Test
    fun defaultFlowLayoutWithSingleChildLaysOutAndPlacesChild() = runSkikoComposeUiTest(
        size = Size(300f, 300f),
        density = Density(1f),
    ) {
        setContent {
            FlowLayout(
                modifier = Modifier
                    .width(200.dp)
                    .testTag("flow"),
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp, 32.dp)
                        .testTag("chip-0"),
                )
            }
        }
        waitForIdle()

        val flowBounds = onNodeWithTag("flow").fetchSemanticsNode().boundsInRoot
        val chipBounds = onNodeWithTag("chip-0").fetchSemanticsNode().boundsInRoot
        assertEquals(32f, flowBounds.height, 0.5f)
        assertTrue(flowBounds.height > 0f)
        assertEquals(0f, chipBounds.left, 0.5f)
        assertEquals(0f, chipBounds.top, 0.5f)
        assertEquals(80f, chipBounds.width, 0.5f)
        assertEquals(32f, chipBounds.height, 0.5f)
        onNodeWithTag("chip-0").assertIsDisplayed()
    }

    @Test
    fun defaultFlowLayoutWithMultipleChildrenLaysOutAllChildren() = runSkikoComposeUiTest(
        size = Size(400f, 400f),
        density = Density(1f),
    ) {
        setContent {
            FlowLayout(
                modifier = Modifier
                    .width(300.dp)
                    .testTag("flow"),
                itemSpacing = 8.dp,
                lineSpacing = 8.dp,
            ) {
                repeat(5) { index ->
                    Box(
                        modifier = Modifier
                            .size(100.dp, 28.dp)
                            .testTag("chip-$index"),
                    )
                }
            }
        }
        waitForIdle()

        val flowBounds = onNodeWithTag("flow").fetchSemanticsNode().boundsInRoot
        // 5 chips of 100dp with 8dp gap in 300dp container wrap into 3 rows: 28 * 3 + 8 * 2 = 100.
        assertEquals(100f, flowBounds.height, 0.5f)
        repeat(5) { index ->
            val node = onNodeWithTag("chip-$index")
            node.assertIsDisplayed()
            val bounds = node.fetchSemanticsNode().boundsInRoot
            assertEquals(100f, bounds.width, 0.5f)
            assertEquals(28f, bounds.height, 0.5f)
        }
    }

    @Test
    fun flowLayoutWithExpandAndFoldButtonsFoldsAndExpandsWithoutDroppingChips() = runSkikoComposeUiTest(
        size = Size(300f, 300f),
        density = Density(1f),
    ) {
        val widths = listOf(60.dp, 60.dp, 60.dp, 80.dp, 70.dp)
        setContent {
            FlowLayout(
                modifier = Modifier
                    .width(200.dp)
                    .testTag("flow"),
                itemSpacing = 10.dp,
                lineSpacing = 8.dp,
                maxRowFolded = 1,
                expandButton = { onClick ->
                    Box(
                        modifier = Modifier
                            .size(30.dp, 28.dp)
                            .testTag("expand")
                            .clickable(onClick = onClick),
                    )
                },
                foldButton = { onClick ->
                    Box(
                        modifier = Modifier
                            .size(30.dp, 28.dp)
                            .testTag("fold")
                            .clickable(onClick = onClick),
                    )
                },
            ) {
                widths.forEachIndexed { index, width ->
                    Box(
                        modifier = Modifier
                            .size(width, 28.dp)
                            .testTag("chip-$index"),
                    )
                }
            }
        }
        waitForIdle()

        // Folded to 1 row: expand button sits on row 0; chip-4 is beyond the folded height.
        assertEquals(28f, onNodeWithTag("flow").fetchSemanticsNode().boundsInRoot.height, 0.5f)
        onNodeWithTag("expand").assertIsDisplayed()
        assertEquals(0f, onNodeWithTag("expand").fetchSemanticsNode().boundsInRoot.top, 0.5f)
        onNodeWithTag("chip-4").assertIsNotDisplayed()

        // Expand: rows are [60, 60, 60] and [80, 70, fold].
        // 80 + 10 + 70 + 10 + 30 = 200 <= 200, so fold stays on row 1 (height = 28 + 8 + 28 = 64).
        onNodeWithTag("expand").performClick()
        mainClock.advanceTimeBy(1_000L)
        waitForIdle()

        assertEquals(64f, onNodeWithTag("flow").fetchSemanticsNode().boundsInRoot.height, 0.5f)
        repeat(5) { index ->
            onNodeWithTag("chip-$index").assertIsDisplayed()
        }
        onNodeWithTag("fold").assertIsDisplayed()

        // Fold back to 1 row.
        onNodeWithTag("fold").performClick()
        mainClock.advanceTimeBy(1_000L)
        waitForIdle()

        assertEquals(28f, onNodeWithTag("flow").fetchSemanticsNode().boundsInRoot.height, 0.5f)
        onNodeWithTag("expand").assertIsDisplayed()
        onNodeWithTag("chip-4").assertIsNotDisplayed()
    }

    @Test
    fun flowLayoutButtonWrapperIsolatesEmptyAndMultipleButtonNodes() = runSkikoComposeUiTest(
        size = Size(300f, 300f),
        density = Density(1f),
    ) {
        setContent {
            FlowLayout(
                modifier = Modifier
                    .width(200.dp)
                    .testTag("empty-btn-flow"),
                itemSpacing = 8.dp,
                lineSpacing = 8.dp,
                expandButton = {},
            ) {
                repeat(3) { index ->
                    Box(
                        modifier = Modifier
                            .size(60.dp, 28.dp)
                            .testTag("empty-chip-$index"),
                    )
                }
            }

            FlowLayout(
                modifier = Modifier
                    .width(200.dp)
                    .testTag("multi-btn-flow"),
                itemSpacing = 8.dp,
                lineSpacing = 8.dp,
                maxRowFolded = 1,
                expandButton = {
                    Box(Modifier.size(16.dp, 28.dp).testTag("btn-part-a"))
                    Box(Modifier.size(16.dp, 28.dp).testTag("btn-part-b"))
                },
            ) {
                repeat(4) { index ->
                    Box(
                        modifier = Modifier
                            .size(60.dp, 28.dp)
                            .testTag("multi-chip-$index"),
                    )
                }
            }
        }
        waitForIdle()

        repeat(3) { index ->
            onNodeWithTag("empty-chip-$index").assertIsDisplayed()
        }
        onNodeWithTag("multi-chip-0").assertIsDisplayed()
        onNodeWithTag("multi-chip-1").assertIsDisplayed()
        onNodeWithTag("btn-part-a").assertIsDisplayed()
        onNodeWithTag("btn-part-b").assertIsDisplayed()
    }

    @Test
    fun maxRowsZeroShowsAllRows() = runSkikoComposeUiTest(
        size = Size(400f, 400f),
        density = Density(1f),
    ) {
        setContent {
            FlowLayout(
                modifier = Modifier
                    .width(200.dp)
                    .testTag("flow"),
                itemSpacing = 8.dp,
                lineSpacing = 8.dp,
                maxRows = 0,
            ) {
                repeat(6) { index ->
                    Box(
                        modifier = Modifier
                            .size(90.dp, 28.dp)
                            .testTag("chip-$index"),
                    )
                }
            }
        }
        waitForIdle()

        // 6 chips of 90dp with 8dp gap in 200dp container wrap into 3 rows: 28 * 3 + 8 * 2 = 100.
        assertEquals(100f, onNodeWithTag("flow").fetchSemanticsNode().boundsInRoot.height, 0.5f)
        repeat(6) { index ->
            onNodeWithTag("chip-$index").assertIsDisplayed()
        }
    }
}
