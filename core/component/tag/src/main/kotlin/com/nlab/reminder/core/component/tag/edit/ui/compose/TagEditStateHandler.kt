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
    DismissibleContent(value = state.contentStateOrNull()) { contentState, isDismissing, onDismissed ->
        // Only the delete sheet has an exit animation. The dialogs close right away.
        if (isDismissing && contentState !is TagEditState.Delete) return@DismissibleContent

        when (contentState) {
            // Never reached. See contentStateOrNull.
            is TagEditState.None,
            is TagEditState.Processing -> Unit

            is TagEditState.AwaitTaskSelection -> {
                TagEditTaskSelectionDialog(
                    tag = contentState.tag,
                    onDismissRequest = onCompleted,
                    onRenameRequestClicked = onRenameRequestClicked,
                    onDeleteRequestClicked = onDeleteRequestClicked
                )
            }

            is TagEditState.Rename -> {
                TagRenameDialog(
                    tag = contentState.tag,
                    renameText = contentState.renameText,
                    usageCount = contentState.usageCount,
                    shouldKeyboardShown = contentState.shouldUserInputReady,
                    onTextChanged = onRenameInputted,
                    onCancel = onCompleted,
                    onConfirm = onRenameConfirmClicked,
                    onKeyboardInitiallyDisplayed = onRenameInputReady,
                )
            }

            is TagEditState.Merge -> {
                TagMergeDialog(
                    fromTag = contentState.from,
                    toTag = contentState.to,
                    onDismissRequested = onCompleted,
                    onCancel = onMergeCancelClicked,
                    onConfirm = onMergeConfirmClicked
                )
            }

            is TagEditState.Delete -> {
                TagDeleteBottomSheet(
                    tags = remember(contentState.tag) { listOf(contentState.tag) },
                    usageCount = contentState.usageCount,
                    isDismissing = isDismissing,
                    onDismissed = onDismissed,
                    onCancel = onCompleted,
                    onConfirm = onDeleteConfirmClicked
                )
            }
        }
    }
}

private fun TagEditState.contentStateOrNull(): TagEditState? = when (this) {
    is TagEditState.None -> null
    // TODO If necessary, let's work on it.
    // Only the delete sheet stays while processing, so that it is still visible if the delete fails.
    is TagEditState.Processing -> state as? TagEditState.Delete
    else -> this
}
