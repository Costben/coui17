// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.isFinished
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.updateLayerBlock
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.anim.folmeSpring
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/** The COS17 touch parameter set ported from CommonParams, TouchMotionTierParams and PressParams. */
@Immutable
data class COUITouchMotionSpec(
    val deadZone: Dp = 5.dp,
    // `TouchMotionTierParamsExtKt.touchMotionTierParamsDefault` builds the tier as
    // `TouchMotionTierParams(28f, 0.05f, 150f, 0.55f, ...)`, and the constructor's parameter order is
    // `(iolMaxStretchDistance, iolRubberCurveRatio, iolMaxDeformRubberDistance,
    // iolDeformRubberCurveRatio)`. The two budgets are therefore 28dp of translation against a 0.05
    // curve, and 150dp of deformation against a 0.55 one — not the other way round.
    val maxStretchDistance: Dp = 28.dp,
    val rubberCurveRatio: Float = 0.05f,
    val maxDeformRubberDistance: Dp = 150.dp,
    val deformRubberCurveRatio: Float = 0.55f,
    val maxScale: Float = 1.2f,
    val k1: Int = 350000,
    val k2: Int = 15,
    val pressScaleMin: Float = 0.88f,
    val pressScaleMax: Float = 0.97f,
    val pressMinAreaWidthDp: Float = 20f,
    val pressMaxAreaWidthDp: Float = 150f,
    val pressAspectActivationThreshold: Float = 2f,
    val pressAspectExtremeRatio: Float = 15f,
    val pressAspectBaseScale: Float = 0.85f,
    val pressAspectExtremeScale: Float = 1f,
    val dragSpring: SpringSpec<Float> = folmeSpring(damping = 0.85f, response = 0.15f),
    // COUISpringForce maps bounce to dampingRatio = 1 - bounce.
    val handUpSpring: SpringSpec<Float> = folmeSpring(damping = 0.35f, response = 0.42f),
    // PressEngineConfig.DEFAULT_RESPONSE/BOUNCE_PRESS (0.13 / 0.18) and _RELEASE (0.35 / 0.62);
    // COUISpringForce maps bounce to dampingRatio = 1 - bounce.
    val pressSpring: SpringSpec<Float> = folmeSpring(damping = 0.82f, response = 0.13f),
    val releaseSpring: SpringSpec<Float> = folmeSpring(damping = 0.38f, response = 0.35f),
    val candyPressSpring: SpringSpec<Float> = folmeSpring(damping = 1f, response = 0.3f),
    val candyReleaseSpring: SpringSpec<Float> = folmeSpring(damping = 0.5f, response = 0.5f),
    // Additional COS17 PressCalc and hand-up resolver inputs follow the stable legacy fields.
    val pressBezierX1: Float = 0f,
    val pressBezierY1: Float = 0f,
    val pressBezierX2: Float = 0f,
    val pressBezierY2: Float = 1f,
    val handUpSmallAreaRefWidthDp: Float = 56f,
    val handUpLargeAreaRefWidthDp: Float = 100f,
    val handUpAreaBezierX1: Float = 0.55026454f,
    val handUpAreaBezierY1: Float = 0f,
    val handUpAreaBezierX2: Float = 0.8915344f,
    val handUpAreaBezierY2: Float = 0.18783069f,
    val handUpBaseResponse: Float = 0.42f,
    val handUpBaseBounce: Float = 0.65f,
    val handUpLargeAreaResponse: Float = 0.45f,
    val handUpLargeAreaBounce: Float = 0.65f,
    val handUpMaxInitialVelocity: Float = 1000f,
    val handUpBounceGain: Float = 1f,
)

/** The local contribution from one native-style touch owner. */
@Immutable
data class COUITouchMotionValues(
    val translation: Offset = Offset.Zero,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val pressed: Boolean = false,
    val lightPosition: Offset = Offset(0.5f, 0.5f),
    val lightProgress: Float = 0f,
)

/** Observable transform for a touch owner, useful when a material particle shares the owner. */
@Stable
class COUITouchMotionState internal constructor() {
    internal var valuesState by mutableStateOf(COUITouchMotionValues())
    internal var pressedState by mutableStateOf(false)
    internal var values: State<COUITouchMotionValues> = object : State<COUITouchMotionValues> {
        override val value: COUITouchMotionValues get() = valuesState
    }
    internal val isPressed: Boolean get() = pressedState
    val translation: Offset get() = valuesState.translation
    val scaleX: Float get() = valuesState.scaleX
    val scaleY: Float get() = valuesState.scaleY
}

@Composable
fun rememberCOUITouchMotionState(): COUITouchMotionState = remember { COUITouchMotionState() }

