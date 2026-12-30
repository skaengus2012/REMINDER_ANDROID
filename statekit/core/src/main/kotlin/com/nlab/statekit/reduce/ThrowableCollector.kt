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

package com.nlab.statekit.reduce

import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Collects the throwables of the effects launched for one action.
 *
 * Suspend effects run in parallel, so [collect] is safe to call from several coroutines at once.
 *
 * @author Doohyun
 */
class ThrowableCollector internal constructor() {
    private val throwables = ConcurrentLinkedQueue<Throwable>()

    /**
     * Returns a copy of the collected throwables in the order they were collected.
     */
    internal fun snapshot(): List<Throwable> = throwables.toList()

    fun collect(throwable: Throwable) {
        throwables += throwable
    }
}