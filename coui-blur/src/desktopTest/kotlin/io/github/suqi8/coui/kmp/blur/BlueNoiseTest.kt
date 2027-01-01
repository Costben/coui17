// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.blur

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BlueNoiseTest {
    @Test
    fun skikoRepeatsMaskAtPixelResolutionAcrossDisplayDensities() {
        val mask = blueNoisePixels()
        assertEquals(2048, mask.count { it == -1 })
        for (density in listOf(1f, 3f)) {
            val image = ImageBitmap(128, 128)
            CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(image), Size(128f, 128f)) {
                drawRect(Color.Black)
                drawBlueNoise(BlurDefaults.NoiseCoefficient)
            }
            val pixels = image.toPixelMap()
            for (y in 0 until 128) {
                for (x in 0 until 128) {
                    val value = pixels[x, y].toArgb() and 255
                    assertTrue(value in 0..2)
                    assertEquals(mask[y % 64 * 64 + x % 64] == -1, value > 0)
                }
            }
        }
    }
}
