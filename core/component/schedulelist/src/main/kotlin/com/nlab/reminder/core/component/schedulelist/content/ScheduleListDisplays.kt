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

import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItemsAdaptation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * What the lazy schedule list shows.
 *
 * @author Thalys
 */
internal sealed class ScheduleListDisplay {
    /** Nothing is shown: the items are not ready yet. */
    data object Hidden : ScheduleListDisplay()

    /**
     * [items] are shown with [keys] (see [scheduleListItemKeys]), worked out off the main thread. When
     * [restoreScrollPosition] is true, the first visible position from before this update is kept (an undo replay
     * puts the same rows back and the list must not move). An undo replay usually brings the same [items] instance
     * with a new [replayStamp], so the stamp tells a new replay from the same display collected again.
     */
    data class Shown(
        val items: List<ScheduleListItem>,
        val keys: List<Any>,
        val replayStamp: Long,
        val restoreScrollPosition: Boolean,
    ) : ScheduleListDisplay() {
        /** The keys of [items] (`scheduleListItemKeys`), computed once per shown list. */
        val keys: List<String> by lazy(LazyThreadSafetyMode.NONE) { scheduleListItemKeys(items) }
    }
}

/**
 * Turns adaptations into what the list shows, with the rules of the View list:
 * - An adaptation with the same replay stamp and equal items as the previous one is skipped.
 * - [ScheduleListItemsAdaptation.Absent] hides the list.
 * - An adaptation whose replay stamp is greater than 0 is an undo replay: it is shown after [replayDelay], so the
 *   revert is smooth, and the scroll position is restored. A newer adaptation during the wait replaces it.
 *
 * Unlike the View list, a replay is shown at once and without restore when [isShown] says the list shows nothing
 * (for example the first items after a rotation): there is nothing to revert. [isShown] is read from the caller's
 * state, so the answer stays right when the flow is collected again (for example after returning from the
 * background). It is best effort: the caller's state is written a dispatch later, so two adaptations within that
 * moment may see the older answer.
 *
 * @author Thalys
 */
internal fun Flow<ScheduleListItemsAdaptation>.toScheduleListDisplays(
    isShown: () -> Boolean,
    replayDelay: Duration = 500.milliseconds,
): Flow<ScheduleListDisplay> = distinctUntilChanged { prev, next ->
    if (prev is ScheduleListItemsAdaptation.Exist && next is ScheduleListItemsAdaptation.Exist) {
        prev.replayStamp == next.replayStamp && prev.items.value == next.items.value
    } else {
        prev == next
    }
}.mapLatest { adaptation ->
    when (adaptation) {
        is ScheduleListItemsAdaptation.Absent -> ScheduleListDisplay.Hidden
        is ScheduleListItemsAdaptation.Exist -> {
            val isReplay = adaptation.replayStamp > 0 && isShown()
            if (isReplay) {
                delay(replayDelay)
            }
            ScheduleListDisplay.Shown(
                items = adaptation.items,
                keys = scheduleListItemKeys(adaptation.items),
                replayStamp = adaptation.replayStamp,
                restoreScrollPosition = isReplay
            )
        }
    }
}
