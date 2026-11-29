// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogProperties

actual val hasFocusReassignBug: Boolean = false

@Composable
actual fun getRoundedCorner(): Dp = platformRoundedCorner()

@Composable
internal expect fun platformRoundedCorner(): Dp

@Composable
actual fun RemovePlatformDialogDefaultEffects() {
    // No-op for Skiko platforms
}

@Composable
actual fun DialogTouchPassThrough(passTouches: () -> Boolean) {
    // Skiko dialogs do not own a separate input window to disable.
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun platformDialogProperties(): DialogProperties = DialogProperties(
    dismissOnBackPress = false,
    usePlatformDefaultWidth = false,
    usePlatformInsets = false,
    scrimColor = Color.Transparent,
    animateTransition = false,
)
