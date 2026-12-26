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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.contextmenu.modifier.filterTextContextMenuComponents
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.component.schedulelist.R
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListEditField
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListEditRules
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListFormEdit
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentNoteVisible
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentTitleBox
import com.nlab.reminder.core.component.schedulelist.content.scheduleListFormHeight
import com.nlab.reminder.core.component.schedulelist.content.scheduleListFormShownWithHideWait
import com.nlab.reminder.core.component.schedulelist.ui.content.FormBottomLine
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.designsystem.component.PlaneatTextField
import com.nlab.reminder.core.designsystem.theme.DimenIds
import com.nlab.reminder.core.designsystem.theme.DrawableIds
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme
import com.nlab.reminder.core.translation.StringIds
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * The footer add form ([footer] true, `layout_schedule_adapter_item_footer_form.xml`) or the inline form
 * (`layout_schedule_adapter_item_form.xml`) of the Compose list (#963).
 *
 * A dashed circle sits in the complete button's place; the title and the note start at `schedule_data_start`; a
 * line of [bottomLine] type ends the form. The fields are always text fields, read-only while nothing in the list is
 * focused ([listEditing]), as the Content row's (#961); they are never disabled, because the View's forms stay
 * editable in selection mode and during a drag, and a form is never dragged. The fields and the info button form one
 * focus group; the info button and the note show while it has focus, and the footer adds a 50 dp space below
 * (hiding waits 100 ms, as the View's `collectWithHiddenDebounce`). The list adds the plan when the focus leaves
 * ([ScheduleListFormEdit]).
 *
 * Sizes come from the dimension resources the View layout uses, so the app's `schedule_checkbox_touchable_size`
 * (52 dp) applies as it does to the View form.
 *
 * @param form the form's fields and focus, kept by the list.
 * @param listEditing a row or a form of the list is focused. The form's fields are then writable, so a tap that moves
 * the focus from a row to the form starts its input at once and the keyboard stays up, as between rows (#961
 * d94ca117); a read-only field would start it a frame late, after the keyboard went down. A field that is not focused
 * still takes no typing ([ScheduleListFormEdit]'s accepted values).
 * @param titleFirstLineHeight the height in pixels of one line of title text, to centre the first line on the
 * decoration, as the Content row.
 *
 * @author Thalys
 */
@Composable
internal fun ScheduleListFormRow(
    form: ScheduleListFormEdit,
    bottomLine: FormBottomLine,
    footer: Boolean,
    listEditing: Boolean,
    theme: ScheduleListTheme,
    titleFirstLineHeight: Int,
    resources: ScheduleListFormResources,
    modifier: Modifier = Modifier,
) {
    val rowFocused = form.rowFocused
    val fieldsReadOnly = rowFocused.not() && listEditing.not()
    val noteVisible = form.noteVisible
    // The note shows with text or while the form is focused (the View's registerEditNoteVisibility). Derived, so
    // typing invalidates nothing here until the target flips; hiding waits, so moving between fields does not blink.
    val noteTarget by remember(form) {
        derivedStateOf { scheduleListContentNoteVisible(note = form.note.text, rowFocused = form.rowFocused) }
    }
    if (noteTarget != noteVisible) {
        LaunchedEffect(form, noteTarget) {
            if (noteTarget.not()) delay(ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS)
            form.noteVisible = noteTarget
        }
    }
    // Shown at once in the frame the target turns on, as the View's collectWithHiddenDebounce shows at once; the
    // effects only keep a hidden target shown for the wait.
    val noteShown = scheduleListFormShownWithHideWait(target = noteTarget, keptByWait = noteVisible)
    val bottomSpaceShown = footer &&
        scheduleListFormShownWithHideWait(target = rowFocused, keptByWait = form.bottomSpaceVisible)
    if (footer && rowFocused != form.bottomSpaceVisible) {
        // The footer's space below the form while it is focused (FooterFormViewHolder), hidden with the same wait.
        LaunchedEffect(form, rowFocused) {
            if (rowFocused.not()) delay(ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS)
            form.bottomSpaceVisible = rowFocused
        }
    }
    val titleFocusRequester = remember { FocusRequester() }
    val noteFocusRequester = remember { FocusRequester() }
    val currentNoteShown by rememberUpdatedState(noteShown)
    // Next moves only to a composed note; the note composes in the frame the form takes focus.
    val moveToNote: () -> Unit = remember(noteFocusRequester) {
        { if (currentNoteShown) noteFocusRequester.requestFocus() }
    }
    val titleValue: () -> TextFieldValue = remember(form) { { form.title } }
    val noteValue: () -> TextFieldValue = remember(form) { { form.note } }
    val onTitleValueChange: (TextFieldValue) -> Unit = remember(form, moveToNote) {
        { value -> if (form.onTitleValueChange(value)) moveToNote() }
    }
    val onTitleFocusChanged: (Boolean) -> Unit = remember(form) {
        { focused -> form.onFieldFocusChanged(ScheduleListEditField.Title, focused) }
    }
    val onNoteValueChange: (TextFieldValue) -> Unit = remember(form) { { value -> form.onNoteValueChange(value) } }
    val onNoteFocusChanged: (Boolean) -> Unit = remember(form) {
        { focused -> form.onFieldFocusChanged(ScheduleListEditField.Note, focused) }
    }
    val titleKeyboardActions = remember(moveToNote) { KeyboardActions(onNext = { moveToNote() }) }
    val canFocus: () -> Boolean = remember(form) { form::canFocus }
    val shouldGuardPress: () -> Boolean = remember(form) { form::shouldGuardPress }
    val setPressGuarded: (Boolean) -> Unit = remember(form) { { guarded -> form.pressGuarded = guarded } }
    val colors = PlaneatTheme.colors
    val lineColor = colors.bgLine1
    val textEndPadding = if (rowFocused) resources.touchableSize else resources.horizontalPaddingMedium

    val fields: @Composable (Modifier) -> Unit = { fieldsModifier ->
        Layout(
            modifier = fieldsModifier,
            content = {
                DashedCircle(
                    color = colors.content3Hint,
                    resources = resources,
                    modifier = Modifier
                        .layoutId(FormSlot.Deco)
                        .testTag("image_completeDeco")
                )
                FormTextField(
                    value = titleValue,
                    onValueChange = onTitleValueChange,
                    onFocusChanged = onTitleFocusChanged,
                    style = PlaneatTheme.typography.bodyLarge,
                    color = colors.content1,
                    readOnly = fieldsReadOnly,
                    canFocus = canFocus,
                    focusRequester = titleFocusRequester,
                    shouldGuardPress = shouldGuardPress,
                    setPressGuarded = setPressGuarded,
                    muteHaptics = rowFocused.not(),
                    // The View's title: Enter is the Next action (raw input type without multi-line), the text wraps.
                    keyboardOptions = TitleKeyboardOptions,
                    keyboardActions = titleKeyboardActions,
                    modifier = Modifier
                        .layoutId(FormSlot.Title)
                        .testTag("edittext_title")
                )
                if (noteShown) {
                    FormTextField(
                        value = noteValue,
                        onValueChange = onNoteValueChange,
                        onFocusChanged = onNoteFocusChanged,
                        style = PlaneatTheme.typography.bodyMedium,
                        color = colors.content2,
                        readOnly = fieldsReadOnly,
                        canFocus = canFocus,
                        focusRequester = noteFocusRequester,
                        shouldGuardPress = shouldGuardPress,
                        setPressGuarded = setPressGuarded,
                        muteHaptics = rowFocused.not(),
                        // The View's note: multi-line, so Enter inserts a line break.
                        keyboardOptions = KeyboardOptions.Default,
                        keyboardActions = KeyboardActions.Default,
                        hint = resources.addNoteHint,
                        hintColor = colors.content2Hint,
                        modifier = Modifier
                            .layoutId(FormSlot.Note)
                            .testTag("edittext_note")
                    )
                }
                if (rowFocused) {
                    FormInfoIcon(
                        theme = theme,
                        resources = resources,
                        modifier = Modifier.layoutId(FormSlot.Info)
                    )
                }
                when (bottomLine) {
                    FormBottomLine.Type1 -> Box(
                        modifier = Modifier
                            .layoutId(FormSlot.Line1)
                            .testTag("view_line1")
                            .drawBehind { drawRect(lineColor) }
                    )
                    FormBottomLine.Type2 -> Box(
                        modifier = Modifier
                            .layoutId(FormSlot.Line2)
                            .testTag("view_line2")
                            .drawBehind { drawRect(lineColor) }
                    )
                    FormBottomLine.None -> Unit
                }
            }
        ) { measurables, constraints ->
            val buttonSizePx = resources.touchableSize.roundToPx()
            val dataStartPx = resources.dataStart.roundToPx()
            val textWidth = (constraints.maxWidth - dataStartPx - textEndPadding.roundToPx()).coerceAtLeast(0)
            val textConstraints = Constraints(minWidth = textWidth, maxWidth = textWidth)
            fun measure(id: FormSlot, measureConstraints: Constraints): Placeable? =
                measurables.firstOrNull { it.layoutId == id }?.measure(measureConstraints)

            val deco = measure(FormSlot.Deco, Constraints.fixed(buttonSizePx, buttonSizePx))
            val info = measure(FormSlot.Info, Constraints.fixed(buttonSizePx, buttonSizePx))
            val titleField = measure(FormSlot.Title, textConstraints)
            val noteField = measure(FormSlot.Note, textConstraints)

            // The title's first line is centred on the touchable box, as the View's baseline on its guide button.
            val titleBox = scheduleListContentTitleBox(
                centerY = buttonSizePx / 2f,
                minHeight = resources.titleMinHeight.toPx(),
                textHeight = titleField?.height?.toFloat() ?: 0f,
                firstLineHeight = titleFirstLineHeight.toFloat()
            )
            var bottom = titleBox.top + titleBox.height
            val noteTop = noteField?.let { placeable ->
                (bottom + TextGap.toPx()).also { bottom = it + placeable.height }
            }
            val lineMarginPx = LineMargin.roundToPx()
            val lineHeightPx = max(1, LineThickness.roundToPx())
            val lastTextBottom = bottom.roundToInt()
            val lineTop = lastTextBottom + lineMarginPx
            val line1 = measure(
                FormSlot.Line1,
                Constraints.fixed((constraints.maxWidth - dataStartPx).coerceAtLeast(0), lineHeightPx)
            )
            val line2 = measure(FormSlot.Line2, Constraints.fixed(constraints.maxWidth, lineHeightPx))
            val height = scheduleListFormHeight(
                minHeight = buttonSizePx,
                lastTextBottom = lastTextBottom,
                lineShown = line1 != null || line2 != null,
                lineMargin = lineMarginPx,
                lineHeight = lineHeightPx
            ).coerceIn(constraints.minHeight, constraints.maxHeight)

            layout(constraints.maxWidth, height) {
                // The decoration ends at the data start, as the View's complete decoration on its guideline.
                deco?.placeRelative(x = dataStartPx - buttonSizePx, y = 0)
                info?.placeRelative(x = constraints.maxWidth - buttonSizePx, y = 0)
                titleField?.placeRelative(x = dataStartPx, y = titleBox.textTop.roundToInt())
                if (noteField != null && noteTop != null) {
                    noteField.placeRelative(x = dataStartPx, y = noteTop.roundToInt())
                }
                line1?.placeRelative(x = dataStartPx, y = lineTop)
                line2?.placeRelative(x = 0, y = lineTop)
            }
        }
    }

    val editModifier = remember(form) {
        Modifier
            .bringIntoViewRequester(form.bringIntoViewRequester)
            .onSizeChanged { size -> form.height = size.height }
    }
    val focusGroupModifier = remember(form) {
        Modifier.scheduleListEditFocusGroup(onFocusChanged = form::onRowFocusChanged)
    }
    if (footer) {
        // The whole footer is brought into view, so its space shows above the keyboard too.
        Column(modifier = modifier.then(editModifier)) {
            fields(
                Modifier
                    .testTag("layout_form")
                    .then(focusGroupModifier)
            )
            if (bottomSpaceShown) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FooterBottomSpace)
                        .testTag("view_bottomPadding")
                )
            }
        }
    } else {
        fields(modifier.then(editModifier).then(focusGroupModifier))
    }
}

