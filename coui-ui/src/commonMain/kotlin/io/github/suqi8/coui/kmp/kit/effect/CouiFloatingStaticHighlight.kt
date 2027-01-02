// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
// SPDX-License-Identifier: MPL-2.0
package io.github.suqi8.coui.kmp.kit.effect

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import io.github.suqi8.coui.kmp.basic.buildAnalyticCouiCapsuleRoundRects
import io.github.suqi8.coui.kmp.basic.toSingleRRectPaths
import io.github.suqi8.coui.kmp.kit.shape.CouiCapsuleShape
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sqrt

internal expect val supportsStaticFloatingFastPath: Boolean

internal class StaticFloatingHighlight(
    val image: ImageBitmap?,
    val blendMode: BlendMode,
    val clipPaths: List<Path>,
    val bounds: Rect,
)

internal expect class CouiFloatingStaticCache() {
    val version: Int

    fun obtain(
        node: CouiFloatingSurface,
        material: CouiFloatingMaterial,
        shape: Shape,
        density: Float,
        contourGlowEnabled: Boolean,
    ): StaticFloatingHighlight?

    fun release()
}

internal fun isAnalyticFloatingStaticShapeSupported(
    node: CouiFloatingSurface,
    shape: Shape,
): Boolean {
    val w = node.bounds.width
    val h = node.bounds.height
    if (w <= 0f || h <= 0f) return false
    if (node.cornerWeight in 1.999f..2.001f) return true
    if (node.cornerWeight < 2f && shape === CouiCapsuleShape) {
        val longSide = max(w, h)
        val shortSide = min(w, h)
        return longSide >= shortSide * 1.45f
    }
    return false
}

internal fun buildFloatingStaticClipPaths(
    node: CouiFloatingSurface,
    shape: Shape,
): List<Path> {
    if (node.cornerWeight in 1.999f..2.001f) {
        val cr = node.resolvedCornerRadius
        return listOf(
            Path().apply {
                addRoundRect(RoundRect(node.bounds, CornerRadius(cr, cr)))
            },
        )
    }
    if (node.cornerWeight < 2f && shape === CouiCapsuleShape) {
        return buildAnalyticCouiCapsuleRoundRects(node.bounds).toSingleRRectPaths()
    }
    return emptyList()
}

internal fun isDarkFloatingStaticMaterial(material: CouiFloatingMaterial): Boolean = material.secondColor.luminance() < 0.5f

// Calibrated against CouiFloatingShader's blendShadowColor + blendEdge over Luminosity-tinted
// light (0.70..0.94) and dark (0.15..0.32) floating glass surfaces.
private const val STATIC_FLOATING_DARK_EDGE_SCALE = 0.275f
private const val STATIC_FLOATING_LIGHT_GLOW_SCALE = 1.8f

/**
 * Bakes the resting static inner glow and directional edge highlight of a single floating surface
 * into non-premultiplied ARGB pixels matching `couiFloatingStandaloneShader()`.
 */
