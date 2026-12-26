/*
 * Copyright (C) 2025 The N's lab Open Source Project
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


package com.nlab.reminder.feature.all.impl

import com.nlab.reminder.core.component.schedulelist.EditScheduleListResourceUseCase
import com.nlab.reminder.core.component.schedulelist.UserScheduleListResource
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleEdit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Saves a list's edit of one schedule, found in [scheduleResources] by its id; an id that is not there saves nothing.
 *
 * Not through the screen's store: its actions run on a background thread, so an edit saved as the screen closes
 * (#961) could wait there until the store was cleared, and was then lost. This starts undispatched, so on the main
 * thread the lookup and [editScheduleListResource] run before it returns, until the use case hands the write to the
 * app's scope; that happens even when the receiver scope is already cancelled.
 *
 * @author Thalys
 */
internal fun CoroutineScope.launchScheduleEdit(
    scheduleResources: List<UserScheduleListResource>,
    edit: SimpleEdit,
    editScheduleListResource: EditScheduleListResourceUseCase,
): Job = launch(start = CoroutineStart.UNDISPATCHED) {
    val originResource = scheduleResources.find { it.schedule.id == edit.id }?.schedule ?: return@launch
    editScheduleListResource(
        originResource = originResource,
        title = edit.title,
        note = edit.note,
        tagNames = edit.tagNames
    )
    // TODO Handle failure cases from save(), e.g. network/DB I/O errors, validation failures (invalid/empty title or note), and repository constraint violations, and surface them appropriately in the UI/logs.
}
