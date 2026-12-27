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
class StateChangedFormatterTest {
    @Test
    fun `Given single line values changed, When format, Then only changed fields are shown in order`() {
        val actual = changed(Fields("a", 1, true), Fields("b", 1, false))

        assertThat(actual, equalTo("first: a → b\nthird: true → false"))
    }

    @Test
    fun `Given list element changed, When format, Then only removed and added elements are shown`() {
        val actual = changed(Items(listOf("a", "b"), 1), Items(listOf("a", "c"), 1))

        assertThat(actual, equalTo("values: 2 → 2 items\n  - b\n  + c"))
    }

    @Test
    fun `Given element added to empty list, When format, Then added element is shown`() {
        val actual = changed(Items(emptyList(), 1), Items(listOf("a"), 1))

        assertThat(actual, equalTo("values: 0 → 1 items\n  + a"))
    }

    @Test
    fun `Given one of duplicated elements removed, When format, Then it is shown once`() {
        val actual = changed(Items(listOf("a", "a"), 1), Items(listOf("a"), 1))

        assertThat(actual, equalTo("values: 2 → 1 items\n  - a"))
    }

    @Test
    fun `Given elements reordered, When format, Then it is noted`() {
        val actual = changed(Items(listOf("a", "b"), 1), Items(listOf("b", "a"), 1))

        assertThat(actual, equalTo("values: 2 → 2 items\n  (order or duplicates changed)"))
    }

    @Test
    fun `Given long element added, When format, Then it is indented under its mark`() {
        val long = "a".repeat(80)

        val actual = changed(Pairs(emptyList()), Pairs(listOf(long to "b")))

        assertThat(actual, equalTo("values: 0 → 1 items\n  + (\n      $long\n      b\n    )"))
    }

    @Test
    fun `Given long value changed, When format, Then whole values are shown on two parts`() {
        val long = "a".repeat(80)

        val actual = changed(Single(long to "b"), Single(long to "c"))

        assertThat(actual, equalTo("value: (\n  $long\n  b\n)\n→ (\n  $long\n  c\n)"))
    }

    @Test
    fun `Given class changed, When format, Then only class line`() {
        val actual = changed(Screen.Loading, Screen.Success(title = "title", count = 1))

        assertThat(
            actual,
            equalTo("class: ${Screen.Loading::class.qualifiedName} → ${Screen.Success::class.qualifiedName}")
        )
    }

    @Test
    fun `Given equal values, When format, Then no change`() {
        assertThat(changed(PlainState(1), PlainState(1)), equalTo("(no change)"))
    }

    @Test
    fun `Given same data object, When format, Then no change`() {
        assertThat(changed(Screen.Loading, Screen.Loading), equalTo("(no change)"))
    }

    @Test
    fun `Given custom toString changed, When format, Then whole values are shown`() {
        assertThat(changed(ChangedCustom("a"), ChangedCustom("b")), equalTo("a → b"))
    }

    @Test
    fun `Given custom multi line value changed, When format, Then two parts`() {
        val long = "a".repeat(80)

        assertThat(changed(ChangedCustom("[$long]"), ChangedCustom("b")), equalTo("[\n  $long\n]\n→ b"))
    }

    @Test
    fun `Given unbalanced brackets, When format, Then whole values are shown`() {
        val before = Screen.Success(title = "(", count = 1)
        val after = Screen.Success(title = "(", count = 2)

        assertThat(changed(before, after), equalTo("$before → $after"))
    }

    @Test
    fun `Given field on one side only, When format, Then other side is absent`() {
        val actual = changed(ChangedCustom("ChangedCustom(a=1)"), ChangedCustom("ChangedCustom(b=2)"))

        assertThat(actual, equalTo("a: 1 → (absent)\nb: (absent) → 2"))
    }

    @Test
    fun `Given trailing space added, When format, Then field is shown with it`() {
        val actual = changed(Fields("a", 1, true), Fields("a ", 1, true))

        assertThat(actual, equalTo("first: a → a "))
    }

    @Test
    fun `Given trailing comma added, When format, Then field is shown with it`() {
        val actual = changed(Fields("a", 1, true), Fields("a,", 1, true))

        assertThat(actual, equalTo("first: a → a,"))
    }

    @Test
    fun `Given value looks like another field, When format, Then whole values are shown`() {
        val before = Fields("a, second=2", 1, true)
        val after = Fields("a, second=3", 1, true)

        assertThat(
            changed(before, after),
            equalTo(
                "$before → $after"
            )
        )
    }

    @Test
    fun `Given no field difference found, When format, Then whole values are shown`() {
        val before = ChangedCustom("ChangedCustom(a=1, b=2)")
        val after = ChangedCustom("ChangedCustom(b=2, a=1)")

        assertThat(
            changed(before, after),
            equalTo("ChangedCustom(a=1, b=2) → ChangedCustom(b=2, a=1)")
        )
    }

    @Test
    fun `Given result over max length, When format, Then truncated`() {
        val before = "a".repeat(100_000)

        val actual = changed(ChangedCustom(before), ChangedCustom("b"))

        assertThat(actual, equalTo(before + "\n… (4 chars omitted)"))
    }

    private fun changed(before: Any, after: Any): String = formatChanged(StateText(before), StateText(after))
}

private data class Fields(val first: String, val second: Int, val third: Boolean)

private data class Items(val values: List<String>, val size: Int)

private data class Pairs(val values: List<Pair<String, String>>)

private data class Single(val value: Pair<String, String>)

private class ChangedCustom(private val text: String) {
    override fun toString(): String = text
}
