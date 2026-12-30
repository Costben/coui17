// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import io.github.suqi8.coui.kmp.blur.Backdrop

/**
 * Whether this platform supports the 0.5x separable variable-radius progressive Gaussian app bar
 * blur path that composites directly onto the main canvas without a full-resolution fade FBO.
 */
internal expect fun supportsFastProgressiveAppBarMaterial(): Boolean

@Composable
internal expect fun FastProgressiveAppBarMaterial(
    backdrop: Backdrop,
    scrollFraction: () -> Float,
    materialRamp: AppBarMaterialRamp,
    brush: Brush?,
    modifier: Modifier = Modifier,
)
