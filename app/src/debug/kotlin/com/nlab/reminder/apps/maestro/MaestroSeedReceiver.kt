/*
 * Copyright (C) 2026 The N's lab Open Source Project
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

package com.nlab.reminder.apps.maestro

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nlab.reminder.core.data.model.ScheduleContent
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.data.repository.SaveBulkTagQuery
import com.nlab.reminder.core.data.repository.SaveScheduleQuery
import com.nlab.reminder.core.data.repository.ScheduleRepository
import com.nlab.reminder.core.data.repository.TagRepository
import com.nlab.reminder.core.kotlin.toNonBlankString
import com.nlab.reminder.core.kotlinx.coroutines.di.qualifiers.coroutine.AppScope
import com.nlab.reminder.core.kotlinx.coroutines.di.qualifiers.coroutine.Dispatcher
import com.nlab.reminder.core.kotlinx.coroutines.di.qualifiers.coroutine.DispatcherOption.IO
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Debug only: adds the plans of a [MaestroSeedFixture] for the Maestro baseline, called from `maestro/scripts/seed.sh`:
 * ```
 * adb shell am broadcast -a com.nlab.reminder.debug.action.MAESTRO_SEED \
 *     -n com.nlab.reminder.debug/com.nlab.reminder.apps.maestro.MaestroSeedReceiver --es fixture tags
 * ```
 * The receiver is guarded by the DUMP permission, which adb's shell holds and other apps cannot get.
 * The result data is `seeded <fixture> <count>` with [Activity.RESULT_OK], or the reason with [RESULT_FAILED].
 * The list shows the new plans without a restart, because it reads them from the database as a stream.
 *
 * Migration tooling for #932: #969 decides whether to delete it with `maestro/`.
 *
 * @author Thalys
 */
class MaestroSeedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(EXTRA_FIXTURE)
        val fixture = MaestroSeedFixture.of(key)
        if (fixture == null) {
            setResult(RESULT_FAILED, "unknown fixture: $key", null)
            return
        }
        val entryPoint: MaestroSeedReceiverEntryPoint =
            EntryPointAccessors.fromApplication(context.applicationContext)
        val pendingResult = goAsync()
        entryPoint.applicationScope().launch(entryPoint.dispatcher()) {
            var resultCode = RESULT_FAILED
            var resultData = "failed: ${fixture.key}"
            try {
                fixture.plans.forEach { plan ->
                    addPlan(plan, entryPoint.tagRepository(), entryPoint.scheduleRepository())
                }
                resultCode = Activity.RESULT_OK
                resultData = "seeded ${fixture.key} ${fixture.plans.size}"
            } catch (e: CancellationException) {
                resultData = "failed: ${fixture.key}: cancelled"
                throw e
            } catch (e: Exception) {
                resultData = "failed: ${fixture.key}: ${e.message}"
            } finally {
                pendingResult.setResult(resultCode, resultData, null)
                pendingResult.finish()
            }
        }
    }

    private suspend fun addPlan(
        plan: MaestroSeedPlan,
        tagRepository: TagRepository,
        scheduleRepository: ScheduleRepository,
    ) {
        // Tags first: the plan refers to them by id.
        val tagIds = if (plan.tagNames.isEmpty()) {
            emptySet()
        } else {
            tagRepository
                .saveBulk(SaveBulkTagQuery.Add(names = plan.tagNames.mapTo(mutableSetOf()) { it.toNonBlankString() }))
                .getOrThrow()
                .mapTo(mutableSetOf()) { it.id }
        }
        scheduleRepository.save(
            SaveScheduleQuery.Add(
                content = ScheduleContent(
                    title = plan.title.toNonBlankString(),
                    note = null,
                    link = null,
                    tagIds = tagIds,
                    timing = plan.triggerAt?.let { ScheduleTiming.DateTime(triggerAt = it, repeat = null) },
                )
            )
        ).getOrThrow()
    }

    companion object {
        const val EXTRA_FIXTURE = "fixture"
        const val RESULT_FAILED = 1
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface MaestroSeedReceiverEntryPoint {
    @AppScope
    fun applicationScope(): CoroutineScope

    @Dispatcher(IO)
    fun dispatcher(): CoroutineDispatcher

    fun tagRepository(): TagRepository

    fun scheduleRepository(): ScheduleRepository
}
