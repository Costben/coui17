// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.blur

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope

private val noiseBrush by lazy {
    val bitmap = Bitmap.createBitmap(blueNoisePixels(), 64, 64, Bitmap.Config.ARGB_8888)
    ShaderBrush(BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT))
}

internal actual fun DrawScope.drawBlueNoise(coefficient: Float) {
    drawRect(noiseBrush, alpha = coefficient)
}
