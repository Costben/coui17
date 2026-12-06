// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class MessageInputBarTest {

    @Test
    fun actionsVisibilityAndClickTrackState() = runSkikoComposeUiTest(
        size = Size(400f, 640f),
        density = Density(1f),
    ) {
        val state = TextFieldState("")
        var enabled by mutableStateOf(true)
        var showLeading by mutableStateOf(true)
        var sendClicks = 0
        var leadingClicks = 0

        setContent {
            COUITheme {
                Box(Modifier.fillMaxSize()) {
                    MessageInputBar(
                        state = state,
                        onSubmit = { sendClicks++ },
                        modifier = Modifier.align(Alignment.BottomCenter).testTag("input_bar"),
                        enabled = enabled,
                        backdrop = null,
                        placeholder = "Write a reply",
                        leadingAction = if (showLeading) {
                            MessageInputAction(
                                icon = ColorPainter(Color.Black),
                                contentDescription = "Insert image",
                                onClick = { leadingClicks++ },
                            )
                        } else {
                            null
                        },
                        primaryAction = if (state.text.isNotEmpty()) {
                            MessageInputAction(
                                icon = ColorPainter(Color.Black),
                                contentDescription = "Send message",
                                onClick = { sendClicks++ },
                            )
                        } else {
                            null
                        },
                    )
                }
            }
        }

        onNodeWithText("Write a reply").assertExists()
        onNodeWithContentDescription("Insert image").assertIsEnabled().performClick()
        assertEquals(1, leadingClicks)
        onNodeWithContentDescription("Send message").assertDoesNotExist()

        state.edit { append("Hello") }
        waitForIdle()
        onNodeWithContentDescription("Send message").assertIsEnabled().performClick()
        assertEquals(1, sendClicks)

        showLeading = false
        waitForIdle()
        onNodeWithContentDescription("Insert image").assertDoesNotExist()

        enabled = false
        waitForIdle()
        onNodeWithContentDescription("Send message").assertIsNotEnabled()
    }

    @Test
    fun stringOverloadUpdatesExternalState() = runSkikoComposeUiTest(
        size = Size(400f, 640f),
        density = Density(1f),
    ) {
        var draft by mutableStateOf("")
        var submitted = 0

        setContent {
            COUITheme {
                Box(Modifier.fillMaxSize()) {
                    MessageInputBar(
                        value = draft,
                        onValueChange = { draft = it },
                        onSubmit = { submitted++ },
                        modifier = Modifier.align(Alignment.BottomCenter).testTag("string_input_bar"),
                        backdrop = null,
                        placeholder = "Reply here",
                        primaryAction = MessageInputAction(
                            icon = ColorPainter(Color.Black),
                            contentDescription = "Send",
                            onClick = { submitted++ },
                        ),
                    )
                }
            }
        }

        onNodeWithTag("string_input_bar").assertExists()
        onNodeWithText("Reply here").assertExists()
        onNodeWithContentDescription("Send").performClick()
        assertEquals(1, submitted)
        onNode(hasSetTextAction()).performClick()
        onNode(hasSetTextAction()).performTextInput("Nice")
        waitForIdle()
        assertEquals("Nice", draft)
    }
}
