// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.layout

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import io.github.suqi8.coui.kmp.utils.GalleryDensityDefaults
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PopupDensityTest {

    @Test
    fun nonColorOsPhonesKeepBaseDensity() {
        val baseHigh = Density(density = 560f / 160f, fontScale = 1.15f)
        assertEquals(
            baseHigh,
            resolvePopupDensity(
                base = baseHigh,
                galleryDpi = 440,
                smallestWidthDp = 1440f / baseHigh.density,
                isDefaultDisplay = true,
                isOplusPlatform = false,
            ),
        )

        val baseLow = Density(density = 440f / 160f, fontScale = 1.0f)
        assertEquals(
            baseLow,
            resolvePopupDensity(
                base = baseLow,
                galleryDpi = 560,
                smallestWidthDp = 1440f / baseLow.density,
                isDefaultDisplay = true,
                isOplusPlatform = false,
            ),
        )
    }

    @Test
    fun colorOsResolutionSwitchWithLowPhysicalDpiKeepsBaseDensity() {
        val galleryDpi = GalleryDensityDefaults.resolveDpi(
            physicalDpi = 480,
            shortEdgePx = 1440,
            displayDensity = 640f / 160f,
            smallestWidthDp = 360f,
            resolutionSwitch = true,
            isDefaultDisplay = true,
        )
        assertEquals(640, galleryDpi)

        val base = Density(density = 640f / 160f, fontScale = 1.2f)
        assertEquals(
            base,
            resolvePopupDensity(
                base = base,
                galleryDpi = galleryDpi,
                smallestWidthDp = 360f,
                isDefaultDisplay = true,
                isOplusPlatform = true,
            ),
        )
    }

    @Test
    fun colorOsPlk110ClampsTo565DpiAndPreservesFontScale() {
        val base = Density(density = 620f / 160f, fontScale = 1.25f)
        val result = resolvePopupDensity(
            base = base,
            galleryDpi = 565,
            smallestWidthDp = 328f,
            isDefaultDisplay = true,
            isOplusPlatform = true,
        )
        assertEquals(565f / 160f, result.density, 1e-4f)
        assertEquals(565, (result.density * 160f).roundToInt())
        assertEquals(1.25f, result.fontScale)
    }

    @Test
    fun colorOsPkt110KeepsBaseDensity() {
        val base = Density(density = 560f / 160f, fontScale = 1.1f)
        assertEquals(
            base,
            resolvePopupDensity(
                base = base,
                galleryDpi = 560,
                smallestWidthDp = 354f,
                isDefaultDisplay = true,
                isOplusPlatform = true,
            ),
        )
    }

    @Test
    fun tabletsAndUnfoldedFoldablesKeepBaseDensity() {
        val base = Density(density = 480f / 160f, fontScale = 1.0f)
        assertEquals(
            base,
            resolvePopupDensity(
                base = base,
                galleryDpi = 400,
                smallestWidthDp = 800f,
                isDefaultDisplay = true,
                isOplusPlatform = true,
            ),
        )
        assertEquals(
            base,
            resolvePopupDensity(
                base = base,
                galleryDpi = 400,
                smallestWidthDp = 600f,
                isDefaultDisplay = true,
                isOplusPlatform = true,
            ),
        )
    }

    @Test
    fun secondaryDisplaysKeepBaseDensity() {
        val base = Density(density = 620f / 160f, fontScale = 1.1f)
        assertEquals(
            base,
            resolvePopupDensity(
                base = base,
                galleryDpi = 565,
                smallestWidthDp = 328f,
                isDefaultDisplay = false,
                isOplusPlatform = true,
            ),
        )
    }

    @Test
    fun nullAndOutOfRangeGalleryDpiKeepBaseDensity() {
        val base = Density(density = 620f / 160f, fontScale = 1.0f)
        assertEquals(
            base,
            resolvePopupDensity(
                base = base,
                galleryDpi = null,
                smallestWidthDp = 328f,
                isDefaultDisplay = true,
                isOplusPlatform = true,
            ),
        )
        assertEquals(
            base,
            resolvePopupDensity(
                base = base,
                galleryDpi = 400,
                smallestWidthDp = 328f,
                isDefaultDisplay = true,
                isOplusPlatform = true,
            ),
        )
    }

    @Test
    fun rememberPopupDensityOnSkikoReturnsLocalDensity() = runSkikoComposeUiTest(
        size = Size(400f, 800f),
        density = Density(1f),
    ) {
        val expected = Density(density = 2.75f, fontScale = 1.3f)
        lateinit var actual: Density
        setContent {
            CompositionLocalProvider(LocalDensity provides expected) {
                actual = rememberPopupDensity()
            }
        }
        waitForIdle()
        assertEquals(expected, actual)
    }
}