internal fun couiRubberBandApply(offset: Float, curveRatio: Float, maxDistance: Float): Float {
    if (maxDistance <= 0f) return 0f
    return sign(offset) * (1f - 1f / ((abs(offset) * curveRatio / maxDistance) + 1f)) * maxDistance
}

internal fun couiRubberBandInverse(result: Float, curveRatio: Float, maxDistance: Float): Float {
    if (maxDistance <= 0f) return result
    val absolute = abs(result)
    if (absolute >= maxDistance) return sign(result) * maxDistance
    val remaining = maxDistance - absolute
    if (curveRatio <= 0f || remaining <= 0f) return result
    return sign(result) * (maxDistance * absolute) / (curveRatio * remaining)
}

/** Exact TouchAnimatorParamProvider.calculateScaleWithK port. */
internal fun couiScaleWithK(width: Float, height: Float, maxScale: Float, k1: Int, k2: Int): Float {
    val area = (width * height).toInt()
    val maxSide = max(width, height)
    val minSide = min(width, height)
    if (area <= 38_416 || minSide == 0f) return maxScale
    val decay = min(
        (k2 / 1000f) * ((maxSide / minSide) - 1f) +
            (k1 / 1_000_000f) * ln(area / 38_416f),
        1f,
    )
    return max((maxScale - 1.03f) * (1f - decay) + 1.03f, 1.03f)
}

internal data class COUIDeformScales(val x: Float, val y: Float)

internal fun couiSpotlightRadius(
    start: Float,
    end: Float,
    extinguishExtra: Float,
    progress: Float,
    extinguishing: Boolean,
): Float {
    val t = progress.coerceIn(0f, 1f)
    val radius = start + (end - start) * t
    return if (extinguishing) radius + (extinguishExtra - start) * (1f - t) else radius
}

/** Native VelocityTracker uses units=1 (px/ms), followed by its 0.3 velocity gain. */
internal fun couiNativeTouchVelocity(pixelsPerSecond: Float): Float = pixelsPerSecond * 0.3f / 1000f

internal fun couiTouchMotionScaleContribution(deformScale: Float, pressScale: Float): Float = deformScale + pressScale - 1f

internal fun couiCubicBezierInterpolate(
    fraction: Float,
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
): Float {
    val x = fraction.coerceIn(0f, 1f)
    fun coordinate(t: Float, first: Float, second: Float): Float {
        val inverse = 1f - t
        return 3f * inverse * inverse * t * first + 3f * inverse * t * t * second + t * t * t
    }
    var low = 0f
    var high = 1f
    repeat(18) {
        val middle = (low + high) * 0.5f
        if (coordinate(middle, x1, x2) < x) low = middle else high = middle
    }
    return coordinate((low + high) * 0.5f, y1, y2)
}

internal data class COUIHandUpSpringValues(val response: Float, val bounce: Float, val initialVelocity: Float)

internal fun couiResolveHandUpSpring(
    widthPx: Float,
    heightPx: Float,
    density: Float,
    pan: Float,
    totalDistance: Float,
    previousVelocity: Float,
    baseResponse: Float,
    baseBounce: Float,
    largeAreaResponse: Float,
    largeAreaBounce: Float,
    smallAreaRefWidthDp: Float,
    largeAreaRefWidthDp: Float,
    bezierX1: Float,
    bezierY1: Float,
    bezierX2: Float,
    bezierY2: Float,
    maxInitialVelocity: Float,
    bounceGain: Float,
): COUIHandUpSpringValues {
    val area = widthPx * heightPx
    val smallArea = (smallAreaRefWidthDp * density) * (smallAreaRefWidthDp * density)
    val largeArea = (largeAreaRefWidthDp * density) * (largeAreaRefWidthDp * density)
    val areaFraction = if (area <= 0f || widthPx <= 0f || heightPx <= 0f || largeArea <= smallArea) {
        0f
    } else {
        ((area - smallArea) / (largeArea - smallArea)).coerceIn(0f, 1f)
    }
    val blend = couiCubicBezierInterpolate(areaFraction, bezierX1, bezierY1, bezierX2, bezierY2)
    val response = baseResponse + (largeAreaResponse - baseResponse) * blend
    val configuredBounce = baseBounce + (largeAreaBounce - baseBounce) * blend
    val initialVelocity = if (maxInitialVelocity <= 0f || totalDistance <= 0f) {
        0f
    } else {
        ((abs(pan) / totalDistance) * previousVelocity).coerceIn(-maxInitialVelocity, maxInitialVelocity)
    }
    val velocityBounce = if (maxInitialVelocity <= 0f) {
        0f
    } else {
        (kotlin.math.abs(initialVelocity) / maxInitialVelocity).coerceAtMost(1f) * bounceGain
    }
    val bounce = max(kotlin.math.abs(velocityBounce), kotlin.math.abs(configuredBounce * bounceGain)).coerceAtMost(0.92f)
    return COUIHandUpSpringValues(response, bounce, initialVelocity)
}

