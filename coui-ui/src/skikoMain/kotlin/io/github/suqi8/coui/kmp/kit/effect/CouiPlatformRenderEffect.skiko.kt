// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
// SPDX-License-Identifier: MPL-2.0
package io.github.suqi8.coui.kmp.kit.effect

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.skiaImageFilter
import androidx.compose.ui.graphics.toArgb
import io.github.suqi8.coui.kmp.shader.RuntimeShader
import io.github.suqi8.coui.kmp.shader.asSkikoRuntimeShader
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.BlendMode as SkiaBlendMode

internal actual fun isKitSurfaceSupported(): Boolean = true

internal actual fun isKitRenderEffectSupported(): Boolean = true

// Skiko/Metal supports floating surfaces, metaball fusion, and CADisplayLink VSync springs.
internal actual fun isKitSearchBarSupported(): Boolean = true

internal actual val isAgslEs3Supported: Boolean = false

internal actual val preferFastAnimatingFloatingSurfaces: Boolean = true

internal actual val useDownscaledBackdropBlurLayer: Boolean = true

internal actual val useSharedTopStripBackdropLayer: Boolean = false

internal actual val useDownscaledFloatingMaterialInputLayer: Boolean = false

internal actual fun RuntimeShader.asComposeRenderEffect(inputUniformName: String): RenderEffect = ImageFilter.makeRuntimeShader(
    asSkikoRuntimeShader(),
    inputUniformName,
    null,
).asComposeRenderEffect()

internal actual fun createBlurRenderEffect(
    radiusX: Float,
    radiusY: Float,
    edgeTreatment: TileMode,
): RenderEffect {
    val sigmaX = if (radiusX > 0f) radiusX * 0.57735f + 0.5f else 0f
    val sigmaY = if (radiusY > 0f) radiusY * 0.57735f + 0.5f else 0f
    if (sigmaX <= 0f && sigmaY <= 0f) {
        return ImageFilter.makeOffset(0f, 0f, null, null).asComposeRenderEffect()
    }
    // Skia's ImageFilter.makeBlur bakes ceil(3 * sigma) into its generated Metal MSL shader, so
    // an animating blur radius (e.g. TopAppBarSearch expand/collapse 0..30px) compiles 20+ separate
    // Metal PSOs mid-animation. Route Decal blurs through one unified separable RuntimeShader so
    // every radius shares a single Metal pipeline.
    if (edgeTreatment == TileMode.Decal) {
        return cachedUnifiedDecalBlurEffect(sigmaX, sigmaY)
    }
    // Large Mirror blurs (e.g. toolbar glass sampling at 3x Retina): 0.25x for sigma >= 12px
    // (1/16 pixel count, matching coui-blur's 4x downscale band) and 0.5x for 8..12px, giving
    // visually identical smooth Gaussian output at ~8-32x lower Metal GPU cost.
    if (edgeTreatment == TileMode.Mirror && sigmaX >= 8f && sigmaY >= 8f) {
        val scale = if (sigmaX >= 12f && sigmaY >= 12f) 0.25f else 0.5f
        val invScale = 1f / scale
        val down = ImageFilter.makeMatrixTransform(
            Matrix33.makeScale(scale, scale),
            SamplingMode.LINEAR,
            null,
        )
        val blurred = ImageFilter.makeBlur(
            sigmaX * scale,
            sigmaY * scale,
            FilterTileMode.MIRROR,
            down,
            null,
        )
        return ImageFilter.makeMatrixTransform(
            Matrix33.makeScale(invScale, invScale),
            SamplingMode.LINEAR,
            blurred,
        ).asComposeRenderEffect()
    }
    return ImageFilter.makeBlur(sigmaX, sigmaY, edgeTreatment.toSkiaFilterTileMode(), null, null).asComposeRenderEffect()
}

private val backdropClampBlurCache = HashMap<Int, RenderEffect>(64)

