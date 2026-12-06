// Copyright 2025, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
@file:Suppress("ktlint:compose:multiple-emitters-check")
@file:OptIn(io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi::class)

package component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import i18n.str
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.basic.TextFieldSelector
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.ContactsBook
import io.github.suqi8.coui.kmp.icon.extended.Location
import io.github.suqi8.coui.kmp.icon.extended.Notes
import io.github.suqi8.coui.kmp.icon.extended.Phone
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.LocalDismissState

private val CardFormPadding = DpSize(16.dp, 12.dp)
private val ExpandChevronEasing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)

private data class PhoneRowState(
    val id: Int,
    val label: String,
    val number: String,
)

private val DemoKeyboardTypes = listOf(
    "Text" to KeyboardType.Text,
    "Number" to KeyboardType.Number,
    "Phone" to KeyboardType.Phone,
    "Email" to KeyboardType.Email,
    "Uri" to KeyboardType.Uri,
    "Password" to KeyboardType.Password,
)

private val DemoImeActions = listOf(
    "Done" to ImeAction.Done,
    "Go" to ImeAction.Go,
    "Search" to ImeAction.Search,
    "Send" to ImeAction.Send,
    "Next" to ImeAction.Next,
    "Previous" to ImeAction.Previous,
)

private val DemoCapitalizations = listOf(
    "None" to KeyboardCapitalization.None,
    "Characters" to KeyboardCapitalization.Characters,
    "Words" to KeyboardCapitalization.Words,
    "Sentences" to KeyboardCapitalization.Sentences,
)

/**
 * Renders the "TextField" gallery section content: an interactive playground plus structured
 * ColorOS 17 card form patterns (titled form rows, expandable contact name card, dynamic multi-row
 * phone selector card, note & location rows, and keyboard option selectors).
 */
