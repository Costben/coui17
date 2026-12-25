// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyHorizontalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val BAR_TAG = "scroll-to-top-bar"
private const val ACTION_TAG = "scroll-to-top-action"
private const val LIST_TAG = "scroll-to-top-list"

@OptIn(ExperimentalTestApi::class)
class ScrollToTopTest {
    @Test
    fun tappingTopAppBarNonButtonAreaScrollsListToTopAndResetsHeader() = runSkikoComposeUiTest(
        size = Size(360f, 640f),
        density = Density(1f),
    ) {
        lateinit var listState: LazyListState
        lateinit var behavior: ScrollBehavior
        var actionClicks = 0

        setContent {
            COUITheme {
                behavior = COUIScrollBehavior(state = rememberTopAppBarState())
                listState = rememberLazyListState()
                Scaffold(
                    topBar = {
                        SmallTopAppBar(
                            title = "Gallery",
                            scrollBehavior = behavior,
                            modifier = Modifier.testTag(BAR_TAG),
                            actions = {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag(ACTION_TAG)
                                        .clickable { actionClicks += 1 },
                                )
                            },
                        )
                    },
                ) { padding ->
                    BindScrollToTop(listState)
                    LazyColumn(
                        state = listState,
                        contentPadding = padding,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(behavior.nestedScrollConnection)
                            .testTag(LIST_TAG),
                    ) {
                        items(60) { index ->
                            Box(modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Text("Item $index")
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()

        onNodeWithTag(LIST_TAG).performTouchInput { swipeUp() }
        waitForIdle()
        assertTrue(
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0,
            "list should be scrolled away from the top",
        )

        onNodeWithTag(ACTION_TAG).performClick()
        waitForIdle()
        assertEquals(1, actionClicks, "action button click must still work")
        assertTrue(
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0,
            "tapping an action button must not trigger scroll-to-top",
        )

        onNodeWithTag(BAR_TAG).performTouchInput {
            click(position = centerLeft.copy(x = 40f))
        }
        waitForIdle()

        assertEquals(0, listState.firstVisibleItemIndex, "tapping non-button top bar must scroll to item 0")
        assertEquals(0, listState.firstVisibleItemScrollOffset, "tapping non-button top bar must reset offset to 0")
        assertEquals(0f, behavior.state.contentOffset, 0.5f, "header contentOffset must reset at top")
    }

    @Test
    fun scrollToTopBlockerSuppressesTrigger() = runSkikoComposeUiTest(
        size = Size(360f, 640f),
        density = Density(1f),
    ) {
        lateinit var listState: LazyListState
        var blocked by mutableStateOf(true)

        setContent {
            COUITheme {
                listState = rememberLazyListState()
                Scaffold(
                    topBar = {
                        PinnedTopAppBar(
                            title = "Blocked",
                            modifier = Modifier.testTag(BAR_TAG),
                        )
                    },
                ) { padding ->
                    ScrollToTopBlocker(active = blocked)
                    BindScrollToTop(listState)
                    LazyColumn(
                        state = listState,
                        contentPadding = padding,
                        modifier = Modifier.fillMaxSize().testTag(LIST_TAG),
                    ) {
                        items(40) { index ->
                            Box(modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Text("Row $index")
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()

        onNodeWithTag(LIST_TAG).performTouchInput { swipeUp() }
        waitForIdle()
        val indexBefore = listState.firstVisibleItemIndex
        assertTrue(indexBefore > 0)

        onNodeWithTag(BAR_TAG).performTouchInput {
            click(position = centerLeft.copy(x = 40f))
        }
        waitForIdle()
        assertEquals(indexBefore, listState.firstVisibleItemIndex, "blocker active must suppress scroll-to-top")

        blocked = false
        waitForIdle()
        onNodeWithTag(BAR_TAG).performTouchInput {
            click(position = centerLeft.copy(x = 40f))
        }
        waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex, "clearing blocker restores scroll-to-top")
    }

    @Test
    fun tappingCollapsedTopAppBarExpandsLargeTitleFully() = runSkikoComposeUiTest(
        size = Size(360f, 640f),
        density = Density(1f),
    ) {
        lateinit var listState: LazyListState
        lateinit var behavior: ScrollBehavior

        setContent {
            COUITheme {
                behavior = COUIScrollBehavior(state = rememberTopAppBarState())
                listState = rememberLazyListState()
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = "Large Header",
                            scrollBehavior = behavior,
                            modifier = Modifier.testTag(BAR_TAG),
                        )
                    },
                ) { padding ->
                    BindScrollToTop(listState)
                    LazyColumn(
                        state = listState,
                        contentPadding = padding,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(behavior.nestedScrollConnection)
                            .testTag(LIST_TAG),
                    ) {
                        items(60) { index ->
                            Box(modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Text("Row $index")
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()

        onNodeWithTag(LIST_TAG).performTouchInput { swipeUp() }
        waitForIdle()
        assertTrue(behavior.state.collapsedFraction > 0.5f, "bar should collapse after swiping up")

        onNodeWithTag(BAR_TAG).performTouchInput {
            click(position = centerLeft.copy(x = 40f))
        }
        waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex)
        assertEquals(0f, behavior.state.contentOffset, 0.5f)
        assertEquals(0f, behavior.state.heightOffset, 0.5f)
        assertEquals(0f, behavior.state.collapsedFraction, 0.01f)
    }

    @Test
    fun customHeaderResetExpandsCollapsedBarAndCustomState() = runSkikoComposeUiTest(
        size = Size(360f, 640f),
        density = Density(1f),
    ) {
        lateinit var listState: LazyListState
        lateinit var barState: TopAppBarState
        val scrolledPx = mutableFloatStateOf(0f)

        setContent {
            COUITheme {
                barState = rememberTopAppBarState(initialHeightOffsetLimit = -120f)
                val behavior = COUIScrollBehavior(state = barState, expandOnContentScroll = true)
                listState = rememberLazyListState()
                Scaffold(
                    topBar = {
                        BindTopAppBarScrollReset(behavior)
                        RegisterScrollToTopHeaderReset {
                            scrolledPx.floatValue = 0f
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .scrollToTopOnTap()
                                .testTag(BAR_TAG),
                        )
                    },
                ) { padding ->
                    BindScrollToTop(listState)
                    LazyColumn(
                        state = listState,
                        contentPadding = padding,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(behavior.nestedScrollConnection)
                            .testTag(LIST_TAG),
                    ) {
                        items(60) { index ->
                            Box(modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Text("Row $index")
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()

        onNodeWithTag(LIST_TAG).performTouchInput { swipeUp() }
        waitForIdle()
        scrolledPx.floatValue = 300f
        assertTrue(barState.heightOffset < 0f, "custom bar should be collapsed after swiping up")

        onNodeWithTag(BAR_TAG).performTouchInput {
            click(position = centerLeft.copy(x = 40f))
        }
        waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex)
        assertEquals(0f, barState.heightOffset, 0.5f)
        assertEquals(0f, barState.contentOffset, 0.5f)
        assertEquals(0f, scrolledPx.floatValue, 0.5f)
    }

    @Test
    fun smoothScrollToTopHandlesLongListWithTallItemZeroInSinglePhase() = runSkikoComposeUiTest(
        size = Size(360f, 640f),
        density = Density(1f),
    ) {
        lateinit var listState: LazyListState
        lateinit var scope: CoroutineScope

        setContent {
            COUITheme {
                scope = rememberCoroutineScope()
                listState = rememberLazyListState()
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 64.dp),
                    modifier = Modifier.fillMaxSize().testTag(LIST_TAG),
                ) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().height(2800.dp)) {
                            Text("Tall post body")
                        }
                    }
                    items(60) { index ->
                        Box(modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("Reply $index")
                        }
                    }
                }
            }
        }
        waitForIdle()

        scope.launch { listState.scrollToItem(40, 20) }
        waitForIdle()
        assertEquals(40, listState.firstVisibleItemIndex)

        var previousPosition: Pair<Int, Int>? = null
        var sawIntermediatePosition = false
        mainClock.autoAdvance = false
        val job = scope.launch { listState.smoothScrollToTop() }

        var frames = 0
        while (!job.isCompleted && frames < 400) {
            mainClock.advanceTimeByFrame()
            waitForIdle()
            frames += 1
            val current = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
            previousPosition?.let { prev ->
                assertTrue(
                    current.first < prev.first || (current.first == prev.first && current.second <= prev.second),
                    "scroll position must move monotonically toward top: prev=$prev current=$current",
                )
            }
            if (current.first == 0 && current.second > 0) {
                sawIntermediatePosition = true
            }
            previousPosition = current
        }
        mainClock.autoAdvance = true
        waitForIdle()

        assertTrue(job.isCompleted, "smoothScrollToTop should finish within frame budget")
        assertTrue(sawIntermediatePosition, "smoothScrollToTop should smoothly traverse tall item 0")
        assertEquals(0, listState.firstVisibleItemIndex)
        assertEquals(0, listState.firstVisibleItemScrollOffset)
    }

    @Test
    fun smoothScrollToTopWorksForHorizontalLazyRow() = runSkikoComposeUiTest(
        size = Size(360f, 200f),
        density = Density(1f),
    ) {
        lateinit var listState: LazyListState
        lateinit var scope: CoroutineScope

        setContent {
            COUITheme {
                scope = rememberCoroutineScope()
                listState = rememberLazyListState()
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(start = 24.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        Box(modifier = Modifier.fillMaxHeight().width(900.dp)) {
                            Text("Wide item 0")
                        }
                    }
                    items(30) { index ->
                        Box(modifier = Modifier.fillMaxHeight().width(80.dp)) {
                            Text("Card $index")
                        }
                    }
                }
            }
        }
        waitForIdle()

        scope.launch { listState.scrollToItem(20, 16) }
        waitForIdle()
        assertEquals(20, listState.firstVisibleItemIndex)

        scope.launch { listState.smoothScrollToTop() }
        waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex)
        assertEquals(0, listState.firstVisibleItemScrollOffset)
    }

    @Test
    fun bindAndSmoothScrollToTopWorkForVerticalAndHorizontalLazyGrid() = runSkikoComposeUiTest(
        size = Size(360f, 640f),
        density = Density(1f),
    ) {
        lateinit var verticalGridState: LazyGridState
        lateinit var horizontalGridState: LazyGridState
        lateinit var scope: CoroutineScope

        setContent {
            COUITheme {
                scope = rememberCoroutineScope()
                verticalGridState = rememberLazyGridState()
                horizontalGridState = rememberLazyGridState()
                Scaffold(
                    topBar = {
                        PinnedTopAppBar(
                            title = "Grid",
                            modifier = Modifier.testTag(BAR_TAG),
                        )
                    },
                ) { padding ->
                    BindScrollToTop(verticalGridState)
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            state = verticalGridState,
                            contentPadding = padding,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(50) { index ->
                                Box(modifier = Modifier.fillMaxWidth().height(if (index == 0) 240.dp else 72.dp)) {
                                    Text("Cell $index")
                                }
                            }
                        }
                        LazyHorizontalGrid(
                            rows = GridCells.Fixed(2),
                            state = horizontalGridState,
                            contentPadding = PaddingValues(start = 24.dp),
                            modifier = Modifier.fillMaxWidth().height(160.dp),
                        ) {
                            items(40) { index ->
                                Box(modifier = Modifier.width(if (index == 0) 220.dp else 80.dp).height(72.dp)) {
                                    Text("HCell $index")
                                }
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()

        scope.launch {
            verticalGridState.scrollToItem(30, 12)
            horizontalGridState.scrollToItem(24, 12)
        }
        waitForIdle()
        assertTrue(verticalGridState.firstVisibleItemIndex > 0)
        assertTrue(horizontalGridState.firstVisibleItemIndex > 0)

        onNodeWithTag(BAR_TAG).performTouchInput {
            click(position = centerLeft.copy(x = 40f))
        }
        scope.launch { horizontalGridState.smoothScrollToTop() }
        waitForIdle()

        assertEquals(0, verticalGridState.firstVisibleItemIndex)
        assertEquals(0, verticalGridState.firstVisibleItemScrollOffset)
        assertEquals(0, horizontalGridState.firstVisibleItemIndex)
        assertEquals(0, horizontalGridState.firstVisibleItemScrollOffset)
    }

    @Test
    fun bindAndSmoothScrollToTopWorkForVerticalAndHorizontalStaggeredGrid() = runSkikoComposeUiTest(
        size = Size(360f, 640f),
        density = Density(1f),
    ) {
        lateinit var verticalState: LazyStaggeredGridState
        lateinit var horizontalState: LazyStaggeredGridState
        lateinit var scope: CoroutineScope

        setContent {
            COUITheme {
                scope = rememberCoroutineScope()
                verticalState = rememberLazyStaggeredGridState()
                horizontalState = rememberLazyStaggeredGridState()
                Scaffold(
                    topBar = {
                        PinnedTopAppBar(
                            title = "Staggered",
                            modifier = Modifier.testTag(BAR_TAG),
                        )
                    },
                ) { padding ->
                    BindScrollToTop(verticalState)
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(2),
                            state = verticalState,
                            contentPadding = padding,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(50) { index ->
                                val itemHeight = when {
                                    index == 0 -> 360.dp
                                    index % 2 == 0 -> 96.dp
                                    else -> 64.dp
                                }
                                Box(modifier = Modifier.fillMaxWidth().height(itemHeight)) {
                                    Text("Card $index")
                                }
                            }
                        }
                        LazyHorizontalStaggeredGrid(
                            rows = StaggeredGridCells.Fixed(2),
                            state = horizontalState,
                            contentPadding = PaddingValues(start = 24.dp),
                            modifier = Modifier.fillMaxWidth().height(160.dp),
                        ) {
                            items(40) { index ->
                                val itemWidth = if (index == 0) {
                                    260.dp
                                } else if (index % 2 == 0) {
                                    90.dp
                                } else {
                                    70.dp
                                }
                                Box(modifier = Modifier.width(itemWidth).height(72.dp)) {
                                    Text("HCard $index")
                                }
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()

        scope.launch {
            verticalState.scrollToItem(30, 12)
            horizontalState.scrollToItem(24, 12)
        }
        waitForIdle()
        assertTrue(verticalState.firstVisibleItemIndex > 0)
        assertTrue(horizontalState.firstVisibleItemIndex > 0)

        onNodeWithTag(BAR_TAG).performTouchInput {
            click(position = centerLeft.copy(x = 40f))
        }
        scope.launch { horizontalState.smoothScrollToTop() }
        waitForIdle()

        assertEquals(0, verticalState.firstVisibleItemIndex)
        assertEquals(0, verticalState.firstVisibleItemScrollOffset)
        assertEquals(0, horizontalState.firstVisibleItemIndex)
        assertEquals(0, horizontalState.firstVisibleItemScrollOffset)
    }
}
