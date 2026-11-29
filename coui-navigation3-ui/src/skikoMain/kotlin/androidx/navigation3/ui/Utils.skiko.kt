// Copyright 2025, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0

package androidx.navigation3.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

@Composable
actual fun isInMultiWindowMode(): Boolean = false

@Composable
actual fun getRoundedCorner(): Dp = platformRoundedCorner()

@Composable
internal expect fun platformRoundedCorner(): Dp