private fun directionScale(distance: Float, curveRatio: Float, maxDistance: Float, maxScale: Float, horizontal: Boolean): COUIDeformScales {
    if (distance <= 0f || maxDistance <= 0f) return COUIDeformScales(1f, 1f)
    val expanded = 1f + (couiRubberBandApply(distance, curveRatio, maxDistance) / maxDistance) * (maxScale - 1f)
    val compressed = if (expanded > 0f) 1f / expanded else 1f
    return if (horizontal) COUIDeformScales(expanded, compressed) else COUIDeformScales(compressed, expanded)
}

/** Exact log-space area-conserving blend used when both axes move. */
internal fun couiDeformationScales(dx: Float, dy: Float, spec: COUITouchMotionSpec, width: Float, height: Float, density: Float = 1f): COUIDeformScales {
    val maxScale = couiScaleWithK(width, height, spec.maxScale, spec.k1, spec.k2)
    val maxDistance = spec.maxDeformRubberDistance.value * density
    val x = directionScale(abs(dx), spec.deformRubberCurveRatio, maxDistance, maxScale, true)
    val y = directionScale(abs(dy), spec.deformRubberCurveRatio, maxDistance, maxScale, false)
    val total = abs(dx) + abs(dy)
    if (total <= 0f) return COUIDeformScales(1f, 1f)
    if (abs(dy) <= 0f) return x
    if (abs(dx) <= 0f) return y
    val wx = abs(dx) / total
    val wy = abs(dy) / total
    return COUIDeformScales(
        exp(ln(x.x) * wx + ln(y.x) * wy),
        exp(ln(x.y) * wx + ln(y.y) * wy),
    )
}

internal fun couiPressScale(width: Float, height: Float, spec: COUITouchMotionSpec): Float {
    if (width <= 0f || height <= 0f) return 1f
    val minArea = spec.pressMinAreaWidthDp * spec.pressMinAreaWidthDp
    val maxArea = spec.pressMaxAreaWidthDp * spec.pressMaxAreaWidthDp
    val area = (width * height).coerceIn(minArea, maxArea)
    val areaProgress = (area - minArea) / (maxArea - minArea)
    val areaCurve = couiCubicBezierInterpolate(
        areaProgress,
        spec.pressBezierX1,
        spec.pressBezierY1,
        spec.pressBezierX2,
        spec.pressBezierY2,
    )
    val areaScale = spec.pressScaleMin + (spec.pressScaleMax - spec.pressScaleMin) * areaCurve
    val aspect = max(width / height, height / width)
    if (aspect <= spec.pressAspectActivationThreshold) return areaScale
    val aspectProgress = (
        (aspect - spec.pressAspectActivationThreshold) /
            (spec.pressAspectExtremeRatio - spec.pressAspectActivationThreshold)
        ).coerceIn(0f, 1f)
    val aspectCurve = couiCubicBezierInterpolate(
        aspectProgress,
        spec.pressBezierX1,
        spec.pressBezierY1,
        spec.pressBezierX2,
        spec.pressBezierY2,
    )
    val aspectScale = spec.pressAspectBaseScale +
        (spec.pressAspectExtremeScale - spec.pressAspectBaseScale) * aspectCurve
    return ((areaScale + aspectScale) / 2f).coerceIn(0.4f, 1f)
}

/** A retargetable native-style spring that keeps its velocity when a drag target changes. */
@Stable
internal class COUITouchSpring(initialValue: Float) {
    private var animation by mutableStateOf(AnimationState(initialValue))
    val value: Float get() = animation.value
    val velocity: Float get() = animation.velocity

    fun snapTo(value: Float) {
        animation = AnimationState(value)
    }

    suspend fun animateTo(target: Float, spec: SpringSpec<Float>, initialVelocity: Float = velocity) {
        // Preserve the clock of an interrupted spring, so per-frame drag targets still advance.
        // A completed spring starts a fresh clock rather than consuming the idle time between gestures.
        val lastFrame = if (animation.isFinished) Long.MIN_VALUE else animation.lastFrameTimeNanos
        animation = AnimationState(initialValue = value, initialVelocity = initialVelocity, lastFrameTimeNanos = lastFrame)
        animation.animateTo(target, spec, sequentialAnimation = true)
    }
}

