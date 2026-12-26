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


package com.nlab.reminder.feature.all.impl

import com.nlab.reminder.core.component.schedulelist.AddScheduleListResourceUseCase
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleAdd
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Adds the schedule a list's form submitted.
 *
 * Not through the screen's store, for the reason [launchScheduleEdit] gives: the Compose list adds a form's plan as
 * the screen closes (#963), and on the store's background thread that add could wait until the store was cleared.
 * This starts undispatched, so on the main thread [addScheduleListResource] runs before it returns, until the use case
 * hands the write to the app's scope; that happens even when the receiver scope is already cancelled.
 *
 * @author Thalys
 */
internal fun CoroutineScope.launchScheduleAdd(
    add: SimpleAdd,
    addScheduleListResource: AddScheduleListResourceUseCase,
): Job = launch(start = CoroutineStart.UNDISPATCHED) {
    addScheduleListResource(title = add.title, note = add.note)
    // TODO Handle failure cases from save(), e.g. network/DB I/O errors, validation failures (invalid/empty title or note), and repository constraint violations, and surface them appropriately in the UI/logs.
}
