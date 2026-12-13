/*
 * Copyright (C) 2026 The N's lab Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.nlab.reminder.apps.spike.issue950

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.designsystem.compose.component.PlaneatTextField
import com.nlab.reminder.core.designsystem.compose.theme.PlaneatTheme

private const val NOTE_HINT = "Add note"

/**
 * One row of the spike list: title and note, rendered per [Spike950State.rendering].
 * - `Field`: always [PlaneatTextField].
 * - `Swap`: [BasicText] until tapped; the tap turns both fields of the row into [PlaneatTextField]s,
 *   focuses the tapped one with the cursor at the tapped character, and the row goes back to
 *   [BasicText] when the focus leaves it.
 *
 * Paddings and text styles follow `layout_schedule_adapter_item_content.xml`.
 *
 * @author Thalys
 */
@Composable
internal fun Spike950Row(
    row: Spike950RowState,
    state: Spike950State,
    modifier: Modifier = Modifier,
) {
    val titleFocusRequester = remember { FocusRequester() }
    val noteFocusRequester = remember { FocusRequester() }
    val titleLayout = remember { TextLayoutHolder() }
    val noteLayout = remember { TextLayoutHolder() }
    var rowHadFocus by remember { mutableStateOf(false) }
    var pendingFocus by remember { mutableStateOf<Spike950Field?>(null) }

    val showFields = state.rendering == Spike950Rendering.FIELD || row.editing
    val titleStyle = PlaneatTheme.typography.bodyLarge.copy(color = PlaneatTheme.colors.content1)
    val noteStyle = PlaneatTheme.typography.bodyMedium.copy(color = PlaneatTheme.colors.content2)
    val noteHintStyle = PlaneatTheme.typography.bodyMedium.copy(color = PlaneatTheme.colors.content2Hint)

    LaunchedEffect(pendingFocus) {
        val target = pendingFocus ?: return@LaunchedEffect
        if (row.editing) {
            when (target) {
                Spike950Field.TITLE -> titleFocusRequester.requestFocus()
                Spike950Field.NOTE -> noteFocusRequester.requestFocus()
            }
        }
        pendingFocus = null
    }

    fun swapToFields(field: Spike950Field, tapPosition: Offset) {
        if (state.draggingRowId != null) return
        when (field) {
            Spike950Field.TITLE -> {
                row.title = row.title.copy(
                    selection = TextRange(titleLayout.offsetAt(tapPosition, maxOffset = row.title.text.length))
                )
            }

            Spike950Field.NOTE -> {
                row.note = row.note.copy(
                    selection = TextRange(noteLayout.offsetAt(tapPosition, maxOffset = row.note.text.length))
                )
            }
        }
        row.editing = true
        pendingFocus = field
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PlaneatTheme.colors.bg1)
            .onFocusChanged { focusState ->
                val hasFocus = focusState.hasFocus
                if (hasFocus.not() && rowHadFocus) {
                    row.editing = false
                }
                rowHadFocus = hasFocus
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 57.dp, top = 14.dp, end = 20.dp, bottom = 15.dp)
        ) {
            if (showFields) {
                PlaneatTextField(
                    value = row.title,
                    onValueChange = { newValue ->
                        // Title takes no line break (the View title uses a raw TYPE_CLASS_TEXT input type).
                        // A line break typed anyway moves the focus to the note, like IME action Next.
                        if (newValue.text.contains('\n')) {
                            row.title = newValue.withoutLineBreaks()
                            noteFocusRequester.requestFocus()
                        } else {
                            row.title = newValue
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(titleFocusRequester)
                        .onFocusChanged { focusState ->
                            state.onFieldFocusChanged(
                                rowId = row.id,
                                field = Spike950Field.TITLE,
                                isFocused = focusState.isFocused
                            )
                        },
                    textStyle = titleStyle,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { noteFocusRequester.requestFocus() }),
                )
                PlaneatTextField(
                    value = row.note,
                    onValueChange = { newValue -> row.note = newValue },
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .fillMaxWidth()
                        .focusRequester(noteFocusRequester)
                        .onFocusChanged { focusState ->
                            state.onFieldFocusChanged(
                                rowId = row.id,
                                field = Spike950Field.NOTE,
                                isFocused = focusState.isFocused
                            )
                        },
                    textStyle = noteStyle,
                    decorationBox = { innerTextField ->
                        Box {
                            if (row.note.text.isEmpty()) {
                                BasicText(text = NOTE_HINT, style = noteHintStyle)
                            }
                            innerTextField()
                        }
                    },
                )
            } else {
                Spike950SwapText(
                    text = row.title.text,
                    style = titleStyle,
                    layoutHolder = titleLayout,
                    isDragActive = { state.draggingRowId != null },
                    onTap = { position -> swapToFields(field = Spike950Field.TITLE, tapPosition = position) },
                )
                Spike950SwapText(
                    text = row.note.text.ifEmpty { NOTE_HINT },
                    style = if (row.note.text.isEmpty()) noteHintStyle else noteStyle,
                    layoutHolder = noteLayout,
                    isDragActive = { state.draggingRowId != null },
                    onTap = { position -> swapToFields(field = Spike950Field.NOTE, tapPosition = position) },
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .padding(start = 57.dp)
                .fillMaxWidth()
                .height(0.5.dp)
                .background(PlaneatTheme.colors.bgLine1)
        )
    }
}

/** Swap rendering: plain text that reports the tap position, so the cursor can land where tapped. */
@Composable
private fun Spike950SwapText(
    text: String,
    style: TextStyle,
    layoutHolder: TextLayoutHolder,
    isDragActive: () -> Boolean,
    onTap: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The pointer input block outlives recompositions (for example after Reset data), so it reads the latest lambdas.
    val currentIsDragActive by rememberUpdatedState(isDragActive)
    val currentOnTap by rememberUpdatedState(onTap)
    BasicText(
        text = text,
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectSwapTap(
                    isDragActive = { currentIsDragActive() },
                    onTap = { position -> currentOnTap(position) }
                )
            },
        style = style,
        onTextLayout = { layoutResult -> layoutHolder.value = layoutResult },
    )
}

/**
 * A tap that ends before the long-press timeout. The down is not consumed, so the row's long-press
 * detector still sees it; a long press, or a release while a drag is active, is not a tap.
 */
private suspend fun PointerInputScope.detectSwapTap(
    isDragActive: () -> Boolean,
    onTap: (Offset) -> Unit,
) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            waitForUpOrCancellation()
        }
        if (up != null && isDragActive().not()) {
            up.consume()
            onTap(up.position)
        }
    }
}

/** Holds the last text layout without making it snapshot state, so a layout pass causes no recomposition. */
private class TextLayoutHolder {
    var value: TextLayoutResult? = null

    fun offsetAt(position: Offset, maxOffset: Int): Int {
        val offset = value?.getOffsetForPosition(position) ?: maxOffset
        return offset.coerceIn(minimumValue = 0, maximumValue = maxOffset)
    }
}

private fun TextFieldValue.withoutLineBreaks(): TextFieldValue {
    val newText = text.replace("\n", "")
    val removedCount = text.length - newText.length
    val cursor = (selection.end - removedCount).coerceIn(minimumValue = 0, maximumValue = newText.length)
    return TextFieldValue(text = newText, selection = TextRange(cursor))
}
