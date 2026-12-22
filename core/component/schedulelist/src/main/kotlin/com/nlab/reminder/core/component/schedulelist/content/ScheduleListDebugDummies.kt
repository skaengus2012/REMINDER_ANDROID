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

import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListDebugDummy
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItemsAdaptation
import com.nlab.reminder.core.kotlin.collections.toIdentityList

private const val DUMMY_GROUP_COUNT = 8
private const val DUMMY_SUB_GROUP_COUNT_PER_GROUP = 2

/**
 * Applies [dummy] to the rows of this adaptation and keeps its replay stamp. [ScheduleListDebugDummy.None] and
 * [ScheduleListItemsAdaptation.Absent] return this instance, so nothing changes for the list.
 *
 * @author Thalys
 */
internal fun ScheduleListItemsAdaptation.withDebugDummy(dummy: ScheduleListDebugDummy): ScheduleListItemsAdaptation {
    if (this !is ScheduleListItemsAdaptation.Exist) return this
    return when (dummy) {
        ScheduleListDebugDummy.None -> this
        ScheduleListDebugDummy.GroupHeaders -> copy(items = withDebugGroupHeaders(items).toIdentityList())
    }
}

/**
 * Debug only (#967): adds 8 group headers with 2 sub group headers each and spreads the plan rows over the 16 sub
 * groups in order. The plans stay the real ones, so a tap or an edit acts on a real plan.
 *
 * The headers go from the first plan row to the last one; rows above (headline, clearable completed) and below
 * (footer form, bottom padding) stay where they are. Without plans the headers go before the footer form or the bottom
 * padding. A plan right before a header hides its line, like the last plan of a group.
 *
 * @author Thalys
 */
internal fun withDebugGroupHeaders(items: List<ScheduleListItem>): List<ScheduleListItem> {
    val firstContent = items.indexOfFirst { it is ScheduleListItem.Content }
    val bodyStart: Int
    val bodyEnd: Int
    if (firstContent >= 0) {
        bodyStart = firstContent
        bodyEnd = items.indexOfLast { it is ScheduleListItem.Content } + 1
    } else {
        bodyStart = items
            .indexOfFirst { it is ScheduleListItem.FooterForm || it is ScheduleListItem.BottomAppbarPadding }
            .takeIf { it >= 0 }
            ?: items.size
        bodyEnd = bodyStart
    }
    val body = items.subList(bodyStart, bodyEnd)
    val subGroupCount = DUMMY_GROUP_COUNT * DUMMY_SUB_GROUP_COUNT_PER_GROUP

    val result = ArrayList<ScheduleListItem>(items.size + DUMMY_GROUP_COUNT + subGroupCount)
    result.addAll(items.subList(0, bodyStart))
    for (subGroup in 0 until subGroupCount) {
        val group = subGroup / DUMMY_SUB_GROUP_COUNT_PER_GROUP + 1
        val subGroupInGroup = subGroup % DUMMY_SUB_GROUP_COUNT_PER_GROUP + 1
        if (subGroupInGroup == 1) {
            result.hideLastLine()
            result += ScheduleListItem.GroupHeader(title = "Group $group", subTitle = "Dummy group $group")
        }
        result.hideLastLine()
        result += ScheduleListItem.SubGroupHeader(title = "Sub group $group-$subGroupInGroup")
        result.addAll(body.subList(subGroup * body.size / subGroupCount, (subGroup + 1) * body.size / subGroupCount))
    }
    result.addAll(items.subList(bodyEnd, items.size))
    return result
}

private fun MutableList<ScheduleListItem>.hideLastLine() {
    val last = lastOrNull()
    if (last is ScheduleListItem.Content && last.isLineVisible) {
        this[lastIndex] = last.copy(isLineVisible = false)
    }
}
