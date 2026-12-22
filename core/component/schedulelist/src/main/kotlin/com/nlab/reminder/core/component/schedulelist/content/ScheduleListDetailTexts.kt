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

package com.nlab.reminder.core.component.schedulelist.content

import androidx.compose.runtime.Immutable
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.data.model.Tag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow

/**
 * The detail texts of the schedules in the current list, built for one environment.
 *
 * @author Thalys
 */
@Immutable
internal class ScheduleListDetailTexts private constructor(
    private val environment: Any?,
    private val entries: Map<ScheduleId, Entry>,
) {
    /**
     * The text of [id], when it was built for these [timing] and [tags]; null otherwise.
     */
    fun find(id: ScheduleId, timing: ScheduleTiming?, tags: List<Tag>): ScheduleListDetailText? =
        entries[id]?.takeIf { entry -> entry.timing == timing && entry.tags == tags }?.text

    /**
     * The texts of [sources] for [environment]. A text of this cache is used again when the environment is equal and
     * its schedule has an equal timing and equal tags (data class `equals`, which first checks identity), so only
     * changed schedules are built again. Only [sources] are kept, so the cache never grows past the list.
     */
    fun <E : Any> next(
        sources: List<ScheduleListDetailSource>,
        environment: E,
        build: (timing: ScheduleTiming?, tags: List<Tag>, environment: E) -> ScheduleListDetailText,
    ): ScheduleListDetailTexts {
        val reusable = this.environment == environment
        val nextEntries = HashMap<ScheduleId, Entry>(sources.size)
        sources.forEach { source ->
            val previous = if (reusable) entries[source.id] else null
            val text = previous
                ?.takeIf { it.timing == source.timing && it.tags == source.tags }
                ?.text
                ?: build(source.timing, source.tags, environment)
            nextEntries[source.id] = Entry(timing = source.timing, tags = source.tags, text = text)
        }
        return ScheduleListDetailTexts(environment = environment, entries = nextEntries)
    }

    private class Entry(
        val timing: ScheduleTiming?,
        val tags: List<Tag>,
        val text: ScheduleListDetailText,
    )

    companion object {
        val Empty = ScheduleListDetailTexts(environment = null, entries = emptyMap())
    }
}

/**
 * What one Content row needs to build its detail text.
 *
 * @author Thalys
 */
internal data class ScheduleListDetailSource(
    val id: ScheduleId,
    val timing: ScheduleTiming?,
    val tags: List<Tag>,
)

/**
 * The sources of the Content rows that show a detail line (a timing or at least one tag).
 */
internal fun scheduleListDetailSourcesOf(items: List<ScheduleListItem>): List<ScheduleListDetailSource> =
    items.mapNotNull { item ->
        if (item !is ScheduleListItem.Content) return@mapNotNull null
        val schedule = item.resource.schedule
        if (scheduleListContentDetailVisible(hasTiming = schedule.timing != null, tagCount = schedule.tags.size)) {
            ScheduleListDetailSource(id = schedule.id, timing = schedule.timing, tags = schedule.tags)
        } else {
            null
        }
    }

/**
 * A display together with the detail texts of its rows.
 *
 * @author Thalys
 */
internal data class ScheduleListDisplayWithDetails(
    val display: ScheduleListDisplay,
    val detailTexts: ScheduleListDetailTexts,
)

/**
 * Builds the detail texts of every shown display, so that a display and its texts arrive together (#964).
 *
 * Collected on a background dispatcher, this keeps formatting off the main thread. An environment change emits the
 * latest display again (the same instance) with texts built for the new environment. Builds run one at a time, so
 * [build] may keep state that is not thread-safe, as long as collections do not overlap.
 *
 * @param environments everything outside the schedule that the text depends on (for example `entryAt`, the time zone
 * and the format patterns); compared with `equals`.
 * @param initialDetailTexts the cache a collection starts from, read when it starts: the texts last shown, so that a
 * new collection (for example after returning from the background) builds only what changed.
 */
internal fun <E : Any> Flow<ScheduleListDisplay>.withScheduleListDetailTexts(
    environments: Flow<E>,
    build: (timing: ScheduleTiming?, tags: List<Tag>, environment: E) -> ScheduleListDetailText,
    initialDetailTexts: () -> ScheduleListDetailTexts = { ScheduleListDetailTexts.Empty },
): Flow<ScheduleListDisplayWithDetails> = flow {
    var detailTexts = initialDetailTexts()
    combine(this@withScheduleListDetailTexts, environments, ::Pair).collect { (display, environment) ->
        detailTexts = when (display) {
            is ScheduleListDisplay.Hidden -> ScheduleListDetailTexts.Empty
            is ScheduleListDisplay.Shown -> detailTexts.next(
                sources = scheduleListDetailSourcesOf(display.items),
                environment = environment,
                build = build
            )
        }
        emit(ScheduleListDisplayWithDetails(display = display, detailTexts = detailTexts))
    }
}
