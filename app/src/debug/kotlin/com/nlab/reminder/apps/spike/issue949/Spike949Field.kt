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

package com.nlab.reminder.apps.spike.issue949

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import com.nlab.reminder.core.designsystem.compose.theme.PlaneatTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** `TAG_SELECTION_ADJUST_DEBOUNCE_MS` of the View field (`ScheduleDetailsEditText.kt:416`). */
private const val TAG_SELECTION_EXPAND_DELAY_MILLIS = 500L

/**
 * One detail field of the #949 spike: `BasicTextField(TextFieldState)` with the tag input transformation, the prefix
 * output transformation, the haptic filter, a tap blocker over the prefix, the Sentinel selection clamp and the 500 ms
 * expansion of the selection to tag bounds. Never merged.
 *
 * The field has no decorator and no padding, so the text layout's coordinates are the field's coordinates, which the
 * tap blocker relies on (R-5).
 *
 * @author Thalys
 */
@Composable
internal fun Spike949Field(
    field: Spike949FieldState,
    state: Spike949State,
    modifier: Modifier = Modifier,
) {
    val colors = PlaneatTheme.colors
    // TagStyleSpan: bold + point_1_sub (TagsStyles.kt:45-53).
    val tagStyle = remember(colors.point1Sub) {
        SpanStyle(color = colors.point1Sub, fontWeight = FontWeight.Bold)
    }
    val inputTransformation = remember(field) { Spike949InputTransformation(host = field) }
    val outputTransformation = when (state.refreshMode) {
        Spike949RefreshMode.READ -> remember(field, tagStyle) {
            Spike949OutputTransformation(
                base = field.base,
                tagStyle = tagStyle,
                tags = { field.tags },
                prefix = { field.prefix },
            )
        }

        Spike949RefreshMode.RECREATE -> {
            val prefix = field.prefix
            val recreated = remember(field, tagStyle, prefix) {
                Spike949OutputTransformation(
                    base = field.base,
                    tagStyle = tagStyle,
                    tags = { field.tags },
                    prefix = { prefix },
                )
            }
            LaunchedEffect(recreated) {
                field.log("output-recreated field=${field.label} prefixLen=${prefix.length}")
            }
            recreated
        }
    }
    val defaultHapticFeedback = LocalHapticFeedback.current
    val hapticFeedback = remember(field, defaultHapticFeedback) {
        Spike949HapticFeedback(delegate = defaultHapticFeedback, field = field, state = state)
    }

    Box(modifier = modifier) {
        CompositionLocalProvider(LocalHapticFeedback provides hapticFeedback) {
            BasicTextField(
                state = field.textFieldState,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focusState -> state.onFieldFocusChanged(field.id, focusState.isFocused) },
                inputTransformation = inputTransformation,
                // BodySmall (12sp) and content2, as layout_schedule_adapter_item_content.xml:160-172.
                textStyle = PlaneatTheme.typography.bodySmall.copy(color = colors.content2),
                // The View's raw TYPE_CLASS_TEXT with actionDone (ContentViewHolder.kt:112): no capitalization and no
                // auto-correct flag. Compose still adds TYPE_TEXT_FLAG_MULTI_LINE for a multi-line field.
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                ),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = Int.MAX_VALUE),
                onTextLayout = { getResult -> field.layoutResult = getResult() },
                cursorBrush = SolidColor(colors.content1),
                outputTransformation = outputTransformation,
            )
        }
        // Drawn after the field, so a down on the prefix reaches the blocker and not the field (FR-7).
        Spike949PrefixTapBlocker(field = field, state = state)
    }

    Spike949SelectionEffects(field = field, state = state)
    Spike949StateLogger(field = field)
}

/**
 * Transparent boxes over the prefix's line rectangles. Compose hit-tests siblings from the top and delivers a down only
 * to the topmost one under the pointer (unless it shares with siblings), so taps, double taps and long presses that
 * start on the prefix never reach the field (`ScheduleDetailsEditText.kt:216-231`).
 */
@Composable
private fun Spike949PrefixTapBlocker(
    field: Spike949FieldState,
    state: Spike949State,
) {
    val layoutResult = field.layoutResult ?: return
    val prefixLength = field.prefix.length
    if (prefixLength == 0) return

    val rects = remember(layoutResult, prefixLength) { prefixLineRects(layoutResult, prefixLength) }
    val density = LocalDensity.current
    rects.forEachIndexed { index, rect ->
        Box(
            modifier = Modifier
                .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                .size(
                    width = with(density) { rect.width.toDp() },
                    height = with(density) { rect.height.toDp() },
                )
                .pointerInput(field, index) {
                    blockGestures { description ->
                        state.onBlockedTap("$description field=${field.label} line=$index")
                    }
                }
        )
    }
}

