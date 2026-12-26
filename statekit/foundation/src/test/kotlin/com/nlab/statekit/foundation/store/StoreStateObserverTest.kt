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

package com.nlab.statekit.foundation.store

import com.nlab.statekit.bootstrap.DeliveryStarted
import com.nlab.statekit.bootstrap.collectAsBootstrap
import com.nlab.statekit.foundation.plugins.GlobalEffect
import com.nlab.statekit.foundation.plugins.GlobalStateObserver
import com.nlab.statekit.foundation.plugins.StoreConfiguration
import com.nlab.statekit.reduce.Effect
import com.nlab.statekit.reduce.Reduce
import com.nlab.statekit.reduce.Transition
import com.nlab.statekit.store.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StoreStateObserverTest {
    @Test
    fun `When create store, Then observer receives initial state`() = runTest {
        val observer = RecordingObserver()

        scopeOf(observer).createStore<Int, String>(initState = "init")

        assertThat(observer.events, equalTo(listOf("created:init")))
    }

    @Test
    fun `Given eagerly bootstrap, When create store, Then initial state is observed first`() = runTest(
        UnconfinedTestDispatcher()
    ) {
        val observer = RecordingObserver()

        scopeOf(observer).createStore(
            initState = 0,
            reduce = sumReduce(),
            bootstrap = flowOf(1).collectAsBootstrap(DeliveryStarted.Eagerly)
        )
        advanceUntilIdle()

        assertThat(observer.events, equalTo(listOf("created:0", "1:0->1")))
    }

    @Test
    fun `When dispatch, Then observer receives before and after state`() = runTest {
        val observer = RecordingObserver()
        val store = scopeOf(observer).createStore(initState = 0, reduce = sumReduce())

        store.dispatch(1).join()
        store.dispatch(2).join()

        assertThat(observer.events, equalTo(listOf("created:0", "1:0->1", "2:1->3")))
    }

    @Test
    fun `Given action not changing state, When dispatch, Then before and after are same`() = runTest {
        val observer = RecordingObserver()
        val store = scopeOf(observer).createStore(initState = 0, reduce = sumReduce())

        store.dispatch(0).join()

        assertThat(observer.events, equalTo(listOf("created:0", "0:0->0")))
    }

    @Test
    fun `Given reduce without transition, When dispatch, Then before and after are same`() = runTest {
        val observer = RecordingObserver()
        val store = scopeOf(observer).createStore<Int, Int>(initState = 0)

        store.dispatch(1).join()

        assertThat(observer.events, equalTo(listOf("created:0", "1:0->0")))
    }

    @Test
    fun `Given origin and global effects, When dispatch, Then all effects invoked with observer`() = runTest {
        val observer = RecordingObserver()
        val scope = StoreMaterialScope(
            baseCoroutineScope = this,
            configuration = StoreConfiguration(
                defaultEffects = listOf(GlobalEffect { _, _ -> observer.events += "global" }),
                defaultStateObservers = listOf(observer)
            )
        )
        val store = scope.createStore(
            initState = 0,
            reduce = Reduce(
                transition = sumTransition(),
                effect = Effect.Node<Int, Int> { _, _ -> observer.events += "origin" }
            )
        )

        store.dispatch(1).join()

        assertThat(observer.events, equalTo(listOf("created:0", "1:0->1", "origin", "global")))
    }

    @Test
    fun `Given effect dispatching child action, When dispatch, Then parent is observed first`() = runTest(
        UnconfinedTestDispatcher()
    ) {
        val observer = RecordingObserver()
        val store = scopeOf(observer).createStore(
            initState = 0,
            reduce = Reduce(
                transition = sumTransition(),
                effect = Effect.SuspendNode<Int, Int> { action, _, actionDispatcher ->
                    if (action == 1) actionDispatcher.dispatch(2)
                }
            )
        )

        store.dispatch(1).join()

        assertThat(observer.events, equalTo(listOf("created:0", "1:0->1", "2:1->3")))
    }

    @Test
    fun `Given multiple observers, When dispatch, Then all observers receive same values`() = runTest {
        val first = RecordingObserver()
        val second = RecordingObserver()
        val store = scopeOf(first, second).createStore(initState = 0, reduce = sumReduce())

        store.dispatch(1).join()

        val expected = listOf("created:0", "1:0->1")
        assertThat(first.events, equalTo(expected))
        assertThat(second.events, equalTo(expected))
    }

    @Test
    fun `Given transition retried by contention, When dispatch, Then committed values are observed`() = runBlocking {
        val observer = RecordingObserver()
        lateinit var store: Store<Int, Int>
        var isContended = false
        store = StoreMaterialScope(
            baseCoroutineScope = CoroutineScope(Dispatchers.Default),
            configuration = StoreConfiguration(defaultStateObservers = listOf(observer))
        ).createStore(
            initState = 0,
            reduce = Reduce(
                transition = Transition.Node<Int, Int> { action, current ->
                    if (action == 1 && isContended.not()) {
                        isContended = true
                        runBlocking { store.dispatch(10).join() }
                    }
                    current + action
                }
            )
        )

        store.dispatch(1).join()

        assertThat(observer.events, equalTo(listOf("created:0", "10:0->10", "1:10->11")))
        val (first, second) = observer.stateVersions
        assertThat(second > first, equalTo(true))
    }

    @Test
    fun `When dispatch, Then state version increases only for changed state`() = runTest {
        val observer = RecordingObserver()
        val store = scopeOf(observer).createStore(initState = 0, reduce = sumReduce())

        store.dispatch(1).join()
        store.dispatch(0).join()
        store.dispatch(2).join()

        val (first, unchanged, second) = observer.stateVersions
        assertThat(unchanged, equalTo(0L))
        assertThat(first > 0, equalTo(true))
        assertThat(second > first, equalTo(true))
    }

    private fun TestScope.scopeOf(vararg observers: GlobalStateObserver) = StoreMaterialScope(
        baseCoroutineScope = this,
        configuration = StoreConfiguration(defaultStateObservers = observers.toList())
    )
}

private fun sumTransition() = Transition.Node<Int, Int> { action, current -> current + action }

private fun sumReduce() = Reduce<Int, Int>(transition = sumTransition())

private class RecordingObserver : GlobalStateObserver {
    val events = mutableListOf<String>()
    val stateVersions = mutableListOf<Long>()

    override fun onStoreCreated(initState: Any) {
        events += "created:$initState"
    }

    override fun onActionProcessed(action: Any, before: Any, after: Any, stateVersion: Long) {
        stateVersions += stateVersion
        events += "$action:$before->$after"
    }
}