/**
 * The View's `image_completeDeco` (`checkbox_schedule_add`): a dashed ring of `schedule_check_size` inside the
 * touchable box with `schedule_checkbox_padding`, stroke `schedule_check_external_dither`, dash 2 dp, gap 1 dp. Not in
 * accessibility (`importantForAccessibility="no"`).
 */
@Composable
private fun DashedCircle(
    color: Color,
    resources: ScheduleListFormResources,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(resources.touchableSize)
            // The stroke and its dash effect are made once per size, not on every frame the list draws.
            .drawWithCache {
                val strokeWidth = resources.checkStrokeWidth.toPx()
                // A shape drawable insets its stroke by half its width, inside the padded bounds.
                val radius = size.minDimension / 2 - resources.checkPadding.toPx() - strokeWidth / 2
                val stroke = Stroke(
                    width = strokeWidth,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(DashWidth.toPx(), DashGap.toPx()))
                )
                onDrawBehind {
                    if (radius > 0f) drawCircle(color = color, radius = radius, center = center, style = stroke)
                }
            }
    )
}

/**
 * The form's `button_info`: shown only while the form is focused, tinted with the theme point colour, and not
 * clickable (D24), as the Content row's.
 */
@Composable
private fun FormInfoIcon(
    theme: ScheduleListTheme,
    resources: ScheduleListFormResources,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(DrawableIds.ic_info),
        contentDescription = null,
        colorFilter = ColorFilter.tint(theme.pointColor()),
        modifier = modifier
            .size(resources.touchableSize)
            .testTag("button_info")
            .semantics { contentDescription = resources.infoLabel }
            .padding(InfoPadding)
    )
}

