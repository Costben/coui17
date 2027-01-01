// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.blur

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import android.util.Base64
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope

// Periodic 64 x 64 void-and-cluster mask at 50% coverage (Gaussian sigma 1.5).
// Packed MSB first. Keep pixels opaque so the draw alpha controls the grain strength.
private const val MASK =
    "rZnwiVcg5zrRCTiKw+KIChWLpGY6ncQd0Wc370sY683lPkU495pBFIQpYnTQZ+gLuMgqBZhMveWXZGQny6K9qy+9AJ+zyKJ8" +
        "FQQ4yn4cvgK9b9RX48E7lPhZyrhecfDWarXOf2E/Tr8j7nMrDlbZkQXfoEqMvtQy0VdeH6f7FZZVFKIbPBgneKAjKrjbj3u+" +
        "4uBT6tQSccHJbBwqZiE9BNSN280bBAn/FL2Qdm8tuIp+rQkCOAiRHraq9WRpO3gZAzAJAu4rcMmdfKRxutuLrnsPKOi2z/2P" +
        "pEBVN779hTLv9emn0icv8Tf7HnJhA/dvfnQzBqOHRxtKp43thVaTinYEU0ILwOQiL8TIyLrm6sPTyDXBOUtKyKwbSaJ2irir" +
        "J++8QrSq3NAl2VrNEZvgGyfnxYnob5GENpEE+OaPQDkc2l270icSkPx8AaLCKEWNifdFJFkRItXr+k3O5pBVSBiMO6JOeT/8" +
        "cZqzPL7q5GU5KYgOtGUD3y/AhAQHBseKLrZhxPRhDVFPO6jExpfOcEArMVdPiu4ETOLFK7P1s9nrXg/95eDPMc+3CPSiaG/n" +
        "l828VQXNCe8P/1MtbBqQslPSsbJuVziTfitOFY6+JeAlT3q4i4UAVaKvRiJ6unix8zkjuez4VyqaOtxo63AA+WyrwpZWNS2c" +
        "mkrbwSPP3Yc="

private val noiseBrush by lazy {
    val bits = Base64.decode(MASK, Base64.DEFAULT)
    val pixels = IntArray(64 * 64) { index ->
        if (bits[index / 8].toInt() and (128 shr (index % 8)) != 0) -1 else 0xff000000.toInt()
    }
    val bitmap = Bitmap.createBitmap(pixels, 64, 64, Bitmap.Config.ARGB_8888)
    ShaderBrush(BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT))
}

internal actual fun DrawScope.drawBlueNoise(coefficient: Float) {
    drawRect(noiseBrush, alpha = coefficient)
}
