// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(InternalCouiBlurApi::class)

package io.github.suqi8.coui.kmp.basic

import android.graphics.Bitmap
import android.graphics.BlendModeColorFilter
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.BlendColorEntry
import io.github.suqi8.coui.kmp.blur.BlurBlendMode
import io.github.suqi8.coui.kmp.blur.InternalCouiBlurApi
import io.github.suqi8.coui.kmp.blur.acquireBackdropSampling
import io.github.suqi8.coui.kmp.blur.isPreDownscaledHalfResFor
import io.github.suqi8.coui.kmp.blur.releaseBackdropSampling
import io.github.suqi8.coui.kmp.theme.COUITheme
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt
import android.graphics.BlendMode as AndroidBlendMode
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader as AndroidRuntimeShader

private val FastRimBakeExecutor = Executors.newSingleThreadExecutor { r ->
    Thread(r, "CouiRimBake").apply { isDaemon = true }
}

private val FastRimMainHandler = Handler(Looper.getMainLooper())

private const val FAST_META_BALL_MAX_PARTICLES = 8
private const val FAST_META_BALL_IMPLIED_BOX_VAR_EXP2 = 7.5625f
private const val FAST_META_BALL_HWUI_RADIUS_SLOPE = 0.57735f

internal actual fun supportsFastMetaBallGlass(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

@Composable
internal actual fun FastMetaBallGlass(
    particles: List<MetaBallParticle>,
    isAnimating: Boolean,
    backdrop: Backdrop,
    blurRadius: Float,
    blurColors: List<BlendColorEntry>,
    rimColor: Color,
    rimLineWidth: Dp,
    rimBottomScale: Float,
    extension: Dp,
    factorX: Float,
    factorY: Float,
    modifier: Modifier,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    FastMetaBallGlassApi33(
        particles = particles,
        isAnimating = isAnimating,
        backdrop = backdrop,
        blurRadius = blurRadius,
        blurColors = blurColors,
        rimColor = rimColor,
        rimLineWidth = rimLineWidth,
        rimBottomScale = rimBottomScale,
        extension = extension,
        factorX = factorX,
        factorY = factorY,
        modifier = modifier,
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun FastMetaBallGlassApi33(
    particles: List<MetaBallParticle>,
    isAnimating: Boolean,
    backdrop: Backdrop,
    blurRadius: Float,
    blurColors: List<BlendColorEntry>,
    rimColor: Color,
    rimLineWidth: Dp,
    rimBottomScale: Float,
    extension: Dp,
    factorX: Float,
    factorY: Float,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(backdrop) {
        backdrop.acquireBackdropSampling()
        onDispose { backdrop.releaseBackdropSampling() }
    }

    val density = LocalDensity.current
    val isDark = COUITheme.colorScheme.background.luminance() < 0.5f
    val halfBlurLayer = rememberGraphicsLayer()
    val quarterBlurLayer = rememberGraphicsLayer()
    val quarterBlurredLayer = rememberGraphicsLayer()
    val animEdgeLayer = rememberGraphicsLayer()
    val liveState = remember { FastLiveMetaBallState() }
    val rimCache = remember { StaticRimBitmapCache() }
    val singleClipScratch = remember { AnalyticRRectClipScratch() }
    DisposableEffect(rimCache) {
        onDispose { rimCache.release() }
    }

    val quarterBlurEffect = remember(blurColors, blurRadius, density.density) {
        val sigmaPx = with(density) { (blurRadius.dp.toPx() * TEXTURE_BLUR_SIGMA_SCALE).coerceAtLeast(1f) }
        val adjVar = (sigmaPx * sigmaPx - FAST_META_BALL_IMPLIED_BOX_VAR_EXP2) / 16f
        val adjSigma = sqrt(adjVar.coerceAtLeast(0.1f))
        val hwuiR = ((adjSigma - 0.5f) / FAST_META_BALL_HWUI_RADIUS_SLOPE).coerceAtLeast(0.5f)
        var eff = AndroidRenderEffect.createBlurEffect(hwuiR, hwuiR, Shader.TileMode.CLAMP)
        for (entry in blurColors) {
            val mode = entry.mode.toAndroidBlendModeOrNull() ?: continue
            eff = AndroidRenderEffect.createColorFilterEffect(
                BlendModeColorFilter(entry.color.toArgb(), mode),
                eff,
            )
        }
        eff.asComposeRenderEffect()
    }

    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier = modifier
            .onGloballyPositioned { if (it.isAttached) coords = it }
            .drawWithCache {
                val w = size.width.toInt()
                val h = size.height.toInt()
                onDrawWithContent {
                    if (w <= 0 || h <= 0) return@onDrawWithContent
                    val target = coords?.takeIf { it.isAttached } ?: return@onDrawWithContent

                    val rawPad = 64f
                    val posInRoot = target.positionInRoot()
                    val rootSize = target.findRootCoordinates().size
                    val pL = (floor(min(rawPad, floor(posInRoot.x).coerceAtLeast(0f)) / 4f).toInt() * 4).toFloat()
                    val pT = (floor(min(rawPad, floor(posInRoot.y).coerceAtLeast(0f)) / 4f).toInt() * 4).toFloat()
                    val pR = (floor(min(rawPad, floor(rootSize.width - (posInRoot.x + size.width)).coerceAtLeast(0f)) / 4f).toInt() * 4).toFloat()
                    val pB = (floor(min(rawPad, floor(rootSize.height - (posInRoot.y + size.height)).coerceAtLeast(0f)) / 4f).toInt() * 4).toFloat()

                    val hW = ceil((size.width + pL + pR) * 0.5f).toInt().coerceAtLeast(1)
                    val hH = ceil((size.height + pT + pB) * 0.5f).toInt().coerceAtLeast(1)
                    val qW = ceil(hW * 0.5f).toInt().coerceAtLeast(1)
                    val qH = ceil(hH * 0.5f).toInt().coerceAtLeast(1)

                    val useDirectQuarterFromHalf = backdrop.isPreDownscaledHalfResFor(
                        coordinates = target,
                        consumerHeightPx = size.height + pB,
                    )
                    val resX: Float
                    val resY: Float
                    if (useDirectQuarterFromHalf) {
                        quarterBlurLayer.record(this, layoutDirection, IntSize(qW, qH)) {
                            translate(pL * 0.25f, pT * 0.25f) {
                                with(backdrop) {
                                    drawBackdrop(
                                        density = this@onDrawWithContent,
                                        coordinates = target,
                                        layerBlock = null,
                                        downscaleFactor = 4,
                                    )
                                }
                            }
                        }
                        resX = backdrop.offsetResidualX
                        resY = backdrop.offsetResidualY
                    } else {
                        halfBlurLayer.record(this, layoutDirection, IntSize(hW, hH)) {
                            translate(pL * 0.5f, pT * 0.5f) {
                                with(backdrop) {
                                    drawBackdrop(
                                        density = this@onDrawWithContent,
                                        coordinates = target,
                                        layerBlock = null,
                                        downscaleFactor = 2,
                                    )
                                }
                            }
                        }
                        resX = backdrop.offsetResidualX
                        resY = backdrop.offsetResidualY
                        quarterBlurLayer.record(this, layoutDirection, IntSize(qW, qH)) {
                            scale(0.5f, 0.5f, Offset.Zero) {
                                drawLayer(halfBlurLayer)
                            }
                        }
                    }
                    quarterBlurLayer.renderEffect = quarterBlurEffect

                    val singleParticle = particles.singleOrNull()
                    val restingSingle = if (isAnimating && singleParticle != null) {
                        rimCache.obtainRestingSingleRim(
                            width = w,
                            height = h,
                            density = this,
                            isDark = isDark,
                            rimAlpha = rimColor.alpha,
                            rimLineWidth = rimLineWidth,
                            rimBottomScale = rimBottomScale,
                        )
                    } else {
                        null
                    }
                    val needsLiveBridge = restingSingle == null && (
                        isAnimating || hasCloseParticlePair(particles, this, extension, factorX, factorY)
                        )

                    // Equal bounds can hold a capsule alone or a capsule with two buttons.
                    // Keep drawing the live contour until the exact resting shape is ready.
                    val key = if (restingSingle == null && !needsLiveBridge) {
                        rimCache.buildKey(
                            width = w,
                            height = h,
                            density = this,
                            isDark = isDark,
                            particles = particles,
                            rimAlpha = rimColor.alpha,
                            rimLineWidth = rimLineWidth,
                            rimBottomScale = rimBottomScale,
                        )
                    } else {
                        null
                    }
                    val rimImage = key?.let { rimCache.obtainRimImage(it, this, rimColor.alpha, rimLineWidth, rimBottomScale) }

                    if (restingSingle != null && singleParticle != null) {
                        if (singleParticle.alpha > 0.001f && singleParticle.width > 0.dp && singleParticle.height > 0.dp) {
                            val cx = with(this) { singleParticle.centerX.toPx() }
                            val cy = with(this) { singleParticle.centerY.toPx() }
                            val wPx = with(this) { singleParticle.width.toPx() } * singleParticle.scaleX
                            val hPx = with(this) { singleParticle.height.toPx() } * singleParticle.scaleY
                            val hw = wPx * 0.5f
                            val hh = hPx * 0.5f
                            val cr = min(with(this) { singleParticle.cornerRadius.toPx() }, min(hw, hh))
                            val sx = (wPx / restingSingle.w).coerceAtLeast(0.001f)
                            val sy = (hPx / restingSingle.h).coerceAtLeast(0.001f)
                            val tx = -pL - resX
                            val ty = -pT - resY
                            val rect = Rect(cx - hw, cy - hh, cx + hw, cy + hh)
                            singleClipScratch.clipAnalyticSegmentCapsule(this, rect, cr) {
                                translate(tx, ty) {
                                    scale(4f, 4f, Offset.Zero) {
                                        drawLayer(quarterBlurLayer)
                                    }
                                }
                            }
                            withTransform({
                                translate(cx - restingSingle.cx, cy - restingSingle.cy)
                                scale(sx, sy, pivot = Offset(restingSingle.cx, restingSingle.cy))
                            }) {
                                drawImage(
                                    image = restingSingle.image,
                                    blendMode = if (isDark) BlendMode.Plus else BlendMode.SrcOver,
                                )
                            }
                        }
                    } else if (key != null && rimImage != null) {
                        val clipGroups = rimCache.obtainAnalyticClipGroups(key)
                        val tx = -pL - resX
                        val ty = -pT - resY
                        // For multi-particle resting bars (e.g. left button + main capsule + right
                        // button), bake the 0.25x RenderEffect output once into a cached offscreen
                        // RenderLayer so the 3 disjoint analytic RRect clips sample a plain GPU
                        // texture instead of re-evaluating the blur ImageFilter per clip bounds.
                        val sourceLayer = if (clipGroups.size > 1) {
                            quarterBlurredLayer.compositingStrategy = CompositingStrategy.Offscreen
                            quarterBlurredLayer.record(this, layoutDirection, IntSize(qW, qH)) {
                                drawLayer(quarterBlurLayer)
                            }
                            quarterBlurredLayer
                        } else {
                            quarterBlurLayer
                        }
                        for (group in clipGroups) {
                            clipAnalyticRRectGroup(group) {
                                translate(tx, ty) {
                                    scale(4f, 4f, Offset.Zero) {
                                        drawLayer(sourceLayer)
                                    }
                                }
                            }
                        }
                        drawImage(
                            image = rimImage,
                            blendMode = if (isDark) BlendMode.Plus else BlendMode.SrcOver,
                        )
                    } else {
                        val liveShader = liveState.obtainShader()
                        applyFastLiveMetaBallUniforms(
                            shader = liveShader,
                            scratch = liveState,
                            isDark = isDark,
                            density = this,
                            particles = particles,
                            rimColor = rimColor,
                            rimLineWidth = rimLineWidth,
                            rimBottomScale = rimBottomScale,
                            extension = extension,
                            factorX = factorX,
                            factorY = factorY,
                        )
                        animEdgeLayer.renderEffect = AndroidRenderEffect.createRuntimeShaderEffect(liveShader, "child")
                            .asComposeRenderEffect()
                        animEdgeLayer.record(this, layoutDirection, IntSize(w, h)) {
                            translate(-pL - resX, -pT - resY) {
                                scale(4f, 4f, Offset.Zero) {
                                    drawLayer(quarterBlurLayer)
                                }
                            }
                        }
                        drawLayer(animEdgeLayer)
                    }
                }
            },
    )
}

private fun hasCloseParticlePair(
    particles: List<MetaBallParticle>,
    density: Density,
    extension: Dp,
    factorX: Float,
    factorY: Float,
): Boolean {
    if (particles.size < 2) return false
    val extXPx = with(density) { extension.toPx() } * factorX
    val extYPx = with(density) { extension.toPx() } * factorY
    val thresholdX = extXPx * 0.75f + 2f
    val thresholdY = extYPx * 0.75f + 2f
    for (i in particles.indices) {
        val a = particles[i]
        if (a.alpha <= 0.001f || a.width <= 0.dp || a.height <= 0.dp) continue
        val acx = with(density) { a.centerX.toPx() }
        val acy = with(density) { a.centerY.toPx() }
        val ahw = with(density) { a.width.toPx() } * a.scaleX * 0.5f
        val ahh = with(density) { a.height.toPx() } * a.scaleY * 0.5f
        for (j in i + 1 until particles.size) {
            val b = particles[j]
            if (b.alpha <= 0.001f || b.width <= 0.dp || b.height <= 0.dp) continue
            val bcx = with(density) { b.centerX.toPx() }
            val bcy = with(density) { b.centerY.toPx() }
            val bhw = with(density) { b.width.toPx() } * b.scaleX * 0.5f
            val bhh = with(density) { b.height.toPx() } * b.scaleY * 0.5f
            val gapX = abs(acx - bcx) - (ahw + bhw)
            val gapY = abs(acy - bcy) - (ahh + bhh)
            if (gapX < thresholdX && gapY < thresholdY) return true
        }
    }
    return false
}

private data class QuantizedRimParticle(
    val cx2: Int,
    val cy2: Int,
    val w2: Int,
    val h2: Int,
    val cr2: Int,
)

private data class RimBitmapCacheKey(
    val width: Int,
    val height: Int,
    val densityBits: Int,
    val isDark: Boolean,
    val particles: List<QuantizedRimParticle>,
    val rimAlphaBits: Int,
    val rimLineWidthBits: Int,
    val rimBottomScaleBits: Int,
)

private class RestingSingleRim(
    val image: ImageBitmap,
    val cx: Float,
    val cy: Float,
    val w: Float,
    val h: Float,
)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class FastLiveMetaBallState {
    private var shader: AndroidRuntimeShader? = null
    val centers = FloatArray(FAST_META_BALL_MAX_PARTICLES * 2)
    val halves = FloatArray(FAST_META_BALL_MAX_PARTICLES * 2)
    val corners = FloatArray(FAST_META_BALL_MAX_PARTICLES)
    val scales = FloatArray(FAST_META_BALL_MAX_PARTICLES * 2) { 1f }
    val alphas = FloatArray(FAST_META_BALL_MAX_PARTICLES) { 1f }
    val edges = FloatArray(FAST_META_BALL_MAX_PARTICLES * 16)
    val edgeScratch16 = FloatArray(16)

    fun obtainShader(): AndroidRuntimeShader = shader ?: AndroidRuntimeShader(FAST_META_BALL_LIVE_EDGE_SHADER).also { shader = it }
}

private class StaticRimBitmapCache {
    private val bitmapLru = LinkedHashMap<RimBitmapCacheKey, ImageBitmap>(6, 0.75f, true)
    private var cachedClipKey: RimBitmapCacheKey? = null
    private var cachedClipGroups: List<List<Path>>? = null
    private var lastRawWidth = -1
    private var lastRawHeight = -1
    private var lastRawDensityBits = 0
    private var lastRawIsDark = false
    private var lastRawParticles: List<MetaBallParticle>? = null
    private var lastRawRimAlphaBits = 0
    private var lastRawRimLineWidthBits = 0
    private var lastRawRimBottomScaleBits = 0
    private var lastBuiltKey: RimBitmapCacheKey? = null
    private var restingSingleKey: RimBitmapCacheKey? = null
    private var restingSingleCx = 0f
    private var restingSingleCy = 0f
    private var restingSingleW = 0f
    private var restingSingleH = 0f
    var version by mutableIntStateOf(0)
        private set

    private var pendingKey: RimBitmapCacheKey? = null

    fun buildKey(
        width: Int,
        height: Int,
        density: Density,
        isDark: Boolean,
        particles: List<MetaBallParticle>,
        rimAlpha: Float,
        rimLineWidth: Dp,
        rimBottomScale: Float,
    ): RimBitmapCacheKey {
        val densityBits = (density.density * 100f).roundToInt()
        val rimAlphaBits = (rimAlpha * 1000f).roundToInt()
        val rimLineWidthBits = (rimLineWidth.value * 100f).roundToInt()
        val rimBottomScaleBits = (rimBottomScale * 1000f).roundToInt()
        val cachedKey = lastBuiltKey
        if (cachedKey != null &&
            lastRawWidth == width &&
            lastRawHeight == height &&
            lastRawDensityBits == densityBits &&
            lastRawIsDark == isDark &&
            lastRawRimAlphaBits == rimAlphaBits &&
            lastRawRimLineWidthBits == rimLineWidthBits &&
            lastRawRimBottomScaleBits == rimBottomScaleBits &&
            lastRawParticles == particles
        ) {
            return cachedKey
        }
        val qp = ArrayList<QuantizedRimParticle>(particles.size)
        for (p in particles) {
            if (p.alpha <= 0.001f || p.width <= 0.dp || p.height <= 0.dp) continue
            val cx = with(density) { p.centerX.toPx() }
            val cy = with(density) { p.centerY.toPx() }
            val w = with(density) { p.width.toPx() } * p.scaleX
            val h = with(density) { p.height.toPx() } * p.scaleY
            val cr = min(with(density) { p.cornerRadius.toPx() }, min(w, h) * 0.5f)
            qp.add(
                QuantizedRimParticle(
                    cx2 = (cx * 2f).roundToInt(),
                    cy2 = (cy * 2f).roundToInt(),
                    w2 = (w * 2f).roundToInt(),
                    h2 = (h * 2f).roundToInt(),
                    cr2 = (cr * 2f).roundToInt(),
                ),
            )
        }
        return RimBitmapCacheKey(
            width = width,
            height = height,
            densityBits = densityBits,
            isDark = isDark,
            particles = qp,
            rimAlphaBits = rimAlphaBits,
            rimLineWidthBits = rimLineWidthBits,
            rimBottomScaleBits = rimBottomScaleBits,
        ).also {
            lastRawWidth = width
            lastRawHeight = height
            lastRawDensityBits = densityBits
            lastRawIsDark = isDark
            lastRawParticles = particles.toList()
            lastRawRimAlphaBits = rimAlphaBits
            lastRawRimLineWidthBits = rimLineWidthBits
            lastRawRimBottomScaleBits = rimBottomScaleBits
            lastBuiltKey = it
        }
    }

    fun obtainRestingSingleRim(
        width: Int,
        height: Int,
        density: Density,
        isDark: Boolean,
        rimAlpha: Float,
        rimLineWidth: Dp,
        rimBottomScale: Float,
    ): RestingSingleRim? {
        val key = restingSingleKey ?: return null
        if (key.width != width ||
            key.height != height ||
            key.densityBits != (density.density * 100f).roundToInt() ||
            key.isDark != isDark ||
            key.rimAlphaBits != (rimAlpha * 1000f).roundToInt() ||
            key.rimLineWidthBits != (rimLineWidth.value * 100f).roundToInt() ||
            key.rimBottomScaleBits != (rimBottomScale * 1000f).roundToInt() ||
            restingSingleW <= 0f ||
            restingSingleH <= 0f
        ) {
            return null
        }
        val entry = bitmapLru[key] ?: return null
        return RestingSingleRim(
            image = entry,
            cx = restingSingleCx,
            cy = restingSingleCy,
            w = restingSingleW,
            h = restingSingleH,
        )
    }

    fun obtainAnalyticClipGroups(key: RimBitmapCacheKey): List<List<Path>> {
        if (cachedClipKey == key && cachedClipGroups != null) return cachedClipGroups!!
        val groups = ArrayList<List<Path>>(key.particles.size)
        for (p in key.particles) {
            val cx = p.cx2 * 0.5f
            val cy = p.cy2 * 0.5f
            val hw = p.w2 * 0.25f
            val hh = p.h2 * 0.25f
            val cr = min(p.cr2 * 0.5f, min(hw, hh))
            val rect = Rect(cx - hw, cy - hh, cx + hw, cy + hh)
            groups.add(buildAnalyticSegmentCapsuleRoundRects(rect, cr).toSingleRRectPaths())
        }
        cachedClipKey = key
        cachedClipGroups = groups
        return groups
    }

    fun obtainRimImage(
        key: RimBitmapCacheKey,
        density: Density,
        rimAlpha: Float,
        rimLineWidth: Dp,
        rimBottomScale: Float,
    ): ImageBitmap? {
        @Suppress("UNUSED_VARIABLE")
        val tick = version
        bitmapLru[key]?.let {
            if (key.particles.size == 1) {
                val p = key.particles[0]
                restingSingleKey = key
                restingSingleCx = p.cx2 * 0.5f
                restingSingleCy = p.cy2 * 0.5f
                restingSingleW = p.w2 * 0.5f
                restingSingleH = p.h2 * 0.5f
            }
            return it
        }
        if (pendingKey != key && key.width > 0 && key.height > 0 && key.particles.isNotEmpty()) {
            pendingKey = key
            val densityVal = density.density
            val lineWidthPx = with(density) { rimLineWidth.toPx() }
            val snapshot = key.particles.map { p ->
                val wPx = p.w2 * 0.5f
                val hPx = p.h2 * 0.5f
                val edge = GradientStrokeStyleMapper.toEdgeArray16(
                    style = GradientStrokeStyle.EDGE_STYLE_0,
                    width = wPx,
                    height = hPx,
                    lineWidth = lineWidthPx,
                    lineAlpha = rimAlpha,
                    lineAngle = 0f,
                    density = densityVal,
                )
                BakedRimParticleGeom(
                    cx = p.cx2 * 0.5f,
                    cy = p.cy2 * 0.5f,
                    hw = wPx * 0.5f,
                    hh = hPx * 0.5f,
                    cr = min(p.cr2 * 0.5f, min(wPx, hPx) * 0.5f),
                    edge = edge,
                )
            }
            FastRimBakeExecutor.execute {
                val bmp = bakeStaticRimBitmap(key.width, key.height, key.isDark, rimBottomScale, snapshot)
                // Publish the key and its image together on the drawing thread. A replaced
                // request or a disposed surface must never install its result.
                FastRimMainHandler.post {
                    if (pendingKey !== key) {
                        bmp.recycle()
                        return@post
                    }
                    pendingKey = null
                    bitmapLru[key] = bmp.asImageBitmap()
                    if (bitmapLru.size > 4) {
                        val eldest = bitmapLru.keys.first()
                        if (eldest == restingSingleKey) restingSingleKey = null
                        bitmapLru.remove(eldest)
                    }
                    version++
                }
            }
        }
        return null
    }

    fun release() {
        lastRawParticles = null
        lastBuiltKey = null
        restingSingleKey = null
        cachedClipGroups = null
        cachedClipKey = null
        pendingKey = null
        // Recorded display lists can still reference images removed from the cache.
        bitmapLru.clear()
    }
}

private class BakedRimParticleGeom(
    val cx: Float,
    val cy: Float,
    val hw: Float,
    val hh: Float,
    val cr: Float,
    val edge: FloatArray,
)

private fun fastSmoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun fastSegmentCapsuleDelta(absX: Float, hw: Float, hh: Float, cr: Float): Float {
    if (hw <= hh || cr < hh - 0.001f) return 0f
    val s = hw - absX
    val tail = min(1.5f, hw / hh)
    val s0 = 0.2250555f * hh
    val s1 = tail * hh
    if (s <= s0 || s >= s1) return 0f
    val u = (s - s0) / (s1 - s0)
    val u21u2 = u * u * (1f - u) * (1f - u)
    return u21u2 * (0.003318f + u * (1.529298f - 1.888829f * u)) * hh
}

private fun bakeStaticRimBitmap(
    width: Int,
    height: Int,
    isDark: Boolean,
    rimBottomScale: Float,
    particles: List<BakedRimParticleGeom>,
): Bitmap {
    val pixels = IntArray(width * height)
    val aa = 0.6f
    val intensityScale = if (isDark) 0.26f else 1.0f
    for (p in particles) {
        val nearX = p.edge[3]
        val nearY = p.edge[4]
        val farX = p.edge[5]
        val farY = p.edge[6]
        val alphaNear = p.edge[7]
        val alphaFar = p.edge[8]
        val fade0 = p.edge[9]
        val fade1 = p.edge[10]
        val fade2 = p.edge[11]
        val fade3 = p.edge[12]
        val para1 = p.edge[14]
        val para2 = p.edge[15]
        val maxBand = max(nearY, farY) + 1.5f
        val distAll = (p.hw + p.hh) * 2f
        val ratio = ((p.hw / distAll) * 0.5f + 0.5f) % 1f
        val disPoint = distAll * min(ratio, 1f - ratio) * 2f
        val flagSign = if (ratio <= 0.5f) 1f else -1f

        val x0 = floor(p.cx - p.hw - 2f).toInt().coerceIn(0, width - 1)
        val x1 = floor(p.cx + p.hw + 2f).toInt().coerceIn(0, width - 1)
        val y0 = floor(p.cy - p.hh - 2f).toInt().coerceIn(0, height - 1)
        val y1 = floor(p.cy + p.hh + 2f).toInt().coerceIn(0, height - 1)
        val innerBand = p.hh - maxBand - 2f
        val flatSkipHalfX = p.hw - p.cr - maxBand - 2f

        for (y in y0..y1) {
            val ly = (y + 0.5f) - p.cy
            val absLy = abs(ly)
            val skipMiddle = absLy < innerBand && flatSkipHalfX > 0f
            val rowOff = y * width
            val bottomWeight = if (ly > 0f) rimBottomScale else 1f
            var x = x0
            while (x <= x1) {
                val lx = (x + 0.5f) - p.cx
                val absLx = abs(lx)
                if (skipMiddle && absLx < flatSkipHalfX) {
                    x = floor(p.cx + flatSkipHalfX).toInt().coerceAtLeast(x + 1)
                    continue
                }
                val qx = absLx - p.hw + p.cr
                val qy = absLy - p.hh + p.cr
                val d = min(max(qx, qy), 0f) + hypot(max(qx, 0f), max(qy, 0f)) - p.cr +
                    fastSegmentCapsuleDelta(absLx, p.hw, p.hh, p.cr)
                if (d <= aa && d >= -maxBand) {
                    val cover = 1f - fastSmoothstep(-aa, aa, d)
                    if (cover > 0.003f) {
                        val posY = -ly
                        val len = hypot(lx, posY)
                        val dirX = if (len > 1e-6f) lx / len else 1f
                        val dirY = if (len > 1e-6f) posY / len else 0f
                        val adx = abs(dirX)
                        val ady = abs(dirY)
                        val pnx = min(adx * p.hh / max(0.001f, ady), p.hw) * sign(dirX)
                        val pny = min(ady * p.hw / max(0.001f, adx), p.hh) * sign(dirY)
                        val flag = flagSign * (-p.hh * pnx + p.hw * pny)
                        val disPos = abs(pnx - p.hw) + abs(pny - p.hh)
                        var distNear = if (flag >= 0f) abs(disPoint - disPos) else disPoint + disPos
                        distNear = min(2f * distAll - distNear, distNear)

                        var lineNearAlpha = alphaNear * fastSmoothstep(fade1 * distAll, fade0 * distAll, distNear)
                        var lineFarAlpha = alphaFar * fastSmoothstep(fade3 * distAll, fade2 * distAll, distAll - distNear)
                        var lineNearSdf = fastSmoothstep(-nearY, -nearX, d)
                        var lineFarSdf = fastSmoothstep(-farY, -farX, d)
                        if (para2 > 0.001f) {
                            val np = if (lineNearSdf > 0f) lineNearSdf.pow(para1) else 0f
                            val fp = if (lineFarSdf > 0f) lineFarSdf.pow(para1) else 0f
                            lineNearSdf = np * para2 + (1f - para2) * lineNearSdf
                            lineFarSdf = fp * para2 + (1f - para2) * lineFarSdf
                        }
                        lineNearAlpha *= lineNearSdf
                        lineFarAlpha *= lineFarSdf
                        val lineAlpha = ((lineNearAlpha + lineFarAlpha).coerceIn(0f, 1f) * bottomWeight).coerceIn(0f, 1f)
                        val outA = (lineAlpha * intensityScale * cover).coerceIn(0f, 1f)
                        if (outA > 0.002f) {
                            val aInt = (outA * 255f + 0.5f).toInt().coerceIn(0, 255)
                            val idx = rowOff + x
                            val prevA = (pixels[idx] ushr 24) and 0xFF
                            val mergedA = max(prevA, aInt)
                            pixels[idx] = (mergedA shl 24) or 0x00FFFFFF
                        }
                    }
                }
                x++
            }
        }
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun applyFastLiveMetaBallUniforms(
    shader: AndroidRuntimeShader,
    scratch: FastLiveMetaBallState,
    isDark: Boolean,
    density: Density,
    particles: List<MetaBallParticle>,
    rimColor: Color,
    rimLineWidth: Dp,
    rimBottomScale: Float,
    extension: Dp,
    factorX: Float,
    factorY: Float,
) {
    val count = minOf(particles.size, FAST_META_BALL_MAX_PARTICLES)
    val centers = scratch.centers
    val halves = scratch.halves
    val corners = scratch.corners
    val scales = scratch.scales
    val alphas = scratch.alphas
    val edges = scratch.edges
    val edgeScratch = scratch.edgeScratch16
    val lineWidthPx = with(density) { rimLineWidth.toPx() }
    for (i in 0 until count) {
        val p = particles[i]
        val wPx = with(density) { p.width.toPx() }
        val hPx = with(density) { p.height.toPx() }
        centers[i * 2] = with(density) { p.centerX.toPx() }
        centers[i * 2 + 1] = with(density) { p.centerY.toPx() }
        halves[i * 2] = wPx * 0.5f
        halves[i * 2 + 1] = hPx * 0.5f
        corners[i] = with(density) { p.cornerRadius.toPx() }
        scales[i * 2] = p.scaleX.coerceAtLeast(0.001f)
        scales[i * 2 + 1] = p.scaleY.coerceAtLeast(0.001f)
        alphas[i] = p.alpha.coerceIn(0f, 1f)
        GradientStrokeStyleMapper.toEdgeArray16(
            style = GradientStrokeStyle.EDGE_STYLE_0,
            width = wPx,
            height = hPx,
            lineWidth = lineWidthPx,
            lineAlpha = rimColor.alpha,
            lineAngle = 0f,
            density = density.density,
            outArray = edgeScratch,
        ).copyInto(edges, i * 16)
    }
    for (i in count until FAST_META_BALL_MAX_PARTICLES) {
        centers[i * 2] = 0f
        centers[i * 2 + 1] = 0f
        halves[i * 2] = 0f
        halves[i * 2 + 1] = 0f
        corners[i] = 0f
        scales[i * 2] = 1f
        scales[i * 2 + 1] = 1f
        alphas[i] = 0f
    }
    shader.setFloatUniform("in_center", centers)
    shader.setFloatUniform("in_half", halves)
    shader.setFloatUniform("in_corner", corners)
    shader.setFloatUniform("in_scale", scales)
    shader.setFloatUniform("in_alpha", alphas)
    shader.setFloatUniform("in_edge", edges)
    shader.setFloatUniform("in_count", count.toFloat())
    shader.setFloatUniform("in_extension", with(density) { extension.toPx() })
    shader.setFloatUniform("in_factor", factorX, factorY)
    shader.setFloatUniform("in_rim", rimColor.red, rimColor.green, rimColor.blue, if (isDark) 1f else 0f)
    shader.setFloatUniform("in_rimBottom", rimBottomScale)
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun BlurBlendMode.toAndroidBlendModeOrNull(): AndroidBlendMode? = when (this) {
    BlurBlendMode.SrcOver -> AndroidBlendMode.SRC_OVER
    BlurBlendMode.ColorDodge -> AndroidBlendMode.COLOR_DODGE
    BlurBlendMode.Overlay -> AndroidBlendMode.OVERLAY
    BlurBlendMode.Luminosity -> AndroidBlendMode.LUMINOSITY
    BlurBlendMode.Screen -> AndroidBlendMode.SCREEN
    BlurBlendMode.Multiply -> AndroidBlendMode.MULTIPLY
    BlurBlendMode.SoftLight -> AndroidBlendMode.SOFT_LIGHT
    BlurBlendMode.HardLight -> AndroidBlendMode.HARD_LIGHT
    BlurBlendMode.Plus -> AndroidBlendMode.PLUS
    else -> null
}

private val FAST_EDGE_OWNER_DISPATCH = buildString {
    append("float couiOwnerEdgeAlpha(float2 pos, float2 halfSize, float d, int owner) {\n")
    repeat(FAST_META_BALL_MAX_PARTICLES) { owner ->
        val offset = owner * 16
        fun s(idx: Int): String = "in_edge[${offset + idx}]"
        append("if (owner == $owner) return couiEdgeAlpha(pos, halfSize, d, ")
        append("float2(${s(3)}, ${s(4)}), float2(${s(5)}, ${s(6)}), ")
        append("float2(${s(7)}, ${s(8)}), float4(${s(9)}, ${s(10)}, ${s(11)}, ${s(12)}), ")
        append("${s(13)}, ${s(14)}, ${s(15)});\n")
    }
    append("return 0.0;\n}\n")
}

private val FAST_META_BALL_LIVE_EDGE_SHADER = """
uniform shader child;
uniform float2 in_center[8];
uniform float2 in_half[8];
uniform float in_corner[8];
uniform float2 in_scale[8];
uniform float in_alpha[8];
uniform float in_edge[128];
uniform float in_count;
uniform float in_extension;
uniform float2 in_factor;
uniform float4 in_rim;
uniform float in_rimBottom;

float couiSdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0, 0.0))) - r;
}

float couiSegmentCapsuleDelta(float2 p, float2 b, float r) {
    if (b.x <= b.y || r < b.y - 0.001) return 0.0;
    float R = b.y;
    float s = b.x - abs(p.x);
    float tail = min(1.5, b.x / R);
    float s0 = 0.2250555 * R;
    float s1 = tail * R;
    if (s <= s0 || s >= s1) return 0.0;
    float u = (s - s0) / (s1 - s0);
    float u2_1u2 = u * u * (1.0 - u) * (1.0 - u);
    return u2_1u2 * (0.003318 + u * (1.529298 - 1.888829 * u)) * R;
}

float couiSmin(float a, float b, float k) {
    float kk = max(k, 0.0001);
    float h = clamp(0.5 + 0.5 * (b - a) / kk, 0.0, 1.0);
    return mix(b, a, h) - kk * h * (1.0 - h);
}

float getDis(float2 pos, float2 halfsize) {
    float2 rect = abs(pos - halfsize);
    return rect.x + rect.y;
}

float couiEdgeAlpha(float2 pos, float2 halfSize, float d, float2 uRectLineNear,
    float2 uRectLineFar, float2 uRectLineAlpha, float4 uRectLineFade, float uAngle,
    float uRectLinePara1, float uRectLinePara2) {
    if (d < -max(uRectLineNear.y, uRectLineFar.y)) return 0.0;
    float distanceAll = (halfSize.x + halfSize.y) * 2.0;
    float ratio = fract(uAngle + halfSize.x / distanceAll * 0.5 + 0.5);
    float2 dir_pos = dot(pos, pos) > 1e-6 ? normalize(pos) : float2(1.0, 0.0);
    float2 dirAbs_pos = abs(dir_pos);
    float2 pos_n = min(float2(dirAbs_pos.xy * halfSize.yx / max(float2(0.001), dirAbs_pos.yx)), halfSize) * sign(dir_pos);
    float2 halfSize_symobol = float2(-halfSize.y, halfSize.x);
    float flag = mix(-1.0, 1.0, step(ratio, 0.5)) * dot(halfSize_symobol, pos_n);
    float dis_point = distanceAll * min(ratio, 1.0 - ratio) * 2.0;
    float dis_pos = getDis(pos_n, halfSize);
    float distance_near = mix(dis_point + dis_pos, abs(dis_point - dis_pos), step(0., flag));
    distance_near = min(2. * distanceAll - distance_near, distance_near);
    float lineNearAlpha = uRectLineAlpha.x * smoothstep(uRectLineFade.y * distanceAll, uRectLineFade.x * distanceAll, distance_near);
    float lineFarAlpha = uRectLineAlpha.y * smoothstep(uRectLineFade.w * distanceAll, uRectLineFade.z * distanceAll, distanceAll - distance_near);
    float lineNearSdf = smoothstep(-uRectLineNear.y, -uRectLineNear.x, d);
    float lineFarSdf = smoothstep(-uRectLineFar.y, -uRectLineFar.x, d);
    if (uRectLinePara2 > 0.001) {
        float nearPow = lineNearSdf > 0.0 ? pow(lineNearSdf, uRectLinePara1) : 0.0;
        float farPow = lineFarSdf > 0.0 ? pow(lineFarSdf, uRectLinePara1) : 0.0;
        lineNearSdf = nearPow * uRectLinePara2 + (1.0 - uRectLinePara2) * lineNearSdf;
        lineFarSdf = farPow * uRectLinePara2 + (1.0 - uRectLinePara2) * lineFarSdf;
    }
    lineNearAlpha *= lineNearSdf;
    lineFarAlpha *= lineFarSdf;
    return clamp(lineNearAlpha + lineFarAlpha, 0., 1.);
}

$FAST_EDGE_OWNER_DISPATCH

half4 main(float2 xy) {
    float d = 1e6;
    float2 nearest = float2(0.0, 0.0);
    float2 nearestHalf = float2(1.0, 1.0);
    float2 nearestScale = float2(1.0);
    int owner = 0;
    float has = 0.0;
    float opacity = 0.0;
    float aa = 0.6;
    float inside = 0.0;
    for (int i = 0; i < 8; i++) {
        if (float(i) >= in_count) break;
        if (in_alpha[i] <= 0.001) continue;
        float2 c = in_center[i];
        float2 pLocal = (xy - c) / in_scale[i];
        float halfMin = min(in_half[i].x, in_half[i].y);
        float corner = min(in_corner[i], halfMin);
        float di = couiSdRoundBox(pLocal, in_half[i], corner) + couiSegmentCapsuleDelta(pLocal, in_half[i], corner);
        inside = max(inside, in_alpha[i] * (1.0 - smoothstep(-aa, aa, di)));
        if (has < 0.5) {
            d = di; nearest = c; nearestHalf = in_half[i]; nearestScale = in_scale[i]; owner = i; opacity = in_alpha[i]; has = 1.0;
        } else {
            float2 delta = c - nearest;
            float len = length(delta);
            float2 u = len > 0.001 ? delta / len : float2(0.7071, 0.7071);
            float k = in_extension * length(in_factor * u);
            float prev = d;
            d = couiSmin(d, di, k);
            if (di < prev) { nearest = c; nearestHalf = in_half[i]; nearestScale = in_scale[i]; owner = i; opacity = in_alpha[i]; }
        }
    }
    if (has < 0.5) return half4(0.0);
    float cover = (1.0 - smoothstep(-aa, aa, d)) * max(opacity, inside);
    if (cover <= 0.003) return half4(0.0);
    half4 inputColor = child.eval(xy);
    if (inputColor.a <= 0.000001) return inputColor;
    half maskA = inputColor.a * half(cover);
    float2 localPos = (xy - nearest) / nearestScale;
    float bottomWeight = localPos.y > 0.0 ? in_rimBottom : 1.0;
    float lineAlpha = clamp(couiOwnerEdgeAlpha(float2(localPos.x, -localPos.y), nearestHalf, d, owner) * bottomWeight, 0.0, 1.0);
    if (lineAlpha <= 0.0005) return half4(inputColor.rgb * half(cover), maskA);
    half3 rawColor = inputColor.rgb / inputColor.a;
    // Match the resting bitmap's light SrcOver and dark Plus passes.
    half3 result = in_rim.a > 0.5
        ? min(half3(1.0), rawColor + half3(in_rim.rgb) * half(lineAlpha * 0.26))
        : mix(rawColor, half3(in_rim.rgb), half(lineAlpha));
    return half4(result * maskA, maskA);
}
"""
