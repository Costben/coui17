// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
// SPDX-License-Identifier: MPL-2.0
package io.github.suqi8.coui.kmp.kit.effect

import android.annotation.SuppressLint
import io.github.suqi8.coui.kmp.shader.RuntimeShader
import io.github.suqi8.coui.kmp.shader.isRuntimeShaderSupported

private const val MAX_POOLED_SHADERS_PER_SOURCE = 24

private val shaderPool = object : ThreadLocal<HashMap<String, ArrayDeque<RuntimeShader>>>() {
    override fun initialValue(): HashMap<String, ArrayDeque<RuntimeShader>> = HashMap()
}

@SuppressLint("NewApi")
internal actual fun acquireCouiRuntimeShader(shaderSource: String): RuntimeShader? {
    if (!isRuntimeShaderSupported()) return null
    val bucket = shaderPool.get()?.get(shaderSource)
    return bucket?.removeLastOrNull() ?: runCatching { RuntimeShader(shaderSource) }.getOrNull()
}

internal actual fun releaseCouiRuntimeShader(shaderSource: String, shader: RuntimeShader) {
    val map = shaderPool.get() ?: return
    val bucket = map.getOrPut(shaderSource) { ArrayDeque() }
    if (bucket.size < MAX_POOLED_SHADERS_PER_SOURCE) {
        bucket.addLast(shader)
    }
}
