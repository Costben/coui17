// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
// SPDX-License-Identifier: MPL-2.0
package io.github.suqi8.coui.kmp.kit.effect

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RenderEffect
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sqrt

internal const val STATIC_FLOATING_MASK_PAD_PX = 2

internal expect val supportsStaticFloatingFastPath: Boolean

internal expect class CouiFloatingStaticCache() {
    val version: Int

    fun obtainEffect(
        node: CouiFloatingSurface,
        patchBounds: Rect,
        material: CouiFloatingMaterial,
        density: Float,
        contourGlowEnabled: Boolean,
        useMenuLightEdge: Boolean,
    ): RenderEffect?

    fun release()
}

internal fun floatingStaticMaskSize(widthPx: Float, heightPx: Float): Pair<Int, Int> {
    val w = ceil(widthPx).toInt().coerceAtLeast(1) + STATIC_FLOATING_MASK_PAD_PX * 2
    val h = ceil(heightPx).toInt().coerceAtLeast(1) + STATIC_FLOATING_MASK_PAD_PX * 2
    return w to h
}

internal fun floatingStaticFadeAlphaX(
    material: CouiFloatingMaterial,
    contourGlowEnabled: Boolean,
): Float {
    if (!contourGlowEnabled || material.innerGlowAlpha <= 1e-4f) return 0f
    return (if (material.strokeType == 2) 0.4f else 0.5f) * material.innerGlowAlpha
}

internal fun floatingStaticEdgeScale(
    material: CouiFloatingMaterial,
    contourGlowEnabled: Boolean,
): Float {
    if (!contourGlowEnabled || material.edgeAlpha <= 1e-4f) return 0f
    return 2f * material.edgeAlpha
}

/**
 * Lightweight static composite shader matching `couiFloatingStandaloneShader()` pixel-for-pixel
 * while reading pre-baked `(R = rawGlow, G = 0.5 * rawLine, B = cover)` from `u_maskShader`
 * instead of evaluating ~300 lines of per-pixel SDF / pow / perimeter geometry ALU every frame.
 */
internal val CouiFloatingStaticCompositeShader: String = CouiMaterialShaderFunctions + CouiEdgeColorFunctions + """
    uniform shader u_originShader;
    uniform shader u_maskShader;
    uniform float2 u_size;
    uniform float2 u_maskOrigin;
    uniform float u_alpha;
    uniform float u_fadeAlphaX;
    uniform float u_edgeScale;
    uniform float uUseMenuLightEdge;
    uniform float3 u_lightColor;
    layout(color) uniform half4 u_themeTint;

    half4 main(float2 position) {
        half4 mask = u_maskShader.eval(position - u_maskOrigin);
        float cover = float(mask.b);
        if (cover <= 1e-6) {
            return half4(0.0);
        }
        half4 originCol = u_originShader.eval(min(max(position, float2(2.0)), u_size));
        half4 rawCol = half4(clamp(float4(float3(originCol.rgb) / max(float(originCol.a), 1e-6), 1.0), 0.0, 1.0));
        half4 outputCol = rawCol;
        bool useMenuLightEdge = uUseMenuLightEdge > 0.5;
        float fadeAlpha = float(mask.r) * u_fadeAlphaX;
        if (fadeAlpha > 1e-6) {
            float gray = clamp((dot(float3(0.2126, 0.7152, 0.0722), float3(outputCol.rgb)) - 0.6) * 1.6, 0.0, 1.0);
            fadeAlpha *= (1.0 - gray) * (1.0 - gray);
            if (fadeAlpha > 1e-6) {
                half4 fadeColor = half4(half3(u_lightColor), half(fadeAlpha));
                if (!useMenuLightEdge) fadeColor.rgb += outputCol.rgb;
                outputCol = half4(clamp(mix(outputCol.rgb, fadeColor.rgb, fadeColor.a), half(0.0), half(1.0)), half(1.0));
            }
        }
        float lineAlpha = clamp(float(mask.g) * u_edgeScale, 0.0, 1.0);
        if (lineAlpha > 1e-6) {
            half4 edgeRef = useMenuLightEdge ? lightEdgeReferenceColor(rawCol) : rawCol;
            outputCol = mix(outputCol, couiEdgeColor(edgeRef, u_lightColor, useMenuLightEdge), half(lineAlpha));
        }
        outputCol = clamp(outputCol, half(0.0), half(1.0));
        if (u_themeTint.a > half(0.0)) {
            outputCol.rgb = half3(
                mix(
                    float3(outputCol.rgb),
                    luminosity(float3(outputCol.rgb), float3(u_themeTint.rgb)),
                    float(u_themeTint.a)
                )
            );
        }
        outputCol *= half(cover) * originCol.a;
        outputCol.rgb = clamp(outputCol.rgb, half3(0.0), half3(outputCol.a));
        return outputCol * half(u_alpha);
    }
"""

