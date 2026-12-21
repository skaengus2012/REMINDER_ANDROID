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

        // The delete sheet is composed outside this when. See DismissibleTagDeleteBottomSheet.
        is TagEditState.Delete -> Unit

        is TagEditState.Processing -> {
            // TODO If necessary, let's work on it.
        }
    }

    DismissibleTagDeleteBottomSheet(
        target = state.deleteSheetTargetOrNull(),
        onCancel = onCompleted,
        onConfirm = onDeleteConfirmClicked
    )
}

/**
 * Unlike the dialogs, the delete sheet cannot be a branch of the when in [TagEditStateHandler]:
 * - It must stay the same sheet through `Processing`, so that it is still visible if the delete fails.
 * - It must stay composed after the state has moved on, so that it can animate out.
 *   Keeps the last target for that, because the next state does not carry it.
 */
@Composable
private fun DismissibleTagDeleteBottomSheet(
    target: TagEditState.Delete?,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    var lastTarget by remember { mutableStateOf<TagEditState.Delete?>(null) }
    SideEffect {
        if (target != null) {
            lastTarget = target
        }
    }
    val displayTarget = target ?: lastTarget ?: return
    TagDeleteBottomSheet(
        tags = remember(displayTarget.tag) { listOf(displayTarget.tag) },
        usageCount = displayTarget.usageCount,
        isDismissing = target == null,
        onDismissed = { lastTarget = null },
        onCancel = onCancel,
        onConfirm = onConfirm
    )
}

internal fun TagEditState.deleteSheetTargetOrNull(): TagEditState.Delete? = when (this) {
    is TagEditState.Delete -> this
    is TagEditState.Processing -> state as? TagEditState.Delete
    else -> null
}