@Composable
fun Modifier.couiTouchMotion(
    surface: Modifier = Modifier,
    enabled: Boolean = true,
    spec: COUITouchMotionSpec = COUITouchMotionSpec(),
    shape: Shape? = null,
    lightParams: SpotLightParams = SpotLightDefaults.capsuleParams2(false),
    motionState: COUITouchMotionState? = null,
    pressScaleEnabled: Boolean = true,
    consumeDrag: Boolean = true,
    lightEnabled: Boolean = true,
    hitTestWhenDisabled: Boolean = true,
    extraTransform: GraphicsLayerScope.() -> Unit = {},
): Modifier {
    val controller = remember { TouchMotionController() }
    val density = LocalDensity.current.density
    val lightHeight = remember(lightParams.lightHeight, density) { (lightParams.lightHeight / density).dp }
    val layoutElement = TouchMotionLayoutElement(
        controller = controller,
        motionState = motionState,
        spec = spec,
        pressScaleEnabled = pressScaleEnabled,
        lightParams = lightParams,
        density = density,
        extraTransform = extraTransform,
    )
    // Keep the surface, clipped light and content inside one transform. The pointer detector stays
    // outside it so the moving visual layer does not alter the gesture's displacement coordinates.
    // A disabled detector handles nothing but still wins the hit test, which hides every sibling
    // beneath it from the touch. Owners that hand touches on while disabled drop it altogether.
    val withPointer = if (enabled || hitTestWhenDisabled) {
        this.then(
            TouchMotionPointerElement(
                controller = controller,
                enabled = enabled,
                spec = spec,
                density = density,
                consumeDrag = consumeDrag,
            ),
        )
    } else {
        this
    }
    val lightModifier = if (enabled && lightEnabled) {
        Modifier.spotLightDeferred(
            positionProvider = controller.lightPositionProvider,
            radiusProvider = controller.lightRadiusProvider,
            intensityProvider = controller.lightIntensityProvider,
            lightHeight = lightHeight,
            ambientStrength = lightParams.ambientStrength,
            diffuseStrength = lightParams.diffuseStrength,
            noise = lightParams.noise,
            dither = lightParams.ditherN,
            blendMode = lightParams.blendMode,
            enabled = true,
            clipShape = shape,
            onNodeAttached = controller.lightNodeListener,
        )
    } else {
        Modifier
    }
    val contentLayerIsolation = if (surface !== Modifier) Modifier.graphicsLayer() else Modifier
    return withPointer.then(layoutElement).then(surface).then(contentLayerIsolation).then(lightModifier)
}

private class SpringChannel(var value: Float) {
    var velocity: Float = 0f
    var target: Float = value
    private var startValue: Float = value
    private var startVelocity: Float = 0f
    private var elapsedNanos: Long = 0L
    private var durationNanos: Long = 0L
    var running: Boolean = false
        private set
    private var spec: SpringSpec<Float>? = null
    private var floatSpec: FloatSpringSpec? = null

    fun snapTo(newValue: Float) {
        value = newValue
        target = newValue
        startValue = newValue
        velocity = 0f
        startVelocity = 0f
        elapsedNanos = 0L
        durationNanos = 0L
        running = false
    }

    fun animateTo(newTarget: Float, newSpec: SpringSpec<Float>, initialVelocity: Float = velocity) {
        val solver = if (newSpec === spec && floatSpec != null) {
            floatSpec!!
        } else {
            spec = newSpec
            FloatSpringSpec(
                dampingRatio = newSpec.dampingRatio,
                stiffness = newSpec.stiffness,
                visibilityThreshold = newSpec.visibilityThreshold ?: Spring.DefaultDisplacementThreshold,
            ).also { floatSpec = it }
        }
        startValue = value
        target = newTarget
        startVelocity = initialVelocity
        velocity = initialVelocity
        elapsedNanos = 0L
        val duration = solver.getDurationNanos(startValue, newTarget, initialVelocity)
        if (duration <= 0L) {
            value = newTarget
            velocity = 0f
            durationNanos = 0L
            running = false
        } else {
            durationNanos = duration
            running = true
        }
    }

    fun step(dtNanos: Long): Boolean {
        if (!running) return false
        val solver = floatSpec ?: return false
        elapsedNanos += dtNanos.coerceAtLeast(0L)
        if (elapsedNanos >= durationNanos) {
            value = target
            velocity = 0f
            running = false
            return true
        }
        value = solver.getValueFromNanos(elapsedNanos, startValue, target, startVelocity)
        velocity = solver.getVelocityFromNanos(elapsedNanos, startValue, target, startVelocity)
        return true
    }
}

private class TouchMotionController {
    var widthPx: Float = 0f
    var heightPx: Float = 0f
    var density: Float = 1f
    var spec: COUITouchMotionSpec = COUITouchMotionSpec()
    var pressScaleEnabled: Boolean = true
    var lightParams: SpotLightParams = SpotLightDefaults.capsuleParams2(false)
    var motionState: COUITouchMotionState? = null
    var pressed: Boolean = false
    var extinguishing: Boolean = false

