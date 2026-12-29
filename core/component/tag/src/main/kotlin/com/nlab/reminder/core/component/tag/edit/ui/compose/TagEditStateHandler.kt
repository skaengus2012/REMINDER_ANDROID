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
import com.nlab.reminder.core.androidx.compose.ui.DelayedContent
import com.nlab.reminder.core.component.tag.edit.TagEditState
import com.nlab.reminder.core.component.tag.edit.TagEditStep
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
    when (val step = state.step) {
        is TagEditStep.None -> Unit

        is TagEditStep.AwaitTaskSelection -> {
            TagEditTaskSelectionDialog(
                tag = step.tag,
                onDismissRequest = onCompleted,
                onRenameRequestClicked = onRenameRequestClicked,
                onDeleteRequestClicked = onDeleteRequestClicked
            )
        }

        is TagEditStep.Rename -> {
            TagRenameDialog(
                tag = step.tag,
                renameText = step.renameText,
                usageCount = step.usageCount,
                shouldKeyboardShown = step.shouldUserInputReady,
                onTextChanged = onRenameInputted,
                onCancel = onCompleted,
                onConfirm = onRenameConfirmClicked,
                onKeyboardInitiallyDisplayed = onRenameInputReady,
            )
        }

        is TagEditStep.Merge -> {
            TagMergeDialog(
                fromTag = step.from,
                toTag = step.to,
                onDismissRequested = onCompleted,
                onCancel = onMergeCancelClicked,
                onConfirm = onMergeConfirmClicked
            )
        }

        is TagEditStep.Delete -> {
            // A failed delete comes back with a new revision, which needs a new sheet because the old one is hidden.
            key(state.revision) {
                TagDeleteBottomSheet(
                    tags = listOf(step.tag),
                    usageCount = step.usageCount,
                    onCancel = onCompleted,
                    onConfirm = onDeleteConfirmClicked
                )
            }
        }

        is TagEditStep.Processing -> {
            // Most tasks finish quickly, so the loading is delayed to avoid flickering.
            DelayedContent {
                PlaneatLoadingContent()
            }
        }
    }
}