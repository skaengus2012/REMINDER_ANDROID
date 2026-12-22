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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
<<<<<<< HEAD
import androidx.compose.ui.draw.drawWithContent
||||||| ef567832
=======
import androidx.compose.ui.draw.drawWithCache
>>>>>>> origin/feature/issue966
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.androidx.compose.ui.tooling.preview.ComponentPreviews
import com.nlab.reminder.core.component.schedulelist.R
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListContentConditions
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListContentSelectionGeometry
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListContentTone
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentCompleteVisibleWidth
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentInteractionOf
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentLinkCardWidth
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentLineTop
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentCompleteAlphaOf
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentCompleteShown
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentHandleTop
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentNoteVisible
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentSelectionButtonTop
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentSelectionFraction
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentSelectionAlphaOf
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentSelectionGeometryOf
<<<<<<< HEAD
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentSlotComposed
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentStartClip
||||||| ef567832
=======
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentSelectionShown
>>>>>>> origin/feature/issue966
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
 * Selection mode (#955): the selection button takes the complete button's place, a drag handle ends the row and the
 * texts end 50 dp before the row end at once. Where these sit comes from one selection fraction
<<<<<<< HEAD
 * ([scheduleListContentSelectionGeometryOf]), read only in layout and drawing, so the transition (#957) animates it
 * without recomposing the row. A slot is composed in its mode and, in the other mode, while it still fades out
 * ([scheduleListContentSlotComposed]), hidden from TalkBack while it fades out; input and semantics follow
 * [selectionMode]. The complete button is clipped at the data start while it moves towards the end, as under the
 * View's `view_complete_overlay`.
||||||| ef567832
 * ([scheduleListContentSelectionGeometryOf]), read only in layout and drawing, so #957 animates it without
 * recomposing the row. A slot is composed only while it is visible; input and semantics follow [selectionMode].
=======
 * ([scheduleListContentSelectionGeometryOf]), read in placement and drawing, so #957 animates it without measuring or
 * recomposing the row. A slot is composed while it is visible or the mode is moving towards it (composition reads only
 * that, from [selectionMode] and the fraction); input and semantics follow [selectionMode].
>>>>>>> origin/feature/issue966
 *
 * Link card (#966): [linkCard] is placed 10 dp below the last text, from the data start to the link card end of the
 * selection geometry (at most 500 dp), and the line follows it. Unlike the other selection values, that end is read
 * in measure, because the card width animates in the transition (#957), as the View lays out every frame. The card
 * lays its texts out for the target card width, so they are not measured again every frame (#957).
 *
 * Not here yet: the click of the complete button (#965), the handle drag (#958),
 * drag-to-select (#959), swipe (#960), editing and focus (#961, #962) and detail text styling (#964).
 *
 * @param detailText the detail line as plain text; empty while [detailVisible] is false.
 * @param titleFirstLineHeight the height in pixels of one line of title text, to centre the first line on the
 * complete button.
 * @param rowDragging this row is dragged; its fields are disabled and cannot take focus (#950 C4 rule).
 * @param listDragging a row of the list is dragged.
 * @param isMirror this is the drag mirror (#956); its fields never take input and its selection button takes no
 * press or accessibility action.
 * @param selected the synced selection of this schedule, shown by the selection button.
<<<<<<< HEAD
 * @param selectionFraction 0 (normal) to 1 (selection mode); read only in layout and drawing. The list animates it
 * (#957); without a list it is the target [scheduleListContentSelectionFraction] of [selectionMode].
 * @param onSelectionPress a press on the selection button (#955: flips the selection; #959: drag-to-select).
 * @param linkCard the link card (#966) given the modifier to apply and the card width to lay its texts out for (read
 * in its measure), or null when the schedule has no link.
||||||| ef567832
 * @param selectionFraction 0 (normal) to 1 (selection mode); read only in layout and drawing. Until #957 it is
 * [scheduleListContentSelectionFraction] of [selectionMode].
 * @param onSelectionPress a press on the selection button (#955: flips the selection; #959: drag-to-select).
 * @param linkCard the link card (#966) given the modifier to apply, or null when the schedule has no link.
=======
 * @param selectionFraction 0 (normal) to 1 (selection mode); read in placement and drawing. Until #957 it is
 * [scheduleListContentSelectionFraction] of [selectionMode].
 * @param onSelectionPress a touch press on the selection button (#955: flips the selection; #959: drag-to-select).
 * @param onSelectionClick the selection button's accessibility click (TalkBack's double tap): flips the selection.
 * @param linkCard the link card (#966) given the modifier to apply, or null when the schedule has no link.
>>>>>>> origin/feature/issue966
 *
 * @author Thalys
 */
@Composable
internal fun ScheduleListContentRow(
    title: String,
    note: String?,
    detailText: String,
    detailVisible: Boolean,
    isLineVisible: Boolean,
    completionChecked: Boolean,
    selectionMode: Boolean,
    theme: ScheduleListTheme,
    titleFirstLineHeight: Int,
    modifier: Modifier = Modifier,
    rowDragging: Boolean = false,
    listDragging: Boolean = false,
    isMirror: Boolean = false,
    selected: Boolean = false,
    selectionFraction: () -> Float = { scheduleListContentSelectionFraction(selectionMode) },
    onSelectionPress: () -> Unit = {},
<<<<<<< HEAD
    linkCard: (@Composable (modifier: Modifier, textCardWidth: () -> Int) -> Unit)? = null,
||||||| ef567832
    linkCard: (@Composable (Modifier) -> Unit)? = null,
=======
    onSelectionClick: () -> Unit = {},
    linkCard: (@Composable (Modifier) -> Unit)? = null,
>>>>>>> origin/feature/issue966
) {
    // TODO #961: focus of the row's fields. Until then the row is never focused and nothing can be edited.
    val rowFocused = false
    val editingAvailable = false

    val interaction = remember(selectionMode, rowDragging, listDragging) {
        scheduleListContentInteractionOf(
            ScheduleListContentConditions(
                selectionMode = selectionMode,
                rowDragging = rowDragging,
                listDragging = listDragging || rowDragging
            )
        )
    }
    val tones = scheduleListContentTonesOf(completionChecked)
    val noteVisible = scheduleListContentNoteVisible(note = note, rowFocused = rowFocused)
    // Disabled, not only read-only, until #961: otherwise a long press would select text and show the copy toolbar
    // on a row that is meant to be static. The look does not change, because the colours come from the text style.
    val fieldsEnabled = editingAvailable && interaction.fieldsEnabled && isMirror.not()
    val goneMargin = dimensionResource(DimenIds.horizontal_padding_medium)
    val textEndPadding = scheduleListContentTitleEndPadding(
        infoVisible = rowFocused,
        selectionMode = selectionMode,
        infoButtonSize = ButtonSize.value,
        selectionEndPadding = ButtonSize.value,
        goneMargin = goneMargin.value
    ).dp
    val lineColor = PlaneatTheme.colors.bgLine1
    val currentSelectionFraction by rememberUpdatedState(selectionFraction)
    // Read only in placement, so a moving fraction (#957) places again without measuring or composing again.
    // Positions are in pixels from the rounded sizes the row already uses, so fraction 0 and 1 land on the same pixels
    // as the button and text starts; alphas do not depend on the unit.
    val geometryAt: Density.(fraction: Float) -> ScheduleListContentSelectionGeometry = remember(goneMargin) {
        { fraction ->
            scheduleListContentSelectionGeometryOf(
                fraction = fraction,
                buttonSize = ButtonSize.roundToPx().toFloat(),
                dataStart = DataStart.roundToPx().toFloat(),
                completeShift = CompleteShift.toPx(),
                linkCardEndPadding = goneMargin.toPx(),
                selectionLinkCardEndPadding = ButtonSize.roundToPx().toFloat()
            )
        }
    }
<<<<<<< HEAD
    val geometry: Density.() -> ScheduleListContentSelectionGeometry = remember(geometryAt) {
        { geometryAt(currentSelectionFraction()) }
    }
    val density = LocalDensity.current
    val completeVisible by remember(geometry, density) { derivedStateOf { density.geometry().completeAlpha > 0f } }
    val selectionVisible by remember(geometry, density) { derivedStateOf { density.geometry().selectionAlpha > 0f } }
    val handleVisible by remember(geometry, density) { derivedStateOf { density.geometry().handleAlpha > 0f } }
    // Composed from the mode change itself, and only the fading side is read, so the transition (#957) composes the
    // row again only when that side has faded out.
    val completeShown = scheduleListContentSlotComposed(inMode = selectionMode.not(), visible = { completeVisible })
    val selectionShown = scheduleListContentSlotComposed(inMode = selectionMode, visible = { selectionVisible })
    val handleShown = scheduleListContentSlotComposed(inMode = selectionMode, visible = { handleVisible })
    // The target card width, known only in measure: written there just before the card is measured, and read in the
    // card's measure. The lambda changes with the selection mode, so the card is measured again on the change itself;
    // a row width change also changes the card's own constraints, except mid-transition while the card is capped.
    val linkCardTarget = remember { LinkCardTargetWidth() }
    val linkCardTextCardWidth: () -> Int = remember(selectionMode) { { linkCardTarget.width } }
||||||| ef567832
    val density = LocalDensity.current
    val completeShown by remember(geometry, density) { derivedStateOf { density.geometry().completeAlpha > 0f } }
    val selectionShown by remember(geometry, density) { derivedStateOf { density.geometry().selectionAlpha > 0f } }
    val handleShown by remember(geometry, density) { derivedStateOf { density.geometry().handleAlpha > 0f } }
=======
    // Composition reads only whether a slot is shown, from the target mode and the fraction, so a transition composes
    // the slots in the pass that changes the mode and the fraction itself changes nothing here.
    val currentSelectionMode by rememberUpdatedState(selectionMode)
    val completeShown by remember {
        derivedStateOf { scheduleListContentCompleteShown(currentSelectionMode, currentSelectionFraction()) }
    }
    val selectionShown by remember {
        derivedStateOf { scheduleListContentSelectionShown(currentSelectionMode, currentSelectionFraction()) }
    }
>>>>>>> origin/feature/issue966

    Layout(
        modifier = modifier
            .testTag("layout_content")
            // As the View's ConstraintLayout, so selection elements outside the row (#957) are never drawn.
            .clipToBounds()
            .background(PlaneatTheme.colors.bg2),
        content = {
            if (completeShown) {
                CompleteButton(
                    checked = completionChecked,
                    enabled = interaction.completeButtonEnabled && isMirror.not(),
                    theme = theme,
                    modifier = Modifier
                        .layoutId(ContentRowSlot.Complete)
<<<<<<< HEAD
                        // In selection mode it only fades out (#957): hidden from TalkBack, as the alpha 0 View.
                        .semantics { if (selectionMode) hideFromAccessibility() }
                        .graphicsLayer { alpha = geometry().completeAlpha }
                        // The View's view_complete_overlay: nothing past the data start is drawn (#957).
                        .drawWithContent {
                            val visibleWidth = scheduleListContentCompleteVisibleWidth(
                                completeStart = geometry().completeStart.roundToInt(),
                                buttonSize = ButtonSize.roundToPx(),
                                dataStart = DataStart.roundToPx()
                            )
                            val clip = scheduleListContentStartClip(
                                visibleWidth = visibleWidth.toFloat(),
                                width = size.width,
                                isLtr = layoutDirection == LayoutDirection.Ltr
                            )
                            clipRect(left = clip.left, right = clip.right) { this@drawWithContent.drawContent() }
                        }
||||||| ef567832
                        .graphicsLayer { alpha = geometry().completeAlpha }
=======
                        .graphicsLayer { alpha = scheduleListContentCompleteAlphaOf(currentSelectionFraction()) }
>>>>>>> origin/feature/issue966
                )
            }
            if (selectionShown) {
                SelectionButton(
                    selected = selected,
                    enabled = interaction.selectionButtonEnabled && isMirror.not(),
                    onPress = onSelectionPress,
                    onClick = onSelectionClick,
                    modifier = Modifier
                        .layoutId(ContentRowSlot.Selection)
<<<<<<< HEAD
                        .semantics { if (selectionMode.not()) hideFromAccessibility() }
                        .graphicsLayer { alpha = geometry().selectionAlpha }
||||||| ef567832
                        .graphicsLayer { alpha = geometry().selectionAlpha }
=======
                        .graphicsLayer { alpha = scheduleListContentSelectionAlphaOf(currentSelectionFraction()) }
>>>>>>> origin/feature/issue966
                )
            }
            if (selectionShown) {
                DragHandle(
                    // The View enables the handle only in selection mode; #958 starts the drag from it.
                    enabled = selectionMode && isMirror.not(),
                    modifier = Modifier
                        .layoutId(ContentRowSlot.Handle)
<<<<<<< HEAD
                        .semantics { if (selectionMode.not()) hideFromAccessibility() }
                        .graphicsLayer { alpha = geometry().handleAlpha }
||||||| ef567832
                        .graphicsLayer { alpha = geometry().handleAlpha }
=======
                        .graphicsLayer { alpha = scheduleListContentSelectionAlphaOf(currentSelectionFraction()) }
>>>>>>> origin/feature/issue966
                )
            }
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
                    hint = stringResource(StringIds.add_note),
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
            linkCard?.invoke(Modifier.layoutId(ContentRowSlot.LinkCard), linkCardTextCardWidth)
            if (rowFocused) {
                InfoIcon(theme = theme, modifier = Modifier.layoutId(ContentRowSlot.Info))
            }
            Box(
                modifier = Modifier
                    .layoutId(ContentRowSlot.Line)
                    .testTag("view_line")
                    .drawBehind { if (isLineVisible) drawRect(lineColor) }
            )
        }
    ) { measurables, constraints ->
        val buttonSizePx = ButtonSize.roundToPx()
        val dataStartPx = DataStart.roundToPx()
        val textWidth = (constraints.maxWidth - dataStartPx - textEndPadding.roundToPx()).coerceAtLeast(0)
        val textConstraints = Constraints(minWidth = textWidth, maxWidth = textWidth)
        fun measure(id: ContentRowSlot, measureConstraints: Constraints): Placeable? =
            measurables.firstOrNull { it.layoutId == id }?.measure(measureConstraints)

        val complete = measure(ContentRowSlot.Complete, Constraints.fixed(buttonSizePx, buttonSizePx))
        val selection = measure(ContentRowSlot.Selection, Constraints.fixed(buttonSizePx, buttonSizePx))
        val handle = measure(ContentRowSlot.Handle, Constraints.fixed(buttonSizePx, buttonSizePx))
        val info = measure(ContentRowSlot.Info, Constraints.fixed(buttonSizePx, buttonSizePx))
        val titleField = measure(ContentRowSlot.Title, textConstraints)
        val noteField = measure(ContentRowSlot.Note, textConstraints)
        val detail = measure(ContentRowSlot.Detail, textConstraints)

        val gap = TextGap.toPx()
        val titleBox = scheduleListContentTitleBox(
            centerY = buttonSizePx / 2f,
            minHeight = TitleMinHeight.toPx(),
            textHeight = titleField?.height?.toFloat() ?: 0f,
            firstLineHeight = titleFirstLineHeight.toFloat()
        )
        // The bottom of the last body element.
        var bottom = titleBox.top + titleBox.height
        val noteTop = noteField?.let { placeable -> (bottom + gap).also { bottom = it + placeable.height } }
        val detailTop = detail?.let { placeable -> (bottom + gap).also { bottom = it + placeable.height } }
        val linkCardPlaceable = measurables.firstOrNull { it.layoutId == ContentRowSlot.LinkCard }?.let { measurable ->
            fun linkCardWidth(endPadding: Float): Int = scheduleListContentLinkCardWidth(
                rowWidth = constraints.maxWidth.toFloat(),
                dataStart = dataStartPx.toFloat(),
                endPadding = endPadding,
                maxWidth = LinkCardMaxWidth.toPx()
            ).roundToInt()
            linkCardTarget.width = linkCardWidth(
                endPadding = geometryAt(scheduleListContentSelectionFraction(selectionMode)).linkCardEndPadding
            )
            measurable.measure(Constraints.fixedWidth(linkCardWidth(endPadding = geometry().linkCardEndPadding)))
        }
        val linkCardTop = linkCardPlaceable?.let { placeable ->
            (bottom + LinkCardGap.roundToPx()).also { bottom = it + placeable.height }
        }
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
            // Read in placement only, so a moving fraction (#957) places again without measuring again.
            val selectionGeometry = geometry()
            complete?.placeRelative(x = selectionGeometry.completeStart.roundToInt(), y = 0)
            selection?.placeRelative(
                x = selectionGeometry.selectionStart.roundToInt(),
                y = scheduleListContentSelectionButtonTop(
                    lineTop = lineTop.toFloat(),
                    buttonSize = buttonSizePx.toFloat()
                ).roundToInt()
            )
            handle?.placeRelative(
                x = selectionGeometry.handleStart(rowWidth = constraints.maxWidth.toFloat()).roundToInt(),
                y = scheduleListContentHandleTop(
                    rowHeight = height.toFloat(),
                    buttonSize = buttonSizePx.toFloat()
                ).roundToInt()
            )
            info?.placeRelative(x = constraints.maxWidth - buttonSizePx, y = 0)
            titleField?.placeRelative(x = dataStartPx, y = titleBox.textTop.roundToInt())
            if (noteField != null && noteTop != null) noteField.placeRelative(x = dataStartPx, y = noteTop.roundToInt())
            if (detail != null && detailTop != null) detail.placeRelative(x = dataStartPx, y = detailTop.roundToInt())
            if (linkCardPlaceable != null && linkCardTop != null) {
                linkCardPlaceable.placeRelative(x = dataStartPx, y = linkCardTop.roundToInt())
            }
            line?.placeRelative(x = dataStartPx, y = lineTop)
        }
    }
}

/**
 * The View's `button_complete`: a 50 dp target drawing a 20 dp circle (15 dp padding, `fitXY`). Unchecked, a 1.5 dp
 * `content_3` ring; checked, a ring and an 11 dp dot (4.5 dp inset) in the theme point colour. No ripple (D24).
 *
 * TODO #965: the click, with its throttle and the local completion update.
 */
@Composable
private fun CompleteButton(
    checked: Boolean,
    enabled: Boolean,
    theme: ScheduleListTheme,
    modifier: Modifier = Modifier,
) {
    val color = if (checked) theme.pointColor() else PlaneatTheme.colors.content3
    val label = stringResource(StringIds.content_description_complete_toggle)
    Box(
        modifier = modifier
            .size(ButtonSize)
            .testTag("button_complete")
            .semantics {
                contentDescription = label
                role = Role.Checkbox
                toggleableState = ToggleableState(checked)
                if (enabled.not()) disabled()
            }
            .drawWithCache {
                val stroke = Stroke(width = CheckStrokeWidth.toPx())
                onDrawBehind {
                    drawCheckRing(color, stroke)
                    if (checked) {
                        drawCircle(
                            color = color,
                            radius = CheckSize.toPx() / 2 - CheckDotInset.toPx(),
                            center = Offset(size.width / 2, size.height / 2)
                        )
                    }
                }
            }
    )
}

/**
 * The View's `button_selection` (#955): a 50 dp target drawing a 20 dp mark, the `content_3` ring when not selected
 * and `ic_schedule_select_on` tinted `point_1` (every theme, as the drawable) when selected. No ripple (D24).
 *
 * A press flips the selection on the down, as the View's `ACTION_DOWN` does. Only unconsumed downs count, so #959 can
 * take the gesture from the list; nothing is consumed, so a drag from the button still scrolls the list until then.
 * TalkBack's double tap uses the `onClick` action (D26). Label, role, `selected` and the action sit on one node, with
 * the mark drawn behind it. Compose reports `selected` as checked (`isChecked`, with a "Selected" state description)
 * for any role but a tab, not as the View's `isSelected`, so the Maestro flows read `checked` on the Compose list.
 */
@Composable
private fun SelectionButton(
    selected: Boolean,
    enabled: Boolean,
    onPress: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(StringIds.content_description_select)
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnClick by rememberUpdatedState(onClick)
    val ringColor = PlaneatTheme.colors.content3
    val markColor = PlaneatTheme.colors.point1
    val selectedMark = painterResource(R.drawable.ic_schedule_select_on)
    Box(
        modifier = modifier
            .size(ButtonSize)
            .testTag("button_selection")
            .semantics {
                contentDescription = label
                role = Role.Button
                this.selected = selected
                if (enabled) {
                    onClick {
                        currentOnClick()
                        true
                    }
                } else {
                    disabled()
                }
            }
            // A touch flips through the down only and TalkBack through the action only, so adding `clickable` here
            // would flip twice on a tap.
            .then(
                if (enabled) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown()
                            currentOnPress()
                        }
                    }
                } else {
                    Modifier
                }
            )
            .drawWithCache {
                // Made once per size and colour, not on every draw.
                val markFilter = ColorFilter.tint(markColor)
                val ringStroke = Stroke(width = CheckStrokeWidth.toPx())
                onDrawBehind {
                    if (selected) {
                        val markSize = CheckSize.toPx()
                        translate(left = (size.width - markSize) / 2, top = (size.height - markSize) / 2) {
                            with(selectedMark) { draw(size = Size(markSize, markSize), colorFilter = markFilter) }
                        }
                    } else {
                        drawCheckRing(ringColor, ringStroke)
                    }
                }
            }
    )
}

/**
 * The View's `button_dragHandle` (#955): `ic_drag_handle` in a 50 dp target with 13 dp padding, tinted `content_3`,
 * labelled for TalkBack (D26). No action yet: #958 starts the drag on its press, which TalkBack's double tap and hold
 * passes through.
 */
@Composable
private fun DragHandle(
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(StringIds.content_description_drag)
    Image(
        painter = painterResource(DrawableIds.ic_drag_handle),
        contentDescription = null,
        colorFilter = ColorFilter.tint(PlaneatTheme.colors.content3),
        contentScale = ContentScale.FillBounds,
        modifier = modifier
            .size(ButtonSize)
            .testTag("button_dragHandle")
            .semantics {
                contentDescription = label
                role = Role.Button
                if (enabled.not()) disabled()
            }
            .padding(HandlePadding)
    )
}

/**
 * The ring of the complete button and of the unselected selection button: a 20 dp ring of [stroke] (1.5 dp), centred.
 */
private fun DrawScope.drawCheckRing(color: Color, stroke: Stroke) {
    drawCircle(
        color = color,
        radius = CheckSize.toPx() / 2 - stroke.width / 2,
        center = Offset(size.width / 2, size.height / 2),
        style = stroke
    )
}

/**
 * The View's `button_info`: shown only while the row is focused (#961), tinted with the theme point colour, and not
 * clickable (D24).
 */
@Composable
private fun InfoIcon(
    theme: ScheduleListTheme,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(StringIds.content_description_info)
    Image(
        painter = painterResource(DrawableIds.ic_info),
        contentDescription = null,
        colorFilter = ColorFilter.tint(theme.pointColor()),
        modifier = modifier
            .size(ButtonSize)
            .testTag("button_info")
            .semantics { contentDescription = label }
            .padding(InfoPadding)
    )
}

/**
 * The detail (timing and tags) field. Kept apart from the title and note so that #962 can replace the editing field
 * (#949 may keep it a View) and #964 its text, without changing the row layout.
 */
@Composable
private fun ScheduleDetailField(
    text: String,
    color: Color,
    enabled: Boolean,
    canFocus: Boolean,
    modifier: Modifier = Modifier,
) {
    ContentTextField(
        text = text,
        style = PlaneatTheme.typography.bodySmall,
        color = color,
        readOnly = true,
        enabled = enabled,
        canFocus = canFocus,
        modifier = modifier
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
        textStyle = style.copy(color = color),
        decorationBox = { innerTextField ->
            if (hint != null && text.isEmpty()) {
                Box {
                    Text(text = hint, style = style, color = hintColor)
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

private enum class ContentRowSlot { Complete, Selection, Handle, Title, Note, Detail, LinkCard, Info, Line }

/**
 * The target link card width in pixels, written in the row's measure and read in the card's measure (#957). Not
 * snapshot state, because a write in measure would invalidate it; the card is measured again through its lambda.
 */
private class LinkCardTargetWidth {
    var width: Int = 0
}

// From core/component/schedulelist/src/main/res/values/dimens.xml and the View layout.
private val ButtonSize = 50.dp // schedule_checkbox_touchable_size
private val DataStart = 57.dp // schedule_data_start
private val CompleteShift = 39.dp // schedule_data_start_complete_selection (96 dp) − schedule_data_start
private val HandlePadding = 13.dp
private val CheckSize = 20.dp // 50 dp - 2 × schedule_checkbox_padding (15 dp)
private val CheckStrokeWidth = 1.5.dp // schedule_check_external_dither
private val CheckDotInset = 4.5.dp
private val InfoPadding = 11.5.dp
private val TitleMinHeight = 22.dp // schedule_check_size
private val TextGap = 2.dp
private val LineMargin = 15.dp
private val LineThickness = 0.5.dp
private val LinkCardGap = 10.dp
private val LinkCardMaxWidth = 500.dp

@ComponentPreviews
@Composable
private fun ScheduleListContentRowPreview() {
    PlaneatTheme {
        Column {
            ScheduleListContentRow(
                title = "Title",
                note = null,
                detailText = "",
                detailVisible = false,
                isLineVisible = true,
                completionChecked = false,
                selectionMode = false,
                theme = ScheduleListTheme.Point1,
                titleFirstLineHeight = 49
            )
            ScheduleListContentRow(
                title = "A title long enough to wrap onto a second line in the preview",
                note = "Note",
                detailText = "12/24 #tag ",
                detailVisible = true,
                isLineVisible = false,
                completionChecked = true,
                selectionMode = false,
                theme = ScheduleListTheme.Point2,
                titleFirstLineHeight = 49
            )
            ScheduleListContentRow(
                title = "Selection mode, not selected",
                note = "Note",
                detailText = "",
                detailVisible = false,
                isLineVisible = true,
                completionChecked = false,
                selectionMode = true,
                theme = ScheduleListTheme.Point1,
                titleFirstLineHeight = 49
            )
            ScheduleListContentRow(
                title = "Selection mode, selected",
                note = null,
                detailText = "",
                detailVisible = false,
                isLineVisible = true,
                completionChecked = true,
                selectionMode = true,
                selected = true,
                theme = ScheduleListTheme.Point3,
                titleFirstLineHeight = 49
            )
        }
    }
}
