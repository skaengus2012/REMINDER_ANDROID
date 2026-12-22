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
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.component.bottomappbar.ui.BottomAppbarDefaults
import com.nlab.reminder.core.component.schedulelist.ui.content.ClearableCompletedScheduleItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme

/**
 * One row of the Compose schedule list.
 *
<<<<<<< HEAD
 * Content rows show only the title until #954, and forms are empty until #963.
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
    horizontalPadding: Dp,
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
<<<<<<< HEAD
        is ScheduleListItem.GroupHeader -> GroupHeaderRow(
            title = item.title,
            subTitle = item.subTitle,
            modifier = modifier
        )
        is ScheduleListItem.SubGroupHeader -> SubGroupHeaderRow(title = item.title, modifier = modifier)
||||||| 6e447702
        is ScheduleListItem.GroupHeader -> TemporaryTitleRow(title = item.title, modifier = modifier)
        is ScheduleListItem.SubGroupHeader -> TemporaryTitleRow(title = item.title.toString(), modifier = modifier)
=======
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

@Composable
@ReadOnlyComposable
private fun ScheduleListTheme.pointColor(): Color = when (this) {
    ScheduleListTheme.Point1 -> PlaneatTheme.colors.point1
    ScheduleListTheme.Point2 -> PlaneatTheme.colors.point2
    ScheduleListTheme.Point3 -> PlaneatTheme.colors.point3
}
