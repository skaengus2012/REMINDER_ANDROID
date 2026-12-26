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

private const val FIELD_MAX_LENGTH = 200
private const val TRUNCATION_SUFFIX = "…"

/**
 * Formats state so that the runtime class name and each top level field are on their own lines.
 *
 * @author Doohyun
 */
internal fun formatState(state: Any): String {
    val kClass = state::class
    val className = kClass.qualifiedName ?: state.javaClass.name
    val text = state.toString()
    val simpleName = kClass.simpleName
    val fields = when {
        text == simpleName -> emptyList()
        text.startsWith("$simpleName(") && text.endsWith(")") -> {
            splitTopLevelFields(text.substring(startIndex = text.indexOf('(') + 1, endIndex = text.lastIndex))
                .map { it.truncateFieldValue() }
        }

        else -> listOf(text.truncate())
    }
    return (listOf(className) + fields).joinToString(separator = "\n")
}

private fun splitTopLevelFields(body: String): List<String> {
    val fields = mutableListOf<String>()
    var depth = 0
    var fieldStart = 0
    body.forEachIndexed { index, char ->
        when (char) {
            '(', '[', '{' -> depth++
            ')', ']', '}' -> depth = (depth - 1).coerceAtLeast(0)
            ',' -> if (depth == 0) {
                fields += body.substring(fieldStart, index)
                fieldStart = index + 1
            }
        }
    }
    fields += body.substring(fieldStart)
    return fields.map { it.trim() }.filter { it.isNotEmpty() }
}

private fun String.truncateFieldValue(): String {
    val valueStart = indexOf('=') + 1
    return substring(0, valueStart) + substring(valueStart).truncate()
}

private fun String.truncate(): String =
    if (length <= FIELD_MAX_LENGTH) this
    else take(FIELD_MAX_LENGTH) + TRUNCATION_SUFFIX
