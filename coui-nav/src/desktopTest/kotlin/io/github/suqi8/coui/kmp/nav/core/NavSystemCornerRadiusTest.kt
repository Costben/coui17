// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.nav.core

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class NavSystemCornerRadiusTest {

    @Test
    fun desktopReturnsZeroCornerRadius() = runComposeUiTest {
        var resolved: Dp = Dp.Unspecified
        setContent {
            resolved = rememberNavSystemCornerRadius()
        }
        waitForIdle()
        assertEquals(0.dp, resolved)
    }

    @Test
    fun resolveDisplayCornerRadiusMapsPointsToDpForStandardDevices() {
        // iPad Pro 11" (3rd gen): 18pt at 2x scale
        assertEquals(18.dp, resolveDisplayCornerRadiusDp(radiusPt = 18.0, screenScale = 2.0, density = 2f))
        // iPhone Pro: 55pt at 3x scale
        assertEquals(55.dp, resolveDisplayCornerRadiusDp(radiusPt = 55.0, screenScale = 3.0, density = 3f))
        // Custom LocalDensity keeps physical pixel parity with screen scale
        assertEquals(24.dp, resolveDisplayCornerRadiusDp(radiusPt = 18.0, screenScale = 2.0, density = 1.5f))
    }

    @Test
    fun resolveDisplayCornerRadiusReturnsZeroForFlatOrInvalidValues() {
        assertEquals(0.dp, resolveDisplayCornerRadiusDp(radiusPt = 0.0, screenScale = 2.0, density = 2f))
        assertEquals(0.dp, resolveDisplayCornerRadiusDp(radiusPt = -12.0, screenScale = 2.0, density = 2f))
        assertEquals(0.dp, resolveDisplayCornerRadiusDp(radiusPt = null, screenScale = 2.0, density = 2f))
        assertEquals(0.dp, resolveDisplayCornerRadiusDp(radiusPt = Double.NaN, screenScale = 2.0, density = 2f))
        assertEquals(0.dp, resolveDisplayCornerRadiusDp(radiusPt = Double.POSITIVE_INFINITY, screenScale = 2.0, density = 2f))
    }
}
