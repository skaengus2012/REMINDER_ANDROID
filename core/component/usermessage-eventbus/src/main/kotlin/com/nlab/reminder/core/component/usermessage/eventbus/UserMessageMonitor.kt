/*
 * Copyright (C) 2024 The N's lab Open Source Project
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

package com.nlab.reminder.core.component.usermessage.eventbus

import com.nlab.reminder.core.component.usermessage.UserMessage
import kotlinx.coroutines.flow.Flow

/**
 * @author Thalys
 */
interface UserMessageMonitor {
    /**
     * Messages sent through [UserMessageBroadcast] while this flow is collected.
     *
     * Every collector receives every message, so collect it in one place only (today `UserMessageAggregateHandler`
     * in `PlaneatApp`). If two handlers collected it at the same time, each message would be shown twice.
     * This already happens when two `MainActivity` instances are open (for example in multi-window), because each
     * composes its own `PlaneatApp`. Both show the message through the one app-wide toast, so the second toast
     * replaces the first one with the same text.
     * Messages sent while nobody collects it are not delivered later.
     */
    val message: Flow<UserMessage>
}