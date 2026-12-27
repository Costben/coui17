// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(InternalCouiBlurApi::class)

package io.github.suqi8.coui.kmp.basic

import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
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
import kotlin.math.sqrt
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader as AndroidRuntimeShader

private const val FAST_APP_BAR_HWUI_RADIUS_TO_SIGMA = 0.57735f
private const val FAST_APP_BAR_IMPLIED_BOX_VAR_EXP2 = 7.5625f
private const val FAST_APP_BAR_PAD_BOTTOM_PX = 16f

private const val SINGLE_PASS_PROGRESSIVE_RAMP_SHADER = """
    uniform shader child;
    uniform float2 in_gradBand;
    uniform float in_curve;

    half4 main(float2 xy) {
        float raw = clamp((xy.y - in_gradBand.x) / (in_gradBand.y - in_gradBand.x), 0.0, 1.0);
        float rs = raw * raw * (3.0 - 2.0 * raw);
        float faded = rs > 0.0 ? pow(rs, in_curve) : 0.0;
        float w = 1.0 - faded;
        if (w <= 0.001) return half4(0.0);
        half4 src = child.eval(xy);
        if (src.a <= 0.001) return half4(0.0);
        return src * half(w);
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
    DisposableEffect(backdrop) {
        backdrop.acquireBackdropSampling()
        onDispose { backdrop.releaseBackdropSampling() }
    }

    val quarterLayer = rememberGraphicsLayer()
    var barCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val cache = remember { SinglePassAppBarBlurCache() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { if (it.isAttached) barCoords = it }
            .drawWithContent {
                val frac = scrollFraction().coerceIn(0f, 1f)
                if (frac <= 0.001f) return@drawWithContent
                val w = size.width
                val h = size.height
                if (w > 0f && h > 0f) {
                    val coords = barCoords
                    val qW = ceil(w * 0.25f).toInt().coerceAtLeast(1)
                    val qH = ceil((h + FAST_APP_BAR_PAD_BOTTOM_PX) * 0.25f).toInt().coerceAtLeast(1)

                    cache.ensureUpdated(
                        compH = h,
                        startFraction = materialRamp.blurStartFraction.coerceIn(0f, 0.95f),
                        curve = materialRamp.blurCurve,
                    )

                    quarterLayer.record(this, layoutDirection, IntSize(qW, qH)) {
                        with(backdrop) {
                            drawBackdrop(
                                density = this@drawWithContent,
                                coordinates = coords,
                                layerBlock = null,
                                downscaleFactor = 4,
                            )
                        }
                    }
                    quarterLayer.renderEffect = cache.effect
                    quarterLayer.alpha = frac
                    quarterLayer.topLeft = IntOffset.Zero
                    val residualX = backdrop.offsetResidualX
                    val residualY = backdrop.offsetResidualY
                    if (residualX != 0f || residualY != 0f) {
                        translate(-residualX, -residualY) {
                            scale(4f, 4f, Offset.Zero) {
                                drawLayer(quarterLayer)
                            }
                        }
                    } else {
                        scale(4f, 4f, Offset.Zero) {
                            drawLayer(quarterLayer)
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
private class SinglePassAppBarBlurCache {
    private var lastH = -1f
    private var lastStart = Float.NaN
    private var lastCurve = Float.NaN
    var effect: RenderEffect? = null

    private val rampShader by lazy { AndroidRuntimeShader(SINGLE_PASS_PROGRESSIVE_RAMP_SHADER) }

    fun ensureUpdated(compH: Float, startFraction: Float, curve: Float) {
        if (lastH == compH && lastStart == startFraction && lastCurve == curve && effect != null) return
        lastH = compH
        lastStart = startFraction
        lastCurve = curve

        val sigma0 = AppBarGlassDefaults.GradientBlurRadiusPx * FAST_APP_BAR_HWUI_RADIUS_TO_SIGMA
        val residual = ((sigma0 * sigma0 - FAST_APP_BAR_IMPLIED_BOX_VAR_EXP2) / 16f).coerceAtLeast(0.1f)
        val r0 = ((sqrt(residual) - 0.5f) / FAST_APP_BAR_HWUI_RADIUS_TO_SIGMA).coerceAtLeast(0.5f)

        val projFull = (startFraction * compH) * 0.25f
        var projZero = compH * 0.25f
        if (abs(projZero - projFull) < 1e-3f) projZero = projFull + 1e-3f

        rampShader.setFloatUniform("in_gradBand", projFull, projZero)
        rampShader.setFloatUniform("in_curve", curve.coerceIn(0.05f, 20f))

        val blur = AndroidRenderEffect.createBlurEffect(r0, r0, Shader.TileMode.CLAMP)
        val ramp = AndroidRenderEffect.createRuntimeShaderEffect(rampShader, "child")
        effect = AndroidRenderEffect.createChainEffect(ramp, blur).asComposeRenderEffect()
    }
}