internal fun bakeFloatingStaticHighlightPixels(
    widthPx: Float,
    heightPx: Float,
    cornerRadius: Float,
    cornerWeight: Float,
    density: Float,
    material: CouiFloatingMaterial,
    contourGlowEnabled: Boolean,
    isDarkGlass: Boolean,
): IntArray {
    val w = ceil(widthPx).toInt().coerceAtLeast(1)
    val h = ceil(heightPx).toInt().coerceAtLeast(1)
    val pixels = IntArray(w * h)
    if (!contourGlowEnabled || (material.edgeAlpha <= 1e-4f && material.innerGlowAlpha <= 1e-4f)) {
        return pixels
    }

    val halfW = widthPx * 0.5f
    val halfH = heightPx * 0.5f
    val clampedCorner = cornerRadius.coerceIn(0f, min(halfW, halfH))
    val ball = floatArrayOf(halfW, halfH, halfW, halfH, clampedCorner, cornerWeight, 1f, 1f)
    val baseCtx = floatingShapeContext(halfW, halfH, cornerWeight, clampedCorner)
    val edge = floatingEdge(ball, material.edgeWidthDp * density, material.edgeAlpha, material.strokeType)
    val glow = floatingInnerGlow(ball, material.innerGlowAlpha, material.strokeType, material.innerGlowScale)
    val shadowCtx = floatingShadowShapeContext(ball, glow)

    val fadeAlphaX = glow[3]
    val hasGlow = fadeAlphaX > 1e-6f
    val fadeLine = -glow[6]
    val fadeOffsetX = glow[7]
    val fadeOffsetY = glow[8]
    val fadePara1 = glow[11]
    val fadePara2 = glow[12]
    val fadeSkipX = glow[24]
    val fadeSkipY = glow[25]

    val hasEdge = edge[7] > 1e-6f || edge[8] > 1e-6f
    val edgeNearX = edge[3]
    val edgeNearY = edge[4]
    val edgeFarX = edge[5]
    val edgeFarY = edge[6]
    val edgeAlphaNear = edge[7]
    val edgeAlphaFar = edge[8]
    val edgePara1 = edge[14]
    val edgePara2 = edge[15]
    val distanceAll = edge[16]
    val disPoint = edge[18]
    val flagSign = edge[19]
    val fadeNear0 = edge[20]
    val fadeNear1 = edge[21]
    val fadeFar0 = edge[22]
    val fadeFar1 = edge[23]
    val symX = edge[24]
    val symY = edge[25]
    val twoDistAll = edge[26]
    val maxEdgeDepth = edge[27]

    val aa = 0.75f
    val isWeightRoundRect = cornerWeight >= 2f

    for (y in 0 until h) {
        val py = halfH - (y + 0.5f)
        val rowOff = y * w
        val posNewY = py - fadeOffsetY
        val absPosNewY = abs(posNewY)
        for (x in 0 until w) {
            val px = (x + 0.5f) - halfW
            val sdf = cpuSmoothSdfD(px, py, baseCtx, 0)
            if (sdf > aa) continue
            val cover = 1f - cpuSmoothstep(-aa, aa, sdf)
            if (cover <= 0.002f) continue

            var glowAlpha = 0f
            if (hasGlow) {
                val posNewX = px - fadeOffsetX
                if (!isWeightRoundRect || abs(posNewX) > fadeSkipX || absPosNewY > fadeSkipY) {
                    val fadeSdf = cpuSmoothSdfD(posNewX, posNewY, shadowCtx, 0)
                    glowAlpha = cpuGetShadowAlpha(fadeLine, fadeSdf, sdf, fadePara1, fadePara2) * fadeAlphaX
                }
            }

            var lineAlpha = 0f
            if (hasEdge && sdf >= -maxEdgeDepth) {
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
                    lineAlpha = (lineNearAlpha + lineFarAlpha).coerceIn(0f, 1f)
                }
            }

            var combined = if (isDarkGlass) {
                (glowAlpha * (1f - lineAlpha) + lineAlpha * STATIC_FLOATING_DARK_EDGE_SCALE).coerceIn(0f, 1f)
            } else {
                val aGlow = (glowAlpha * STATIC_FLOATING_LIGHT_GLOW_SCALE).coerceIn(0f, 1f)
                (aGlow + lineAlpha - aGlow * lineAlpha).coerceIn(0f, 1f)
            }

            if (combined > 0.001f) {
                // Sub-LSB interleaved gradient noise eliminates 8-bit banding across the wide inner glow.
                val ignRaw = 52.9829189f * cpuFract(x * 0.06711056f + y * 0.00583715f)
                val dither = (cpuFract(ignRaw) - 0.5f) * (1f / 255f)
                combined = (combined + dither).coerceIn(0f, 1f)
            }

            val outA = (combined * cover).coerceIn(0f, 1f)
            if (outA > 0.001f) {
                val aInt = (outA * 255f + 0.5f).toInt().coerceIn(0, 255)
                pixels[rowOff + x] = (aInt shl 24) or 0x00FFFFFF
            }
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
