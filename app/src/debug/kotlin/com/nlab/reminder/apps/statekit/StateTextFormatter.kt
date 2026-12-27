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

private const val TEXT_MAX_LENGTH = 100_000
private const val INDENT = "  "

/**
 * Formats state so that the runtime class name and each top level field are on their own lines.
 * Elements of nested objects and collections are indented, one per line.
 *
 * It only reads toString(), so brackets or commas in a string value can break lines unexpectedly.
 *
 * @author Doohyun
 */
internal fun formatState(state: Any): String {
    val kClass = state::class
    val className = kClass.qualifiedName ?: state.javaClass.name
    val text = state.toString()
    val simpleName = kClass.simpleName
    val lines = when {
        text == simpleName -> emptyList()
        !text.hasBalancedBrackets() -> listOf(text)
        text.isSingleGroupOf("$simpleName(") -> {
            splitTopLevelFields(text.substring(startIndex = text.indexOf('(') + 1, endIndex = text.lastIndex))
                .map { it.indented() }
        }

        else -> listOf(text.indented())
    }
    return (listOf(className) + lines).joinToString(separator = "\n").truncated()
}

private fun String.isOpenBracketAt(index: Int): Boolean = this[index].let { it == '(' || it == '[' || it == '{' }

private fun closingBracketOf(open: Char): Char = when (open) {
    '(' -> ')'
    '[' -> ']'
    else -> '}'
}

private fun String.hasBalancedBrackets(): Boolean {
    val expected = ArrayDeque<Char>()
    for (index in indices) {
        val char = this[index]
        if (isOpenBracketAt(index)) expected.addLast(closingBracketOf(char))
        else if (char == ')' || char == ']' || char == '}') {
            if (expected.removeLastOrNull() != char) return false
        }
    }
    return expected.isEmpty()
}

// Whether the bracket opened by [prefix] is closed by the last char. Brackets must be balanced.
private fun String.isSingleGroupOf(prefix: String): Boolean {
    if (!startsWith(prefix) || !endsWith(")")) return false
    var depth = 0
    for (index in prefix.lastIndex until lastIndex) {
        if (isOpenBracketAt(index)) depth++
        else if (this[index] == ')' || this[index] == ']' || this[index] == '}') depth--
        if (depth == 0) return false
    }
    return true
}

private fun splitTopLevelFields(body: String): List<String> {
    val fields = mutableListOf<String>()
    var depth = 0
    var fieldStart = 0
    body.forEachIndexed { index, char ->
        when (char) {
            '(', '[', '{' -> depth++
            ')', ']', '}' -> depth--
            ',' -> if (depth == 0) {
                fields += body.substring(fieldStart, index)
                fieldStart = index + 1
            }
        }
    }
    fields += body.substring(fieldStart)
    return fields.map { it.trim() }.filter { it.isNotEmpty() }
}

// Brackets must be balanced.
private fun String.indented(): String = buildString {
    val source = this@indented
    var depth = 0
    var index = 0
    fun appendNewLine() {
        append('\n')
        repeat(depth) { append(INDENT) }
    }
    while (index < source.length) {
        val char = source[index]
        when {
            source.isOpenBracketAt(index) -> {
                append(char)
                if (source.getOrNull(index + 1) == closingBracketOf(char)) {
                    append(source[++index])
                } else {
                    depth++
                    appendNewLine()
                }
            }

            char == ')' || char == ']' || char == '}' -> {
                depth--
                appendNewLine()
                append(char)
            }

            char == ',' && depth > 0 -> {
                appendNewLine()
                while (source.getOrNull(index + 1) == ' ') index++
            }

            else -> append(char)
        }
        index++
    }
}

private fun String.truncated(): String =
    if (length <= TEXT_MAX_LENGTH) this
    else take(TEXT_MAX_LENGTH) + "\n… (${length - TEXT_MAX_LENGTH} chars omitted)"
