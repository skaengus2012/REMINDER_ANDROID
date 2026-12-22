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

package com.nlab.reminder.core.androidx.compose.runtime

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.unconfinedTestDispatcher
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * Compared by identity, so that every accumulation is a distinct value.
 */
private class Accumulated(val source: Int)

private class AccumulatedStateInFixture(
    val upstream: MutableStateFlow<Int>,
    val initialValue: Accumulated,
    val prevs: MutableList<Accumulated>,
    val state: StateFlow<Accumulated>,
)

private fun TestScope.genFixture(upstreamValue: Int = 1): AccumulatedStateInFixture {
    val upstream = MutableStateFlow(upstreamValue)
    val initialValue = Accumulated(source = upstreamValue)
    val prevs = mutableListOf<Accumulated>()
    val state = upstream.accumulatedStateIn(
        scope = backgroundScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = STOP_TIMEOUT_MILLIS),
        accumulator = { prev, next ->
            prevs += prev
            Accumulated(source = next)
        },
        initialValueTransform = { initialValue }
    )
    return AccumulatedStateInFixture(upstream, initialValue, prevs, state)
}

private fun TestScope.subscribe(
    state: StateFlow<Accumulated>,
    collected: MutableList<Accumulated> = mutableListOf()
) = backgroundScope.launch(unconfinedTestDispatcher) {
    state.collect { collected += it }
}

/**
 * @author Thalys
 */
class AccumulatedStateInTest {
    @Test
    fun `Given upstream, When not subscribed yet, Then value is initialValueTransform result`() = runTest {
        val fixture = genFixture()

        assertThat(fixture.state.value, sameInstance(fixture.initialValue))
    }

    @Test
    fun `Given upstream, When first subscribed, Then accumulator receives initialValueTransform result as prev`() = runTest {
        val fixture = genFixture(upstreamValue = 1)

        subscribe(fixture.state)
        runCurrent()

        assertThat(fixture.prevs.size, equalTo(1))
        assertThat(fixture.prevs.first(), sameInstance(fixture.initialValue))
        assertThat(fixture.state.value.source, equalTo(1))
    }

    @Test
    fun `Given subscribed and accumulated, When resubscribed after timeout, Then accumulator receives last accumulated value as prev`() = runTest {
        val fixture = genFixture(upstreamValue = 1)
        val firstSubscription = subscribe(fixture.state)
        runCurrent()
        fixture.upstream.value = 2
        runCurrent()
        val lastAccumulated = fixture.state.value
        firstSubscription.cancel()
        advanceTimeBy(STOP_TIMEOUT_MILLIS + 1)
        fixture.prevs.clear()

        subscribe(fixture.state)
        runCurrent()

        assertThat(fixture.prevs.first(), sameInstance(lastAccumulated))
    }

    @Test
    fun `Given subscribed and accumulated, When resubscribed after timeout, Then subscriber never receives initial value again`() = runTest {
        val fixture = genFixture(upstreamValue = 1)
        val firstSubscription = subscribe(fixture.state)
        runCurrent()
        fixture.upstream.value = 2
        runCurrent()
        firstSubscription.cancel()
        advanceTimeBy(STOP_TIMEOUT_MILLIS + 1)

        val collected = mutableListOf<Accumulated>()
        subscribe(fixture.state, collected)
        runCurrent()

        assertThat(collected.none { it === fixture.initialValue }, equalTo(true))
        assertThat(fixture.state.value.source, equalTo(2))
    }

    @Test
    fun `Given subscribed and accumulated, When unsubscribed past timeout, Then value keeps last accumulated value`() = runTest {
        val fixture = genFixture(upstreamValue = 1)
        val subscription = subscribe(fixture.state)
        runCurrent()
        fixture.upstream.value = 2
        runCurrent()
        val lastAccumulated = fixture.state.value

        subscription.cancel()
        advanceTimeBy(STOP_TIMEOUT_MILLIS + 1)
        fixture.upstream.value = 3
        runCurrent()

        assertThat(fixture.state.value, sameInstance(lastAccumulated))
    }

    @Test
    fun `Given upstream changed while unsubscribed, When resubscribed after timeout, Then latest upstream value is accumulated onto last accumulated value`() = runTest {
        val fixture = genFixture(upstreamValue = 1)
        val firstSubscription = subscribe(fixture.state)
        runCurrent()
        val lastAccumulated = fixture.state.value
        firstSubscription.cancel()
        advanceTimeBy(STOP_TIMEOUT_MILLIS + 1)
        fixture.upstream.value = 3
        fixture.prevs.clear()

        subscribe(fixture.state)
        runCurrent()

        assertThat(fixture.prevs, equalTo(listOf(lastAccumulated)))
        assertThat(fixture.state.value.source, equalTo(3))
    }

    @Test
    fun `Given eagerly started on unconfined dispatcher, When created, Then upstream value accumulated onto initial value`() = runTest {
        val upstream = MutableStateFlow(1)
        val prevs = mutableListOf<String>()

        val state = upstream.accumulatedStateIn(
            scope = backgroundScope + UnconfinedTestDispatcher(testScheduler),
            started = SharingStarted.Eagerly,
            accumulator = { prev, next ->
                prevs += prev
                "$prev>$next"
            },
            initialValueTransform = { "init$it" }
        )

        assertThat(prevs, equalTo(listOf("init1")))
        assertThat(state.value, equalTo("init1>1"))
    }
}
