// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
// SPDX-License-Identifier: MPL-2.0
package io.github.suqi8.coui.kmp.kit.effect

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RenderEffect

internal actual val supportsStaticFloatingFastPath: Boolean = false

internal actual class CouiFloatingStaticCache {
    actual val version: Int = 0

    actual fun obtainEffect(
        node: CouiFloatingSurface,
        patchBounds: Rect,
        material: CouiFloatingMaterial,
        density: Float,
        contourGlowEnabled: Boolean,
        useMenuLightEdge: Boolean,
    ): RenderEffect? = null

    actual fun release() = Unit
}
