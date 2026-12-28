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

/**
 * Name grouping states of one store. Subtypes of a sealed state share the name of their root type.
 *
 * @author Doohyun
 */
internal fun stateDisplayName(state: Any): String {
    var type: Class<*> = state.javaClass
    while (true) {
        type = type.parentStateType() ?: break
    }
    return type.nameWithoutPackage()
}

/**
 * Class name of [value] without the package, keeping outer class names. e.g. `HomeUiState.Success`
 */
internal fun classDisplayName(value: Any): String = value.javaClass.nameWithoutPackage()

private fun Class<*>.nameWithoutPackage(): String = name
    .substringAfterLast('.')
    .replace('$', '.')

private fun Class<*>.parentStateType(): Class<*>? =
    superclass?.takeUnless { it == Any::class.java || it == Enum::class.java }
        ?: interfaces.firstOrNull { it == enclosingClass }
