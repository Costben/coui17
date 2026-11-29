// Copyright 2025, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package io.github.suqi8.coui.kmp.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import platform.Foundation.NSNotification
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSSelectorFromString
import platform.Foundation.valueForKey
import platform.UIKit.UIApplication
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UISceneDidActivateNotification
import platform.UIKit.UIScreen
import platform.UIKit.UIScreenDidConnectNotification
import platform.UIKit.UIScreenDidDisconnectNotification
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowDidBecomeKeyNotification
import platform.UIKit.UIWindowDidBecomeVisibleNotification
import platform.UIKit.UIWindowScene

private const val DISPLAY_CORNER_RADIUS_KEY = "_displayCornerRadius"

actual fun platform(): Platform = Platform.IOS

private class DisplayCornerRadiusCache(var lastRadius: Dp)

@Composable
internal actual fun platformRoundedCorner(): Dp {
    val viewController = LocalUIViewController.current
    val density = LocalDensity.current.density
    val containerSize = LocalWindowInfo.current.containerSize
    val currentDensity by rememberUpdatedState(density)

    var screenRevision by remember(viewController) { mutableIntStateOf(0) }
    val cache = remember(viewController) { DisplayCornerRadiusCache(Dp.Unspecified) }

    val cornerRadius = remember(viewController, density, containerSize, screenRevision) {
        readDisplayCornerRadiusDp(
            screen = resolveHostScreen(viewController),
            density = density,
        ).also { cache.lastRadius = it }
    }

    DisposableEffect(viewController) {
        fun refreshIfChanged() {
            val latest = readDisplayCornerRadiusDp(
                screen = resolveHostScreen(viewController),
                density = currentDensity,
            )
            if (latest != cache.lastRadius) {
                screenRevision++
            }
        }

        // Re-check once after composition commits in case the view attached to its UIWindow
        // between initial composition and effect start.
        refreshIfChanged()

        val center = NSNotificationCenter.defaultCenter
        val queue = NSOperationQueue.mainQueue
        val onNotification: (NSNotification?) -> Unit = { refreshIfChanged() }
        val observers = listOf(
            center.addObserverForName(
                name = UIWindowDidBecomeKeyNotification,
                `object` = null,
                queue = queue,
                usingBlock = onNotification,
            ),
            center.addObserverForName(
                name = UIWindowDidBecomeVisibleNotification,
                `object` = null,
                queue = queue,
                usingBlock = onNotification,
            ),
            center.addObserverForName(
                name = UISceneDidActivateNotification,
                `object` = null,
                queue = queue,
                usingBlock = onNotification,
            ),
            center.addObserverForName(
                name = UIScreenDidConnectNotification,
                `object` = null,
                queue = queue,
                usingBlock = onNotification,
            ),
            center.addObserverForName(
                name = UIScreenDidDisconnectNotification,
                `object` = null,
                queue = queue,
                usingBlock = onNotification,
            ),
        )

        onDispose {
            observers.forEach { center.removeObserver(it) }
        }
    }

    return cornerRadius
}

private fun resolveHostScreen(viewController: UIViewController?): UIScreen {
    val hostWindow = viewController?.viewIfLoaded?.window
    hostWindow?.screen?.let { return it }
    hostWindow?.windowScene?.screen?.let { return it }

    val scenes = UIApplication.sharedApplication.connectedScenes.filterIsInstance<UIWindowScene>()
    val activeScene = scenes.firstOrNull {
        it.activationState == UISceneActivationStateForegroundActive
    } ?: scenes.firstOrNull()
    val windows = activeScene?.windows?.filterIsInstance<UIWindow>().orEmpty()
    val keyWindow = windows.firstOrNull { it.isKeyWindow() } ?: windows.firstOrNull()
    return keyWindow?.screen ?: activeScene?.screen ?: UIScreen.mainScreen
}

private fun readDisplayCornerRadiusDp(
    screen: UIScreen,
    density: Float,
): Dp {
    val selector = NSSelectorFromString(DISPLAY_CORNER_RADIUS_KEY)
    if (!screen.respondsToSelector(selector)) return 0.dp
    val radiusPt = (screen.valueForKey(DISPLAY_CORNER_RADIUS_KEY) as? NSNumber)?.doubleValue
    return resolveDisplayCornerRadiusDp(
        radiusPt = radiusPt,
        screenScale = screen.scale,
        density = density,
    )
}

internal fun resolveDisplayCornerRadiusDp(
    radiusPt: Double?,
    screenScale: Double,
    density: Float,
): Dp {
    if (radiusPt == null || !radiusPt.isFinite() || radiusPt <= 0.0) return 0.dp
    val radiusDp = if (screenScale.isFinite() && screenScale > 0.0 && density.isFinite() && density > 0f && screenScale.toFloat() != density) {
        (radiusPt * screenScale / density).toFloat()
    } else {
        radiusPt.toFloat()
    }
    return if (radiusDp.isFinite() && radiusDp > 0f) radiusDp.dp else 0.dp
}
