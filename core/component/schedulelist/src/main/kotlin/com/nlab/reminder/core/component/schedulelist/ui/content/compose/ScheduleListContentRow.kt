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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.androidx.compose.ui.tooling.preview.ComponentPreviews
import com.nlab.reminder.core.component.schedulelist.R
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListContentConditions
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListContentSelectionGeometry
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListContentTone
<<<<<<< HEAD
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailViewText
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListEditField
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListEditRules
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListRowEdit
||||||| 0976daf6
=======
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentCompleteVisibleWidth
>>>>>>> origin/feature/issue957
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
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentSelectionShown
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentStartClip
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentTitleBox
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentTitleEndPadding
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentTonesOf
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.designsystem.component.PlaneatTextField
import com.nlab.reminder.core.designsystem.theme.DimenIds
import com.nlab.reminder.core.designsystem.theme.DrawableIds
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme
import com.nlab.reminder.core.translation.StringIds
import kotlinx.coroutines.delay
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
 * ([scheduleListContentSelectionGeometryOf]), read in placement and drawing (and in measure for the link card), so the
 * transition (#957) animates it without recomposing the row. A slot is composed while it is visible or the mode is
 * moving towards it (composition reads only that, from [selectionMode] and the fraction), and is hidden from TalkBack
 * while it fades out; input and semantics follow [selectionMode]. The complete button is clipped at the data start
 * while it moves towards the end, as under the View's `view_complete_overlay`.
 *
<<<<<<< HEAD
 * Editing (#961): title and note are always text fields (#950), read-only while no row of the list is focused (see
 * [listEditing]), and take their values from [edit], which the list keeps, so the drag mirror shows the typed text.
 * The fields form one focus group; the info button and the note hint show while it has focus. The detail field (#962)
 * is the View list's field in an `AndroidView` ([ScheduleListDetailField]) inside the same group. A press that could
 * become a long-press drag keeps the fields from taking focus (#950 C4).
||||||| 0976daf6
 * Not here yet: the click of the complete button (#965), the selection transition (#957), the handle drag (#958),
 * drag-to-select (#959), swipe (#960), editing and focus (#961, #962), detail text styling (#964) and the link card
 * (#966).
=======
 * Link card (#966): [linkCard] is placed 10 dp below the last text, from the data start to the link card end of the
 * selection geometry (at most 500 dp), and the line follows it. Unlike the other selection values, that end is read
 * in measure, because the card width animates in the transition (#957), as the View lays out every frame. The card
 * lays its texts out for the target card width, so they are not measured again every frame (#957).
 *
 * Not here yet: the click of the complete button (#965), the handle drag (#958),
 * drag-to-select (#959), swipe (#960), editing and focus (#961, #962) and detail text styling (#964).
>>>>>>> origin/feature/issue957
 *
 * Not here yet: the link card (#966). The swipe clamp (#960) is drawn around the row by `ScheduleListLazyItem`.
 *
 * @param edit the row's title, note, focus and note visibility, kept by the list (#961).
 * @param detail the detail line (#964) as the detail field shows it (#962); empty while [detailVisible] is false.
 * @param titleFirstLineHeight the height in pixels of one line of title text, to centre the first line on the
 * complete button.
 * @param onCompletionToggle called with the new completion when the complete button is tapped (#965); the caller
 * throttles it.
 * @param rowDragging this row is dragged; its fields are disabled and cannot take focus (#950 C4 rule).
 * @param listDragging a row of the list is dragged.
 * @param listEditing a row of the list is focused. The fields of every row are then writable, so a field that takes
 * focus from another row's starts its input at once and the keyboard stays up (FR-9): a read-only field would start
 * it only in the next frame, after the keyboard went down. Typing still reaches only the focused field
 * ([com.nlab.reminder.core.component.schedulelist.content.scheduleListAcceptedFieldValue]).
 * @param isMirror this is the drag mirror (#956); its fields never take input or focus, its selection button takes no
 * press or accessibility action, and it writes nothing into [edit].
 * @param resources strings and dimensions read once for the list, see [rememberScheduleListContentRowResources].
 * @param selected the synced selection of this schedule, shown by the selection button.
<<<<<<< HEAD
 * @param selectionFraction 0 (normal) to 1 (selection mode); read in placement and drawing. Until #957 it is
 * [scheduleListContentSelectionFraction] of [selectionMode].
 * @param onSelectionPress a DOWN on the selection button, with its pointer; the list's drag-to-select gesture starts
 * from it (#959).
||||||| 0976daf6
 * @param selectionFraction 0 (normal) to 1 (selection mode); read in placement and drawing. Until #957 it is
 * [scheduleListContentSelectionFraction] of [selectionMode].
 * @param onSelectionPress a touch press on the selection button (#955: flips the selection; #959: drag-to-select).
=======
 * @param selectionFraction 0 (normal) to 1 (selection mode); read in placement and drawing. The list animates it
 * (#957); without a list it is the target [scheduleListContentSelectionFraction] of [selectionMode].
 * @param onSelectionPress a touch press on the selection button (#955: flips the selection; #959: drag-to-select).
>>>>>>> origin/feature/issue957
 * @param onSelectionClick the selection button's accessibility click (TalkBack's double tap): flips the selection.
<<<<<<< HEAD
 * @param onHandlePress a DOWN on the drag handle, with its pointer; the list's drag gesture starts the drag (#958).
 * @param swiping the row's clamp is not closed (#960); its fields are disabled. The clamp and the row's offset are
 * drawn around the row by the caller.
||||||| 0976daf6
=======
 * @param linkCard the link card (#966) given the modifier to apply, the card width to lay its texts out for and the
 * card width outside selection mode to take the thumbnail height from (both read in its measure), or null when the
 * schedule has no link.
>>>>>>> origin/feature/issue957
 *
 * @author Thalys
 */
@Composable
internal fun ScheduleListContentRow(
    edit: ScheduleListRowEdit,
    detail: ScheduleListDetailViewText,
    detailVisible: Boolean,
    isLineVisible: Boolean,
    completionChecked: Boolean,
    selectionMode: Boolean,
    theme: ScheduleListTheme,
    titleFirstLineHeight: Int,
    onCompletionToggle: (Boolean) -> Unit,
    resources: ScheduleListContentRowResources,
    modifier: Modifier = Modifier,
    rowDragging: Boolean = false,
    listDragging: Boolean = false,
    listEditing: Boolean = false,
    isMirror: Boolean = false,
    selected: Boolean = false,
    selectionFraction: () -> Float = { scheduleListContentSelectionFraction(selectionMode) },
    onSelectionPress: (PointerId) -> Unit = {},
    onSelectionClick: () -> Unit = {},
<<<<<<< HEAD
    onHandlePress: (PointerId) -> Unit = {},
    swiping: Boolean = false,
||||||| 0976daf6
=======
    linkCard: (@Composable (modifier: Modifier, textCardWidth: () -> Int, thumbnailCardWidth: () -> Int) -> Unit)? =
        null,
>>>>>>> origin/feature/issue957
) {
    val rowFocused = isMirror.not() && edit.rowFocused
    val fieldsReadOnly = rowFocused.not() && listEditing.not()
    val interaction = remember(selectionMode, rowDragging, listDragging, swiping) {
        scheduleListContentInteractionOf(
            ScheduleListContentConditions(
                selectionMode = selectionMode,
                rowDragging = rowDragging,
                listDragging = listDragging || rowDragging,
                rowSwiping = swiping
            )
        )
    }
    val tones = scheduleListContentTonesOf(completionChecked)
    // Disabling a focused field ends editing, which saves (#932 contract: selection mode, a drag or a swipe of the
    // row). The look does not change, because the colours come from the text style.
    val fieldsEnabled = interaction.fieldsEnabled && isMirror.not()
    val noteVisible = edit.noteVisible
    if (isMirror.not()) {
        // The note shows with text or while the row is focused; hiding waits, so moving between fields does not blink
        // (the View's collectWithHiddenDebounce; the first value is the entry's own). Derived, so typing invalidates
        // nothing here until the target flips, and an effect runs only while the shown value differs from it.
        val noteTarget by remember(edit) {
            derivedStateOf { scheduleListContentNoteVisible(note = edit.note.text, rowFocused = edit.rowFocused) }
        }
        if (noteTarget != noteVisible) {
            LaunchedEffect(edit, noteTarget) {
                if (noteTarget.not()) delay(ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS)
                edit.noteVisible = noteTarget
            }
        }
    }
    val noteFocusRequester = remember { FocusRequester() }
    val currentNoteVisible by rememberUpdatedState(noteVisible)
    // Next waits for the note: it is composed a frame after the focus (its visibility is written by the effect above),
    // and Next in that frame does nothing.
    val moveToNote: () -> Unit = remember(noteFocusRequester) {
        { if (currentNoteVisible) noteFocusRequester.requestFocus() }
    }
    val rowCanFocus: () -> Boolean = remember(edit) { { edit.canFocus() } }
    // The mirror writes nothing into the edit: its own fields report no focus while the row's may still have it.
    val onTitleFocusChanged: (Boolean) -> Unit = remember(edit, isMirror) {
        if (isMirror) NoFocusChange else { focused -> edit.onFieldFocusChanged(ScheduleListEditField.Title, focused) }
    }
    val onNoteFocusChanged: (Boolean) -> Unit = remember(edit, isMirror) {
        if (isMirror) NoFocusChange else { focused -> edit.onFieldFocusChanged(ScheduleListEditField.Note, focused) }
    }
    val goneMargin = resources.horizontalPaddingMedium
    val textEndPadding = scheduleListContentTitleEndPadding(
        infoVisible = rowFocused,
        selectionMode = selectionMode,
        infoButtonSize = resources.buttonSize.value,
        // The View's selected goneEndMargin is the touchable size, 52 dp in the app.
        selectionEndPadding = resources.buttonSize.value,
        goneMargin = goneMargin.value
    ).dp
    val lineColor = PlaneatTheme.colors.bgLine1
    val currentSelectionFraction by rememberUpdatedState(selectionFraction)
    // Read in placement and drawing (and in measure for the link card width), so a moving fraction (#957) does not
    // compose again.
    // Positions are in pixels from the rounded sizes the row already uses, so fraction 0 and 1 land on the same pixels
    // as the button and text starts; alphas do not depend on the unit.
    val geometryAt: Density.(fraction: Float) -> ScheduleListContentSelectionGeometry = remember(resources) {
        { fraction ->
            scheduleListContentSelectionGeometryOf(
                fraction = fraction,
                buttonSize = resources.buttonSize.roundToPx().toFloat(),
                dataStart = DataStart.roundToPx().toFloat(),
                completeShift = CompleteShift.toPx(),
                linkCardEndPadding = goneMargin.toPx(),
                selectionLinkCardEndPadding = resources.buttonSize.roundToPx().toFloat()
            )
        }
    }
    val geometry: Density.() -> ScheduleListContentSelectionGeometry = remember(geometryAt) {
        { geometryAt(currentSelectionFraction()) }
    }
    // Composition reads only whether a slot is shown, from the target mode and the fraction, so a transition composes
    // the slots in the pass that changes the mode and the fraction itself changes nothing here.
    val currentSelectionMode by rememberUpdatedState(selectionMode)
    val completeShown by remember {
        derivedStateOf { scheduleListContentCompleteShown(currentSelectionMode, currentSelectionFraction()) }
    }
    val selectionShown by remember {
        derivedStateOf { scheduleListContentSelectionShown(currentSelectionMode, currentSelectionFraction()) }
    }
    // The target card width, known only in measure: written there just before the card is measured, and read in the
    // card's measure. The lambda changes with the selection mode, so the card is measured again on the change itself;
    // a row width change also changes the card's own constraints, except mid-transition while the card is capped.
    val linkCardTarget = remember { LinkCardTargetWidth() }
    val linkCardTextCardWidth: () -> Int = remember(selectionMode) { { linkCardTarget.width } }
    // The thumbnail height is kept from the first measure (#966), so it is taken from the card width outside selection
    // mode, as the View's: a row first measured in selection mode (after the screen is recreated there) keeps it too.
    val linkCardNormalWidth: () -> Int = remember { { linkCardTarget.normalWidth } }

    Layout(
        modifier = modifier
            .testTag("layout_content")
            // As the View's ConstraintLayout, so selection elements outside the row (#957) are never drawn.
            .clipToBounds()
            .background(PlaneatTheme.colors.bg2)
            .then(if (isMirror) Modifier else rememberEditModifier(edit)),
        content = {
            if (completeShown) {
                CompleteButton(
                    checked = completionChecked,
                    enabled = interaction.completeButtonEnabled && isMirror.not(),
                    theme = theme,
                    onToggle = onCompletionToggle,
                    label = resources.completeToggleLabel,
                    resources = resources,
                    modifier = Modifier
                        .layoutId(ContentRowSlot.Complete)
                        // In selection mode it only fades out (#957): hidden from TalkBack, as the alpha 0 View.
                        .semantics { if (selectionMode) hideFromAccessibility() }
                        .graphicsLayer { alpha = scheduleListContentCompleteAlphaOf(currentSelectionFraction()) }
                        // The View's view_complete_overlay: nothing past the data start is drawn (#957).
                        .drawWithContent {
                            val visibleWidth = scheduleListContentCompleteVisibleWidth(
                                completeStart = geometry().completeStart.roundToInt(),
                                buttonSize = resources.buttonSize.roundToPx(),
                                dataStart = DataStart.roundToPx()
                            )
                            val clip = scheduleListContentStartClip(
                                visibleWidth = visibleWidth.toFloat(),
                                width = size.width,
                                isLtr = layoutDirection == LayoutDirection.Ltr
                            )
                            clipRect(left = clip.left, right = clip.right) { this@drawWithContent.drawContent() }
                        }
                )
            }
            if (selectionShown) {
                SelectionButton(
                    selected = selected,
                    enabled = interaction.selectionButtonEnabled && isMirror.not(),
                    onPress = onSelectionPress,
                    onClick = onSelectionClick,
                    label = resources.selectLabel,
                    resources = resources,
                    modifier = Modifier
                        .layoutId(ContentRowSlot.Selection)
                        .semantics { if (selectionMode.not()) hideFromAccessibility() }
                        .graphicsLayer { alpha = scheduleListContentSelectionAlphaOf(currentSelectionFraction()) }
                )
            }
            if (selectionShown) {
                DragHandle(
                    // The View enables the handle only in selection mode.
                    enabled = selectionMode && isMirror.not(),
                    label = resources.dragLabel,
                    size = resources.buttonSize,
                    onPress = onHandlePress,
                    modifier = Modifier
                        .layoutId(ContentRowSlot.Handle)
                        .semantics { if (selectionMode.not()) hideFromAccessibility() }
                        .graphicsLayer { alpha = scheduleListContentSelectionAlphaOf(currentSelectionFraction()) }
                )
            }
            // New fields when the row's drag starts and ends (#961 J2): a long press on the text starts the drag and
            // the field's own long press at once, and the old field would show its text menu after the drop. Leaving
            // the composition dismisses the menu and the gesture; the values live in [edit].
            key(rowDragging) {
                ContentTextField(
                    edit = edit,
                    field = ScheduleListEditField.Title,
                    onValueChange = { value -> if (isMirror.not() && edit.onTitleValueChange(value)) moveToNote() },
                    onFocusChanged = onTitleFocusChanged,
                    style = PlaneatTheme.typography.bodyLarge,
                    color = tones.title.color(),
                    readOnly = fieldsReadOnly,
                    enabled = fieldsEnabled,
                    canFocus = { fieldsEnabled && rowCanFocus() },
                    // The View's title: Enter is the Next action (raw input type without multi-line), the text wraps.
                    keyboardOptions = TitleKeyboardOptions,
                    keyboardActions = remember(moveToNote) { KeyboardActions(onNext = { moveToNote() }) },
                    modifier = Modifier
                        .layoutId(ContentRowSlot.Title)
                        .testTag("edittext_title")
                )
                if (noteVisible) {
                    ContentTextField(
                        edit = edit,
                        field = ScheduleListEditField.Note,
                        onValueChange = { value -> if (isMirror.not()) edit.onNoteValueChange(value) },
                        onFocusChanged = onNoteFocusChanged,
                        style = PlaneatTheme.typography.bodyMedium,
                        color = tones.note.color(),
                        readOnly = fieldsReadOnly,
                        enabled = fieldsEnabled,
                        canFocus = { fieldsEnabled && rowCanFocus() },
                        // The View's note: multi-line, so Enter inserts a line break (#932 spec corrections).
                        keyboardOptions = KeyboardOptions.Default,
                        keyboardActions = KeyboardActions.Default,
                        hint = resources.addNoteHint,
                        hintColor = tones.noteHint.color(),
                        modifier = Modifier
                            .layoutId(ContentRowSlot.Note)
                            .testTag("edittext_note")
                            .focusRequester(noteFocusRequester)
                    )
                }
            }
            // Kept while the detail is focused or typed in, even when the list no longer has a detail line (#962).
            // The mirror keeps it for typed text, as the dragged row (a focused detail cannot be dragged).
            if (detailVisible || (if (isMirror) edit.detailUserEdited else edit.detailKeptShown)) {
                ScheduleListDetailField(
                    text = detail,
                    tags = edit.tags,
                    edit = edit,
                    color = tones.detail.color(),
                    enabled = fieldsEnabled,
                    isMirror = isMirror,
                    modifier = Modifier
                        .layoutId(ContentRowSlot.Detail)
                        .testTag("edittext_detail")
                )
            }
            linkCard?.invoke(Modifier.layoutId(ContentRowSlot.LinkCard), linkCardTextCardWidth, linkCardNormalWidth)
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
        val selection = measure(ContentRowSlot.Selection, Constraints.fixed(buttonSizePx, buttonSizePx))
        val handle = measure(ContentRowSlot.Handle, Constraints.fixed(buttonSizePx, buttonSizePx))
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
            linkCardTarget.normalWidth = linkCardWidth(
                endPadding = geometryAt(scheduleListContentSelectionFraction(false)).linkCardEndPadding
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
 * The View's `button_selection` (#955): a `schedule_checkbox_touchable_size` target drawing a mark inside its
 * `schedule_checkbox_padding` (52 dp and 22 dp in the app, which overrides the library's 50 dp): the `content_3` ring
 * when not selected and `ic_schedule_select_on` tinted `point_1` (every theme, as the drawable) when selected. No
 * ripple (D24).
 *
 * A touch reports its down with the pointer, and the list's drag-to-select gesture (#959) starts from it and flips the
 * selection first, as the View's `ACTION_DOWN` does; the button consumes nothing. TalkBack's double tap uses the
 * `onClick` action (D26). Label, role, `selected` and the action sit on one node, with the mark drawn behind it.
 * Compose reports `selected` as checked (`isChecked`, with a "Selected" state description) for any role but a tab, not
 * as the View's `isSelected`, so the Maestro flows read `checked` on the Compose list.
 */
@Composable
private fun SelectionButton(
    selected: Boolean,
    enabled: Boolean,
    onPress: (PointerId) -> Unit,
    onClick: () -> Unit,
    label: String,
    resources: ScheduleListContentRowResources,
    modifier: Modifier = Modifier,
) {
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnClick by rememberUpdatedState(onClick)
    val ringColor = PlaneatTheme.colors.content3
    val markColor = PlaneatTheme.colors.point1
    val selectedMark = painterResource(R.drawable.ic_schedule_select_on)
    Box(
        modifier = modifier
            .size(resources.buttonSize)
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
            // A touch reports its down, and the list starts drag-to-select from it, which flips this plan first (#959);
            // TalkBack uses the action only. Adding `clickable` here would flip twice on a tap.
            .then(
                if (enabled) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            // Also a DOWN another modifier consumed: whether drag-to-select starts is the list's decision.
                            val down = awaitFirstDown(requireUnconsumed = false)
                            currentOnPress(down.id)
                        }
                    }
                } else {
                    Modifier
                }
            )
            .drawWithCache {
                // Made once per size and colour, not on every draw.
                val markFilter = ColorFilter.tint(markColor)
                val ringStroke = Stroke(width = resources.checkStrokeWidth.toPx())
                // The View's fitXY mark fills the touchable size inside its padding: 22 dp in the app.
                val markSize = resources.buttonSize.toPx() - resources.checkPadding.toPx() * 2
                onDrawBehind {
                    if (selected) {
                        translate(left = (size.width - markSize) / 2, top = (size.height - markSize) / 2) {
                            with(selectedMark) { draw(size = Size(markSize, markSize), colorFilter = markFilter) }
                        }
                    } else {
                        drawCheckRing(ringColor, ringStroke, markSize)
                    }
                }
            }
    )
}

/**
 * The View's `button_dragHandle` (#955): `ic_drag_handle` in a `schedule_checkbox_touchable_size` target (52 dp in
 * the app) with 13 dp padding, tinted `content_3`, labelled for TalkBack (D26). A DOWN reports [onPress] (#958) and
 * consumes nothing; the list's drag gesture takes it in the same event and starts the drag, which TalkBack's double
 * tap and hold passes through. No accessibility action: one would take that DOWN.
 */
@Composable
private fun DragHandle(
    enabled: Boolean,
    label: String,
    size: Dp,
    onPress: (PointerId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnPress by rememberUpdatedState(onPress)
    Image(
        painter = painterResource(DrawableIds.ic_drag_handle),
        contentDescription = null,
        colorFilter = ColorFilter.tint(PlaneatTheme.colors.content3),
        contentScale = ContentScale.FillBounds,
        modifier = modifier
            .size(size)
            .testTag("button_dragHandle")
            .semantics {
                contentDescription = label
                role = Role.Button
                if (enabled.not()) disabled()
            }
            .then(
                if (enabled) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            // Also a DOWN another modifier consumed: whether a drag starts is the list's decision.
                            val down = awaitFirstDown(requireUnconsumed = false)
                            currentOnPress(down.id)
                        }
                    }
                } else {
                    Modifier
                }
            )
            .padding(HandlePadding)
    )
}

/**
 * The ring of the unselected selection button: a [checkSize] ring of [stroke] (`schedule_check_external_dither`), centred.
 */
private fun DrawScope.drawCheckRing(color: Color, stroke: Stroke, checkSize: Float) {
    drawCircle(
        color = color,
        radius = checkSize / 2 - stroke.width / 2,
        center = center,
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
 * A row text field (#950: always a `BasicTextField`, read-only while the row is not focused), with the cursor colour
 * of the design system.
 *
 * The value is read here from [edit], not by the row, so typing recomposes this field and not the whole row.
 *
 * @param canFocus read when the field asks for focus, so a drag or a press guard that started since the last
 * composition already refuses it (#950 C4).
 */
@Composable
private fun ContentTextField(
    edit: ScheduleListRowEdit,
    field: ScheduleListEditField,
    onValueChange: (TextFieldValue) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    style: TextStyle,
    color: Color,
    readOnly: Boolean,
    enabled: Boolean,
    canFocus: () -> Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    modifier: Modifier = Modifier,
    hint: String? = null,
    hintColor: Color = Color.Unspecified,
) {
    val currentCanFocus by rememberUpdatedState(canFocus)
    val currentOnFocusChanged by rememberUpdatedState(onFocusChanged)
    val value = when (field) {
        ScheduleListEditField.Title -> edit.title
        ScheduleListEditField.Note -> edit.note
        ScheduleListEditField.Detail -> error("The detail field is a View (#962), not a ContentTextField")
    }
    // Paragraph direction from the text, as the View EditText (FIRST_STRONG): Latin or Hangul text stays left-aligned
    // under an RTL layout.
    val textStyle = remember(style, color) { style.copy(color = color, textDirection = TextDirection.Content) }
    PlaneatTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .focusProperties { this.canFocus = currentCanFocus() }
            .onFocusChanged { state -> currentOnFocusChanged(state.isFocused) },
        readOnly = readOnly,
        enabled = enabled,
        textStyle = textStyle,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        decorationBox = { innerTextField ->
            if (hint != null && value.text.isEmpty()) {
                Box {
                    // As wide as the field, so the text's own direction places it: a Box alone puts it at the layout's
                    // start, the right edge under an RTL layout, where the View keeps Latin and Hangul hints left.
                    Text(
                        text = hint,
                        modifier = Modifier.fillMaxWidth(),
                        style = style.copy(textDirection = TextDirection.Content),
                        color = hintColor
                    )
                    innerTextField()
                }
            } else {
                innerTextField()
            }
        }
    )
}

/**
 * The row's part of editing (#961): its focus group, the press guard (#950 C4), its height and the requester that
 * brings the whole row into view on focus.
 */
@Composable
private fun rememberEditModifier(edit: ScheduleListRowEdit): Modifier =
    remember(edit) {
        Modifier
            .bringIntoViewRequester(edit.bringIntoViewRequester)
            .onSizeChanged { size -> edit.height = size.height }
            .scheduleListEditPressGuard(
                shouldGuard = edit::shouldGuardPress,
                setGuarded = { guarded -> edit.pressGuarded = guarded }
            )
            .scheduleListEditFocusGroup(onFocusChanged = edit::onRowFocusChanged)
    }

private val TitleKeyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)

private val NoFocusChange: (Boolean) -> Unit = {}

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
    val selectLabel: String,
    val dragLabel: String,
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
    val selectLabel = stringResource(StringIds.content_description_select)
    val dragLabel = stringResource(StringIds.content_description_drag)
    return remember(
        horizontalPaddingMedium,
        buttonSize,
        checkPadding,
        checkStrokeWidth,
        titleMinHeight,
        addNoteHint,
        completeToggleLabel,
        infoLabel,
        selectLabel,
        dragLabel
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
            selectLabel = selectLabel,
            dragLabel = dragLabel,
        )
    }
}

private enum class ContentRowSlot { Complete, Selection, Handle, Title, Note, Detail, LinkCard, Info, Line }

/**
 * The target link card width and the card width outside selection mode, in pixels, written in the row's measure and
 * read in the card's measure (#957). Not snapshot state, because a write in measure would invalidate it; the card is
 * measured again through its lambda.
 */
private class LinkCardTargetWidth {
    var width: Int = 0
    var normalWidth: Int = 0
}

// From the View layout. Sizes the app overrides are read as resources in rememberScheduleListContentRowResources.
private val DataStart = 57.dp // schedule_data_start
private val CompleteShift = 39.dp // schedule_data_start_complete_selection (96 dp) − schedule_data_start
private val HandlePadding = 13.dp
private val CheckDotInset = 4.5.dp
private val InfoPadding = 11.5.dp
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
                edit = rememberPreviewEdit(title = "Title", note = ""),
                detail = PreviewEmptyDetail,
                detailVisible = false,
                isLineVisible = true,
                completionChecked = false,
                selectionMode = false,
                theme = ScheduleListTheme.Point1,
                titleFirstLineHeight = 49,
                onCompletionToggle = {},
                resources = rememberScheduleListContentRowResources()
            )
            ScheduleListContentRow(
                edit = rememberPreviewEdit(
                    title = "A title long enough to wrap onto a second line in the preview",
                    note = "Note"
                ),
                detail = PreviewDetail,
                detailVisible = true,
                isLineVisible = false,
                completionChecked = true,
                selectionMode = false,
                theme = ScheduleListTheme.Point2,
                titleFirstLineHeight = 49,
                onCompletionToggle = {},
                resources = rememberScheduleListContentRowResources()
            )
            ScheduleListContentRow(
                edit = rememberPreviewEdit(title = "Selection mode, not selected", note = "Note"),
                detail = PreviewEmptyDetail,
                detailVisible = false,
                isLineVisible = true,
                completionChecked = false,
                selectionMode = true,
                theme = ScheduleListTheme.Point1,
                titleFirstLineHeight = 49,
                onCompletionToggle = {},
                resources = rememberScheduleListContentRowResources()
            )
            ScheduleListContentRow(
                edit = rememberPreviewEdit(title = "Selection mode, selected", note = ""),
                detail = PreviewEmptyDetail,
                detailVisible = false,
                isLineVisible = true,
                completionChecked = true,
                selectionMode = true,
                selected = true,
                theme = ScheduleListTheme.Point3,
                titleFirstLineHeight = 49,
                onCompletionToggle = {},
                resources = rememberScheduleListContentRowResources()
            )
        }
    }
}

@Composable
private fun rememberPreviewEdit(title: String, note: String): ScheduleListRowEdit = remember(title, note) {
    ScheduleListRowEdit(owner = null, key = title, id = ScheduleId(0), title = title, note = note, tags = emptyList())
}

private val PreviewEmptyDetail = ScheduleListDetailViewText(
    prefix = "",
    prefixColor = null,
    repeatSymbolRange = null,
    tagTexts = emptyList(),
    tagColor = 0
)

private val PreviewDetail = PreviewEmptyDetail.copy(prefix = "12/24 ", tagTexts = listOf("#tag"), tagColor = 0xFF4A90E2.toInt())
