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

package com.nlab.statekit.dispatch

/**
 * @author Doohyun
 */
interface ActionDispatcher<in A : Any> {
    /**
     * Applies the transition for [action], then launches the effects with the state before the transition.
     *
     * When this dispatcher belongs to the store (a bootstrap or [com.nlab.statekit.store.Store.dispatch]), it returns
     * only after every suspend effect launched for [action] has finished, including the effects of actions that those
     * effects dispatch. Exceptions collected from the effects are reported after that, so they are reported only when
     * the whole effect chain has ended.
     *
     * A bootstrap does not wait for that return before dispatching its next action. The transition and the
     * non-suspend effects of each action run before the next action is received, so transitions are applied in
     * emission order; the suspend effects of different bootstrap actions run at the same time. See
     * [com.nlab.statekit.bootstrap.DeliveryStarted].
     *
     * The dispatcher that an effect receives ([com.nlab.statekit.reduce.Effect.SuspendNode],
     * [com.nlab.statekit.reduce.Effect.LifecycleNode], and therefore DSL suspend effects) works differently: it applies
     * the transition, launches the effects and returns without waiting for their suspend effects. Those effects join
     * the store dispatch that started the chain, and their exceptions are reported with it.
     *
     * @see com.nlab.statekit.reduce.Effect
     * @see com.nlab.statekit.reduce.Transition
     */
    suspend fun dispatch(action: A)
}