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
import androidx.compose.runtime.remember
import com.nlab.reminder.core.androidx.compose.ui.DismissibleContent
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

        // The delete sheet is composed outside this when. See below.
        is TagEditState.Delete -> Unit

        is TagEditState.Processing -> {
            // TODO If necessary, let's work on it.
        }
    }

    // Unlike the dialogs, the delete sheet cannot be a branch of the when above:
    // - It must stay the same sheet through `Processing`, so that it is still visible if the delete fails.
    // - It must stay composed after the state has moved on, so that it can animate out.
    DismissibleContent(value = state.deleteSheetTargetOrNull()) { target, isDismissing, onDismissed ->
        TagDeleteBottomSheet(
            tags = remember(target.tag) { listOf(target.tag) },
            usageCount = target.usageCount,
            isDismissing = isDismissing,
            onDismissed = onDismissed,
            onCancel = onCompleted,
            onConfirm = onDeleteConfirmClicked
        )
    }
}

private fun TagEditState.deleteSheetTargetOrNull(): TagEditState.Delete? = when (this) {
    is TagEditState.Delete -> this
    is TagEditState.Processing -> state as? TagEditState.Delete
    else -> null
}
