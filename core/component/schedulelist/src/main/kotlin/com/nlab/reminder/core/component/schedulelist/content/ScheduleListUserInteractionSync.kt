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
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentHashSetOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.time.Duration

/**
 * Completion and selection state of a schedule list, shared by the View and Compose lists.
 *
 * Both states are [SyncableState]s: user changes show at once, and synced values from the list items
 * follow the [SyncableState] rules. Each user change is also queued as an event for the screen's consumer:
 * - Completion: every event, in order, after the first completion sync, whatever the lifecycle state.
 *   An event that arrives while no consumer is set is dropped.
 * - Selection: only the latest event, after the first selection sync, only while started.
 *   Each event is delivered once, so restarting the screen or changing the consumer never delivers an old
 *   selection again.
 *
 * Each forwarder takes events from a single queue, so run at most one [forwardCompletionUpdates] and one
 * [forwardSelectionUpdates] at a time. Call every function on the thread of [scope]'s dispatcher (the main thread
 * for a UI scope).
 *
 * @author Thalys
 */
internal class ScheduleListUserInteractionSync(
    scope: CoroutineScope,
    syncDelay: Duration = SyncableState.DEFAULT_SYNC_DELAY,
) {
    private val completionCheckedState = SyncableState<PersistentSet<ScheduleId>>(
        scope = scope,
        initialValue = persistentHashSetOf(),
        syncDelay = syncDelay,
    )
    private val selectedState = SyncableState<PersistentSet<ScheduleId>>(
        scope = scope,
        initialValue = persistentHashSetOf(),
        syncDelay = syncDelay,
    )
    private val firstCompletionSync = CompletableDeferred<Unit>()
    private val firstSelectionSync = CompletableDeferred<Unit>()
    private val completionUpdates = Channel<CompletionUpdate>(
        capacity = COMPLETION_UPDATE_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    // Latest selection event with its sequence. Delivery is marked by sequence in the same step as the consumer call,
    // so a stop or consumer change that cancels the forwarder can neither drop nor repeat an event.
    private val latestSelectionUpdate = MutableStateFlow<SequencedSelectionUpdate?>(null)
    private var latestSelectionUpdateSequence = NO_SEQUENCE
    private var latestDeliveredSelectionUpdateSequence = NO_SEQUENCE

    val completionCheckedIds: StateFlow<PersistentSet<ScheduleId>> = completionCheckedState.state
    val selectedIds: StateFlow<PersistentSet<ScheduleId>> = selectedState.state

    fun syncCompletionChecked(ids: PersistentSet<ScheduleId>) {
        completionCheckedState.sync(ids)
        firstCompletionSync.complete(Unit)
    }

    fun syncSelected(ids: PersistentSet<ScheduleId>) {
        selectedState.sync(ids)
        firstSelectionSync.complete(Unit)
    }

    fun updateCompletion(update: CompletionUpdate) {
        val current = completionCheckedState.snapshot()
        completionCheckedState.set(if (update.targetCompleted) current.add(update.id) else current.remove(update.id))
        completionUpdates.trySend(update)
    }

<<<<<<< HEAD
    /** Whether the first selection sync happened; until then the decided selection is empty, not the rows' one. */
    val isSelectionSynced: Boolean get() = firstSelectionSync.isCompleted

    /** Whether [id] is selected in the latest decided value (not the collected state, which lags). */
||||||| 92cc0089
=======
    /**
     * Whether [id] is selected, including a change that [selectedIds] has not emitted yet.
     */
>>>>>>> origin/feature/issue958
    fun isSelected(id: ScheduleId): Boolean = id in selectedState.snapshot()

    fun setSelected(id: ScheduleId, selected: Boolean) {
        setSelected(mapOf(id to selected))
    }

    /**
     * Sets several plans at once (drag-to-select, #959) on the latest decided value, and emits one [SelectionUpdate]
     * only when the set changed.
     */
    fun setSelected(changes: Map<ScheduleId, Boolean>) {
        val current = selectedState.snapshot()
        val updated = current.mutate { ids ->
            changes.forEach { (id, selected) -> if (selected) ids.add(id) else ids.remove(id) }
        }
        if (current != updated) {
            selectedState.set(updated)
            latestSelectionUpdate.value = SequencedSelectionUpdate(
                update = SelectionUpdate(selectedIds = updated),
                sequence = ++latestSelectionUpdateSequence,
            )
        }
    }

    /**
     * Flips the selection of [id] from the latest decided value (not the collected state, which lags), as a press on
     * a selection button does (#955). Ignored before the first selection sync: until then the decided value is empty,
     * not the selection the rows show. Like [setSelected], it does not see a later sync that is still waiting for its
     * delay; that sync replaces the result when it applies.
     */
    fun toggleSelected(id: ScheduleId) {
<<<<<<< HEAD
        if (isSelectionSynced.not()) return
||||||| 92cc0089
        if (firstSelectionSync.isCompleted.not()) return
        setSelected(id, selected = id !in selectedState.snapshot())
=======
        if (firstSelectionSync.isCompleted.not()) return
>>>>>>> origin/feature/issue958
        setSelected(id, selected = isSelected(id).not())
    }

    /**
     * Hands every completion event to the latest consumer from [consumers], once the first completion sync happened.
     * Suspends until cancelled.
     *
     * [consumers] must emit its current consumer as soon as it is collected, without suspending first
     * (a [kotlinx.coroutines.flow.StateFlow] or a [kotlinx.coroutines.flow.SharedFlow] with replay). Events held
     * before the first sync go to that consumer; a flow that suspends before its first value finds no consumer yet,
     * and those events are dropped like any event that arrives while no consumer is set.
     */
    suspend fun forwardCompletionUpdates(consumers: Flow<(CompletionUpdate) -> Unit>) {
        firstCompletionSync.await()
        coroutineScope {
            var currentConsumer: ((CompletionUpdate) -> Unit)? = null
            // Undispatched, so a consumer that is already set receives the events queued before the first sync.
            launch(start = CoroutineStart.UNDISPATCHED) { consumers.collect { currentConsumer = it } }
            for (update in completionUpdates) {
                currentConsumer?.invoke(update)
            }
        }
    }

    /**
     * Hands the latest selection event to the latest consumer from [consumers] while [started] is true,
     * once the first selection sync happened. Suspends until cancelled.
     */
    suspend fun forwardSelectionUpdates(started: Flow<Boolean>, consumers: Flow<(SelectionUpdate) -> Unit>) {
        firstSelectionSync.await()
        started.distinctUntilChanged().collectLatest { isStarted ->
            if (isStarted.not()) return@collectLatest
            consumers.collectLatest { consumer ->
                latestSelectionUpdate.collect { sequenced ->
                    if (sequenced == null || sequenced.sequence <= latestDeliveredSelectionUpdateSequence) return@collect
                    latestDeliveredSelectionUpdateSequence = sequenced.sequence
                    consumer(sequenced.update)
                }
            }
        }
    }

    private class SequencedSelectionUpdate(val update: SelectionUpdate, val sequence: Long)

    private companion object {
        const val COMPLETION_UPDATE_CAPACITY = 128
        const val NO_SEQUENCE = 0L
    }
}
