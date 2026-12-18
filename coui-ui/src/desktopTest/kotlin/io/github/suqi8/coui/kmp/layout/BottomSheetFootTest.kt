// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A ColorOS 17 panel's content ends flush with the screen edge.
 *
 * The platform pads the panel frame by 60dp, but its behavior parks those 60dp below the screen,
 * so nothing of them shows. The sheet used to add them as visible padding, which lifted every
 * panel — and the button at its foot — 60dp above where the system puts it.
 */
@OptIn(ExperimentalTestApi::class)
class BottomSheetFootTest {

    @Test
    fun theContentEndsAtTheWindowBottomByDefault() = runSkikoComposeUiTest(
        size = Size(WIDTH_PX, HEIGHT_PX),
        density = Density(1f),
    ) {
        setContent {
            COUITheme {
                BottomSheetContentLayout(
                    show = true,
                    backgroundColor = Color.White,
                    cornerRadius = 16.dp,
                    sheetMaxWidth = 10_000.dp,
                    outsideMargin = DpSize(0.dp, 0.dp),
                    insideMargin = DpSize(0.dp, 0.dp),
                    dragHandleColor = Color.Gray,
                    popupHost = { visible, content -> if (visible) content() },
                    topInset = 0.dp,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .testTag("content"),
                    )
                }
            }
        }
        waitForIdle()

        val contentBottomPx = onNodeWithTag("content").fetchSemanticsNode().boundsInRoot.bottom
        assertEquals(HEIGHT_PX, contentBottomPx, 1f, "the content's foot sits on the window bottom")
    }

    @Test
    fun zeroPanelPaddingBottomDoesNotSubscribeToIme() = runSkikoComposeUiTest(
        size = Size(WIDTH_PX, HEIGHT_PX),
        density = Density(1f),
    ) {
        val imeBottomPx = mutableIntStateOf(0)
        var imeProviderCalls = 0
        var recompositions = 0
        val fakeImeInsets = object : WindowInsets {
            override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int = 0

            override fun getTop(density: Density): Int = 0

            override fun getRight(density: Density, layoutDirection: LayoutDirection): Int = 0

            override fun getBottom(density: Density): Int = imeBottomPx.intValue
        }

        setContent {
            SideEffect { recompositions++ }
            val modifier = bottomSheetFootPaddingModifier(
                insideMarginBottom = 12.dp,
                panelPaddingBottom = 0.dp,
                imeInsetsProvider = {
                    imeProviderCalls++
                    fakeImeInsets
                },
            )
            Box(modifier = Modifier.testTag("wrapper").then(modifier)) {
                Box(Modifier.fillMaxWidth().height(100.dp).testTag("inner"))
            }
        }
        waitForIdle()
        val initialRecompositions = recompositions
        assertEquals(0, imeProviderCalls, "panelPaddingBottom <= 0.dp must not read WindowInsets.ime")
        assertEquals(112f, onNodeWithTag("wrapper").fetchSemanticsNode().boundsInRoot.height, 0.5f)

        for (px in listOf(40, 120, 260, 120, 0)) {
            imeBottomPx.intValue = px
            waitForIdle()
        }
        assertEquals(initialRecompositions, recompositions, "IME animation frames must trigger 0 recompositions")
        assertEquals(112f, onNodeWithTag("wrapper").fetchSemanticsNode().boundsInRoot.height, 0.5f)
    }

    @Test
    fun positivePanelPaddingBottomDefersImeCheckToLayoutWithoutRecomposition() = runSkikoComposeUiTest(
        size = Size(WIDTH_PX, HEIGHT_PX),
        density = Density(1f),
    ) {
        val imeBottomPx = mutableIntStateOf(0)
        var recompositions = 0
        val fakeImeInsets = object : WindowInsets {
            override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int = 0

            override fun getTop(density: Density): Int = 0

            override fun getRight(density: Density, layoutDirection: LayoutDirection): Int = 0

            override fun getBottom(density: Density): Int = imeBottomPx.intValue
        }

        setContent {
            SideEffect { recompositions++ }
            val modifier = bottomSheetFootPaddingModifier(
                insideMarginBottom = 12.dp,
                panelPaddingBottom = 24.dp,
                imeInsetsProvider = { fakeImeInsets },
            )
            Box(modifier = Modifier.testTag("wrapper").then(modifier)) {
                Box(Modifier.fillMaxWidth().height(100.dp).testTag("inner"))
            }
        }
        waitForIdle()
        val initialRecompositions = recompositions
        assertEquals(136f, onNodeWithTag("wrapper").fetchSemanticsNode().boundsInRoot.height, 0.5f)

        for (px in listOf(40, 120, 260, 120)) {
            imeBottomPx.intValue = px
            waitForIdle()
            assertEquals(112f, onNodeWithTag("wrapper").fetchSemanticsNode().boundsInRoot.height, 0.5f)
        }
        imeBottomPx.intValue = 0
        waitForIdle()
        assertEquals(136f, onNodeWithTag("wrapper").fetchSemanticsNode().boundsInRoot.height, 0.5f)
        assertEquals(
            initialRecompositions,
            recompositions,
            "IME animation frames must trigger 0 recompositions even when panelPaddingBottom > 0.dp",
        )
    }

    @Test
    fun sheetHeightChangesDoNotRecomposeBottomSheetPanelContent() = runSkikoComposeUiTest(
        size = Size(WIDTH_PX, HEIGHT_PX),
        density = Density(1f),
    ) {
        val contentHeightDp = mutableIntStateOf(160)
        var panelBodyRecompositions = 0

        setContent {
            COUITheme {
                BottomSheetContentLayout(
                    show = true,
                    backgroundColor = Color.White,
                    cornerRadius = 16.dp,
                    sheetMaxWidth = 10_000.dp,
                    outsideMargin = DpSize(0.dp, 0.dp),
                    insideMargin = DpSize(0.dp, 0.dp),
                    dragHandleColor = Color.Gray,
                    popupHost = { visible, content -> if (visible) content() },
                    topInset = 0.dp,
                    panelPaddingBottom = 0.dp,
                ) {
                    SideEffect { panelBodyRecompositions++ }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(contentHeightDp.intValue.dp)
                            .testTag("resizable"),
                    )
                }
            }
        }
        waitForIdle()
        val baseline = panelBodyRecompositions

        for (h in listOf(200, 240, 280, 200)) {
            contentHeightDp.intValue = h
            waitForIdle()
        }
        // Only the child reading `contentHeightDp` should recompose (once per height change), never
        // an extra pass bounced back from `onGloballyPositioned { sheetHeightPx.intValue = ... }`.
        assertEquals(
            baseline + 4,
            panelBodyRecompositions,
            "sheetHeightPx updates from onGloballyPositioned must not trigger extra recompositions",
        )
    }

    private companion object {
        const val WIDTH_PX = 400f
        const val HEIGHT_PX = 800f
    }
}
