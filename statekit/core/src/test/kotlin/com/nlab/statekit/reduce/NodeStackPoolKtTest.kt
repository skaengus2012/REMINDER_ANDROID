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

import org.hamcrest.CoreMatchers.not
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.trueValue
import org.junit.Test

/**
 * @author Doohyun
 */
class NodeStackPoolKtTest {
    @Test
    fun `Given nodeStackPool, When use, Then acc released`() {
        val nodeStackPool = NodeStackPool()
        lateinit var closureNodeStack: NodeStack<Int>
        nodeStackPool.use { acc -> closureNodeStack = acc }

        assertThat(closureNodeStack.isReady, not(trueValue()))
    }

    @Test
    fun `Given block throws, When use, Then acc released`() {
        val nodeStackPool = NodeStackPool()
        lateinit var closureNodeStack: NodeStack<Int>
        runCatching {
            nodeStackPool.use<Int, Unit> { acc ->
                closureNodeStack = acc
                throw RuntimeException()
            }
        }

        assertThat(closureNodeStack.isReady, not(trueValue()))
    }

    @Test
    fun `Given block threw, When use again, Then same acc reused`() {
        val nodeStackPool = NodeStackPool()
        lateinit var failedNodeStack: NodeStack<Int>
        runCatching {
            nodeStackPool.use<Int, Unit> { acc ->
                failedNodeStack = acc
                throw RuntimeException()
            }
        }

        lateinit var nextNodeStack: NodeStack<Int>
        nodeStackPool.use { acc -> nextNodeStack = acc }

        assertThat(nextNodeStack, sameInstance(failedNodeStack))
    }
}