    val translateX = SpringChannel(0f)
    val translateY = SpringChannel(0f)
    val scaleX = SpringChannel(1f)
    val scaleY = SpringChannel(1f)
    val pressProgress = SpringChannel(0f)
    val lightX = SpringChannel(0.5f)
    val lightY = SpringChannel(0.5f)
    val lightProgress = SpringChannel(0f)

    var layoutNode: TouchMotionLayoutNode? = null
    var lightDrawNode: DrawModifierNode? = null
    var frameLoopScope: CoroutineScope? = null
    private var frameLoopJob: Job? = null

    val lightPositionProvider: () -> Offset = { Offset(lightX.value, lightY.value) }
    val lightRadiusProvider: () -> Dp = {
        val radiusPx = couiSpotlightRadius(
            lightParams.startRadius,
            lightParams.endRadius,
            lightParams.endRadius * 2f,
            lightProgress.value.coerceIn(0f, 1f),
            extinguishing,
        )
        (radiusPx / density.coerceAtLeast(0.001f)).dp
    }
    val lightIntensityProvider: () -> Float = {
        (lightParams.endIntensity * lightProgress.value.coerceIn(0f, 1f)).coerceAtLeast(0f)
    }
    val lightNodeListener: (DrawModifierNode?) -> Unit = { node ->
        lightDrawNode = node
    }

    fun currentPressTarget(): Float {
        if (!pressScaleEnabled) return 1f
        val d = density.coerceAtLeast(0.001f)
        return couiPressScale(widthPx / d, heightPx / d, spec)
    }

    private fun usesCandySpring(): Boolean {
        val d = density.coerceAtLeast(0.001f)
        val widthDp = widthPx / d
        val heightDp = heightPx / d
        return widthDp > 0f && heightDp > 0f &&
            max(widthDp / heightDp, heightDp / widthDp) > spec.pressAspectActivationThreshold
    }

    private fun hasRunningChannels(): Boolean = translateX.running ||
        translateY.running ||
        scaleX.running ||
        scaleY.running ||
        pressProgress.running ||
        lightX.running ||
        lightY.running ||
        lightProgress.running

    fun syncMotionState() {
        val state = motionState ?: return
        if (state.pressedState != pressed) {
            state.pressedState = pressed
        }
        val pressScale = 1f - (1f - currentPressTarget()) * pressProgress.value
        val next = COUITouchMotionValues(
            translation = Offset(translateX.value, translateY.value),
            scaleX = couiTouchMotionScaleContribution(scaleX.value, pressScale),
            scaleY = couiTouchMotionScaleContribution(scaleY.value, pressScale),
            pressed = pressed,
        )
        if (state.valuesState != next) {
            state.valuesState = next
        }
    }

    private fun shouldRefreshLayer(): Boolean = pressScaleEnabled ||
        translateX.value != 0f ||
        translateY.value != 0f ||
        scaleX.value != 1f ||
        scaleY.value != 1f ||
        translateX.running ||
        translateY.running ||
        scaleX.running ||
        scaleY.running

    private fun notifyVisuals(lightChanged: Boolean) {
        if (shouldRefreshLayer()) {
            layoutNode?.refreshLayer()
        }
        if (lightChanged) {
            lightDrawNode?.invalidateDraw()
        }
        syncMotionState()
    }