/**
 * Bakes the resting static geometry mask of a single floating surface into an opaque (`A = 0xFF`)
 * ARGB_8888 pixel buffer so Android `Bitmap.createBitmap` and `RuntimeShader.setInputBuffer` never
 * truncate channels via premultiplication or color-space conversion:
 * - `R`: normalized inner glow factor (`getShadowAlpha`, `[0, 1]`, with sub-LSB IGN dither)
 * - `G`: half-scaled normalized directional edge weight (`0.5 * (0.7 * near + far)`, `[0, 1]`)
 * - `B`: exact anti-aliased SDF coverage (`smoothstep(aa, -aa, sdf)`, `[0, 1]`)
 *
 * Includes a [STATIC_FLOATING_MASK_PAD_PX] zero-coverage border so `CLAMP` tiling emits zero
 * coverage across any `materialRect` extension margin.
 */
internal fun bakeFloatingStaticMaskPixels(
    widthPx: Float,
    heightPx: Float,
    cornerRadius: Float,
    cornerWeight: Float,
    density: Float,
    material: CouiFloatingMaterial,
    contourGlowEnabled: Boolean,
): IntArray {
    val (w, h) = floatingStaticMaskSize(widthPx, heightPx)
    val pixels = IntArray(w * h) { 0xFF000000.toInt() }
    if (widthPx <= 0f || heightPx <= 0f) return pixels

    val halfW = widthPx * 0.5f
    val halfH = heightPx * 0.5f
    val clampedCorner = cornerRadius.coerceIn(0f, min(halfW, halfH))
    val ball = floatArrayOf(halfW, halfH, halfW, halfH, clampedCorner, cornerWeight, 1f, 1f)
    val baseCtx = floatingShapeContext(halfW, halfH, cornerWeight, clampedCorner)
    val bakeGlow = contourGlowEnabled && material.innerGlowAlpha > 1e-4f
    val bakeEdge = contourGlowEnabled && material.edgeAlpha > 1e-4f

    val glow = if (bakeGlow) {
        floatingInnerGlow(ball, material.innerGlowAlpha, material.strokeType, material.innerGlowScale)
    } else {
        null
    }
    val shadowCtx = glow?.let { floatingShadowShapeContext(ball, it) }
    val fadeLine = if (glow != null) -glow[6] else 0f
    val fadeOffsetX = glow?.get(7) ?: 0f
    val fadeOffsetY = glow?.get(8) ?: 0f
    val fadePara1 = glow?.get(11) ?: 0f
    val fadePara2 = glow?.get(12) ?: 0f
    val fadeSkipX = glow?.get(24) ?: 0f
    val fadeSkipY = glow?.get(25) ?: 0f

    val edge = if (bakeEdge) {
        floatingEdge(ball, material.edgeWidthDp * density, 1f, material.strokeType)
    } else {
        null
    }
    val edgeNearX = edge?.get(3) ?: 0f
    val edgeNearY = edge?.get(4) ?: 0f
    val edgeFarX = edge?.get(5) ?: 0f
    val edgeFarY = edge?.get(6) ?: 0f
    val edgeAlphaNear = edge?.get(7) ?: 0f
    val edgeAlphaFar = edge?.get(8) ?: 0f
    val edgePara1 = edge?.get(14) ?: 0f
    val edgePara2 = edge?.get(15) ?: 0f
    val distanceAll = edge?.get(16) ?: 0f
    val disPoint = edge?.get(18) ?: 0f
    val flagSign = edge?.get(19) ?: 0f
    val fadeNear0 = edge?.get(20) ?: 0f
    val fadeNear1 = edge?.get(21) ?: 0f
    val fadeFar0 = edge?.get(22) ?: 0f
    val fadeFar1 = edge?.get(23) ?: 0f
    val symX = edge?.get(24) ?: 0f
    val symY = edge?.get(25) ?: 0f
    val twoDistAll = edge?.get(26) ?: 0f
    val maxEdgeDepth = edge?.get(27) ?: 0f

    val isWeightRoundRect = cornerWeight >= 2f
    val pad = STATIC_FLOATING_MASK_PAD_PX.toFloat()

    for (my in 0 until h) {
        val localY = (my + 0.5f) - pad
        val py = halfH - localY
        val rowOff = my * w
        val posNewY = py - fadeOffsetY
        val absPosNewY = abs(posNewY)
        for (mx in 0 until w) {
            val localX = (mx + 0.5f) - pad
            val px = localX - halfW
            val sdf = cpuSmoothSdfD(px, py, baseCtx, 0)
            if (sdf >= 2f) continue

            val cover = if (sdf <= -2f) {
                1f
            } else {
                val aaFactor = cpuAaFactor(px, py, baseCtx, 0)
                val fw = abs(cpuSmoothSdfD(px + 0.5f, py, baseCtx, 0) - cpuSmoothSdfD(px - 0.5f, py, baseCtx, 0)) +
                    abs(cpuSmoothSdfD(px, py + 0.5f, baseCtx, 0) - cpuSmoothSdfD(px, py - 0.5f, baseCtx, 0))
                val aa = max(1e-6f, 1e-6f + (fw - 1e-6f) * aaFactor)
                1f - cpuSmoothstep(-aa, aa, sdf)
            }
            if (cover <= 1e-6f) continue

            var rawGlow = 0f
            if (bakeGlow && shadowCtx != null) {
                val posNewX = px - fadeOffsetX
                if (!isWeightRoundRect || abs(posNewX) > fadeSkipX || absPosNewY > fadeSkipY) {
                    val fadeSdf = cpuSmoothSdfD(posNewX, posNewY, shadowCtx, 0)
                    rawGlow = cpuGetShadowAlpha(fadeLine, fadeSdf, sdf, fadePara1, fadePara2)
                    if (rawGlow > 0.001f) {
                        // Sub-LSB IGN dither eliminates 8-bit quantization banding across wide inner glow.
                        val ignRaw = 52.9829189f * cpuFract(mx * 0.06711056f + my * 0.00583715f)
                        val dither = (cpuFract(ignRaw) - 0.5f) * (1f / 255f)
                        rawGlow = (rawGlow + dither).coerceIn(0f, 1f)
                    }
                }
            }

            var rawLineHalf = 0f
            if (bakeEdge && sdf >= -maxEdgeDepth) {
                val len2 = px * px + py * py
                if (len2 >= 1e-6f) {
                    val invLen = 1f / sqrt(len2)
                    val dirX = px * invLen
                    val dirY = py * invLen
                    val adx = abs(dirX)
                    val ady = abs(dirY)
                    val posNX = min(adx * halfH / max(0.001f, ady), halfW) * sign(dirX)
                    val posNY = min(ady * halfW / max(0.001f, adx), halfH) * sign(dirY)
                    val flag = flagSign * (symX * posNX + symY * posNY)
                    val disPos = abs(posNX - halfW) + abs(posNY - halfH)
                    var distNear = if (flag >= 0f) abs(disPoint - disPos) else disPoint + disPos
                    distNear = min(twoDistAll - distNear, distNear)
                    var lineNearAlpha = edgeAlphaNear * cpuSmoothstep(fadeNear0, fadeNear1, distNear)
                    var lineFarAlpha = edgeAlphaFar * cpuSmoothstep(fadeFar0, fadeFar1, distanceAll - distNear)
                    var lineNearSdf = cpuSmoothstep(-edgeNearY, -edgeNearX, sdf)
                    var lineFarSdf = cpuSmoothstep(-edgeFarY, -edgeFarX, sdf)
                    if (edgePara2 > 1e-6f) {
                        val np = if (lineNearSdf > 0f) lineNearSdf.pow(edgePara1) else 0f
                        val fp = if (lineFarSdf > 0f) lineFarSdf.pow(edgePara1) else 0f
                        lineNearSdf = np * edgePara2 + (1f - edgePara2) * lineNearSdf
                        lineFarSdf = fp * edgePara2 + (1f - edgePara2) * lineFarSdf
                    }
                    lineNearAlpha *= lineNearSdf
                    lineFarAlpha *= lineFarSdf
                    rawLineHalf = (0.5f * (lineNearAlpha + lineFarAlpha)).coerceIn(0f, 1f)
                }
            }

            val rInt = (rawGlow * 255f + 0.5f).toInt().coerceIn(0, 255)
            val gInt = (rawLineHalf * 255f + 0.5f).toInt().coerceIn(0, 255)
            val bInt = (cover * 255f + 0.5f).toInt().coerceIn(0, 255)
            pixels[rowOff + mx] = 0xFF000000.toInt() or (rInt shl 16) or (gInt shl 8) or bInt
        }
    }
    return pixels
}

