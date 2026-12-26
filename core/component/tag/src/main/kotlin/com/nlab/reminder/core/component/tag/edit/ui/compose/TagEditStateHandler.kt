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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import com.nlab.reminder.core.androidx.compose.ui.DelayedContent
import com.nlab.reminder.core.androidx.compose.ui.rememberDelayedContentState
import com.nlab.reminder.core.component.tag.edit.TagEditState
import com.nlab.reminder.core.designsystem.component.PlaneatLoadingContent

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

        is TagEditState.Delete -> {
            // A failed delete comes back with a new revision, which needs a new sheet because the old one is hidden.
            key(state.revision) {
                TagDeleteBottomSheet(
                    tags = remember(state.tag) { listOf(state.tag) },
                    usageCount = state.usageCount,
                    onCancel = onCompleted,
                    onConfirm = onDeleteConfirmClicked
                )
            }
        }

        is TagEditState.Processing -> {
            // Most tasks finish quickly, so the loading is delayed to avoid flickering.
            // A saved state could show the loading of the next task without the delay.
            DelayedContent(delayTimeMillis = 500, visibleState = rememberDelayedContentState(saveable = false)) {
                PlaneatLoadingContent()
            }
        }
    }
}