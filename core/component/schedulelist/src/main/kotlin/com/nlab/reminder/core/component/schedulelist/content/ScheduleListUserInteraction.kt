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
import com.nlab.reminder.core.data.model.ScheduleId
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.toPersistentSet

/**
 * The completion and selection state that the rows carry, used to sync [ScheduleListUserInteractionSync].
 *
 * @author Thalys
 */
internal data class ScheduleListUserInteraction(
    val completionCheckedIds: PersistentSet<ScheduleId>,
    val selectedIds: PersistentSet<ScheduleId>,
)

/**
 * Collects the completion-checked and selected schedule ids of the content rows in [items].
 *
 * @author Thalys
 */
internal fun scheduleListUserInteractionOf(items: List<ScheduleListItem>): ScheduleListUserInteraction {
    val completionCheckedIds = hashSetOf<ScheduleId>()
    val selectedIds = hashSetOf<ScheduleId>()
    for (item in items) {
        if (item !is ScheduleListItem.Content) continue
        val resource = item.resource
        val scheduleId = resource.schedule.id
        if (resource.completionChecked) {
            completionCheckedIds += scheduleId
        }
        if (resource.selected) {
            selectedIds += scheduleId
        }
    }
    return ScheduleListUserInteraction(
        completionCheckedIds = completionCheckedIds.toPersistentSet(),
        selectedIds = selectedIds.toPersistentSet()
    )
}
