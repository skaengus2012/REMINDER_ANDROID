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

package com.nlab.reminder.core.component.usermessage

import kotlinx.coroutines.delay

/**
 * Shows a message with [show], then suspends for [displayDurationMillis].
 *
 * `UserMessageHandler` takes the next message only after its `showUserMessage` returns.
 * Use this there when [show] returns at once and replaces what it showed before, like the app toast, which cancels the
 * current toast before it shows the next one. Without the wait, a burst of messages is cut down to its last message.
 * With it, each message stays on screen for [displayDurationMillis] before the next one is shown.
 */
suspend fun showUserMessageForDuration(displayDurationMillis: Long, show: () -> Unit) {
    show()
    delay(displayDurationMillis)
}
