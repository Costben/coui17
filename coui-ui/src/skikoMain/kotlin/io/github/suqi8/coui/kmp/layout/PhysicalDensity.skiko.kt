// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.layout

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Desktop and Apple/web targets have no ColorOS display-size override; use the provided density. */
internal actual fun platformPhysicalDensityDpi(): Int? = null

@Composable
internal actual fun rememberPopupDensity(): Density = LocalDensity.current
