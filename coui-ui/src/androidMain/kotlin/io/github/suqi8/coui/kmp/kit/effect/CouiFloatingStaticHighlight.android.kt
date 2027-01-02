// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
// SPDX-License-Identifier: MPL-2.0
package io.github.suqi8.coui.kmp.kit.effect

import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.Executors
import kotlin.math.ceil
import kotlin.math.roundToInt

private val FloatingStaticBakeExecutor = Executors.newSingleThreadExecutor { r ->
    Thread(r, "CouiFloatingBake").apply { isDaemon = true }
}

private val FloatingStaticMainHandler = Handler(Looper.getMainLooper())

internal actual val supportsStaticFloatingFastPath: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

private data class FloatingStaticCacheKey(
    val width2: Int,
    val height2: Int,
    val corner2: Int,
    val weight100: Int,
    val density100: Int,
    val edgeAlpha1000: Int,
    val edgeWidth100: Int,
    val innerGlowAlpha1000: Int,
    val innerGlowScale1000: Int,
    val strokeType: Int,
    val isDarkGlass: Boolean,
    val contourGlowEnabled: Boolean,
)

internal actual class CouiFloatingStaticCache {
    private val bitmapLru = LinkedHashMap<FloatingStaticCacheKey, ImageBitmap>(6, 0.75f, true)
    private var pendingKey: FloatingStaticCacheKey? = null
    private var released = false
    private var cachedClipKey: Long = Long.MIN_VALUE
    private var cachedClipBounds: androidx.compose.ui.geometry.Rect? = null
    private var cachedClipPaths: List<androidx.compose.ui.graphics.Path>? = null

    private var versionState by mutableIntStateOf(0)

    actual val version: Int
        get() = versionState

    actual fun obtain(
        node: CouiFloatingSurface,
        material: CouiFloatingMaterial,
        shape: Shape,
        density: Float,
        contourGlowEnabled: Boolean,
    ): StaticFloatingHighlight? {
        @Suppress("UNUSED_VARIABLE")
        val tick = version
        if (released || !supportsStaticFloatingFastPath) return null
        if (!isAnalyticFloatingStaticShapeSupported(node, shape)) return null

        val isDarkGlass = isDarkFloatingStaticMaterial(material)
        val blendMode = if (isDarkGlass) BlendMode.Plus else BlendMode.SrcOver
        val clipPaths = obtainClipPaths(node, shape)
        if (clipPaths.isEmpty()) return null

        val needsBitmap = contourGlowEnabled && (material.edgeAlpha > 1e-4f || material.innerGlowAlpha > 1e-4f)
        if (!needsBitmap) {
            return StaticFloatingHighlight(
                image = null,
                blendMode = blendMode,
                clipPaths = clipPaths,
                bounds = node.bounds,
            )
        }

        val key = FloatingStaticCacheKey(
            width2 = (node.bounds.width * 2f).roundToInt(),
            height2 = (node.bounds.height * 2f).roundToInt(),
            corner2 = (node.resolvedCornerRadius * 2f).roundToInt(),
            weight100 = (node.cornerWeight * 100f).roundToInt(),
            density100 = (density * 100f).roundToInt(),
            edgeAlpha1000 = (material.edgeAlpha * 1000f).roundToInt(),
            edgeWidth100 = (material.edgeWidthDp * 100f).roundToInt(),
            innerGlowAlpha1000 = (material.innerGlowAlpha * 1000f).roundToInt(),
            innerGlowScale1000 = (material.innerGlowScale * 1000f).roundToInt(),
            strokeType = material.strokeType,
            isDarkGlass = isDarkGlass,
            contourGlowEnabled = contourGlowEnabled,
        )

        bitmapLru[key]?.let { img ->
            return StaticFloatingHighlight(
                image = img,
                blendMode = blendMode,
                clipPaths = clipPaths,
                bounds = node.bounds,
            )
        }

        if (pendingKey != key) {
            pendingKey = key
            val widthPx = node.bounds.width
            val heightPx = node.bounds.height
            val cornerRadius = node.resolvedCornerRadius
            val cornerWeight = node.cornerWeight
            val wInt = ceil(widthPx).toInt().coerceAtLeast(1)
            val hInt = ceil(heightPx).toInt().coerceAtLeast(1)
            FloatingStaticBakeExecutor.execute {
                val pixels = bakeFloatingStaticHighlightPixels(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadius = cornerRadius,
                    cornerWeight = cornerWeight,
                    density = density,
                    material = material,
                    contourGlowEnabled = contourGlowEnabled,
                    isDarkGlass = isDarkGlass,
                )
                val bmp = Bitmap.createBitmap(pixels, wInt, hInt, Bitmap.Config.ARGB_8888)
                FloatingStaticMainHandler.post {
                    if (released || pendingKey !== key) {
                        bmp.recycle()
                        return@post
                    }
                    pendingKey = null
                    bitmapLru[key] = bmp.asImageBitmap()
                    if (bitmapLru.size > 4) {
                        val eldest = bitmapLru.keys.first()
                        bitmapLru.remove(eldest)
                    }
                    versionState++
                }
            }
        }
        return null
    }

    private fun obtainClipPaths(
        node: CouiFloatingSurface,
        shape: Shape,
    ): List<androidx.compose.ui.graphics.Path> {
        val clipKey = ((node.resolvedCornerRadius * 10f).roundToInt().toLong() shl 32) xor
            ((node.cornerWeight * 100f).roundToInt().toLong() and 0xFFFFFFFFL)
        if (cachedClipKey == clipKey && cachedClipBounds == node.bounds && cachedClipPaths != null) {
            return cachedClipPaths!!
        }
        return buildFloatingStaticClipPaths(node, shape).also {
            cachedClipKey = clipKey
            cachedClipBounds = node.bounds
            cachedClipPaths = it
        }
    }

    actual fun release() {
        released = true
        pendingKey = null
        cachedClipPaths = null
        cachedClipBounds = null
        bitmapLru.clear()
    }
}
