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

package com.nlab.reminder.core.component.usermessage.eventbus.impl

import com.nlab.reminder.core.component.usermessage.UserMessage
import com.nlab.reminder.core.component.usermessage.eventbus.UserMessageBroadcast
import com.nlab.reminder.core.component.usermessage.eventbus.UserMessageMonitor
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Delivers every [UserMessage] sent while [message] has a collector, in the order they were sent.
 *
 * - Messages sent while nobody collects [message] are dropped (`replay = 0`), so a message posted before the
 *   handler subscribes (for example at app start) is never shown later.
 * - Messages sent while the collector is busy are buffered up to [BUFFER_CAPACITY] and then delivered in order.
 *   If the buffer is full, the oldest message is dropped, so [send] never fails and never suspends.
 * - Every collector receives every message. See [UserMessageMonitor.message].
 *
 * @author Thalys
 */
internal class UserMessageBroadcastMonitor : UserMessageBroadcast, UserMessageMonitor {
    private val _message = MutableSharedFlow<UserMessage>(
        replay = 0,
        extraBufferCapacity = BUFFER_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val message: Flow<UserMessage> = _message.asSharedFlow()

    override fun send(userMessage: UserMessage) {
        _message.tryEmit(userMessage)
    }

    companion object {
        /**
         * Only reached when the collector stops taking messages for a long time.
         * A burst is usually the few failures of one action.
         */
        internal const val BUFFER_CAPACITY = 64
    }
}