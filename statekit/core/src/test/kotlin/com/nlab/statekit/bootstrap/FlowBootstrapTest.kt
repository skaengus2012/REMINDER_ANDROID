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

package com.nlab.statekit.bootstrap

import com.nlab.statekit.TestAction
import com.nlab.statekit.dispatch.ActionDispatcher
import com.nlab.testkit.faker.genBothify
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.backgroundUnconfinedScope
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class FlowBootstrapTest {
    @Test
    fun `Given action and early started, When fetched with zero subscription count, Then action stream collected`() = runTest {
        val action = TestAction.genAction()
        val started = DeliveryStarted.Eagerly
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)

        FlowBootstrap(flowOf(action), started).fetch(
            coroutineScope = backgroundUnconfinedScope,
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = MutableStateFlow(value = 0)
        )
        advanceUntilIdle()

        coVerify(exactly = 1) { actionDispatcher.dispatch(action) }
    }

    @Test
    fun `Given action and lazy started, When fetched, Then action stream collected after subscription count increased`() = runTest {
        val action = TestAction.genAction()
        val started = DeliveryStarted.Lazily
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        val stateSubscriptionCount = MutableStateFlow(value = 0)

        FlowBootstrap(flowOf(action), started).fetch(
            coroutineScope = backgroundUnconfinedScope,
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = stateSubscriptionCount
        )
        advanceUntilIdle()
        coVerify(inverse = true) { actionDispatcher.dispatch(action) }

        stateSubscriptionCount.update { it + 1 }
        advanceUntilIdle()
        coVerify(exactly = 1) { actionDispatcher.dispatch(action) }
    }

    @Test
    fun `Given action and While subscribed started, When fetched, Then action stream collected after subscription count increased`() = runTest {
        val action = TestAction.genAction()
        val started = DeliveryStarted.WhileSubscribed()
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        val stateSubscriptionCount = MutableStateFlow(value = 0)

        FlowBootstrap(flowOf(action), started).fetch(
            coroutineScope = backgroundUnconfinedScope,
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = stateSubscriptionCount
        )
        advanceUntilIdle()
        coVerify(inverse = true) { actionDispatcher.dispatch(action) }

        stateSubscriptionCount.update { it + 1 }
        advanceUntilIdle()
        coVerify(exactly = 1) { actionDispatcher.dispatch(action) }
    }

    @Test
    fun `Given action flow and While subscribed started with 2 stopTimeoutSeconds, When fetched, Then actionStream is canceled 2_5 seconds after the number of subscribers reaches 0`() = runTest {
        val actionPublisher = Channel<TestAction>(Channel.UNLIMITED)
        val cancelledExceptionHandler: () -> Unit = mockk(relaxed = true)
        val actionFlow = flow {
            try {
                for (action in actionPublisher) emit(action)
            } catch (_: CancellationException) {
                cancelledExceptionHandler.invoke()
            }
        }
        val started = DeliveryStarted.WhileSubscribed(stopTimeoutMillis = 2_000)
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        val stateSubscriptionCount = MutableStateFlow(value = 1)

        val jobs = FlowBootstrap(actionFlow, started).fetch(
            coroutineScope = this,
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = stateSubscriptionCount
        )
        advanceUntilIdle()
        stateSubscriptionCount.update { 0 }

        advanceTimeBy(2_500)
        verify(exactly = 1) { cancelledExceptionHandler.invoke() }

        jobs.forEach { it.cancelAndJoin() }
    }

    @Test
    fun `Given failing upstream and early started with handler, When fetched, Then exception reported once and not collected again`() = runTest {
        val exception = RuntimeException()
        var collectCount = 0
        val actionFlow = flow<TestAction> {
            collectCount++
            throw exception
        }
        val reportedExceptions = mutableListOf<Throwable>()

        FlowBootstrap(actionFlow, DeliveryStarted.Eagerly).fetch(
            coroutineScope = backgroundUnconfinedScope + reportingHandler(reportedExceptions),
            actionDispatcher = mockk(relaxed = true),
            stateSubscriptionCount = MutableStateFlow(value = 0)
        )
        advanceUntilIdle()

        assertThat(reportedExceptions, equalTo(listOf<Throwable>(exception)))
        assertThat(collectCount, equalTo(1))
    }

    @Test
    fun `Given failing upstream and lazy started with handler, When subscribed again after failure, Then exception reported once and not collected again`() = runTest {
        val exception = RuntimeException()
        var collectCount = 0
        val actionFlow = flow<TestAction> {
            collectCount++
            throw exception
        }
        val reportedExceptions = mutableListOf<Throwable>()
        val stateSubscriptionCount = MutableStateFlow(value = 1)

        FlowBootstrap(actionFlow, DeliveryStarted.Lazily).fetch(
            coroutineScope = backgroundUnconfinedScope + reportingHandler(reportedExceptions),
            actionDispatcher = mockk(relaxed = true),
            stateSubscriptionCount = stateSubscriptionCount
        )
        advanceUntilIdle()
        stateSubscriptionCount.update { 0 }
        advanceUntilIdle()
        stateSubscriptionCount.update { 1 }
        advanceUntilIdle()

        assertThat(reportedExceptions, equalTo(listOf<Throwable>(exception)))
        assertThat(collectCount, equalTo(1))
    }

    @Test
    fun `Given failing upstream and While subscribed started with handler, When subscribed, Then exception reported`() = runTest {
        val exception = RuntimeException()
        val reportedExceptions = mutableListOf<Throwable>()

        FlowBootstrap(flow<TestAction> { throw exception }, DeliveryStarted.WhileSubscribed()).fetch(
            coroutineScope = backgroundUnconfinedScope + reportingHandler(reportedExceptions),
            actionDispatcher = mockk(relaxed = true),
            stateSubscriptionCount = MutableStateFlow(value = 1)
        )
        advanceUntilIdle()

        assertThat(reportedExceptions, equalTo(listOf<Throwable>(exception)))
    }

    @Test
    fun `Given upstream failing first time and While subscribed started with handler, When subscribed again after stop timeout, Then action stream collected again`() = runTest {
        val action = TestAction.genAction()
        var collectCount = 0
        val actionFlow = flow {
            collectCount++
            if (collectCount == 1) throw RuntimeException()
            emit(action)
        }
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        val stateSubscriptionCount = MutableStateFlow(value = 1)

        FlowBootstrap(actionFlow, DeliveryStarted.WhileSubscribed(stopTimeoutMillis = 2_000)).fetch(
            coroutineScope = backgroundUnconfinedScope + reportingHandler(mutableListOf()),
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = stateSubscriptionCount
        )
        advanceUntilIdle()
        stateSubscriptionCount.update { 0 }
        advanceTimeBy(2_500)
        stateSubscriptionCount.update { 1 }
        advanceUntilIdle()

        assertThat(collectCount, equalTo(2))
        coVerify(exactly = 1) { actionDispatcher.dispatch(action) }
    }

    @Test
    fun `Given failing upstream and While subscribed started with handler, When subscribed again within stop timeout, Then action stream not collected again`() = runTest {
        var collectCount = 0
        val actionFlow = flow<TestAction> {
            collectCount++
            throw RuntimeException()
        }
        val stateSubscriptionCount = MutableStateFlow(value = 1)

        FlowBootstrap(actionFlow, DeliveryStarted.WhileSubscribed(stopTimeoutMillis = 2_000)).fetch(
            coroutineScope = backgroundUnconfinedScope + reportingHandler(mutableListOf()),
            actionDispatcher = mockk(relaxed = true),
            stateSubscriptionCount = stateSubscriptionCount
        )
        advanceUntilIdle()
        stateSubscriptionCount.update { 0 }
        advanceTimeBy(1_000)
        stateSubscriptionCount.update { 1 }
        advanceUntilIdle()

        assertThat(collectCount, equalTo(1))
    }

    @Test
    fun `Given failing upstream without handler, When fetched, Then exception propagated from bootstrap job`() = runTest {
        val exception = RuntimeException(genBothify())

        val actual = runCatching {
            coroutineScope {
                // TestScope provides its own CoroutineExceptionHandler, so remove it.
                val scopeWithoutHandler = CoroutineScope(coroutineContext.minusKey(CoroutineExceptionHandler))
                FlowBootstrap(flow<TestAction> { throw exception }, DeliveryStarted.Eagerly).fetch(
                    coroutineScope = scopeWithoutHandler,
                    actionDispatcher = mockk(relaxed = true),
                    stateSubscriptionCount = MutableStateFlow(value = 0)
                )
            }
        }

        // Compare messages: coroutine stack trace recovery may rethrow a copy of the exception.
        assertThat(actual.exceptionOrNull()?.message, equalTo(exception.message))
    }

    @Test
    fun `Given dispatch throws on first action and handler, When fetched, Then exception reported and next action dispatched`() = runTest {
        val exception = RuntimeException()
        val reportedExceptions = mutableListOf<Throwable>()
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        coEvery { actionDispatcher.dispatch(TestAction.Action1) } throws exception

        FlowBootstrap(flowOf(TestAction.Action1, TestAction.Action2), DeliveryStarted.Eagerly).fetch(
            coroutineScope = backgroundUnconfinedScope + reportingHandler(reportedExceptions),
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = MutableStateFlow(value = 0)
        )
        advanceUntilIdle()

        assertThat(reportedExceptions, equalTo(listOf<Throwable>(exception)))
        coVerify(exactly = 1) { actionDispatcher.dispatch(TestAction.Action2) }
    }

    @Test
    fun `Given dispatch throws cancellation while bootstrap active, When fetched, Then exception reported and next action dispatched`() = runTest {
        val exception = CancellationException(genBothify())
        val reportedExceptions = mutableListOf<Throwable>()
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        coEvery { actionDispatcher.dispatch(TestAction.Action1) } throws exception

        FlowBootstrap(flowOf(TestAction.Action1, TestAction.Action2), DeliveryStarted.Eagerly).fetch(
            coroutineScope = backgroundUnconfinedScope + reportingHandler(reportedExceptions),
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = MutableStateFlow(value = 0)
        )
        advanceUntilIdle()

        assertThat(reportedExceptions.map { it.message }, equalTo(listOf(exception.message)))
        coVerify(exactly = 1) { actionDispatcher.dispatch(TestAction.Action2) }
    }

    @Test
    fun `Given upstream throws cancellation while bootstrap active, When fetched, Then exception reported`() = runTest {
        val exception = CancellationException(genBothify())
        val reportedExceptions = mutableListOf<Throwable>()

        FlowBootstrap(flow<TestAction> { throw exception }, DeliveryStarted.Eagerly).fetch(
            coroutineScope = backgroundUnconfinedScope + reportingHandler(reportedExceptions),
            actionDispatcher = mockk(relaxed = true),
            stateSubscriptionCount = MutableStateFlow(value = 0)
        )
        advanceUntilIdle()

        assertThat(reportedExceptions.map { it.message }, equalTo(listOf(exception.message)))
    }

    @Test
    fun `Given dispatch throws on first action without handler, When fetched, Then exception propagated and next action not dispatched`() = runTest {
        val exception = RuntimeException(genBothify())
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        coEvery { actionDispatcher.dispatch(TestAction.Action1) } throws exception

        val actual = runCatching {
            coroutineScope {
                // TestScope provides its own CoroutineExceptionHandler, so remove it.
                val scopeWithoutHandler = CoroutineScope(coroutineContext.minusKey(CoroutineExceptionHandler))
                FlowBootstrap(flowOf(TestAction.Action1, TestAction.Action2), DeliveryStarted.Eagerly).fetch(
                    coroutineScope = scopeWithoutHandler,
                    actionDispatcher = actionDispatcher,
                    stateSubscriptionCount = MutableStateFlow(value = 0)
                )
            }
        }

        // Compare messages: coroutine stack trace recovery may rethrow a copy of the exception.
        assertThat(actual.exceptionOrNull()?.message, equalTo(exception.message))
        coVerify(exactly = 0) { actionDispatcher.dispatch(TestAction.Action2) }
    }
    @Test
    fun `Given dispatch of first action suspended, When fetched, Then next action dispatched without waiting`() = runTest {
        val firstDispatchGate = CompletableDeferred<Unit>()
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        coEvery { actionDispatcher.dispatch(TestAction.Action1) } coAnswers { firstDispatchGate.await() }

        FlowBootstrap(flowOf(TestAction.Action1, TestAction.Action2), DeliveryStarted.Eagerly).fetch(
            coroutineScope = backgroundUnconfinedScope,
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = MutableStateFlow(value = 0)
        )
        advanceUntilIdle()

        coVerify(exactly = 1) { actionDispatcher.dispatch(TestAction.Action2) }
        firstDispatchGate.complete(Unit)
    }

    @Test
    fun `Given dispatch of first action suspended, When fetched, Then bootstrap job completes after the dispatch finishes`() = runTest {
        val firstDispatchGate = CompletableDeferred<Unit>()
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        coEvery { actionDispatcher.dispatch(TestAction.Action1) } coAnswers { firstDispatchGate.await() }

        val jobs = FlowBootstrap(flowOf(TestAction.Action1), DeliveryStarted.Eagerly).fetch(
            coroutineScope = backgroundUnconfinedScope,
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = MutableStateFlow(value = 0)
        )
        advanceUntilIdle()
        val completedBeforeDispatchFinished = jobs.single().isCompleted
        firstDispatchGate.complete(Unit)
        advanceUntilIdle()

        assertThat(completedBeforeDispatchFinished, equalTo(false))
        assertThat(jobs.single().isCompleted, equalTo(true))
    }

    @Test
    fun `Given suspended dispatch of first action fails later and handler, When fetched, Then next action dispatched and failure reported`() = runTest {
        val exception = RuntimeException()
        val firstDispatchGate = CompletableDeferred<Unit>()
        val reportedExceptions = mutableListOf<Throwable>()
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        coEvery { actionDispatcher.dispatch(TestAction.Action1) } coAnswers {
            firstDispatchGate.await()
            throw exception
        }

        FlowBootstrap(flowOf(TestAction.Action1, TestAction.Action2), DeliveryStarted.Eagerly).fetch(
            coroutineScope = backgroundUnconfinedScope + reportingHandler(reportedExceptions),
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = MutableStateFlow(value = 0)
        )
        advanceUntilIdle()
        coVerify(exactly = 1) { actionDispatcher.dispatch(TestAction.Action2) }

        firstDispatchGate.complete(Unit)
        advanceUntilIdle()
        assertThat(reportedExceptions, equalTo(listOf<Throwable>(exception)))
    }

    @Test
    fun `Given upstream fails while dispatch suspended and handler, When fetched, Then exception reported at once and dispatch not cancelled`() = runTest {
        val exception = RuntimeException()
        val firstDispatchGate = CompletableDeferred<Unit>()
        var firstDispatchFinished = false
        val reportedExceptions = mutableListOf<Throwable>()
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        coEvery { actionDispatcher.dispatch(TestAction.Action1) } coAnswers {
            firstDispatchGate.await()
            firstDispatchFinished = true
        }
        val actionFlow = flow {
            emit(TestAction.Action1)
            throw exception
        }

        FlowBootstrap(actionFlow, DeliveryStarted.Eagerly).fetch(
            coroutineScope = backgroundUnconfinedScope + reportingHandler(reportedExceptions),
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = MutableStateFlow(value = 0)
        )
        advanceUntilIdle()
        assertThat(reportedExceptions, equalTo(listOf<Throwable>(exception)))

        firstDispatchGate.complete(Unit)
        advanceUntilIdle()
        assertThat(firstDispatchFinished, equalTo(true))
    }

    @Test
    fun `Given suspended dispatch of first action fails later without handler, When fetched, Then exception propagated and other dispatches cancelled`() = runTest {
        val exception = RuntimeException(genBothify())
        var secondDispatchCancelled = false
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        coEvery { actionDispatcher.dispatch(TestAction.Action1) } coAnswers {
            delay(1_000)
            throw exception
        }
        coEvery { actionDispatcher.dispatch(TestAction.Action2) } coAnswers {
            try {
                awaitCancellation()
            } finally {
                secondDispatchCancelled = true
            }
        }

        val actual = runCatching {
            coroutineScope {
                // TestScope provides its own CoroutineExceptionHandler, so remove it.
                val scopeWithoutHandler = CoroutineScope(coroutineContext.minusKey(CoroutineExceptionHandler))
                FlowBootstrap(flowOf(TestAction.Action1, TestAction.Action2), DeliveryStarted.Eagerly).fetch(
                    coroutineScope = scopeWithoutHandler,
                    actionDispatcher = actionDispatcher,
                    stateSubscriptionCount = MutableStateFlow(value = 0)
                )
            }
        }

        // Compare messages: coroutine stack trace recovery may rethrow a copy of the exception.
        assertThat(actual.exceptionOrNull()?.message, equalTo(exception.message))
        assertThat(secondDispatchCancelled, equalTo(true))
    }

    @Test
    fun `Given dispatch throws cancellation while bootstrap active without handler, When fetched, Then collection stopped silently`() = runTest {
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        coEvery { actionDispatcher.dispatch(TestAction.Action1) } throws CancellationException(genBothify())

        val actual = runCatching {
            coroutineScope {
                // TestScope provides its own CoroutineExceptionHandler, so remove it.
                val scopeWithoutHandler = CoroutineScope(coroutineContext.minusKey(CoroutineExceptionHandler))
                FlowBootstrap(flowOf(TestAction.Action1, TestAction.Action2), DeliveryStarted.Eagerly).fetch(
                    coroutineScope = scopeWithoutHandler,
                    actionDispatcher = actionDispatcher,
                    stateSubscriptionCount = MutableStateFlow(value = 0)
                )
            }
        }

        assertThat(actual.exceptionOrNull(), nullValue())
        coVerify(exactly = 0) { actionDispatcher.dispatch(TestAction.Action2) }
    }

    @Test
    fun `Given dispatch suspended and While subscribed started, When unsubscribed for stop timeout, Then dispatch cancelled`() = runTest {
        var dispatchCancelled = false
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        coEvery { actionDispatcher.dispatch(TestAction.Action1) } coAnswers {
            try {
                awaitCancellation()
            } finally {
                dispatchCancelled = true
            }
        }
        val stateSubscriptionCount = MutableStateFlow(value = 1)

        FlowBootstrap(flowOf(TestAction.Action1), DeliveryStarted.WhileSubscribed(stopTimeoutMillis = 2_000)).fetch(
            coroutineScope = backgroundUnconfinedScope,
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = stateSubscriptionCount
        )
        advanceUntilIdle()
        stateSubscriptionCount.update { 0 }
        advanceTimeBy(1_000)
        val cancelledWithinStopTimeout = dispatchCancelled
        advanceTimeBy(1_500)

        assertThat(cancelledWithinStopTimeout, equalTo(false))
        assertThat(dispatchCancelled, equalTo(true))
    }

    @Test
    fun `Given upstream fails with suspended dispatch and While subscribed, When resubscribed after stop, Then collected again`() = runTest {
        val reportedExceptions = mutableListOf<Throwable>()
        var collectCount = 0
        var dispatchCancelled = false
        val actionDispatcher = mockk<ActionDispatcher<TestAction>>(relaxed = true)
        coEvery { actionDispatcher.dispatch(TestAction.Action1) } coAnswers {
            try {
                awaitCancellation()
            } finally {
                dispatchCancelled = true
            }
        }
        val actionFlow = flow {
            collectCount++
            emit(TestAction.Action1)
            throw RuntimeException()
        }
        val stateSubscriptionCount = MutableStateFlow(value = 1)

        FlowBootstrap(actionFlow, DeliveryStarted.WhileSubscribed(stopTimeoutMillis = 1_000)).fetch(
            coroutineScope = backgroundUnconfinedScope + reportingHandler(reportedExceptions),
            actionDispatcher = actionDispatcher,
            stateSubscriptionCount = stateSubscriptionCount
        )
        advanceUntilIdle()
        stateSubscriptionCount.update { 0 }
        advanceTimeBy(1_500)
        val cancelledAfterStop = dispatchCancelled
        stateSubscriptionCount.update { 1 }
        advanceUntilIdle()

        assertThat(reportedExceptions.size, equalTo(2))
        assertThat(cancelledAfterStop, equalTo(true))
        assertThat(collectCount, equalTo(2))
    }
}

private fun reportingHandler(reportedExceptions: MutableList<Throwable>) =
    CoroutineExceptionHandler { _, throwable -> reportedExceptions += throwable }
