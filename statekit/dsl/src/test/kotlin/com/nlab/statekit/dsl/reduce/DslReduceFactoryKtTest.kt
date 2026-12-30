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

package com.nlab.statekit.dsl.reduce

import com.nlab.statekit.dsl.TestAction
import com.nlab.statekit.dsl.TestState
import com.nlab.statekit.bootstrap.DeliveryStarted
import com.nlab.statekit.bootstrap.collectAsBootstrap
import com.nlab.statekit.store.createStore
import com.nlab.testkit.faker.genBothify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.backgroundUnconfinedScope
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class DslReduceFactoryKtTest {
    @Test
    fun `Given inputs and expected state, When transition store with dslReduce, Then return expected state`() = runTest {
        val inputAction = TestAction.genAction()
        val inputState = TestState.State1
        val expectedState = TestState.State3
        val store = createStore(
            coroutineScope = this,
            initState = inputState,
            reduce = DslReduce<TestAction, TestState> {
                transition {
                    if (action == inputAction && current == inputState) expectedState
                    else current
                }
            }
        )
        store.dispatch(inputAction)
        advanceUntilIdle()

        val actualState = store.state.value
        assertThat(actualState, equalTo(expectedState))
    }

    @Test
    fun `Given inputs and runner, When effect from store with dslReduce, Then runner invoked`() = runTest {
        val inputAction = TestAction.genAction()
        val inputState = TestState.genState()
        val runner: () -> Unit = mockk(relaxed = true)
        val store = createStore(
            coroutineScope = this,
            initState = inputState,
            reduce = DslReduce<TestAction, TestState> {
                effect {
                    if (action == inputAction && current == inputState) runner.invoke()
                }
            }
        )
        store.dispatch(inputAction)
        advanceUntilIdle()

        verify(exactly = 1) {
            runner.invoke()
        }
    }

    @Test
    fun `Given effect predicate throws on first bootstrap action, When store created, Then next bootstrap action applied and exception reported`() = runTest {
        val exception = RuntimeException(genBothify())
        val reportedExceptions = mutableListOf<Throwable>()
        val store = createStore(
            coroutineScope = backgroundUnconfinedScope + CoroutineExceptionHandler { _, t -> reportedExceptions += t },
            initState = TestState.State1,
            reduce = DslReduce<TestAction, TestState> {
                transition { if (action == TestAction.Action2) TestState.State2 else current }
                scope(isMatch = { if (action == TestAction.Action1) throw exception else false }) {
                    effect {}
                }
            },
            bootstrap = flowOf(TestAction.Action1, TestAction.Action2).collectAsBootstrap(DeliveryStarted.Eagerly)
        )
        advanceUntilIdle()

        assertThat(store.state.value, equalTo(TestState.State2))
        // Compare messages: coroutine stack trace recovery may rethrow a copy of the exception.
        assertThat(reportedExceptions.map { it.message }, equalTo(listOf(exception.message)))
    }

    @Test
    fun `Given effect transformSource throws on first bootstrap action, When store created, Then next bootstrap action applied and exception reported`() = runTest {
        val exception = RuntimeException(genBothify())
        val reportedExceptions = mutableListOf<Throwable>()
        val store = createStore(
            coroutineScope = backgroundUnconfinedScope + CoroutineExceptionHandler { _, t -> reportedExceptions += t },
            initState = TestState.State1,
            reduce = DslReduce<TestAction, TestState> {
                transition { if (action == TestAction.Action2) TestState.State2 else current }
                scope<TestAction, TestState>(
                    transformSource = { if (action == TestAction.Action1) throw exception else null }
                ) {
                    effect {}
                }
            },
            bootstrap = flowOf(TestAction.Action1, TestAction.Action2).collectAsBootstrap(DeliveryStarted.Eagerly)
        )
        advanceUntilIdle()

        assertThat(store.state.value, equalTo(TestState.State2))
        // Compare messages: coroutine stack trace recovery may rethrow a copy of the exception.
        assertThat(reportedExceptions.map { it.message }, equalTo(listOf(exception.message)))
    }
}
