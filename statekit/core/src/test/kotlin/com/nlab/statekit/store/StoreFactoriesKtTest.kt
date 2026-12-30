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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.backgroundUnconfinedScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.random.Random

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

    @Test
    fun `Given long suspend effect on first bootstrap action, When store created, Then next bootstrap action applied while effect is running`() = runTest {
        val effectGate = CompletableDeferred<Unit>()
        var effectFinished = false
        val store = createStore(
            coroutineScope = backgroundUnconfinedScope,
            initState = TestState.State1,
            reduce = Reduce(
                transition = Transition.Node<TestAction, TestState> { action, current ->
                    if (action == TestAction.Action2) TestState.State2 else current
                },
                effect = Effect.SuspendNode { action, _, _ ->
                    if (action == TestAction.Action1) {
                        effectGate.await()
                        effectFinished = true
                    }
                }
            ),
            bootstrap = flowOf(TestAction.Action1, TestAction.Action2).collectAsBootstrap(DeliveryStarted.Eagerly)
        )
        advanceUntilIdle()
        assertThat(store.state.value, equalTo(TestState.State2))
        assertThat(effectFinished, equalTo(false))

        effectGate.complete(Unit)
        advanceUntilIdle()
        assertThat(effectFinished, equalTo(true))
    }

    @Test
    fun `Given many bootstrap actions with suspend effects on default dispatcher, When store created, Then transitions applied in emission order`() = runTest {
        val actionCount = 500
        val expected = List(actionCount) { it }
        val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val store = createStore(
            coroutineScope = storeScope,
            initState = emptyList(),
            reduce = Reduce(
                transition = Transition.Node<Int, List<Int>> { action, current -> current + action },
                effect = Effect.SuspendNode { _, _, _ -> delay(Random.nextLong(until = 3)) }
            ),
            bootstrap = expected.asFlow().collectAsBootstrap(DeliveryStarted.Eagerly)
        )

        val actual = try {
            withContext(Dispatchers.Default) {
                withTimeout(timeMillis = 10_000) { store.state.first { it.size == actionCount } }
            }
        } finally {
            storeScope.cancel()
        }

        assertThat(actual, equalTo(expected))
    }
}
