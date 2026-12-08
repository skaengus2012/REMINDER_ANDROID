/*
 * Copyright (C) 2025 The N's lab Open Source Project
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

package com.nlab.reminder.core.component.schedule.di

import android.content.Context
import androidx.work.WorkManager
import com.nlab.reminder.core.component.schedule.DefaultDeleteScheduleUseCase
import com.nlab.reminder.core.component.schedule.DefaultUpdateScheduleCompletionUseCase
import com.nlab.reminder.core.component.schedule.DeleteScheduleUseCase
import com.nlab.reminder.core.component.schedule.EnsuredDeleteScheduleUseCase
import com.nlab.reminder.core.component.schedule.EnsuredUpdateScheduleCompletionUseCase
import com.nlab.reminder.core.component.schedule.RequestScheduleCompletionJobUseCase
import com.nlab.reminder.core.component.schedule.RequestScheduleDeletionJobUseCase
import com.nlab.reminder.core.component.schedule.ScheduleIntId
import com.nlab.reminder.core.component.schedule.UpdateScheduleCompletionUseCase
import com.nlab.reminder.core.component.schedule.infra.RequestScheduleCompletionJobUseCaseImpl
import com.nlab.reminder.core.component.schedule.infra.RequestScheduleDeletionJobUseCaseImpl
import com.nlab.reminder.core.data.model.ScheduleCompletionBacklog
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.repository.ScheduleCompletionBacklogRepository
import com.nlab.reminder.core.data.repository.ScheduleDeletionBacklogRepository
import com.nlab.reminder.core.kotlinx.coroutines.di.qualifiers.coroutine.AppScope
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.Reusable
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

/**
 * @author Thalys
 */
@Module
@InstallIn(SingletonComponent::class)
internal interface AppScopeScheduleBindsModule {
    @Binds
    fun bindRequestScheduleCompletionJobUseCase(
        impl: RequestScheduleCompletionJobUseCaseImpl
    ): RequestScheduleCompletionJobUseCase

    @Binds
    fun bindRequestScheduleDeletionJobUseCase(
        impl: RequestScheduleDeletionJobUseCaseImpl
    ): RequestScheduleDeletionJobUseCase
}


@Module
@InstallIn(SingletonComponent::class)
internal object AppScopeScheduleProvideModule {
    @Provides
    fun provideWorkManager(@ApplicationContext context: Context): WorkManager =
        WorkManager.getInstance(context)

    @Provides
    @Reusable
    fun provideUpdateScheduleCompletionUseCase(
        @ApplicationContext context: Context,
        @AppScope coroutineScope: CoroutineScope,
        scheduleCompletionBacklogRepository: ScheduleCompletionBacklogRepository,
        requestScheduleCompletionJob: RequestScheduleCompletionJobUseCase,
    ): UpdateScheduleCompletionUseCase = EnsuredUpdateScheduleCompletionUseCase(
        coroutineScope = coroutineScope,
        updateScheduleCompletionUseCase = DefaultUpdateScheduleCompletionUseCase(
            scheduleCompletionBacklogRepository = object :
                ScheduleCompletionBacklogRepository by scheduleCompletionBacklogRepository {
                override suspend fun save(
                    scheduleId: ScheduleId,
                    targetCompleted: Boolean
                ): Result<ScheduleCompletionBacklog> = scheduleCompletionBacklogRepository
                    .save(scheduleId, targetCompleted)
                    .onFailure { Timber.e(it) }
            },
            requestScheduleCompletionJob = requestScheduleCompletionJob,
            debounceTimeout = context.resources
                .getInteger(ScheduleIntId.schedule_configs_completion_timeout_ms)
                .milliseconds
        )
    )

    @Provides
    @Reusable
    fun provideDeleteScheduleUseCase(
        @AppScope coroutineScope: CoroutineScope,
        scheduleDeletionBacklogRepository: ScheduleDeletionBacklogRepository,
        requestScheduleDeletionJob: RequestScheduleDeletionJobUseCase
    ): DeleteScheduleUseCase = EnsuredDeleteScheduleUseCase(
        coroutineScope = coroutineScope,
        deleteScheduleUseCase = DefaultDeleteScheduleUseCase(
            deletionBacklogRepository = object :
                ScheduleDeletionBacklogRepository by scheduleDeletionBacklogRepository {
                override suspend fun save(scheduleIds: Set<ScheduleId>): Result<Unit> =
                    scheduleDeletionBacklogRepository.save(scheduleIds)
                        .onFailure { Timber.e(it) }
            },
            requestScheduleDeletionJob = requestScheduleDeletionJob
        )
    )
}