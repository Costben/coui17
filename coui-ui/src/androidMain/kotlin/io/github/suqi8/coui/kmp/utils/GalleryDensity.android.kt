// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.utils

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import io.github.suqi8.coui.kmp.layout.platformPhysicalDensityDpi

/** The ColorOS feature Gallery checks before pinning a 360dp short edge. */
private const val RESOLUTION_SWITCH_FEATURE = "oplus.software.display.resolution_switch_support"

/**
 * Keyed on the configuration so a resolution switch, which changes the display's pixels and density
 * together, is picked up.
 */
@Composable
internal actual fun platformGalleryDensityDpi(): Int? {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) {
        readAndroidDisplayDensityInfo(context, configuration).galleryDpi
    }
}

internal data class AndroidDisplayDensityInfo(
    val galleryDpi: Int?,
    val smallestWidthDp: Float,
    val isDefaultDisplay: Boolean,
    val isOplusPlatform: Boolean,
)

@Suppress("DEPRECATION")
internal fun readAndroidDisplayDensityInfo(
    context: Context,
    config: Configuration,
): AndroidDisplayDensityInfo {
    val display = if (Build.VERSION.SDK_INT >= 30) {
        runCatching { context.display }.getOrNull()
    } else {
        null
    } ?: (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay

    val metrics = DisplayMetrics()
    if (display != null) {
        display.getRealMetrics(metrics)
    } else {
        metrics.setTo(context.resources.displayMetrics)
    }
    val shortEdgePx = minOf(metrics.widthPixels, metrics.heightPixels)
    val displayDensity = metrics.density
    val smallestWidthDp = if (shortEdgePx > 0 && displayDensity > 0f) {
        shortEdgePx / displayDensity
    } else {
        config.smallestScreenWidthDp.toFloat()
    }
    val isDefaultDisplay = display == null || display.displayId == Display.DEFAULT_DISPLAY
    val isOplusPlatform = runCatching {
        Class.forName("com.oplus.content.OplusFeatureConfigManager")
    }.isSuccess
    val physicalDpi = platformPhysicalDensityDpi()
    val resolutionSwitch = if (isOplusPlatform) hasOplusFeature(RESOLUTION_SWITCH_FEATURE) else false
    val galleryDpi = GalleryDensityDefaults.resolveDpi(
        physicalDpi = physicalDpi,
        shortEdgePx = shortEdgePx,
        displayDensity = displayDensity,
        smallestWidthDp = smallestWidthDp,
        resolutionSwitch = resolutionSwitch,
        isDefaultDisplay = isDefaultDisplay,
    )
    return AndroidDisplayDensityInfo(
        galleryDpi = galleryDpi,
        smallestWidthDp = smallestWidthDp,
        isDefaultDisplay = isDefaultDisplay,
        isOplusPlatform = isOplusPlatform,
    )
}

/** `OplusFeatureConfigManager.hasFeature`, or `false` outside ColorOS. */
private fun hasOplusFeature(name: String): Boolean = runCatching {
    val managerClass = Class.forName("com.oplus.content.OplusFeatureConfigManager")
    val manager = managerClass.getMethod("getInstance").invoke(null)
    managerClass.getMethod("hasFeature", String::class.java).invoke(manager, name) as Boolean
}.getOrDefault(false)
