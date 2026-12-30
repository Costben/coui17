// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
// SPDX-License-Identifier: MPL-2.0
package io.github.suqi8.coui.kmp.kit.effect

import io.github.suqi8.coui.kmp.shader.RuntimeShader
import io.github.suqi8.coui.kmp.shader.isRuntimeShaderSupported

internal actual fun acquireCouiRuntimeShader(shaderSource: String): RuntimeShader? {
    if (!isRuntimeShaderSupported()) return null
    return runCatching { RuntimeShader(shaderSource) }.getOrNull()
}

internal actual fun releaseCouiRuntimeShader(shaderSource: String, shader: RuntimeShader) = Unit
