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

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListSwipeAnimation
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListSwipeAxis
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListSwipeController
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListSwipeRules
import com.nlab.reminder.core.component.schedulelist.content.scheduleListSwipeAxisOf
import com.nlab.reminder.core.component.schedulelist.content.scheduleListSwipeBackgroundWidth
import com.nlab.reminder.core.component.schedulelist.content.scheduleListSwipeCloseEasing
import com.nlab.reminder.core.component.schedulelist.content.scheduleListSwipeDeleteStart
import com.nlab.reminder.core.component.schedulelist.content.scheduleListSwipeDetailsStart
import com.nlab.reminder.core.component.schedulelist.content.scheduleListSwipeInClampArea
import com.nlab.reminder.core.component.schedulelist.content.scheduleListSwipeOpenEasing
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme
import com.nlab.reminder.core.translation.StringIds
import kotlin.math.roundToInt

/** One clamp button: 60 dp (`view_btn_details_bg`, `view_btn_delete_bg`); the clamp is two of them. */
internal val ScheduleListSwipeButtonWidth = 60.dp

/**
 * The clamp behind a swiped row (#960), the View's `layout_schedule_adapter_item_content_clamp`: a details button on
 * `dark_gray1` and a delete button on `red1`, both white `BodySmall` text in the button's medium weight, sliding in
 * from the end edge as the row moves by [offset] ([scheduleListSwipeDetailsStart]). The backgrounds widen only when
 * the row is pulled past the open width. No dim (#932 D21: the View's dim is a `Space` and never draws), and no
 * pressed look, as the View's transparent buttons (the pressed colour of D24 waits for a design change after the
 * baseline).
 *
 * [offset] is read only in drawing and placement, so a moving row neither recomposes nor measures the clamp again.
 * Compose it only while the row is not closed, so TalkBack sees the buttons only when they show, as in the View.
 * Right-to-left layouts mirror it (the View's formula slides them in from the wrong side there).
 */
@Composable
internal fun ScheduleListSwipeClamp(
    offset: () -> Float,
    onDetailsClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOffset by rememberUpdatedState(offset)
    val backgroundWidth: (buttonWidth: Float) -> Float = remember {
        { buttonWidth -> scheduleListSwipeBackgroundWidth(offset = currentOffset(), buttonWidth = buttonWidth) }
    }
    Layout(
        modifier = modifier.testTag("layout_clamp"),
        content = {
            // Each button draws its own background under its text, and the delete button is placed last, so the
            // delete background covers the details text where the two overlap, as the View's child order does.
            ClampButton(
                text = stringResource(StringIds.details),
                testTag = "button_details",
                backgroundColor = PlaneatTheme.colors.darkGray1,
                backgroundWidth = backgroundWidth,
                onClick = onDetailsClick
            )
            ClampButton(
                text = stringResource(StringIds.delete),
                testTag = "button_delete",
                backgroundColor = PlaneatTheme.colors.red1,
                backgroundWidth = backgroundWidth,
                onClick = onDeleteClick
            )
        }
    ) { measurables, constraints ->
        val buttonWidth = ScheduleListSwipeButtonWidth.roundToPx()
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val placeables = measurables.map { it.measure(Constraints.fixed(buttonWidth, height)) }
        layout(width, height) {
            val offset = currentOffset()
            val rowWidth = width.toFloat()
            val buttonWidthPx = buttonWidth.toFloat()
            // Placed relative, so right-to-left mirrors them. The delete button is placed last, so it is drawn over the
            // details button and takes touches where both overlap.
            placeables[0].placeRelative(
                x = scheduleListSwipeDetailsStart(offset, rowWidth, buttonWidthPx).roundToInt(),
                y = 0
            )
            placeables[1].placeRelative(
                x = scheduleListSwipeDeleteStart(offset, rowWidth, buttonWidthPx).roundToInt(),
                y = 0
            )
        }
    }
}

/*
 * The View's clamp buttons are Material3 `Button`s whose `BodySmall` style sets only the size, so the rest of the text
 * comes from the button's own `TextAppearance.Material3.LabelLarge`: the medium weight and its 0.1 sp at 14 sp
 * letter spacing (#960 device check 21: the View text is bolder and slightly wider).
 */
private val ClampButtonFontWeight = FontWeight.Medium
private val ClampButtonLetterSpacing = 0.00714286.em

/**
 * One clamp button with its background, drawn from the button's start edge [backgroundWidth] wide (it takes the
 * button's width in pixels). The background is wider than the button only when the row is pulled past the open width,
 * and then reaches past the button's end edge, as the View's backgrounds scaled with pivotX 0.
 */
@Composable
private fun ClampButton(
    text: String,
    testTag: String,
    backgroundColor: Color,
    backgroundWidth: (buttonWidth: Float) -> Float,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .testTag(testTag)
            .drawBehind {
                val width = backgroundWidth(size.width)
                val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                drawRect(color = backgroundColor, topLeft = Offset(left, 0f), size = Size(width, size.height))
            }
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = PlaneatTheme.colors.white,
            style = PlaneatTheme.typography.bodySmall.copy(
                fontWeight = ClampButtonFontWeight,
                letterSpacing = ClampButtonLetterSpacing
            ),
            textAlign = TextAlign.Center
        )
    }
}

/**
 * The View's clamp animations: open with `DecelerateInterpolator(2.5)` in 250 ms, close with `AccelerateInterpolator`
 * in 250 ms after a 100 ms delay. Both follow the animator duration scale, the delay included, as a `ValueAnimator`.
 */
