// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.layout

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Density
import kotlin.math.roundToInt

/**
 * The panel's density in dpi, as ColorOS system apps see it, or `null` on a platform that has no
 * display-size override to look past.
 */
internal expect fun platformPhysicalDensityDpi(): Int?

/**
 * The density popups lay out with. On ColorOS phones on the default display this clamps the
 * ambient density down to the Gallery's pinned density while preserving `fontScale`; everywhere
 * else it returns `LocalDensity.current`.
 */
@Composable
internal expect fun rememberPopupDensity(): Density

internal fun resolvePopupDensity(
    base: Density,
    galleryDpi: Int?,
    smallestWidthDp: Float,
    isDefaultDisplay: Boolean,
    isOplusPlatform: Boolean,
): Density {
    if (!isOplusPlatform || !isDefaultDisplay || smallestWidthDp >= 600f) return base
    val targetDpi = galleryDpi ?: return base
    val currentDpi = (base.density * 160f).roundToInt()
    if (targetDpi <= 0 || currentDpi <= 0 || targetDpi >= currentDpi) return base
    val ratio = targetDpi.toFloat() / currentDpi
    if (ratio < 0.75f || ratio > 1.25f) return base
    return Density(base.density * ratio, base.fontScale)
}
