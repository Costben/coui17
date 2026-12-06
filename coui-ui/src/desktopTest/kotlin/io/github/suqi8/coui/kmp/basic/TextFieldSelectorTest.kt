// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TextFieldSelectorTest {

    @Test
    fun textFieldWithTitleAndSelectorPrefixTogglesMenuState() = runSkikoComposeUiTest(
        size = Size(400f, 300f),
        density = Density(1f),
    ) {
        var expanded by mutableStateOf(false)
        var enabled by mutableStateOf(true)
        var text by mutableStateOf("")

        setContent {
            COUITheme {
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    title = "Contact",
                    label = "Phone number",
                    enabled = enabled,
                    backgroundMode = TextFieldMode.None,
                    prefix = {
                        TextFieldSelector(
                            text = "Mobile",
                            expanded = expanded,
                            enabled = enabled,
                            onClick = { expanded = !expanded },
                            modifier = Modifier.testTag("selector"),
                        )
                    },
                )
            }
        }

        onNodeWithText("Contact").assertExists()
        onNodeWithText("Mobile").assertIsEnabled().performClick()
        assertEquals(true, expanded)

        enabled = false
        waitForIdle()
        onNodeWithText("Mobile").assertIsNotEnabled()
    }
}
