// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
// SPDX-License-Identifier: MPL-2.0
package io.github.suqi8.coui.kmp.kit.effect

import io.github.suqi8.coui.kmp.shader.RuntimeShader

internal expect fun acquireCouiRuntimeShader(shaderSource: String): RuntimeShader?

internal expect fun releaseCouiRuntimeShader(shaderSource: String, shader: RuntimeShader)
