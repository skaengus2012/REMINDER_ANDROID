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

package com.nlab.reminder.apps.spike.issue949

import android.content.Context
import com.nlab.reminder.core.data.model.DailyRepeat
import com.nlab.reminder.core.data.model.Repeat
import com.nlab.reminder.core.data.model.ScheduleContent
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.data.model.WeeklyRepeat
import com.nlab.reminder.core.data.repository.SaveBulkTagQuery
import com.nlab.reminder.core.data.repository.SaveScheduleQuery
import com.nlab.reminder.core.data.repository.ScheduleRepository
import com.nlab.reminder.core.data.repository.TagRepository
import com.nlab.reminder.core.kotlin.collections.NonEmptySet
import com.nlab.reminder.core.kotlin.toNonBlankString
import com.nlab.reminder.core.kotlin.toPositiveInt
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.datetime.DayOfWeek
import kotlin.time.Instant as KotlinInstant

/**
 * Debug-only access to the repositories for the View run of the #949 spike (Q-3, OQ-4). Never merged.
 *
 * Public because Hilt generates Java code that implements entry points.
 *
 * @author Thalys
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface Spike949SeederEntryPoint {
    fun tagRepository(): TagRepository
    fun scheduleRepository(): ScheduleRepository
}

/**
 * Inserts the items V1–V4 into the debug app's database, with the same timing and tags as F1–F4, so the real
 * `ScheduleDetailsEditText` can be run on the All screen on the same device. The items are titled `S949 V1`…`S949 V4`.
 *
 * The View cannot show F2's adjacent `#a#b` (its formatter puts a space after every tag), so V2 has the tags `a`, `b`
 * and `c`. Each tap adds the items again; clear them with `adb shell pm clear com.nlab.reminder.debug`.
 *
 * @author Thalys
 */
internal class Spike949ViewSeeder(private val context: Context) {
    suspend fun seed(timings: Map<Spike949FieldId, Spike949Timing>): String {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            Spike949SeederEntryPoint::class.java,
        )
        val tagNames = SEED_ITEMS.flatMap { item -> item.fieldId.tagGroups.flatten() }.toSet()
        val tags = entryPoint.tagRepository()
            .saveBulk(SaveBulkTagQuery.Add(names = tagNames.map { name -> name.toNonBlankString() }.toSet()))
            .getOrThrow()
        val tagIdByName = tags.associate { tag -> tag.name.value to tag.id }
        val scheduleRepository = entryPoint.scheduleRepository()
        SEED_ITEMS.forEach { item ->
            val timing = timings.getValue(item.fieldId)
            val content = ScheduleContent(
                title = item.title.toNonBlankString(),
                note = null,
                link = null,
                tagIds = item.fieldId.tagGroups.flatten().mapNotNull { name -> tagIdByName[name] }.toSet(),
                timing = ScheduleTiming.DateTime(
                    triggerAt = KotlinInstant.fromEpochMilliseconds(timing.triggerAt.toEpochMilli()),
                    repeat = item.repeat,
                ),
            )
            scheduleRepository.save(SaveScheduleQuery.Add(content = content)).getOrThrow()
        }
        return "seed done items=${SEED_ITEMS.joinToString(separator = ",") { item -> item.title }} " +
            "tags=${tagNames.joinToString(separator = ",")}"
    }
}

private class Spike949SeedItem(
    val title: String,
    val fieldId: Spike949FieldId,
    val repeat: Repeat?,
)

/** V1–V4 match F1–F4 (`createSpike949Timings`, [SPIKE949_REPEAT_DAILY], [SPIKE949_REPEAT_LONG]). */
private val SEED_ITEMS: List<Spike949SeedItem> = listOf(
    Spike949SeedItem(title = "S949 V1", fieldId = Spike949FieldId.F1, repeat = null),
    Spike949SeedItem(title = "S949 V2", fieldId = Spike949FieldId.F2, repeat = null),
    Spike949SeedItem(
        title = "S949 V3",
        fieldId = Spike949FieldId.F3,
        repeat = DailyRepeat(interval = 1.toPositiveInt()),
    ),
    Spike949SeedItem(
        title = "S949 V4",
        fieldId = Spike949FieldId.F4,
        repeat = WeeklyRepeat(
            interval = 2.toPositiveInt(),
            daysOfWeeks = NonEmptySet(
                DayOfWeek.SUNDAY,
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
                DayOfWeek.SATURDAY,
            ),
        ),
    ),
)
