// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
// SPDX-License-Identifier: MPL-2.0
package io.github.suqi8.coui.kmp.kit.effect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import io.github.suqi8.coui.kmp.utils.CardExpandTransitionDefaults
import io.github.suqi8.coui.kmp.utils.couiWarmupTransitionSnapshotEngine
import kotlinx.coroutines.delay

@Composable
internal actual fun CouiShaderWarmup() {
    CouiMetalShaderWarmup()
    val density = LocalDensity.current
    val maxBlurRadiusPx = with(density) { CardExpandTransitionDefaults.BackdropBlurMaxRadius.toPx() }
    LaunchedEffect(maxBlurRadiusPx) {
        delay(450L)
        couiWarmupTransitionSnapshotEngine(maxBlurRadiusPx)
    }
}
