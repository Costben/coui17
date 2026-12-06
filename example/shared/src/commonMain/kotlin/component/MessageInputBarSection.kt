// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
@file:Suppress("ktlint:compose:multiple-emitters-check")

package component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import i18n.str
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.MessageInputAction
import io.github.suqi8.coui.kmp.basic.MessageInputBar
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.rememberCouiImeInsets
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.AddCircle
import io.github.suqi8.coui.kmp.icon.extended.Image
import io.github.suqi8.coui.kmp.icon.extended.Send
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.shared.generated.resources.Res
import io.github.suqi8.coui.kmp.shared.generated.resources.blur_test_bg
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import utils.WallpaperState
import utils.rememberBlurBackdrop

private data class SampleCommentReply(
    val author: String,
    val body: String,
    val meta: String,
)

/**
 * Interactive preview for [MessageInputBar]: demonstrates the floating frosted capsule bottom
 * composer with dynamic leading/trailing/send actions over a scrollable thread and inside a
 * simulated reply-in-reply modal sheet with IME insets handling.
 */
@Composable
fun MessageInputBarDemo() {
    val enabled = remember { mutableStateOf(true) }
    val showImageAction = remember { mutableStateOf(true) }
    val showMoreAction = remember { mutableStateOf(true) }
    val showSendAction = remember { mutableStateOf(true) }
    val contourGlow = remember { mutableStateOf(true) }
    val wallpaperBackdrop = remember { mutableStateOf(true) }

    val focusManager = LocalFocusManager.current
    val state = rememberTextFieldState()
    val hasText = state.text.isNotEmpty()
    var lastEvent by remember { mutableStateOf("Ready") }
    var showReplySheet by remember { mutableStateOf(false) }
    var replySheetHoldDown by remember { mutableStateOf(false) }

    val replies = remember {
        mutableStateListOf(
            SampleCommentReply("Lin", "Floating capsule blends smoothly over dense comment threads.", "2m ago · Floor 1"),
            SampleCommentReply("Chen", "Action icons slide in and reserve text inset width on the same frame.", "1m ago · Floor 2"),
            SampleCommentReply("Zhou", "Try typing or opening the reply sheet to test IME avoidance.", "Just now · Floor 3"),
        )
    }

    val submitInline: () -> Unit = {
        val text = state.text.toString().trim()
        if (text.isNotEmpty()) {
            replies.add(SampleCommentReply("You", text, "Just now · Sent"))
            lastEvent = "Sent: $text"
            state.edit { replace(0, length, "") }
            focusManager.clearFocus()
        }
    }

    DemoOptions(
        DemoToggle("Enabled", enabled),
        DemoToggle("Image button", showImageAction),
        DemoToggle("More button", showMoreAction),
        DemoToggle("Send button", showSendAction),
        DemoToggle("Contour glow", contourGlow),
        DemoToggle("Wallpaper backdrop", wallpaperBackdrop),
    )

    val stageBackdrop = rememberBlurBackdrop()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
            .fillMaxWidth()
            .height(340.dp)
            .clip(RoundedCornerShape(24.dp))
            .clipToBounds(),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(if (stageBackdrop != null) Modifier.layerBackdrop(stageBackdrop) else Modifier)
                .background(COUITheme.colorScheme.background),
        ) {
            if (wallpaperBackdrop.value) {
                WallpaperState.bitmap?.let { wallpaper ->
                    Image(
                        bitmap = wallpaper,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } ?: Image(
                    painter = painterResource(Res.drawable.blur_test_bg),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .background(COUITheme.colorScheme.background.copy(alpha = 0.55f)),
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = lastEvent,
                        style = COUITheme.textStyles.footnote1,
                        color = COUITheme.colorScheme.primary,
                    )
                }
                itemsIndexed(replies) { _, item ->
                    Card(
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        weight = CardDefaults.GroupWeight,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = item.author,
                                    style = COUITheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                )
                                Text(
                                    text = item.meta,
                                    style = COUITheme.textStyles.footnote1,
                                    color = COUITheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Text(
                                text = item.body,
                                style = COUITheme.textStyles.body2,
                            )
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(LocalBackdrop provides stageBackdrop) {
            val imagePainter = rememberVectorPainter(COUIIcons.Image)
            val morePainter = rememberVectorPainter(COUIIcons.AddCircle)
            val sendPainter = rememberVectorPainter(COUIIcons.Send)

            MessageInputBar(
                state = state,
                onSubmit = {
                    submitInline()
                    scope.launch {
                        if (replies.isNotEmpty()) {
                            listState.animateScrollToItem(replies.lastIndex)
                        }
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter),
                enabled = enabled.value,
                contourGlowEnabled = contourGlow.value,
                placeholder = if (hasText) "" else str("Write a comment..."),
                leadingAction = if (showImageAction.value && !hasText) {
                    MessageInputAction(
                        icon = imagePainter,
                        contentDescription = str("Insert image"),
                        onClick = { lastEvent = "Image action tapped" },
                    )
                } else {
                    null
                },
                trailingAction = if (showMoreAction.value) {
                    MessageInputAction(
                        icon = morePainter,
                        contentDescription = str("More options"),
                        onClick = { lastEvent = "More action tapped" },
                    )
                } else {
                    null
                },
                primaryAction = if (showSendAction.value && hasText) {
                    MessageInputAction(
                        icon = sendPainter,
                        contentDescription = str("Send reply"),
                        onClick = {
                            submitInline()
                            scope.launch {
                                if (replies.isNotEmpty()) {
                                    listState.animateScrollToItem(replies.lastIndex)
                                }
                            }
                        },
                        enabled = state.text.isNotBlank(),
                    )
                } else {
                    null
                },
            )
        }
    }

    Card(
        cornerRadius = CardDefaults.GroupCornerRadius,
        weight = CardDefaults.GroupWeight,
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
    ) {
        ArrowPreference(
            title = str("Reply-in-reply sheet"),
            summary = str("Test capsule MessageInputBar inside OverlayBottomSheet with IME insets"),
            onClick = {
                showReplySheet = true
                replySheetHoldDown = true
            },
            holdDownState = replySheetHoldDown,
        )
    }

    ReplySheetDemo(
        show = showReplySheet,
        showImageAction = showImageAction.value,
        showMoreAction = showMoreAction.value,
        showSendAction = showSendAction.value,
        contourGlow = contourGlow.value,
        onDismissRequest = { showReplySheet = false },
        onDismissFinished = { replySheetHoldDown = false },
    )
}

@Composable
private fun ReplySheetDemo(
    show: Boolean,
    showImageAction: Boolean,
    showMoreAction: Boolean,
    showSendAction: Boolean,
    contourGlow: Boolean,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit,
) {
    val sheetState = rememberTextFieldState()
    val hasText = sheetState.text.isNotEmpty()
    val sheetReplies = remember {
        mutableStateListOf(
            SampleCommentReply("OP · Mikan", "Capsule composer over a comment reply sheet — tap below to type.", "Pin"),
            SampleCommentReply("Haru", "Background comments blur smoothly beneath the pill.", "10m ago"),
            SampleCommentReply("Ren", "Send button swaps in automatically once text is entered.", "6m ago"),
            SampleCommentReply("Sora", "Outside taps clear focus and dismiss the keyboard.", "3m ago"),
            SampleCommentReply("Kai", "Works across light and dark Surface themes cleanly.", "1m ago"),
        )
    }
    val sheetBackdrop = rememberBlurBackdrop()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val inputInteractions = remember { MutableInteractionSource() }
    val inputFocused by inputInteractions.collectIsFocusedAsState()
    var pageOrigin by remember { mutableStateOf(Offset.Zero) }
    var inputBounds by remember { mutableStateOf(Rect.Zero) }

    OverlayBottomSheet(
        show = show,
        title = str("Reply details"),
        showInMaxHeight = true,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
    ) {
        val submitSheet: () -> Unit = {
            val text = sheetState.text.toString().trim()
            if (text.isNotEmpty()) {
                sheetReplies.add(SampleCommentReply("You", text, "Just now"))
                sheetState.edit { replace(0, length, "") }
                focusManager.clearFocus()
                scope.launch {
                    listState.animateScrollToItem(sheetReplies.lastIndex)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(rememberCouiImeInsets())
                .onGloballyPositioned { pageOrigin = it.positionInRoot() }
                .pointerInput(focusManager, keyboard) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val position = pageOrigin + down.position
                        val inInputBar = position.x > inputBounds.left && position.x < inputBounds.right &&
                            position.y > inputBounds.top && position.y < inputBounds.bottom
                        if (inputFocused && !inInputBar) {
                            focusManager.clearFocus()
                            keyboard?.hide()
                        }
                    }
                },
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (sheetBackdrop != null) Modifier.layerBackdrop(sheetBackdrop) else Modifier),
                contentPadding = PaddingValues(start = 4.dp, top = 8.dp, end = 4.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(sheetReplies) { _, reply ->
                    Card(
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        weight = CardDefaults.GroupWeight,
                        colors = CardDefaults.defaultColors(color = COUITheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = reply.author,
                                    style = COUITheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                )
                                Text(
                                    text = reply.meta,
                                    style = COUITheme.textStyles.footnote1,
                                    color = COUITheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Text(
                                text = reply.body,
                                style = COUITheme.textStyles.body2,
                            )
                        }
                    }
                }
            }

            CompositionLocalProvider(LocalBackdrop provides sheetBackdrop) {
                val imagePainter = rememberVectorPainter(COUIIcons.Image)
                val morePainter = rememberVectorPainter(COUIIcons.AddCircle)
                val sendPainter = rememberVectorPainter(COUIIcons.Send)

                MessageInputBar(
                    state = sheetState,
                    onSubmit = submitSheet,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onGloballyPositioned { inputBounds = it.boundsInRoot() },
                    contourGlowEnabled = contourGlow,
                    interactionSource = inputInteractions,
                    placeholder = if (inputFocused || hasText) {
                        str("Replying to comment...")
                    } else {
                        str("Say something friendly")
                    },
                    leadingAction = if (showImageAction && !hasText) {
                        MessageInputAction(
                            icon = imagePainter,
                            contentDescription = str("Insert image"),
                            onClick = {},
                        )
                    } else {
                        null
                    },
                    trailingAction = if (showMoreAction) {
                        MessageInputAction(
                            icon = morePainter,
                            contentDescription = str("More options"),
                            onClick = {},
                        )
                    } else {
                        null
                    },
                    primaryAction = if (showSendAction && hasText) {
                        MessageInputAction(
                            icon = sendPainter,
                            contentDescription = str("Send reply"),
                            onClick = submitSheet,
                            enabled = sheetState.text.isNotBlank(),
                        )
                    } else {
                        null
                    },
                )
            }
        }
    }
}
