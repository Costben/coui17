// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
// SPDX-License-Identifier: MPL-2.0
package io.github.suqi8.coui.kmp.kit.effect

import androidx.compose.runtime.Composable

/**
 * Staggered one-shot GPU shader pipeline warmup hook invoked inside `COUITheme`.
 * Active on Apple Metal (iOS/macOS) and Android 13+ (API 33+) to eliminate first-animation
 * shader/PSO compilation stalls; no-op on older Android versions, Desktop, and Web.
 */
@Composable
internal expect fun CouiShaderWarmup()
