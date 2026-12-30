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

import com.nlab.statekit.internal.infra.collectWhileSubscribed
import com.nlab.statekit.dispatch.ActionDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * When a flow bootstrap starts collecting its action stream.
 *
 * Each action of the stream is dispatched without waiting for the suspend effects of the previous action:
 * - The transition and the non-suspend effects of an action run, and its suspend effects are launched, before the
 *   next action is received. Transitions are therefore applied in emission order on any dispatcher.
 * - The suspend effects of different actions run at the same time. There is no backpressure: when the stream emits
 *   faster than the suspend effects finish, the effects keep accumulating.
 * - Collecting ends after the stream completes (or fails, see below) and every suspend effect in flight has finished.
 * - Stopping [WhileSubscribed] cancels the suspend effects in flight.
 *
 * Exceptions are reported to the [kotlinx.coroutines.CoroutineExceptionHandler] of the store:
 * - When dispatching one action fails (its transition or an effect throws), the exception is reported and the
 *   next action of the stream is still dispatched.
 * - When the action stream itself throws, the exception is reported at once and no more actions are received.
 *   The suspend effects in flight are not cancelled. [Eagerly] and [Lazily] do not collect again.
 *   [WhileSubscribed] collects again the next time the state becomes subscribed after it was unsubscribed for
 *   [WhileSubscribed.stopTimeoutMillis].
 *
 * When the store has no handler, the exception is thrown from the bootstrap job at once and collecting stops.
 * This cancels the suspend effects in flight.
 *
 * A [kotlinx.coroutines.CancellationException] stops collecting only when the bootstrap coroutine itself is
 * cancelled. A cancellation exception thrown while the bootstrap is still active is reported to the handler like any
 * other exception. When the store has no handler, it is rethrown and only cancels the bootstrap job silently: unlike
 * other exceptions, it does not fail the store scope.
 *
 * @author Doohyun
 */
sealed interface DeliveryStarted {
    data object Eagerly : DeliveryStarted
    data object Lazily : DeliveryStarted
    class WhileSubscribed(val stopTimeoutMillis: Long = 0) : DeliveryStarted {
        init {
            require(stopTimeoutMillis >= 0)
        }
    }
}

internal class FlowBootstrap<out A : Any>(
    private val actionStream: Flow<A>,
    private val started: DeliveryStarted,
) : Bootstrap<A>() {
    override fun onFetched(
        coroutineScope: CoroutineScope,
        actionDispatcher: ActionDispatcher<A>,
        stateSubscriptionCount: StateFlow<Int>
    ): Set<Job> {
        val job = when (started) {
            is DeliveryStarted.Eagerly -> coroutineScope.launch {
                actionStream.collectReporting(actionDispatcher)
            }

            is DeliveryStarted.Lazily -> coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                suspend fun Flow<Int>.awaitUntilPositive(): Int {
                    val positivePredicate = { num: Int -> num > 0 }
                    return first(positivePredicate)
                }

                stateSubscriptionCount.awaitUntilPositive()
                actionStream.collectReporting(actionDispatcher)
            }

            is DeliveryStarted.WhileSubscribed -> collectWhileSubscribed(
                coroutineScope,
                stateSubscriptionCount,
                started.stopTimeoutMillis,
                collector = { actionStream.collectReporting(actionDispatcher) }
            )
        }
        return setOf(job)
    }
}

/**
 * Collects the action stream and dispatches each action without waiting for the suspend effects of the previous one.
 *
 * - Each action is dispatched in its own child coroutine started with [CoroutineStart.UNDISPATCHED]. The child runs
 *   on the collecting thread until its first suspension point, so the transition, the non-suspend effects and the
 *   launch of the suspend effects all finish before the next action is received. Transitions are therefore applied
 *   in emission order on any dispatcher; only the suspend effects of different actions overlap.
 * - When dispatching one action fails, the exception is reported and the next action is still dispatched.
 *   Without a handler, the child fails, which cancels the other children and the collection and fails the
 *   bootstrap job.
 * - When the upstream flow throws, the exception is reported and the collection ends normally after the effects
 *   already in flight have finished: they are not cancelled. Without a handler, the exception is thrown at once,
 *   which cancels the effects in flight.
 * - A [CancellationException] is rethrown only when the bootstrap coroutine is cancelled.
 *   Otherwise it is reported like any other exception. Without a handler, it cancels the whole collection, as a
 *   rethrown cancellation of the stream did before.
 *
 * See [reportOrThrow] for how an exception is reported.
 */
private suspend fun <A : Any> Flow<A>.collectReporting(actionDispatcher: ActionDispatcher<A>): Unit = coroutineScope {
    try {
        collect { action ->
            // Without a handler, a failed dispatch cancels this scope. Stop before dispatching the next action,
            // even when the upstream does not check for cancellation itself.
            ensureActive()
            launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    actionDispatcher.dispatchReporting(action)
                } catch (e: CancellationException) {
                    // Only reached without a handler (or when this scope is already cancelled).
                    // Cancel the whole collection, not only this child.
                    this@coroutineScope.cancel(e)
                    throw e
                }
            }
        }
    } catch (e: CancellationException) {
        reportUnlessCancelled(e)
    } catch (t: Throwable) {
        reportOrThrow(t)
    }
}

private suspend fun <A : Any> ActionDispatcher<A>.dispatchReporting(action: A) {
    try {
        dispatch(action)
    } catch (e: CancellationException) {
        reportUnlessCancelled(e)
    } catch (t: Throwable) {
        reportOrThrow(t)
    }
}

/**
 * Rethrows when the bootstrap coroutine itself is cancelled.
 * Otherwise [cancellationException] did not come from this coroutine (for example a cancellation of another job),
 * so it is handled as a failure with [reportOrThrow].
 */
private suspend fun reportUnlessCancelled(cancellationException: CancellationException) {
    currentCoroutineContext().ensureActive()
    reportOrThrow(cancellationException)
}

/**
 * Reports [throwable] to the [CoroutineExceptionHandler] of the current coroutine context.
 * When the context has no handler, rethrows [throwable].
 */
private suspend fun reportOrThrow(throwable: Throwable) {
    val coroutineContext = currentCoroutineContext()
    val exceptionHandler = coroutineContext[CoroutineExceptionHandler] ?: throw throwable
    exceptionHandler.handleException(coroutineContext, throwable)
}