internal actual fun createBackdropBlurRenderEffect(radiusPx: Float): RenderEffect {
    val sigma = if (radiusPx > 0f) radiusPx * 0.57735f + 0.5f else 0f
    if (sigma <= 0f) {
        return ImageFilter.makeOffset(0f, 0f, null, null).asComposeRenderEffect()
    }
    // Quantize animated fullscreen backdrop blur into coarse sigma buckets and downscale large
    // radii (0.5x at 8..12px, 0.25x at >=12px) so Skiko/Metal stays 120Hz on 3x Retina displays
    // with minimal PSO compilation and zero edge darkening (FilterTileMode.CLAMP).
    val quantizedSigma = when {
        sigma >= 12f -> kotlin.math.round(sigma / 2f) * 2f
        sigma >= 8f -> kotlin.math.round(sigma)
        else -> kotlin.math.round(sigma * 2f) / 2f
    }.coerceAtLeast(0.5f)
    val key = (quantizedSigma * 2f).toInt()
    backdropClampBlurCache[key]?.let { return it }
    val created = if (quantizedSigma >= 8f) {
        val scale = if (quantizedSigma >= 12f) 0.25f else 0.5f
        val invScale = 1f / scale
        val down = ImageFilter.makeMatrixTransform(
            Matrix33.makeScale(scale, scale),
            SamplingMode.LINEAR,
            null,
        )
        val blurred = ImageFilter.makeBlur(
            quantizedSigma * scale,
            quantizedSigma * scale,
            FilterTileMode.CLAMP,
            down,
            null,
        )
        ImageFilter.makeMatrixTransform(
            Matrix33.makeScale(invScale, invScale),
            SamplingMode.LINEAR,
            blurred,
        ).asComposeRenderEffect()
    } else {
        ImageFilter.makeBlur(quantizedSigma, quantizedSigma, FilterTileMode.CLAMP, null, null).asComposeRenderEffect()
    }
    if (backdropClampBlurCache.size >= 64) backdropClampBlurCache.clear()
    backdropClampBlurCache[key] = created
    return created
}

private val backdropDirectClampBlurCache = HashMap<Int, RenderEffect>(64)

internal actual fun createDirectBackdropBlurRenderEffect(radiusPx: Float): RenderEffect {
    val sigma = if (radiusPx > 0f) radiusPx * 0.57735f + 0.5f else 0f
    if (sigma <= 0f) {
        return ImageFilter.makeOffset(0f, 0f, null, null).asComposeRenderEffect()
    }
    val quantizedSigma = when {
        sigma >= 12f -> kotlin.math.round(sigma / 2f) * 2f
        sigma >= 8f -> kotlin.math.round(sigma)
        else -> kotlin.math.round(sigma * 2f) / 2f
    }.coerceAtLeast(0.5f)
    val key = (quantizedSigma * 2f).toInt()
    backdropDirectClampBlurCache[key]?.let { return it }
    val created = ImageFilter.makeBlur(quantizedSigma, quantizedSigma, FilterTileMode.CLAMP, null, null).asComposeRenderEffect()
    if (backdropDirectClampBlurCache.size >= 64) backdropDirectClampBlurCache.clear()
    backdropDirectClampBlurCache[key] = created
    return created
}

private val unifiedDecalBlurCache = HashMap<Long, RenderEffect>(32)

private fun cachedUnifiedDecalBlurEffect(sigmaX: Float, sigmaY: Float): RenderEffect {
    val qx = (sigmaX * 4f).toInt().coerceAtLeast(0).toLong()
    val qy = (sigmaY * 4f).toInt().coerceAtLeast(0).toLong()
    val key = (qx shl 32) or (qy and 0xFFFFFFFFL)
    unifiedDecalBlurCache[key]?.let { return it }
    val created = createUnifiedDecalBlurEffect(qx / 4f, qy / 4f)
    if (unifiedDecalBlurCache.size >= 64) unifiedDecalBlurCache.clear()
    unifiedDecalBlurCache[key] = created
    return created
}

private const val UNIFIED_DECAL_BLUR_MAX_TAPS = 5

internal const val SKIKO_UNIFIED_DECAL_BLUR_SHADER = """
    uniform shader child;
    uniform float2 in_step;
    uniform float in_sigma;
    uniform float in_taps;

    half4 main(float2 xy) {
        if (in_sigma <= 0.05 || in_taps < 1.0) {
            return child.eval(xy);
        }
        float inv2s2 = -0.5 / (in_sigma * in_sigma);
        half4 sum = child.eval(xy);
        float weightSum = 1.0;
        for (int i = 1; i <= $UNIFIED_DECAL_BLUR_MAX_TAPS; i++) {
            float fi = float(i);
            if (fi > in_taps) break;
            float2 offset = in_step * fi;
            float dist = length(offset);
            float w = exp(dist * dist * inv2s2);
            sum += (child.eval(xy + offset) + child.eval(xy - offset)) * half(w);
            weightSum += 2.0 * w;
        }
        return sum / half(weightSum);
    }
"""

