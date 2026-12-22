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

import androidx.compose.ui.text.style.BaselineShift
import com.nlab.reminder.core.component.schedulelist.UserScheduleListResource
import com.nlab.reminder.core.component.schedulelist.genScheduleListResource
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.data.model.genScheduleId
import com.nlab.reminder.core.data.model.genTag
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.not
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test
import kotlin.time.Instant

/**
 * @author Thalys
 */
class ScheduleListDetailTextsTest {
    @Test
    fun `Given items with and without detail, When sources read, Then only content rows with a detail are kept`() {
        val withTiming = contentItem(timing = timingAt(1))
        val withTags = contentItem(timing = null, tags = listOf(genTag()))
        val withNothing = contentItem(timing = null, tags = emptyList())

        val sources = scheduleListDetailSourcesOf(
            listOf(ScheduleListItem.HeadlinePadding, withTiming, withNothing, withTags)
        )

        assertThat(sources, equalTo(listOf(withTiming.source(), withTags.source())))
    }

    @Test
    fun `Given empty texts, When next built, Then every source is built with the environment`() {
        val builds = mutableListOf<String>()
        val source = contentItem(timing = timingAt(1)).source()

        val texts = ScheduleListDetailTexts.Empty.next(listOf(source), environment = "env", build = recording(builds))

        assertThat(builds, equalTo(listOf("${source.timing}|env")))
        assertThat(
            texts.find(source.id, source.timing, source.tags)?.text?.text?.trimEnd(),
            equalTo("${source.timing}|env")
        )
    }

    @Test
    fun `Given equal timing and tags in another instance, When next built, Then the text is reused`() {
        val builds = mutableListOf<String>()
        val id = genScheduleId()
        val tags = listOf(genTag())
        val first = ScheduleListDetailTexts.Empty.next(
            listOf(ScheduleListDetailSource(id, timingAt(1), tags)),
            environment = "env",
            build = recording(builds)
        )

        val second = first.next(
            listOf(ScheduleListDetailSource(id, timingAt(1), tags.toList())),
            environment = "env",
            build = recording(builds)
        )

        assertThat(builds.size, equalTo(1))
        assertThat(second.find(id, timingAt(1), tags), sameInstance(first.find(id, timingAt(1), tags)))
    }

    @Test
    fun `Given the same schedules and environment, When next built, Then the same cache is returned`() {
        val sources = listOf(contentItem(timing = timingAt(1)).source(), contentItem(timing = timingAt(2)).source())
        val first = ScheduleListDetailTexts.Empty.next(sources, "env", recording(mutableListOf()))

        val second = first.next(sources.map { it.copy(tags = it.tags.toList()) }, "env", recording(mutableListOf()))

        assertThat(second, sameInstance(first))
    }

    @Test
    fun `Given one schedule less, When next built, Then a new cache keeps the texts of the others`() {
        val kept = contentItem(timing = timingAt(1)).source()
        val removed = contentItem(timing = timingAt(2)).source()
        val first = ScheduleListDetailTexts.Empty.next(listOf(kept, removed), "env", recording(mutableListOf()))

        val second = first.next(listOf(kept), "env", recording(mutableListOf()))

        assertThat(second, not(sameInstance(first)))
        assertThat(
            second.find(kept.id, kept.timing, kept.tags),
            sameInstance(first.find(kept.id, kept.timing, kept.tags))
        )
    }

    @Test
    fun `Given a changed timing or tags, When next built, Then only that schedule is built again`() {
        val builds = mutableListOf<String>()
        val kept = contentItem(timing = timingAt(1)).source()
        val changed = contentItem(timing = timingAt(2)).source()
        val first = ScheduleListDetailTexts.Empty.next(listOf(kept, changed), "env", recording(builds))
        builds.clear()

        first.next(listOf(kept, changed.copy(timing = timingAt(3))), "env", recording(builds))
        first.next(listOf(kept, changed.copy(tags = changed.tags + genTag())), "env", recording(builds))

        assertThat(builds, equalTo(listOf("${timingAt(3)}|env", "${changed.timing}|env")))
    }

    @Test
    fun `Given another environment, When next built, Then every source is built again`() {
        val builds = mutableListOf<String>()
        val source = contentItem(timing = timingAt(1)).source()
        val first = ScheduleListDetailTexts.Empty.next(listOf(source), "env1", recording(builds))
        builds.clear()

        val second = first.next(listOf(source), "env2", recording(builds))

        assertThat(builds, equalTo(listOf("${source.timing}|env2")))
        assertThat(
            second.find(source.id, source.timing, source.tags)?.text?.text?.trimEnd(),
            equalTo("${source.timing}|env2")
        )
    }

