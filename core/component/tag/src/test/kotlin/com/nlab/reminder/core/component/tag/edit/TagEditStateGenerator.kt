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
import com.nlab.reminder.core.data.model.genTag
import com.nlab.reminder.core.kotlin.NonNegativeInt
import com.nlab.reminder.core.kotlin.faker.genNonNegativeInt
import com.nlab.testkit.faker.genBoolean
import com.nlab.testkit.faker.genBothify
import com.nlab.testkit.faker.genInt
import com.nlab.testkit.faker.requireSample
import com.nlab.testkit.faker.requireSampleExcludeTypeOf

/**
 * @author Doohyun
 */
private val sampleTagEditStates: List<TagEditState>
    get() = listOf(
        genNoneState(),
        genAwaitTaskSelectionState(),
        genRenameState(),
        genMergeState(),
        genDeleteState(),
        TagEditState.Processing(
            when (genInt(min = 0, max = 2)) {
                0 -> genRenameState()
                1 -> genMergeState()
                else -> genDeleteState()
            },
            revision = genRevision()
        )
    )

fun genTagEditState(): TagEditState =
    sampleTagEditStates.requireSample()

internal inline fun <reified T : TagEditState> genTagEditStateExcludeTypeOf(): TagEditState =
    sampleTagEditStates.requireSampleExcludeTypeOf(listOf(T::class))

fun genRevision(): Revision =
    generateSequence(Revision.initial()) { it.next() }.elementAt(genInt(min = 0, max = 10))

fun genNoneState() = TagEditState.None(revision = genRevision())

fun genAwaitTaskSelectionState() = TagEditState.AwaitTaskSelection(tag = genTag(), revision = genRevision())

fun genRenameState(
    tag: Tag = genTag(),
    usageCount: NonNegativeInt = genNonNegativeInt(),
    renameText: String = genBothify(),
    shouldUserInputReady: Boolean = genBoolean(),
    revision: Revision = genRevision(),
) = TagEditState.Rename(tag, usageCount, renameText, shouldUserInputReady, revision)

fun genMergeState(
    from: Tag = genTag(),
    fromUsageCount: NonNegativeInt = genNonNegativeInt(),
    to: Tag = genTag(),
    revision: Revision = genRevision(),
) = TagEditState.Merge(from, fromUsageCount, to, revision)

fun genDeleteState(
    tag: Tag = genTag(),
    usageCount: NonNegativeInt = genNonNegativeInt(),
    revision: Revision = genRevision(),
) = TagEditState.Delete(tag, usageCount, revision)