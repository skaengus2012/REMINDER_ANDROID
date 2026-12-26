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

package com.nlab.reminder.apps.statekit

import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class StateKitStateReporterTest {
    private val dashboards = mutableListOf<Map<String, String>>()
    private val histories = mutableListOf<List<String>>()
    private val reporter = StateKitStateReporter(
        showDashboard = { sections -> dashboards += sections },
        addHistory = { store, action, before, after -> histories += listOf(store, action, before, after) }
    )

    @Test
    fun `When store created, Then dashboard shows initial state without history`() {
        reporter.onStoreCreated(Screen.Loading)

        assertThat(dashboards, equalTo(listOf(mapOf("Screen" to formatState(Screen.Loading)))))
        assertThat(histories, equalTo(emptyList()))
    }

    @Test
    fun `Given sealed state changed, When action processed, Then same section shows new class`() {
        val before = Screen.Loading
        val after = Screen.Success(title = "title", count = 1)

        reporter.onStoreCreated(before)
        reporter.onActionProcessed(action = Mode.On, before = before, after = after, stateVersion = 1)

        assertThat(dashboards.last(), equalTo(mapOf("Screen" to formatState(after))))
        assertThat(
            histories,
            equalTo(listOf(listOf("Screen", formatState(Mode.On), formatState(before), formatState(after))))
        )
    }

    @Test
    fun `Given multiple stores, When reported, Then dashboard contains every store`() {
        reporter.onStoreCreated(Screen.Loading)
        reporter.onStoreCreated(PlainState(1))
        reporter.onActionProcessed(action = Mode.On, before = PlainState(1), after = PlainState(2), stateVersion = 1)

        assertThat(
            dashboards.last(),
            equalTo(mapOf("Screen" to formatState(Screen.Loading), "PlainState" to formatState(PlainState(2))))
        )
    }

    @Test
    fun `Given state not changed, When action processed, Then history is added`() {
        reporter.onActionProcessed(action = Mode.On, before = PlainState(1), after = PlainState(1), stateVersion = 0)

        assertThat(histories.size, equalTo(1))
    }

    @Test
    fun `Given older change reported later, When action processed, Then dashboard keeps newer state`() {
        reporter.onActionProcessed(Mode.On, before = PlainState(2), after = PlainState(3), stateVersion = 2)
        reporter.onActionProcessed(Mode.On, before = PlainState(1), after = PlainState(2), stateVersion = 1)

        assertThat(dashboards.last(), equalTo(mapOf("PlainState" to formatState(PlainState(3)))))
        assertThat(histories.size, equalTo(2))
    }

    @Test
    fun `Given unchanged action reported later, When action processed, Then dashboard keeps newer state`() {
        reporter.onActionProcessed(Mode.On, before = PlainState(1), after = PlainState(2), stateVersion = 1)
        reporter.onActionProcessed(Mode.On, before = PlainState(1), after = PlainState(1), stateVersion = 0)

        assertThat(dashboards.last(), equalTo(mapOf("PlainState" to formatState(PlainState(2)))))
    }

    @Test
    fun `When reported concurrently, Then every history is added`() {
        val threads = List(8) {
            Thread {
                repeat(100) { reporter.onActionProcessed(Mode.On, PlainState(it), PlainState(it + 1), it + 1L) }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }

        assertThat(histories.size, equalTo(800))
    }
}
