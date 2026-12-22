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
||||||| 6e447702
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
=======
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
>>>>>>> origin/feature/issue953
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.component.bottomappbar.ui.BottomAppbarDefaults
import com.nlab.reminder.core.component.displayformat.ui.tagDisplayText
import com.nlab.reminder.core.component.schedulelist.ScheduleListResource
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentDetailText
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentDetailVisible
import com.nlab.reminder.core.component.schedulelist.ui.content.ClearableCompletedScheduleItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
<<<<<<< HEAD
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.designsystem.theme.DimenIds
||||||| 6e447702
import com.nlab.reminder.core.designsystem.theme.DimenIds
=======
>>>>>>> origin/feature/issue953
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme

/**
 * One row of the Compose schedule list.
 *
<<<<<<< HEAD
 * Group headers show only their title until #967, and forms are empty until #963.
 *
 * @param isCompletionChecked the synced completion state of a Content row (the item's own value until the first
 * sync). Read through `derivedStateOf`, so a change for one schedule recomposes only its row.
 * @param timingTextOf the timing text of a schedule, by completion. Built once for the list, so rows read no
 * composition locals.
||||||| 6e447702
 * Content rows show only the title until #954. Group headers show only their title until #967, and forms are empty
 * until #963.
=======
 * Content rows show only the title until #954. Group headers show only their title until #967, and forms are empty
 * until #963. Values that every row shares, such as [horizontalPadding], are read once by the list and passed in,
 * so a row that is composed while scrolling reads no resource or composition local for them.
>>>>>>> origin/feature/issue953
 *
 * @author Thalys
 */
@Composable
internal fun ScheduleListLazyItem(
    item: ScheduleListItem,
    theme: ScheduleListTheme,
<<<<<<< HEAD
    selectionMode: Boolean,
    isCompletionChecked: (ScheduleListItem.Content) -> Boolean,
    timingTextOf: (ScheduleTiming?, Boolean) -> String,
    titleFirstLineHeight: Int,
    contentRowResources: ScheduleListContentRowResources,
||||||| 6e447702
=======
    horizontalPadding: Dp,
>>>>>>> origin/feature/issue953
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
<<<<<<< HEAD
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
                        timingTextOf = timingTextOf
                    )
                } else "",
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
        is ScheduleListItem.GroupHeader -> TemporaryTitleRow(title = item.title, modifier = modifier)
        is ScheduleListItem.SubGroupHeader -> TemporaryTitleRow(title = item.title.toString(), modifier = modifier)
||||||| 6e447702
        is ScheduleListItem.Content -> TemporaryTitleRow(
            title = item.resource.schedule.title.value,
            modifier = modifier
        )
        is ScheduleListItem.GroupHeader -> TemporaryTitleRow(title = item.title, modifier = modifier)
        is ScheduleListItem.SubGroupHeader -> TemporaryTitleRow(title = item.title.toString(), modifier = modifier)
=======
        is ScheduleListItem.Content -> TemporaryTitleRow(
            title = item.resource.schedule.title.value,
            horizontalPadding = horizontalPadding,
            modifier = modifier
        )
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
>>>>>>> origin/feature/issue953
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
 * The detail line as plain text, as the View writes it (D3 of #954). The completion state is the synced one, as the
 * View's `bindCompleted`. #964 replaces this with precomputed, styled text.
 */
@Composable
private fun rememberDetailText(
    schedule: ScheduleListResource,
    completionChecked: Boolean,
    timingTextOf: (ScheduleTiming?, Boolean) -> String,
): String = remember(schedule.timing, schedule.tags, completionChecked, timingTextOf) {
    scheduleListContentDetailText(
        timingText = timingTextOf(schedule.timing, completionChecked),
        tagTexts = schedule.tags.map(::tagDisplayText)
    )
}
