// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBlurEnabled
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TwoRowSegmentAndStickyTopAppBarTest {

    private val density = Density(1f)
    private val tolerance = 1e-3f

    private fun testPagerState(
        currentPage: Int,
        offsetFraction: Float,
        count: Int,
    ): PagerState = object : PagerState(
        currentPage = currentPage,
        currentPageOffsetFraction = offsetFraction,
    ) {
        override val pageCount: Int = count
    }

    @Test
    fun segmentBarHeightMatchesSumOfRowsAndGaps() {
        assertEquals(40.dp, TwoRowTopAppBarDefaults.SegmentSecondRowHeight)
        assertEquals(
            TwoRowTopAppBarDefaults.FirstRowHeight +
                TwoRowTopAppBarDefaults.SecondRowGap +
                40.dp +
                TwoRowTopAppBarDefaults.SecondRowBottom,
            TwoRowTopAppBarDefaults.segmentBarHeight(),
        )
        assertEquals(
            60.dp + TwoRowTopAppBarDefaults.SecondRowGap + 40.dp + TwoRowTopAppBarDefaults.SecondRowBottom,
            TwoRowTopAppBarDefaults.segmentBarHeight(firstRowHeight = 60.dp),
        )
    }

    @Test
    fun scrollPxExtractsFirstItemOffsetAndCapsPastFirstItem() {
        assertEquals(0f, TwoRowTopAppBarDefaults.scrollPx(LazyListState(0, 0)), tolerance)
        assertEquals(42f, TwoRowTopAppBarDefaults.scrollPx(LazyListState(0, 42)), tolerance)
        assertEquals(Float.MAX_VALUE, TwoRowTopAppBarDefaults.scrollPx(LazyListState(1, 0)))
        assertEquals(Float.MAX_VALUE, TwoRowTopAppBarDefaults.scrollPx(LazyListState(5, 18)))

        assertEquals(0f, TwoRowTopAppBarDefaults.scrollPx(LazyStaggeredGridState(0, 0)), tolerance)
        assertEquals(35f, TwoRowTopAppBarDefaults.scrollPx(LazyStaggeredGridState(0, 35)), tolerance)
        assertEquals(Float.MAX_VALUE, TwoRowTopAppBarDefaults.scrollPx(LazyStaggeredGridState(1, 0)))
        assertEquals(Float.MAX_VALUE, TwoRowTopAppBarDefaults.scrollPx(LazyStaggeredGridState(3, 12)))
    }

    @Test
    fun pagerScrollAlphaInterpolatesSmoothlyBetweenAdjacentPages() {
        // Default deadzone = 6dp (SecondRowBottom) + 16dp (ExtraHeight + 8dp) = 22dp, ramp = 56dp.
        // Page 0: 0px -> alpha 0f; Page 1: 78px -> alpha 1f; Page 2: 50px -> alpha 0.5f.
        val pageScroll = floatArrayOf(0f, 78f, 50f)

        assertEquals(
            0f,
            TwoRowTopAppBarDefaults.pagerScrollAlpha(
                pagerState = testPagerState(0, 0f, 0),
                pageCount = 0,
                density = density,
                scrollPxForPage = { 100f },
            ),
            tolerance,
        )
        assertEquals(
            0f,
            TwoRowTopAppBarDefaults.pagerScrollAlpha(
                pagerState = testPagerState(0, 0f, 3),
                pageCount = 3,
                density = density,
                scrollPxForPage = { pageScroll[it] },
            ),
            tolerance,
        )
        // Tiny sub-threshold offset stays at current page alpha.
        assertEquals(
            0f,
            TwoRowTopAppBarDefaults.pagerScrollAlpha(
                pagerState = testPagerState(0, 0.0005f, 3),
                pageCount = 3,
                density = density,
                scrollPxForPage = { pageScroll[it] },
            ),
            tolerance,
        )
        // Swiping forward from page 0 (0f) to page 1 (1f) by 0.25 -> 0.25f.
        assertEquals(
            0.25f,
            TwoRowTopAppBarDefaults.pagerScrollAlpha(
                pagerState = testPagerState(0, 0.25f, 3),
                pageCount = 3,
                density = density,
                scrollPxForPage = { pageScroll[it] },
            ),
            tolerance,
        )
        // Swiping backward from page 2 (0.5f) toward page 1 (1f) by -0.4 -> 0.7f.
        assertEquals(
            0.7f,
            TwoRowTopAppBarDefaults.pagerScrollAlpha(
                pagerState = testPagerState(2, -0.4f, 3),
                pageCount = 3,
                density = density,
                scrollPxForPage = { pageScroll[it] },
            ),
            tolerance,
        )
        // Boundary clamp: swiping past page 0 negatively or past last page positively stays put.
        assertEquals(
            0f,
            TwoRowTopAppBarDefaults.pagerScrollAlpha(
                pagerState = testPagerState(0, -0.5f, 3),
                pageCount = 3,
                density = density,
                scrollPxForPage = { pageScroll[it] },
            ),
            tolerance,
        )
        assertEquals(
            0.5f,
            TwoRowTopAppBarDefaults.pagerScrollAlpha(
                pagerState = testPagerState(2, 0.5f, 3),
                pageCount = 3,
                density = density,
                scrollPxForPage = { pageScroll[it] },
            ),
            tolerance,
        )
        // Custom contentGap and rampDistance: deadzone = 6 + 4 = 10dp, ramp = 20dp.
        // Page 0: 10px -> 0f, Page 1: 20px -> 0.5f, offset 0.5 -> 0.25f.
        assertEquals(
            0.25f,
            TwoRowTopAppBarDefaults.pagerScrollAlpha(
                pagerState = testPagerState(0, 0.5f, 2),
                pageCount = 2,
                density = density,
                contentGap = 4.dp,
                rampDistance = 20.dp,
                scrollPxForPage = { if (it == 0) 10f else 20f },
            ),
            tolerance,
        )
    }

    @Test
    fun zeroDipCrossfadeMaintainsCompositeTargetAlphaWithoutDip() {
        val targets = listOf(0f, 0.2f, 0.4f, 0.75f, 1f)
        val tops = listOf(0f, 0.1f, 0.25f, 0.5f, 0.99f, 1f)
        for (target in targets) {
            for (top in tops) {
                val bottom = TwoRowTopAppBarDefaults.zeroDipCrossfadeBottomAlpha(
                    targetAlpha = target,
                    topLayerAlpha = top,
                )
                val effectiveTop = top.coerceIn(0f, target)
                val composite = effectiveTop + (1f - effectiveTop) * bottom
                assertEquals(target, composite, 0.002f, "target=$target top=$top")
            }
        }
        assertEquals(0f, TwoRowTopAppBarDefaults.zeroDipCrossfadeBottomAlpha(1f, 0.999f), tolerance)
        assertEquals(0f, TwoRowTopAppBarDefaults.zeroDipCrossfadeBottomAlpha(1f, 1f), tolerance)
        assertEquals(0f, TwoRowTopAppBarDefaults.zeroDipCrossfadeBottomAlpha(0.3f, 0.8f), tolerance)
        assertEquals(0f, TwoRowTopAppBarDefaults.zeroDipCrossfadeBottomAlpha(-0.5f, 0.2f), tolerance)
        assertEquals(1f, TwoRowTopAppBarDefaults.zeroDipCrossfadeBottomAlpha(1.5f, -0.3f), tolerance)
    }

    @Test
    fun twoStageHeaderCollapseMathHandlesAllBoundaryConditions() {
        // collapseDelta
        val (c1, d1) = TwoStageHeaderCollapseMath.collapseDelta(0f, 300f, -120f)
        assertEquals(120f, c1, tolerance)
        assertEquals(-120f, d1, tolerance)

        val (c2, d2) = TwoStageHeaderCollapseMath.collapseDelta(240f, 300f, -150f)
        assertEquals(300f, c2, tolerance)
        assertEquals(-60f, d2, tolerance)

        val (cDown, dDown) = TwoStageHeaderCollapseMath.collapseDelta(100f, 300f, 50f)
        assertEquals(100f, cDown, tolerance)
        assertEquals(0f, dDown, tolerance)

        val (cZeroMax, dZeroMax) = TwoStageHeaderCollapseMath.collapseDelta(10f, 0f, -50f)
        assertEquals(0f, cZeroMax, tolerance)
        assertEquals(0f, dZeroMax, tolerance)

        // expandDelta
        val (e1, ed1) = TwoStageHeaderCollapseMath.expandDelta(100f, 140f)
        assertEquals(0f, e1, tolerance)
        assertEquals(100f, ed1, tolerance)

        val (e2, ed2) = TwoStageHeaderCollapseMath.expandDelta(100f, 35f)
        assertEquals(65f, e2, tolerance)
        assertEquals(35f, ed2, tolerance)

        val (eZero, edZero) = TwoStageHeaderCollapseMath.expandDelta(0f, 80f)
        assertEquals(0f, eZero, tolerance)
        assertEquals(0f, edZero, tolerance)

        val (eUp, edUp) = TwoStageHeaderCollapseMath.expandDelta(50f, -20f)
        assertEquals(50f, eUp, tolerance)
        assertEquals(0f, edUp, tolerance)

        // expandTwoStage: tail first, then header collapse
        val (tc1, tt1, td1) = TwoStageHeaderCollapseMath.expandTwoStage(220f, 90f, 50f)
        assertEquals(220f, tc1, tolerance)
        assertEquals(40f, tt1, tolerance)
        assertEquals(50f, td1, tolerance)

        val (tc2, tt2, td2) = TwoStageHeaderCollapseMath.expandTwoStage(220f, 40f, 100f)
        assertEquals(160f, tc2, tolerance)
        assertEquals(0f, tt2, tolerance)
        assertEquals(100f, td2, tolerance)

        val (tc3, tt3, td3) = TwoStageHeaderCollapseMath.expandTwoStage(60f, 40f, 180f)
        assertEquals(0f, tc3, tolerance)
        assertEquals(0f, tt3, tolerance)
        assertEquals(100f, td3, tolerance)

        val (tcNoop, ttNoop, tdNoop) = TwoStageHeaderCollapseMath.expandTwoStage(60f, 40f, -20f)
        assertEquals(60f, tcNoop, tolerance)
        assertEquals(40f, ttNoop, tolerance)
        assertEquals(0f, tdNoop, tolerance)

        val (tcNeg, ttNeg, tdNeg) = TwoStageHeaderCollapseMath.expandTwoStage(-10f, -5f, 30f)
        assertEquals(0f, tcNeg, tolerance)
        assertEquals(0f, ttNeg, tolerance)
        assertEquals(0f, tdNeg, tolerance)

        // dockFraction
        assertEquals(1f, TwoStageHeaderCollapseMath.dockFraction(0f, 0f, 56f), tolerance)
        assertEquals(1f, TwoStageHeaderCollapseMath.dockFraction(0f, -10f, 56f), tolerance)
        assertEquals(0f, TwoStageHeaderCollapseMath.dockFraction(199f, 200f, 0f), tolerance)
        assertEquals(1f, TwoStageHeaderCollapseMath.dockFraction(200f, 200f, 0f), tolerance)
        assertEquals(0f, TwoStageHeaderCollapseMath.dockFraction(100f, 200f, 50f), tolerance)
        assertEquals(0f, TwoStageHeaderCollapseMath.dockFraction(150f, 200f, 50f), tolerance)
        assertEquals(0.25f, TwoStageHeaderCollapseMath.dockFraction(162.5f, 200f, 50f), tolerance)
        assertEquals(0.5f, TwoStageHeaderCollapseMath.dockFraction(175f, 200f, 50f), tolerance)
        assertEquals(1f, TwoStageHeaderCollapseMath.dockFraction(200f, 200f, 50f), tolerance)
        assertEquals(1f, TwoStageHeaderCollapseMath.dockFraction(260f, 200f, 50f), tolerance)
        // Ramp larger than dockCollapsePx clamps start to 0f.
        assertEquals(0.5f, TwoStageHeaderCollapseMath.dockFraction(10f, 20f, 50f), tolerance)
        // Sub-pixel dockCollapsePx still reaches 1f at dockCollapsePx.
        assertEquals(1f, TwoStageHeaderCollapseMath.dockFraction(0.5f, 0.5f, 10f), tolerance)
    }

    @Test
    fun twoRowSegmentTopAppBarMatchesGeometryAndDispatchesTabCallbacks() = runSkikoComposeUiTest(
        size = Size(360f, 240f),
        density = Density(1f),
    ) {
        var selected by mutableIntStateOf(0)
        var reselected = -1
        var clicked = -1

        setContent {
            COUITheme {
                val backdrop = rememberLayerBackdrop()
                CompositionLocalProvider(
                    LocalBackdrop provides backdrop,
                    LocalBlurEnabled provides true,
                ) {
                    TwoRowSegmentTopAppBar(
                        title = "Devices",
                        tabs = listOf("Phones", "Tablets"),
                        selectedTabIndex = selected,
                        onTabSelected = { selected = it },
                        onTabReselected = { reselected = it },
                        onTabClick = { clicked = it },
                        modifier = Modifier.fillMaxWidth().testTag("segment_bar"),
                        tabTestTag = "segment_tabs",
                        platformRenderer = false,
                        navigationIcon = {
                            Box(Modifier.size(40.dp).testTag("nav_icon"))
                        },
                        actions = {
                            Box(Modifier.size(40.dp).testTag("action_icon"))
                        },
                    )
                }
            }
        }
        waitForIdle()

        val barBounds = onNodeWithTag("segment_bar").getBoundsInRoot()
        assertEquals(TwoRowTopAppBarDefaults.segmentBarHeight().value, barBounds.height.value, 0.5f)
        onNodeWithText("Devices").assertIsDisplayed()
        onNodeWithTag("nav_icon").assertIsDisplayed()
        onNodeWithTag("action_icon").assertIsDisplayed()

        val tabsBounds = onNodeWithTag("segment_tabs").getBoundsInRoot()
        assertEquals(TwoRowTopAppBarDefaults.SegmentSecondRowHeight.value, tabsBounds.height.value, 0.5f)
        assertEquals(
            360f - TopAppBarDefaults.TitlePadding.value * 2f,
            tabsBounds.width.value,
            0.5f,
        )

        onNodeWithText("Tablets").performClick()
        waitForIdle()
        assertEquals(1, selected)
        assertEquals(1, clicked)

        onNodeWithText("Tablets").performClick()
        waitForIdle()
        assertEquals(1, reselected)
    }

    @Test
    fun stickyTwoRowBarUnderlayPassesClicksThroughSecondRowToHeader() = runSkikoComposeUiTest(
        size = Size(360f, 300f),
        density = Density(1f),
    ) {
        var headerClicks = 0
        var scrollToTopTriggered = false

        setContent {
            COUITheme {
                ScrollToTopHost {
                    RegisterScrollToTop { scrollToTopTriggered = true }
                    Box(Modifier.fillMaxSize()) {
                        // Interactive header control placed inside the second-row Y band (63dp..103dp).
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 64.dp)
                                .size(width = 160.dp, height = 36.dp)
                                .testTag("header_button")
                                .clickable { headerClicks += 1 },
                        )
                        StickyTwoRowBarUnderlay(
                            row1Alpha = { 0.5f },
                            row2Alpha = { 0f },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .testTag("underlay"),
                            platformRenderer = false,
                        )
                    }
                }
            }
        }
        waitForIdle()

        val underlayBounds = onNodeWithTag("underlay").getBoundsInRoot()
        assertEquals(TwoRowTopAppBarDefaults.segmentBarHeight().value, underlayBounds.height.value, 0.5f)

        onNodeWithTag("header_button").performClick()
        waitForIdle()
        assertEquals(1, headerClicks)
        assertTrue(!scrollToTopTriggered, "underlay must not intercept taps with scrollToTopOnTap")
    }

    @Test
    fun stickySegmentTabBarOverlayTracksOffsetRespectsInteractiveAndRendersBelowContent() = runSkikoComposeUiTest(
        size = Size(360f, 400f),
        density = Density(1f),
    ) {
        var offsetYPx by mutableFloatStateOf(160f)
        var selected by mutableIntStateOf(0)
        var interactive by mutableIntStateOf(1)

        setContent {
            COUITheme {
                Box(Modifier.fillMaxSize()) {
                    StickySegmentTabBarOverlay(
                        tabs = listOf("Posts", "Media"),
                        selectedTabIndex = selected,
                        onTabSelected = { selected = it },
                        offsetYPx = { offsetYPx },
                        row2Alpha = { 0.5f },
                        interactive = interactive == 1,
                        tabTestTag = "sticky_tabs",
                        belowTabsContent = {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(24.dp)
                                    .testTag("filter_summary"),
                            )
                        },
                    )
                }
            }
        }
        waitForIdle()

        assertEquals(160f, onNodeWithTag("sticky_tabs").getBoundsInRoot().top.value, 0.5f)
        assertEquals(200f, onNodeWithTag("filter_summary").getBoundsInRoot().top.value, 0.5f)

        // Dock upward to 63px.
        runOnIdle { offsetYPx = 63f }
        waitForIdle()
        assertEquals(63f, onNodeWithTag("sticky_tabs").getBoundsInRoot().top.value, 0.5f)

        // Interactive enabled: tap switches tab.
        onNodeWithText("Media").performClick()
        waitForIdle()
        assertEquals(1, selected)

        // Interactive disabled: tap does not change tab.
        runOnIdle { interactive = 0 }
        waitForIdle()
        onNodeWithText("Posts").performClick()
        waitForIdle()
        assertEquals(1, selected)
    }
}
