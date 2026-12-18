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

import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

/**
 * @author Thalys
 */
class ThrowableCollectorTest {
    @Test
    fun `Given exception, When collect and get snapshot, Then result includes exception`() {
        val throwableCollector = ThrowableCollector()
        val exception = RuntimeException()

        throwableCollector.collect(exception)

        val actual = throwableCollector.snapshot()
        assertThat(actual.first(), sameInstance(exception))
    }

    @Test
    fun `Given snapshot, When collect more, Then snapshot not changed`() {
        val throwableCollector = ThrowableCollector()
        throwableCollector.collect(RuntimeException())

        val snapshot = throwableCollector.snapshot()
        throwableCollector.collect(RuntimeException())

        assertThat(snapshot.size, equalTo(1))
    }

    @Test
    fun `Given many threads, When collect concurrently, Then every throwable collected`() {
        val threadCount = 8
        val collectCountPerThread = 10_000
        val throwableCollector = ThrowableCollector()
        val startLatch = CountDownLatch(1)

        val threads = List(threadCount) {
            thread {
                startLatch.await()
                repeat(collectCountPerThread) { throwableCollector.collect(RuntimeException()) }
            }
        }
        startLatch.countDown()
        threads.forEach { it.join() }

        assertThat(throwableCollector.snapshot().size, equalTo(threadCount * collectCountPerThread))
    }
}