    fun ensureFrameLoop() {
        if (frameLoopJob?.isActive == true || !hasRunningChannels()) return
        val scope = frameLoopScope ?: return
        frameLoopJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var lastFrameNanos = Long.MIN_VALUE
            while (hasRunningChannels()) {
                val frameNanos = withFrameNanos { it }
                val dtNanos = if (lastFrameNanos == Long.MIN_VALUE) {
                    0L
                } else {
                    (frameNanos - lastFrameNanos).coerceAtLeast(0L)
                }
                lastFrameNanos = frameNanos
                val visualChanged = translateX.step(dtNanos) or
                    translateY.step(dtNanos) or
                    scaleX.step(dtNanos) or
                    scaleY.step(dtNanos) or
                    pressProgress.step(dtNanos)
                val lightChanged = lightX.step(dtNanos) or
                    lightY.step(dtNanos) or
                    lightProgress.step(dtNanos)
                if (visualChanged || lightChanged) {
                    if (visualChanged) layoutNode?.refreshLayer()
                    if (lightChanged) lightDrawNode?.invalidateDraw()
                    if (visualChanged) syncMotionState()
                }
            }
            frameLoopJob = null
        }
    }

    fun stopFrameLoop() {
        frameLoopJob?.cancel()
        frameLoopJob = null
    }

    fun updateLight(position: Offset) {
        val x = position.x / widthPx.coerceAtLeast(1f)
        val y = position.y / heightPx.coerceAtLeast(1f)
        if (lightProgress.value == 0f && !lightProgress.running) {
            lightX.snapTo(x)
            lightY.snapTo(y)
        } else {
            lightX.animateTo(x, SpotLightDefaults.MoveSpring)
            lightY.animateTo(y, SpotLightDefaults.MoveSpring)
        }
    }

    fun onPressDown(position: Offset) {
        pressed = true
        extinguishing = false
        val pressSpec = if (usesCandySpring()) spec.candyPressSpring else spec.pressSpring
        pressProgress.animateTo(1f, pressSpec)
        updateLight(position)
        lightProgress.animateTo(1f, SpotLightDefaults.GlowSpring)
        notifyVisuals(lightChanged = true)
        ensureFrameLoop()
    }

    fun onDragMove(position: Offset, dx: Float, dy: Float, rubberRest: Offset, deformRest: Offset, maxStretchPx: Float, dragging: Boolean) {
        updateLight(position)
        if (dragging) {
            val deform = couiDeformationScales(dx + deformRest.x, dy + deformRest.y, spec, widthPx, heightPx, density)
            translateX.animateTo(couiRubberBandApply(dx + rubberRest.x, spec.rubberCurveRatio, maxStretchPx), spec.dragSpring)
            translateY.animateTo(couiRubberBandApply(dy + rubberRest.y, spec.rubberCurveRatio, maxStretchPx), spec.dragSpring)
            scaleX.animateTo(deform.x, spec.dragSpring)
            scaleY.animateTo(deform.y, spec.dragSpring)
        }
        lightDrawNode?.invalidateDraw()
        ensureFrameLoop()
    }

    fun onPressUp(velocityX: Float, velocityY: Float, maxStretchPx: Float) {
        pressed = false
        extinguishing = true
        val releaseSpec = if (usesCandySpring()) spec.candyReleaseSpring else spec.releaseSpring
        pressProgress.animateTo(0f, releaseSpec)
        lightProgress.animateTo(0f, SpotLightDefaults.ExtinguishSpring)

        val handUpX = couiResolveHandUpSpring(
            widthPx, heightPx, density, translateX.value, maxStretchPx, velocityX,
            spec.handUpBaseResponse, spec.handUpBaseBounce, spec.handUpLargeAreaResponse, spec.handUpLargeAreaBounce,
            spec.handUpSmallAreaRefWidthDp, spec.handUpLargeAreaRefWidthDp,
            spec.handUpAreaBezierX1, spec.handUpAreaBezierY1, spec.handUpAreaBezierX2, spec.handUpAreaBezierY2,
            spec.handUpMaxInitialVelocity, spec.handUpBounceGain,
        )
        val handUpY = couiResolveHandUpSpring(
            widthPx, heightPx, density, translateY.value, maxStretchPx, velocityY,
            spec.handUpBaseResponse, spec.handUpBaseBounce, spec.handUpLargeAreaResponse, spec.handUpLargeAreaBounce,
            spec.handUpSmallAreaRefWidthDp, spec.handUpLargeAreaRefWidthDp,
            spec.handUpAreaBezierX1, spec.handUpAreaBezierY1, spec.handUpAreaBezierX2, spec.handUpAreaBezierY2,
            spec.handUpMaxInitialVelocity, spec.handUpBounceGain,
        )
        fun deformationHandUp(scale: Float, velocity: Float): COUIHandUpSpringValues = couiResolveHandUpSpring(
            widthPx, heightPx, density, abs(scale - 1f), maxStretchPx, velocity,
            spec.handUpBaseResponse, spec.handUpBaseBounce, spec.handUpLargeAreaResponse, spec.handUpLargeAreaBounce,
            spec.handUpSmallAreaRefWidthDp, spec.handUpLargeAreaRefWidthDp,
            spec.handUpAreaBezierX1, spec.handUpAreaBezierY1, spec.handUpAreaBezierX2, spec.handUpAreaBezierY2,
            spec.handUpMaxInitialVelocity, spec.handUpBounceGain,
        )
        val deformX = deformationHandUp(scaleX.value, velocityX)
        val deformY = deformationHandUp(scaleY.value, velocityY)

        translateX.animateTo(0f, folmeSpring(damping = 1f - handUpX.bounce, response = handUpX.response), initialVelocity = handUpX.initialVelocity)
        translateY.animateTo(0f, folmeSpring(damping = 1f - handUpY.bounce, response = handUpY.response), initialVelocity = handUpY.initialVelocity)
        scaleX.animateTo(1f, folmeSpring(damping = 1f - deformX.bounce, response = deformX.response, visibilityThreshold = 0.0005f), initialVelocity = deformX.initialVelocity)
        scaleY.animateTo(1f, folmeSpring(damping = 1f - deformY.bounce, response = deformY.response, visibilityThreshold = 0.0005f), initialVelocity = deformY.initialVelocity)
        notifyVisuals(lightChanged = true)
        ensureFrameLoop()
    }

    fun resetImmediate() {
        stopFrameLoop()
        pressed = false
        extinguishing = false
        translateX.snapTo(0f)
        translateY.snapTo(0f)
        scaleX.snapTo(1f)
        scaleY.snapTo(1f)
        pressProgress.snapTo(0f)
        lightProgress.snapTo(0f)
        notifyVisuals(lightChanged = true)
    }
}

