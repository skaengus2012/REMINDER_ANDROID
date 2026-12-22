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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
<<<<<<< HEAD
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.AnnotatedString
||||||| 9b416655
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
=======
import androidx.compose.ui.unit.Dp
>>>>>>> origin/feature/issue959
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.component.bottomappbar.ui.BottomAppbarDefaults
import com.nlab.reminder.core.component.schedulelist.ScheduleListResource
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailText
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentDetailVisible
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDetailStyledText
import com.nlab.reminder.core.component.schedulelist.ui.content.ClearableCompletedScheduleItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
<<<<<<< HEAD
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.designsystem.theme.DimenIds
||||||| 9b416655
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleTimingDisplayFormatter
import com.nlab.reminder.core.component.schedulelist.ui.content.format
import com.nlab.reminder.core.designsystem.theme.DimenIds
=======
import com.nlab.reminder.core.data.model.ScheduleTiming
>>>>>>> origin/feature/issue959
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme

/**
 * One row of the Compose schedule list.
 *
 * Group headers show only their title until #967, and forms are empty until #963. Values that every row shares,
 * such as [horizontalPadding], are read once by the list and passed in, so a row that is composed while scrolling
 * reads no resource or composition local for them.
 *
 * @param isCompletionChecked the synced completion state of a Content row (the item's own value until the first
 * sync). Read through `derivedStateOf`, so a change for one schedule recomposes only its row.
 * @param detailText the detail text of a Content row, built off the main thread with the shown items (#964); null
 * when there is none.
 * @param buildDetailTextNow builds a detail text on the main thread when a row that shows a detail has no [detailText].
 * @param isSelected the synced selection of a Content row (the item's own value until the first selection sync),
 * read through `derivedStateOf` like [isCompletionChecked].
 * @param onSelectionPress a DOWN on a Content row's selection button, with its pointer (#959).
 * @param onSelectionClick the accessibility click (TalkBack's double tap) on a Content row's selection button.
 * @param onHandlePress a DOWN on a Content row's drag handle, with its pointer (#958).
 * @param rowDragging this row is dragged (or settles after the drop).
 * @param listDragging a row of the list is dragged or settles.
 * @param isMirror this is the drag mirror, drawn in the overlay (#956): the same composable with the same values, so
 * a row must keep what it shows in its parameters, not in state only the list's copy has. Side effects that belong
 * to the list's copy (focus, scrolling into view) are skipped for the mirror.
<<<<<<< HEAD
 * @param onCompletionToggle called with a Content row's schedule and its new completion on a tap of its complete
 * button (#965). Keep it the same instance, so rows are not recomposed for a new lambda.
 * @param swipeOffset the swipe offset of a Content row (#960), read only in drawing and placement.
 * @param swiping the row's clamp is not closed; the clamp is composed behind the row only then.
 * @param onClampDetailsClick a tap on the clamp's details button, with the row's schedule.
 * @param onClampDeleteClick a tap on the clamp's delete button, with the row's schedule.
||||||| 9b416655
=======
 * @param timingTextOf the timing text of a schedule, by completion. Built once for the list, so rows read no
 * composition locals.
 *
 * @author Thalys
>>>>>>> origin/feature/issue959
 */
