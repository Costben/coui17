// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.blur.highlight

import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastCoerceAtMost
import io.github.suqi8.coui.kmp.blur.RuntimeShader
import io.github.suqi8.coui.kmp.blur.RuntimeShaderCache
import io.github.suqi8.coui.kmp.blur.asComposeShader
import io.github.suqi8.coui.kmp.blur.internal.BLOOM_STROKE_SHADER_DUAL
import io.github.suqi8.coui.kmp.blur.internal.BLOOM_STROKE_SHADER_SINGLE
import io.github.suqi8.coui.kmp.blur.isRuntimeShaderSupported

/** Per-node shader + uniform cache so sibling glass surfaces do not thrash a shared shader. */
internal class HighlightNodeCache {
    private var singleShader: RuntimeShader? = null
    private var dualShader: RuntimeShader? = null
    private var lastStyle: BloomStroke? = null
    private var lastShape: Shape? = null
    private var lastOutline: Outline? = null
    private var lastWidth: Float = Float.NaN
    private var lastHeight: Float = Float.NaN
    private var lastStrokeWidthPx: Float = Float.NaN
    private var lastAlpha: Float = Float.NaN
    private var lastLayoutDirection: LayoutDirection? = null
    private var lastDensity: Float = Float.NaN
    private var cachedShader: Shader? = null

    fun resolveBloomShader(
        drawScope: ContentDrawScope,
        style: BloomStroke,
        shape: Shape,
        cachedOutline: Outline?,
        strokeWidthPx: Float,
        highlightAlpha: Float,
    ): Shader? {
        if (!isRuntimeShaderSupported()) return null
        val w = drawScope.size.width
        val h = drawScope.size.height
        val dir = drawScope.layoutDirection
        val density = drawScope.density
        val existing = cachedShader
        if (existing != null &&
            lastStyle == style &&
            lastShape == shape &&
            lastOutline === cachedOutline &&
            lastWidth == w &&
            lastHeight == h &&
            lastStrokeWidthPx == strokeWidthPx &&
            lastAlpha == highlightAlpha &&
            lastLayoutDirection == dir &&
            lastDensity == density
        ) {
            return existing
        }
        val shader = if (style.dualPeak) {
            dualShader ?: RuntimeShader(BLOOM_STROKE_SHADER_DUAL).also { dualShader = it }
        } else {
            singleShader ?: RuntimeShader(BLOOM_STROKE_SHADER_SINGLE).also { singleShader = it }
        }
        with(drawScope) {
            populateBloomStrokeUniforms(
                style = style,
                shader = shader,
                shape = shape,
                cachedOutline = cachedOutline,
                strokeWidthPx = strokeWidthPx,
                highlightAlpha = highlightAlpha,
            )
        }
        return shader.asComposeShader().also {
            lastStyle = style
            lastShape = shape
            lastOutline = cachedOutline
            lastWidth = w
            lastHeight = h
            lastStrokeWidthPx = strokeWidthPx
            lastAlpha = highlightAlpha
            lastLayoutDirection = dir
            lastDensity = density
            cachedShader = it
        }
    }

    fun reset() {
        lastStyle = null
        lastShape = null
        lastOutline = null
        lastWidth = Float.NaN
        lastHeight = Float.NaN
        lastStrokeWidthPx = Float.NaN
        lastAlpha = Float.NaN
        lastLayoutDirection = null
        lastDensity = Float.NaN
        cachedShader = null
    }
}

/**
 * Paints [highlight] over the current draw region, shaped by [shape]. Skips when the highlight
 * would be invisible (zero width / alpha, empty bounds, or no shader on this platform).
 */
internal fun ContentDrawScope.drawHighlight(
    highlight: Highlight,
    shape: Shape,
    runtimeShaderCache: RuntimeShaderCache,
    paint: Paint,
    cachedOutline: Outline? = null,
    nodeCache: HighlightNodeCache? = null,
) {
    if (highlight.width.value <= 0f || highlight.alpha <= 0f) return

    val sizePx = size
    if (sizePx.width <= 0f || sizePx.height <= 0f) return

    val strokeWidthPx = highlight.width.toPx().fastCoerceAtMost(sizePx.minDimension / 2f)
    val style = highlight.style
    val shader = if (nodeCache != null && style is BloomStroke) {
        nodeCache.resolveBloomShader(
            drawScope = this,
            style = style,
            shape = shape,
            cachedOutline = cachedOutline,
            strokeWidthPx = strokeWidthPx,
            highlightAlpha = highlight.alpha,
        )
    } else {
        with(style) {
            createShader(
                shape = shape,
                strokeWidthPx = strokeWidthPx,
                highlightAlpha = highlight.alpha,
                runtimeShaderCache = runtimeShaderCache,
            )
        }
    } ?: return

    paint.shader = shader
    paint.blendMode = style.blendMode

    drawIntoCanvas { canvas ->
        canvas.drawRect(
            left = 0f,
            top = 0f,
            right = sizePx.width,
            bottom = sizePx.height,
            paint = paint,
        )
    }

    paint.shader = null
}
