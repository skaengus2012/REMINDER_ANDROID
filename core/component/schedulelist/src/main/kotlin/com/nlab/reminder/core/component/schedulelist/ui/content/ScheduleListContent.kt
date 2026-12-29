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

package com.nlab.reminder.core.component.schedulelist.ui.content

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.fragment.compose.AndroidFragment
import com.nlab.reminder.core.component.schedulelist.content.withDebugDummy
import com.nlab.reminder.core.ui.LocalTimeZone
import com.nlab.reminder.core.component.schedulelist.ui.toolbar.ScheduleListToolbarState
import com.nlab.reminder.core.component.schedulelist.ui.bottomappbar.ScheduleListBottomAppbarState
import com.nlab.reminder.core.component.schedulelist.ui.content.compose.ScheduleListLazyContent
import kotlin.time.Instant

/**
 * The schedule list. Shows the View list or the Compose list, as [LocalScheduleListImplementation] provides, with the
 * debug rows [LocalScheduleListDebugDummy] provides.
 *
 * @author Doohyun
 */
@Composable
fun ScheduleListContent(
    scheduleListItemsAdaptation: ScheduleListItemsAdaptation,
    entryAt: Instant,
    multiSelectionEnabled: Boolean,
    triggerAtFormatPatterns: TriggerAtFormatPatterns,
    theme: ScheduleListTheme,
    onSelectionUpdated: (SelectionUpdate) -> Unit,
    onCompletionUpdated: (CompletionUpdate) -> Unit,
    onDeleteRequested: (Delete) -> Unit,
    onItemPositionUpdated: (ItemPositionUpdate) -> Unit,
    onOpenDetailRequested: (OpenDetail) -> Unit,
    onSimpleAdd: (SimpleAdd) -> Unit,
    onSimpleEdit: (SimpleEdit) -> Unit,
    onCompletedSchedulesCleanupRequested: () -> Unit,
    modifier: Modifier = Modifier,
    listBottomScrollPadding: Dp = 0.dp, // A value greater than 0 must be included to become valid.
    toolbarState: ScheduleListToolbarState? = null,
    bottomAppbarState: ScheduleListBottomAppbarState? = null,
) {
    // AndroidFragment requires a FragmentActivity host, which the preview renderer does not provide.
    // An empty placeholder keeps the layout space of the list.
    if (LocalInspectionMode.current) {
        Box(modifier = modifier.fillMaxSize())
        return
    }

    // Insets and paddings are applied once here, outside the implementation branch, so both lists get the same space.
    val layoutDirection = LocalLayoutDirection.current
    val displayCutoutPaddings = WindowInsets.displayCutout.asPaddingValues()
    Box(
        modifier = run {
            var ret = modifier
                .fillMaxSize()
                .padding(
                    start = displayCutoutPaddings.calculateStartPadding(layoutDirection),
                    end = displayCutoutPaddings.calculateEndPadding(layoutDirection),
                )
                .imePadding()
            if (listBottomScrollPadding <= 0.dp) {
                ret = ret.navigationBarsPadding()
            }
            ret
        }
    ) {
        // Debug only: both lists get the same dummy rows. None keeps the same adaptation instance.
        val debugDummy = LocalScheduleListDebugDummy.current
        val adaptation = remember(scheduleListItemsAdaptation, debugDummy) {
            scheduleListItemsAdaptation.withDebugDummy(debugDummy)
        }
        // key() keeps the two implementations apart: switching never keeps any state of the other one.
        val implementation = LocalScheduleListImplementation.current
        key(implementation) {
            when (implementation) {
                ScheduleListImplementation.View -> ScheduleListFragmentContent(
                    scheduleListItemsAdaptation = adaptation,
                    entryAt = entryAt,
                    multiSelectionEnabled = multiSelectionEnabled,
                    triggerAtFormatPatterns = triggerAtFormatPatterns,
                    theme = theme,
                    onSelectionUpdated = onSelectionUpdated,
                    onCompletionUpdated = onCompletionUpdated,
                    onDeleteRequested = onDeleteRequested,
                    onItemPositionUpdated = onItemPositionUpdated,
                    onOpenDetailRequested = onOpenDetailRequested,
                    onSimpleAdd = onSimpleAdd,
                    onSimpleEdit = onSimpleEdit,
                    onCompletedSchedulesCleanupRequested = onCompletedSchedulesCleanupRequested,
                    listBottomScrollPadding = listBottomScrollPadding,
                    toolbarState = toolbarState,
                    bottomAppbarState = bottomAppbarState,
                    modifier = Modifier.fillMaxSize(),
                )

                ScheduleListImplementation.Compose -> ScheduleListLazyContent(
<<<<<<< HEAD
                    scheduleListItemsAdaptation = scheduleListItemsAdaptation,
                    entryAt = entryAt,
                    multiSelectionEnabled = multiSelectionEnabled,
                    triggerAtFormatPatterns = triggerAtFormatPatterns,
||||||| 3dbbbab2
                    scheduleListItemsAdaptation = scheduleListItemsAdaptation,
=======
                    scheduleListItemsAdaptation = adaptation,
>>>>>>> origin/feature/issue967
                    theme = theme,
                    onSelectionUpdated = onSelectionUpdated,
                    onCompletionUpdated = onCompletionUpdated,
                    onCompletedSchedulesCleanupRequested = onCompletedSchedulesCleanupRequested,
                    onItemPositionUpdated = onItemPositionUpdated,
                    onDeleteRequested = onDeleteRequested,
                    onOpenDetailRequested = onOpenDetailRequested,
                    onSimpleAdd = onSimpleAdd,
                    onSimpleEdit = onSimpleEdit,
                    listBottomScrollPadding = listBottomScrollPadding,
                    toolbarState = toolbarState,
                    bottomAppbarState = bottomAppbarState,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun ScheduleListFragmentContent(
    scheduleListItemsAdaptation: ScheduleListItemsAdaptation,
    entryAt: Instant,
    multiSelectionEnabled: Boolean,
    triggerAtFormatPatterns: TriggerAtFormatPatterns,
    theme: ScheduleListTheme,
    onSelectionUpdated: (SelectionUpdate) -> Unit,
    onCompletionUpdated: (CompletionUpdate) -> Unit,
    onDeleteRequested: (Delete) -> Unit,
    onItemPositionUpdated: (ItemPositionUpdate) -> Unit,
    onOpenDetailRequested: (OpenDetail) -> Unit,
    onSimpleAdd: (SimpleAdd) -> Unit,
    onSimpleEdit: (SimpleEdit) -> Unit,
    onCompletedSchedulesCleanupRequested: () -> Unit,
    listBottomScrollPadding: Dp,
    toolbarState: ScheduleListToolbarState?,
    bottomAppbarState: ScheduleListBottomAppbarState?,
    modifier: Modifier = Modifier,
) {
    // Save fragment references in Compose state
    var fragmentRef by remember { mutableStateOf<ScheduleListFragment?>(null) }
    AndroidFragment<ScheduleListFragment>(modifier = modifier) { fragment -> fragmentRef = fragment }

    fragmentRef?.let { fragment ->
        val timeZone = LocalTimeZone.current
        val density = LocalDensity.current
        LaunchedEffect(fragment, scheduleListItemsAdaptation) {
            fragment.onScheduleListItemsAdaptationUpdated(scheduleListItemsAdaptation)
        }
        LaunchedEffect(fragment, entryAt) {
            fragment.onEntryAtUpdated(entryAt)
        }
        LaunchedEffect(fragment, multiSelectionEnabled) {
            fragment.onMultiSelectionEnabledChanged(multiSelectionEnabled)
        }
        LaunchedEffect(fragment, triggerAtFormatPatterns) {
            fragment.onTriggerAtFormatPatternsUpdated(triggerAtFormatPatterns)
        }
        LaunchedEffect(fragment, theme) {
            fragment.onThemeUpdated(theme)
        }
        LaunchedEffect(fragment, timeZone) {
            fragment.onTimeZoneUpdated(timeZone)
        }
        LaunchedEffect(fragment, toolbarState) {
            fragment.onToolbarStateUpdated(toolbarState)
        }
        LaunchedEffect(fragment, bottomAppbarState) {
            fragment.onBottomAppbarStateUpdated(bottomAppbarState)
        }
        LaunchedEffect(fragment, density, listBottomScrollPadding) {
            fragment.onListBottomScrollPaddingUpdated(
                value = listBottomScrollPadding
                    .takeIf { it > 0.dp }
                    ?.let { with(density) { it.toPx().toInt() } }
                    ?: 0
            )
        }
        LaunchedEffect(fragment, onSelectionUpdated) {
            fragment.onSelectionUpdateConsumerChanged(observer = onSelectionUpdated)
        }
        LaunchedEffect(fragment, onCompletionUpdated) {
            fragment.onCompletionUpdateConsumerChanged(consumer = onCompletionUpdated)
        }
        LaunchedEffect(fragment, onDeleteRequested) {
            fragment.onDeleteConsumerChanged(consumer = onDeleteRequested)
        }
        LaunchedEffect(fragment, onItemPositionUpdated) {
            fragment.onItemPositionUpdateConsumerChanged(consumer = onItemPositionUpdated)
        }
        LaunchedEffect(fragment, onOpenDetailRequested) {
            fragment.onOpenDetailConsumerChanged(onOpenDetailRequested)
        }
        LaunchedEffect(fragment, onSimpleAdd) {
            fragment.onSimpleAddConsumerChanged(consumer = onSimpleAdd)
        }
        LaunchedEffect(fragment, onSimpleEdit) {
            fragment.onSimpleEditConsumerChanged(consumer = onSimpleEdit)
        }
        LaunchedEffect(fragment, onCompletedSchedulesCleanupRequested) {
            fragment.onCompletedSchedulesCleanupConsumerChanged(consumer = onCompletedSchedulesCleanupRequested)
        }
    }
}