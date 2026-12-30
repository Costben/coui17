// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(InternalCouiBlurApi::class)

package io.github.suqi8.coui.kmp.basic

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.InternalCouiBlurApi
import io.github.suqi8.coui.kmp.blur.acquireBackdropSampling
import io.github.suqi8.coui.kmp.blur.releaseBackdropSampling
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader as AndroidRuntimeShader

private const val FAST_APP_BAR_HWUI_RADIUS_TO_SIGMA = 0.57735f
private const val FAST_APP_BAR_IMPLIED_BOX_VAR_EXP1 = 3.0265f
private const val FAST_APP_BAR_PAD_BOTTOM_PX = 24f
private const val FAST_APP_BAR_RADIUS_STEPS = 32
private const val FAST_APP_BAR_MIN_RADIUS_STEP = 5
private const val FAST_APP_BAR_HANDOFF_FRAC =
    FAST_APP_BAR_MIN_RADIUS_STEP.toFloat() / FAST_APP_BAR_RADIUS_STEPS.toFloat()

private const val FAST_APP_BAR_PROG_BLUR_H_SHADER = """
    uniform shader child;
    uniform float2 in_maxCoord;
    uniform float2 in_gradBand;
    uniform float in_curve;
    uniform float in_maxSigma1x;

    half4 main(float2 xy) {
        float raw = clamp((xy.y - in_gradBand.x) / (in_gradBand.y - in_gradBand.x), 0.0, 1.0);
        float rs = raw * raw * (3.0 - 2.0 * raw);
        float intensity = 1.0 - (rs > 0.0 ? pow(rs, in_curve) : 0.0);
        float targetSigma1x = in_maxSigma1x * intensity;
        float residualVarHalf = max(targetSigma1x * targetSigma1x - 3.0265, 0.0) * 0.25;
        float radius = max(2.0 * sqrt(residualVarHalf) - 1.0, 0.0);
        if (radius <= 0.001) {
            return child.eval(clamp(xy, float2(0.5), in_maxCoord));
        }
        float inv2s2 = -1.0 / (2.0 * (radius * 0.5 + 0.5) * (radius * 0.5 + 0.5));
        half4 color = child.eval(clamp(xy, float2(0.5), in_maxCoord));
        float total = 1.0;
        for (int j = 0; j < 9; j++) {
            float a = float(2 * j + 1);
            float ra = clamp(radius - a + 1.0, 0.0, 1.0);
            if (ra <= 0.0) break;
            float b = a + 1.0;
            float wa = exp(a * a * inv2s2) * ra;
            float wb = exp(b * b * inv2s2) * clamp(radius - b + 1.0, 0.0, 1.0);
            float wsum = wa + wb;
            float ox = (a * wa + b * wb) / wsum;
            color += (child.eval(clamp(xy + float2(ox, 0.0), float2(0.5), in_maxCoord)) +
                child.eval(clamp(xy - float2(ox, 0.0), float2(0.5), in_maxCoord))) * half(wsum);
            total += 2.0 * wsum;
        }
        return color / half(max(total, 0.0001));
    }
"""

