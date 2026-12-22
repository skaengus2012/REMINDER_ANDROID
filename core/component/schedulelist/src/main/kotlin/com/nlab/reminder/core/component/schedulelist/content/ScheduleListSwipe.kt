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

package com.nlab.reminder.core.component.schedulelist.content

import com.nlab.reminder.core.component.schedulelist.ScheduleListResource
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import kotlin.math.absoluteValue
import kotlin.math.max
import kotlin.math.min

/**
 * The rules of the swipe clamp (#960), as `ScheduleListItemTouchCallback` and `SwipeableViewHolderDelegate` of the View
 * list apply them. Offsets are absolute translations, as the View's `translationX`: negative (content moves left) in a
 * left-to-right layout, positive in a right-to-left one.
 *
 * @author Thalys
 */
internal object ScheduleListSwipeRules {
    /** The clamp may be pulled to 1.75 times its width (`maxClampSwipeWidthMultiplier`). */
    const val MAX_CLAMP_MULTIPLIER = 1.75f

    /** On release the clamp opens when at least half of it shows (`clampSwipeThreshold`). */
    const val OPEN_THRESHOLD = 0.5f

    /** Open and close run 250 ms (`SWIPE_CANCEL_ANIMATE_DURATION`). */
    const val ANIMATION_DURATION_MILLIS = 250

    /** A close waits 100 ms first, so a touch that opens the clamp again does not see it shrink at once. */
    const val CLOSE_DELAY_MILLIS = 100
}

/**
 * The offset while a finger swipes: half the finger's travel ([dragX], from the DOWN, as `ItemTouchHelper`'s dX) added
 * to [pivot], the offset when the swipe started, so a swipe goes on from where the row was. Clamped between closed and
 * [ScheduleListSwipeRules.MAX_CLAMP_MULTIPLIER] times [clampWidth] on the side the clamp opens to.
 *
 * Unlike the View, moving back shrinks the offset, so a swipe back closes the clamp (#932 D20: no ratchet).
 */
internal fun scheduleListSwipeOffset(pivot: Float, dragX: Float, clampWidth: Float, isRtl: Boolean): Float {
    val maxWidth = clampWidth * ScheduleListSwipeRules.MAX_CLAMP_MULTIPLIER
    val adjusted = dragX / 2f + pivot
    return if (isRtl) max(0f, min(adjusted, maxWidth)) else min(0f, max(adjusted, -maxWidth))
}

/**
 * Where a released row settles: open (the full [clampWidth] on its side) when at least
 * [ScheduleListSwipeRules.OPEN_THRESHOLD] of the clamp shows, closed (0) otherwise. The speed of the finger does not
 * matter: the View's swipe threshold 2 and an escape velocity above the velocity cap never let a row be swiped away.
 */
internal fun scheduleListSwipeSettleTarget(offset: Float, clampWidth: Float, isRtl: Boolean): Float = when {
    clampWidth <= 0f -> 0f
    offset.absoluteValue >= clampWidth * ScheduleListSwipeRules.OPEN_THRESHOLD -> if (isRtl) clampWidth else -clampWidth
    else -> 0f
}

/** What a finger's travel since its DOWN says about a swipe. */
internal enum class ScheduleListSwipeAxis {
    /** Still within the touch slop on both axes. */
    Undecided,

    /** Past the slop and more horizontal than vertical: a swipe may start. */
    Horizontal,

    /** Past the slop and not more horizontal: the list scrolls, and no swipe starts in this gesture. */
    Vertical,
}

/**
 * `ItemTouchHelper.checkSelectForSwipe`: undecided while both [dx] and [dy] are under [touchSlop]; then a swipe only
 * when the travel is strictly more horizontal than vertical.
 */
internal fun scheduleListSwipeAxisOf(dx: Float, dy: Float, touchSlop: Float): ScheduleListSwipeAxis {
    val absDx = dx.absoluteValue
    val absDy = dy.absoluteValue
    return when {
        absDx < touchSlop && absDy < touchSlop -> ScheduleListSwipeAxis.Undecided
        absDx > absDy -> ScheduleListSwipeAxis.Horizontal
        else -> ScheduleListSwipeAxis.Vertical
    }
}

/**
 * Whether a DOWN at [touchX] (row pixels from its left edge) lands on the uncovered clamp of a row at [offset], as
 * `isTouchInClampArea`. Such a DOWN keeps the clamp open, so its buttons can be pressed.
 */
internal fun scheduleListSwipeInClampArea(offset: Float, rowWidth: Int, touchX: Float, isRtl: Boolean): Boolean = when {
    offset == 0f -> false
    isRtl -> touchX < offset
    else -> touchX > rowWidth + offset
}

/*
 * Where the clamp's two buttons sit for an offset, in pixels from the row's start edge (its left edge left-to-right;
 * mirrored for right-to-left), as `SwipeableViewHolderDelegate.onSwipe`: both slide in from the end edge, the details
 * button twice as fast as the delete button, and the backgrounds widen only when pulled past the open width. Three
 * functions returning floats, so drawing and placement allocate nothing per frame.
 *
 * The View: translationX = (clampWidth - (left - clampLeft)) * (1 - fraction), with the details background at the
 * clamp's left and the delete background one button further. `buttonWidth` is the width of one button (60 dp); the
 * clamp is two buttons wide.
 */

