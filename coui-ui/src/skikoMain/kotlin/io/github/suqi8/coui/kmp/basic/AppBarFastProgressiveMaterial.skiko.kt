// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import io.github.suqi8.coui.kmp.blur.Backdrop

internal actual fun supportsFastProgressiveAppBarMaterial(): Boolean = false

@Composable
internal actual fun FastProgressiveAppBarMaterial(
    backdrop: Backdrop,
    scrollFraction: () -> Float,
    materialRamp: AppBarMaterialRamp,
    brush: Brush?,
    modifier: Modifier,
) = Unit
