// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.nav.core

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
actual fun rememberNavSystemCornerRadius(): Dp = rememberPlatformNavSystemCornerRadius()

@Composable
internal expect fun rememberPlatformNavSystemCornerRadius(): Dp

internal fun resolveDisplayCornerRadiusDp(
    radiusPt: Double?,
    screenScale: Double,
    density: Float,
): Dp {
    if (radiusPt == null || !radiusPt.isFinite() || radiusPt <= 0.0) return 0.dp
    val radiusDp = if (
        screenScale.isFinite() &&
        screenScale > 0.0 &&
        density.isFinite() &&
        density > 0f &&
        screenScale.toFloat() != density
    ) {
        (radiusPt * screenScale / density).toFloat()
    } else {
        radiusPt.toFloat()
    }
    return if (radiusDp.isFinite() && radiusDp > 0f) radiusDp.dp else 0.dp
}
