// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package androidx.navigation3.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class NavDisplayPredictiveBackScrimTest {

    private class TestOwner : NavigationEventDispatcherOwner {
        override val navigationEventDispatcher = NavigationEventDispatcher()
        val input = DirectNavigationEventInput().also { navigationEventDispatcher.addInput(it) }
    }

    @Test
    fun predictiveBackDimsPreviousSceneAndBrightensAsProgressIncreases() = runSkikoComposeUiTest(
        size = Size(200f, 200f),
        density = Density(1f),
    ) {
        val owner = TestOwner()
        val backStack = mutableStateListOf("A", "B")

        setContent {
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
                Box(Modifier.size(200.dp)) {
                    NavDisplay(
                        backStack = backStack,
                        modifier = Modifier.fillMaxSize(),
                        transitionEffects = NavDisplayTransitionEffects(
                            enableCornerClip = false,
                            dimAmount = 0.5f,
                        ),
                    ) { key ->
                        NavEntry(key) {
                            Box(Modifier.fillMaxSize().background(Color.White))
                        }
                    }
                }
            }
        }
        waitForIdle()

        runOnIdle { owner.input.backStarted(NavigationEvent(progress = 0f)) }
        runOnIdle { owner.input.backProgressed(NavigationEvent(progress = 0.25f)) }
        waitForIdle()

        val map25 = onRoot().captureToImage().toPixelMap()
        val revealed25 = map25[(map25.width * 0.10f).toInt(), map25.height / 2].red
        val top25 = map25[(map25.width * 0.85f).toInt(), map25.height / 2].red
        assertTrue(top25 > 0.98f, "top scene must stay at full brightness, got $top25")
        assertTrue(revealed25 in 0.50f..0.75f, "expected dimmed previous scene ~0.625 at 0.25, got $revealed25")

        runOnIdle { owner.input.backProgressed(NavigationEvent(progress = 0.75f)) }
        waitForIdle()

        val map75 = onRoot().captureToImage().toPixelMap()
        val revealed75 = map75[(map75.width * 0.10f).toInt(), map75.height / 2].red
        val top75 = map75[(map75.width * 0.90f).toInt(), map75.height / 2].red
        assertTrue(top75 > 0.98f, "top scene must stay at full brightness, got $top75")
        assertTrue(
            revealed75 > revealed25 + 0.15f && revealed75 in 0.80f..0.95f,
            "expected brighter previous scene ~0.875 at 0.75, got $revealed75 (was $revealed25)",
        )

        runOnIdle { owner.input.backCompleted() }
        waitForIdle()
        mainClock.advanceTimeBy(1_000L)
        waitForIdle()

        assertEquals(listOf("A"), backStack.toList())
        val mapSettled = onRoot().captureToImage().toPixelMap()
        val settledLeft = mapSettled[(mapSettled.width * 0.10f).toInt(), mapSettled.height / 2].red
        assertTrue(settledLeft > 0.98f, "settled previous scene must return to full brightness, got $settledLeft")
    }

    @Test
    fun predictiveBackCancelRestoresTopSceneWithoutStuckScrim() = runSkikoComposeUiTest(
        size = Size(200f, 200f),
        density = Density(1f),
    ) {
        val owner = TestOwner()
        val backStack = mutableStateListOf("A", "B")

        setContent {
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
                Box(Modifier.size(200.dp)) {
                    NavDisplay(
                        backStack = backStack,
                        modifier = Modifier.fillMaxSize(),
                        transitionEffects = NavDisplayTransitionEffects(
                            enableCornerClip = false,
                            dimAmount = 0.5f,
                        ),
                    ) { key ->
                        NavEntry(key) {
                            Box(Modifier.fillMaxSize().background(Color.White))
                        }
                    }
                }
            }
        }
        waitForIdle()

        runOnIdle { owner.input.backStarted(NavigationEvent(progress = 0f)) }
        runOnIdle { owner.input.backProgressed(NavigationEvent(progress = 0.5f)) }
        waitForIdle()

        val mapMid = onRoot().captureToImage().toPixelMap()
        val revealedMid = mapMid[(mapMid.width * 0.10f).toInt(), mapMid.height / 2].red
        assertTrue(revealedMid in 0.65f..0.85f, "expected dimmed previous scene ~0.75 at 0.5, got $revealedMid")

        runOnIdle { owner.input.backCancelled() }
        waitForIdle()
        mainClock.advanceTimeBy(1_000L)
        waitForIdle()

        assertEquals(listOf("A", "B"), backStack.toList())
        val mapCancelled = onRoot().captureToImage().toPixelMap()
        val cancelledLeft = mapCancelled[(mapCancelled.width * 0.10f).toInt(), mapCancelled.height / 2].red
        assertTrue(cancelledLeft > 0.98f, "cancelled top scene must restore full brightness, got $cancelledLeft")
    }
}
