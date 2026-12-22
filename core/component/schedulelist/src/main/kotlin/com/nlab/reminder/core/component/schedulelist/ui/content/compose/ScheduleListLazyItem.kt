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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
<<<<<<< HEAD
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.AnnotatedString
||||||| 254e86158
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
=======
import androidx.compose.ui.unit.Dp
>>>>>>> origin/feature/issue954
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.component.bottomappbar.ui.BottomAppbarDefaults
import com.nlab.reminder.core.component.schedulelist.ScheduleListResource
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailText
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentDetailVisible
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDetailStyledText
import com.nlab.reminder.core.component.schedulelist.ui.content.ClearableCompletedScheduleItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.data.model.ScheduleTiming
<<<<<<< HEAD
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.designsystem.theme.DimenIds
||||||| 254e86158
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleTimingDisplayFormatter
import com.nlab.reminder.core.component.schedulelist.ui.content.format
import com.nlab.reminder.core.designsystem.theme.DimenIds
=======
>>>>>>> origin/feature/issue954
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
<<<<<<< HEAD
 * @param detailText the detail text of a Content row, built off the main thread with the shown items (#964); null
 * when there is none.
 * @param buildDetailTextNow builds a detail text on the main thread when a row that shows a detail has no [detailText].
||||||| 254e86158
=======
 * @param timingTextOf the timing text of a schedule, by completion. Built once for the list, so rows read no
 * composition locals.
 *
 * @author Thalys
>>>>>>> origin/feature/issue954
 */
@Composable
internal fun ScheduleListLazyItem(
    item: ScheduleListItem,
    theme: ScheduleListTheme,
    horizontalPadding: Dp,
    selectionMode: Boolean,
    isCompletionChecked: (ScheduleListItem.Content) -> Boolean,
<<<<<<< HEAD
    detailText: ScheduleListDetailText?,
    buildDetailTextNow: (ScheduleTiming?, List<Tag>) -> ScheduleListDetailText,
||||||| 254e86158
    timingFormatter: ScheduleTimingDisplayFormatter,
    entryAt: Instant,
=======
    timingTextOf: (ScheduleTiming?, Boolean) -> String,
>>>>>>> origin/feature/issue954
    titleFirstLineHeight: Int,
    contentRowResources: ScheduleListContentRowResources,
    onCompletedSchedulesCleanupRequested: () -> Unit,
    modifier: Modifier = Modifier,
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
            val schedule = item.resource.schedule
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
<<<<<<< HEAD
                        detailText = detailText,
                        buildDetailTextNow = buildDetailTextNow
||||||| 254e86158
                        timingFormatter = timingFormatter,
                        entryAt = entryAt
=======
                        timingTextOf = timingTextOf
>>>>>>> origin/feature/issue954
                    )
                } else EmptyDetailText,
                detailVisible = detailVisible,
                isLineVisible = item.isLineVisible,
                completionChecked = completionChecked,
                selectionMode = selectionMode,
                theme = theme,
                titleFirstLineHeight = titleFirstLineHeight,
                resources = contentRowResources,
                modifier = modifier
            )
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
||||||| 254e86158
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
>>>>>>> origin/feature/issue954
}

private val EmptyDetailText = AnnotatedString("")
