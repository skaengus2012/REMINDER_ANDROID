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

package com.nlab.reminder.core.component.schedulelist.content

import com.nlab.reminder.core.component.schedulelist.ui.content.CompletionUpdate
import com.nlab.reminder.core.component.schedulelist.ui.content.SelectionUpdate
import com.nlab.reminder.core.data.model.ScheduleId
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

/**
 * @author Thalys
 */
class ScheduleListUserInteractionSyncTest {
    @Test
    fun `Given created, When states observed, Then both are empty`() = runTest {
        val sync = createSync(backgroundScope)
        runCurrent()

        assertThat(sync.completionCheckedIds.value, equalTo(persistentSetOf()))
        assertThat(sync.selectedIds.value, equalTo(persistentSetOf()))
    }

    @Test
    fun `Given nothing synced, When completion checked ids synced, Then state is updated at once`() = runTest {
        val sync = createSync(backgroundScope)

        sync.syncCompletionChecked(persistentSetOf(ID_1, ID_2))
        runCurrent()

        assertThat(sync.completionCheckedIds.value, equalTo(persistentSetOf(ID_1, ID_2)))
    }

    @Test
    fun `Given first completion sync applied, When synced again, Then state is updated after sync delay`() = runTest {
        val sync = createSync(backgroundScope)
        sync.syncCompletionChecked(persistentSetOf(ID_1))
        runCurrent()

        sync.syncCompletionChecked(persistentSetOf(ID_2))
        advanceTimeBy(SYNC_DELAY - 1.milliseconds)
        runCurrent()
        assertThat(sync.completionCheckedIds.value, equalTo(persistentSetOf(ID_1)))

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertThat(sync.completionCheckedIds.value, equalTo(persistentSetOf(ID_2)))
    }

