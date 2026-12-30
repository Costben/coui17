// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.blur

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, InternalCouiBlurApi::class)
class ImageBackdropCacheTest {

    @Test
    fun staticImageBackdropKeepsOutputConsistentAcrossRedrawsAndUpdatesOnShift() = runSkikoComposeUiTest(
        size = Size(160f, 80f),
        density = Density(1f),
    ) {
        val image = ImageBitmap(160, 80)
        val canvas = Canvas(image)
        val paint = Paint()
        paint.color = Color.Blue
        canvas.drawRect(0f, 0f, 80f, 80f, paint)
        paint.color = Color.Red
        canvas.drawRect(80f, 0f, 160f, 80f, paint)

        val backdrop = ImageBackdrop(
            image = image,
            sourceSize = IntSize(160, 80),
            sourceOriginOnScreen = Offset.Zero,
        )

        var offsetX by mutableFloatStateOf(10f)
        var invalidateTick by mutableIntStateOf(0)

        setContent {
            Box(Modifier.fillMaxSize()) {
                val tick = invalidateTick
                Box(
                    Modifier
                        .offset { IntOffset(offsetX.toInt(), 0) }
                        .size(40.dp, 40.dp)
                        .textureBlur(
                            backdrop = backdrop,
                            shape = RectangleShape,
                            blurRadius = if (tick >= 0) 12f else 12f,
                        ),
                )
            }
        }
        waitForIdle()
        val firstPixels = onRoot().captureToImage().toPixelMap()
        val firstLeftBlue = firstPixels[25, 20].blue

        // Force a redraw without changing coordinates or ImageBackdrop instance.
        invalidateTick++
        waitForIdle()
        val redrawPixels = onRoot().captureToImage().toPixelMap()
        val redrawLeftBlue = redrawPixels[25, 20].blue
        assertTrue(firstLeftBlue > 0.7f, "expected blue backdrop sample at x=25, got $firstLeftBlue")
        assertTrue(redrawLeftBlue > 0.7f, "cached redraw must keep identical blue sample, got $redrawLeftBlue")

        // Shift consumer over the red half: cache must invalidate on coordinate change.
        offsetX = 100f
        waitForIdle()
        val shiftedPixels = onRoot().captureToImage().toPixelMap()
        val shiftedRed = shiftedPixels[120, 20].red
        assertTrue(shiftedRed > 0.7f, "shifted consumer must sample red half after invalidation, got $shiftedRed")
    }

    @Test
    fun layeredBackdropSkipsRedundantConsumerRedrawDuringContainerTranslation() = runSkikoComposeUiTest(
        size = Size(200f, 100f),
        density = Density(1f),
    ) {
        var containerTranslationX by mutableFloatStateOf(0f)
        var consumerOffsetX by mutableFloatStateOf(10f)
        var consumerDrawCount = 0

        setContent {
            val baseBackdrop = rememberLayerBackdrop()
            val overlayBackdrop = rememberLayerBackdrop(upstream = baseBackdrop)
            val layeredBackdrop = rememberLayeredBackdrop(parent = baseBackdrop, overlay = overlayBackdrop)

            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = containerTranslationX },
            ) {
                Box(
                    Modifier
                        .size(160.dp, 80.dp)
                        .layerBackdrop(baseBackdrop)
                        .background(Color.Blue),
                )
                Box(
                    Modifier
                        .size(160.dp, 40.dp)
                        .layerBackdrop(overlayBackdrop)
                        .background(Color.Green.copy(alpha = 0.5f)),
                )
                Box(
                    Modifier
                        .offset { IntOffset(consumerOffsetX.toInt(), 0) }
                        .size(40.dp, 40.dp)
                        .drawBackdrop(
                            backdrop = layeredBackdrop,
                            shape = { RectangleShape },
                            effects = { blur(8f) },
                            onDrawSurface = { consumerDrawCount++ },
                        )
                        .drawWithContent { drawContent() },
                )
            }
        }

        waitForIdle()
        val baselineDraws = consumerDrawCount
        assertTrue(baselineDraws >= 1, "expected initial consumer draw")

        // Translating the shared container keeps consumer coordinates identical relative to both layers.
        containerTranslationX = 12f
        waitForIdle()
        containerTranslationX = 24f
        waitForIdle()
        containerTranslationX = 36f
        waitForIdle()
        assertEquals(
            baselineDraws,
            consumerDrawCount,
            "translating parent container must not trigger redundant layered backdrop consumer redraws",
        )

        // Moving the consumer relative to the backdrop layers must invalidate and redraw it.
        consumerOffsetX = 40f
        waitForIdle()
        assertTrue(
            consumerDrawCount > baselineDraws,
            "moving consumer relative to layered backdrop must trigger redraw",
        )
    }
}