private fun createUnifiedDecalBlurEffect(sigmaX: Float, sigmaY: Float): RenderEffect {
    var filter: ImageFilter? = null
    if (sigmaX > 0.05f) {
        val reach = kotlin.math.ceil(sigmaX * 2.2f).coerceAtLeast(1f)
        val stride = kotlin.math.max(1f, reach / UNIFIED_DECAL_BLUR_MAX_TAPS)
        val taps = kotlin.math.ceil(reach / stride).coerceIn(1f, UNIFIED_DECAL_BLUR_MAX_TAPS.toFloat())
        val hShader = RuntimeShader(SKIKO_UNIFIED_DECAL_BLUR_SHADER).apply {
            setFloatUniform("in_step", stride, 0f)
            setFloatUniform("in_sigma", sigmaX)
            setFloatUniform("in_taps", taps)
        }
        filter = ImageFilter.makeRuntimeShader(hShader.asSkikoRuntimeShader(), "child", null)
    }
    if (sigmaY > 0.05f) {
        val reach = kotlin.math.ceil(sigmaY * 2.2f).coerceAtLeast(1f)
        val stride = kotlin.math.max(1f, reach / UNIFIED_DECAL_BLUR_MAX_TAPS)
        val taps = kotlin.math.ceil(reach / stride).coerceIn(1f, UNIFIED_DECAL_BLUR_MAX_TAPS.toFloat())
        val vShader = RuntimeShader(SKIKO_UNIFIED_DECAL_BLUR_SHADER).apply {
            setFloatUniform("in_step", 0f, stride)
            setFloatUniform("in_sigma", sigmaY)
            setFloatUniform("in_taps", taps)
        }
        val vFilter = ImageFilter.makeRuntimeShader(vShader.asSkikoRuntimeShader(), "child", null)
        filter = if (filter != null) ImageFilter.makeCompose(vFilter, filter) else vFilter
    }
    return (filter ?: ImageFilter.makeOffset(0f, 0f, null, null)).asComposeRenderEffect()
}

internal actual fun createChainRenderEffect(outer: RenderEffect, inner: RenderEffect): RenderEffect = ImageFilter.makeCompose(
    outer.skiaImageFilter,
    inner.skiaImageFilter,
).asComposeRenderEffect()

internal actual fun createOffsetRenderEffect(offsetX: Float, offsetY: Float): RenderEffect = ImageFilter.makeOffset(offsetX, offsetY, null, null).asComposeRenderEffect()

internal actual fun createBlendModeRenderEffect(
    dst: RenderEffect,
    src: RenderEffect,
    blendMode: BlendMode,
): RenderEffect = ImageFilter.makeBlend(
    blendMode.toSkiaBlendMode(),
    dst.skiaImageFilter,
    src.skiaImageFilter,
    null,
).asComposeRenderEffect()

internal actual fun createBlendModeColorFilterRenderEffect(
    color: Color,
    blendMode: BlendMode,
    renderEffect: RenderEffect,
): RenderEffect = ImageFilter.makeColorFilter(
    ColorFilter.makeBlend(color.toArgb(), blendMode.toSkiaBlendMode()),
    renderEffect.skiaImageFilter,
    null,
).asComposeRenderEffect()

