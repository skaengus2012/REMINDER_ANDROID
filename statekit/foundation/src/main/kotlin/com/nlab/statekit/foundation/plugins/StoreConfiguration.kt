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

package com.nlab.statekit.foundation.plugins

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler

/**
 * @param preferredCoroutineDispatcher a dispatcher shared by every store created with this configuration.
 * @param preferredCoroutineDispatcherFactory creates a dispatcher for each store.
 * It is called once per store, so each store can run on its own dispatcher
 * (e.g. `{ Dispatchers.Default.limitedParallelism(1) }` keeps each store's dispatches in order
 * without making stores wait for each other).
 * Only one of [preferredCoroutineDispatcher] and [preferredCoroutineDispatcherFactory] can be set.
 *
 * @author Thalys
 */
data class StoreConfiguration(
    val preferredCoroutineDispatcher: CoroutineDispatcher? = null,
    val defaultCoroutineExceptionHandler: CoroutineExceptionHandler? = null,
    val defaultEffects: Collection<GlobalEffect> = emptyList(),
    val defaultSuspendEffects: Collection<GlobalSuspendEffect> = emptyList(),
    val preferredCoroutineDispatcherFactory: (() -> CoroutineDispatcher)? = null,
) {
    init {
        require(preferredCoroutineDispatcher == null || preferredCoroutineDispatcherFactory == null) {
            "Set either preferredCoroutineDispatcher or preferredCoroutineDispatcherFactory, not both."
        }
    }
}