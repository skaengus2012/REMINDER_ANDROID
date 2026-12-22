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

import kotlin.math.max
import kotlin.math.min

/*
 * Selection mode layout rules of the Compose Content row (#955), taken from the View row
 * (`layout_schedule_adapter_item_content.xml`, `ContentSelectionAnimDelegate`). Sizes are in any one unit (pixels in
 * the row), so the rules stay plain numbers. Horizontal values are measured from the row start and mirrored by
 * `placeRelative` in RTL.
 */

/**
 * Where the selection mode elements sit for one selection fraction.
 *
 * @property completeStart the start of the complete button.
 * @property completeAlpha the alpha of the complete button.
 * @property selectionStart the start of the selection button; negative while it is outside the row.
 * @property selectionAlpha the alpha of the selection button.
 * @property handleEndInset how far the drag handle starts before the row end; 0 while it is just past the end.
 * @property handleAlpha the alpha of the drag handle.
 * @property linkCardEndPadding the space after the link card (#966), the View's `guideline_extraContentEnd`.
 *
 * @author Thalys
 */
internal data class ScheduleListContentSelectionGeometry(
    val completeStart: Float,
    val completeAlpha: Float,
    val selectionStart: Float,
    val selectionAlpha: Float,
    val handleEndInset: Float,
    val handleAlpha: Float,
    val linkCardEndPadding: Float,
) {
    /** The start of the drag handle in a row [rowWidth] wide. */
    fun handleStart(rowWidth: Float): Float = rowWidth - handleEndInset
}

/**
 * The selection mode geometry for [fraction], from 0 (normal) to 1 (selection mode); values outside are clamped.
 * Every value moves linearly, as the View's animators do, so the transition (#957) animates only the fraction.
 *
 * - The complete button ends at [dataStart] and moves [completeShift] towards the end while it fades out (the View's
 *   `translationX` to `schedule_data_start_complete_selection`). #957 clips what passes [dataStart], as the View's
 *   `view_complete_overlay` hides it.
 * - The selection button starts just before the row start and moves [dataStart] in, so it ends at [dataStart] where
 *   the complete button was.
 * - The drag handle starts just past the row end and moves [buttonSize] in.
 * - The link card end moves from [linkCardEndPadding] to [selectionLinkCardEndPadding].
 */
internal fun scheduleListContentSelectionGeometryOf(
    fraction: Float,
    buttonSize: Float,
    dataStart: Float,
    completeShift: Float,
    linkCardEndPadding: Float,
    selectionLinkCardEndPadding: Float,
): ScheduleListContentSelectionGeometry {
    val f = fraction.coerceIn(0f, 1f)
    return ScheduleListContentSelectionGeometry(
        completeStart = dataStart - buttonSize + completeShift * f,
        completeAlpha = scheduleListContentCompleteAlphaOf(f),
        selectionStart = -buttonSize + dataStart * f,
        selectionAlpha = scheduleListContentSelectionAlphaOf(f),
        handleEndInset = buttonSize * f,
        handleAlpha = scheduleListContentSelectionAlphaOf(f),
        linkCardEndPadding = linkCardEndPadding + (selectionLinkCardEndPadding - linkCardEndPadding) * f,
    )
}

/** The complete button's alpha for [fraction] (clamped to 0 to 1), without building the whole geometry. */
internal fun scheduleListContentCompleteAlphaOf(fraction: Float): Float = 1f - fraction.coerceIn(0f, 1f)

/** The selection button's and drag handle's alpha for [fraction] (clamped to 0 to 1). */
internal fun scheduleListContentSelectionAlphaOf(fraction: Float): Float = fraction.coerceIn(0f, 1f)

/**
 * Whether the complete button is composed: outside selection mode, and in it until the fraction reaches 1. Reading
 * the target [selectionMode] too means a transition (#957) composes or drops it in the pass that changes the mode,
 * not in extra passes when the fraction crosses 0 or 1.
 */
internal fun scheduleListContentCompleteShown(selectionMode: Boolean, fraction: Float): Boolean =
    selectionMode.not() || fraction < 1f

/**
 * Whether the selection button and drag handle are composed: in selection mode, and outside it until the fraction
 * reaches 0. See [scheduleListContentCompleteShown] for why the target mode is read too.
 */
internal fun scheduleListContentSelectionShown(selectionMode: Boolean, fraction: Float): Boolean =
    selectionMode || fraction > 0f

