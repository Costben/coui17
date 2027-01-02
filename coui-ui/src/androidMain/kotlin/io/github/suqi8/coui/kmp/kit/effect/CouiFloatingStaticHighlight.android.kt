// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
// SPDX-License-Identifier: MPL-2.0
package io.github.suqi8.coui.kmp.kit.effect

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.toArgb
import java.util.concurrent.Executors
import kotlin.math.roundToInt
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader as AndroidRuntimeShader

private val FloatingStaticBakeExecutor = Executors.newSingleThreadExecutor { r ->
    Thread(r, "CouiFloatingBake").apply { isDaemon = true }
}

private val FloatingStaticMainHandler = Handler(Looper.getMainLooper())

internal actual val supportsStaticFloatingFastPath: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

private data class FloatingStaticMaskKey(
    val width2: Int,
    val height2: Int,
    val corner2: Int,
    val weight100: Int,
    val density100: Int,
    val edgeWidth100: Int,
    val innerGlowScale1000: Int,
    val strokeType: Int,
    val bakeGlow: Boolean,
    val bakeEdge: Boolean,
)

private class CachedStaticMask(
    @Suppress("unused")
    val bitmap: Bitmap,
    val shader: BitmapShader,
)

internal actual class CouiFloatingStaticCache {
    private val maskLru = LinkedHashMap<FloatingStaticMaskKey, CachedStaticMask>(6, 0.75f, true)
    private var pendingKey: FloatingStaticMaskKey? = null
    private var released = false
    private var compositeShader: AndroidRuntimeShader? = null

    private var versionState by mutableIntStateOf(0)

    actual val version: Int
        get() = versionState

    actual fun obtainEffect(
        node: CouiFloatingSurface,
        patchBounds: Rect,
        material: CouiFloatingMaterial,
        density: Float,
        contourGlowEnabled: Boolean,
        useMenuLightEdge: Boolean,
    ): RenderEffect? {
        @Suppress("UNUSED_VARIABLE")
        val tick = version
        if (released || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (node.bounds.width <= 0f || node.bounds.height <= 0f) return null
        if (patchBounds.width <= 0f || patchBounds.height <= 0f) return null
        return obtainEffectApi33(
            node = node,
            patchBounds = patchBounds,
            material = material,
            density = density,
            contourGlowEnabled = contourGlowEnabled,
            useMenuLightEdge = useMenuLightEdge,
        )
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun obtainEffectApi33(
        node: CouiFloatingSurface,
        patchBounds: Rect,
        material: CouiFloatingMaterial,
        density: Float,
        contourGlowEnabled: Boolean,
        useMenuLightEdge: Boolean,
    ): RenderEffect? {
        val bakeGlow = contourGlowEnabled && material.innerGlowAlpha > 1e-4f
        val bakeEdge = contourGlowEnabled && material.edgeAlpha > 1e-4f
        val key = FloatingStaticMaskKey(
            width2 = (node.bounds.width * 2f).roundToInt(),
            height2 = (node.bounds.height * 2f).roundToInt(),
            corner2 = (node.resolvedCornerRadius * 2f).roundToInt(),
            weight100 = (node.cornerWeight * 100f).roundToInt(),
            density100 = (density * 100f).roundToInt(),
            edgeWidth100 = if (bakeEdge) (material.edgeWidthDp * 100f).roundToInt() else 0,
            innerGlowScale1000 = if (bakeGlow) (material.innerGlowScale * 1000f).roundToInt() else 0,
            strokeType = material.strokeType,
            bakeGlow = bakeGlow,
            bakeEdge = bakeEdge,
        )

        maskLru[key]?.let { cached ->
            val shader = compositeShader
                ?: AndroidRuntimeShader(CouiFloatingStaticCompositeShader).also { compositeShader = it }
            // setInputBuffer bypasses color-space conversion and premultiplication so AGSL reads
            // exact (R=rawGlow, G=0.5*rawLine, B=cover) values on sRGB and Display-P3 displays alike.
            shader.setInputBuffer("u_maskShader", cached.shader)
            shader.setFloatUniform("u_size", patchBounds.width, patchBounds.height)
            shader.setFloatUniform(
                "u_maskOrigin",
                node.bounds.left - patchBounds.left - STATIC_FLOATING_MASK_PAD_PX,
                node.bounds.top - patchBounds.top - STATIC_FLOATING_MASK_PAD_PX,
            )
            shader.setFloatUniform("u_alpha", node.alpha)
            shader.setFloatUniform("u_fadeAlphaX", floatingStaticFadeAlphaX(material, contourGlowEnabled))
            shader.setFloatUniform("u_edgeScale", floatingStaticEdgeScale(material, contourGlowEnabled))
            shader.setFloatUniform("uUseMenuLightEdge", if (useMenuLightEdge) 1f else 0f)
            shader.setFloatUniform(
                "u_lightColor",
                material.lightColor.red,
                material.lightColor.green,
                material.lightColor.blue,
            )
            shader.setColorUniform("u_themeTint", material.themeTint.toArgb())
            return AndroidRenderEffect.createRuntimeShaderEffect(shader, "u_originShader")
                .asComposeRenderEffect()
        }

        if (pendingKey != key) {
            pendingKey = key
            val widthPx = node.bounds.width
            val heightPx = node.bounds.height
            val cornerRadius = node.resolvedCornerRadius
            val cornerWeight = node.cornerWeight
            val (maskW, maskH) = floatingStaticMaskSize(widthPx, heightPx)
            FloatingStaticBakeExecutor.execute {
                val pixels = bakeFloatingStaticMaskPixels(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadius = cornerRadius,
                    cornerWeight = cornerWeight,
                    density = density,
                    material = material,
                    contourGlowEnabled = contourGlowEnabled,
                )
                val bmp = Bitmap.createBitmap(pixels, maskW, maskH, Bitmap.Config.ARGB_8888)
                val bitmapShader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                FloatingStaticMainHandler.post {
                    if (released || pendingKey !== key) {
                        bmp.recycle()
                        return@post
                    }
                    pendingKey = null
                    maskLru[key] = CachedStaticMask(bmp, bitmapShader)
                    if (maskLru.size > 4) {
                        val eldest = maskLru.keys.first()
                        // Recorded display lists may still reference evicted masks; let GC reclaim them.
                        maskLru.remove(eldest)
                    }
                    versionState++
                }
            }
        }
        return null
    }

    actual fun release() {
        released = true
        pendingKey = null
        compositeShader = null
        maskLru.clear()
    }
}
