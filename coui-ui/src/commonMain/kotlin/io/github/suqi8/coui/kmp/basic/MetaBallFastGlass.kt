// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.BlendColorEntry

/**
 * Whether this platform supports the single-1/4-FBO [MetaBallSurface] glass renderer with static
 * hardware RRect clipping and async-baked rim bitmap cache.
 */
internal expect fun supportsFastMetaBallGlass(): Boolean

@Composable
internal expect fun FastMetaBallGlass(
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
)
