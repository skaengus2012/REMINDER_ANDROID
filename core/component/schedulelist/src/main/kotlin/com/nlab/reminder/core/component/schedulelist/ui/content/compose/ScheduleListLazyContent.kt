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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailText
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailTexts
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
import com.nlab.reminder.core.component.schedulelist.content.withScheduleListDetailTexts
import com.nlab.reminder.core.component.schedulelist.ui.bottomappbar.ScheduleListBottomAppbarState
import com.nlab.reminder.core.component.schedulelist.ui.content.CompletionUpdate
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItemsAdaptation
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.component.schedulelist.ui.content.TriggerAtFormatPatterns
import com.nlab.reminder.core.component.schedulelist.ui.content.format
import com.nlab.reminder.core.component.schedulelist.ui.content.SelectionUpdate
import com.nlab.reminder.core.component.schedulelist.ui.toolbar.ScheduleListToolbarState
<<<<<<< HEAD
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.data.model.Tag
||||||| 254e86158
=======
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.designsystem.theme.DimenIds
>>>>>>> origin/feature/issue954
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme
import com.nlab.reminder.core.ui.LocalTimeZone
import kotlinx.collections.immutable.PersistentSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Instant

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
    entryAt: Instant,
    multiSelectionEnabled: Boolean,
    triggerAtFormatPatterns: TriggerAtFormatPatterns,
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
    // Until the list shows a synced completion value, rows show the completion of their item, so completed rows never
    // flash unchecked. Asking for a sync is not enough: the value reaches the state through SyncableState's coroutines.
    var completionSynced by remember { mutableStateOf(false) }
    var awaitedCompletionIds by remember { mutableStateOf<PersistentSet<ScheduleId>?>(null) }
    val completionCheckedIds = userInteractionSync.completionCheckedIds.collectAsState()
    val isCompletionChecked: (ScheduleListItem.Content) -> Boolean = remember(completionCheckedIds) {
        { item ->
            if (completionSynced) item.resource.schedule.id in completionCheckedIds.value
            else item.resource.completionChecked
        }
    }
<<<<<<< HEAD
||||||| 254e86158
    // The View adapter keeps one pool and makes a formatter per patterns; both lists release the formatter's identity
    // cache whenever new items are shown, because every list update brings new timing objects.
    val dateTimeFormatPool = remember { DateTimeFormatPool() }
    val timingFormatter = remember(triggerAtFormatPatterns) {
        ScheduleTimingDisplayFormatter(
            triggerAtFormatPatterns = triggerAtFormatPatterns,
            dateTimeFormatPool = dateTimeFormatPool
        )
    }
    val currentTimingFormatter by rememberUpdatedState(timingFormatter)
=======
    // The View adapter keeps one pool and makes a formatter per patterns; both lists release the formatter's identity
    // cache whenever new items are shown, because every list update brings new timing objects.
    val dateTimeFormatPool = remember { DateTimeFormatPool() }
    val timingFormatter = remember(triggerAtFormatPatterns) {
        ScheduleTimingDisplayFormatter(
            triggerAtFormatPatterns = triggerAtFormatPatterns,
            dateTimeFormatPool = dateTimeFormatPool
        )
    }
    val currentTimingFormatter by rememberUpdatedState(timingFormatter)
    // Read once for the whole list, not in every row that scrolls in.
    val context = LocalContext.current
    val timeZone = LocalTimeZone.current
    val timingTextOf: (ScheduleTiming?, Boolean) -> String = remember(timingFormatter, context, timeZone, entryAt) {
        { timing, completed ->
            timingFormatter.format(
                context = context,
                scheduleTiming = timing,
                timeZone = timeZone,
                entryAt = entryAt,
                completed = completed
            ).toString()
        }
    }
    val contentRowResources = rememberScheduleListContentRowResources()
