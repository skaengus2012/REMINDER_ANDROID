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
<<<<<<< HEAD
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.platform.LocalContext
||||||| 254e8615
import androidx.compose.ui.platform.LocalContext
=======
>>>>>>> origin/feature/issue965
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.component.bottomappbar.ui.BottomAppbarDefaults
import com.nlab.reminder.core.component.schedulelist.ScheduleListResource
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailText
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailTexts
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentCompletionPending
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentDetailVisible
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDetailStyledText
import com.nlab.reminder.core.component.schedulelist.ui.content.ClearableCompletedScheduleItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.designsystem.theme.DimenIds
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme

/**
 * One row of the Compose schedule list.
 *
 * Group headers show only their title until #967, and forms are empty until #963.
 *
 * @param isCompletionChecked the synced completion state of a Content row (the item's own value until the first
 * sync). Read through `derivedStateOf`, so a change for one schedule recomposes only its row.
<<<<<<< HEAD
 * @param isSelected the synced selection of a Content row (the item's own value until the first selection sync),
 * read through `derivedStateOf` like [isCompletionChecked].
 * @param onSelectionPress a DOWN on a Content row's selection button, with its pointer (#959).
 * @param onSelectionClick the accessibility click of a Content row's selection button (#955).
 * @param onHandlePress a DOWN on a Content row's drag handle, with its pointer (#958).
 * @param rowDragging this row is dragged (or settles after the drop).
 * @param listDragging a row of the list is dragged or settles.
 * @param isMirror this is the drag mirror, drawn in the overlay (#956): the same composable with the same values, so
 * a row must keep what it shows in its parameters, not in state only the list's copy has. Side effects that belong
 * to the list's copy (focus, scrolling into view) are skipped for the mirror.
||||||| 254e8615
=======
 * @param detailTexts the detail texts built off the main thread for the shown items (#964).
 * @param buildDetailTextNow builds a detail text on the main thread when [detailTexts] has none for a row.
 * @param onCompletionToggle called with a Content row's schedule and its new completion on a tap of its complete
 * button (#965). Keep it the same instance, so rows are not recomposed for a new lambda.
>>>>>>> origin/feature/issue965
 */
@Composable
internal fun ScheduleListLazyItem(
    item: ScheduleListItem,
    theme: ScheduleListTheme,
    selectionMode: Boolean,
    isCompletionChecked: (ScheduleListItem.Content) -> Boolean,
<<<<<<< HEAD
    isSelected: (ScheduleListItem.Content) -> Boolean,
    onSelectionPress: (PointerId) -> Unit,
    onSelectionClick: (ScheduleListItem.Content) -> Unit,
    onHandlePress: (PointerId) -> Unit,
    timingFormatter: ScheduleTimingDisplayFormatter,
    entryAt: Instant,
||||||| 254e8615
    timingFormatter: ScheduleTimingDisplayFormatter,
    entryAt: Instant,
=======
    detailTexts: ScheduleListDetailTexts,
    buildDetailTextNow: (ScheduleTiming?, List<Tag>) -> ScheduleListDetailText,
>>>>>>> origin/feature/issue965
    titleFirstLineHeight: Int,
<<<<<<< HEAD
    rowDragging: Boolean,
    listDragging: Boolean,
    isMirror: Boolean,
||||||| 254e8615
=======
    onCompletionToggle: (ScheduleId, Boolean) -> Unit,
>>>>>>> origin/feature/issue965
    onCompletedSchedulesCleanupRequested: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (item) {
        is ScheduleListItem.Headline -> Headline(text = item.text, theme = theme, modifier = modifier)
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
            val completionChecked by remember(item, isCompletionChecked) {
                derivedStateOf { isCompletionChecked(item) }
            }
            val selected by remember(item, isSelected) { derivedStateOf { isSelected(item) } }
            val currentOnSelectionClick by rememberUpdatedState(onSelectionClick)
            val schedule = item.resource.schedule
            val onRowCompletionToggle: (Boolean) -> Unit = remember(schedule.id, onCompletionToggle) {
                { targetCompleted -> onCompletionToggle(schedule.id, targetCompleted) }
            }
            val detailVisible = scheduleListContentDetailVisible(
                hasTiming = schedule.timing != null,
                tagCount = schedule.tags.size
            )
            ScheduleListContentRow(
                title = schedule.title.value,
                note = schedule.note?.value,
                detailText = if (detailVisible) {
                    rememberDetailText(
                        schedule = schedule,
                        completionChecked = completionChecked,
                        detailTexts = detailTexts,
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
                completionPending = scheduleListContentCompletionPending(
                    completionChecked = completionChecked,
                    savedComplete = schedule.isComplete
                ),
                onCompletionToggle = onRowCompletionToggle,
                modifier = modifier
            )
        }
        is ScheduleListItem.GroupHeader -> TemporaryTitleRow(title = item.title, modifier = modifier)
        is ScheduleListItem.SubGroupHeader -> TemporaryTitleRow(title = item.title.toString(), modifier = modifier)
        is ScheduleListItem.Form,
        is ScheduleListItem.FooterForm -> Spacer(modifier = modifier.fillMaxWidth())
    }
}

@Composable
private fun Headline(
    text: String,
    theme: ScheduleListTheme,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = dimensionResource(DimenIds.horizontal_padding_medium)),
        text = text,
        color = theme.pointColor(),
        style = PlaneatTheme.typography.titleXlarge
    )
}

@Composable
private fun TemporaryTitleRow(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = dimensionResource(DimenIds.horizontal_padding_medium), vertical = 12.dp),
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
    detailTexts: ScheduleListDetailTexts,
    buildDetailTextNow: (ScheduleTiming?, List<Tag>) -> ScheduleListDetailText,
): AnnotatedString {
    val detail = remember(detailTexts, schedule.id, schedule.timing, schedule.tags) {
        // A miss would mean the texts and the items were not published together; building here keeps the row right.
        detailTexts.find(schedule.id, schedule.timing, schedule.tags)
            ?: buildDetailTextNow(schedule.timing, schedule.tags)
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
}

private val EmptyDetailText = AnnotatedString("")
