// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.blur.internal

import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.skiaImageFilter
import io.github.suqi8.coui.kmp.blur.BackdropEffectScopeImpl
import io.github.suqi8.coui.kmp.shader.RuntimeShader
import io.github.suqi8.coui.kmp.shader.asSkikoRuntimeShader
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.SamplingMode

internal actual val useUnifiedBlurShader: Boolean = true

internal actual fun progressiveStackDownScaleExp(sigma0: Float, sigma1: Float): Int = downScaleExpFor(sigma1 * sigma1)

internal actual fun RenderEffect?.chain(other: RenderEffect): RenderEffect = if (this != null) {
    ImageFilter.makeCompose(
        other.skiaImageFilter,
        this.skiaImageFilter,
    ).asComposeRenderEffect()
} else {
    other
}

internal actual fun runtimeShaderEffect(
    runtimeShader: RuntimeShader,
    uniformShaderName: String,
): RenderEffect = ImageFilter.makeRuntimeShader(
    runtimeShader.asSkikoRuntimeShader(),
    uniformShaderName,
    null,
).asComposeRenderEffect()

internal actual fun progressiveStackEffect(
    scope: BackdropEffectScopeImpl,
    sigma0X: Float,
    sigma0Y: Float,
    sigma1X: Float,
    sigma1Y: Float,
    sigma2X: Float,
    sigma2Y: Float,
    ax: Float,
    ay: Float,
    projFull: Float,
    projZero: Float,
    curve: Float,
    preEffect: RenderEffect?,
    postEffect: RenderEffect?,
    nativeSharpEnd: Boolean,
): RenderEffect? {
    val shader = scope.obtainRuntimeShader("ProgComposite", PROGRESSIVE_COMPOSITE_SHADER).apply {
        setFloatUniform("in_gradAxis", ax, ay)
        setFloatUniform("in_gradBand", projFull, projZero)
        setFloatUniform("in_curve", curve)
    }
    val pre = preEffect?.skiaImageFilter
    var down2: ImageFilter? = null
    var down4: ImageFilter? = null
    fun sharedDown2(): ImageFilter = down2 ?: ImageFilter.makeMatrixTransform(
        Matrix33.makeScale(0.5f, 0.5f),
        SamplingMode.LINEAR,
        pre,
    ).also { down2 = it }
    fun sharedDown4(): ImageFilter = down4 ?: ImageFilter.makeMatrixTransform(
        Matrix33.makeScale(0.5f, 0.5f),
        SamplingMode.LINEAR,
        sharedDown2(),
    ).also { down4 = it }

    // Each level is pre → (shared downscale) → blur → upscale; null = the (pre-chained) source itself.
    fun level(sigmaX: Float, sigmaY: Float): ImageFilter? = if (sigmaX <= 0f && sigmaY <= 0f) {
        pre
    } else if (sigmaX >= 8.0f && sigmaY >= 8.0f) {
        val blurred = ImageFilter.makeBlur(sigmaX * 0.25f, sigmaY * 0.25f, FilterTileMode.CLAMP, sharedDown4(), null)
        ImageFilter.makeMatrixTransform(
            Matrix33.makeScale(4f, 4f),
            SamplingMode.LINEAR,
            blurred,
        )
    } else if (sigmaX >= 3.0f && sigmaY >= 3.0f) {
        val blurred = ImageFilter.makeBlur(sigmaX * 0.5f, sigmaY * 0.5f, FilterTileMode.CLAMP, sharedDown2(), null)
        ImageFilter.makeMatrixTransform(
            Matrix33.makeScale(2f, 2f),
            SamplingMode.LINEAR,
            blurred,
        )
    } else {
        ImageFilter.makeBlur(sigmaX, sigmaY, FilterTileMode.CLAMP, pre, null)
    }

    // clearChild := blur2 by default, degenerating the last mix segment (the sharp end is the
    // caller's full-res overlay); with nativeSharpEnd the (pre-chained) source binds instead —
    // a null child samples the source. Skia evaluates the shared blur2 instance once.
    val blur2 = level(sigma2X, sigma2Y)
    var filter = ImageFilter.makeRuntimeShader(
        shader.asSkikoRuntimeShader(),
        arrayOf("clearChild", "blur0", "blur1", "blur2"),
        arrayOf(
            if (nativeSharpEnd) pre else blur2,
            level(sigma0X, sigma0Y),
            level(sigma1X, sigma1Y),
            blur2,
        ),
    )
    if (postEffect != null) {
        val maskShader = scope.obtainRuntimeShader("ProgLevelMask", PROGRESSIVE_LEVEL_MASK_SHADER).apply {
            setFloatUniform("in_gradAxis", ax, ay)
            setFloatUniform("in_gradBand", projFull, projZero)
            setFloatUniform("in_curve", curve)
            setFloatUniform("in_level", 1f)
            setFloatUniform("in_slope", 1f)
        }
        val postBranch = ImageFilter.makeRuntimeShader(
            maskShader.asSkikoRuntimeShader(),
            "child",
            ImageFilter.makeCompose(postEffect.skiaImageFilter, filter),
        )
        filter = ImageFilter.makeBlend(BlendMode.SRC_OVER, filter, postBranch, null)
    }
    return filter.asComposeRenderEffect()
}
