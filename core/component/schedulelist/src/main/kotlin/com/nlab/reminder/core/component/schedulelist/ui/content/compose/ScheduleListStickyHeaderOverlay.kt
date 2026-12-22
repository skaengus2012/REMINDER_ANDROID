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

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import com.nlab.reminder.core.component.schedulelist.content.scheduleListStickyHeaderIndex
import com.nlab.reminder.core.component.schedulelist.content.scheduleListStickyHeaderIndices
import com.nlab.reminder.core.component.schedulelist.content.scheduleListStickyHeaderOffset
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem

/**
 * The header of the first visible row, pinned at the top of the list, as `StickyHeaderHelper` does for the View list.
 * The next header pushes it up.
 *
 * - It recomposes only when the pinned header changes; scrolling only moves it, in the placement step. A new pinned
 *   header therefore shows one frame after the first visible row changes; the push-up offset uses the newest rows.
 * - It takes taps and long presses, so no row under it is clicked or focused (the View list lets them through, an
 *   intended difference). A drag that starts on it scrolls and flings the list through [listState], and the stretch
 *   is drawn by the list through the shared [overscrollEffect].
 * - The test tag is the View container's id, so the Maestro flows find it in both lists.
 *
 * TODO #961: keep a focused text field below the sticky header when the list brings it into view.
 * FIXME #956: the pinned header while a row is dragged (out of scope here, as in the View list).
 *
 * @author Thalys
 */
@Composable
internal fun ScheduleListStickyHeaderOverlay(
    items: List<ScheduleListItem>,
    listState: LazyListState,
    overscrollEffect: OverscrollEffect?,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val headerIndices = remember(items) { scheduleListStickyHeaderIndices(items) }
    val stickyIndex by remember(headerIndices, listState) {
        derivedStateOf {
            scheduleListStickyHeaderIndex(
                headerIndices = headerIndices,
                firstVisibleIndex = listState.firstVisibleItemIndex
            )
        }
    }
    val index = stickyIndex ?: return
    val headerModifier = modifier
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
                // Read while placing, so a scroll only moves the header.
                val visibleItems = listState.layoutInfo.visibleItemsInfo
                // With a layer, a push-up only moves the layer instead of redrawing the parent.
                placeable.placeWithLayer(
                    x = 0,
                    y = scheduleListStickyHeaderOffset(
                        stickyIndex = index,
                        headerIndices = headerIndices,
                        visibleRowCount = visibleItems.size,
                        indexAt = { visibleItems[it].index },
                        offsetAt = { visibleItems[it].offset },
                        stickyHeight = placeable.height
                    )
                )
            }
        }
        .testTag("container_stickyHeader")
        .scrollable(
            state = listState,
            orientation = Orientation.Vertical,
            overscrollEffect = overscrollEffect,
            // A drag down shows earlier rows, as on the list itself.
            reverseDirection = true
        )
    // The modifiers sit on a Box that stays while the pinned header changes kind, so a drag that started on the
    // header keeps going (and flings) when a group header hands over to a sub group header or back.
    Box(modifier = headerModifier) {
        when (val header = items.getOrNull(index)) {
            is ScheduleListItem.GroupHeader -> GroupHeaderRow(
                title = header.title,
                subTitle = header.subTitle,
                horizontalPadding = horizontalPadding
            )
            is ScheduleListItem.SubGroupHeader -> SubGroupHeaderRow(
                title = header.title,
                horizontalPadding = horizontalPadding
            )
            else -> Unit
        }
    }
}
