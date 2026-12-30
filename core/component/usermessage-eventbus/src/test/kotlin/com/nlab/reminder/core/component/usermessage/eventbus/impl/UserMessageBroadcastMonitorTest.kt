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
import com.nlab.reminder.core.component.usermessage.genUserMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.unconfinedTestDispatcher
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class UserMessageBroadcastMonitorTest {
    @Test
    fun `Given user message, When send after subscribe, Then monitor send user message`() = runTest {
        // given
        val userMessage = genUserMessage()
        val broadcastMonitor = UserMessageBroadcastMonitor()

        // when
        var actualMessage: UserMessage? = null
        backgroundScope.launch(unconfinedTestDispatcher()) {
            actualMessage = broadcastMonitor.message.first()
        }
        broadcastMonitor.send(userMessage)

        // then
        assertThat(actualMessage, equalTo(userMessage))
    }

    @Test
    fun `When send user message before subscribe, Then monitor not send user message`() = runTest {
        // given
        val broadcastMonitor = UserMessageBroadcastMonitor()

        // when
        broadcastMonitor.send(genUserMessage())
        var actualMessage: UserMessage? = null
        backgroundScope.launch(unconfinedTestDispatcher()) {
            actualMessage = broadcastMonitor.message.first()
        }
        advanceUntilIdle()

        // then
        assertThat(actualMessage, nullValue())
    }

    @Test
    fun `Given subscriber, When two messages are sent back to back, Then both are received in order`() = runTest {
        // given
        val firstMessage = genUserMessage()
        val secondMessage = genUserMessage()
        val broadcastMonitor = UserMessageBroadcastMonitor()
        val actualMessages = mutableListOf<UserMessage>()
        backgroundScope.launch {
            broadcastMonitor.message.collect { actualMessages += it }
        }
        runCurrent()

        // when
        broadcastMonitor.send(firstMessage)
        broadcastMonitor.send(secondMessage)
        runCurrent()

        // then
        assertThat(actualMessages, equalTo(listOf(firstMessage, secondMessage)))
    }

    @Test
    fun `Given busy subscriber, When more messages than the buffer are sent, Then the oldest are dropped`() = runTest {
        // given
        val messages = List(UserMessageBroadcastMonitor.BUFFER_CAPACITY + 2) { genUserMessage() }
        val broadcastMonitor = UserMessageBroadcastMonitor()
        val actualMessages = mutableListOf<UserMessage>()
        backgroundScope.launch {
            broadcastMonitor.message.collect { actualMessages += it }
        }
        runCurrent()

        // when
        messages.forEach(broadcastMonitor::send)
        runCurrent()

        // then
        assertThat(actualMessages, equalTo(messages.takeLast(UserMessageBroadcastMonitor.BUFFER_CAPACITY)))
    }
}