    @Test
    fun `Given first selection sync applied, When synced again, Then state is updated after sync delay`() = runTest {
        val sync = createSync(backgroundScope)
        sync.syncSelected(persistentSetOf(ID_1))
        runCurrent()
        assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_1)))

        sync.syncSelected(persistentSetOf(ID_2))
        advanceTimeBy(SYNC_DELAY - 1.milliseconds)
        runCurrent()
        assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_1)))

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_2)))
    }

    @Test
    fun `Given custom sync delay, When synced again, Then states are updated after custom delay`() = runTest {
        val sync = ScheduleListUserInteractionSync(scope = backgroundScope, syncDelay = 50.milliseconds)
        sync.syncCompletionChecked(persistentSetOf(ID_1))
        sync.syncSelected(persistentSetOf(ID_1))
        runCurrent()

        sync.syncCompletionChecked(persistentSetOf(ID_2))
        sync.syncSelected(persistentSetOf(ID_2))
        advanceTimeBy(50.milliseconds)
        runCurrent()

        assertThat(sync.completionCheckedIds.value, equalTo(persistentSetOf(ID_2)))
        assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_2)))
    }

    @Test
    fun `Given completion checked ids, When completion updated, Then state is updated at once`() = runTest {
        val sync = createSync(backgroundScope)
        sync.syncCompletionChecked(persistentSetOf(ID_1))
        runCurrent()

        sync.updateCompletion(CompletionUpdate(id = ID_2, targetCompleted = true))
        runCurrent()
        assertThat(sync.completionCheckedIds.value, equalTo(persistentSetOf(ID_1, ID_2)))

        sync.updateCompletion(CompletionUpdate(id = ID_1, targetCompleted = false))
        runCurrent()
        assertThat(sync.completionCheckedIds.value, equalTo(persistentSetOf(ID_2)))
    }

    @Test
    fun `Given selected ids, When selection changed, Then state is updated at once`() = runTest {
        val sync = createSync(backgroundScope)
        sync.syncSelected(persistentSetOf(ID_1))
        runCurrent()

        sync.setSelected(ID_2, selected = true)
        runCurrent()
        assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_1, ID_2)))

        sync.setSelected(ID_1, selected = false)
        runCurrent()
        assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_2)))
    }

    @Test
    fun `Given selection changed but not yet emitted, When isSelected invoked, Then latest selection is returned`() =
        runTest {
            val sync = createSync(backgroundScope)
            sync.syncSelected(persistentSetOf(ID_1))
            runCurrent()

            sync.setSelected(ID_1, selected = false)
            sync.setSelected(ID_2, selected = true)

            assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_1)))
            assertThat(sync.isSelected(ID_1), equalTo(false))
            assertThat(sync.isSelected(ID_2), equalTo(true))
        }

    @Test
    fun `Given completion events made before first sync, When first sync applied, Then every event is forwarded in order`() =
        runTest {
            val sync = createSync(backgroundScope)
            val received = mutableListOf<CompletionUpdate>()
            forwardCompletionUpdates(sync, consumers = MutableStateFlow { received += it })
            val updates = listOf(
                CompletionUpdate(id = ID_1, targetCompleted = true),
                CompletionUpdate(id = ID_2, targetCompleted = true),
                CompletionUpdate(id = ID_1, targetCompleted = false),
            )

            updates.forEach(sync::updateCompletion)
            runCurrent()
            assertThat(received, equalTo(emptyList()))

            sync.syncCompletionChecked(persistentSetOf())
            runCurrent()
            assertThat(received, equalTo(updates))
        }

    @Test
    fun `Given completion consumer changed, When completion updated, Then only new consumer receives event`() =
        runTest {
            val sync = createSync(backgroundScope)
            val firstReceived = mutableListOf<CompletionUpdate>()
            val secondReceived = mutableListOf<CompletionUpdate>()
            val consumers = MutableStateFlow<(CompletionUpdate) -> Unit> { firstReceived += it }
            forwardCompletionUpdates(sync, consumers)
            sync.syncCompletionChecked(persistentSetOf())
            runCurrent()

            consumers.value = { secondReceived += it }
            runCurrent()
            val update = CompletionUpdate(id = ID_1, targetCompleted = true)
            sync.updateCompletion(update)
            runCurrent()

            assertThat(firstReceived, equalTo(emptyList()))
            assertThat(secondReceived, equalTo(listOf(update)))
        }

    @Test
    fun `Given more than 128 completion events before first sync, When first sync applied, Then latest 128 are forwarded`() =
        runTest {
            val sync = createSync(backgroundScope)
            val received = mutableListOf<CompletionUpdate>()
            forwardCompletionUpdates(sync, consumers = MutableStateFlow { received += it })
            val updates = List(size = 130) { index ->
                CompletionUpdate(id = ScheduleId(rawId = index.toLong()), targetCompleted = true)
            }

            updates.forEach(sync::updateCompletion)
            sync.syncCompletionChecked(persistentSetOf())
            runCurrent()

            assertThat(received, equalTo(updates.drop(2)))
        }

    @Test
    fun `Given completion already checked, When same completion updated, Then event is still forwarded`() = runTest {
        val sync = createSync(backgroundScope)
        val received = mutableListOf<CompletionUpdate>()
        forwardCompletionUpdates(sync, consumers = MutableStateFlow { received += it })
        sync.syncCompletionChecked(persistentSetOf(ID_1))
        runCurrent()

        val update = CompletionUpdate(id = ID_1, targetCompleted = true)
        sync.updateCompletion(update)
        runCurrent()

        assertThat(received, equalTo(listOf(update)))
        assertThat(sync.completionCheckedIds.value, equalTo(persistentSetOf(ID_1)))
    }

    @Test
    fun `Given no completion consumer, When completion updated, Then event is dropped`() = runTest {
        val sync = createSync(backgroundScope)
        val received = mutableListOf<CompletionUpdate>()
        val consumers = MutableSharedFlow<(CompletionUpdate) -> Unit>(replay = 1)
        forwardCompletionUpdates(sync, consumers)
        sync.syncCompletionChecked(persistentSetOf())
        runCurrent()

        sync.updateCompletion(CompletionUpdate(id = ID_1, targetCompleted = true))
        runCurrent()
        consumers.emit { received += it }
        runCurrent()
        val update = CompletionUpdate(id = ID_2, targetCompleted = true)
        sync.updateCompletion(update)
        runCurrent()

        assertThat(received, equalTo(listOf(update)))
    }

    @Test
    fun `Given selection changed before first sync, When first sync applied, Then latest selection is forwarded`() =
        runTest {
            val sync = createSync(backgroundScope)
            val received = mutableListOf<SelectionUpdate>()
            forwardSelectionUpdates(sync, started = MutableStateFlow(true), consumers = MutableStateFlow { received += it })

            sync.setSelected(ID_1, selected = true)
            sync.setSelected(ID_2, selected = true)
            runCurrent()
            assertThat(received, equalTo(emptyList()))

            sync.syncSelected(persistentSetOf())
            runCurrent()
            assertThat(received, equalTo(listOf(SelectionUpdate(selectedIds = setOf(ID_1, ID_2)))))
        }

    @Test
    fun `Given started, When selection changed, Then selection is forwarded at once`() = runTest {
        val sync = createSync(backgroundScope)
        val received = mutableListOf<SelectionUpdate>()
        forwardSelectionUpdates(sync, started = MutableStateFlow(true), consumers = MutableStateFlow { received += it })
        sync.syncSelected(persistentSetOf())
        runCurrent()

        sync.setSelected(ID_1, selected = true)
        runCurrent()
        sync.setSelected(ID_1, selected = false)
        runCurrent()

        assertThat(
            received,
            equalTo(listOf(SelectionUpdate(selectedIds = setOf(ID_1)), SelectionUpdate(selectedIds = emptySet())))
        )
    }

    @Test
    fun `Given selection unchanged, When selection set again, Then nothing is forwarded`() = runTest {
        val sync = createSync(backgroundScope)
        val received = mutableListOf<SelectionUpdate>()
        forwardSelectionUpdates(sync, started = MutableStateFlow(true), consumers = MutableStateFlow { received += it })
        sync.syncSelected(persistentSetOf(ID_1))
        runCurrent()

        sync.setSelected(ID_1, selected = true)
        sync.setSelected(ID_2, selected = false)
        runCurrent()

        assertThat(received, equalTo(emptyList()))
    }

    @Test
    fun `Given not started, When selection changed twice and started, Then only latest selection is forwarded once`() =
        runTest {
            val sync = createSync(backgroundScope)
            val received = mutableListOf<SelectionUpdate>()
            val started = MutableStateFlow(false)
            forwardSelectionUpdates(sync, started, consumers = MutableStateFlow { received += it })
            sync.syncSelected(persistentSetOf())
            runCurrent()

            sync.setSelected(ID_1, selected = true)
            sync.setSelected(ID_2, selected = true)
            runCurrent()
            assertThat(received, equalTo(emptyList()))

            started.value = true
            runCurrent()
            started.value = false
            runCurrent()
            started.value = true
            runCurrent()

            assertThat(received, equalTo(listOf(SelectionUpdate(selectedIds = setOf(ID_1, ID_2)))))
        }

    @Test
    fun `Given selection forwarded, When restarted after selection cleared by sync, Then old selection is not forwarded again`() =
        runTest {
            val sync = createSync(backgroundScope)
            val received = mutableListOf<SelectionUpdate>()
            val started = MutableStateFlow(true)
            forwardSelectionUpdates(sync, started, consumers = MutableStateFlow { received += it })
            sync.syncSelected(persistentSetOf())
            runCurrent()
            sync.setSelected(ID_1, selected = true)
            runCurrent()

            sync.syncSelected(persistentSetOf())
            advanceTimeBy(SYNC_DELAY)
            runCurrent()
            started.value = false
            runCurrent()
            started.value = true
            runCurrent()

            assertThat(received, equalTo(listOf(SelectionUpdate(selectedIds = setOf(ID_1)))))
            assertThat(sync.selectedIds.value, equalTo(persistentSetOf()))
        }

    @Test
    fun `Given selection changed in same round as stop, When restarted, Then selection is forwarded once`() = runTest {
        val sync = createSync(backgroundScope)
        val received = mutableListOf<SelectionUpdate>()
        val started = MutableStateFlow(true)
        forwardSelectionUpdates(sync, started, consumers = MutableStateFlow { received += it })
        sync.syncSelected(persistentSetOf())
        runCurrent()

        started.value = false
        sync.setSelected(ID_1, selected = true)
        runCurrent()
        assertThat(received, equalTo(emptyList()))

        started.value = true
        runCurrent()

        assertThat(received, equalTo(listOf(SelectionUpdate(selectedIds = setOf(ID_1)))))
    }

    @Test
    fun `Given no selection consumer, When consumer set, Then latest selection is forwarded`() = runTest {
        val sync = createSync(backgroundScope)
        val received = mutableListOf<SelectionUpdate>()
        val consumers = MutableSharedFlow<(SelectionUpdate) -> Unit>(replay = 1)
        forwardSelectionUpdates(sync, started = MutableStateFlow(true), consumers)
        sync.syncSelected(persistentSetOf())
        runCurrent()
        sync.setSelected(ID_1, selected = true)
        runCurrent()

        consumers.emit { received += it }
        runCurrent()

        assertThat(received, equalTo(listOf(SelectionUpdate(selectedIds = setOf(ID_1)))))
    }

    @Test
    fun `Given selection consumer changed, When selection changed, Then only new consumer receives selection`() =
        runTest {
            val sync = createSync(backgroundScope)
            val firstReceived = mutableListOf<SelectionUpdate>()
            val secondReceived = mutableListOf<SelectionUpdate>()
            val consumers = MutableStateFlow<(SelectionUpdate) -> Unit> { firstReceived += it }
            forwardSelectionUpdates(sync, started = MutableStateFlow(true), consumers)
            sync.syncSelected(persistentSetOf())
            runCurrent()

            consumers.value = { secondReceived += it }
            runCurrent()
            sync.setSelected(ID_1, selected = true)
            runCurrent()

            assertThat(firstReceived, equalTo(emptyList()))
            assertThat(secondReceived, equalTo(listOf(SelectionUpdate(selectedIds = setOf(ID_1)))))
        }

    @Test
    fun `Given selection forwarded, When consumer changed, Then new consumer does not receive old selection`() =
        runTest {
            val sync = createSync(backgroundScope)
            val firstReceived = mutableListOf<SelectionUpdate>()
            val secondReceived = mutableListOf<SelectionUpdate>()
            val consumers = MutableStateFlow<(SelectionUpdate) -> Unit> { firstReceived += it }
            forwardSelectionUpdates(sync, started = MutableStateFlow(true), consumers)
            sync.syncSelected(persistentSetOf())
            runCurrent()
            sync.setSelected(ID_1, selected = true)
            runCurrent()

            consumers.value = { secondReceived += it }
            runCurrent()

            assertThat(firstReceived, equalTo(listOf(SelectionUpdate(selectedIds = setOf(ID_1)))))
            assertThat(secondReceived, equalTo(emptyList()))
        }

    @Test
    fun `Given nothing synced, When selection toggled, Then nothing changes and nothing is emitted`() = runTest {
        val sync = createSync(backgroundScope)
        val received = mutableListOf<SelectionUpdate>()
        forwardSelectionUpdates(sync, started = MutableStateFlow(true), MutableStateFlow { received += it })
        runCurrent()

        sync.toggleSelected(ID_1)
        sync.syncSelected(persistentSetOf(ID_2))
        runCurrent()

        assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_2)))
        assertThat(received, equalTo(emptyList()))
    }

    @Test
    fun `Given selection synced, When an unselected plan toggled, Then it is selected at once and emitted`() = runTest {
        val sync = createSync(backgroundScope)
        val received = mutableListOf<SelectionUpdate>()
        forwardSelectionUpdates(sync, started = MutableStateFlow(true), MutableStateFlow { received += it })
        sync.syncSelected(persistentSetOf(ID_2))
        runCurrent()

        sync.toggleSelected(ID_1)
        runCurrent()

        assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_1, ID_2)))
        assertThat(received, equalTo(listOf(SelectionUpdate(selectedIds = setOf(ID_1, ID_2)))))
    }

    @Test
    fun `Given first selection sync not collected yet, When toggled, Then the update keeps the synced selection`() =
        runTest {
            val sync = createSync(backgroundScope)
            val received = mutableListOf<SelectionUpdate>()
            forwardSelectionUpdates(sync, started = MutableStateFlow(true), MutableStateFlow { received += it })
            runCurrent()

            sync.syncSelected(persistentSetOf(ID_2))
            sync.toggleSelected(ID_1)
            runCurrent()

            assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_1, ID_2)))
            assertThat(received, equalTo(listOf(SelectionUpdate(selectedIds = setOf(ID_1, ID_2)))))
        }

    @Test
    fun `Given selection synced, When a selected plan toggled, Then it is deselected at once and emitted`() = runTest {
        val sync = createSync(backgroundScope)
        val received = mutableListOf<SelectionUpdate>()
        forwardSelectionUpdates(sync, started = MutableStateFlow(true), MutableStateFlow { received += it })
        sync.syncSelected(persistentSetOf(ID_1, ID_2))
        runCurrent()

        sync.toggleSelected(ID_1)
        runCurrent()

        assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_2)))
        assertThat(received, equalTo(listOf(SelectionUpdate(selectedIds = setOf(ID_2)))))
    }

    @Test
    fun `Given selection synced, When toggled twice before the state is collected, Then the plan ends where it started`() =
        runTest {
            val sync = createSync(backgroundScope)
            val received = mutableListOf<SelectionUpdate>()
            forwardSelectionUpdates(sync, started = MutableStateFlow(true), MutableStateFlow { received += it })
            sync.syncSelected(persistentSetOf())
            runCurrent()

            sync.toggleSelected(ID_1)
            sync.toggleSelected(ID_1)
            runCurrent()

            assertThat(sync.selectedIds.value, equalTo(persistentSetOf()))
            assertThat(received.last(), equalTo(SelectionUpdate(selectedIds = emptySet())))
        }

    @Test
    fun `Given nothing synced, When selection read, Then it is not synced and nothing is selected`() = runTest {
        val sync = createSync(backgroundScope)

        assertThat(sync.isSelectionSynced, equalTo(false))
        assertThat(sync.isSelected(ID_1), equalTo(false))
    }

    @Test
    fun `Given selection synced, When selection read, Then it is the latest decided value`() = runTest {
        val sync = createSync(backgroundScope)
        sync.syncSelected(persistentSetOf(ID_1))
        runCurrent()

        sync.setSelected(ID_2, selected = true)

        assertThat(sync.isSelectionSynced, equalTo(true))
        assertThat(sync.isSelected(ID_1), equalTo(true))
        assertThat(sync.isSelected(ID_2), equalTo(true))
    }

    @Test
    fun `Given selection synced, When several plans set at once, Then the set changes at once and is emitted once`() =
        runTest {
            val sync = createSync(backgroundScope)
            val received = mutableListOf<SelectionUpdate>()
            forwardSelectionUpdates(sync, started = MutableStateFlow(true), MutableStateFlow { received += it })
            sync.syncSelected(persistentSetOf(ID_1))
            runCurrent()

            sync.setSelected(mapOf(ID_1 to false, ID_2 to true, ID_3 to true))
            runCurrent()

            assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_2, ID_3)))
            assertThat(received, equalTo(listOf(SelectionUpdate(selectedIds = setOf(ID_2, ID_3)))))
        }

    @Test
    fun `Given selection synced, When plans set to the values they have, Then nothing is emitted`() = runTest {
        val sync = createSync(backgroundScope)
        val received = mutableListOf<SelectionUpdate>()
        forwardSelectionUpdates(sync, started = MutableStateFlow(true), MutableStateFlow { received += it })
        sync.syncSelected(persistentSetOf(ID_1))
        runCurrent()

        sync.setSelected(mapOf(ID_1 to true, ID_2 to false))
        runCurrent()

        assertThat(received, equalTo(emptyList()))
    }

    @Test
    fun `Given a sync waiting for its delay, When plans set at once and the sync applies, Then the sync replaces them`() =
        runTest {
            val sync = createSync(backgroundScope)
            sync.syncSelected(persistentSetOf())
            runCurrent()
            sync.syncSelected(persistentSetOf(ID_3))

            sync.setSelected(mapOf(ID_1 to true, ID_2 to true))
            runCurrent()
            assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_1, ID_2)))

            advanceTimeBy(SYNC_DELAY)
            runCurrent()
            assertThat(sync.selectedIds.value, equalTo(persistentSetOf(ID_3)))
            assertThat(sync.isSelected(ID_1), equalTo(false))
        }

    companion object {
        private val ID_1 = ScheduleId(rawId = 1)
        private val ID_2 = ScheduleId(rawId = 2)
        private val ID_3 = ScheduleId(rawId = 3)
        private val SYNC_DELAY = 300.milliseconds
    }
}

private fun createSync(scope: CoroutineScope) = ScheduleListUserInteractionSync(scope = scope)

private fun TestScope.forwardCompletionUpdates(
    sync: ScheduleListUserInteractionSync,
    consumers: Flow<(CompletionUpdate) -> Unit>
) {
    backgroundScope.launch { sync.forwardCompletionUpdates(consumers) }
}

private fun TestScope.forwardSelectionUpdates(
    sync: ScheduleListUserInteractionSync,
    started: Flow<Boolean>,
    consumers: Flow<(SelectionUpdate) -> Unit>
) {
    backgroundScope.launch { sync.forwardSelectionUpdates(started, consumers) }
}
