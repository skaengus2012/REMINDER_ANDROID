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

import com.nlab.reminder.core.component.schedulelist.UserScheduleListResource
import com.nlab.reminder.core.component.schedulelist.genScheduleListResource
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.model.genScheduleId

/**
 * @author Thalys
 */
internal fun genContentItem(
    id: ScheduleId = genScheduleId(),
    completionChecked: Boolean = false,
    selected: Boolean = false,
): ScheduleListItem.Content = ScheduleListItem.Content(
    resource = UserScheduleListResource(
        schedule = genScheduleListResource(id = id),
        completionChecked = completionChecked,
        selected = selected
    ),
    isLineVisible = true
)
