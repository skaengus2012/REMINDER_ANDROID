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

package com.nlab.reminder.core.component.schedulelist.ui.content.compose

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.androidx.compose.ui.tooling.preview.ComponentPreviews
import com.nlab.reminder.core.component.schedulelist.R
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListContentConditions
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListContentTone
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentInteractionOf
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentLineTop
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentNoteVisible
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentTitleBox
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentTitleEndPadding
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentTonesOf
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.designsystem.theme.DimenIds
import com.nlab.reminder.core.designsystem.theme.DrawableIds
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme
import com.nlab.reminder.core.translation.StringIds
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The schedule (Content) row of the Compose list, in its static state (#954).
 *
 * Mirrors `layout_schedule_adapter_item_content.xml`: the complete button ends at `schedule_data_start` (57 dp), the
 * title, note and detail start there, and a 0.5 dp line sits 15 dp below the last text. Colours map from the View's
 * attributes as listed in `docs/spec/issue954/plan.md` (D12): `bg_2` → `bg2`, `bg_line_1` → `bgLine1`, `content_1/2/3`
 * → `content1/2/3`, `content_2_hint` → `content2Hint`, `point_1/2/3` → `point1/2/3`.
 *
 * Not here yet: selection mode (#955), drag (#956), swipe (#960), editing and focus (#961, #962) and the link card
 * (#966).
 *
 * @param detailText the styled detail line (#964); empty while [detailVisible] is false.
 * @param titleFirstLineHeight the height in pixels of one line of title text, to centre the first line on the
 * complete button.
 * @param completionPending the shown completion is not saved yet (#965); swipe cannot start meanwhile (#822).
 * @param onCompletionToggle called with the new completion when the complete button is tapped (#965); the caller
 * throttles it.
 * @param resources strings and dimensions read once for the list, see [rememberScheduleListContentRowResources].
 *
 * @author Thalys
 */
@Composable
internal fun ScheduleListContentRow(
    title: String,
    note: String?,
    detailText: AnnotatedString,
    detailVisible: Boolean,
    isLineVisible: Boolean,
    completionChecked: Boolean,
    selectionMode: Boolean,
    theme: ScheduleListTheme,
    titleFirstLineHeight: Int,
    completionPending: Boolean,
    onCompletionToggle: (Boolean) -> Unit,
    resources: ScheduleListContentRowResources,
    modifier: Modifier = Modifier,
) {
    // TODO #961: focus of the row's fields. Until then the row is never focused and nothing can be edited.
    val rowFocused = false
    val editingAvailable = false

    val interaction = remember(selectionMode, completionPending) {
        scheduleListContentInteractionOf(
            ScheduleListContentConditions(selectionMode = selectionMode, completionPending = completionPending)
        )
    }
    val tones = scheduleListContentTonesOf(completionChecked)
    val noteVisible = scheduleListContentNoteVisible(note = note, rowFocused = rowFocused)
    // Disabled, not only read-only, until #961: otherwise a long press would select text and show the copy toolbar
    // on a row that is meant to be static. The look does not change, because the colours come from the text style.
    val fieldsEnabled = editingAvailable && interaction.fieldsEnabled
    val textEndPadding = scheduleListContentTitleEndPadding(
        infoVisible = rowFocused,
        infoButtonSize = resources.buttonSize.value,
        goneMargin = resources.horizontalPaddingMedium.value
    ).dp
    val lineColor = PlaneatTheme.colors.bgLine1

    Layout(
        modifier = modifier
            .testTag("layout_content")
            .background(PlaneatTheme.colors.bg2),
        content = {
            CompleteButton(
                checked = completionChecked,
                enabled = interaction.completeButtonEnabled,
                theme = theme,
                onToggle = onCompletionToggle,
                label = resources.completeToggleLabel,
                resources = resources,
                modifier = Modifier.layoutId(ContentRowSlot.Complete)
            )
            ContentTextField(
                text = title,
                style = PlaneatTheme.typography.bodyLarge,
                color = tones.title.color(),
                readOnly = rowFocused.not(),
                enabled = fieldsEnabled,
                canFocus = fieldsEnabled,
                modifier = Modifier
                    .layoutId(ContentRowSlot.Title)
                    .testTag("edittext_title")
            )
            if (noteVisible) {
                ContentTextField(
                    text = note.orEmpty(),
                    style = PlaneatTheme.typography.bodyMedium,
                    color = tones.note.color(),
                    readOnly = rowFocused.not(),
                    enabled = fieldsEnabled,
                    canFocus = fieldsEnabled,
                    hint = resources.addNoteHint,
                    hintColor = tones.noteHint.color(),
                    modifier = Modifier
                        .layoutId(ContentRowSlot.Note)
                        .testTag("edittext_note")
                )
            }
            if (detailVisible) {
                ScheduleDetailField(
                    text = detailText,
                    color = tones.detail.color(),
                    enabled = fieldsEnabled,
                    canFocus = fieldsEnabled,
                    modifier = Modifier
                        .layoutId(ContentRowSlot.Detail)
                        .testTag("edittext_detail")
                )
            }
            if (rowFocused) {
                InfoIcon(
                    theme = theme,
                    label = resources.infoLabel,
                    size = resources.buttonSize,
                    modifier = Modifier.layoutId(ContentRowSlot.Info)
                )
            }
            Box(
                modifier = Modifier
                    .layoutId(ContentRowSlot.Line)
                    .testTag("view_line")
                    .drawBehind { if (isLineVisible) drawRect(lineColor) }
            )
        }
    ) { measurables, constraints ->
        val buttonSizePx = resources.buttonSize.roundToPx()
        val dataStartPx = DataStart.roundToPx()
        val textWidth = (constraints.maxWidth - dataStartPx - textEndPadding.roundToPx()).coerceAtLeast(0)
        val textConstraints = Constraints(minWidth = textWidth, maxWidth = textWidth)
        fun measure(id: ContentRowSlot, measureConstraints: Constraints): Placeable? =
            measurables.firstOrNull { it.layoutId == id }?.measure(measureConstraints)

        val complete = measure(ContentRowSlot.Complete, Constraints.fixed(buttonSizePx, buttonSizePx))
        val info = measure(ContentRowSlot.Info, Constraints.fixed(buttonSizePx, buttonSizePx))
        val titleField = measure(ContentRowSlot.Title, textConstraints)
        val noteField = measure(ContentRowSlot.Note, textConstraints)
        val detail = measure(ContentRowSlot.Detail, textConstraints)

        val gap = TextGap.toPx()
        val titleBox = scheduleListContentTitleBox(
            centerY = buttonSizePx / 2f,
            minHeight = resources.titleMinHeight.toPx(),
            textHeight = titleField?.height?.toFloat() ?: 0f,
            firstLineHeight = titleFirstLineHeight.toFloat()
        )
        var bottom = titleBox.top + titleBox.height
        val noteTop = noteField?.let { placeable -> (bottom + gap).also { bottom = it + placeable.height } }
        val detailTop = detail?.let { placeable -> (bottom + gap).also { bottom = it + placeable.height } }
        val lineTop = scheduleListContentLineTop(
            minTop = buttonSizePx.toFloat(),
            lastTextBottom = bottom,
            margin = LineMargin.toPx()
        ).roundToInt()
        val lineHeight = max(1, LineThickness.roundToPx())
        val line = measure(
            ContentRowSlot.Line,
            Constraints.fixed((constraints.maxWidth - dataStartPx).coerceAtLeast(0), lineHeight)
        )
        val height = (lineTop + lineHeight).coerceIn(constraints.minHeight, constraints.maxHeight)

        layout(constraints.maxWidth, height) {
            complete?.placeRelative(x = dataStartPx - buttonSizePx, y = 0)
            info?.placeRelative(x = constraints.maxWidth - buttonSizePx, y = 0)
            titleField?.placeRelative(x = dataStartPx, y = titleBox.textTop.roundToInt())
            if (noteField != null && noteTop != null) noteField.placeRelative(x = dataStartPx, y = noteTop.roundToInt())
            if (detail != null && detailTop != null) detail.placeRelative(x = dataStartPx, y = detailTop.roundToInt())
            line?.placeRelative(x = dataStartPx, y = lineTop)
        }
    }
}

/**
 * The View's `button_complete`: a `schedule_checkbox_touchable_size` target drawing a circle inside its
 * `schedule_checkbox_padding` (`fitXY`): 52 dp and a 22 dp circle in the app, which overrides the library's 50 dp.
 * Unchecked, a `schedule_check_external_dither` `content_3` ring; checked, a ring and a dot (4.5 dp inset) in the
 * theme point colour. No ripple (D24).
 *
 * A tap, or a TalkBack activation, calls [onToggle] with the opposite of [checked] (#965). `toggleable` also gives the
 * checkbox role, the toggle state and the disabled state; the drawing does not read [enabled], so a disabled button
 * looks the same, as in the View.
 */
@Composable
private fun CompleteButton(
    checked: Boolean,
    enabled: Boolean,
    theme: ScheduleListTheme,
    onToggle: (Boolean) -> Unit,
    label: String,
    resources: ScheduleListContentRowResources,
    modifier: Modifier = Modifier,
) {
    val color = if (checked) theme.pointColor() else PlaneatTheme.colors.content3
    Box(
        modifier = modifier
            .size(resources.buttonSize)
            .testTag("button_complete")
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = null,
                indication = null,
                onValueChange = onToggle
            )
            .semantics { contentDescription = label }
            .drawWithCache {
                // Built when the size or the read values change, not on every draw.
                val strokeWidth = resources.checkStrokeWidth.toPx()
                val checkSize = resources.buttonSize.toPx() - resources.checkPadding.toPx() * 2
                val stroke = Stroke(width = strokeWidth)
                val ringRadius = checkSize / 2 - strokeWidth / 2
                val dotRadius = checkSize / 2 - CheckDotInset.toPx()
                onDrawBehind {
                    drawCircle(color = color, radius = ringRadius, center = center, style = stroke)
                    if (checked) drawCircle(color = color, radius = dotRadius, center = center)
                }
            }
    )
}

/**
 * The View's `button_info`: shown only while the row is focused (#961), tinted with the theme point colour, and not
 * clickable (D24).
 */
@Composable
private fun InfoIcon(
    theme: ScheduleListTheme,
    label: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(DrawableIds.ic_info),
        contentDescription = null,
        colorFilter = ColorFilter.tint(theme.pointColor()),
        modifier = modifier
            .size(size)
            .testTag("button_info")
            .semantics { contentDescription = label }
            .padding(InfoPadding)
    )
}

/**
 * The detail (timing and tags) field. Kept apart from the title and note so that #962 can replace the editing field
 * (#949 may keep it a View) without changing the row layout.
 *
 * Its value carries the span styles of [text] (#964), which a `TextFieldValue` draws over [color]. Edits would drop
 * them, so #962 may move the styles to a `visualTransformation`.
 */
@Composable
private fun ScheduleDetailField(
    text: AnnotatedString,
    color: Color,
    enabled: Boolean,
    canFocus: Boolean,
    modifier: Modifier = Modifier,
) {
    val value = remember(text) { TextFieldValue(text) }
    BasicTextField(
        value = value,
        onValueChange = {},
        modifier = modifier.focusProperties { this.canFocus = canFocus },
        readOnly = true,
        enabled = enabled,
        // The direction comes from the text, as in the other fields and the View's EditText.
        textStyle = PlaneatTheme.typography.bodySmall.copy(color = color, textDirection = TextDirection.Content),
    )
}

/**
 * A row text field (#950: always a `BasicTextField`, read-only while the row is not focused).
 */
@Composable
private fun ContentTextField(
    text: String,
    style: TextStyle,
    color: Color,
    readOnly: Boolean,
    enabled: Boolean,
    canFocus: Boolean,
    modifier: Modifier = Modifier,
    hint: String? = null,
    hintColor: Color = Color.Unspecified,
) {
    BasicTextField(
        value = text,
        onValueChange = {},
        modifier = modifier.focusProperties { this.canFocus = canFocus },
        readOnly = readOnly,
        enabled = enabled,
        // Paragraph direction from the text, as the View EditText (FIRST_STRONG): Latin or Hangul text stays
        // left-aligned under an RTL layout, and "#home #work " keeps its order.
        textStyle = style.copy(color = color, textDirection = TextDirection.Content),
        decorationBox = { innerTextField ->
            if (hint != null && text.isEmpty()) {
                Box {
                    Text(text = hint, style = style.copy(textDirection = TextDirection.Content), color = hintColor)
                    innerTextField()
                }
            } else {
                innerTextField()
            }
        }
    )
}

@Composable
@ReadOnlyComposable
private fun ScheduleListContentTone.color(): Color = when (this) {
    ScheduleListContentTone.Content1 -> PlaneatTheme.colors.content1
    ScheduleListContentTone.Content2 -> PlaneatTheme.colors.content2
    ScheduleListContentTone.Content2Hint -> PlaneatTheme.colors.content2Hint
    ScheduleListContentTone.Content3 -> PlaneatTheme.colors.content3
}

@Composable
@ReadOnlyComposable
internal fun ScheduleListTheme.pointColor(): Color = when (this) {
    ScheduleListTheme.Point1 -> PlaneatTheme.colors.point1
    ScheduleListTheme.Point2 -> PlaneatTheme.colors.point2
    ScheduleListTheme.Point3 -> PlaneatTheme.colors.point3
}

/**
 * Strings and dimensions of the Content row, read once for the list instead of in every row that scrolls in.
 *
 * @author Thalys
 */
@Immutable
internal class ScheduleListContentRowResources(
    val horizontalPaddingMedium: Dp,
    val buttonSize: Dp,
    val checkPadding: Dp,
    val checkStrokeWidth: Dp,
    val titleMinHeight: Dp,
    val addNoteHint: String,
    val completeToggleLabel: String,
    val infoLabel: String,
)

@Composable
internal fun rememberScheduleListContentRowResources(): ScheduleListContentRowResources {
    val horizontalPaddingMedium = dimensionResource(DimenIds.horizontal_padding_medium)
    // Resources, not constants: the app overrides some of them (schedule_checkbox_touchable_size is 52 dp there).
    val buttonSize = dimensionResource(R.dimen.schedule_checkbox_touchable_size)
    val checkPadding = dimensionResource(R.dimen.schedule_checkbox_padding)
    val checkStrokeWidth = dimensionResource(R.dimen.schedule_check_external_dither)
    val titleMinHeight = dimensionResource(R.dimen.schedule_check_size)
    val addNoteHint = stringResource(StringIds.add_note)
    val completeToggleLabel = stringResource(StringIds.content_description_complete_toggle)
    val infoLabel = stringResource(StringIds.content_description_info)
    return remember(
        horizontalPaddingMedium,
        buttonSize,
        checkPadding,
        checkStrokeWidth,
        titleMinHeight,
        addNoteHint,
        completeToggleLabel,
        infoLabel
    ) {
        ScheduleListContentRowResources(
            horizontalPaddingMedium = horizontalPaddingMedium,
            buttonSize = buttonSize,
            checkPadding = checkPadding,
            checkStrokeWidth = checkStrokeWidth,
            titleMinHeight = titleMinHeight,
            addNoteHint = addNoteHint,
            completeToggleLabel = completeToggleLabel,
            infoLabel = infoLabel,
        )
    }
}

private enum class ContentRowSlot { Complete, Title, Note, Detail, Info, Line }

// From the View layout. Sizes the app overrides are read as resources in rememberScheduleListContentRowResources.
private val DataStart = 57.dp // schedule_data_start
private val CheckDotInset = 4.5.dp
private val InfoPadding = 11.5.dp
private val TextGap = 2.dp
private val LineMargin = 15.dp
private val LineThickness = 0.5.dp

@ComponentPreviews
@Composable
private fun ScheduleListContentRowPreview() {
    PlaneatTheme {
        Column {
            ScheduleListContentRow(
                title = "Title",
                note = null,
                detailText = AnnotatedString(""),
                detailVisible = false,
                isLineVisible = true,
                completionChecked = false,
                selectionMode = false,
                theme = ScheduleListTheme.Point1,
                titleFirstLineHeight = 49,
                completionPending = false,
                onCompletionToggle = {},
                resources = rememberScheduleListContentRowResources()
            )
            ScheduleListContentRow(
                title = "A title long enough to wrap onto a second line in the preview",
                note = "Note",
                detailText = AnnotatedString("12/24 #tag "),
                detailVisible = true,
                isLineVisible = false,
                completionChecked = true,
                selectionMode = false,
                theme = ScheduleListTheme.Point2,
                titleFirstLineHeight = 49,
                completionPending = false,
                onCompletionToggle = {},
                resources = rememberScheduleListContentRowResources()
            )
        }
    }
}
