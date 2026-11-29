// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package androidx.navigation3.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class NavDisplayDimAlphaTest {

    @Test
    fun predictiveBackLightensPreviousSceneAsFractionIncreases() {
        assertEquals(0.5f, calculateSceneDimAlpha(0.5f, 0f, isSettled = false, isCurrentScene = false), 1e-4f)
        assertEquals(0.375f, calculateSceneDimAlpha(0.5f, 0.25f, isSettled = false, isCurrentScene = false), 1e-4f)
        assertEquals(0.125f, calculateSceneDimAlpha(0.5f, 0.75f, isSettled = false, isCurrentScene = false), 1e-4f)
        assertEquals(0f, calculateSceneDimAlpha(0.5f, 1f, isSettled = false, isCurrentScene = false), 1e-4f)
    }

    @Test
    fun predictiveBackCancelDarkensBackAndClearsWhenSettled() {
        assertEquals(0.2f, calculateSceneDimAlpha(0.5f, 0.6f, isSettled = false, isCurrentScene = false), 1e-4f)
        assertEquals(0.4f, calculateSceneDimAlpha(0.5f, 0.2f, isSettled = false, isCurrentScene = false), 1e-4f)
        assertEquals(0.5f, calculateSceneDimAlpha(0.5f, 0f, isSettled = false, isCurrentScene = false), 1e-4f)
        assertEquals(0f, calculateSceneDimAlpha(0.5f, 0f, isSettled = true, isCurrentScene = false), 1e-4f)
    }

    @Test
    fun forwardPushDarkensPreviousSceneAsFractionIncreases() {
        assertEquals(0f, calculateSceneDimAlpha(0.5f, 0f, isSettled = false, isCurrentScene = true), 1e-4f)
        assertEquals(0.25f, calculateSceneDimAlpha(0.5f, 0.5f, isSettled = false, isCurrentScene = true), 1e-4f)
        assertEquals(0.5f, calculateSceneDimAlpha(0.5f, 1f, isSettled = false, isCurrentScene = true), 1e-4f)
    }

    @Test
    fun dimAmountAndFractionAreClampedToUnitRange() {
        assertEquals(0f, calculateSceneDimAlpha(-0.2f, 0.25f, isSettled = false, isCurrentScene = false), 1e-4f)
        assertEquals(0f, calculateSceneDimAlpha(0f, 0.25f, isSettled = false, isCurrentScene = false), 1e-4f)
        assertEquals(0.75f, calculateSceneDimAlpha(1.5f, 0.25f, isSettled = false, isCurrentScene = false), 1e-4f)
        assertEquals(0.5f, calculateSceneDimAlpha(0.5f, -0.1f, isSettled = false, isCurrentScene = false), 1e-4f)
        assertEquals(0f, calculateSceneDimAlpha(0.5f, 1.2f, isSettled = false, isCurrentScene = false), 1e-4f)
    }
}