private data class TouchMotionLayoutElement(
    val controller: TouchMotionController,
    val motionState: COUITouchMotionState?,
    val spec: COUITouchMotionSpec,
    val pressScaleEnabled: Boolean,
    val lightParams: SpotLightParams,
    val density: Float,
    val extraTransform: GraphicsLayerScope.() -> Unit,
) : ModifierNodeElement<TouchMotionLayoutNode>() {
    override fun create(): TouchMotionLayoutNode = TouchMotionLayoutNode(
        controller = controller,
        motionState = motionState,
        spec = spec,
        pressScaleEnabled = pressScaleEnabled,
        lightParams = lightParams,
        density = density,
        extraTransform = extraTransform,
    )

    override fun update(node: TouchMotionLayoutNode) {
        node.update(
            controller = controller,
            motionState = motionState,
            spec = spec,
            pressScaleEnabled = pressScaleEnabled,
            lightParams = lightParams,
            density = density,
            extraTransform = extraTransform,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "couiTouchMotionLayout"
        properties["pressScaleEnabled"] = pressScaleEnabled
    }
}

private class TouchMotionLayoutNode(
    private var controller: TouchMotionController,
    motionState: COUITouchMotionState?,
    spec: COUITouchMotionSpec,
    pressScaleEnabled: Boolean,
    lightParams: SpotLightParams,
    density: Float,
    private var extraTransform: GraphicsLayerScope.() -> Unit,
) : Modifier.Node(),
    LayoutModifierNode {
    private var layerReady = false

    private val layerBlock: GraphicsLayerScope.() -> Unit = {
        val c = controller
        val pressScale = 1f - (1f - c.currentPressTarget()) * c.pressProgress.value
        val tx = c.translateX.value
        val ty = c.translateY.value
        val sx = c.scaleX.value + pressScale - 1f
        val sy = c.scaleY.value + pressScale - 1f
        translationX = if (tx.isFinite()) tx else 0f
        translationY = if (ty.isFinite()) ty else 0f
        // Native collector combines unit contributions by adding deltas from 1.
        scaleX = if (sx.isFinite()) sx.coerceIn(0.5f, 1.5f) else 1f
        scaleY = if (sy.isFinite()) sy.coerceIn(0.5f, 1.5f) else 1f
        transformOrigin = TransformOrigin(0.5f, 0.5f)
        extraTransform()
    }

    init {
        applyControllerConfig(motionState, spec, pressScaleEnabled, lightParams, density)
    }

    private fun applyControllerConfig(
        motionState: COUITouchMotionState?,
        spec: COUITouchMotionSpec,
        pressScaleEnabled: Boolean,
        lightParams: SpotLightParams,
        density: Float,
    ) {
        controller.motionState = motionState
        controller.spec = spec
        controller.pressScaleEnabled = pressScaleEnabled
        controller.lightParams = lightParams
        controller.density = density
    }

    override fun onAttach() {
        layerReady = true
        controller.layoutNode = this
        controller.frameLoopScope = coroutineScope
        controller.syncMotionState()
    }

    override fun onDetach() {
        layerReady = false
        controller.stopFrameLoop()
        if (controller.layoutNode === this) {
            controller.layoutNode = null
            controller.frameLoopScope = null
        }
    }

    fun update(
        controller: TouchMotionController,
        motionState: COUITouchMotionState?,
        spec: COUITouchMotionSpec,
        pressScaleEnabled: Boolean,
        lightParams: SpotLightParams,
        density: Float,
        extraTransform: GraphicsLayerScope.() -> Unit,
    ) {
        if (this.controller !== controller) {
            this.controller.stopFrameLoop()
            if (this.controller.layoutNode === this) {
                this.controller.layoutNode = null
                this.controller.frameLoopScope = null
            }
            this.controller = controller
            if (isAttached) {
                controller.layoutNode = this
                controller.frameLoopScope = coroutineScope
            }
        }
        val extraChanged = this.extraTransform !== extraTransform
        this.extraTransform = extraTransform
        applyControllerConfig(motionState, spec, pressScaleEnabled, lightParams, density)
        controller.syncMotionState()
        if (extraChanged && layerReady) {
            updateLayerBlock(layerBlock)
        }
    }

    fun refreshLayer() {
        if (layerReady) {
            updateLayerBlock(layerBlock)
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        controller.widthPx = placeable.width.toFloat()
        controller.heightPx = placeable.height.toFloat()
        controller.density = density
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0, layerBlock = layerBlock)
        }
    }
}