    @Test
    fun `Given a removed schedule, When next built, Then its text is dropped`() {
        val source = contentItem(timing = timingAt(1)).source()
        val first = ScheduleListDetailTexts.Empty.next(listOf(source), "env", recording(mutableListOf()))

        val second = first.next(emptyList(), "env", recording(mutableListOf()))

        assertThat(second.find(source.id, source.timing, source.tags), nullValue())
    }

    @Test
    fun `Given a text built for other values, When found, Then nothing is returned`() {
        val source = contentItem(timing = timingAt(1)).source()
        val texts = ScheduleListDetailTexts.Empty.next(listOf(source), "env", recording(mutableListOf()))

        assertThat(texts.find(source.id, timingAt(2), source.tags), nullValue())
        assertThat(texts.find(source.id, source.timing, source.tags + genTag()), nullValue())
        assertThat(texts.find(genScheduleId(), source.timing, source.tags), nullValue())
    }

    @Test
    fun `Given a shown display, When collected, Then it arrives with the texts of its rows`() = runTest {
        val (displays, _, results) = collectDetails()
        val item = contentItem(timing = timingAt(1))
        val shown = ScheduleListDisplay.Shown(items = listOf(item), restoreScrollPosition = false)

        displays.emit(shown)
        runCurrent()

        assertThat(results.single().display, sameInstance(shown))
        assertThat(results.single().detailTexts.findText(item), equalTo("${item.source().timing}|env"))
    }

    @Test
    fun `Given displays arriving while the collector is busy, When collected, Then every display arrives in order`() =
        runTest {
            val displays = List(3) { index ->
                ScheduleListDisplay.Shown(items = listOf(contentItem()), restoreScrollPosition = index == 1)
            }
            val results = mutableListOf<ScheduleListDisplayWithDetails>()
            val job = launch {
                displays.asFlow()
                    .withScheduleListDetailTexts(
                        environments = MutableStateFlow("env"),
                        build = recording(mutableListOf())
                    )
                    .collect { result ->
                        results += result
                        // A slow collector lets the next displays queue up, as a busy main thread does.
                        delay(100)
                    }
            }
            advanceUntilIdle()
            job.cancel()

            assertThat(results.map { it.display }, equalTo(displays))
        }

    @Test
    fun `Given displays before the first environment, When it arrives, Then each display arrives with it`() =
        runTest {
            val first = ScheduleListDisplay.Shown(items = listOf(contentItem()), restoreScrollPosition = false)
            val second = ScheduleListDisplay.Shown(items = listOf(contentItem()), restoreScrollPosition = true)
            val environments = MutableSharedFlow<String>()
            val results = mutableListOf<ScheduleListDisplayWithDetails>()
            backgroundScope.launch {
                flowOf<ScheduleListDisplay>(first, second)
                    .withScheduleListDetailTexts(environments = environments, build = recording(mutableListOf()))
                    .collect { results += it }
            }
            runCurrent()
            assertThat(results, equalTo(emptyList()))

            environments.emit("env")
            runCurrent()

            assertThat(results.map { it.display }, equalTo(listOf<ScheduleListDisplay>(first, second)))
        }

    @Test
    fun `Given a shown display, When the environment changes, Then the same display arrives with new texts`() = runTest {
        val (displays, environments, results) = collectDetails(initialEnvironment = "env1")
        val item = contentItem(timing = timingAt(1))
        val shown = ScheduleListDisplay.Shown(items = listOf(item), restoreScrollPosition = false)
        displays.emit(shown)
        runCurrent()

        environments.value = "env2"
        runCurrent()

        assertThat(results.map { it.display }, equalTo(listOf<ScheduleListDisplay>(shown, shown)))
        assertThat(results.last().display, sameInstance(shown))
        assertThat(results.last().detailTexts.findText(item), equalTo("${item.source().timing}|env2"))
    }

