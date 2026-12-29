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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.component.bottomappbar.ui.BottomAppbarDefaults
import com.nlab.reminder.core.component.schedulelist.ScheduleListResource
<<<<<<< HEAD
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailText
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListFormEdit
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListRowEdit
||||||| 0976daf6
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentDetailText
=======
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListLinkThumbnailHeights
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentDetailText
>>>>>>> origin/feature/issue957
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentDetailVisible
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailViewText
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDetailViewTextOf
import com.nlab.reminder.core.component.schedulelist.ui.content.ClearableCompletedScheduleItem
import com.nlab.reminder.core.component.schedulelist.ui.content.FormBottomLine
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme

/**
 * One row of the Compose schedule list.
 *
 * Values that every row shares, such as [horizontalPadding], are read once by the list and passed in, so a row that
 * is composed while scrolling reads no resource or composition local for them.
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
<<<<<<< HEAD
 * @param onHandlePress a DOWN on a Content row's drag handle, with its pointer (#958).
||||||| 0976daf6
=======
 * @param selectionFraction the selection fraction of a Content row (#957), animated by the list and read only in
 * layout and drawing.
 * @param linkThumbnailHeights the fixed link thumbnail heights of the list (#966), shared with the drag mirror.
>>>>>>> origin/feature/issue957
 * @param rowDragging this row is dragged (or settles after the drop).
 * @param listDragging a row of the list is dragged or settles.
 * @param listEditing a row or a form of the list is focused (#961, #963); see `ScheduleListContentRow` and
 * `ScheduleListFormRow`.
 * @param isMirror this is the drag mirror, drawn in the overlay (#956): the same composable with the same values, so
 * a row must keep what it shows in its parameters, not in state only the list's copy has. Side effects that belong
 * to the list's copy (focus, scrolling into view) are skipped for the mirror.
 * @param onCompletionToggle called with a Content row's schedule and its new completion on a tap of its complete
 * button (#965). Keep it the same instance, so rows are not recomposed for a new lambda.
 * @param swipeOffset the swipe offset of a Content row (#960), read only in drawing and placement.
 * @param swiping the row's clamp is not closed; the clamp is composed behind the row only then.
 * @param onClampDetailsClick a tap on the clamp's details button, with the row's schedule.
 * @param onClampDeleteClick a tap on the clamp's delete button, with the row's schedule.
 * @param rowEdit the edit state of a Content row, kept by the list (#961); the mirror gets the dragged row's. Not
 * null for a Content row.
 * @param formEdit the fields of a form, kept by the list (#963). Not null for a form.
 * @param formResources strings and dimensions of the forms, read once for the list.
 *
 * @author Thalys
 */
