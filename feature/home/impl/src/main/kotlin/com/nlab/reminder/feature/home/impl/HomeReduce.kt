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

package com.nlab.reminder.feature.home.impl

import com.nlab.reminder.core.component.tag.edit.TagEditState
import com.nlab.reminder.core.component.tag.edit.TagEditStep
import com.nlab.reminder.core.component.tag.edit.TagEditTaskEvent
import com.nlab.reminder.core.component.usermessage.UserMessageFactory
import com.nlab.reminder.core.component.usermessage.getOrThrowMessage
import com.nlab.reminder.core.kotlinx.coroutines.flow.mapNotNull
import com.nlab.statekit.dsl.reduce.DslReduce
import com.nlab.statekit.reduce.Reduce
import com.nlab.reminder.feature.home.impl.HomeAction.*
import com.nlab.reminder.feature.home.impl.HomeUiState.*
import kotlinx.coroutines.flow.Flow

internal typealias HomeReduce = Reduce<HomeAction, HomeUiState>

/**
 * @author Doohyun
 */
internal fun HomeReduce(environment: HomeEnvironment): HomeReduce = DslReduce {
    actionScope<StateSynced> {
        transition<Loading> {
            Success(
                todayScheduleCount = action.todaySchedulesCount,
                timetableScheduleCount = action.timetableSchedulesCount,
                allScheduleCount = action.allSchedulesCount,
                tags = action.sortedTags,
                tagEditState = TagEditState.initial()
            )
        }
        transition<Success> {
            current.copy(
                todayScheduleCount = action.todaySchedulesCount,
                timetableScheduleCount = action.timetableSchedulesCount,
                allScheduleCount = action.allSchedulesCount,
                tags = action.sortedTags,
                // sortedTags holds only tags used by some schedule, so a tag also leaves it when background work
                // (e.g. ScheduleDeletionWorker) removes its last schedule; the edit on that tag is then closed.
                tagEditState = current.tagEditState.transition { step ->
                    environment.tagEditStateMachine.reconcile(current = step, tags = action.sortedTags)
                },
            )
        }
    }
    stateScope<Success> {
        transition<CompareAndSetTagEditStep> {
            current.copy(
                tagEditState = current.tagEditState.transition { step ->
                    if (step == action.expectedStep) action.newStep else step
                }
            )
        }
        transition<TagLongClicked> {
            current.copy(
                tagEditState = current.tagEditState.transition { step ->
                    environment.tagEditStateMachine.startEditing(current = step, tag = action.tag)
                }
            )
        }
        suspendEffect<TagRenameRequestClicked> {
            environment.tagEditStateMachine
                .startRename(current.tagEditState.step)
                .let(environment.getTagEditTaskTransitionFlow::invoke)
                .mapOrThrowCompareAndSetTagEditStep(environment.userMessageFactory)
                .collect(::dispatch)
        }
        transition<TagRenameInputReady> {
            current.copy(
                tagEditState = current.tagEditState.transition { step ->
                    environment.tagEditStateMachine.readyRenameInput(current = step)
                }
            )
        }
        transition<TagRenameInputted> {
            current.copy(
                tagEditState = current.tagEditState.transition { step ->
                    environment.tagEditStateMachine.changeRenameText(current = step, input = action.text)
                }
            )
        }
        suspendEffect<TagRenameConfirmClicked> {
            environment.tagEditStateMachine
                .tryUpdateName(current = current.tagEditState.step, compareTags = current.tags)
                .let(environment.getTagEditTaskTransitionFlow::invoke)
                .mapOrThrowCompareAndSetTagEditStep(environment.userMessageFactory)
                .collect(::dispatch)
        }
        suspendEffect<TagReplaceConfirmClicked> {
            environment.tagEditStateMachine
                .merge(current = current.tagEditState.step)
                .let(environment.getTagEditTaskTransitionFlow::invoke)
                .mapOrThrowCompareAndSetTagEditStep(environment.userMessageFactory)
                .collect(::dispatch)
        }
        transition<TagReplaceCancelClicked> {
            current.copy(
                tagEditState = current.tagEditState.transition { step ->
                    environment.tagEditStateMachine.cancelMerge(current = step)
                }
            )
        }
        suspendEffect<TagDeleteRequestClicked> {
            environment.tagEditStateMachine
                .startDelete(current = current.tagEditState.step)
                .let(environment.getTagEditTaskTransitionFlow::invoke)
                .mapOrThrowCompareAndSetTagEditStep(environment.userMessageFactory)
                .collect(::dispatch)
        }
        suspendEffect<TagDeleteConfirmClicked> {
            environment.tagEditStateMachine
                .delete(current = current.tagEditState.step)
                .let(environment.getTagEditTaskTransitionFlow::invoke)
                .mapOrThrowCompareAndSetTagEditStep(environment.userMessageFactory)
                .collect(::dispatch)
        }
        transition<TagEditCancelClicked> {
            current.copy(tagEditState = current.tagEditState.transition { TagEditStep.None })
        }
    }
}

private fun Flow<TagEditTaskEvent>.mapOrThrowCompareAndSetTagEditStep(
    userMessageFactory: UserMessageFactory
): Flow<CompareAndSetTagEditStep> = mapNotNull { event ->
    when (event) {
        is TagEditTaskEvent.ApplyTransition -> {
            CompareAndSetTagEditStep(
                expectedStep = event.transition.previous,
                newStep = event.transition.updated
            )
        }

        is TagEditTaskEvent.Finished -> {
            event.result.getOrThrowMessage { userMessageFactory.createExceptionSource() }
            null
        }
    }
}