/**
 * The target selection fraction: 1 in selection mode, 0 outside. The transition (#957) animates towards it; a row
 * composed for the first time starts at it, so the first state, a row scrolled in and a rotation show the final layout.
 */
internal fun scheduleListContentSelectionFraction(selectionMode: Boolean): Float = if (selectionMode) 1f else 0f

/**
 * The top of the selection button: centred between the row top and the top of the bottom line (the View constrains
 * it to the parent top and `view_line`), and never above the row.
 */
internal fun scheduleListContentSelectionButtonTop(lineTop: Float, buttonSize: Float): Float =
    max(0f, (lineTop - buttonSize) / 2)

/**
 * The top of the drag handle: centred in the whole row (the View constrains it to the parent top and bottom).
 */
internal fun scheduleListContentHandleTop(rowHeight: Float, buttonSize: Float): Float = (rowHeight - buttonSize) / 2

/**
 * The width of the link card (#966): from [dataStart] to [endPadding] before the row end, at most [maxWidth] (the
 * View's `layout_constraintWidth_max`, the card staying at the start), never below 0.
 */
internal fun scheduleListContentLinkCardWidth(
    rowWidth: Float,
    dataStart: Float,
    endPadding: Float,
    maxWidth: Float,
): Float = min(maxWidth, max(0f, rowWidth - dataStart - endPadding))

/**
 * Whether a selection element is composed: always in the mode it belongs to ([inMode]), and in the other mode only
 * while the transition (#957) still shows it ([visible]: its alpha is above 0). Composing it from the mode change
 * itself, not from the first frame its alpha leaves 0, keeps that frame free of a new composition. [visible] is read
 * only outside the element's mode, so a composition observes the fading side alone, which changes only at its end.
 * Input and semantics follow the mode.
 */
internal inline fun scheduleListContentSlotComposed(inMode: Boolean, visible: () -> Boolean): Boolean =
    inMode || visible()

/**
 * How much of the complete button, placed at [completeStart], is drawn: the part before [dataStart], clamped to
 * 0..[buttonSize]. The View's `view_complete_overlay` (`bg_2`, from the data start to 96 dp, from the row top to the
 * line) hides the rest while the button moves towards the end (#957); the button is always above the line, and nothing
 * else of the row is drawn under the overlay, so clipping the button is the same.
 */
internal fun scheduleListContentCompleteVisibleWidth(completeStart: Int, buttonSize: Int, dataStart: Int): Int =
    (dataStart - completeStart).coerceIn(0, buttonSize)

/**
 * A horizontal clip in an element's own drawing coordinates, which are not mirrored in RTL.
 *
 * @author Thalys
 */
internal data class ScheduleListContentClip(val left: Float, val right: Float)

/**
 * The clip that keeps [visibleWidth] of an element [width] wide on its start side: the left in LTR, the right in RTL.
 */
internal fun scheduleListContentStartClip(visibleWidth: Float, width: Float, isLtr: Boolean): ScheduleListContentClip =
    if (isLtr) ScheduleListContentClip(left = 0f, right = visibleWidth)
    else ScheduleListContentClip(left = width - visibleWidth, right = width)

/**
 * What a row's selection fraction does when its target changes (#957).
 *
 * @author Thalys
 */
internal enum class ScheduleListContentSelectionTransition {
    /** The 250 ms transition from the current value. */
    Animate,

    /** The target at once. */
    Snap,

    /** Nothing: the fraction is already at the target. */
    None,
}

/**
 * The transition of a row whose fraction is [value] towards [target]. Only a row shown in the list ([rowShown])
 * animates; a composed row that is not shown (prefetched, kept for reuse) takes the target at once, as the View applies
 * the final state to a ViewHolder that is not attached. The first run ([firstRun]), when the row's composition is
 * first applied, also takes the target at once: the row has never been drawn, which a composition paused and resumed
 * across a mode change can otherwise animate. [rowShown] is asked only when the fraction is away from the target after
 * the first run.
 */
internal inline fun scheduleListContentSelectionTransitionOf(
    firstRun: Boolean,
    rowShown: () -> Boolean,
    value: Float,
    target: Float,
): ScheduleListContentSelectionTransition = when {
    value == target -> ScheduleListContentSelectionTransition.None
    firstRun -> ScheduleListContentSelectionTransition.Snap
    rowShown() -> ScheduleListContentSelectionTransition.Animate
    else -> ScheduleListContentSelectionTransition.Snap
}