/** The rectangles covering `[0, prefixLength)` of the transformed text, one per line. */
private fun prefixLineRects(layoutResult: TextLayoutResult, prefixLength: Int): List<Rect> {
    val end = min(prefixLength, layoutResult.layoutInput.text.length)
    if (end <= 0) return emptyList()
    val lastLine = layoutResult.getLineForOffset(end)
    val fullWidth = layoutResult.size.width.toFloat()
    val rects = mutableListOf<Rect>()
    for (line in 0 until lastLine) {
        rects += Rect(
            left = 0f,
            top = layoutResult.getLineTop(line),
            right = fullWidth,
            bottom = layoutResult.getLineBottom(line),
        )
    }
    // When the prefix ends exactly at a line break, `end` is the next line's start and x is 0.
    val endX = layoutResult.getHorizontalPosition(end, usePrimaryDirection = true)
    if (endX > 0f) {
        rects += Rect(
            left = 0f,
            top = layoutResult.getLineTop(lastLine),
            right = endX,
            bottom = layoutResult.getLineBottom(lastLine),
        )
    }
    return rects
}

/** Consumes every pointer change of each gesture that starts here and reports it once on down and once on up. */
private suspend fun PointerInputScope.blockGestures(onBlocked: (String) -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        onBlocked("blocked down at=${down.position.describe()}")
        var upTime = down.uptimeMillis
        while (true) {
            val event = awaitPointerEvent()
            event.changes.forEach { change -> change.consume() }
            if (event.changes.none { change -> change.pressed }) {
                upTime = event.changes.firstOrNull()?.uptimeMillis ?: upTime
                break
            }
        }
        onBlocked("blocked up heldMs=${upTime - down.uptimeMillis}")
    }
}

private fun Offset.describe(): String = "${x.roundToInt()},${y.roundToInt()}"

/**
 * - Sentinel mode: a selection start below `base` is moved to `base` (`ScheduleDetailsEditText.kt:263-268`), which also
 *   covers Select All (`:287-300`). Reversed ranges are read with min and max (#554, `:233-239`). The input
 *   transformation clamps a selection-only edit in the same edit (action `clamp`); this later clamp is the fallback for
 *   selection changes that do not go through it.
 * - `Expand`: 500 ms after the last selection change, a cursor or selection end strictly inside a tag grows to the
 *   tag bounds (`TagSelectionAdjustHelper`); `Guard` skips it while the state has a composition.
 *
 * Both only change the selection, through `TextFieldState.edit`, which skips the input transformation.
 */
@Composable
private fun Spike949SelectionEffects(
    field: Spike949FieldState,
    state: Spike949State,
) {
    LaunchedEffect(field) {
        val textFieldState = field.textFieldState
        snapshotFlow { textFieldState.selection }.collectLatest { newSelection ->
            val base = field.base
            if (base > 0 && newSelection.min < base) {
                val clamped = TextRange(base, max(base, newSelection.max))
                textFieldState.edit { this.selection = clamped }
                field.log("clamp field=${field.label} from=${newSelection.describe()} to=${clamped.describe()}")
                return@collectLatest
            }
            if (state.expandMode == Spike949ExpandMode.OFF) return@collectLatest

            delay(TAG_SELECTION_EXPAND_DELAY_MILLIS)

            val mode = state.expandMode
            if (mode == Spike949ExpandMode.OFF) return@collectLatest
            val composition = textFieldState.composition
            if (mode == Spike949ExpandMode.GUARD && composition != null) {
                field.log("expand-skip field=${field.label} comp=${composition.describe()}")
                return@collectLatest
            }
            val current = textFieldState.selection
            val expanded = Spike949Tags.expansion(field.tags, current.min, current.max) ?: return@collectLatest
            val target = TextRange(expanded.start, expanded.end)
            textFieldState.edit { this.selection = target }
            field.log(
                "expand field=${field.label} from=${current.describe()} to=${target.describe()} " +
                    "comp=${composition?.describe() ?: "none"}"
            )
        }
    }
}

/** One log line per change of text, selection or composition. */
@Composable
private fun Spike949StateLogger(field: Spike949FieldState) {
    LaunchedEffect(field) {
        val textFieldState = field.textFieldState
        snapshotFlow {
            Triple(textFieldState.text.toString(), textFieldState.selection, textFieldState.composition)
        }.collect { (text, selection, composition) ->
            val described = Spike949Tags.describe(
                text = text,
                base = field.base,
                tags = field.tags,
                selectionStart = selection.start,
                selectionEnd = selection.end,
            )
            field.log(
                "state field=${field.label} text=\"$described\" sel=${selection.describe()} " +
                    "comp=${composition?.describe() ?: "none"}"
            )
        }
    }
}
