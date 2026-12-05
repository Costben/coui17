// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.darkColorScheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A collapsed expansion view must hand its width back: the capsule then sits centred in the bar, as
 * it does with no expansion view configured at all. A view that kept reserving its footprint while
 * collapsed would leave the capsule pushed towards the start edge.
 */
@OptIn(ExperimentalTestApi::class)
class BottomFloatingExpansionCenteringTest {

    @Test
    fun theCapsuleIsCentredWhileTheExpansionIsCollapsed() {
        var expanded by mutableStateOf(false)
        runSkikoComposeUiTest(size = Size(393f, 160f), density = Density(1f)) {
            setContent { MeltScene(expanded = expanded) }
            waitForIdle()
            assertCapsuleCentred("with the expansion collapsed")
        }
    }

    @Test
    fun theCapsuleIsCentredWithoutAnExpansionView() {
        runSkikoComposeUiTest(size = Size(393f, 160f), density = Density(1f)) {
            setContent { MeltScene(expanded = false, expansion = false) }
            waitForIdle()
            assertCapsuleCentred("with no expansion view configured")
        }
    }

    @Test
    fun theCapsuleStaysCentredOnceTheExpansionIsOut() {
        var expanded by mutableStateOf(true)
        runSkikoComposeUiTest(size = Size(393f, 160f), density = Density(1f)) {
            setContent { MeltScene(expanded = expanded) }
            waitForIdle()
            // The capsule plus the ball and its gap are one group, so the capsule alone moves off
            // centre while the ball is out; what must stay centred is the group.
            assertGroupCentred("with the expansion out")
        }
    }

    /** The capsule is the blue body: its leftmost and rightmost columns on the bar's centre line. */
    private fun SkikoComposeUiTest.assertCapsuleCentred(what: String) {
        val pixels = onRoot().captureToImage().toPixelMap()
        val row = pixels.height - 1 - BAR_CENTRE_ROW_OFFSET
        var left = -1
        var right = -1
        for (x in 0 until pixels.width) {
            if (pixels[x, row].blue > 0.8f && pixels[x, row].green < 0.5f) {
                if (left < 0) left = x
                right = x
            }
        }
        assertTrue(left >= 0, "The capsule must be drawn $what")
        val offset = abs((left + right) / 2f - pixels.width / 2f)
        assertTrue(offset <= 1f, "The capsule must be centred $what, but it sits ${offset}px off centre (left=$left right=$right)")
    }

    private fun SkikoComposeUiTest.assertGroupCentred(what: String) {
        val pixels = onRoot().captureToImage().toPixelMap()
        val row = pixels.height - 1 - BAR_CENTRE_ROW_OFFSET
        var left = -1
        var right = -1
        for (x in 0 until pixels.width) {
            if (pixels[x, row].blue > 0.8f && pixels[x, row].green < 0.5f) {
                if (left < 0) left = x
                right = x
            }
        }
        assertTrue(left >= 0, "The merged silhouette must be drawn $what")
        val offset = abs((left + right) / 2f - pixels.width / 2f)
        assertTrue(offset <= 1f, "The capsule and the ball must be centred as one group $what, but they sit ${offset}px off centre (left=$left right=$right)")
    }

    private companion object {
        /** The bar is 88dp tall at the bottom of a 160dp canvas, so its centre line is 44dp up. */
        const val BAR_CENTRE_ROW_OFFSET = 44
    }
}

@Composable
private fun MeltScene(expanded: Boolean, expansion: Boolean = true) {
    COUITheme(colors = darkColorScheme()) {
        Box(Modifier.fillMaxSize().background(Color.Green), contentAlignment = Alignment.BottomCenter) {
            BottomFloatingNavigationBar(
                containerColor = Color.Blue,
                backdrop = null,
                expanded = expanded,
                expansion = if (expansion) {
                    { Box(Modifier.fillMaxSize()) }
                } else {
                    null
                },
            ) {
                repeat(4) { Box(Modifier.size(70.dp, 48.dp)) }
            }
        }
    }
}
