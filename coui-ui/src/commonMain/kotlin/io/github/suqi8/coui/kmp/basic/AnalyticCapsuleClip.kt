// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.min

// Analytic 3-RRect intersection parameters fitted against the continuous-curvature capsule
// silhouettes (<= 0.18px normal error at R = 71px for addSegmentCapsule, <= 0.26px for
// CouiCapsuleShape). Each element is a single uniform-corner SkRRect so Skia Ganesh ClipStack
// stays on analytic GPU GrRRectEffect fragment processors (<= 4 analytic FPs) and never falls
// back to CPU ClipStack_RenderSwMask rasterization + texture upload.
private const val SEG_R2_RX_SCALE = 1.145f
private const val SEG_R2_RY_SCALE = 0.892f
private const val SEG_R2_DX_SCALE = 0.020f
private const val SEG_R3_RX_SCALE = 1.402f
private const val SEG_R3_RY_SCALE = 0.465f
private const val SEG_R3_DX_SCALE = 0.050f

private const val COUI_R2_RX_SCALE = 1.157f
private const val COUI_R2_RY_SCALE = 0.895f
private const val COUI_R2_DX_SCALE = 0.020f
private const val COUI_R3_RX_SCALE = 1.380f
private const val COUI_R3_RY_SCALE = 0.550f
private const val COUI_R3_DX_SCALE = 0.050f

/**
 * Returns 1 or 3 [RoundRect]s whose intersection matches [addSegmentCapsule] (for horizontal
 * capsules with `cornerRadius >= height / 2`) or a plain rounded rectangle otherwise.
 */
internal fun buildAnalyticSegmentCapsuleRoundRects(
    rect: Rect,
    cornerRadius: Float,
): List<RoundRect> {
    val hw = rect.width * 0.5f
    val hh = rect.height * 0.5f
    if (hw <= 0f || hh <= 0f) return emptyList()
    val cr = min(cornerRadius, min(hw, hh)).coerceAtLeast(0f)
    val base = RoundRect(rect, CornerRadius(cr, cr))
    if (hw <= hh || cr < hh - 0.001f) {
        return listOf(base)
    }
    val r = hh
    val dx2 = SEG_R2_DX_SCALE * r
    val rx2 = min(SEG_R2_RX_SCALE * r, hw + dx2)
    val ry2 = SEG_R2_RY_SCALE * r
    val dx3 = SEG_R3_DX_SCALE * r
    val rx3 = min(SEG_R3_RX_SCALE * r, hw + dx3)
    val ry3 = SEG_R3_RY_SCALE * r
    return listOf(
        base,
        RoundRect(
            left = rect.left - dx2,
            top = rect.top,
            right = rect.right + dx2,
            bottom = rect.bottom,
            cornerRadius = CornerRadius(rx2, ry2),
        ),
        RoundRect(
            left = rect.left - dx3,
            top = rect.top,
            right = rect.right + dx3,
            bottom = rect.bottom,
            cornerRadius = CornerRadius(rx3, ry3),
        ),
    )
}

/**
 * Returns 1 or 3 [RoundRect]s whose intersection matches `CouiCapsuleShape` (`sdCapsule`,
 * `cornerWeight = 1f`) for capsules whose long half-axis is at least 1.45× the short half-axis.
 */
internal fun buildAnalyticCouiCapsuleRoundRects(rect: Rect): List<RoundRect> {
    val hw = rect.width * 0.5f
    val hh = rect.height * 0.5f
    if (hw <= 0f || hh <= 0f) return emptyList()
    val r = min(hw, hh)
    val base = RoundRect(rect, CornerRadius(r, r))
    if (hw == hh) return listOf(base)
    val horizontal = hw > hh
    return if (horizontal) {
        val dx2 = COUI_R2_DX_SCALE * r
        val rx2 = min(COUI_R2_RX_SCALE * r, hw + dx2)
        val ry2 = COUI_R2_RY_SCALE * r
        val dx3 = COUI_R3_DX_SCALE * r
        val rx3 = min(COUI_R3_RX_SCALE * r, hw + dx3)
        val ry3 = COUI_R3_RY_SCALE * r
        listOf(
            base,
            RoundRect(
                left = rect.left - dx2,
                top = rect.top,
                right = rect.right + dx2,
                bottom = rect.bottom,
                cornerRadius = CornerRadius(rx2, ry2),
            ),
            RoundRect(
                left = rect.left - dx3,
                top = rect.top,
                right = rect.right + dx3,
                bottom = rect.bottom,
                cornerRadius = CornerRadius(rx3, ry3),
            ),
        )
    } else {
        val dy2 = COUI_R2_DX_SCALE * r
        val ry2 = min(COUI_R2_RX_SCALE * r, hh + dy2)
        val rx2 = COUI_R2_RY_SCALE * r
        val dy3 = COUI_R3_DX_SCALE * r
        val ry3 = min(COUI_R3_RX_SCALE * r, hh + dy3)
        val rx3 = COUI_R3_RY_SCALE * r
        listOf(
            base,
            RoundRect(
                left = rect.left,
                top = rect.top - dy2,
                right = rect.right,
                bottom = rect.bottom + dy2,
                cornerRadius = CornerRadius(rx2, ry2),
            ),
            RoundRect(
                left = rect.left,
                top = rect.top - dy3,
                right = rect.right,
                bottom = rect.bottom + dy3,
                cornerRadius = CornerRadius(rx3, ry3),
            ),
        )
    }
}

internal fun List<RoundRect>.toSingleRRectPaths(): List<Path> = map { rr ->
    Path().apply { addRoundRect(rr) }
}

internal inline fun DrawScope.clipAnalyticRRectGroup(
    paths: List<Path>,
    crossinline block: DrawScope.() -> Unit,
) {
    when (paths.size) {
        0 -> return
        1 -> clipPath(paths[0]) { block() }
        2 -> clipPath(paths[0]) { clipPath(paths[1]) { block() } }
        else -> clipPath(paths[0]) { clipPath(paths[1]) { clipPath(paths[2]) { block() } } }
    }
}

internal class AnalyticRRectClipScratch {
    private val path0 = Path()
    private val path1 = Path()
    private val path2 = Path()

    inline fun clipAnalyticSegmentCapsule(
        scope: DrawScope,
        rect: Rect,
        cornerRadius: Float,
        crossinline block: DrawScope.() -> Unit,
    ) {
        val rrects = buildAnalyticSegmentCapsuleRoundRects(rect, cornerRadius)
        when (rrects.size) {
            0 -> return

            1 -> {
                path0.rewind()
                path0.addRoundRect(rrects[0])
                scope.clipPath(path0) { block() }
            }

            2 -> {
                path0.rewind()
                path0.addRoundRect(rrects[0])
                path1.rewind()
                path1.addRoundRect(rrects[1])
                scope.clipPath(path0) { clipPath(path1) { block() } }
            }

            else -> {
                path0.rewind()
                path0.addRoundRect(rrects[0])
                path1.rewind()
                path1.addRoundRect(rrects[1])
                path2.rewind()
                path2.addRoundRect(rrects[2])
                scope.clipPath(path0) { clipPath(path1) { clipPath(path2) { block() } } }
            }
        }
    }
}
