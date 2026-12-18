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

package com.nlab.statekit.reduce

import com.nlab.statekit.dispatch.ActionDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * A side effect that runs for each dispatched action.
 *
 * Contracts:
 * - `current` is the state **before** the transition of the same action was applied.
 * - An exception thrown by a [Node] or a [SuspendNode] is collected, and the remaining effects keep running.
 *   The collected exceptions are reported after every effect of the action has finished: each one goes to the
 *   [kotlinx.coroutines.CoroutineExceptionHandler] of the store, or, when the store has no handler,
 *   [com.nlab.statekit.dispatch.ActionDispatcher.dispatch] throws the first one.
 * - A [kotlinx.coroutines.CancellationException] is rethrown when the coroutine scope of the effect is cancelled,
 *   so a cancelled [Node] also skips the effects after it. When it is thrown while the scope is still active (for
 *   example a `withTimeout` failure), it is collected like any other exception.
 * - An exception thrown by a [LifecycleNode] is not collected. It is thrown from
 *   [com.nlab.statekit.dispatch.ActionDispatcher.dispatch].
 *   - For an action that the store dispatches (a bootstrap or [com.nlab.statekit.store.Store.dispatch]), it also
 *     cancels the suspend effects already launched for the action, and the exceptions collected so far are dropped
 *     without being reported.
 *   - For an action dispatched from inside a suspend effect, it is thrown to that effect. Unless the effect rethrows
 *     it, it is collected and reported like any other effect exception.
 *
 * @author Doohyun
 */
sealed interface Effect<A : Any, S : Any> {
    fun interface Node<A : Any, S : Any> : Effect<A, S> {
        fun invoke(action: A, current: S)
    }

    fun interface SuspendNode<A : Any, S : Any> : Effect<A, S> {
        suspend fun invoke(action: A, current: S, actionDispatcher: ActionDispatcher<A>)
    }

    fun interface LifecycleNode<A : Any, S : Any> : Effect<A, S> {
        fun invoke(
            action: A,
            current: S,
            context: EffectContext,
            actionDispatcher: ActionDispatcher<A>,
        )
    }

    class Composite<A : Any, S : Any>(
        val head: Effect<A, S>,
        val tails: List<Effect<A, S>>
    ) : Effect<A, S>
}

fun <A : Any, S : Any> Effect<A, S>.launch(
    action: A,
    current: S,
    context: EffectContext,
    actionDispatcher: ActionDispatcher<A>
) {
    context.nodeStackPool.use { nodeStack ->
        launchInternal(node = this, action, current, context, actionDispatcher, nodeStack)
    }
}

private tailrec fun <A : Any, S : Any> launchInternal(
    node: Effect<A, S>?,
    action: A,
    current: S,
    context: EffectContext,
    actionDispatcher: ActionDispatcher<A>,
    nodeStack: NodeStack<Effect<A, S>>,
) {
    if (node == null) return
    val nextNode = when (node) {
        is Effect.Node -> {
            try {
                node.invoke(action, current)
            } catch (e: CancellationException) {
                context.coroutineScope.ensureActive()
                context.throwableCollector.collect(e)
            } catch (t: Throwable) {
                context.throwableCollector.collect(t)
            }
            nodeStack.removeLastOrNull()
        }

        is Effect.SuspendNode -> {
            context.coroutineScope.launch {
                try {
                    node.invoke(action, current, actionDispatcher)
                } catch (e: CancellationException) {
                    ensureActive()
                    context.throwableCollector.collect(e)
                } catch (t: Throwable) {
                    context.throwableCollector.collect(t)
                }
            }
            nodeStack.removeLastOrNull()
        }

        is Effect.LifecycleNode -> {
            node.invoke(action, current, context, actionDispatcher)
            nodeStack.removeLastOrNull()
        }

        is Effect.Composite -> {
            nodeStack.addAllReversed(node.tails)
            node.head
        }
    }
    launchInternal(nextNode, action, current, context, actionDispatcher, nodeStack)
}