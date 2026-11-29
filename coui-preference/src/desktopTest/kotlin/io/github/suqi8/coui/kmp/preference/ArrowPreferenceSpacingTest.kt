// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.preference

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.BasicComponentDefaults
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ArrowPreferenceSpacingTest {

    @Test
    fun statusTextKeepsNativeFourDpGapBeforeTrailingArrowInBothOverloads() = runSkikoComposeUiTest(
        size = Size(400f, 400f),
        density = Density(1f),
    ) {
        setContent {
            COUITheme {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = "收到的评论",
                            statusText = "1",
                            modifier = Modifier.testTag("string-status"),
                        )
                        ArrowPreference(
                            title = AnnotatedString("收到的评论-富文本"),
                            statusText = "2",
                            modifier = Modifier.testTag("annotated-status"),
                        )
                        ArrowPreference(
                            title = "收到的评论-自定义尾部",
                            endActions = {
                                Text(
                                    text = "3",
                                    style = COUITheme.textStyles.body2,
                                )
                            },
                            modifier = Modifier.testTag("end-actions"),
                        )
                        ArrowPreference(
                            title = "收到的评论-带红点",
                            statusText = "4",
                            showRedDot = true,
                            modifier = Modifier.testTag("status-with-red-dot"),
                        )
                    }
                }
            }
        }
        waitForIdle()

        val insideEnd = BasicComponentDefaults.InsideMargin.calculateRightPadding(LayoutDirection.Ltr)
        val arrowWidth = 12.dp

        val stringRow = onNodeWithTag("string-status").getBoundsInRoot()
        val stringStatus = onNodeWithText("1").getBoundsInRoot()
        val stringExpectedRight =
            stringRow.right - insideEnd - arrowWidth - ArrowPreferenceDefaults.StatusTextEndPadding
        assertEquals(stringExpectedRight.value.toDouble(), stringStatus.right.value.toDouble(), 0.5)

        val annotatedRow = onNodeWithTag("annotated-status").getBoundsInRoot()
        val annotatedStatus = onNodeWithText("2").getBoundsInRoot()
        val annotatedExpectedRight =
            annotatedRow.right - insideEnd - arrowWidth - ArrowPreferenceDefaults.StatusTextEndPadding
        assertEquals(
            annotatedExpectedRight.value.toDouble(),
            annotatedStatus.right.value.toDouble(),
            0.5,
        )

        val endActionsText = onNodeWithText("3").getBoundsInRoot()
        assertEquals(endActionsText.right.value.toDouble(), stringStatus.right.value.toDouble(), 0.5)

        val redDotRow = onNodeWithTag("status-with-red-dot").getBoundsInRoot()
        val redDotStatus = onNodeWithText("4").getBoundsInRoot()
        val arrowStartWithGap = redDotRow.right - insideEnd - arrowWidth - ArrowPreferenceDefaults.StatusTextEndPadding
        assertTrue(
            redDotStatus.right < arrowStartWithGap - ArrowPreferenceDefaults.RedDotEndPadding,
            "Expected red dot to push statusText left beyond both gaps: " +
                "status.right=${redDotStatus.right}, threshold=${arrowStartWithGap - ArrowPreferenceDefaults.RedDotEndPadding}",
        )
    }
}