private data class TouchMotionPointerElement(
    val controller: TouchMotionController,
    val enabled: Boolean,
    val spec: COUITouchMotionSpec,
    val density: Float,
    val consumeDrag: Boolean,
) : ModifierNodeElement<TouchMotionPointerNode>() {
    override fun create(): TouchMotionPointerNode = TouchMotionPointerNode(
        controller = controller,
        enabled = enabled,
        spec = spec,
        density = density,
        consumeDrag = consumeDrag,
    )

    override fun update(node: TouchMotionPointerNode) {
        node.update(
            controller = controller,
            enabled = enabled,
            spec = spec,
            density = density,
            consumeDrag = consumeDrag,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "couiTouchMotionPointer"
        properties["enabled"] = enabled
        properties["consumeDrag"] = consumeDrag
    }
}

private class TouchMotionPointerNode(
    private var controller: TouchMotionController,
    private var enabled: Boolean,
    private var spec: COUITouchMotionSpec,
    private var density: Float,
    private var consumeDrag: Boolean,
) : DelegatingNode() {
    private val pointerNode = delegate(
        SuspendingPointerInputModifierNode {
            if (!enabled) return@SuspendingPointerInputModifierNode
            val deadZonePx = spec.deadZone.value
            val maxStretchPx = spec.maxStretchDistance.value * density
            val deformDistance = spec.maxDeformRubberDistance.value * density
            awaitPointerEventScope {
                while (true) {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val c = controller
                    var pointerId = down.id
                    var start = down.position
                    val rubberRest = Offset(
                        couiRubberBandInverse(c.translateX.value, spec.rubberCurveRatio, maxStretchPx),
                        couiRubberBandInverse(c.translateY.value, spec.rubberCurveRatio, maxStretchPx),
                    )
                    val deformRange = (couiScaleWithK(c.widthPx, c.heightPx, spec.maxScale, spec.k1, spec.k2) - 1f).coerceAtLeast(0.001f)
                    val deformRest = Offset(
                        couiRubberBandInverse(((c.scaleX.value - 1f) / deformRange).coerceAtMost(1f) * deformDistance, spec.deformRubberCurveRatio, deformDistance),
                        couiRubberBandInverse(((c.scaleY.value - 1f) / deformRange).coerceAtMost(1f) * deformDistance, spec.deformRubberCurveRatio, deformDistance),
                    )
                    var last = start
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var dragging = false
                    var velocityX = 0f
                    var velocityY = 0f
                    c.onPressDown(down.position)
                    var finished = false
                    try {
                        while (!finished) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            var change = event.changes.firstOrNull { it.id == pointerId }
                            if (change == null || change.changedToUpIgnoreConsumed()) {
                                if (change != null) {
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    c.updateLight(change.position)
                                }
                                val replacement = event.changes.firstOrNull { it.pressed }
                                if (replacement == null) {
                                    val velocity = tracker.calculateVelocity()
                                    velocityX = couiNativeTouchVelocity(velocity.x)
                                    velocityY = couiNativeTouchVelocity(velocity.y)
                                    finished = true
                                    continue
                                }
                                start = replacement.position - (last - start)
                                change = replacement
                                pointerId = replacement.id
                                tracker.resetTracking()
                            }
                            val position = change.position
                            change.historical.forEach { tracker.addPosition(it.uptimeMillis, it.position) }
                            tracker.addPosition(change.uptimeMillis, position)
                            val dx = position.x - start.x
                            val dy = position.y - start.y
                            last = position
                            if (!dragging && (abs(dx) >= deadZonePx || abs(dy) >= deadZonePx)) dragging = true
                            val activeDrag = dragging && (abs(dx) >= deadZonePx || abs(dy) >= deadZonePx)
                            if (activeDrag && consumeDrag) change.consume()
                            c.onDragMove(position, dx, dy, rubberRest, deformRest, maxStretchPx, activeDrag)
                        }
                    } finally {
                        c.onPressUp(velocityX, velocityY, maxStretchPx)
                    }
                }
            }
        },
    )

    fun update(
        controller: TouchMotionController,
        enabled: Boolean,
        spec: COUITouchMotionSpec,
        density: Float,
        consumeDrag: Boolean,
    ) {
        val wasEnabled = this.enabled
        val restartNeeded = this.controller !== controller ||
            this.enabled != enabled ||
            this.spec != spec ||
            this.density != density ||
            this.consumeDrag != consumeDrag
        this.controller = controller
        this.enabled = enabled
        this.spec = spec
        this.density = density
        this.consumeDrag = consumeDrag
        if (wasEnabled && !enabled) {
            controller.resetImmediate()
        }
        if (restartNeeded && isAttached) {
            pointerNode.resetPointerInputHandler()
        }
    }
}
