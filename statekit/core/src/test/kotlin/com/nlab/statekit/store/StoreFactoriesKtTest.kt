package com.nlab.statekit.store

import com.nlab.statekit.TestAction
import com.nlab.statekit.TestState
import com.nlab.statekit.bootstrap.DeliveryStarted
import com.nlab.statekit.bootstrap.collectAsBootstrap
import com.nlab.statekit.reduce.Effect
import com.nlab.statekit.reduce.Reduce
import com.nlab.statekit.reduce.Transition
import com.nlab.testkit.faker.genBothify
import io.mockk.mockk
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
class StoreFactoriesKtTest {
    @Test
    fun successCreateStore() {
        createStore<TestAction, TestState>(coroutineScope = mockk(), initState = TestState.genState())
    }

    @Test
    fun `Given transition throws on first bootstrap action, When store created, Then next bootstrap action applied and exception reported`() = runTest {
        val exception = RuntimeException()
        val reportedExceptions = mutableListOf<Throwable>()
        val store = createStore(
            coroutineScope = backgroundUnconfinedScope + CoroutineExceptionHandler { _, t -> reportedExceptions += t },
            initState = TestState.State1,
            reduce = Reduce(
                transition = Transition.Node<TestAction, TestState> { action, current ->
                    when (action) {
                        TestAction.Action1 -> throw exception
                        TestAction.Action2 -> TestState.State2
                        else -> current
                    }
                }
            ),
            bootstrap = flowOf(TestAction.Action1, TestAction.Action2).collectAsBootstrap(DeliveryStarted.Eagerly)
        )
        advanceUntilIdle()

        assertThat(store.state.value, equalTo(TestState.State2))
        assertThat(reportedExceptions, equalTo(listOf<Throwable>(exception)))
    }

    @Test
    fun `Given lifecycle effect throws on first bootstrap action, When store created, Then next bootstrap action applied and exception reported`() = runTest {
        val exception = RuntimeException(genBothify())
        val reportedExceptions = mutableListOf<Throwable>()
        val store = createStore(
            coroutineScope = backgroundUnconfinedScope + CoroutineExceptionHandler { _, t -> reportedExceptions += t },
            initState = TestState.State1,
            reduce = Reduce(
                transition = Transition.Node<TestAction, TestState> { action, current ->
                    if (action == TestAction.Action2) TestState.State2 else current
                },
                effect = Effect.LifecycleNode { action, _, _, _ ->
                    if (action == TestAction.Action1) throw exception
                }
            ),
            bootstrap = flowOf(TestAction.Action1, TestAction.Action2).collectAsBootstrap(DeliveryStarted.Eagerly)
        )
        advanceUntilIdle()

        assertThat(store.state.value, equalTo(TestState.State2))
        // Compare messages: coroutine stack trace recovery may rethrow a copy of the exception.
        assertThat(reportedExceptions.map { it.message }, equalTo(listOf(exception.message)))
    }
}
