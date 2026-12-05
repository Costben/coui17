// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalCOUIApi::class)

package component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import i18n.str
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.SwipeRevealAction
import io.github.suqi8.coui.kmp.basic.SwipeRevealBox
import io.github.suqi8.coui.kmp.basic.SwipeRevealDefaults
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.rememberSwipeRevealState
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Favorites
import io.github.suqi8.coui.kmp.icon.extended.Pin
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.launch
import utils.rememberBlurBackdrop

@Immutable
private data class SwipeRevealDemoItem(
    val title: String,
    val summaryKey: String?,
    val minHeight: Dp,
)

private val InitialSwipeItems = listOf(
    SwipeRevealDemoItem(
        title = "Meeting notes.m4a",
        summaryKey = null,
        minHeight = 56.dp,
    ),
    SwipeRevealDemoItem(
        title = "Voice memo 12.m4a",
        summaryKey = "4.8 MB · Yesterday",
        minHeight = 84.dp,
    ),
    SwipeRevealDemoItem(
        title = "Interview draft.m4a",
        summaryKey = "28.1 MB · Mon · Multi-line tall card sample to check vertical alignment and proportions of expanded metaball actions",
        minHeight = 124.dp,
    ),
)

private val SwipeRevealDarkBackdrop = listOf(Color(0xFF283A44), Color(0xFF14181C), Color(0xFF1E2228))
private val SwipeRevealLightBackdrop = listOf(Color(0xFFD6E4F0), Color(0xFFEAF0F6), Color(0xFFF3F4F6))
private val SwipeRevealPinColor = Color(0xFF0072F5)
private val SwipeRevealFavoriteColor = Color(0xFFFF7700)

/**
 * General-purpose [SwipeRevealBox] demo in the Basic category: lets you compare card corners
 * against a standard [Card], switch between compact squircle buttons, COUI-Kit circular droplets
 * (including two-step confirm delete), and upstream [SwipeActionItem]-style colored / text /
 * icon+text buttons, and independently toggle corner radius, blur, and rim.
 */