/**
 * A form text field, as the Content row's: a `BasicTextField` read-only while nothing in the list is focused, with
 * the cursor colour of the design system. The value is read here through [value], so typing recomposes this field
 * only.
 *
 * @param canFocus read when the field asks for focus, so a press guard set since the last composition already refuses
 * it ([scheduleListFormPressGuard]).
 * @param focusRequester the field's requester; the press guard focuses the field with it when a long press lifts.
 * @param muteHaptics no haptic for the field's own long press: the form is not focused, and the View's form gives none.
 * After such a long press the field's floating toolbar is held back too ([HeldBackTextToolbar]) until the next long
 * press on the field.
 */
@Composable
private fun FormTextField(
    value: () -> TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    style: TextStyle,
    color: Color,
    readOnly: Boolean,
    canFocus: () -> Boolean,
    focusRequester: FocusRequester,
    shouldGuardPress: () -> Boolean,
    setPressGuarded: (Boolean) -> Unit,
    muteHaptics: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    modifier: Modifier = Modifier,
    hint: String? = null,
    hintColor: Color = Color.Unspecified,
) {
    val currentOnFocusChanged by rememberUpdatedState(onFocusChanged)
    val currentCanFocus by rememberUpdatedState(canFocus)
    val onLongPressRelease: () -> Unit = remember(focusRequester) { { focusRequester.requestFocus() } }
    // The field's long press ran without focus, and its selection shows the floating toolbar when it ends; the View's
    // form shows none after a long press, so the toolbar is held back until the next long press on the field. The
    // toolbar comes from the text context menu when it is on (filterTextContextMenuComponents) and from the text
    // toolbar otherwise (HeldBackTextToolbar).
    val platformTextToolbar = LocalTextToolbar.current
    val textToolbar = remember(platformTextToolbar) { HeldBackTextToolbar(platformTextToolbar) }
    val onLongPressLift: () -> Unit = remember(textToolbar) { { textToolbar.heldBack = true } }
    val onUnguardedLongPress: () -> Unit = remember(textToolbar) { { textToolbar.heldBack = false } }
    val currentValue = value()
    // Paragraph direction from the text, as the View EditText (FIRST_STRONG) and the Content row's fields: Latin or
    // Hangul text stays left-aligned under an RTL layout.
    val textStyle = remember(style, color) { style.copy(color = color, textDirection = TextDirection.Content) }
    val haptics = if (muteHaptics) NoHapticFeedback else LocalHapticFeedback.current
    CompositionLocalProvider(LocalHapticFeedback provides haptics, LocalTextToolbar provides textToolbar) {
        PlaneatTextField(
            value = currentValue,
            onValueChange = onValueChange,
            modifier = modifier
                .focusRequester(focusRequester)
                .scheduleListFormPressGuard(
                    shouldGuard = shouldGuardPress,
                    setGuarded = setPressGuarded,
                    onLongPressLift = onLongPressLift,
                    onLongPressRelease = onLongPressRelease,
                    onUnguardedLongPress = onUnguardedLongPress
                )
                .filterTextContextMenuComponents { textToolbar.heldBack.not() }
                .focusProperties { this.canFocus = currentCanFocus() }
                .onFocusChanged { state ->
                    if (state.isFocused.not()) textToolbar.heldBack = false
                    currentOnFocusChanged(state.isFocused)
                },
            readOnly = readOnly,
            textStyle = textStyle,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            // One call site for the inner field, so the first typed character does not rebuild its layout and cursor.
            decorationBox = { innerTextField ->
                Box {
                    if (hint != null && currentValue.text.isEmpty()) {
                        // As wide as the field, so the text's own direction places it: a Box alone puts it at the
                        // layout's start, the right edge under an RTL layout, where the View keeps Latin and Hangul
                        // hints left (#961 abe074d7).
                        Text(
                            text = hint,
                            modifier = Modifier.fillMaxWidth(),
                            style = textStyle,
                            color = hintColor
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

/**
 * Strings and dimensions of the forms, read once for the list instead of in every form that scrolls in. Sizes come
 * from the dimension resources the View layout uses.
 *
 * @author Thalys
 */
@Immutable
internal class ScheduleListFormResources(
    val touchableSize: Dp,
    val dataStart: Dp,
    val checkPadding: Dp,
    val checkStrokeWidth: Dp,
    val titleMinHeight: Dp,
    val horizontalPaddingMedium: Dp,
    val addNoteHint: String,
    val infoLabel: String,
    val newPlanTitle: String,
)

@Composable
internal fun rememberScheduleListFormResources(): ScheduleListFormResources {
    val touchableSize = dimensionResource(R.dimen.schedule_checkbox_touchable_size)
    val dataStart = dimensionResource(R.dimen.schedule_data_start)
    val checkPadding = dimensionResource(R.dimen.schedule_checkbox_padding)
    val checkStrokeWidth = dimensionResource(R.dimen.schedule_check_external_dither)
    val titleMinHeight = dimensionResource(R.dimen.schedule_check_size)
    val horizontalPaddingMedium = dimensionResource(DimenIds.horizontal_padding_medium)
    val addNoteHint = stringResource(StringIds.add_note)
    val infoLabel = stringResource(StringIds.content_description_info)
    val newPlanTitle = stringResource(StringIds.new_plan)
    return remember(
        touchableSize,
        dataStart,
        checkPadding,
        checkStrokeWidth,
        titleMinHeight,
        horizontalPaddingMedium,
        addNoteHint,
        infoLabel,
        newPlanTitle
    ) {
        ScheduleListFormResources(
            touchableSize = touchableSize,
            dataStart = dataStart,
            checkPadding = checkPadding,
            checkStrokeWidth = checkStrokeWidth,
            titleMinHeight = titleMinHeight,
            horizontalPaddingMedium = horizontalPaddingMedium,
            addNoteHint = addNoteHint,
            infoLabel = infoLabel,
            newPlanTitle = newPlanTitle,
        )
    }
}

private enum class FormSlot { Deco, Title, Note, Info, Line1, Line2 }

private val TitleKeyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)

// From the View form layout and the shape drawable checkbox_schedule_add.
private val InfoPadding = 11.5.dp
private val TextGap = 2.dp
private val LineMargin = 15.dp
private val LineThickness = 0.5.dp
private val DashWidth = 2.dp
private val DashGap = 1.dp
private val FooterBottomSpace = 50.dp

/** A haptic feedback that does nothing, for a form field's long press while the form is not focused. */
private object NoHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

/**
 * The text toolbar of a form field: [heldBack] after a long press on the field while the form was not focused, until
 * the next long press on the field or a focus loss. The View's form shows no toolbar after such a long press (#963
 * device recheck), while the text field's long press shows it when it ends. Otherwise every call goes to [delegate].
 */
private class HeldBackTextToolbar(private val delegate: TextToolbar) : TextToolbar {
    private var heldBackState by mutableStateOf(false)

    var heldBack: Boolean
        get() = heldBackState
        set(value) {
            heldBackState = value
            if (value) delegate.hide()
        }

    override val status: TextToolbarStatus
        get() = if (heldBack) TextToolbarStatus.Hidden else delegate.status

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
        onAutofillRequested: (() -> Unit)?,
    ) {
        if (heldBack) return
        delegate.showMenu(
            rect = rect,
            onCopyRequested = onCopyRequested,
            onPasteRequested = onPasteRequested,
            onCutRequested = onCutRequested,
            onSelectAllRequested = onSelectAllRequested,
            onAutofillRequested = onAutofillRequested
        )
    }

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) {
        if (heldBack) return
        delegate.showMenu(
            rect = rect,
            onCopyRequested = onCopyRequested,
            onPasteRequested = onPasteRequested,
            onCutRequested = onCutRequested,
            onSelectAllRequested = onSelectAllRequested
        )
    }

    override fun hide() {
        delegate.hide()
    }
}