    @Test
    fun `Given a new display with an unchanged schedule, When collected, Then its text is reused`() = runTest {
        val builds = mutableListOf<String>()
        val (displays, _, results) = collectDetails(builds)
        val item = contentItem(timing = timingAt(1))
        displays.emit(ScheduleListDisplay.Shown(items = listOf(item), restoreScrollPosition = false))
        runCurrent()

        displays.emit(ScheduleListDisplay.Shown(items = listOf(item, contentItem()), restoreScrollPosition = false))
        runCurrent()

        assertThat(builds.size, equalTo(2))
        assertThat(
            results.last().detailTexts.findDetail(item),
            sameInstance(results.first().detailTexts.findDetail(item))
        )
    }

    @Test
    fun `Given texts from an earlier collection, When collected again, Then unchanged schedules are not built`() =
        runTest {
            val builds = mutableListOf<String>()
            val item = contentItem(timing = timingAt(1))
            val shown = ScheduleListDisplay.Shown(items = listOf(item), restoreScrollPosition = false)
            val earlier = ScheduleListDetailTexts.Empty.next(
                listOf(item.source()),
                environment = "env",
                build = recording(mutableListOf())
            )
            val results = mutableListOf<ScheduleListDisplayWithDetails>()
            backgroundScope.launch {
                flowOf<ScheduleListDisplay>(shown)
                    .withScheduleListDetailTexts(
                        environments = MutableStateFlow("env"),
                        build = recording(builds),
                        initialDetailTexts = { earlier }
                    )
                    .collect { results += it }
            }
            runCurrent()

            assertThat(builds, equalTo(emptyList()))
            assertThat(results.single().detailTexts.findDetail(item), sameInstance(earlier.findDetail(item)))
        }

    @Test
    fun `Given a hidden display, When collected, Then it arrives with no texts`() = runTest {
        val (displays, _, results) = collectDetails()
        val item = contentItem(timing = timingAt(1))
        displays.emit(ScheduleListDisplay.Shown(items = listOf(item), restoreScrollPosition = false))
        runCurrent()

        displays.emit(ScheduleListDisplay.Hidden)
        runCurrent()

        assertThat(results.last().display, equalTo(ScheduleListDisplay.Hidden))
        assertThat(results.last().detailTexts.findDetail(item), nullValue())
        assertThat(results.last().detailTexts, not(sameInstance(results.first().detailTexts)))
    }

    private fun TestScope.collectDetails(
        builds: MutableList<String> = mutableListOf(),
        initialEnvironment: String = "env",
    ): Triple<MutableSharedFlow<ScheduleListDisplay>, MutableStateFlow<String>, List<ScheduleListDisplayWithDetails>> {
        val displays = MutableSharedFlow<ScheduleListDisplay>()
        val environments = MutableStateFlow(initialEnvironment)
        val results = mutableListOf<ScheduleListDisplayWithDetails>()
        backgroundScope.launch {
            displays
                .withScheduleListDetailTexts(environments = environments, build = recording(builds))
                .collect { results += it }
        }
        runCurrent()
        return Triple(displays, environments, results)
    }

    private fun recording(
        builds: MutableList<String>,
    ): (ScheduleTiming?, List<Tag>, String) -> ScheduleListDetailText = { timing, _, environment ->
        val text = "$timing|$environment"
        builds += text
        scheduleListDetailTextOf(
            dateTimeText = text,
            repeatText = "",
            overdue = false,
            tagTexts = emptyList(),
            repeatSymbolBaselineShift = BaselineShift.None
        )
    }

    private fun ScheduleListDetailTexts.findDetail(item: ScheduleListItem.Content): ScheduleListDetailText? {
        val source = item.source()
        return find(source.id, source.timing, source.tags)
    }

    private fun ScheduleListDetailTexts.findText(item: ScheduleListItem.Content): String? =
        findDetail(item)?.text?.text?.trimEnd()

    private fun ScheduleListItem.Content.source() = ScheduleListDetailSource(
        id = resource.schedule.id,
        timing = resource.schedule.timing,
        tags = resource.schedule.tags
    )

    private fun contentItem(
        id: ScheduleId = genScheduleId(),
        timing: ScheduleTiming? = timingAt(0),
        tags: List<Tag> = listOf(genTag()),
    ): ScheduleListItem.Content = ScheduleListItem.Content(
        resource = UserScheduleListResource(
            schedule = genScheduleListResource(id = id, tags = tags).copy(timing = timing),
            completionChecked = false,
            selected = false
        ),
        isLineVisible = true
    )

    private fun timingAt(epochMillis: Long): ScheduleTiming =
        ScheduleTiming.DateTime(triggerAt = Instant.fromEpochMilliseconds(epochMillis), repeat = null)
}
