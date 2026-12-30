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

package com.nlab.statekit.androidx.lifecycle.store.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nlab.statekit.androidx.lifecycle.store.RetainedStoreFactoryViewModel
import com.nlab.statekit.foundation.store.StoreMaterialScope
import com.nlab.statekit.store.Store
import kotlin.uuid.Uuid

/**
 * Returns the store retained for [key] in the current [androidx.lifecycle.ViewModelStoreOwner], creating it with
 * [block] the first time.
 *
 * - The same [key] under the same owner returns the same store.
 * - A retained store is never removed before its owner is cleared. Use it for top-level screens scoped to a
 *   `NavBackStackEntry`.
 * - Inside a lazy list, pass a stable id of the item as [key], not its index.
 *
 * @author Doohyun
 */
@Composable
fun <A : Any, S : Any> retained(
    key: Any,
    block: StoreMaterialScope.() -> Store<A, S>
): Store<A, S> {
    val viewModel: RetainedStoreFactoryViewModel = viewModel()
    val result = remember(key) {
        viewModel.getOrPut(key, block)
    }
    return result
}

/**
 * Returns the store retained for this call site, creating it with [block] the first time.
 *
 * The key is a random id kept with `rememberSaveable`, so it survives recomposition, configuration changes and
 * process recreation. If the call leaves the composition and enters it again (for example inside an `if` branch),
 * a new store is created and the previous one stays until the owner is cleared. Call it unconditionally at the top
 * level of the screen, or pass a stable key with `retained(key = stableId)`, which is also what a lazy list needs.
 *
 * @see retained
 */
@Composable
fun <A : Any, S : Any> retained(block: StoreMaterialScope.() -> Store<A, S>): Store<A, S> {
    val uniqueId = rememberSaveable { Uuid.random() }
    return retained(key = uniqueId, block = block)
}