internal actual fun createFloatingMaterialInputEffect(
    blurRadius: Float,
    firstColor: Color,
    firstBlendMode: BlendMode,
    secondColor: Color,
    secondBlendMode: BlendMode,
): RenderEffect {
    val sigma = if (blurRadius > 0f) blurRadius * 0.57735f + 0.5f else 0f
    if (sigma >= 8f) {
        val scale = if (sigma >= 12f) 0.25f else 0.5f
        val invScale = 1f / scale
        val down = ImageFilter.makeMatrixTransform(
            Matrix33.makeScale(scale, scale),
            SamplingMode.LINEAR,
            null,
        )
        val blurred = ImageFilter.makeBlur(
            sigma * scale,
            sigma * scale,
            FilterTileMode.MIRROR,
            down,
            null,
        )
        val color1 = ImageFilter.makeColorFilter(
            ColorFilter.makeBlend(firstColor.toArgb(), firstBlendMode.toSkiaBlendMode()),
            blurred,
            null,
        )
        val color2 = ImageFilter.makeColorFilter(
            ColorFilter.makeBlend(secondColor.toArgb(), secondBlendMode.toSkiaBlendMode()),
            color1,
            null,
        )
        return ImageFilter.makeMatrixTransform(
            Matrix33.makeScale(invScale, invScale),
            SamplingMode.LINEAR,
            color2,
        ).asComposeRenderEffect()
    }
    val blur = if (blurRadius == 0f) {
        createOffsetRenderEffect(0f, 0f)
    } else {
        createBlurRenderEffect(blurRadius, blurRadius, TileMode.Mirror)
    }
    val color1 = createBlendModeColorFilterRenderEffect(firstColor, firstBlendMode, blur)
    return createBlendModeColorFilterRenderEffect(secondColor, secondBlendMode, color1)
}

internal actual typealias PlatformRenderEffect = ImageFilter

internal actual fun PlatformRenderEffect.asComposePlatformRenderEffect(): RenderEffect = asComposeRenderEffect()

internal actual fun RenderEffect.asPlatformRenderEffect(): PlatformRenderEffect = skiaImageFilter

private fun TileMode.toSkiaFilterTileMode(): FilterTileMode = when (this) {
    TileMode.Clamp -> FilterTileMode.CLAMP
    TileMode.Repeated -> FilterTileMode.REPEAT
    TileMode.Mirror -> FilterTileMode.MIRROR
    TileMode.Decal -> FilterTileMode.DECAL
    else -> FilterTileMode.CLAMP
}

private fun BlendMode.toSkiaBlendMode(): SkiaBlendMode = when (this) {
    BlendMode.Clear -> SkiaBlendMode.CLEAR
    BlendMode.Src -> SkiaBlendMode.SRC
    BlendMode.Dst -> SkiaBlendMode.DST
    BlendMode.SrcOver -> SkiaBlendMode.SRC_OVER
    BlendMode.DstOver -> SkiaBlendMode.DST_OVER
    BlendMode.SrcIn -> SkiaBlendMode.SRC_IN
    BlendMode.DstIn -> SkiaBlendMode.DST_IN
    BlendMode.SrcOut -> SkiaBlendMode.SRC_OUT
    BlendMode.DstOut -> SkiaBlendMode.DST_OUT
    BlendMode.SrcAtop -> SkiaBlendMode.SRC_ATOP
    BlendMode.DstAtop -> SkiaBlendMode.DST_ATOP
    BlendMode.Xor -> SkiaBlendMode.XOR
    BlendMode.Plus -> SkiaBlendMode.PLUS
    BlendMode.Modulate -> SkiaBlendMode.MODULATE
    BlendMode.Screen -> SkiaBlendMode.SCREEN
    BlendMode.Overlay -> SkiaBlendMode.OVERLAY
    BlendMode.Darken -> SkiaBlendMode.DARKEN
    BlendMode.Lighten -> SkiaBlendMode.LIGHTEN
    BlendMode.ColorDodge -> SkiaBlendMode.COLOR_DODGE
    BlendMode.ColorBurn -> SkiaBlendMode.COLOR_BURN
    BlendMode.Hardlight -> SkiaBlendMode.HARD_LIGHT
    BlendMode.Softlight -> SkiaBlendMode.SOFT_LIGHT
    BlendMode.Difference -> SkiaBlendMode.DIFFERENCE
    BlendMode.Exclusion -> SkiaBlendMode.EXCLUSION
    BlendMode.Multiply -> SkiaBlendMode.MULTIPLY
    BlendMode.Hue -> SkiaBlendMode.HUE
    BlendMode.Saturation -> SkiaBlendMode.SATURATION
    BlendMode.Color -> SkiaBlendMode.COLOR
    BlendMode.Luminosity -> SkiaBlendMode.LUMINOSITY
    else -> SkiaBlendMode.SRC_OVER
}
