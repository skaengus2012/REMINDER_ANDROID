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
    fun `Given top level list and map, When format, Then each element is on its own line`() {
        val actual = formatState(Holder(list = listOf("a", "b"), map = mapOf(1 to 2, 3 to 4), pair = 1 to 2))

        assertThat(
            actual,
            equalTo(
                lines(
                    Holder::class.qualifiedName,
                    "list=[",
                    "  a",
                    "  b",
                    "]",
                    "map={",
                    "  1=2",
                    "  3=4",
                    "}",
                    "pair=(1, 2)"
                )
            )
        )
    }

    @Test
    fun `Given short elements, When format, Then each element is on one line`() {
        val actual = formatState(Wrapper(items = listOf(PlainState(1), PlainState(2))))

        assertThat(
            actual,
            equalTo(
                lines(
                    Wrapper::class.qualifiedName,
                    "items=[",
                    "  PlainState(value=1)",
                    "  PlainState(value=2)",
                    "]"
                )
            )
        )
    }

    @Test
    fun `Given empty brackets, When format, Then they stay on one line`() {
        val actual = formatState(Holder(list = emptyList(), map = emptyMap(), pair = 1 to 2))

        assertThat(
            actual,
            equalTo(lines(Holder::class.qualifiedName, "list=[]", "map={}", "pair=(1, 2)"))
        )
    }

    @Test
    fun `Given value over 200 chars, When format, Then value is kept`() {
        val value = "a".repeat(201)

        val actual = formatState(Screen.Success(title = value, count = 1))

        assertThat(actual, equalTo(lines(Screen.Success::class.qualifiedName, "title=$value", "count=1")))
    }

    @Test
    fun `Given result of max length, When format, Then it is not truncated`() {
        val header = "${Custom::class.qualifiedName}\n"
        val value = "a".repeat(100_000 - header.length)

        val actual = formatState(Custom(value))

        assertThat(actual, equalTo(header + value))
    }

    @Test
    fun `Given result over max length, When format, Then omitted count is shown`() {
        val header = "${Custom::class.qualifiedName}\n"
        val value = "a".repeat(100_001 - header.length)

        val actual = formatState(Custom(value))

        assertThat(actual, equalTo((header + value).take(100_000) + "\n… (1 chars omitted)"))
    }

    @Test
    fun `Given data object, When format, Then only class name`() {
        assertThat(formatState(Screen.Loading), equalTo(Screen.Loading::class.qualifiedName))
    }

    @Test
    fun `Given custom toString, When format, Then it follows class name`() {
        val actual = formatState(Custom("a, b [c, d]"))

        assertThat(actual, equalTo(lines(Custom::class.qualifiedName, "a, b [c, d]")))
    }

    @Test
    fun `Given text like data class having several groups, When format, Then it is not split into fields`() {
        val actual = formatState(Custom("Custom(a) (b)"))

        assertThat(actual, equalTo(lines(Custom::class.qualifiedName, "Custom(a) (b)")))
    }

    @Test
    fun `Given unbalanced brackets in value, When format, Then original text follows class name`() {
        val state = Screen.Success(title = "), [", count = 1)

        val actual = formatState(state)

        assertThat(actual, equalTo(lines(Screen.Success::class.qualifiedName, state.toString())))
    }

    @Test
    fun `Given field filling the line, When format, Then it stays on one line`() {
        val value = "a".repeat(80 - "pair=(, b)".length)

        val actual = formatState(Paired(pair = value to "b"))

        assertThat(actual, equalTo(lines(Paired::class.qualifiedName, "pair=($value, b)")))
    }

    @Test
    fun `Given field over the line length, When format, Then it is expanded`() {
        val value = "a".repeat(81 - "pair=(, b)".length)

        val actual = formatState(Paired(pair = value to "b"))

        assertThat(actual, equalTo(lines(Paired::class.qualifiedName, "pair=(", "  $value", "  b", ")")))
    }

    @Test
    fun `Given long element, When format, Then only that element is expanded`() {
        val long = "a".repeat(80)

        val actual = formatState(Wrapper2(items = listOf("x" to "y", long to "b")))

        assertThat(
            actual,
            equalTo(
                lines(
                    Wrapper2::class.qualifiedName,
                    "items=[",
                    "  (x, y)",
                    "  (",
                    "    $long",
                    "    b",
                    "  )",
                    "]"
                )
            )
        )
    }

    private fun lines(vararg lines: String?): String = lines.joinToString(separator = "\n")
}

private data class Holder(val list: List<String>, val map: Map<Int, Int>, val pair: Pair<Int, Int>)

private data class Wrapper(val items: List<PlainState>)

private data class Paired(val pair: Pair<String, String>)

private data class Wrapper2(val items: List<Pair<String, String>>)

private class Custom(private val text: String) {
    override fun toString(): String = text
}