@Composable
internal fun ScheduleListLazyItem(
    item: ScheduleListItem,
    theme: ScheduleListTheme,
    horizontalPadding: Dp,
    selectionMode: Boolean,
    isCompletionChecked: (ScheduleListItem.Content) -> Boolean,
    isSelected: (ScheduleListItem.Content) -> Boolean,
<<<<<<< HEAD
    onSelectionPress: (PointerId) -> Unit,
||||||| 0976daf6
    onSelectionPress: (ScheduleListItem.Content) -> Unit,
=======
    onSelectionPress: (ScheduleListItem.Content) -> Unit,
    selectionFraction: () -> Float,
>>>>>>> origin/feature/issue957
    onSelectionClick: (ScheduleListItem.Content) -> Unit,
<<<<<<< HEAD
    onHandlePress: (PointerId) -> Unit,
    detailText: ScheduleListDetailText?,
    buildDetailTextNow: (ScheduleTiming?, List<Tag>) -> ScheduleListDetailText,
||||||| 0976daf6
    timingTextOf: (ScheduleTiming?, Boolean) -> String,
=======
    linkThumbnailHeights: ScheduleListLinkThumbnailHeights<ScheduleId>,
    timingTextOf: (ScheduleTiming?, Boolean) -> String,
>>>>>>> origin/feature/issue957
    titleFirstLineHeight: Int,
    rowDragging: Boolean,
    listDragging: Boolean,
    isMirror: Boolean,
    onCompletionToggle: (ScheduleId, Boolean) -> Unit,
    contentRowResources: ScheduleListContentRowResources,
    onCompletedSchedulesCleanupRequested: () -> Unit,
    modifier: Modifier = Modifier,
    swipeOffset: () -> Float = { 0f },
    swiping: Boolean = false,
    onClampDetailsClick: (ScheduleId) -> Unit = {},
    onClampDeleteClick: (ScheduleId) -> Unit = {},
    rowEdit: ScheduleListRowEdit? = null,
    formEdit: ScheduleListFormEdit? = null,
    formResources: ScheduleListFormResources? = null,
    listEditing: Boolean = false,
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
            val edit = checkNotNull(rowEdit) { "A Content row needs its edit state" }
            // The list's values: an edited row keeps its typed text (#961). Only the real row takes them.
            if (isMirror.not()) {
                edit.syncExternal(
                    id = schedule.id,
                    title = schedule.title.value,
                    note = schedule.note?.value.orEmpty(),
                    tags = schedule.tags
                )
            }
            val onRowCompletionToggle: (Boolean) -> Unit = remember(schedule.id, onCompletionToggle) {
                { targetCompleted -> onCompletionToggle(schedule.id, targetCompleted) }
            }
            val detailVisible = scheduleListContentDetailVisible(
                hasTiming = schedule.timing != null,
                tagCount = schedule.tags.size
            )
<<<<<<< HEAD
            // The clamp sits behind the row, which moves over it (#960); the mirror never shows it. Both are cut at
            // the item's bounds, as the View's item and list clip their children, so neither shows in a side margin
            // (a landscape display cutout) next to the list.
            Box(modifier = modifier.clipToBounds()) {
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
||||||| 0976daf6
            ScheduleListContentRow(
                title = schedule.title.value,
                note = schedule.note?.value,
                detailText = if (detailVisible) {
                    rememberDetailText(
                        schedule = schedule,
                        completionChecked = completionChecked,
                        timingTextOf = timingTextOf
=======
            // Only the id is captured, so the remembered lambda stays the same while the plan changes elsewhere.
            val scheduleId = schedule.id
            val linkCard: (@Composable (Modifier, () -> Int, () -> Int) -> Unit)? = schedule.link?.let { link ->
                @Composable { cardModifier: Modifier, textCardWidth: () -> Int, thumbnailCardWidth: () -> Int ->
                    ScheduleListLinkCard(
                        url = link.rawLink.value,
                        title = schedule.linkMetadata?.title?.value,
                        imageUrl = schedule.linkMetadata?.imageUrl?.value,
                        thumbnailHeight = { width -> linkThumbnailHeights.heightOf(key = scheduleId, width = width) },
                        textCardWidth = textCardWidth,
                        thumbnailCardWidth = thumbnailCardWidth,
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
                        timingTextOf = timingTextOf
>>>>>>> origin/feature/issue957
                    )
<<<<<<< HEAD
                }
                ScheduleListContentRow(
                    edit = edit,
                    detail = if (detailVisible) {
                        rememberDetailViewText(
                            schedule = schedule,
                            completionChecked = completionChecked,
                            detailText = detailText,
                            buildDetailTextNow = buildDetailTextNow
                        )
                    } else {
                        rememberEmptyDetailViewText()
                    },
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
                    listEditing = listEditing,
                    isMirror = isMirror,
                    theme = theme,
                    titleFirstLineHeight = titleFirstLineHeight,
                    resources = contentRowResources,
                    onCompletionToggle = onRowCompletionToggle,
                    swiping = swiping,
                    // Moved in drawing only, so a swipe neither recomposes nor measures the row. Always on, so the
                    // first moved frame already moves and an open or a close adds or drops no layer.
                    modifier = if (isMirror) Modifier else Modifier.graphicsLayer { translationX = swipeOffset() }
                )
            }
||||||| 0976daf6
                } else "",
                detailVisible = detailVisible,
                isLineVisible = item.isLineVisible,
                completionChecked = completionChecked,
                selectionMode = selectionMode,
                selected = selected,
                onSelectionPress = { currentOnSelectionPress(item) },
                onSelectionClick = { currentOnSelectionClick(item) },
                rowDragging = rowDragging,
                listDragging = listDragging,
                isMirror = isMirror,
                theme = theme,
                titleFirstLineHeight = titleFirstLineHeight,
                resources = contentRowResources,
                modifier = modifier
            )
=======
                } else "",
                detailVisible = detailVisible,
                isLineVisible = item.isLineVisible,
                completionChecked = completionChecked,
                selectionMode = selectionMode,
                selected = selected,
                onSelectionPress = { currentOnSelectionPress(item) },
                selectionFraction = selectionFraction,
                onSelectionClick = { currentOnSelectionClick(item) },
                linkCard = linkCard,
                rowDragging = rowDragging,
                listDragging = listDragging,
                isMirror = isMirror,
                theme = theme,
                titleFirstLineHeight = titleFirstLineHeight,
                resources = contentRowResources,
                modifier = modifier
            )
>>>>>>> origin/feature/issue957
        }
        is ScheduleListItem.GroupHeader -> GroupHeaderRow(
            title = item.title,
            subTitle = item.subTitle,
            horizontalPadding = horizontalPadding,
            modifier = modifier
        )
        is ScheduleListItem.SubGroupHeader -> SubGroupHeaderRow(
            title = item.title,
            horizontalPadding = horizontalPadding,
            modifier = modifier
        )
        is ScheduleListItem.Form -> FormItem(
            item = item,
            bottomLine = item.formBottomLine,
            footer = false,
            formEdit = formEdit,
            formResources = formResources,
            listEditing = listEditing,
            theme = theme,
            titleFirstLineHeight = titleFirstLineHeight,
            modifier = modifier
        )
        is ScheduleListItem.FooterForm -> FormItem(
            item = item,
            bottomLine = item.formBottomLine,
            footer = true,
            formEdit = formEdit,
            formResources = formResources,
            listEditing = listEditing,
            theme = theme,
            titleFirstLineHeight = titleFirstLineHeight,
            modifier = modifier
        )
    }
}