@Composable
fun TextFieldDemo(focusManager: FocusManager) {
    val modeOptions = listOf(
        TextFieldMode.Line to "Line (Default)",
        TextFieldMode.None to "Card (None)",
        TextFieldMode.Rectangle to "Rectangle (Legacy)",
    )
    val modeIndex = remember { mutableIntStateOf(0) }
    val enabled = remember { mutableStateOf(true) }
    val floatingLabel = remember { mutableStateOf(false) }
    val focusLineOnly = remember { mutableStateOf(false) }
    val clearButton = remember { mutableStateOf(true) }
    val passwordToggle = remember { mutableStateOf(false) }
    val counter = remember { mutableStateOf(false) }
    val digitsOnly = remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    val stateText = rememberTextFieldState(initialText = "")
    val mode = modeOptions[modeIndex.intValue].first
    val onCard = mode == TextFieldMode.None || focusLineOnly.value

    DemoOptions(
        DemoChoice("Background", modeOptions.map { it.second }, modeIndex),
        DemoToggle("Enabled", enabled),
        DemoToggle("Floating label", floatingLabel),
        DemoToggle("Focus line only", focusLineOnly),
        DemoToggle("Clear button", clearButton),
        DemoToggle("Password toggle", passwordToggle),
        DemoToggle("Max 10 characters", counter),
        DemoToggle("Digits only (error state)", digitsOnly),
    )
    val field: @Composable (Modifier) -> Unit = { modifier ->
        TextField(
            value = text,
            onValueChange = { text = it },
            label = str("Device name"),
            backgroundMode = mode,
            useLabelAsPlaceholder = !floatingLabel.value,
            justShowFocusLine = focusLineOnly.value,
            enabled = enabled.value,
            isError = digitsOnly.value && text.isNotEmpty() && !text.all { it.isDigit() },
            maxCount = if (counter.value) 10 else null,
            showClearButton = clearButton.value,
            showPasswordToggle = passwordToggle.value,
            singleLine = true,
            modifier = modifier,
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (passwordToggle.value) KeyboardType.Password else KeyboardType.Text,
                imeAction = ImeAction.Done,
            ),
        )
    }
    if (onCard) {
        Card(
            cornerRadius = CardDefaults.GroupCornerRadius,
            weight = CardDefaults.GroupWeight,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                field(Modifier.padding(vertical = 6.dp))
            }
        }
    } else {
        field(
            Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
        )
    }
    TextField(
        state = stateText,
        label = str("State-based"),
        enabled = enabled.value,
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
        onKeyboardAction = { focusManager.clearFocus() },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    )

    TitledFormSection(focusManager)
    ContactNameFormCard()
    ContactPhoneFormCard()
    ExtraFormRowsCard()
    KeyboardOptionsFormCard(focusManager)
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = COUITheme.textStyles.footnote1,
        color = COUITheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp)
            .padding(top = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun TitledFormSection(focusManager: FocusManager) {
    var name by remember { mutableStateOf("") }
    var templateId by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var uid by remember { mutableStateOf("0") }

    SectionHeading(str("Titled form rows"))
    Card(
        cornerRadius = CardDefaults.GroupCornerRadius,
        weight = CardDefaults.GroupWeight,
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
            .fillMaxWidth(),
    ) {
        Column {
            TextField(
                value = name,
                onValueChange = { name = it },
                title = str("Name"),
                label = "—",
                backgroundMode = TextFieldMode.None,
                insideMargin = CardFormPadding,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            TextField(
                value = templateId,
                onValueChange = { templateId = it },
                title = str("Template ID"),
                label = "—",
                backgroundMode = TextFieldMode.None,
                insideMargin = CardFormPadding,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            TextField(
                value = description,
                onValueChange = { description = it },
                title = str("Description"),
                label = "—",
                backgroundMode = TextFieldMode.None,
                insideMargin = CardFormPadding,
                minLines = 1,
                maxLines = 3,
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            TextField(
                value = uid,
                onValueChange = { uid = it },
                title = str("UID"),
                label = "—",
                backgroundMode = TextFieldMode.None,
                insideMargin = CardFormPadding,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            )
        }
    }
}

@Composable
private fun ContactNameFormCard() {
    var expanded by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var familyName by remember { mutableStateOf("") }
    var givenName by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }

    fun toggleExpanded() {
        if (expanded) {
            fullName = listOf(familyName, givenName, nickname)
                .filter { it.isNotBlank() }
                .joinToString(" ")
        } else if (fullName.isNotBlank() && familyName.isBlank() && givenName.isBlank()) {
            givenName = fullName
        }
        expanded = !expanded
    }

    SectionHeading(str("Expandable contact form"))
    Card(
        cornerRadius = CardDefaults.GroupCornerRadius,
        weight = CardDefaults.GroupWeight,
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
            .fillMaxWidth(),
    ) {
        Column {
            TextField(
                value = if (expanded) familyName else fullName,
                onValueChange = { if (expanded) familyName = it else fullName = it },
                label = str(if (expanded) "Family name" else "Name"),
                backgroundMode = TextFieldMode.None,
                insideMargin = CardFormPadding,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                leadingIcon = {
                    Icon(
                        imageVector = COUIIcons.ContactsBook,
                        contentDescription = null,
                        tint = COUITheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(start = 16.dp, end = 12.dp)
                            .size(24.dp),
                    )
                },
                trailingIcon = {
                    ExpandChevronButton(
                        expanded = expanded,
                        tint = COUITheme.colorScheme.onSurfaceSecondary,
                        contentDescription = str(if (expanded) "Collapse name" else "Expand name"),
                        onClick = ::toggleExpanded,
                    )
                },
            )
            AnimatedVisibility(visible = expanded) {
                Column {
                    HorizontalDivider(Modifier.padding(start = 52.dp, end = 16.dp))
                    TextField(
                        value = givenName,
                        onValueChange = { givenName = it },
                        label = str("Given name"),
                        backgroundMode = TextFieldMode.None,
                        insideMargin = DpSize(52.dp, 12.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )
                    HorizontalDivider(Modifier.padding(start = 52.dp, end = 16.dp))
                    TextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        label = str("Nickname"),
                        backgroundMode = TextFieldMode.None,
                        insideMargin = DpSize(52.dp, 12.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactPhoneFormCard() {
    val mobileLabel = str("Mobile")
    val workLabel = str("Work")
    val homeLabel = str("Home")
    val otherLabel = str("Other")
    val customLabel = str("Custom")
    val presetLabels = remember(mobileLabel, workLabel, homeLabel, otherLabel) {
        listOf(mobileLabel, workLabel, homeLabel, otherLabel)
    }

    var nextId by remember { mutableIntStateOf(1) }
    val rows = remember { mutableStateListOf(PhoneRowState(id = 0, label = mobileLabel, number = "")) }
    val focusRequesters = remember { mutableMapOf<Int, FocusRequester>() }
    var menuRowId by remember { mutableStateOf<Int?>(null) }
    var customDialogRowId by remember { mutableStateOf<Int?>(null) }
    var customDraft by remember { mutableStateOf("") }

    fun updateNumber(rowId: Int, nextNumber: String) {
        val index = rows.indexOfFirst { it.id == rowId }
        if (index < 0) return
        rows[index] = rows[index].copy(number = nextNumber)
        if (nextNumber.isNotEmpty() && rows.none { it.number.isEmpty() } && rows.size < 4) {
            val nextLabel = presetLabels[rows.size % presetLabels.size]
            rows.add(PhoneRowState(id = nextId++, label = nextLabel, number = ""))
        } else if (nextNumber.isEmpty() && rows.count { it.number.isEmpty() } > 1) {
            val extraEmpty = rows.indexOfLast { it.number.isEmpty() && it.id != rowId }
            if (extraEmpty >= 0) {
                val removed = rows.removeAt(extraEmpty)
                focusRequesters.remove(removed.id)
            }
        }
    }

    fun deleteOrClear(rowId: Int) {
        val index = rows.indexOfFirst { it.id == rowId }
        if (index < 0) return
        if (rows.size == 1) {
            rows[0] = rows[0].copy(number = "")
        } else {
            if (menuRowId == rowId) menuRowId = null
            val removed = rows.removeAt(index)
            focusRequesters.remove(removed.id)
        }
    }

    SectionHeading(str("Prefix selector & dynamic rows"))
    Card(
        cornerRadius = CardDefaults.GroupCornerRadius,
        weight = CardDefaults.GroupWeight,
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
            .fillMaxWidth(),
    ) {
        Column {
            rows.forEachIndexed { index, row ->
                key(row.id) {
                    val requester = remember(row.id) { focusRequesters.getOrPut(row.id) { FocusRequester() } }
                    val menuExpanded = menuRowId == row.id
                    if (index > 0) {
                        HorizontalDivider(Modifier.padding(start = 52.dp, end = 16.dp))
                    }
                    TextField(
                        modifier = Modifier.focusRequester(requester),
                        value = row.number,
                        onValueChange = { updateNumber(row.id, it) },
                        label = str("Phone number"),
                        backgroundMode = TextFieldMode.None,
                        insideMargin = DpSize(16.dp, 8.dp),
                        singleLine = true,
                        showClearButton = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Next,
                        ),
                        leadingIcon = {
                            if (index == 0) {
                                Icon(
                                    imageVector = COUIIcons.Phone,
                                    contentDescription = null,
                                    tint = COUITheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .padding(start = 16.dp)
                                        .size(24.dp),
                                )
                            } else {
                                Spacer(Modifier.width(40.dp))
                            }
                        },
                        prefix = {
                            Box {
                                TextFieldSelector(
                                    text = row.label,
                                    expanded = menuExpanded,
                                    onClick = { menuRowId = row.id },
                                )
                                val isCustom = row.label !in presetLabels
                                val options = presetLabels + listOf(if (isCustom) row.label else customLabel)
                                val selectedIdx = if (isCustom) {
                                    presetLabels.size
                                } else {
                                    presetLabels.indexOf(row.label)
                                }
                                OverlayListPopup(
                                    show = menuExpanded,
                                    alignment = PopupPositionProvider.Align.Start,
                                    onDismissRequest = { if (menuRowId == row.id) menuRowId = null },
                                ) {
                                    val dismiss = LocalDismissState.current
                                    ListPopupColumn {
                                        options.forEachIndexed { optionIndex, optionText ->
                                            DropdownImpl(
                                                text = optionText,
                                                optionSize = options.size,
                                                isSelected = optionIndex == selectedIdx,
                                                index = optionIndex,
                                                onSelectedIndexChange = { picked ->
                                                    dismiss?.invoke()
                                                    menuRowId = null
                                                    if (picked == presetLabels.size) {
                                                        customDraft = if (isCustom) row.label else ""
                                                        customDialogRowId = row.id
                                                    } else {
                                                        val target = rows.indexOfFirst { it.id == row.id }
                                                        if (target >= 0) {
                                                            rows[target] = rows[target].copy(label = presetLabels[picked])
                                                        }
                                                        requester.requestFocus()
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        trailingIcon = if (row.number.isNotEmpty() && rows.size > 1) {
                            {
                                Text(
                                    text = str("Delete"),
                                    style = COUITheme.textStyles.body2,
                                    color = COUITheme.colorScheme.error,
                                    modifier = Modifier
                                        .clickable { deleteOrClear(row.id) }
                                        .padding(end = 16.dp, start = 8.dp),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    val editingRowId = customDialogRowId
    OverlayDialog(
        show = editingRowId != null,
        title = str("Custom label"),
        onDismissRequest = { customDialogRowId = null },
    ) {
        val dismiss = LocalDismissState.current
        Column(modifier = Modifier.fillMaxWidth()) {
            TextField(
                value = customDraft,
                onValueChange = { customDraft = it },
                label = str("Label name"),
                singleLine = true,
                showClearButton = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            )
            DialogButtonBar(
                negative = DialogButtonBarAction(
                    text = str("Cancel"),
                    onClick = {
                        customDialogRowId = null
                        dismiss?.invoke()
                    },
                ),
                positive = DialogButtonBarAction(
                    text = str("OK"),
                    enabled = customDraft.trim().isNotEmpty(),
                    onClick = {
                        val trimmed = customDraft.trim()
                        if (trimmed.isNotEmpty() && editingRowId != null) {
                            val idx = rows.indexOfFirst { it.id == editingRowId }
                            if (idx >= 0) rows[idx] = rows[idx].copy(label = trimmed)
                        }
                        customDialogRowId = null
                        dismiss?.invoke()
                    },
                ),
            )
        }
    }
}

@Composable
private fun ExtraFormRowsCard() {
    var location by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    SectionHeading(str("Leading & trailing slot variants"))
    Card(
        cornerRadius = CardDefaults.GroupCornerRadius,
        weight = CardDefaults.GroupWeight,
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
            .fillMaxWidth(),
    ) {
        Column {
            TextField(
                value = location,
                onValueChange = { location = it },
                label = str("Location"),
                backgroundMode = TextFieldMode.None,
                insideMargin = CardFormPadding,
                singleLine = true,
                trailingIcon = {
                    Icon(
                        imageVector = COUIIcons.Location,
                        contentDescription = null,
                        tint = COUITheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .size(24.dp),
                    )
                },
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            TextField(
                value = note,
                onValueChange = { note = it },
                label = str("Notes"),
                backgroundMode = TextFieldMode.None,
                insideMargin = CardFormPadding,
                maxLines = 5,
                leadingIcon = {
                    Icon(
                        imageVector = COUIIcons.Notes,
                        contentDescription = null,
                        tint = COUITheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(start = 16.dp, end = 12.dp)
                            .size(24.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun KeyboardOptionsFormCard(focusManager: FocusManager) {
    val keyboardTypeRequester = remember { FocusRequester() }
    val imeActionRequester = remember { FocusRequester() }
    val capitalizationRequester = remember { FocusRequester() }

    var keyboardTypeValue by remember { mutableStateOf("") }
    var imeActionValue by remember { mutableStateOf("") }
    var capitalizationValue by remember { mutableStateOf("") }

    var keyboardTypeIndex by remember { mutableIntStateOf(0) }
    var imeActionIndex by remember { mutableIntStateOf(2) }
    var capitalizationIndex by remember { mutableIntStateOf(3) }

    var keyboardTypeMenuOpen by remember { mutableStateOf(false) }
    var imeActionMenuOpen by remember { mutableStateOf(false) }
    var capitalizationMenuOpen by remember { mutableStateOf(false) }

    var keyboardTypeFocusTick by remember { mutableIntStateOf(0) }
    var imeActionFocusTick by remember { mutableIntStateOf(0) }
    var capitalizationFocusTick by remember { mutableIntStateOf(0) }
    var triggeredImeAction by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(keyboardTypeFocusTick) {
        if (keyboardTypeFocusTick > 0) {
            focusManager.clearFocus()
            withFrameNanos {}
            keyboardTypeRequester.requestFocus()
        }
    }
    LaunchedEffect(imeActionFocusTick) {
        if (imeActionFocusTick > 0) {
            focusManager.clearFocus()
            withFrameNanos {}
            imeActionRequester.requestFocus()
        }
    }
    LaunchedEffect(capitalizationFocusTick) {
        if (capitalizationFocusTick > 0) {
            focusManager.clearFocus()
            withFrameNanos {}
            capitalizationRequester.requestFocus()
        }
    }

    val selectedType = DemoKeyboardTypes[keyboardTypeIndex]
    val selectedAction = DemoImeActions[imeActionIndex]
    val selectedCapitalization = DemoCapitalizations[capitalizationIndex]

    SectionHeading(
        triggeredImeAction?.let { str("Keyboard options (last IME: {})", it) }
            ?: str("Keyboard options"),
    )
    Card(
        cornerRadius = CardDefaults.GroupCornerRadius,
        weight = CardDefaults.GroupWeight,
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
            .fillMaxWidth(),
    ) {
        Column {
            TextField(
                modifier = Modifier.focusRequester(keyboardTypeRequester),
                value = keyboardTypeValue,
                onValueChange = { keyboardTypeValue = it },
                label = str("KeyboardType"),
                backgroundMode = TextFieldMode.None,
                insideMargin = CardFormPadding,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = selectedType.second,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                prefix = {
                    SelectorDropdown(
                        text = str(selectedType.first),
                        expanded = keyboardTypeMenuOpen,
                        onOpen = { keyboardTypeMenuOpen = true },
                        onDismiss = { keyboardTypeMenuOpen = false },
                        options = DemoKeyboardTypes.map { str(it.first) },
                        selectedIndex = keyboardTypeIndex,
                        onSelect = { index ->
                            keyboardTypeIndex = index
                            keyboardTypeMenuOpen = false
                            keyboardTypeFocusTick++
                        },
                    )
                },
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            TextField(
                modifier = Modifier.focusRequester(imeActionRequester),
                value = imeActionValue,
                onValueChange = { imeActionValue = it },
                label = str("ImeAction"),
                backgroundMode = TextFieldMode.None,
                insideMargin = CardFormPadding,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = selectedAction.second),
                keyboardActions = KeyboardActions(
                    onDone = {
                        triggeredImeAction = "Done"
                        focusManager.clearFocus()
                    },
                    onGo = {
                        triggeredImeAction = "Go"
                        focusManager.clearFocus()
                    },
                    onSearch = {
                        triggeredImeAction = "Search"
                        focusManager.clearFocus()
                    },
                    onSend = {
                        triggeredImeAction = "Send"
                        focusManager.clearFocus()
                    },
                    onNext = { triggeredImeAction = "Next" },
                    onPrevious = { triggeredImeAction = "Previous" },
                ),
                prefix = {
                    SelectorDropdown(
                        text = str(selectedAction.first),
                        expanded = imeActionMenuOpen,
                        onOpen = { imeActionMenuOpen = true },
                        onDismiss = { imeActionMenuOpen = false },
                        options = DemoImeActions.map { str(it.first) },
                        selectedIndex = imeActionIndex,
                        onSelect = { index ->
                            imeActionIndex = index
                            imeActionMenuOpen = false
                            imeActionFocusTick++
                        },
                    )
                },
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            TextField(
                modifier = Modifier.focusRequester(capitalizationRequester),
                value = capitalizationValue,
                onValueChange = { capitalizationValue = it },
                label = str("Capitalization"),
                backgroundMode = TextFieldMode.None,
                insideMargin = CardFormPadding,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = selectedCapitalization.second,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                prefix = {
                    SelectorDropdown(
                        text = str(selectedCapitalization.first),
                        expanded = capitalizationMenuOpen,
                        onOpen = { capitalizationMenuOpen = true },
                        onDismiss = { capitalizationMenuOpen = false },
                        options = DemoCapitalizations.map { str(it.first) },
                        selectedIndex = capitalizationIndex,
                        onSelect = { index ->
                            capitalizationIndex = index
                            capitalizationMenuOpen = false
                            capitalizationFocusTick++
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun SelectorDropdown(
    text: String,
    expanded: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Box {
        TextFieldSelector(
            text = text,
            expanded = expanded,
            onClick = onOpen,
        )
        OverlayListPopup(
            show = expanded,
            alignment = PopupPositionProvider.Align.Start,
            onDismissRequest = onDismiss,
        ) {
            val dismiss = LocalDismissState.current
            ListPopupColumn {
                options.forEachIndexed { index, label ->
                    DropdownImpl(
                        text = label,
                        optionSize = options.size,
                        isSelected = index == selectedIndex,
                        index = index,
                        onSelectedIndexChange = { picked ->
                            dismiss?.invoke()
                            onSelect(picked)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandChevronButton(
    expanded: Boolean,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(350, easing = ExpandChevronEasing),
        label = "contactNameExpandChevron",
    )
    Box(
        modifier = Modifier
            .padding(end = 14.dp)
            .size(width = 28.dp, height = 44.dp)
            .clip(CircleShape)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(16.dp, 24.dp)) {
            val sx = size.width / 16f
            val sy = size.height / 24f
            val leftY = lerp(8.5f, 15.54f, progress) * sy
            val midY = lerp(15.03f, 9.0f, progress) * sy
            val rightY = lerp(8.5f, 15.54f, progress) * sy
            val path = Path().apply {
                moveTo(2.47f * sx, leftY)
                lineTo(9.0f * sx, midY)
                lineTo(15.53f * sx, rightY)
            }
            drawPath(
                path = path,
                color = tint,
                style = Stroke(
                    width = 1.6f * sx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}
