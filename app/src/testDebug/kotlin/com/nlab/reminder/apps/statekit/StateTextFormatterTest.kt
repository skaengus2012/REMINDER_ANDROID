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

package com.nlab.reminder.apps.statekit

import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class StateTextFormatterTest {
    @Test
    fun `Given data class, When format, Then class name and fields are on separate lines`() {
        val actual = formatState(Screen.Success(title = "title", count = 1))

        assertThat(actual, equalTo("${Screen.Success::class.qualifiedName}\ntitle=title\ncount=1"))
    }

    @Test
    fun `Given nested brackets, When format, Then split only top level fields`() {
        val actual = formatState(Holder(list = listOf("a", "b"), map = mapOf(1 to 2, 3 to 4), pair = 1 to 2))

        assertThat(
            actual,
            equalTo("${Holder::class.qualifiedName}\nlist=[a, b]\nmap={1=2, 3=4}\npair=(1, 2)")
        )
    }

    @Test
    fun `Given field value of max length, When format, Then value is not truncated`() {
        val value = "a".repeat(200)

        val actual = formatState(Screen.Success(title = value, count = 1))

        assertThat(actual, equalTo("${Screen.Success::class.qualifiedName}\ntitle=$value\ncount=1"))
    }

    @Test
    fun `Given field value over max length, When format, Then value is truncated`() {
        val actual = formatState(Screen.Success(title = "a".repeat(201), count = 1))

        assertThat(
            actual,
            equalTo("${Screen.Success::class.qualifiedName}\ntitle=${"a".repeat(200)}…\ncount=1")
        )
    }

    @Test
    fun `Given data object, When format, Then only class name`() {
        assertThat(formatState(Screen.Loading), equalTo(Screen.Loading::class.qualifiedName))
    }

    @Test
    fun `Given custom toString, When format, Then it follows class name with truncation`() {
        val actual = formatState(Custom("a".repeat(201)))

        assertThat(actual, equalTo("${Custom::class.qualifiedName}\n${"a".repeat(200)}…"))
    }

    @Test
    fun `Given unbalanced brackets in value, When format, Then return string`() {
        val actual = formatState(Screen.Success(title = "), [", count = 1))

        assertThat(actual.startsWith("${Screen.Success::class.qualifiedName}\n"), equalTo(true))
    }
}

private data class Holder(val list: List<String>, val map: Map<Int, Int>, val pair: Pair<Int, Int>)

private class Custom(private val text: String) {
    override fun toString(): String = text
}
