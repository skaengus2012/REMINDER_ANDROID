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

private const val NO_CHANGE = "(no change)"
private const val ABSENT = "(absent)"

/**
 * Formats state so that the runtime class name and each top level field are on their own lines.
 * Elements of nested objects and collections are indented, one per line.
 *
 * It only reads toString(), so brackets or commas in a string value can break lines unexpectedly.
 *
 * @author Doohyun
 */
internal fun formatState(state: Any): String = StateText(state).text

/**
 * Describes only the top level fields which differ between [before] and [after].
 * Elements of a collection are not compared one by one.
 * When the fields cannot tell the difference, the whole values are described.
 *
 * @author Doohyun
 */
internal fun formatChanged(before: StateText, after: StateText): String = when {
    before.state.javaClass != after.state.javaClass -> "class: ${before.className} → ${after.className}"
    before.raw == after.raw -> NO_CHANGE
    else -> changedFields(before, after).ifEmpty {
        arrow(before.raw.indentedIfBalanced(), after.raw.indentedIfBalanced())
    }
}.truncated()

// Empty when the fields are unknown or show no difference.
private fun changedFields(before: StateText, after: StateText): String {
    val beforeFields = before.namedFields ?: return ""
    val afterFields = after.namedFields ?: return ""
    return (beforeFields.keys + afterFields.keys)
        .filter { name -> beforeFields[name] != afterFields[name] }
        .joinToString(separator = "\n") { name ->
            val change = arrow(
                beforeFields[name]?.indentedIfBalanced() ?: ABSENT,
                afterFields[name]?.indentedIfBalanced() ?: ABSENT
            )
            "$name: $change"
        }
}

private fun arrow(before: String, after: String): String =
    if ('\n' in before || '\n' in after) "$before\n→ $after"
    else "$before → $after"

/**
 * Text of a state. Each form is made once when first read, so it can be shared while the state is the same.
 * It is not thread safe.
 */
internal class StateText(val state: Any) {
    val className: String = state::class.qualifiedName ?: state.javaClass.name
    val raw: String by lazy(LazyThreadSafetyMode.NONE) { state.toString() }

    // Top level fields of the data class form, or null when the text does not have that form.
    private val fields: List<String>? by lazy(LazyThreadSafetyMode.NONE) {
        val simpleName = state::class.simpleName
        when {
            raw == simpleName -> emptyList()
            !raw.hasBalancedBrackets() || !raw.isSingleGroupOf("$simpleName(") -> null
            else -> splitTopLevelFields(raw.substring(startIndex = raw.indexOf('(') + 1, endIndex = raw.lastIndex))
        }
    }

    // Values of the fields by their names, or null when any field has no name or a name is repeated.
    val namedFields: Map<String, String>? by lazy(LazyThreadSafetyMode.NONE) {
        fields
            ?.takeIf { values -> values.all { '=' in it } }
            ?.associate { it.substringBefore('=') to it.substringAfter('=') }
            ?.takeIf { it.size == fields?.size }
    }

    val text: String by lazy(LazyThreadSafetyMode.NONE) {
        val lines = fields?.map { it.indented() } ?: listOf(raw.indentedIfBalanced())
        (listOf(className) + lines).joinToString(separator = "\n").truncated()
    }
}

private fun String.indentedIfBalanced(): String = if (hasBalancedBrackets()) indented() else this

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

// Splits only at the ", " which toString() of a data class puts between fields, so values are kept as they are.
private fun splitTopLevelFields(body: String): List<String> {
    if (body.isEmpty()) return emptyList()

    val fields = mutableListOf<String>()
    var depth = 0
    var fieldStart = 0
    body.forEachIndexed { index, char ->
        when (char) {
            '(', '[', '{' -> depth++
            ')', ']', '}' -> depth--
            ',' -> if (depth == 0 && body.getOrNull(index + 1) == ' ') {
                fields += body.substring(fieldStart, index)
                fieldStart = index + 2
            }
        }
    }
    fields += body.substring(fieldStart)
    return fields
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