@Composable
internal fun ScheduleListLazyItem(
    item: ScheduleListItem,
    theme: ScheduleListTheme,
    horizontalPadding: Dp,
    selectionMode: Boolean,
    isCompletionChecked: (ScheduleListItem.Content) -> Boolean,
    isSelected: (ScheduleListItem.Content) -> Boolean,
    onSelectionPress: (PointerId) -> Unit,
    onSelectionClick: (ScheduleListItem.Content) -> Unit,
    onHandlePress: (PointerId) -> Unit,
<<<<<<< HEAD
    detailText: ScheduleListDetailText?,
    buildDetailTextNow: (ScheduleTiming?, List<Tag>) -> ScheduleListDetailText,
||||||| 9b416655
    timingFormatter: ScheduleTimingDisplayFormatter,
    entryAt: Instant,
=======
    timingTextOf: (ScheduleTiming?, Boolean) -> String,
>>>>>>> origin/feature/issue959
    titleFirstLineHeight: Int,
    rowDragging: Boolean,
    listDragging: Boolean,
    isMirror: Boolean,
<<<<<<< HEAD
    onCompletionToggle: (ScheduleId, Boolean) -> Unit,
||||||| 9b416655
=======
    contentRowResources: ScheduleListContentRowResources,
>>>>>>> origin/feature/issue959
    onCompletedSchedulesCleanupRequested: () -> Unit,
    modifier: Modifier = Modifier,
    swipeOffset: () -> Float = { 0f },
    swiping: Boolean = false,
    onClampDetailsClick: (ScheduleId) -> Unit = {},
    onClampDeleteClick: (ScheduleId) -> Unit = {},
) {
    when (item) {
        is ScheduleListItem.Headline -> Headline(
            text = item.text,
            theme = theme,
            horizontalPadding = horizontalPadding,
            modifier = modifier
        )
        is ScheduleListItem.HeadlinePadding -> Spacer(modifier = modifier.fillMaxWidth().height(15.dp))
        is ScheduleListItem.BottomAppbarPadding -> Spacer(
            modifier = modifier
                .fillMaxWidth()
                .height(BottomAppbarDefaults.Height)
        )
        is ScheduleListItem.ClearableCompletedSubHeadline -> ClearableCompletedScheduleItem(
            completedScheduleCount = item.completedScheduleCount,
            onClearClicked = onCompletedSchedulesCleanupRequested,
            modifier = modifier
        )
        is ScheduleListItem.Content -> {
            // Read once, so the derived state is observed once per composition.
            val completionChecked = remember(item, isCompletionChecked) {
                derivedStateOf { isCompletionChecked(item) }
            }.value
            val selected = remember(item, isSelected) { derivedStateOf { isSelected(item) } }.value
            val currentOnSelectionClick by rememberUpdatedState(onSelectionClick)
            val schedule = item.resource.schedule
            val onRowCompletionToggle: (Boolean) -> Unit = remember(schedule.id, onCompletionToggle) {
                { targetCompleted -> onCompletionToggle(schedule.id, targetCompleted) }
            }
            val detailVisible = scheduleListContentDetailVisible(
                hasTiming = schedule.timing != null,
                tagCount = schedule.tags.size
            )
<<<<<<< HEAD
            // The clamp sits behind the row, which moves over it (#960); the mirror never shows it.
            Box(modifier = modifier) {
                if (swiping && isMirror.not()) {
                    val onDetailsClick: () -> Unit = remember(schedule.id, onClampDetailsClick) {
                        { onClampDetailsClick(schedule.id) }
                    }
                    val onDeleteClick: () -> Unit = remember(schedule.id, onClampDeleteClick) {
                        { onClampDeleteClick(schedule.id) }
                    }
                    ScheduleListSwipeClamp(
                        offset = swipeOffset,
                        onDetailsClick = onDetailsClick,
                        onDeleteClick = onDeleteClick,
                        modifier = Modifier.matchParentSize()
||||||| 9b416655
            ScheduleListContentRow(
                title = schedule.title.value,
                note = schedule.note?.value,
                detailText = if (detailVisible) {
                    rememberDetailText(
                        schedule = schedule,
                        completionChecked = completionChecked,
                        timingFormatter = timingFormatter,
                        entryAt = entryAt
=======
            ScheduleListContentRow(
                title = schedule.title.value,
                note = schedule.note?.value,
                detailText = if (detailVisible) {
                    rememberDetailText(
                        schedule = schedule,
                        completionChecked = completionChecked,
                        timingTextOf = timingTextOf
>>>>>>> origin/feature/issue959
                    )
<<<<<<< HEAD
                }
                ScheduleListContentRow(
                    title = schedule.title.value,
                    note = schedule.note?.value,
                    detailText = if (detailVisible) {
                        rememberDetailText(
                            schedule = schedule,
                            completionChecked = completionChecked,
                            detailText = detailText,
                            buildDetailTextNow = buildDetailTextNow
                        )
                    } else EmptyDetailText,
                    detailVisible = detailVisible,
                    isLineVisible = item.isLineVisible,
                    completionChecked = completionChecked,
                    selectionMode = selectionMode,
                    selected = selected,
                    onSelectionPress = onSelectionPress,
                    onSelectionClick = { currentOnSelectionClick(item) },
                    onHandlePress = onHandlePress,
                    rowDragging = rowDragging,
                    listDragging = listDragging,
                    isMirror = isMirror,
                    theme = theme,
                    titleFirstLineHeight = titleFirstLineHeight,
                    onCompletionToggle = onRowCompletionToggle,
                    swiping = swiping,
                    // Moved in drawing only, so a swipe neither recomposes nor measures the row.
                    modifier = if (swiping) Modifier.graphicsLayer { translationX = swipeOffset() } else Modifier
                )
            }
||||||| 9b416655
                } else "",
                detailVisible = detailVisible,
                isLineVisible = item.isLineVisible,
                completionChecked = completionChecked,
                selectionMode = selectionMode,
                selected = selected,
                onSelectionPress = onSelectionPress,
                onSelectionClick = { currentOnSelectionClick(item) },
                onHandlePress = onHandlePress,
                rowDragging = rowDragging,
                listDragging = listDragging,
                isMirror = isMirror,
                theme = theme,
                titleFirstLineHeight = titleFirstLineHeight,
                modifier = modifier
            )
=======
                } else "",
                detailVisible = detailVisible,
                isLineVisible = item.isLineVisible,
                completionChecked = completionChecked,
                selectionMode = selectionMode,
                selected = selected,
                onSelectionPress = onSelectionPress,
                onSelectionClick = { currentOnSelectionClick(item) },
                onHandlePress = onHandlePress,
                rowDragging = rowDragging,
                listDragging = listDragging,
                isMirror = isMirror,
                theme = theme,
                titleFirstLineHeight = titleFirstLineHeight,
                resources = contentRowResources,
                modifier = modifier
            )
>>>>>>> origin/feature/issue959
        }
        is ScheduleListItem.GroupHeader -> TemporaryTitleRow(
            title = item.title,
            horizontalPadding = horizontalPadding,
            modifier = modifier
        )
        is ScheduleListItem.SubGroupHeader -> TemporaryTitleRow(
            title = item.title.toString(),
            horizontalPadding = horizontalPadding,
            modifier = modifier
        )
        is ScheduleListItem.Form,
        is ScheduleListItem.FooterForm -> Spacer(modifier = modifier.fillMaxWidth())
    }
}

@Composable
private fun Headline(
    text: String,
    theme: ScheduleListTheme,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        text = text,
        color = theme.pointColor(),
        style = PlaneatTheme.typography.titleXlarge
    )
}

@Composable
private fun TemporaryTitleRow(
    title: String,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        text = title,
        color = PlaneatTheme.colors.content1,
        style = PlaneatTheme.typography.bodyLarge
    )
}

