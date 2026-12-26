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

/**
 * The scale of a dragged row that needs it ([scheduleListDragScaleNeeded]): the row shrinks to [targetHeight]
 * (150 dp), never grows.
 *
 * @param rowHeight the laid-out, unscaled height of the row.
 *
 * @author Thalys
 */
internal fun scheduleListDragScale(rowHeight: Int, targetHeight: Float): Float =
    if (rowHeight <= 0) 1f else (targetHeight / rowHeight).coerceAtMost(1f)

/**
 * How far the mirror's unscaled frame sits below the dragged row's drawn top.
 *
 * The View places the mirror at `getLocationInWindow` of the hidden original, which is scaled by [scale] about its
 * centre and so starts `rowHeight / 2 * (1 - scale)` lower, minus a quarter of the row's height. Rows that do not
 * scale are placed at the drawn top.
 */
internal fun scheduleListDragMirrorOffsetY(rowHeight: Int, scale: Float, scaleNeeded: Boolean): Float =
    if (scaleNeeded) rowHeight / 2f * (1f - scale) - rowHeight / 4f else 0f

/**
 * How far the mirror's unscaled frame sits from the finger's sideways travel, fixed when the drag starts.
 *
 * The View's `dragXOffset`: the mirror, scaled about its centre, is centred on the touch, or starts at the list start
 * or ends at the list end when centring would push it out. Without scale this is 0, so the mirror follows the
 * finger's travel only.
 *
 * @param touchX where the finger touched when the drag started, from the list start.
 * @param width the width of the mirror's unscaled frame (the list width).
 */
internal fun scheduleListDragMirrorOffsetX(touchX: Float, width: Int, scale: Float): Float {
    val scaledWidth = width * scale
    val scaledLeft = touchX - scaledWidth / 2f
    val dragXOffset = if (scaledLeft < 0f) {
        width / 2f + scaledLeft
    } else {
        width / 2f + (scaledLeft + scaledWidth - width).coerceAtLeast(0f)
    }
    return touchX - dragXOffset
}

/** `OvershootInterpolator` with its default tension of 2, as the View scales a dragged row. */
internal fun overshootEasing(fraction: Float): Float {
    val t = fraction - 1f
    return t * t * ((OVERSHOOT_TENSION + 1f) * t + OVERSHOOT_TENSION) + 1f
}

private const val OVERSHOOT_TENSION = 2f