@Composable
fun SwipeRevealDemo() {
    val cardPresetIndex = remember { mutableIntStateOf(0) }
    val buttonStyleIndex = remember { mutableIntStateOf(0) }
    val radiusIndex = remember { mutableIntStateOf(1) }
    val actionRadiusIndex = remember { mutableIntStateOf(0) }
    val centerActions = remember { mutableStateOf(true) }
    val enableBlur = remember { mutableStateOf(false) }
    val enableRim = remember { mutableStateOf(false) }
    val fullSwipeDelete = remember { mutableStateOf(true) }

    LaunchedEffect(cardPresetIndex.intValue) {
        when (cardPresetIndex.intValue) {
            0 -> {
                radiusIndex.intValue = 1
                enableBlur.value = false
                enableRim.value = false
            }

            1 -> {
                radiusIndex.intValue = 2
                enableBlur.value = false
                enableRim.value = false
            }

            2 -> {
                buttonStyleIndex.intValue = 1
                radiusIndex.intValue = 1
                enableBlur.value = true
                enableRim.value = true
            }
        }
    }

    LaunchedEffect(buttonStyleIndex.intValue) {
        actionRadiusIndex.intValue = if (buttonStyleIndex.intValue == 2) 4 else 0
    }

    val items = remember { mutableStateListOf(*InitialSwipeItems.toTypedArray()) }
    var statusMessage by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val backdrop = rememberBlurBackdrop()
    val colors = COUITheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f

    DemoOptions(
        DemoChoice("Card style", listOf("Card", "Group card", "Notification"), cardPresetIndex),
        DemoChoice(
            "Button style",
            listOf("Compact squircle", "Large squircle", "Circle", "RoundRect"),
            buttonStyleIndex,
        ),
        DemoChoice("Card corner radius", listOf("12dp", "17dp", "24dp"), radiusIndex),
        DemoChoice("Button corner radius", listOf("Follow card", "8dp", "12dp", "17dp", "24dp"), actionRadiusIndex),
        DemoToggle("Center actions", centerActions),
        DemoToggle("Glass blur", enableBlur),
        DemoToggle("Edge rim", enableRim),
        DemoToggle("Full swipe to delete", fullSwipeDelete),
    )

    val chosenRadius = when (radiusIndex.intValue) {
        0 -> 12.dp
        2 -> CardDefaults.GroupCornerRadius
        else -> CardDefaults.CornerRadius
    }
    val chosenActionRadius = when (actionRadiusIndex.intValue) {
        1 -> 8.dp
        2 -> 12.dp
        3 -> CardDefaults.CornerRadius
        4 -> CardDefaults.GroupCornerRadius
        else -> chosenRadius
    }
    val chosenWeight = if (cardPresetIndex.intValue == 1) CardDefaults.GroupWeight else CardDefaults.Weight
    val chosenConicWeight = if (cardPresetIndex.intValue == 2) 1.1f else 0f
    val chosenContainerColor = if (cardPresetIndex.intValue == 2 && enableBlur.value) {
        Color.Unspecified
    } else {
        colors.surfaceContainer
    }

    val style = when (buttonStyleIndex.intValue) {
        1 -> SwipeRevealDefaults.largeActionStyle(
            cornerRadius = chosenRadius,
            actionCornerRadius = chosenActionRadius,
            cornerWeight = chosenWeight,
            conicCornerWeight = chosenConicWeight,
            containerColor = chosenContainerColor,
            enableBlur = enableBlur.value,
            enableRim = enableRim.value,
            centerActionsVertically = centerActions.value,
        )

        2 -> SwipeRevealDefaults.circleActionStyle(
            cornerRadius = chosenRadius,
            cornerWeight = chosenWeight,
            conicCornerWeight = chosenConicWeight,
            containerColor = chosenContainerColor,
            enableBlur = enableBlur.value,
            enableRim = enableRim.value,
        ).copy(
            actionCornerRadius = chosenActionRadius,
            centerActionsVertically = centerActions.value,
        )

        3 -> SwipeRevealDefaults.roundRectActionStyle(
            cornerRadius = chosenRadius,
            actionCornerRadius = chosenActionRadius,
            cornerWeight = chosenWeight,
            conicCornerWeight = chosenConicWeight,
            containerColor = chosenContainerColor,
            enableBlur = enableBlur.value,
            enableRim = enableRim.value,
            centerActionsVertically = centerActions.value,
        )

        else -> SwipeRevealDefaults.cardStyle(
            cornerRadius = chosenRadius,
            actionCornerRadius = chosenActionRadius,
            cornerWeight = chosenWeight,
            conicCornerWeight = chosenConicWeight,
            containerColor = chosenContainerColor,
            enableBlur = enableBlur.value,
            enableRim = enableRim.value,
            centerActionsVertically = centerActions.value,
        )
    }

    val showGlassBackdrop = enableBlur.value || cardPresetIndex.intValue == 2
    val backdropBrush = remember(isDark) {
        Brush.verticalGradient(if (isDark) SwipeRevealDarkBackdrop else SwipeRevealLightBackdrop)
    }

    val pinLabel = str("Pin")
    val favoriteLabel = str("Favorite")
    val settingsLabel = str("Settings")
    val deleteLabel = str("Delete")
    val confirmDeleteLabel = str("Confirm delete")

    Box(Modifier.fillMaxWidth()) {
        if (showGlassBackdrop) {
            Box(
                Modifier
                    .matchParentSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                    .background(backdropBrush),
            )
        }
        CompositionLocalProvider(LocalBackdrop provides if (showGlassBackdrop) backdrop else null) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SmallTitle(str("Reference Card (same corner radius)"))
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    cornerRadius = chosenRadius,
                    weight = chosenWeight,
                ) {
                    BasicComponent(
                        title = str("Standard Card"),
                        summary = str("Compare corners and surface with the swipe rows below"),
                    )
                }

                SmallTitle(str("SwipeRevealBox"))
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items.forEach { entry ->
                        val title = entry.title
                        val summary = entry.summaryKey?.let { str(it) }
                        key(title, buttonStyleIndex.intValue) {
                            val state = rememberSwipeRevealState()
                            val settingsMessage = str("Opened settings for {}", title)
                            val pinnedMessage = str("Pinned {}", title)
                            val favoritedMessage = str("Favorited {}", title)
                            val actions = when (buttonStyleIndex.intValue) {
                                // COUI-Kit circular metaball droplets with two-step confirm delete
                                2 -> listOf(
                                    SwipeRevealAction(
                                        icon = COUIIcons.Pin,
                                        description = pinLabel,
                                        color = SwipeRevealPinColor,
                                        onClick = { statusMessage = pinnedMessage },
                                    ),
                                    SwipeRevealAction(
                                        icon = null,
                                        description = deleteLabel,
                                        confirmDescription = confirmDeleteLabel,
                                        color = colors.error,
                                        requireConfirmation = true,
                                        onClick = { items.remove(entry) },
                                    ),
                                )

                                // Upstream SwipeActionItem RoundRect colored icon + text pills
                                3 -> listOf(
                                    SwipeRevealAction(
                                        icon = COUIIcons.Pin,
                                        label = pinLabel,
                                        description = pinLabel,
                                        containerColor = SwipeRevealPinColor,
                                        color = Color.White,
                                        onClick = { statusMessage = pinnedMessage },
                                    ),
                                    SwipeRevealAction(
                                        icon = COUIIcons.Favorites,
                                        label = favoriteLabel,
                                        description = favoriteLabel,
                                        containerColor = SwipeRevealFavoriteColor,
                                        color = Color.White,
                                        onClick = { statusMessage = favoritedMessage },
                                    ),
                                    SwipeRevealAction(
                                        label = deleteLabel,
                                        description = deleteLabel,
                                        useTrashIcon = true,
                                        containerColor = colors.error,
                                        color = Color.White,
                                        onClick = { items.remove(entry) },
                                    ),
                                )

                                // Compact squircle (0) & Large squircle (1) icon buttons
                                else -> listOf(
                                    SwipeRevealAction(
                                        icon = COUIIcons.Settings,
                                        description = settingsLabel,
                                        onClick = { statusMessage = settingsMessage },
                                    ),
                                    SwipeRevealAction(
                                        icon = null,
                                        description = deleteLabel,
                                        color = colors.error,
                                        onClick = { items.remove(entry) },
                                    ),
                                )
                            }
                            SwipeRevealBox(
                                actions = actions,
                                state = state,
                                style = style,
                                dismissOnFullSwipe = fullSwipeDelete.value,
                                dismissPrimaryOnClick = true,
                            ) {
                                BasicComponent(
                                    modifier = Modifier.heightIn(min = entry.minHeight),
                                    title = title,
                                    summary = summary,
                                    onClick = {
                                        if (state.isRevealed) {
                                            scope.launch { state.close() }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                if (statusMessage.isNotEmpty()) {
                    SmallTitle(statusMessage)
                }
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        text = str("Reset"),
                        onClick = {
                            items.clear()
                            items.addAll(InitialSwipeItems)
                            statusMessage = ""
                        },
                    )
                }
            }
        }
    }
}