private fun cpuFract(x: Float): Float = x - floor(x)

private fun cpuSmoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val denom = edge1 - edge0
    if (abs(denom) < 1e-8f) return if (x < edge0) 0f else 1f
    val t = ((x - edge0) / denom).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun cpuGetShadowAlpha(fadeLine: Float, fadeSdf: Float, d: Float, para1: Float, para2: Float): Float {
    var alpha = cpuSmoothstep(fadeLine, 0f, fadeSdf) * cpuSmoothstep(fadeLine, 0f, d)
    if (para2 > 1e-6f) {
        val p = if (alpha > 0f) alpha.pow(para1) else 0f
        alpha = p * para2 + (1f - para2) * alpha
    }
    return alpha
}

private fun cpuSdCapsule(px: Float, py: Float, ctx: FloatArray, offset: Int): Float {
    val isVert = ctx[offset + 4] > 0.5f
    val plx = if (isVert) py else px
    val ply = if (isVert) px else py
    val qx = hypot(plx, 1f)
    val qy = hypot(ply, 1f)
    val r = ctx[offset + 6]
    val a = ctx[offset + 7]
    val kMaxEff = ctx[offset + 8]
    val xBandEff = ctx[offset + 9]
    val yBandEff = ctx[offset + 10]
    val s = qx - a
    val xHard = max(s, 0f)
    val xSoft = if (kMaxEff > 0f) 0.5f * (s + sqrt(s * s + kMaxEff * kMaxEff)) else xHard
    val wx = 1f - cpuSmoothstep(0f, max(xBandEff, 1e-3f), abs(s))
    val wy = cpuSmoothstep(r - max(yBandEff, 1e-3f), r, qy)
    val w = (wx * wy).coerceIn(0f, 1f)
    val x = xHard + (xSoft - xHard) * w
    return hypot(x, qy) - r
}

