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

package com.nlab.reminder.apps.ui

import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.core.view.isVisible
import com.nlab.reminder.core.androidx.compose.ui.semantics.LocalTestTagsAsResourceId
import com.nlab.reminder.core.androidx.compose.ui.semantics.testTagsAsResourceId
import com.nlab.reminder.core.component.displayformat.ui.DateTimeFormatPattern
import com.nlab.reminder.core.component.displayformat.ui.triggerAtDateTimeFormatPatternForList
import com.nlab.reminder.core.component.schedulelist.ScheduleListResource
import com.nlab.reminder.core.component.schedulelist.UserScheduleListResource
import com.nlab.reminder.core.component.schedulelist.ui.content.FormBottomLine
import com.nlab.reminder.core.component.schedulelist.ui.content.LocalScheduleListImplementation
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListContent
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListHolderActivity
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleAdd
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleEdit
import com.nlab.reminder.core.component.schedulelist.ui.content.TriggerAtFormatPatterns
import com.nlab.reminder.core.component.schedulelist.ui.content.compose.ScheduleListDragOverlayHost
import com.nlab.reminder.core.component.schedulelist.ui.content.rememberScheduleListItemsAdaptationState
import com.nlab.reminder.core.component.schedulelist.ui.toolbar.ScheduleListToolbar
import com.nlab.reminder.core.component.schedulelist.ui.toolbar.rememberScheduleListToolbarState
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme
import com.nlab.reminder.core.kotlin.toNonBlankString
import com.nlab.reminder.core.kotlin.tryToNonBlankStringOrNull
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import timber.log.Timber
import kotlin.time.Instant

/**
 * Debug only: a schedule list with in-memory items, to check the inline form (#932 D17, #963) next to Content rows.
 * The All screen has only the footer form, so this is the only place that shows inline forms.
 *
 * The list holds Content rows with an inline form of each bottom line (Type1, Type2, None) between them and a footer
 * form at the end. Adds append a Content row before the footer form, from any form, as the header key is not known
 * yet; edits change the row; all in memory only (logged with Timber, tag `FormDebug`). Reordering applies too, but
 * the inline forms are placed again by row index, so a row dropped next to a form may land on its other side.
 *
 * Open it with the same list extra as MainActivity, which is read but not saved, so MainActivity keeps its own
 * choice:
 * ```
 * adb shell am start -n com.nlab.reminder.debug/com.nlab.reminder.apps.ui.ScheduleListFormDebugActivity \
 *     --es scheduleListImpl compose
 * ```
 *
 * @author Thalys
 */
class ScheduleListFormDebugActivity : AppCompatActivity(), ScheduleListHolderActivity {
    private lateinit var scheduleListDragAnchorOverlay: FrameLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val implementation = ScheduleListImplementationSetting.peek(activity = this)
        setContent {
            // LocalTimeZone keeps its default, the system time zone.
            CompositionLocalProvider(
                LocalScheduleListImplementation provides implementation,
                LocalTestTagsAsResourceId provides true,
            ) {
                PlaneatTheme {
                    ScheduleListDragOverlayHost {
                        FormDebugScreen(onBackClicked = ::finish)
                    }
                }
            }
        }

        // The View list draws its drag mirror into this overlay, as in MainActivity.
        scheduleListDragAnchorOverlay = FrameLayout(/* context= */ this)
            .apply {
                layoutParams = FrameLayout.LayoutParams(
                    /*width = */ FrameLayout.LayoutParams.MATCH_PARENT,
                    /*height = */ FrameLayout.LayoutParams.MATCH_PARENT
                )
                clipChildren = false
                clipToPadding = false
                isClickable = false
                translationZ = SCHEDULE_LIST_DRAG_ANCHOR_OVERLAY_Z
                isVisible = false
            }
            .also { overlay -> addContentView(/*view=*/ overlay, /*params=*/ overlay.layoutParams) }
    }

    override fun requireScheduleListDragAnchorOverlay(): FrameLayout = scheduleListDragAnchorOverlay

    private companion object {
        const val SCHEDULE_LIST_DRAG_ANCHOR_OVERLAY_Z = 10f
    }
}

