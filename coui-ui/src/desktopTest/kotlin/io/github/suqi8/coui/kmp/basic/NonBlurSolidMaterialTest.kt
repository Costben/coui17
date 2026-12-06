// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import io.github.suqi8.coui.kmp.blur.LocalBlurEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.darkColorScheme
import io.github.suqi8.coui.kmp.theme.lightColorScheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class NonBlurSolidMaterialTest {

    @Test
    fun highlightedIconButtonUsesOpaqueSolidFillWhenBlurDisabledLightTheme() = runSkikoComposeUiTest(
        size = Size(120f, 120f),
        density = Density(1f),
    ) {
        setContent {
            CompositionLocalProvider(LocalBlurEnabled provides false) {
                COUITheme(colors = lightColorScheme()) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color(0xFF0000FF)),
                        contentAlignment = Alignment.Center,
                    ) {
                        HighlightedIconButton(onClick = {}) {}
                    }
                }
            }
        }
        waitForIdle()
        val pixel = onRoot().captureToImage().toPixelMap()[60, 60]
        assertEquals(Color.White, pixel)
    }

    @Test
    fun highlightedIconButtonUsesOpaqueSolidFillWhenBlurDisabledDarkTheme() = runSkikoComposeUiTest(
        size = Size(120f, 120f),
        density = Density(1f),
    ) {
        setContent {
            CompositionLocalProvider(LocalBlurEnabled provides false) {
                COUITheme(colors = darkColorScheme()) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color(0xFF0000FF)),
                        contentAlignment = Alignment.Center,
                    ) {
                        HighlightedIconButton(onClick = {}) {}
                    }
                }
            }
        }
        waitForIdle()
        val pixel = onRoot().captureToImage().toPixelMap()[60, 60]
        assertEquals(Color(0xFF1E1E1E), pixel)
    }

    @Test
    fun tabRowOpaqueColorsUseSolidOpaqueIndicatorWhenBlurDisabled() = runSkikoComposeUiTest(
        size = Size(160f, 80f),
    ) {
        var lightColors: TabRowColors? = null
        var darkColors: TabRowColors? = null
        setContent {
            CompositionLocalProvider(LocalBlurEnabled provides false) {
                COUITheme(colors = lightColorScheme()) {
                    lightColors = TabRowDefaults.opaqueTabRowColors()
                }
                COUITheme(colors = darkColorScheme()) {
                    darkColors = TabRowDefaults.opaqueTabRowColors()
                }
            }
        }
        waitForIdle()
        assertEquals(Color(0xFFE2E3E4), requireNotNull(lightColors).backgroundColor(false))
        assertEquals(Color(0xFFF6F7F7), requireNotNull(lightColors).backgroundColor(true))
        assertEquals(Color(0xFF353535), requireNotNull(darkColors).backgroundColor(false))
        assertEquals(Color(0xFF5D5D5D), requireNotNull(darkColors).backgroundColor(true))
    }

    @Test
    fun glassChipAndSearchMetaBallRespectDisabledBlur() = runSkikoComposeUiTest(
        size = Size(160f, 80f),
    ) {
        var metaBallFusion = true
        setContent {
            CompositionLocalProvider(LocalBlurEnabled provides false) {
                COUITheme(colors = darkColorScheme()) {
                    metaBallFusion = SearchBarDefaults.metaBallFusion()
                }
            }
        }
        waitForIdle()
        assertEquals(false, metaBallFusion)
        assertEquals(1f, GlassChipDefaults.solidFill(dark = false, fraction = 0f).alpha)
        assertEquals(1f, GlassChipDefaults.solidFill(dark = false, fraction = 1f).alpha)
        assertEquals(1f, GlassChipDefaults.solidFill(dark = true, fraction = 0f).alpha)
        assertEquals(1f, GlassChipDefaults.solidFill(dark = true, fraction = 1f).alpha)
    }

    @Test
    fun tabRowWithContourRendersSolidSelectedIndicatorWhenBlurDisabledDarkTheme() = runSkikoComposeUiTest(
        size = Size(360f, 80f),
        density = Density(1f),
    ) {
        setContent {
            CompositionLocalProvider(LocalBlurEnabled provides false) {
                COUITheme(colors = darkColorScheme()) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF303030))) {
                        TabRowWithContour(
                            tabs = listOf("First", "Second", "Third"),
                            selectedTabIndex = 0,
                            onTabSelected = {},
                            colors = TabRowDefaults.opaqueTabRowColors(),
                        )
                    }
                }
            }
        }
        waitForIdle()
        val map = onRoot().captureToImage().toPixelMap()
        // Top padding inside TabRow container is 4dp; y=6..10 sits inside the selected pill above text.
        val firstTabTopPixel = map[40, 8]
        val secondTabTopPixel = map[180, 8]
        assertEquals(Color(0xFF5D5D5D), firstTabTopPixel)
        assertEquals(Color(0xFF353535), secondTabTopPixel)
    }
}
