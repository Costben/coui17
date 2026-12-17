// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WheelPickerRenderTest {

    @Test
    fun tapBelowStepsSelectionAndCenterHasNoShadowFill() = runSkikoComposeUiTest {
        var latest by mutableIntStateOf(5)
        setContent {
            COUITheme(controller = ThemeController(ColorSchemeMode.Light)) {
                var value by remember { mutableIntStateOf(5) }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Color.White),
                ) {
                    PickerSelectionDividers(Modifier.matchParentSize())
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(DatePickerDefaults.InsideMargin),
                    ) {
                        NumberPicker(
                            value = value,
                            onValueChange = {
                                value = it
                                latest = it
                            },
                            modifier = Modifier.width(120.dp),
                            range = 1..12,
                            label = { "${it}月" },
                        )
                    }
                }
            }
        }
        waitForIdle()
        // Center row right edge (x = width - 40) must remain pure white (no center selection shadow fill).
        val pixels = onRoot().captureToImage().toPixelMap()
        val rightEdgeSample = pixels[pixels.width - 40, pixels.height / 2]
        assertTrue(
            rightEdgeSample.red > 0.98f && rightEdgeSample.green > 0.98f && rightEdgeSample.blue > 0.98f,
            "Expected clean background without center shadow, got $rightEdgeSample",
        )

        onNode(hasStateDescription("5月")).performTouchInput {
            click(Offset(center.x, height * 0.85f))
        }
        mainClock.advanceTimeBy(450)
        waitForIdle()
        assertEquals(6, latest)

        onNode(hasStateDescription("6月")).performSemanticsAction(SemanticsActions.ScrollBy) {
            it(0f, 100f)
        }
        waitForIdle()
        assertEquals(5, latest)
    }

    @Test
    fun singleItemWheelRendersWithoutWrappingOrCrashing() = runSkikoComposeUiTest {
        var called = false
        setContent {
            COUITheme(controller = ThemeController(ColorSchemeMode.Light)) {
                NumberPicker(
                    value = 0,
                    onValueChange = { called = true },
                    range = 0..0,
                    label = { "2026年" },
                    wrapAround = true,
                )
            }
        }
        waitForIdle()
        onNode(hasStateDescription("2026年")).assert(hasStateDescription("2026年"))
        assertTrue(!called)
    }
}