/**
 * The detail line of [schedule] (#964): the text built off the main thread, with its colours added here, so a row
 * that scrolls back in only adds colours. The completion state is the synced one, as the View's `bindCompleted`.
 */
@Composable
private fun rememberDetailText(
    schedule: ScheduleListResource,
    completionChecked: Boolean,
<<<<<<< HEAD
    detailText: ScheduleListDetailText?,
    buildDetailTextNow: (ScheduleTiming?, List<Tag>) -> ScheduleListDetailText,
): AnnotatedString {
    val detail = detailText ?: remember(schedule.timing, schedule.tags) {
        // A miss would mean the texts and the items were not published together; building here keeps the row right.
        buildDetailTextNow(schedule.timing, schedule.tags)
    }
    val overdueColor = PlaneatTheme.colors.red1
    val tagColor = PlaneatTheme.colors.point1Sub
    return remember(detail, completionChecked, overdueColor, tagColor) {
        scheduleListDetailStyledText(
            detail = detail,
            completed = completionChecked,
            overdueColor = overdueColor,
            tagColor = tagColor
        )
    }
||||||| 9b416655
    timingFormatter: ScheduleTimingDisplayFormatter,
    entryAt: Instant,
): String {
    val context = LocalContext.current
    val timeZone = LocalTimeZone.current
    return remember(schedule.timing, schedule.tags, completionChecked, timingFormatter, timeZone, entryAt) {
        scheduleListContentDetailText(
            timingText = timingFormatter.format(
                context = context,
                scheduleTiming = schedule.timing,
                timeZone = timeZone,
                entryAt = entryAt,
                completed = completionChecked
            ).toString(),
            tagTexts = schedule.tags.map(::tagDisplayText)
        )
    }
=======
    timingTextOf: (ScheduleTiming?, Boolean) -> String,
): String = remember(schedule.timing, schedule.tags, completionChecked, timingTextOf) {
    scheduleListContentDetailText(
        timingText = timingTextOf(schedule.timing, completionChecked),
        tagTexts = schedule.tags.map(::tagDisplayText)
    )
>>>>>>> origin/feature/issue959
}

private val EmptyDetailText = AnnotatedString("")
