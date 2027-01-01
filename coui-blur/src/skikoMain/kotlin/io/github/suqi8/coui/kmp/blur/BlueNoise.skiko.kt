// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.blur

import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo

private val noiseBrush by lazy {
    val pixels = blueNoisePixels()
    // Black and white have identical RGB bytes in both native channel orders.
    val bytes = ByteArray(pixels.size * 4) { i ->
        if (i % 4 == 3) -1 else pixels[i / 4].toByte()
    }
    val bitmap = Bitmap()
    check(bitmap.installPixels(ImageInfo.makeN32Premul(64, 64), bytes, 64 * 4))
    val image = Image.makeFromBitmap(bitmap).toComposeImageBitmap()
    ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))
}

internal actual fun DrawScope.drawBlueNoise(coefficient: Float) {
    drawRect(noiseBrush, alpha = coefficient)
}
