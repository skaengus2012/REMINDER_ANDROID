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

package com.nlab.reminder.core.component.tag.edit

/**
 * The state to restore when a task which started from this state fails.
 *
 * [TagEditState.Delete] needs a different value to be restored. Other states are restored as they are.
 * Every type is listed without `else`, so that a new type does not compile until its rollback is decided.
 *
 * @author Doohyun
 */
internal fun TagEditState.rollback(): TagEditState = when (this) {
    is TagEditState.Delete -> copy(revision = revision + 1)
    is TagEditState.None,
    is TagEditState.AwaitTaskSelection,
    is TagEditState.Rename,
    is TagEditState.Merge,
    is TagEditState.Processing -> this
}