/** A footer form or an inline form (#963); a new item value clears fields that are not edited, as the View's bind. */
@Composable
private fun FormItem(
    item: ScheduleListItem,
    bottomLine: FormBottomLine,
    footer: Boolean,
    formEdit: ScheduleListFormEdit?,
    formResources: ScheduleListFormResources?,
    listEditing: Boolean,
    theme: ScheduleListTheme,
    titleFirstLineHeight: Int,
    modifier: Modifier = Modifier,
) {
    val form = checkNotNull(formEdit) { "A form needs its edit state" }
    // In composition, not in a SideEffect, so a cleared form never shows its old text for a frame (#963 F8). The
    // write is not observed and is thrown away with a composition that is.
    form.syncItem(item)
    ScheduleListFormRow(
        form = form,
        bottomLine = bottomLine,
        footer = footer,
        listEditing = listEditing,
        theme = theme,
        titleFirstLineHeight = titleFirstLineHeight,
        resources = checkNotNull(formResources) { "A form needs its resources" },
        modifier = modifier.fillMaxWidth()
    )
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
            .padding(horizontal = horizontalPadding)
            .testTag("textview_title"),
        text = text,
        color = theme.pointColor(),
        style = PlaneatTheme.typography.titleXlarge
    )
}

/**
 * The detail line of [schedule] (#964) as the detail field shows it (#962): the text built off the main thread, with
 * its colours added here, so a row that scrolls back in only adds colours. The completion state is the synced one, as
 * the View's `bindCompleted`.
 */
@Composable
private fun rememberDetailViewText(
    schedule: ScheduleListResource,
    completionChecked: Boolean,
    detailText: ScheduleListDetailText?,
    buildDetailTextNow: (ScheduleTiming?, List<Tag>) -> ScheduleListDetailText,
): ScheduleListDetailViewText {
    val detail = detailText ?: remember(schedule.timing, schedule.tags) {
        // A miss would mean the texts and the items were not published together; building here keeps the row right.
        buildDetailTextNow(schedule.timing, schedule.tags)
    }
    val overdueColor = PlaneatTheme.colors.red1
    val tagColor = PlaneatTheme.colors.point1Sub
    return remember(detail, completionChecked, overdueColor, tagColor) {
        scheduleListDetailViewTextOf(
            detail = detail,
            completed = completionChecked,
            overdueColor = overdueColor.toArgb(),
            tagColor = tagColor.toArgb()
        )
    }
}

/** No detail line; only shown while the row keeps the field for an edit in progress (#962). */
@Composable
private fun rememberEmptyDetailViewText(): ScheduleListDetailViewText {
    val tagColor = PlaneatTheme.colors.point1Sub
    return remember(tagColor) {
        ScheduleListDetailViewText(
            prefix = "",
            prefixColor = null,
            repeatSymbolRange = null,
            tagTexts = emptyList(),
            tagColor = tagColor.toArgb()
        )
    }
}
