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

/**
 * Creates one key for each row of a lazy list, in the same order as [items].
 *
 * - Content rows use the schedule id as a [Long], so each update creates no key strings for them.
 * - Group headers, sub group headers and forms use their type, their title and how many earlier rows had the same
 *   type and title. The count is used instead of the list position, so a key stays the same when unrelated rows are
 *   added or removed above it.
 * - The other rows appear at most once and use their type.
 *
 * A key never repeats within one call, even when the same schedule id appears twice: a lazy list would crash.
 *
 * @author Thalys
 */
internal fun scheduleListItemKeys(items: List<ScheduleListItem>): List<Any> {
    val seenScheduleIds = HashSet<Long>()
    val occurrences = HashMap<String, Int>()
    fun nextOccurrence(base: String): Int {
        val occurrence = occurrences[base] ?: 0
        occurrences[base] = occurrence + 1
        return occurrence
    }

    return items.map { item ->
        when (item) {
            is ScheduleListItem.Content -> {
                val rawId = item.resource.schedule.id.rawId
                if (seenScheduleIds.add(rawId)) rawId
                else "Content:$rawId#${nextOccurrence(base = "Content:$rawId")}"
            }
            is ScheduleListItem.GroupHeader -> {
                val base = "GroupHeader:${item.title}"
                "$base:${nextOccurrence(base)}"
            }
            is ScheduleListItem.SubGroupHeader -> {
                val base = "SubGroupHeader:${item.title}"
                "$base:${nextOccurrence(base)}"
            }
            is ScheduleListItem.Form -> "Form:${nextOccurrence(base = "Form")}"
            else -> scheduleListItemContentType(item)
        }
    }
}

/**
 * The content type of a row: its type, so compositions are reused only between rows of the same kind.
 *
 * @author Thalys
 */
internal fun scheduleListItemContentType(item: ScheduleListItem): String = when (item) {
    is ScheduleListItem.BottomAppbarPadding -> "BottomAppbarPadding"
    is ScheduleListItem.ClearableCompletedSubHeadline -> "ClearableCompletedSubHeadline"
    is ScheduleListItem.Content -> "Content"
    is ScheduleListItem.FooterForm -> "FooterForm"
    is ScheduleListItem.Form -> "Form"
    is ScheduleListItem.GroupHeader -> "GroupHeader"
    is ScheduleListItem.Headline -> "Headline"
    is ScheduleListItem.HeadlinePadding -> "HeadlinePadding"
    is ScheduleListItem.SubGroupHeader -> "SubGroupHeader"
}
