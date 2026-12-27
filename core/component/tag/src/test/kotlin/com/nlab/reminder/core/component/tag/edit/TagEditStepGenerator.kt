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
private val sampleTagEditSteps: List<TagEditStep>
    get() = listOf(
        TagEditStep.None,
        genAwaitTaskSelectionStep(),
        genRenameStep(),
        genMergeStep(),
        genDeleteStep(),
        TagEditStep.Processing(
            when (genInt(min = 0, max = 2)) {
                0 -> genRenameStep()
                1 -> genMergeStep()
                else -> genDeleteStep()
            }
        )
    )

fun genTagEditStep(): TagEditStep =
    sampleTagEditSteps.requireSample()

internal inline fun <reified T : TagEditStep> genTagEditStepExcludeTypeOf(): TagEditStep =
    sampleTagEditSteps.requireSampleExcludeTypeOf(listOf(T::class))

fun genAwaitTaskSelectionStep() = TagEditStep.AwaitTaskSelection(tag = genTag())

fun genRenameStep(
    tag: Tag = genTag(),
    usageCount: NonNegativeInt = genNonNegativeInt(),
    renameText: String = genBothify(),
    shouldUserInputReady: Boolean = genBoolean(),
) = TagEditStep.Rename(tag, usageCount, renameText, shouldUserInputReady)

fun genMergeStep(
    from: Tag = genTag(),
    fromUsageCount: NonNegativeInt = genNonNegativeInt(),
    to: Tag = genTag(),
) = TagEditStep.Merge(from, fromUsageCount, to)

fun genDeleteStep(
    tag: Tag = genTag(),
    usageCount: NonNegativeInt = genNonNegativeInt(),
) = TagEditStep.Delete(tag, usageCount)
