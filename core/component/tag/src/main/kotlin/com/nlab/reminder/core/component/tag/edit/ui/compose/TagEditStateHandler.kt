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

package com.nlab.reminder.core.component.tag.edit.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.nlab.reminder.core.component.tag.edit.TagEditState

/**
 * @author Doohyun
 */
@Composable
fun TagEditStateHandler(
    state: TagEditState,
    onCompleted: () -> Unit,
    onRenameRequestClicked: () -> Unit,
    onDeleteRequestClicked: () -> Unit,
    onRenameInputReady: () -> Unit,
    onRenameInputted: (String) -> Unit,
    onRenameConfirmClicked: () -> Unit,
    onMergeCancelClicked: () -> Unit,
    onMergeConfirmClicked: () -> Unit,
    onDeleteConfirmClicked: () -> Unit,
) {
    when (state) {
        is TagEditState.None -> Unit

        is TagEditState.AwaitTaskSelection -> {
            TagEditTaskSelectionDialog(
                tag = state.tag,
                onDismissRequest = onCompleted,
                onRenameRequestClicked = onRenameRequestClicked,
                onDeleteRequestClicked = onDeleteRequestClicked
            )
        }

        is TagEditState.Rename -> {
            TagRenameDialog(
                tag = state.tag,
                renameText = state.renameText,
                usageCount = state.usageCount,
                shouldKeyboardShown = state.shouldUserInputReady,
                onTextChanged = onRenameInputted,
                onCancel = onCompleted,
                onConfirm = onRenameConfirmClicked,
                onKeyboardInitiallyDisplayed = onRenameInputReady,
            )
        }

        is TagEditState.Merge -> {
            TagMergeDialog(
                fromTag = state.from,
                toTag = state.to,
                onDismissRequested = onCompleted,
                onCancel = onMergeCancelClicked,
                onConfirm = onMergeConfirmClicked
            )
        }

        // The delete sheet is composed below so that it survives Processing.
        is TagEditState.Delete -> Unit

        is TagEditState.Processing -> {
            // TODO If necessary, let's work on it.
        }
    }

    // Keeps the last target so that the sheet can animate out after the state has moved on.
    var lastDeleteTarget by remember { mutableStateOf<TagEditState.Delete?>(null) }
    val deleteTarget = state.deleteSheetTargetOrNull()
    SideEffect {
        if (deleteTarget != null) {
            lastDeleteTarget = deleteTarget
        }
    }
    (deleteTarget ?: lastDeleteTarget)?.let { target ->
        TagDeleteBottomSheet(
            tags = remember(target.tag) { listOf(target.tag) },
            usageCount = target.usageCount,
            isDismissing = deleteTarget == null,
            onDismissed = { lastDeleteTarget = null },
            onCancel = onCompleted,
            onConfirm = onDeleteConfirmClicked
        )
    }
}

internal fun TagEditState.deleteSheetTargetOrNull(): TagEditState.Delete? = when (this) {
    is TagEditState.Delete -> this
    is TagEditState.Processing -> state as? TagEditState.Delete
    else -> null
}
