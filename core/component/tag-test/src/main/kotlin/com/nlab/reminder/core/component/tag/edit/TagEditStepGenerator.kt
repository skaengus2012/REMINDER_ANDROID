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

import com.nlab.reminder.core.data.model.genTag
import com.nlab.reminder.core.kotlin.faker.genNonNegativeInt
import com.nlab.testkit.faker.genBoolean
import com.nlab.testkit.faker.genBothify
import com.nlab.testkit.faker.genInt
import com.nlab.testkit.faker.requireSample
import com.nlab.testkit.faker.requireSampleExcludeTypeOf
import kotlin.reflect.KClass

/**
 * @author Thalys
 */
private val sampleTagEditSteps: List<TagEditStep>
    get() {
        val rename = TagEditStep.Rename(
            tag = genTag(),
            usageCount = genNonNegativeInt(),
            renameText = genBothify(),
            shouldUserInputReady = genBoolean()
        )
        val merge = TagEditStep.Merge(
            from = genTag(),
            fromUsageCount = genNonNegativeInt(),
            to = genTag()
        )
        val delete = TagEditStep.Delete(
            tag = genTag(),
            usageCount = genNonNegativeInt()
        )
        return listOf(
            TagEditStep.None,
            TagEditStep.AwaitTaskSelection(tag = genTag()),
            rename,
            merge,
            delete,
            TagEditStep.Processing(
                when (genInt(min = 0, max = 2)) {
                    0 -> rename
                    1 -> merge
                    else -> delete
                }
            )
        )
    }

fun genTagEditStep(): TagEditStep = sampleTagEditSteps.requireSample()

fun genTagEditStepTypeOf(clazz: KClass<out TagEditStep>): TagEditStep =
    sampleTagEditSteps.find { clazz.isInstance(it) }!!

inline fun <reified T : TagEditStep> genTagEditStepTypeOf(): TagEditStep = genTagEditStepTypeOf(T::class)

inline fun <reified T : TagEditStep> genTagEditStepExcludeTypeOf(): TagEditStep = genTagEditStepExcludeTypeOf(
    firstType = T::class
)

fun genTagEditStepExcludeTypeOf(
    firstType: KClass<out TagEditStep>,
    vararg anotherTypes: KClass<out TagEditStep>
): TagEditStep = sampleTagEditSteps.requireSampleExcludeTypeOf(
    buildList {
        add(firstType)
        addAll(anotherTypes)
    }
)

fun genTagEditState(step: TagEditStep = genTagEditStep()): TagEditState = TagEditState.initial().transition { step }