private const val FAST_APP_BAR_PROG_BLUR_V_SHADER = """
    uniform shader child;
    uniform float2 in_maxCoord;
    uniform float2 in_gradBand;
    uniform float in_curve;
    uniform float in_maxSigma1x;

    half4 main(float2 xy) {
        float raw = clamp((xy.y - in_gradBand.x) / (in_gradBand.y - in_gradBand.x), 0.0, 1.0);
        float rs = raw * raw * (3.0 - 2.0 * raw);
        float intensity = 1.0 - (rs > 0.0 ? pow(rs, in_curve) : 0.0);
        float targetSigma1x = in_maxSigma1x * intensity;
        float mw = clamp(targetSigma1x / 2.70633, 0.0, 1.0);
        mw = mw * mw * (3.0 - 2.0 * mw);
        if (mw <= 0.001) return half4(0.0);
        float residualVarHalf = max(targetSigma1x * targetSigma1x - 3.0265, 0.0) * 0.25;
        float radius = max(2.0 * sqrt(residualVarHalf) - 1.0, 0.0);
        half4 color;
        if (radius <= 0.001) {
            color = child.eval(clamp(xy, float2(0.5), in_maxCoord));
        } else {
            float inv2s2 = -1.0 / (2.0 * (radius * 0.5 + 0.5) * (radius * 0.5 + 0.5));
            color = child.eval(clamp(xy, float2(0.5), in_maxCoord));
            float total = 1.0;
            for (int j = 0; j < 9; j++) {
                float a = float(2 * j + 1);
                float ra = clamp(radius - a + 1.0, 0.0, 1.0);
                if (ra <= 0.0) break;
                float b = a + 1.0;
                float wa = exp(a * a * inv2s2) * ra;
                float wb = exp(b * b * inv2s2) * clamp(radius - b + 1.0, 0.0, 1.0);
                float wsum = wa + wb;
                float oy = (a * wa + b * wb) / wsum;
                color += (child.eval(clamp(xy + float2(0.0, oy), float2(0.5), in_maxCoord)) +
                    child.eval(clamp(xy - float2(0.0, oy), float2(0.5), in_maxCoord))) * half(wsum);
                total += 2.0 * wsum;
            }
            color = color / half(max(total, 0.0001));
        }
        if (color.a <= 0.001) return half4(0.0);
        float ign = fract(52.9829189 * fract(dot(xy, float2(0.06711056, 0.00583715))));
        float dither = (ign - 0.5) * (1.5 / 255.0);
        half3 dithered = clamp(color.rgb + half3(dither) * color.a, half3(0.0), half3(color.a));
        return half4(dithered, color.a) * half(mw);
    }
"""

