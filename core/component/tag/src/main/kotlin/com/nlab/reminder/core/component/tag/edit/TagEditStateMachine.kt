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

package com.nlab.reminder.core.component.tag.edit

import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.data.model.TagId
import com.nlab.reminder.core.data.repository.SaveTagQuery
import com.nlab.reminder.core.data.repository.TagRepository
import com.nlab.reminder.core.kotlin.trim
import com.nlab.reminder.core.kotlin.tryToNonBlankStringOrNull
import dagger.Reusable
import javax.inject.Inject

/**
 * @author Doohyun
 */
@Reusable
class TagEditStateMachine @Inject constructor(private val tagRepository: TagRepository) {
    fun startEditing(current: TagEditStep, tag: Tag): TagEditStep = transformIfTypeOf<TagEditStep.None>(
        current,
        transform = { TagEditStep.AwaitTaskSelection(tag) }
    )

    fun startRename(current: TagEditStep): TagEditTask = TagEditTask<TagEditStep.AwaitTaskSelection>(
        current,
        processAndGet = { awaitTaskSelection ->
            tagRepository.getUsageCount(tagId = awaitTaskSelection.tag.id).map { usageCount ->
                TagEditStep.Rename(
                    tag = awaitTaskSelection.tag,
                    usageCount = usageCount,
                    renameText = awaitTaskSelection.tag.name.value,
                    shouldUserInputReady = true
                )
            }
        }
    )

    fun readyRenameInput(current: TagEditStep): TagEditStep = transformIfTypeOf<TagEditStep.Rename>(
        current,
        transform = { it.copy(shouldUserInputReady = false) }
    )

    fun changeRenameText(current: TagEditStep, input: String): TagEditStep = transformIfTypeOf<TagEditStep.Rename>(
        current,
        transform = { it.copy(renameText = input) }
    )

    fun tryUpdateName(current: TagEditStep, compareTags: Collection<Tag>): TagEditTask {
        if (current !is TagEditStep.Rename) return TagEditTask(current)

        val newName = current.renameText.tryToNonBlankStringOrNull()?.trim()
            ?: return TagEditTask(current = current, next = TagEditStep.None)
        val sameNameTags = compareTags.filter { it.name == newName }
        if (sameNameTags.isNotEmpty()) {
            return TagEditTask(
                current = current,
                next = if (sameNameTags.any { it.id == current.tag.id }) TagEditStep.None
                else TagEditStep.Merge(
                    from = current.tag,
                    fromUsageCount = current.usageCount,
                    to = sameNameTags.first()
                )
            )
        }

        return TagEditTask(
            current = current,
            next = TagEditStep.Processing(current),
            processAndGet = {
                tagRepository
                    .save(SaveTagQuery.Modify(id = current.tag.id, name = newName, shouldMergeIfExists = false))
                    .map { TagEditStep.None }
            }
        )
    }

    fun merge(current: TagEditStep): TagEditTask = TagEditTask<TagEditStep.Merge>(
        current,
        processAndGet = { merge ->
            tagRepository
                .save(SaveTagQuery.Modify(id = merge.from.id, name = merge.to.name, shouldMergeIfExists = true))
                .map { TagEditStep.None }
        }
    )

    fun cancelMerge(current: TagEditStep): TagEditStep = transformIfTypeOf<TagEditStep.Merge>(
        current,
        transform = { merge ->
            TagEditStep.Rename(
                tag = merge.from,
                usageCount = merge.fromUsageCount,
                renameText = merge.to.name.value,
                shouldUserInputReady = true
            )
        }
    )

    fun startDelete(current: TagEditStep): TagEditTask = TagEditTask<TagEditStep.AwaitTaskSelection>(
        current,
        processAndGet = { awaitTaskSelection ->
            tagRepository.getUsageCount(tagId = awaitTaskSelection.tag.id).map { usageCount ->
                TagEditStep.Delete(
                    tag = awaitTaskSelection.tag,
                    usageCount = usageCount
                )
            }
        }
    )

    fun delete(current: TagEditStep): TagEditTask = TagEditTask<TagEditStep.Delete>(
        current,
        processAndGet = { delete ->
            tagRepository.delete(delete.tag.id).map { TagEditStep.None }
        }
    )

    /**
     * Returns [TagEditState.None] if [current] refers to a tag that is not in [tags], otherwise returns [current].
     *
     * Tags are compared by id only, so a tag renamed elsewhere does not reset the state.
     * A [TagEditState.Processing] is checked by its inner state. When it is reset, the transitions that the running
     * task dispatches later no longer match the state and are ignored.
     */
    fun reconcile(current: TagEditState, tags: Collection<Tag>): TagEditState {
        val referredTagIds = current.referredTagIds()
        if (referredTagIds.isEmpty()) return current

        val tagIds = tags.mapTo(HashSet(tags.size)) { it.id }
        return if (tagIds.containsAll(referredTagIds)) current else TagEditState.None
    }
}

private fun TagEditState.referredTagIds(): List<TagId> = when (this) {
    is TagEditState.None -> emptyList()
    is TagEditState.AwaitTaskSelection -> listOf(tag.id)
    is TagEditState.Rename -> listOf(tag.id)
    is TagEditState.Merge -> listOf(from.id, to.id)
    is TagEditState.Delete -> listOf(tag.id)
    is TagEditState.Processing -> state.referredTagIds()
}

private inline fun <reified T : TagEditStep> transformIfTypeOf(
    current: TagEditStep,
    transform: (T) -> TagEditStep
): TagEditStep = if (current is T) transform(current) else current