internal suspend fun animateScheduleListSwipe(
    from: Float,
    to: Float,
    animation: ScheduleListSwipeAnimation,
    onValue: (Float) -> Unit,
) {
    val spec = when (animation) {
        ScheduleListSwipeAnimation.Open -> tween<Float>(
            durationMillis = ScheduleListSwipeRules.ANIMATION_DURATION_MILLIS,
            easing = SwipeOpenEasing
        )
        ScheduleListSwipeAnimation.Close -> tween<Float>(
            durationMillis = ScheduleListSwipeRules.ANIMATION_DURATION_MILLIS,
            delayMillis = ScheduleListSwipeRules.CLOSE_DELAY_MILLIS,
            easing = SwipeCloseEasing
        )
    }
    animate(initialValue = from, targetValue = to, animationSpec = spec) { value, _ -> onValue(value) }
}

private val SwipeOpenEasing = Easing { fraction -> scheduleListSwipeOpenEasing(fraction) }
private val SwipeCloseEasing = Easing { fraction -> scheduleListSwipeCloseEasing(fraction) }

/**
 * The swipe gesture for the whole list (#960), after drag-to-select and the drag (#959 order: drag-to-select, drag,
 * then swipe), reading the `Initial` pass like them.
 *
 * Every first DOWN goes to [ScheduleListSwipeController.onDown] (closes the clamps unless it lands on the uncovered
 * clamp of the row swiped last), without consuming it, so a tap on another row's button still works. A swipe starts
 * as `ItemTouchHelper` starts one: past the touch slop, more horizontal than vertical, on the row under the finger at
 * that moment, when [canStart] allows it, never when the DOWN stopped a scroll, when another detector consumed the
 * change, or when the list already scrolls. A vertical travel past the slop leaves the gesture to the list.
 *
 * After the start, every pointer's changes are consumed until all pointers are up, so the list does not scroll and
 * the row's buttons and fields get nothing. Only the first pointer moves the row (the View follows another pointer
 * when the first one lifts). A cancelled pointer arrives as a release. A swipe that the controller ended (a close of
 * every clamp, a reset) stops following, and the rest of the gesture stays consumed.
 *
 * Callbacks are read when called, so they may change between compositions without restarting the gesture.
 *
 * @param keyAt the key of the row under a y position (list pixels), or `null`.
 * @param rowWidth the width of a row in pixels.
 * @param clampWidth the width of the open clamp in pixels.
 * @param isRtl whether the list is laid out right to left.
 * @param isListScrolling whether the list scrolls now.
 */
internal fun Modifier.scheduleListSwipe(
    controller: () -> ScheduleListSwipeController,
    keyAt: (y: Float) -> Any?,
    rowWidth: () -> Int,
    clampWidth: () -> Float,
    isRtl: () -> Boolean,
    isListScrolling: () -> Boolean,
    canStart: (key: Any, scrollingAtDown: Boolean) -> Boolean,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        // Read before the list's scroll handles the DOWN, which stops a fling.
        val scrollingAtDown = isListScrolling()
        val swipeController = controller()
        val downKey = keyAt(down.position.y)
        swipeController.onDown(
            key = downKey,
            inClampArea = downKey != null && scheduleListSwipeInClampArea(
                offset = swipeController.offsetOf(downKey),
                rowWidth = rowWidth(),
                touchX = down.position.x,
                isRtl = isRtl()
            ),
            scrollingAtDown = scrollingAtDown
        )
        if (scrollingAtDown) return@awaitEachGesture

        val touchSlop = viewConfiguration.touchSlop
        var key: Any? = null
        while (key == null) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null || change.pressed.not() || change.isConsumed || isListScrolling()) {
                return@awaitEachGesture
            }
            val travel = change.position - down.position
            when (scheduleListSwipeAxisOf(dx = travel.x, dy = travel.y, touchSlop = touchSlop)) {
                ScheduleListSwipeAxis.Undecided -> Unit
                ScheduleListSwipeAxis.Vertical -> return@awaitEachGesture
                ScheduleListSwipeAxis.Horizontal -> {
                    val crossingKey = keyAt(change.position.y) ?: return@awaitEachGesture
                    if (canStart(crossingKey, scrollingAtDown).not()) return@awaitEachGesture
                    swipeController.start(crossingKey)
                    swipeController.swipeTo(crossingKey, dragX = travel.x, clampWidth = clampWidth(), isRtl = isRtl())
                    event.changes.forEach { it.consume() }
                    key = crossingKey
                }
            }
        }
        val swipedKey: Any = key ?: return@awaitEachGesture
        var followsPointer = true
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (followsPointer) {
                    val change = event.changes.firstOrNull { it.id == down.id }
                    when {
                        swipeController.swipingKey != swipedKey -> followsPointer = false
                        change == null || change.pressed.not() -> {
                            followsPointer = false
                            swipeController.release(swipedKey, clampWidth = clampWidth(), isRtl = isRtl())
                        }
                        else -> swipeController.swipeTo(
                            swipedKey,
                            dragX = change.position.x - down.position.x,
                            clampWidth = clampWidth(),
                            isRtl = isRtl()
                        )
                    }
                }
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        } finally {
            // The gesture can be restarted while the list stays; release then, so no swipe is left following.
            if (followsPointer && swipeController.swipingKey == swipedKey) {
                swipeController.release(swipedKey, clampWidth = clampWidth(), isRtl = isRtl())
            }
        }
    }
}