internal actual fun supportsFastProgressiveAppBarMaterial(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

@Composable
internal actual fun FastProgressiveAppBarMaterial(
    backdrop: Backdrop,
    scrollFraction: () -> Float,
    materialRamp: AppBarMaterialRamp,
    brush: Brush?,
    modifier: Modifier,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    FastProgressiveAppBarMaterialApi33(
        backdrop = backdrop,
        scrollFraction = scrollFraction,
        materialRamp = materialRamp,
        brush = brush,
        modifier = modifier,
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun FastProgressiveAppBarMaterialApi33(
    backdrop: Backdrop,
    scrollFraction: () -> Float,
    materialRamp: AppBarMaterialRamp,
    brush: Brush?,
    modifier: Modifier = Modifier,
) {
    val currentScrollFraction by rememberUpdatedState(scrollFraction)
    val snapshotWantsSampling by remember {
        derivedStateOf { currentScrollFraction() > 0.001f }
    }
    var drawWantsSampling by remember(backdrop) { mutableStateOf(false) }
    val activeSampling = snapshotWantsSampling || drawWantsSampling
    DisposableEffect(backdrop, activeSampling) {
        if (activeSampling) {
            backdrop.acquireBackdropSampling()
            onDispose { backdrop.releaseBackdropSampling() }
        } else {
            onDispose { }
        }
    }

    val halfLayer = rememberGraphicsLayer()
    var barCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val cache = remember { ProgressiveAppBarBlurCache() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { if (it.isAttached) barCoords = it }
            .drawWithContent {
                val frac = scrollFraction().coerceIn(0f, 1f)
                if (frac <= 0.001f) {
                    if (drawWantsSampling) drawWantsSampling = false
                    return@drawWithContent
                }
                if (!snapshotWantsSampling && !drawWantsSampling) {
                    drawWantsSampling = true
                }
                val w = size.width
                val h = size.height
                if (w > 0f && h > 0f) {
                    val coords = barCoords
                    val hW = ceil(w * 0.5f).toInt().coerceAtLeast(1)
                    val hH = ceil((h + FAST_APP_BAR_PAD_BOTTOM_PX) * 0.5f).toInt().coerceAtLeast(1)

                    val step = if (frac >= FAST_APP_BAR_HANDOFF_FRAC) {
                        (frac * FAST_APP_BAR_RADIUS_STEPS).roundToInt()
                            .coerceIn(FAST_APP_BAR_MIN_RADIUS_STEP, FAST_APP_BAR_RADIUS_STEPS)
                    } else {
                        FAST_APP_BAR_MIN_RADIUS_STEP
                    }
                    val layerAlpha = if (frac >= FAST_APP_BAR_HANDOFF_FRAC) {
                        1f
                    } else {
                        (frac / FAST_APP_BAR_HANDOFF_FRAC).coerceIn(0f, 1f)
                    }

                    val effect = cache.obtainEffect(
                        hW = hW,
                        hH = hH,
                        compH = h,
                        startFraction = materialRamp.blurStartFraction.coerceIn(0f, 0.95f),
                        curve = materialRamp.blurCurve,
                        step = step,
                    )

                    halfLayer.record(this, layoutDirection, IntSize(hW, hH)) {
                        with(backdrop) {
                            drawBackdrop(
                                density = this@drawWithContent,
                                coordinates = coords,
                                layerBlock = null,
                                downscaleFactor = 2,
                            )
                        }
                    }
                    halfLayer.renderEffect = effect
                    halfLayer.alpha = layerAlpha
                    halfLayer.topLeft = IntOffset.Zero
                    val residualX = backdrop.offsetResidualX
                    val residualY = backdrop.offsetResidualY
                    clipRect(0f, 0f, w, h) {
                        if (residualX != 0f || residualY != 0f) {
                            translate(-residualX, -residualY) {
                                scale(2f, 2f, Offset.Zero) {
                                    drawLayer(halfLayer)
                                }
                            }
                        } else {
                            scale(2f, 2f, Offset.Zero) {
                                drawLayer(halfLayer)
                            }
                        }
                    }
                    if (brush != null) {
                        drawRect(brush = brush, alpha = frac)
                    }
                }
                drawContent()
            },
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class ProgressiveAppBarBlurCache {
    private var lastHW = -1
    private var lastHH = -1
    private var lastH = -1f
    private var lastStart = Float.NaN
    private var lastCurve = Float.NaN
    private val effects = arrayOfNulls<RenderEffect>(FAST_APP_BAR_RADIUS_STEPS + 1)

    private val hShader by lazy { AndroidRuntimeShader(FAST_APP_BAR_PROG_BLUR_H_SHADER) }
    private val vShader by lazy { AndroidRuntimeShader(FAST_APP_BAR_PROG_BLUR_V_SHADER) }

    fun obtainEffect(
        hW: Int,
        hH: Int,
        compH: Float,
        startFraction: Float,
        curve: Float,
        step: Int,
    ): RenderEffect {
        val clampedStep = step.coerceIn(FAST_APP_BAR_MIN_RADIUS_STEP, FAST_APP_BAR_RADIUS_STEPS)
        if (lastHW != hW || lastHH != hH || lastH != compH || lastStart != startFraction || lastCurve != curve) {
            effects.fill(null)
            lastHW = hW
            lastHH = hH
            lastH = compH
            lastStart = startFraction
            lastCurve = curve
        }
        effects[clampedStep]?.let { return it }

        val projFull = (startFraction * compH) * 0.5f
        var projZero = compH * 0.5f
        if (abs(projZero - projFull) < 1e-3f) projZero = projFull + 1e-3f
        val clampedCurve = curve.coerceIn(0.05f, 20f)
        val maxCoordX = (hW - 0.5f).coerceAtLeast(0.5f)
        val maxCoordY = (hH - 0.5f).coerceAtLeast(0.5f)
        val maxSigma1x = AppBarGlassDefaults.GradientBlurRadiusPx *
            FAST_APP_BAR_HWUI_RADIUS_TO_SIGMA *
            (clampedStep.toFloat() / FAST_APP_BAR_RADIUS_STEPS.toFloat())

        hShader.setFloatUniform("in_maxCoord", maxCoordX, maxCoordY)
        hShader.setFloatUniform("in_gradBand", projFull, projZero)
        hShader.setFloatUniform("in_curve", clampedCurve)
        hShader.setFloatUniform("in_maxSigma1x", maxSigma1x)

        vShader.setFloatUniform("in_maxCoord", maxCoordX, maxCoordY)
        vShader.setFloatUniform("in_gradBand", projFull, projZero)
        vShader.setFloatUniform("in_curve", clampedCurve)
        vShader.setFloatUniform("in_maxSigma1x", maxSigma1x)

        val hEffect = AndroidRenderEffect.createRuntimeShaderEffect(hShader, "child")
        val vEffect = AndroidRenderEffect.createRuntimeShaderEffect(vShader, "child")
        return AndroidRenderEffect.createChainEffect(vEffect, hEffect).asComposeRenderEffect().also {
            effects[clampedStep] = it
        }
    }
}