private fun cpuSdRoundRect(px: Float, py: Float, halfX: Float, halfY: Float, r: Float, n: Float): Float {
    val qx = abs(px) - halfX + r
    val qy = abs(py) - halfY + r
    if (qx > 0f && qy > 0f) {
        val dCorner = if (n < 2.000001f) {
            hypot(qx, qy)
        } else {
            val m = max(qx, qy)
            if (m < 1e-8f) {
                0f
            } else {
                val ux = (qx / m).coerceAtLeast(1e-8f)
                val uy = (qy / m).coerceAtLeast(1e-8f)
                m * (ux.pow(n) + uy.pow(n)).coerceAtLeast(1e-6f).pow(1f / n)
            }
        }
        return dCorner - r
    }
    return max(qx, qy) - r
}

private fun cpuSmoothSdfD(px: Float, py: Float, ctx: FloatArray, offset: Int): Float {
    val halfX = ctx[offset]
    val halfY = ctx[offset + 1]
    val weight = ctx[offset + 2]
    val r = ctx[offset + 3]
    return if (weight < 2f) {
        if (weight > 1.005f) {
            val t = cpuSmoothstep(2f, 1f, weight)
            val dG2 = cpuSdRoundRect(px, py, halfX, halfY, r, 2f)
            val dCap = cpuSdCapsule(px, py, ctx, offset)
            dG2 + (dCap - dG2) * t
        } else {
            cpuSdCapsule(px, py, ctx, offset)
        }
    } else {
        cpuSdRoundRect(px, py, halfX, halfY, r, weight)
    }
}

private fun cpuAaFactor(px: Float, py: Float, ctx: FloatArray, offset: Int): Float {
    val halfX = ctx[offset]
    val halfY = ctx[offset + 1]
    val weight = ctx[offset + 2]
    val r = ctx[offset + 3]
    val transitionPixels: Float
    val cornerZone: Float
    if (weight < 2f) {
        transitionPixels = ctx[offset + 11]
        val isVert = ctx[offset + 4] > 0.5f
        val plx = if (isVert) py else px
        val zoneCap = abs(plx) - ctx[offset + 7]
        cornerZone = if (weight > 1.005f) {
            val t = cpuSmoothstep(2f, 1f, weight)
            val zoneG2 = min(abs(px) - halfX + r, abs(py) - halfY + r)
            zoneG2 + (zoneCap - zoneG2) * t
        } else {
            zoneCap
        }
    } else {
        transitionPixels = 4f
        cornerZone = min(abs(px) - halfX + r, abs(py) - halfY + r)
    }
    return cpuSmoothstep(-transitionPixels - 2f, -transitionPixels * 0.2f, cornerZone)
}
