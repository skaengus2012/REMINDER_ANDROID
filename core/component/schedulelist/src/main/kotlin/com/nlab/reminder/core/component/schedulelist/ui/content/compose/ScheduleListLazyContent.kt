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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.currentStateAsState
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListContentConditions
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListContentSelectionTransition
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentSelectionTransitionOf
import com.nlab.reminder.core.component.schedulelist.content.scheduleListCanStartLongPressDrag
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentSelectionFraction
import com.nlab.reminder.core.component.schedulelist.ui.content.ItemPositionUpdate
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDisplay
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListLinkThumbnailHeights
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
import com.nlab.reminder.core.component.schedulelist.ui.content.DateTimeFormatPool
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItemsAdaptation
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleTimingDisplayFormatter
import com.nlab.reminder.core.component.schedulelist.ui.content.TriggerAtFormatPatterns
import com.nlab.reminder.core.component.schedulelist.ui.content.format
import com.nlab.reminder.core.component.schedulelist.ui.content.SelectionUpdate
import com.nlab.reminder.core.component.schedulelist.ui.toolbar.ScheduleListToolbarState
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.designsystem.theme.DimenIds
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
    onItemPositionUpdated: (ItemPositionUpdate) -> Unit,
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
    // The same for selection (#955): until the list shows a synced selection, rows show the selection of their item.
    // A press can change the selection before the awaited value shows, so any non-empty selection counts as shown too.
    var selectionSynced by remember { mutableStateOf(false) }
    var awaitedSelectedIds by remember { mutableStateOf<PersistentSet<ScheduleId>?>(null) }
    val selectedIds = userInteractionSync.selectedIds.collectAsState()
    val isSelected: (ScheduleListItem.Content) -> Boolean = remember(selectedIds) {
        { item ->
            if (selectionSynced) item.resource.schedule.id in selectedIds.value
            else item.resource.selected
        }
    }
    // A touch press on a selection button flips that plan (#955; #959 replaces this with drag-to-select). Not while the
    // list scrolls: the View's RecyclerView takes a down that stops a fling, so it never reached the button.
    val onSelectionPress: (ScheduleListItem.Content) -> Unit = remember(userInteractionSync, listState) {
        { item ->
            if (listState.isScrollInProgress.not()) {
                userInteractionSync.toggleSelected(item.resource.schedule.id)
            }
        }
    }
    // TalkBack's double tap is no touch, so the fling rule does not apply: it always flips.
    val onSelectionClick: (ScheduleListItem.Content) -> Unit = remember(userInteractionSync) {
        { item -> userInteractionSync.toggleSelected(item.resource.schedule.id) }
    }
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
    // Not saveable: a recreated list measures the thumbnails again, as the View's new ViewHolders do (#966).
    val linkThumbnailHeights = remember { ScheduleListLinkThumbnailHeights<ScheduleId>() }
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
    val titleStyle = PlaneatTheme.typography.bodyLarge
    val textMeasurer = rememberTextMeasurer(cacheSize = 0)
    // One line of title text, with Hangul and Latin so that fallback line spacing is included.
    val titleFirstLineHeight = remember(textMeasurer, titleStyle) {
        textMeasurer.measure(text = "가A", style = titleStyle, maxLines = 1).size.height
    }

    val currentAdaptation by rememberUpdatedState(scheduleListItemsAdaptation)
    val currentOnSelectionUpdated by rememberUpdatedState(onSelectionUpdated)
    val currentOnCompletionUpdated by rememberUpdatedState(onCompletionUpdated)
    val currentOnItemPositionUpdated by rememberUpdatedState(onItemPositionUpdated)

    val dragController = remember(listState, coroutineScope) {
        ScheduleListDragController(
            listState = listState,
            scope = coroutineScope,
            onShow = { previous, newDisplay ->
                // The same display collected again (after returning from the background) needs no restore. A new
                // replay usually brings the same items instance, so the stamp tells the two apart.
                val previousShown = previous as? ScheduleListDisplay.Shown
                val isSameDisplay = newDisplay is ScheduleListDisplay.Shown &&
                    previousShown != null &&
                    previousShown.items === newDisplay.items &&
                    previousShown.replayStamp == newDisplay.replayStamp
                if (newDisplay is ScheduleListDisplay.Shown && !isSameDisplay) {
                    currentTimingFormatter.releaseCache()
                    // Only for a list from outside: a drag move reorders the same ids and never comes here.
                    linkThumbnailHeights.retain(
                        keys = newDisplay.items.mapNotNullTo(HashSet()) { item ->
                            (item as? ScheduleListItem.Content)?.resource?.schedule?.id
                        }
                    )
                }
                if (newDisplay is ScheduleListDisplay.Shown && newDisplay.restoreScrollPosition && !isSameDisplay) {
                    // Applied in the same frame as the new items, so the list neither jumps nor starts a scroll.
                    listState.requestScrollToItem(
                        index = listState.firstVisibleItemIndex.coerceAtMost(maxOf(0, newDisplay.items.lastIndex)),
                        scrollOffset = listState.firstVisibleItemScrollOffset
                    )
                }
            },
            onPositionUpdated = { update -> currentOnItemPositionUpdated(update) }
        )
    }
    DisposableEffect(dragController) {
        onDispose { dragController.dispose() }
    }

    LaunchedEffect(dragController, lifecycle) {
        snapshotFlow { currentAdaptation }
            .toScheduleListDisplays(isShown = { dragController.reorder.display is ScheduleListDisplay.Shown })
            // The duplicate check compares every row, so it runs off the main thread, as in the View list.
            .flowOn(Dispatchers.Default)
            .flowWithLifecycle(lifecycle)
            // During a drag a new list ends the drag and waits for the drop (the View list's stopDragging); of the
            // lists that arrive meanwhile only the latest is shown.
            .collect(dragController::offer)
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
                        if (selectionSynced.not()) awaitedSelectedIds = interaction.selectedIds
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
    LaunchedEffect(selectedIds) {
        snapshotFlow {
            val awaited = awaitedSelectedIds
            val shown = selectedIds.value
            awaited != null && (awaited == shown || shown.isNotEmpty())
        }.first { shown -> shown }
        selectionSynced = true
    }

    if (toolbarState != null) {
        LaunchedEffect(toolbarState, listState, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    snapshotFlow {
                        val shown = dragController.reorder.display as? ScheduleListDisplay.Shown
                        if (shown == null) null
                        else scheduleListToolbarTitleVisible(
                            itemCount = shown.items.size,
                            firstVisibleIndex = listState.firstVisibleItemIndex
                        )
                    }.filterNotNull().collect { toolbarState.titleVisible = it }
                }
                snapshotFlow {
                    if (dragController.reorder.display !is ScheduleListDisplay.Shown) null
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
                            display = dragController.reorder.display,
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

    val currentDisplay = dragController.reorder.display
    if (currentDisplay is ScheduleListDisplay.Shown) {
        val items = currentDisplay.items
        val keys = currentDisplay.keys
        val scrollbarAlpha = rememberScrollbarAlpha(listState)
        val scrollbarColor = PlaneatTheme.colors.bgLine1
        // Read once here and passed to the rows, so a row composed while scrolling does not read it again.
        val horizontalPadding = dimensionResource(DimenIds.horizontal_padding_medium)
        val haptic = LocalHapticFeedback.current
        val listLifecycleState by lifecycle.currentStateAsState()
        // The gesture is not restarted on recomposition, so it reads these through State.
        val currentMultiSelectionEnabled by rememberUpdatedState(multiSelectionEnabled)
        val currentItems by rememberUpdatedState(items)
        val currentKeys by rememberUpdatedState(keys)
        // Derived, so a move (a new order) does not recompose every row; only the start and the end of a drag do.
        val listDragging by remember { derivedStateOf { dragController.reorder.isIdle.not() } }
        // The selection fraction of the dragged row (#957), so the mirror follows its transition (D26). Set while the
        // row is dragged and composed (it is pinned), cleared when it leaves.
        val draggedSelectionFraction = remember { mutableStateOf<State<Float>?>(null) }
        val mirrorSelectionFraction: () -> Float = remember {
            {
                draggedSelectionFraction.value?.value
                    ?: scheduleListContentSelectionFraction(currentMultiSelectionEnabled)
            }
        }
        val itemContent: @Composable (
            item: ScheduleListItem,
            rowDragging: Boolean,
            isMirror: Boolean,
            selectionFraction: () -> Float,
            Modifier,
        ) -> Unit =
            { item, rowDragging, isMirror, selectionFraction, itemModifier ->
                ScheduleListLazyItem(
                    item = item,
                    theme = theme,
                    horizontalPadding = horizontalPadding,
                    selectionMode = multiSelectionEnabled,
                    isCompletionChecked = isCompletionChecked,
                    isSelected = isSelected,
                    onSelectionPress = onSelectionPress,
                    selectionFraction = selectionFraction,
                    onSelectionClick = onSelectionClick,
                    linkThumbnailHeights = linkThumbnailHeights,
                    timingTextOf = timingTextOf,
                    titleFirstLineHeight = titleFirstLineHeight,
                    rowDragging = rowDragging,
                    listDragging = listDragging,
                    isMirror = isMirror,
                    contentRowResources = contentRowResources,
                    onCompletedSchedulesCleanupRequested = onCompletedSchedulesCleanupRequested,
                    modifier = itemModifier
                )
            }

        if (dragController.reorder.isDragging) {
            LaunchedEffect(dragController) {
                // After each measure, so a move is checked again once the last one is laid out. Finger moves are
                // checked by the gesture itself.
                snapshotFlow { listState.layoutInfo }
                    .collect { dragController.moveIfNeeded() }
            }
        }

        ScheduleListDragLayer(
            dragController = dragController,
            visible = listLifecycleState.isAtLeast(Lifecycle.State.STARTED),
            mirrorContent = { draggedKey ->
                val index = keys.indexOf(draggedKey)
                val item = items.getOrNull(index)
                if (item != null) itemContent(item, true, true, mirrorSelectionFraction, Modifier)
            }
        ) {
            LazyColumn(
                modifier = modifier
                    .testTag("recyclerview_schedule")
                    .onPlaced { dragController.listCoordinates = it }
                    .scheduleListLongPressDrag(
                        controller = { dragController },
                        canStart = { key ->
                            scheduleListCanStartLongPressDrag(
                                item = currentItems.getOrNull(currentKeys.indexOf(key)),
                                reorderIdle = dragController.reorder.isIdle,
                                // TODO #960: listSwiping. TODO #961: the row's range selections, detail focus (#962).
                                conditions = ScheduleListContentConditions(selectionMode = currentMultiSelectionEnabled)
                            )
                        },
                        onStarted = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                    )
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
                    val key = keys[index]
                    val item = items[index]
                    val isDragged by remember(key) { derivedStateOf { dragController.reorder.draggedKey == key } }
                    val selectionFractionState = if (item is ScheduleListItem.Content) {
                        rememberSelectionFraction(
                            selectionMode = multiSelectionEnabled,
                            // The dragged row counts as shown even off screen, since the mirror shows it.
                            rowShown = { isDragged || listState.layoutInfo.visibleItemsInfo.any { it.key == key } }
                        )
                    } else {
                        null
                    }
                    val selectionFraction: () -> Float = remember(selectionFractionState) {
                        { selectionFractionState?.value ?: 0f }
                    }
                    if (isDragged) {
                        // Keeps the dragged row composed when it scrolls away (#958 auto scroll, #961 edit state).
                        val pinnableContainer = LocalPinnableContainer.current
                        DisposableEffect(pinnableContainer) {
                            val handle = pinnableContainer?.pin()
                            onDispose { handle?.release() }
                        }
                        DisposableEffect(selectionFractionState) {
                            draggedSelectionFraction.value = selectionFractionState
                            onDispose {
                                if (draggedSelectionFraction.value === selectionFractionState) {
                                    draggedSelectionFraction.value = null
                                }
                            }
                        }
                    }
                    itemContent(
                        item,
                        isDragged,
                        false,
                        selectionFraction,
                        if (isDragged) {
                            Modifier
                                .zIndex(1f)
                                .animateItem(placementSpec = null)
                                .scheduleListDraggedRow(
                                    dragController = dragController,
                                    hidden = dragController.mirrorShown
                                )
                        } else {
                            Modifier.animateItem()
                        }
                    )
                }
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

/**
 * The selection fraction of one Content row (#957), as the View's per ViewHolder animator. It starts at its target, so
 * a row composed for the first time (scrolled in, recreated) shows the final state; a change before the row's
 * composition is first applied (a paused prefetch) also takes the target at once. On a later change a row shown in the
 * list animates from its current value, also in the middle of a transition, and a composed row that is not shown
 * (prefetched) takes the target at once, as a ViewHolder that is not attached
 * ([scheduleListContentSelectionTransitionOf]). The state is read only in layout and drawing.
 */
@Composable
private fun rememberSelectionFraction(selectionMode: Boolean, rowShown: () -> Boolean): State<Float> {
    val target = scheduleListContentSelectionFraction(selectionMode)
    val fraction = remember { Animatable(target) }
    val currentRowShown by rememberUpdatedState(rowShown)
    val runs = remember { EffectRuns() }
    LaunchedEffect(fraction, target) {
        val firstRun = runs.started.not()
        runs.started = true
        val transition = scheduleListContentSelectionTransitionOf(
            firstRun = firstRun,
            rowShown = { currentRowShown() },
            value = fraction.value,
            target = target
        )
        when (transition) {
            ScheduleListContentSelectionTransition.Animate -> fraction.animateTo(target, SelectionTransitionSpec)
            ScheduleListContentSelectionTransition.Snap -> fraction.snapTo(target)
            ScheduleListContentSelectionTransition.None -> Unit
        }
    }
    return fraction.asState()
}

/** Whether a row's selection effect has run once, kept across its restarts; read and written in the effect only. */
private class EffectRuns {
    var started: Boolean = false
}

private const val BOTTOM_APPBAR_ALPHA_DURATION_MILLIS = 300

private const val SELECTION_TRANSITION_DURATION_MILLIS = 250

/** The View's `ContentSelectionAnimDelegate`: 250 ms with FastOutSlowIn, the cubic (0.4, 0, 0.2, 1) (#957). */
private val SelectionTransitionSpec: AnimationSpec<Float> = tween(
    durationMillis = SELECTION_TRANSITION_DURATION_MILLIS,
    easing = FastOutSlowInEasing
)

private val AccelerateDecelerateEasing = Easing { fraction -> accelerateDecelerateEasing(fraction) }
