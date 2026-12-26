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

package com.nlab.reminder.core.component.schedulelist.ui.content.compose

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
<<<<<<< HEAD
import androidx.compose.ui.draw.clipToBounds
||||||| fe7a325e
=======
import androidx.compose.ui.platform.testTag
>>>>>>> origin/feature/issue953
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDisplay
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListUserInteractionSync
import com.nlab.reminder.core.component.schedulelist.content.accelerateDecelerateEasing
import com.nlab.reminder.core.component.schedulelist.content.driveScheduleListBottomAppbarAlpha
import com.nlab.reminder.core.component.schedulelist.content.scheduleListBottomAppbarTargetAlpha
import com.nlab.reminder.core.component.schedulelist.content.scheduleListItemContentType
import com.nlab.reminder.core.component.schedulelist.content.scheduleListToolbarBackgroundAlpha
import com.nlab.reminder.core.component.schedulelist.content.scheduleListToolbarTitleVisible
import com.nlab.reminder.core.component.schedulelist.content.scheduleListUserInteractionOf
import com.nlab.reminder.core.component.schedulelist.content.toScheduleListDisplays
import com.nlab.reminder.core.component.schedulelist.ui.bottomappbar.ScheduleListBottomAppbarState
import com.nlab.reminder.core.component.schedulelist.ui.content.CompletionUpdate
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItemsAdaptation
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.component.schedulelist.ui.content.SelectionUpdate
import com.nlab.reminder.core.component.schedulelist.ui.toolbar.ScheduleListToolbarState
import com.nlab.reminder.core.designsystem.theme.DimenIds
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The Compose schedule list (#932), shown instead of the View list when `LocalScheduleListImplementation` provides
 * `Compose`. Insets and paddings are applied by the caller.
 *
 * Item-local state: `LazyColumn` keeps saveable state per key, so `rememberSaveable` inside a row comes back after
 * scrolling away and after a rotation, and `remember` does not. The table in `docs/spec/issue953/plan.md` (D9) says
 * which one each kind of row state uses.
 *
 * @author Thalys
 */
@Composable
internal fun ScheduleListLazyContent(
    scheduleListItemsAdaptation: ScheduleListItemsAdaptation,
    theme: ScheduleListTheme,
    onSelectionUpdated: (SelectionUpdate) -> Unit,
    onCompletionUpdated: (CompletionUpdate) -> Unit,
    onCompletedSchedulesCleanupRequested: () -> Unit,
    listBottomScrollPadding: Dp,
    toolbarState: ScheduleListToolbarState?,
    bottomAppbarState: ScheduleListBottomAppbarState?,
    modifier: Modifier = Modifier,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Kept above the hidden branch: measuring a LazyColumn with no items would reset a restored position to 0, so the
    // list is composed only once there are items, and this state brings back the position saved before a rotation.
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val userInteractionSync = remember(coroutineScope) { ScheduleListUserInteractionSync(scope = coroutineScope) }
    var display by remember { mutableStateOf<ScheduleListDisplay>(ScheduleListDisplay.Hidden) }

    val currentAdaptation by rememberUpdatedState(scheduleListItemsAdaptation)
    val currentOnSelectionUpdated by rememberUpdatedState(onSelectionUpdated)
    val currentOnCompletionUpdated by rememberUpdatedState(onCompletionUpdated)

    LaunchedEffect(listState, lifecycle) {
        snapshotFlow { currentAdaptation }
            .toScheduleListDisplays(isShown = { display is ScheduleListDisplay.Shown })
            // The duplicate check compares every row, so it runs off the main thread, as in the View list.
            .flowOn(Dispatchers.Default)
            .flowWithLifecycle(lifecycle)
            .collect { newDisplay ->
                // TODO #956: wait for a running drag to end before the items change, as the View list does.
                // The same display collected again (after returning from the background) needs no restore. A new
                // replay usually brings the same items instance, so the stamp tells the two apart.
                val previous = display as? ScheduleListDisplay.Shown
                val isSameDisplay = newDisplay is ScheduleListDisplay.Shown &&
                    previous != null &&
                    previous.items === newDisplay.items &&
                    previous.replayStamp == newDisplay.replayStamp
                if (newDisplay is ScheduleListDisplay.Shown && newDisplay.restoreScrollPosition && !isSameDisplay) {
                    val index = listState.firstVisibleItemIndex
                    val offset = listState.firstVisibleItemScrollOffset
                    display = newDisplay
                    // Applied in the same frame as the new items, so the list neither jumps nor starts a scroll.
                    listState.requestScrollToItem(
                        index = index.coerceAtMost(maxOf(0, newDisplay.items.lastIndex)),
                        scrollOffset = offset
                    )
                } else {
                    display = newDisplay
                }
            }
    }

    // One effect for the sync and both forwarders: they share the same keys and start once. The callbacks come
    // through rememberUpdatedState, so a new lambda from the caller never restarts a forwarder.
    LaunchedEffect(userInteractionSync, lifecycle) {
        launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                snapshotFlow { currentAdaptation }
                    .filterIsInstance<ScheduleListItemsAdaptation.Exist>()
                    .map { adaptation -> scheduleListUserInteractionOf(adaptation.items) }
                    .flowOn(Dispatchers.Default)
                    .collect { interaction ->
                        userInteractionSync.syncCompletionChecked(interaction.completionCheckedIds)
                        userInteractionSync.syncSelected(interaction.selectedIds)
                    }
            }
        }
        launch {
            // snapshotFlow emits the current consumer as soon as it is collected, without suspending first, as
            // forwardCompletionUpdates requires.
            userInteractionSync.forwardCompletionUpdates(consumers = snapshotFlow { currentOnCompletionUpdated })
        }
        launch {
            userInteractionSync.forwardSelectionUpdates(
                started = lifecycle.currentStateFlow.map { it.isAtLeast(Lifecycle.State.STARTED) },
                consumers = snapshotFlow { currentOnSelectionUpdated }
            )
        }
    }

    if (toolbarState != null) {
        LaunchedEffect(toolbarState, listState, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    snapshotFlow {
                        val shown = display as? ScheduleListDisplay.Shown
                        if (shown == null) null
                        else scheduleListToolbarTitleVisible(
                            itemCount = shown.items.size,
                            firstVisibleIndex = listState.firstVisibleItemIndex
                        )
                    }.filterNotNull().collect { toolbarState.titleVisible = it }
                }
                snapshotFlow {
                    if (display !is ScheduleListDisplay.Shown) null
                    else listState.toolbarBackgroundAlpha()
                }.filterNotNull().collect { toolbarState.backgroundAlpha = it }
            }
        }
    }

    if (bottomAppbarState != null) {
        LaunchedEffect(bottomAppbarState, listState, lifecycle) {
            // Restarted on every STARTED, so the first value after returning snaps, as in the View list.
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                driveScheduleListBottomAppbarAlpha(
                    targets = snapshotFlow {
                        val layoutInfo = listState.layoutInfo
                        scheduleListBottomAppbarTargetAlpha(
                            display = display,
                            viewportHeight = layoutInfo.viewportSize.height,
                            visibleItemCount = layoutInfo.visibleItemsInfo.size,
                            canScrollForward = listState.canScrollForward
                        )
                    },
                    currentAlpha = { bottomAppbarState.backgroundAlpha },
                    setAlpha = { bottomAppbarState.backgroundAlpha = it },
                    animateAlpha = { from, to, onValue ->
                        animate(
                            initialValue = from,
                            targetValue = to,
                            animationSpec = tween(
                                durationMillis = BOTTOM_APPBAR_ALPHA_DURATION_MILLIS,
                                easing = AccelerateDecelerateEasing
                            )
                        ) { value, _ -> onValue(value) }
                    }
                )
            }
        }
    }

    val currentDisplay = display
    if (currentDisplay is ScheduleListDisplay.Shown) {
        val items = currentDisplay.items
        val keys = currentDisplay.keys
        val scrollbarAlpha = rememberScrollbarAlpha(listState)
        val scrollbarColor = PlaneatTheme.colors.bgLine1
        // Read once here and passed to the rows, so a row composed while scrolling does not read it again.
        val horizontalPadding = dimensionResource(DimenIds.horizontal_padding_medium)
<<<<<<< HEAD
        // Shared with the sticky header, which scrolls the list when a drag starts on it.
        val overscrollEffect = rememberOverscrollEffect()
        // Clipped, so a header pushed up by the next one is cut at the top of the list, as the View container does.
        Box(modifier = modifier.clipToBounds()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .drawVerticalScrollbar(
                        state = listState,
                        alpha = scrollbarAlpha,
                        color = scrollbarColor,
                        bottomContentPadding = listBottomScrollPadding
                    ),
                state = listState,
                contentPadding = PaddingValues(bottom = listBottomScrollPadding),
                overscrollEffect = overscrollEffect,
            ) {
                items(
                    count = items.size,
                    key = { index -> keys[index] },
                    contentType = { index -> scheduleListItemContentType(items[index]) }
                ) { index ->
                    ScheduleListLazyItem(
                        item = items[index],
                        theme = theme,
                        horizontalPadding = horizontalPadding,
                        onCompletedSchedulesCleanupRequested = onCompletedSchedulesCleanupRequested,
                        modifier = Modifier.animateItem()
                    )
                }
||||||| fe7a325e
        LazyColumn(
            modifier = modifier.drawVerticalScrollbar(
                state = listState,
                alpha = scrollbarAlpha,
                color = scrollbarColor,
                bottomContentPadding = listBottomScrollPadding
            ),
            state = listState,
            contentPadding = PaddingValues(bottom = listBottomScrollPadding),
        ) {
            items(
                count = items.size,
                key = { index -> keys[index] },
                contentType = { index -> scheduleListItemContentType(items[index]) }
            ) { index ->
                ScheduleListLazyItem(
                    item = items[index],
                    theme = theme,
                    horizontalPadding = horizontalPadding,
                    onCompletedSchedulesCleanupRequested = onCompletedSchedulesCleanupRequested,
                    modifier = Modifier.animateItem()
                )
=======
        LazyColumn(
            modifier = modifier
                .testTag("recyclerview_schedule")
                .drawVerticalScrollbar(
                    state = listState,
                    alpha = scrollbarAlpha,
                    color = scrollbarColor,
                    bottomContentPadding = listBottomScrollPadding
                ),
            state = listState,
            contentPadding = PaddingValues(bottom = listBottomScrollPadding),
        ) {
            items(
                count = items.size,
                key = { index -> keys[index] },
                contentType = { index -> scheduleListItemContentType(items[index]) }
            ) { index ->
                ScheduleListLazyItem(
                    item = items[index],
                    theme = theme,
                    horizontalPadding = horizontalPadding,
                    onCompletedSchedulesCleanupRequested = onCompletedSchedulesCleanupRequested,
                    modifier = Modifier.animateItem()
                )
>>>>>>> origin/feature/issue953
            }
            // Drawn above the list and its scrollbar, as the View list's sticky header container.
            ScheduleListStickyHeaderOverlay(
                items = items,
                listState = listState,
                overscrollEffect = overscrollEffect,
                horizontalPadding = horizontalPadding
            )
        }
    }
}

private fun LazyListState.toolbarBackgroundAlpha(): Float? {
    val firstVisibleIndex = firstVisibleItemIndex
    val visibleItems = layoutInfo.visibleItemsInfo
    var firstVisibleSize = 0
    // An index loop, because this runs on every scrolled frame and an iterator would be allocated each time.
    for (i in visibleItems.indices) {
        val item = visibleItems[i]
        if (item.index == firstVisibleIndex) {
            firstVisibleSize = item.size
            break
        }
    }
    return scheduleListToolbarBackgroundAlpha(
        firstVisibleIndex = firstVisibleIndex,
        firstVisibleOffset = firstVisibleItemScrollOffset,
        firstVisibleSize = firstVisibleSize
    )
}

private const val BOTTOM_APPBAR_ALPHA_DURATION_MILLIS = 300

private val AccelerateDecelerateEasing = Easing { fraction -> accelerateDecelerateEasing(fraction) }
