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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.component.bottomappbar.ui.BottomAppbarDefaults
import com.nlab.reminder.core.component.displayformat.ui.tagDisplayText
import com.nlab.reminder.core.component.schedulelist.ScheduleListResource
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListLinkThumbnailHeights
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentDetailText
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentDetailVisible
import com.nlab.reminder.core.component.schedulelist.ui.content.ClearableCompletedScheduleItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleTimingDisplayFormatter
import com.nlab.reminder.core.component.schedulelist.ui.content.format
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.designsystem.theme.DimenIds
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme
import com.nlab.reminder.core.ui.LocalTimeZone
import kotlin.time.Instant

/**
 * One row of the Compose schedule list.
 *
 * Group headers show only their title until #967, and forms are empty until #963.
 *
 * @param isCompletionChecked the synced completion state of a Content row (the item's own value until the first
 * sync). Read through `derivedStateOf`, so a change for one schedule recomposes only its row.
 * @param isSelected the synced selection of a Content row (the item's own value until the first selection sync),
 * read through `derivedStateOf` like [isCompletionChecked].
<<<<<<< HEAD
 * @param onSelectionPress a press on a Content row's selection button.
 * @param selectionFraction the selection fraction of a Content row (#957), animated by the list and read only in
 * layout and drawing.
||||||| ef567832
 * @param onSelectionPress a press on a Content row's selection button.
=======
 * @param onSelectionPress a touch press on a Content row's selection button.
 * @param onSelectionClick the accessibility click (TalkBack's double tap) on a Content row's selection button.
>>>>>>> origin/feature/issue966
 * @param linkThumbnailHeights the fixed link thumbnail heights of the list (#966), shared with the drag mirror.
 * @param rowDragging this row is dragged (or settles after the drop).
 * @param listDragging a row of the list is dragged or settles.
 * @param isMirror this is the drag mirror, drawn in the overlay (#956): the same composable with the same values, so
 * a row must keep what it shows in its parameters, not in state only the list's copy has. Side effects that belong
 * to the list's copy (focus, scrolling into view) are skipped for the mirror.
 */
@Composable
internal fun ScheduleListLazyItem(
    item: ScheduleListItem,
    theme: ScheduleListTheme,
    selectionMode: Boolean,
    isCompletionChecked: (ScheduleListItem.Content) -> Boolean,
    isSelected: (ScheduleListItem.Content) -> Boolean,
    onSelectionPress: (ScheduleListItem.Content) -> Unit,
<<<<<<< HEAD
    selectionFraction: () -> Float,
||||||| ef567832
=======
    onSelectionClick: (ScheduleListItem.Content) -> Unit,
>>>>>>> origin/feature/issue966
    linkThumbnailHeights: ScheduleListLinkThumbnailHeights<ScheduleId>,
    timingFormatter: ScheduleTimingDisplayFormatter,
    entryAt: Instant,
    titleFirstLineHeight: Int,
    rowDragging: Boolean,
    listDragging: Boolean,
    isMirror: Boolean,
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
            val currentOnSelectionPress by rememberUpdatedState(onSelectionPress)
            val currentOnSelectionClick by rememberUpdatedState(onSelectionClick)
            val schedule = item.resource.schedule
            val detailVisible = scheduleListContentDetailVisible(
                hasTiming = schedule.timing != null,
                tagCount = schedule.tags.size
            )
            // Only the id is captured, so the remembered lambda stays the same while the plan changes elsewhere.
            val scheduleId = schedule.id
            val linkCard: (@Composable (Modifier, () -> Int) -> Unit)? = schedule.link?.let { link ->
                @Composable { cardModifier: Modifier, textCardWidth: () -> Int ->
                    ScheduleListLinkCard(
                        url = link.rawLink.value,
                        title = schedule.linkMetadata?.title?.value,
                        imageUrl = schedule.linkMetadata?.imageUrl?.value,
                        thumbnailHeight = { width -> linkThumbnailHeights.heightOf(key = scheduleId, width = width) },
                        textCardWidth = textCardWidth,
                        modifier = cardModifier
                    )
                }
            }
            ScheduleListContentRow(
                title = schedule.title.value,
                note = schedule.note?.value,
                detailText = if (detailVisible) {
                    rememberDetailText(
                        schedule = schedule,
                        completionChecked = completionChecked,
                        timingFormatter = timingFormatter,
                        entryAt = entryAt
                    )
                } else "",
                detailVisible = detailVisible,
                isLineVisible = item.isLineVisible,
                completionChecked = completionChecked,
                selectionMode = selectionMode,
                selected = selected,
                onSelectionPress = { currentOnSelectionPress(item) },
<<<<<<< HEAD
                selectionFraction = selectionFraction,
||||||| ef567832
=======
                onSelectionClick = { currentOnSelectionClick(item) },
>>>>>>> origin/feature/issue966
                linkCard = linkCard,
                rowDragging = rowDragging,
                listDragging = listDragging,
                isMirror = isMirror,
                theme = theme,
                titleFirstLineHeight = titleFirstLineHeight,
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
 * The detail line as plain text, as the View writes it (D3 of #954). The completion state is the synced one, as the
 * View's `bindCompleted`. #964 replaces this with precomputed, styled text.
 */
@Composable
private fun rememberDetailText(
    schedule: ScheduleListResource,
    completionChecked: Boolean,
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
}
