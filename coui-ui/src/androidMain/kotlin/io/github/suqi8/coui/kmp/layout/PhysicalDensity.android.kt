// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.layout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import io.github.suqi8.coui.kmp.utils.readAndroidDisplayDensityInfo

/**
 * `ro.sf.lcd_density`. `Resources.getSystem()` and `DisplayMetrics` both follow the display-size
 * override a third-party app is subject to, so the panel's own property is the only source that
 * still reports what a ColorOS system app renders with.
 */
internal actual fun platformPhysicalDensityDpi(): Int? = runCatching {
    Class.forName("android.os.SystemProperties")
        .getMethod("get", String::class.java, String::class.java)
        .invoke(null, "ro.sf.lcd_density", "") as String
}.getOrNull()?.toIntOrNull()

@Composable
internal actual fun rememberPopupDensity(): Density {
    val density = LocalDensity.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(density, context, configuration) {
        val info = readAndroidDisplayDensityInfo(context, configuration)
        resolvePopupDensity(
            base = density,
            galleryDpi = info.galleryDpi,
            smallestWidthDp = info.smallestWidthDp,
            isDefaultDisplay = info.isDefaultDisplay,
            isOplusPlatform = info.isOplusPlatform,
        )
    }
}