@Composable
private fun FormDebugScreen(onBackClicked: () -> Unit) {
    var resources by remember { mutableStateOf(initialResources()) }
    var nextId by remember { mutableLongStateOf(INITIAL_COUNT + 1L) }
    val forms = remember {
        listOf(
            ScheduleListItem.Form(newScheduleSource = null, formBottomLine = FormBottomLine.Type1),
            ScheduleListItem.Form(newScheduleSource = null, formBottomLine = FormBottomLine.Type2),
            ScheduleListItem.Form(newScheduleSource = null, formBottomLine = FormBottomLine.None),
        )
    }
    val footerForm = remember { ScheduleListItem.FooterForm(formBottomLine = FormBottomLine.Type1) }
    val adaptation by rememberScheduleListItemsAdaptationState(
        headline = "Forms",
        elements = resources,
        elementsReplayStamp = 0L,
        buildBodyItems = { elements ->
            buildList {
                elements.forEachIndexed { index, resource ->
                    this += ScheduleListItem.Content(resource = resource, isLineVisible = true)
                    // An inline form after every second row, one of each bottom line.
                    forms.getOrNull(index / 2)?.takeIf { index % 2 == 1 }?.let { form -> this += form }
                }
                this += footerForm
            }
        }
    )
    val toolbarState = rememberScheduleListToolbarState()
    val backgroundColor = PlaneatTheme.colors.bg2
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(backgroundColor) }
            .testTagsAsResourceId()
    ) {
        ScheduleListContent(
            scheduleListItemsAdaptation = adaptation,
            entryAt = EntryAt,
            multiSelectionEnabled = false,
            triggerAtFormatPatterns = remember { DebugTriggerAtFormatPatterns() },
            theme = ScheduleListTheme.Point1,
            onSelectionUpdated = {},
            onCompletionUpdated = {},
            onDeleteRequested = {},
            onItemPositionUpdated = { update ->
                resources = update.snapshot.mapNotNull { item -> (item as? ScheduleListItem.Content)?.resource }
            },
            onOpenDetailRequested = {},
            onSimpleAdd = { add: SimpleAdd ->
                Timber.tag(LOG_TAG)
                    .d("add headerKey=%s title=[%s] note=[%s]", add.headerKey, add.title.value, add.note)
                resources = resources + userResourceOf(id = nextId, title = add.title.value, note = add.note)
                nextId++
            },
            onSimpleEdit = { edit: SimpleEdit ->
                Timber.tag(LOG_TAG)
                    .d("edit id=%d title=[%s] note=[%s]", edit.id.rawId, edit.title.value, edit.note?.value)
                resources = resources.map { resource ->
                    if (resource.schedule.id != edit.id) resource
                    else resource.copy(schedule = resource.schedule.copy(title = edit.title, note = edit.note))
                }
            },
            onCompletedSchedulesCleanupRequested = {},
            modifier = Modifier.statusBarsPadding(),
            toolbarState = toolbarState,
        )
        ScheduleListToolbar(
            title = "Forms",
            toolbarState = toolbarState,
            menuVisible = false,
            selectionCompleteVisible = false,
            onBackClicked = onBackClicked,
            onMenuClicked = {},
            onSelectionCompleteClicked = {},
            modifier = Modifier.statusBarsPadding(),
        )
    }
}

private fun initialResources(): List<UserScheduleListResource> =
    (1..INITIAL_COUNT).map { index -> userResourceOf(id = index.toLong(), title = "Item $index", note = "") }

private fun userResourceOf(id: Long, title: String, note: String) = UserScheduleListResource(
    schedule = ScheduleListResource(
        id = ScheduleId(rawId = id),
        title = title.toNonBlankString(),
        note = note.tryToNonBlankStringOrNull(),
        link = null,
        linkMetadata = null,
        timing = null,
        isComplete = false,
        tags = emptyList()
    ),
    completionChecked = false,
    selected = false
)

/** The All screen's patterns; the dummy rows have no timing, so these are not expected to be used. */
private class DebugTriggerAtFormatPatterns : TriggerAtFormatPatterns {
    override fun get(
        resources: android.content.res.Resources,
        triggerAt: LocalDateTime,
        entryAt: LocalDateTime
    ): DateTimeFormatPattern = triggerAtDateTimeFormatPatternForList(resources, triggerAt, entryAt)

    override fun get(
        resources: android.content.res.Resources,
        triggerAt: LocalDate,
        entryAt: LocalDateTime
    ): DateTimeFormatPattern = triggerAtDateTimeFormatPatternForList(resources, triggerAt, entryAt.date)
}

private const val INITIAL_COUNT = 8
private const val LOG_TAG = "FormDebug"

/** A fixed entry time; the dummy rows have no timing to format against it. */
private val EntryAt = Instant.fromEpochSeconds(0)
