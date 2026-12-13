// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.utils

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DualPaneFreezeTest {

    @Test
    fun idleControllerFreezesNeitherPane() {
        val controller = DualPaneFreezeController(releaseGraceMillis = 50L)
        assertFalse(controller.shouldFreezePane(isSecondaryPane = false))
        assertFalse(controller.shouldFreezePane(isSecondaryPane = true))
    }

    @Test
    fun scrollingOnePaneFreezesOnlyIdleOppositePane() {
        val controller = DualPaneFreezeController(releaseGraceMillis = 50L)

        controller.beginScrolling(isSecondaryPane = false)
        assertFalse(controller.shouldFreezePane(isSecondaryPane = false))
        assertTrue(controller.shouldFreezePane(isSecondaryPane = true))
        assertFalse(controller.shouldFreezePane(isSecondaryPane = true, isTopEntry = false))
        assertFalse(controller.shouldFreezePane(isSecondaryPane = true, animating = true))
        assertFalse(controller.shouldFreezePane(isSecondaryPane = true, exiting = true))
        assertFalse(controller.shouldFreezePane(isSecondaryPane = true, previewing = true))

        controller.endScrolling(isSecondaryPane = false, scope = null)
        assertFalse(controller.shouldFreezePane(isSecondaryPane = true))

        controller.beginScrolling(isSecondaryPane = true)
        assertTrue(controller.shouldFreezePane(isSecondaryPane = false))
        assertFalse(controller.shouldFreezePane(isSecondaryPane = true))

        controller.endScrolling(isSecondaryPane = true, scope = null)
        assertFalse(controller.shouldFreezePane(isSecondaryPane = false))
    }

    @Test
    fun secondaryPaneAnimationFreezesIdlePrimaryPane() {
        val controller = DualPaneFreezeController(releaseGraceMillis = 50L)
        assertTrue(
            controller.shouldFreezePane(
                isSecondaryPane = false,
                secondaryPaneAnimating = true,
            ),
        )
        controller.setPaneTouching(isSecondaryPane = false, touching = true)
        assertFalse(
            controller.shouldFreezePane(
                isSecondaryPane = false,
                secondaryPaneAnimating = true,
            ),
        )
    }

    @Test
    fun graceWindowHoldsFreezeBrieflyThenReleases() = runBlocking {
        val controller = DualPaneFreezeController(releaseGraceMillis = 60L)
        controller.pulseScroll(isSecondaryPane = false, scope = this)
        assertTrue(controller.isPrimaryScrolling)
        assertTrue(controller.shouldFreezePane(isSecondaryPane = true))

        delay(20L)
        assertTrue(controller.shouldFreezePane(isSecondaryPane = true))

        delay(80L)
        assertFalse(controller.isPrimaryScrolling)
        assertFalse(controller.shouldFreezePane(isSecondaryPane = true))
    }

    @Test
    fun touchDownImmediatelyUnfreezesOppositePaneAndClearsGracePulse() = runBlocking {
        val controller = DualPaneFreezeController(releaseGraceMillis = 200L)
        controller.pulseScroll(isSecondaryPane = false, scope = this)
        assertTrue(controller.shouldFreezePane(isSecondaryPane = true))

        controller.setPaneTouching(isSecondaryPane = true, touching = true)
        assertFalse(controller.shouldFreezePane(isSecondaryPane = true))
        assertFalse(controller.isPrimaryScrolling)
    }

    @Test
    fun simultaneousTwoHandScrollingNeverFreezesOrThrashesEitherPane() = runBlocking {
        val controller = DualPaneFreezeController(releaseGraceMillis = 120L)

        controller.setPaneTouching(isSecondaryPane = false, touching = true)
        controller.setPaneTouching(isSecondaryPane = true, touching = true)

        repeat(10) {
            controller.pulseScroll(isSecondaryPane = false, scope = this)
            controller.pulseScroll(isSecondaryPane = true, scope = this)
            assertFalse(
                controller.shouldFreezePane(isSecondaryPane = false),
                "Primary pane must remain live during simultaneous two-hand scroll",
            )
            assertFalse(
                controller.shouldFreezePane(isSecondaryPane = true),
                "Secondary pane must remain live during simultaneous two-hand scroll",
            )
        }

        // Release both pointers without ending pulses: while both pulses are still active,
        // neither pane freezes; once pulses expire, both remain live.
        controller.setPaneTouching(isSecondaryPane = false, touching = false)
        controller.setPaneTouching(isSecondaryPane = true, touching = false)
        assertFalse(controller.shouldFreezePane(isSecondaryPane = false))
        assertFalse(controller.shouldFreezePane(isSecondaryPane = true))

        delay(160L)
        assertFalse(controller.isPrimaryScrolling)
        assertFalse(controller.isSecondaryScrolling)
    }
}