/** The start of the details button and its background, for [offset] in a row [rowWidth] wide. */
internal fun scheduleListSwipeDetailsStart(offset: Float, rowWidth: Float, buttonWidth: Float): Float {
    val clampWidth = buttonWidth * 2f
    return rowWidth - clampWidth + clampWidth * (1f - scheduleListSwipeFraction(offset, buttonWidth))
}

/** The start of the delete button and its background, for [offset] in a row [rowWidth] wide. */
internal fun scheduleListSwipeDeleteStart(offset: Float, rowWidth: Float, buttonWidth: Float): Float =
    rowWidth - buttonWidth + buttonWidth * (1f - scheduleListSwipeFraction(offset, buttonWidth))

/** The width of each background for [offset]: the button width, scaled by the pulled fraction past 1. */
internal fun scheduleListSwipeBackgroundWidth(offset: Float, buttonWidth: Float): Float =
    buttonWidth * max(scheduleListSwipeFraction(offset, buttonWidth), 1f)

private fun scheduleListSwipeFraction(offset: Float, buttonWidth: Float): Float {
    val clampWidth = buttonWidth * 2f
    return if (clampWidth > 0f) offset.absoluteValue / clampWidth else 0f
}

/**
 * `DecelerateInterpolator(2.5)`, the clamp's open animation: `1 - (1 - t)^5`.
 */
internal fun scheduleListSwipeOpenEasing(fraction: Float): Float {
    val inverse = 1f - fraction
    return 1f - inverse * inverse * inverse * inverse * inverse
}

/** `AccelerateInterpolator()`, the clamp's close animation: `t^2`. */
internal fun scheduleListSwipeCloseEasing(fraction: Float): Float = fraction * fraction

/**
 * Whether a swipe may start on [item] (#960), checked when the finger passes the touch slop: only a schedule row,
 * only while no drag runs or settles and drag-to-select does not own the gesture, not when the gesture's DOWN stopped
 * a scroll (the View's RecyclerView is then dragging), and only when the contract allows it
 * ([ScheduleListContentInteraction.canStartSwipe]: not in selection mode, no range selection, the detail not focused,
 * no completion waiting to apply and no delete running, #822).
 */
internal fun scheduleListCanStartSwipe(
    item: ScheduleListItem?,
    reorderIdle: Boolean,
    dragSelectOwnsGesture: Boolean,
    scrollingAtDown: Boolean,
    conditions: ScheduleListContentConditions,
): Boolean = item is ScheduleListItem.Content
    && reorderIdle
    && dragSelectOwnsGesture.not()
    && scrollingAtDown.not()
    && scheduleListContentInteractionOf(conditions.copy(listDragging = false)).canStartSwipe

/**
 * The delete part of #822: a delete runs while the row whose delete button was pressed ([deletingKeys]) is still
 * there, and also, for every row, while such a row has left the list ([shownKeys]) but still fades out, because rows
 * then move into its place.
 */
internal fun scheduleListSwipeDeleteRunning(
    key: Any,
    deletingKeys: Set<Any>,
    shownKeys: Collection<Any>,
): Boolean =
    key in deletingKeys || deletingKeys.any { it !in shownKeys }

/**
 * The rows of [candidates] (rows with a clamp or a pressed delete, and the row a finger swipes) whose clamp drops at
 * once when [newItems] replace [previousItems]: a row whose schedule changed, as the View replaces the ViewHolder of a
 * changed schedule (`areContentsTheSame` compares the schedule only), and the swiped row when it left the list, which
 * ends that swipe as a detached ViewHolder does. A row that left the list otherwise keeps its clamp while it fades out;
 * it drops when it leaves the composition.
 *
 * Runs on the main thread when a list arrives, so it takes the keys built with each list off the main thread
 * ([previousKeys], [newKeys], index for index with the items) and looks up only the candidates, usually one or two.
 *
 * @param swipingKey the row a finger swipes, or `null`.
 */
internal fun scheduleListSwipeKeysToReset(
    candidates: Collection<Any>,
    swipingKey: Any?,
    previousItems: List<ScheduleListItem>,
    previousKeys: List<Any>,
    newItems: List<ScheduleListItem>,
    newKeys: List<Any>,
): Set<Any> {
    if (candidates.isEmpty() && swipingKey == null) return emptySet()
    val keys = HashSet<Any>()
    candidates.forEach { key ->
        val previous = scheduleOf(key, previousItems, previousKeys)
        val new = scheduleOf(key, newItems, newKeys)
        if (previous != null && new != null && previous != new) keys += key
    }
    if (swipingKey != null && scheduleOf(swipingKey, newItems, newKeys) == null) keys += swipingKey
    return keys
}

private fun scheduleOf(key: Any, items: List<ScheduleListItem>, keys: List<Any>): ScheduleListResource? {
    val item = items.getOrNull(keys.indexOf(key)) as? ScheduleListItem.Content ?: return null
    return item.resource.schedule
}