>>>>>>> origin/feature/issue954
    val titleStyle = PlaneatTheme.typography.bodyLarge
    val textMeasurer = rememberTextMeasurer(cacheSize = 0)
    // Detail texts are built off the main thread together with each display (#964).
    val detailEnvironment = rememberScheduleListDetailEnvironment(entryAt, triggerAtFormatPatterns, textMeasurer)
    val currentDetailEnvironment by rememberUpdatedState(detailEnvironment)
    var detailTexts by remember { mutableStateOf(ScheduleListDetailTexts.Empty) }
    // A row whose text is missing builds it at once with this factory, which only the main thread uses.
    val mainThreadDetailTextFactory = remember { ScheduleListDetailTextFactory() }
    val buildDetailTextNow: (ScheduleTiming?, List<Tag>) -> ScheduleListDetailText = remember {
        { timing, tags -> mainThreadDetailTextFactory.build(timing, tags, currentDetailEnvironment) }
    }
    // One line of title text, with Hangul and Latin so that fallback line spacing is included.
    val titleFirstLineHeight = remember(textMeasurer, titleStyle) {
        textMeasurer.measure(text = "가A", style = titleStyle, maxLines = 1).size.height
    }

    val currentAdaptation by rememberUpdatedState(scheduleListItemsAdaptation)
    val currentOnSelectionUpdated by rememberUpdatedState(onSelectionUpdated)
    val currentOnCompletionUpdated by rememberUpdatedState(onCompletionUpdated)

    LaunchedEffect(listState, lifecycle) {
        // Owned by this pipeline, which builds one text at a time on the background dispatcher.
        val detailTextFactory = ScheduleListDetailTextFactory()
        snapshotFlow { currentAdaptation }
            .toScheduleListDisplays(isShown = { display is ScheduleListDisplay.Shown })
            .withScheduleListDetailTexts(
                environments = snapshotFlow { currentDetailEnvironment },
                build = detailTextFactory::build,
                // A collection starts again after the background, and then builds only what changed since.
                initialDetailTexts = { detailTexts }
            )
            // The duplicate check compares every row and the texts are formatted, so both run off the main thread.
            .flowOn(Dispatchers.Default)
            .flowWithLifecycle(lifecycle)
            .collect { (newDisplay, newDetailTexts) ->
                // Written with the display, so new rows and their texts are shown in the same frame.
                detailTexts = newDetailTexts
                // TODO #956: wait for a running drag to end before the items change, as the View list does.
<<<<<<< HEAD
                // The same rows again (a replay seen again after returning from the background) need no restore.
                val isSameItems = (display as? ScheduleListDisplay.Shown)?.items ===
                    (newDisplay as? ScheduleListDisplay.Shown)?.items
                if (newDisplay is ScheduleListDisplay.Shown && newDisplay.restoreScrollPosition && !isSameItems) {
||||||| 254e86158
                // The same rows again (a replay seen again after returning from the background) need no restore.
                val isSameItems = (display as? ScheduleListDisplay.Shown)?.items ===
                    (newDisplay as? ScheduleListDisplay.Shown)?.items
                if (newDisplay is ScheduleListDisplay.Shown && !isSameItems) {
                    currentTimingFormatter.releaseCache()
                }
                if (newDisplay is ScheduleListDisplay.Shown && newDisplay.restoreScrollPosition && !isSameItems) {
=======
                // The same display collected again (after returning from the background) needs no restore. A new
                // replay usually brings the same items instance, so the stamp tells the two apart.
                val previous = display as? ScheduleListDisplay.Shown
                val isSameDisplay = newDisplay is ScheduleListDisplay.Shown &&
                    previous != null &&
                    previous.items === newDisplay.items &&
                    previous.replayStamp == newDisplay.replayStamp
                if (newDisplay is ScheduleListDisplay.Shown && !isSameDisplay) {
                    currentTimingFormatter.releaseCache()
                }
                if (newDisplay is ScheduleListDisplay.Shown && newDisplay.restoreScrollPosition && !isSameDisplay) {
>>>>>>> origin/feature/issue954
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
                        if (completionSynced.not()) awaitedCompletionIds = interaction.completionCheckedIds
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
    LaunchedEffect(completionCheckedIds) {
        snapshotFlow { awaitedCompletionIds.let { awaited -> awaited != null && awaited == completionCheckedIds.value } }
            .first { shown -> shown }
        completionSynced = true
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
<<<<<<< HEAD
        // Read here, so that each row gets only its own text and rows whose text did not change are skipped.
        val currentDetailTexts = detailTexts
        val keys = remember(items) { scheduleListItemKeys(items) }
||||||| 254e86158
        val keys = remember(items) { scheduleListItemKeys(items) }
=======
        val keys = currentDisplay.keys
>>>>>>> origin/feature/issue954
        val scrollbarAlpha = rememberScrollbarAlpha(listState)
        val scrollbarColor = PlaneatTheme.colors.bgLine1
        // Read once here and passed to the rows, so a row composed while scrolling does not read it again.
        val horizontalPadding = dimensionResource(DimenIds.horizontal_padding_medium)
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
                val item = items[index]
                ScheduleListLazyItem(
                    item = item,
                    theme = theme,
                    horizontalPadding = horizontalPadding,
                    selectionMode = multiSelectionEnabled,
                    isCompletionChecked = isCompletionChecked,
<<<<<<< HEAD
                    detailText = (item as? ScheduleListItem.Content)?.resource?.schedule?.let { schedule ->
                        currentDetailTexts.find(schedule.id, schedule.timing, schedule.tags)
                    },
                    buildDetailTextNow = buildDetailTextNow,
||||||| 254e86158
                    timingFormatter = timingFormatter,
                    entryAt = entryAt,
=======
                    timingTextOf = timingTextOf,
>>>>>>> origin/feature/issue954
                    titleFirstLineHeight = titleFirstLineHeight,
                    contentRowResources = contentRowResources,
                    onCompletedSchedulesCleanupRequested = onCompletedSchedulesCleanupRequested,
                    modifier = Modifier.animateItem()
                )
            }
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
