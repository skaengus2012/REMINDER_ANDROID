/*
 * Copyright (C) 2025 The N's lab Open Source Project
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

import com.nlab.reminder.core.kotlinx.coroutines.flow.channelFlow
import com.nlab.reminder.core.kotlinx.coroutines.flow.combine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * A value changed locally by the user and synced from an external source.
 *
 * - [set] is applied at once.
 * - The first [sync] is applied at once; every later one is applied [syncDelay] late.
 *   A newer [sync] within that time replaces the pending one. A [set] restarts the wait,
 *   and the pending [sync] is applied [syncDelay] after it.
 *
 * Values are ordered by sequence numbers, not by time, so two [set] calls in a row are never treated as one.
 * Call [set], [sync] and [snapshot] on the thread of [scope]'s dispatcher (the main thread for a UI scope).
 *
 * @author Thalys
 */
internal class SyncableState<T>(
    scope: CoroutineScope,
    initialValue: T,
    private val syncDelay: Duration = DEFAULT_SYNC_DELAY,
) {
    private val syncFlow = MutableStateFlow(value = SequencedValue(initialValue, NO_SEQUENCE))
    private val localFlow = MutableStateFlow(value = SequencedValue(initialValue, NO_SEQUENCE))

    private var latestLocalSequence = NO_SEQUENCE
    private var latestSyncSequence = NO_SEQUENCE
    private var latestLocalAppliedSequence = NO_SEQUENCE
    private var latestSyncAppliedSequence = NO_SEQUENCE
    private var latestAppliedValue = initialValue

    val state: StateFlow<T> = channelFlow {
        val combinedState = MutableSharedFlow<T>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        launch {
            combinedState.collect { send(it) }
        }
        launch {
            combine(localFlow, syncFlow, ::Pair).collectLatest { (local, sync) ->
                var alreadyDelayed = false
                if (local.sequence > latestLocalAppliedSequence) {
                    latestLocalAppliedSequence = local.sequence
                    latestAppliedValue = local.data
                    combinedState.tryEmit(local.data)
                    delay(syncDelay)
                    alreadyDelayed = true
                }

                if (sync.sequence > latestSyncAppliedSequence) {
                    if (latestSyncAppliedSequence != NO_SEQUENCE && alreadyDelayed.not()) {
                        delay(syncDelay)
                    }
                    latestSyncAppliedSequence = sync.sequence
                    latestAppliedValue = sync.data
                    combinedState.tryEmit(sync.data)
                }
            }
        }
    }.stateIn(scope = scope, started = SharingStarted.Eagerly, initialValue = initialValue)

    fun set(value: T) {
        localFlow.value = SequencedValue(value, sequence = ++latestLocalSequence)
    }

    fun sync(value: T) {
        syncFlow.value = SequencedValue(value, sequence = ++latestSyncSequence)
    }

    /**
     * The latest value, including one that is decided but not yet emitted by [state]: a pending [set], or the first
     * [sync], which applies without a delay and so is decided as soon as it is called.
     */
    fun snapshot(): T {
        if (latestLocalSequence > latestLocalAppliedSequence) return localFlow.value.data
        if (latestSyncAppliedSequence == NO_SEQUENCE && latestSyncSequence > NO_SEQUENCE) return syncFlow.value.data
        return latestAppliedValue
    }

    companion object {
        val DEFAULT_SYNC_DELAY: Duration = 300.milliseconds
        private const val NO_SEQUENCE = 0L
    }

    private class SequencedValue<T>(val data: T, val sequence: Long)
}
