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

<<<<<<< HEAD
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
||||||| 0976daf6
=======
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
>>>>>>> origin/feature/issue957
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.currentStateAsState
import com.nlab.reminder.core.android.view.inputmethod.hideSoftInputFromWindow
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListContentConditions
<<<<<<< HEAD
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListEditRules
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDetailScrolledAway
import com.nlab.reminder.core.component.schedulelist.content.scheduleListFocusScrollRect
import com.nlab.reminder.core.component.schedulelist.content.scheduleListUserScrollingOf
import com.nlab.reminder.core.component.schedulelist.content.scheduleListKeyboardHideStepOf
import com.nlab.reminder.core.component.schedulelist.content.scheduleListLongPressConditionsOf
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDragSelectRows
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListEditController
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListFormEdit
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListFocusScrollInput
import com.nlab.reminder.core.component.schedulelist.content.scheduleListFocusScrollNeeded
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListRowEdit
import com.nlab.reminder.core.component.schedulelist.content.scheduleListCanStartDragSelect
import com.nlab.reminder.core.component.schedulelist.content.scheduleListCanStartHandleDrag
||||||| 0976daf6
=======
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListContentSelectionTransition
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentSelectionTransitionOf
>>>>>>> origin/feature/issue957
import com.nlab.reminder.core.component.schedulelist.content.scheduleListCanStartLongPressDrag
<<<<<<< HEAD
import com.nlab.reminder.core.component.schedulelist.content.scheduleListDragScaleNeeded
||||||| 0976daf6
=======
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentSelectionFraction
>>>>>>> origin/feature/issue957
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailText
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDetailTexts
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListDisplay
<<<<<<< HEAD
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListSwipeController
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListThrottleGate
||||||| 0976daf6
=======
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListLinkThumbnailHeights
>>>>>>> origin/feature/issue957
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListUserInteractionSync
import com.nlab.reminder.core.component.schedulelist.content.accelerateDecelerateEasing
import com.nlab.reminder.core.component.schedulelist.content.driveScheduleListBottomAppbarAlpha
import com.nlab.reminder.core.component.schedulelist.content.scheduleListBottomAppbarTargetAlpha
import com.nlab.reminder.core.component.schedulelist.content.scheduleListCanStartSwipe
import com.nlab.reminder.core.component.schedulelist.content.scheduleListContentCompletionPending
import com.nlab.reminder.core.component.schedulelist.content.scheduleListItemContentType
import com.nlab.reminder.core.component.schedulelist.content.scheduleListSwipeDeleteRunning
import com.nlab.reminder.core.component.schedulelist.content.scheduleListSwipeKeysToReset
import com.nlab.reminder.core.component.schedulelist.content.scheduleListToolbarBackgroundAlpha
import com.nlab.reminder.core.component.schedulelist.content.scheduleListToolbarTitleVisible
import com.nlab.reminder.core.component.schedulelist.content.scheduleListUserInteractionOf
import com.nlab.reminder.core.component.schedulelist.content.toScheduleListDisplays
import com.nlab.reminder.core.component.schedulelist.content.toggleScheduleListCompletion
import com.nlab.reminder.core.component.schedulelist.content.withScheduleListDetailTexts
import com.nlab.reminder.core.component.schedulelist.ui.bottomappbar.ScheduleListBottomAppbarState
import com.nlab.reminder.core.component.schedulelist.ui.content.CompletionUpdate
import com.nlab.reminder.core.component.schedulelist.ui.content.Delete
import com.nlab.reminder.core.component.schedulelist.ui.content.OpenDetail
import com.nlab.reminder.core.component.schedulelist.ui.content.OpenDetailFrom
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItemsAdaptation
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListTheme
import com.nlab.reminder.core.component.schedulelist.ui.content.TriggerAtFormatPatterns
import com.nlab.reminder.core.component.schedulelist.ui.content.SelectionUpdate
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleAdd
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleEdit
import com.nlab.reminder.core.component.schedulelist.ui.toolbar.ScheduleListToolbarState
import com.nlab.reminder.core.data.model.ScheduleId
import com.nlab.reminder.core.data.model.ScheduleTiming
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.designsystem.theme.DimenIds
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme
import kotlinx.collections.immutable.PersistentSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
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
@OptIn(ExperimentalLayoutApi::class)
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
    onDeleteRequested: (Delete) -> Unit,
    onOpenDetailRequested: (OpenDetail) -> Unit,
    onSimpleAdd: (SimpleAdd) -> Unit,
    onSimpleEdit: (SimpleEdit) -> Unit,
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
    // TalkBack's click on a selection button flips that plan (#955); a touch starts drag-to-select instead (#959), which
    // flips the start plan first. A double tap is no touch, so the fling rule does not apply: it always flips.
    val onSelectionClick: (ScheduleListItem.Content) -> Unit = remember(userInteractionSync) {
        { item -> userInteractionSync.toggleSelected(item.resource.schedule.id) }
    }
<<<<<<< HEAD
||||||| 0976daf6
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
>>>>>>> origin/feature/issue957
    val contentRowResources = rememberScheduleListContentRowResources()
    val formResources = rememberScheduleListFormResources()
    val titleStyle = PlaneatTheme.typography.bodyLarge
    val textMeasurer = rememberTextMeasurer(cacheSize = 0)
    // Detail texts are built off the main thread together with each display (#964).
    val detailEnvironment = rememberScheduleListDetailEnvironment(entryAt, triggerAtFormatPatterns, textMeasurer)
    val currentDetailEnvironment by rememberUpdatedState(detailEnvironment)
    var detailTexts by remember { mutableStateOf(ScheduleListDetailTexts.Empty) }
    // The texts built with the latest list from outside. A drag can hold that list back until the drop (#956), so the
    // texts are shown when the list is, not when they are built.
    val builtDetailTexts = remember { ScheduleListBuiltDetailTexts() }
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
    val currentOnItemPositionUpdated by rememberUpdatedState(onItemPositionUpdated)
    val currentMultiSelectionEnabled by rememberUpdatedState(multiSelectionEnabled)
    // One gate for the list, keyed by schedule, so each row keeps the View's 500 ms throttle (#965).
    val completionToggleGate = remember(coroutineScope) { ScheduleListThrottleGate<ScheduleId>(scope = coroutineScope) }
    val onCompletionToggle: (ScheduleId, Boolean) -> Unit = remember(userInteractionSync, completionToggleGate) {
        { id, targetCompleted ->
            toggleScheduleListCompletion(
                update = CompletionUpdate(id = id, targetCompleted = targetCompleted),
                // Checked here too, apart from the row's enabled state, so the tested policy does not rely on the row.
                selectionMode = currentMultiSelectionEnabled,
                gate = completionToggleGate,
                updateCompletion = userInteractionSync::updateCompletion
            )
        }
    }

    // The swipe clamps (#960). Their animations run in the list's scope, which has the frame clock.
    val swipeController = remember(coroutineScope) {
        ScheduleListSwipeController(scope = coroutineScope, animate = ::animateScheduleListSwipe)
    }
    DisposableEffect(swipeController) {
        onDispose { swipeController.dispose() }
    }
    // Selection mode closes every clamp, as the View's removeSwipeClamp on entering it, in the apply step of that
    // composition. A closing clamp keeps its animation, so a later composition in selection mode changes nothing.
    SideEffect { if (multiSelectionEnabled && swipeController.hasClampOrDeleting) swipeController.closeAll() }
    // A user's drag scroll closes every clamp (the View's IDLE to DRAGGING); a fling or a scroll from code does not.
    LaunchedEffect(swipeController, listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start && swipeController.downStoppedScroll.not()) {
                swipeController.closeAll()
            }
        }
    }
    // The 500 ms throttle of each clamp button, per schedule, as the View's throttleClicks on each button.
    val clampDetailsGate = remember(coroutineScope) { ScheduleListThrottleGate<ScheduleId>(scope = coroutineScope) }
    val clampDeleteGate = remember(coroutineScope) { ScheduleListThrottleGate<ScheduleId>(scope = coroutineScope) }
    val currentOnOpenDetailRequested by rememberUpdatedState(onOpenDetailRequested)
    val currentOnDeleteRequested by rememberUpdatedState(onDeleteRequested)
    val onClampDetailsClick: (ScheduleId) -> Unit = remember(clampDetailsGate) {
        { id ->
            if (clampDetailsGate.tryPass(id)) {
                currentOnOpenDetailRequested(OpenDetail(id = id, from = OpenDetailFrom.Clamp))
            }
        }
    }

    val dragController = remember(listState, coroutineScope) {
        ScheduleListDragController(
            listState = listState,
            scope = coroutineScope,
            onShow = { previous, newDisplay ->
                // Written with the display, so new rows and their texts are shown in the same frame (#964).
                detailTexts = builtDetailTexts.value
                val previousShown = previous as? ScheduleListDisplay.Shown
                // A changed schedule drops its clamp at once, as the View replaces its ViewHolder (#960). Checked only
                // while a clamp or a pressed delete is there, with the keys each list already brings.
                if (swipeController.hasClampOrDeleting) {
                    val newShown = newDisplay as? ScheduleListDisplay.Shown
                    scheduleListSwipeKeysToReset(
                        candidates = swipeController.clampedOrDeletingKeys,
                        swipingKey = swipeController.swipingKey,
                        previousItems = previousShown?.items.orEmpty(),
                        previousKeys = previousShown?.keys.orEmpty(),
                        newItems = newShown?.items.orEmpty(),
                        newKeys = newShown?.keys.orEmpty()
                    ).forEach(swipeController::reset)
                }
                // The same display collected again (after returning from the background) needs no restore. A new
                // replay usually brings the same items instance, so the stamp tells the two apart.
                val isSameDisplay = newDisplay is ScheduleListDisplay.Shown &&
                    previousShown != null &&
                    previousShown.items === newDisplay.items &&
                    previousShown.replayStamp == newDisplay.replayStamp
<<<<<<< HEAD
||||||| 0976daf6
                if (newDisplay is ScheduleListDisplay.Shown && !isSameDisplay) {
                    currentTimingFormatter.releaseCache()
                }
=======
                if (newDisplay is ScheduleListDisplay.Shown && !isSameDisplay) {
                    currentTimingFormatter.releaseCache()
                    // Only for a list from outside: a drag move reorders the same ids and never comes here.
                    linkThumbnailHeights.retain(
                        keys = newDisplay.items.mapNotNullTo(HashSet()) { item ->
                            (item as? ScheduleListItem.Content)?.resource?.schedule?.id
                        }
                    )
                }
>>>>>>> origin/feature/issue957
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
    SideEffect { swipeController.isShown = { key -> key in dragController.reorder.shownKeys } }
    // Read by drag-to-select when it applies a step, so a step after selection mode ended writes nothing (#959).
    val currentSelectionModeEnabled by rememberUpdatedState(multiSelectionEnabled)
    val dragSelectController = remember(listState, coroutineScope, userInteractionSync) {
        ScheduleListDragSelectController(
            listState = listState,
            scope = coroutineScope,
            isSelected = userInteractionSync::isSelected,
            selectionEnabled = { currentSelectionModeEnabled },
            onSelection = userInteractionSync::setSelected
        )
    }
    DisposableEffect(dragSelectController) {
        onDispose { dragSelectController.end() }
    }
    // Leaving selection mode ends drag-to-select in the apply step of that composition; the rest of its gesture stays
    // consumed (#959). end() may be called again and again.
    SideEffect { if (multiSelectionEnabled.not()) dragSelectController.end() }
    val density = LocalDensity.current
    val dragMetrics = remember(density) {
        with(density) {
            ScheduleListDragMetrics(
                scaleTargetHeight = DragScaleTargetHeight.toPx(),
                maxAutoScrollPerFrame = MaxAutoScrollPerFrame.roundToPx(),
                scrollGuardMargin = ScrollGuardMargin.toPx()
            )
        }
    }
    SideEffect { dragController.metrics = dragMetrics }
    val minDragSelectHotspot = with(density) { DragSelectMinHotspot.toPx() }
    SideEffect { dragSelectController.minHotspotHeight = minDragSelectHotspot }

    // Editing of the rows' title and note (#961) and the forms (#963). Saves and adds wait in the list's scope;
    // leaving while editing saves at once.
    val currentOnSimpleEdit by rememberUpdatedState(onSimpleEdit)
    val currentOnSimpleAdd by rememberUpdatedState(onSimpleAdd)
    val editController = remember(coroutineScope) {
        ScheduleListEditController(
            scope = coroutineScope,
            onSave = { edit -> currentOnSimpleEdit(edit) },
            onAdd = { add -> currentOnSimpleAdd(add) }
        )
    }
    DisposableEffect(editController) {
        onDispose { editController.dispose() }
    }
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findActivity() }
    SideEffect {
        // A key that left a shown list is a schedule that is gone; a hidden list still saves (#961 FR-10).
        editController.isShown = { key ->
            val display = dragController.reorder.display
            display !is ScheduleListDisplay.Shown || key in dragController.reorder.shownKeys
        }
        editController.isDragged = { key -> dragController.reorder.draggedKey == key }
        // A form left for a rotation drops its text, as the View's (#963).
        editController.isChangingConfigurations = { hostActivity?.isChangingConfigurations == true }
    }
    // The focused row is brought fully into view (the View's scrollToPosition after the focus), as
    // scheduleListFocusScrollNeeded says: on focus, once an opening keyboard has settled (the list shrinks with it,
    // #950 C7), and when a shown row that fits changes its size. Read in snapshots, so the keyboard animation
    // recomposes nothing.
    val imeInsets = WindowInsets.ime
    val imeTargetInsets = WindowInsets.imeAnimationTarget
    // Rounded as the content padding is.
    val currentBottomScrollPaddingPx by rememberUpdatedState(with(density) { listBottomScrollPadding.roundToPx() })
    LaunchedEffect(editController, listState, imeInsets, imeTargetInsets, density) {
        snapshotFlow { editController.focusedKey }.collectLatest { key ->
            val edit = key?.let(editController::focusScrollTarget) ?: return@collectLatest
            var previous: ScheduleListFocusScrollInput? = null
            snapshotFlow {
                val imeBottom = imeInsets.getBottom(density)
                if (imeBottom != imeTargetInsets.getBottom(density)) return@snapshotFlow null
                val layoutInfo = listState.layoutInfo
                val height = edit.height
                ScheduleListFocusScrollInput(
                    settledImeBottom = imeBottom,
                    fittingHeight = if (height <= layoutInfo.viewportSize.height) height else -1,
                    rowVisible = layoutInfo.isVisible(key)
                )
            }
                .filterNotNull()
                // Not collectLatest: the row coming into view during the scroll changes the input, and cancelling the
                // scroll then would leave the row half shown (the new value no longer asks for a scroll).
                .collect { input ->
                    val needed = scheduleListFocusScrollNeeded(previous = previous, current = input)
                    previous = input
                    // With the list's bottom padding below the row, as the View's padded list (#963 device check).
                    if (needed) {
                        val rect = scheduleListFocusScrollRect(
                            height = edit.height,
                            bottomPadding = currentBottomScrollPaddingPx,
                            viewportHeight = listState.layoutInfo.viewportSize.height
                        )
                        edit.bringIntoViewRequester.bringIntoView(rect)
                    }
                }
        }
    }
    // The detail field is a View, and a View that loses focus leaves the keyboard up (#962); Compose has no input
    // session of its own to hide then. As ScheduleListFragment, the keyboard hides once no row has been focused for
    // 100 ms, but only after the detail had focus (scheduleListKeyboardHideStepOf; the Compose fields hide it
    // themselves) and only when no text editor, a View or a Compose field, took the focus meanwhile.
    val hostView = LocalView.current
    LaunchedEffect(editController, hostView) {
        var armed = false
        snapshotFlow { editController.focusedKey?.let(editController::detailFocused) }.collectLatest { detailFocused ->
            val step = scheduleListKeyboardHideStepOf(armed = armed, detailFocused = detailFocused)
            armed = step.armed
            if (step.waitToHide.not()) return@collectLatest
            delay(ScheduleListEditRules.FOCUS_LOST_CONFIRM_MILLIS)
            if (hostView.rootView.findFocus()?.onCheckIsTextEditor() != true) hostView.hideSoftInputFromWindow()
        }
    }

    // A focused row stays composed when it is scrolled away, and so does the detail's View with its focus (#962
    // device check 20-2); the View list recycles the row, which ends editing. The Compose list ends it the same way,
    // but only for the user's scroll: a row near the bottom is covered by the keyboard before the list brings it up.
    LaunchedEffect(editController, listState) {
        var listDragged by mutableStateOf(false)
        launch {
            listState.interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is DragInteraction.Start -> listDragged = true
                    is DragInteraction.Stop, is DragInteraction.Cancel -> listDragged = false
                }
            }
        }
        var userScrolling = false
        snapshotFlow {
            val key = editController.focusedKey?.takeIf(editController::detailFocused)
            ScheduleListDetailScrollInput(
                hiddenDetailKey = key?.takeUnless(listState.layoutInfo::isVisible),
                dragging = listDragged,
                scrollInProgress = listState.isScrollInProgress
            )
        }.collect { input ->
            userScrolling = scheduleListUserScrollingOf(
                wasUserScrolling = userScrolling,
                dragging = input.dragging,
                scrollInProgress = input.scrollInProgress
            )
            val key = input.hiddenDetailKey ?: return@collect
            val scrolledAway = scheduleListDetailScrolledAway(
                detailFocused = true,
                rowVisible = false,
                userScrolling = userScrolling
            )
            if (scrolledAway) editController.rowEdit(key)?.leaveDetail?.invoke()
        }
    }

    LaunchedEffect(dragController, lifecycle) {
        // Owned by this pipeline, which builds one text at a time on the background dispatcher.
        val detailTextFactory = ScheduleListDetailTextFactory()
        var lastOffered: ScheduleListDisplay? = null
        snapshotFlow { currentAdaptation }
            .toScheduleListDisplays(isShown = { dragController.reorder.display is ScheduleListDisplay.Shown })
            .withScheduleListDetailTexts(
                environments = snapshotFlow { currentDetailEnvironment },
                build = detailTextFactory::build,
                // A collection starts again after the background, and then builds only what changed since.
                initialDetailTexts = { builtDetailTexts.value }
            )
            // The duplicate check compares every row and the texts are formatted, so both run off the main thread.
            .flowOn(Dispatchers.Default)
            .flowWithLifecycle(lifecycle)
            // During a drag a new list ends the drag and waits for the drop (the View list's stopDragging); of the
            // lists that arrive meanwhile only the latest is shown, with the texts built last.
            .collect { (newDisplay, newDetailTexts) ->
                builtDetailTexts.value = newDetailTexts
                if (newDisplay === lastOffered) {
                    // The same list again with texts for a new environment (#964): not a new list, so it neither
                    // ends a drag nor undoes the order of a drop that waits for its saved list. While a drag holds
                    // an older list back, its rows whose timing or tags differ build their text on the main thread.
                    detailTexts = newDetailTexts
                } else {
                    lastOffered = newDisplay
                    dragController.offer(newDisplay)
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
        // A list that leaves while a row is edited (the implementation toggle) leaves no Done button behind.
        DisposableEffect(toolbarState) {
            onDispose { toolbarState.editCompleteVisible = false }
        }
        LaunchedEffect(toolbarState, listState, lifecycle, editController) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // The Done button while a row is edited (#961); it clears the focus itself.
                launch {
                    snapshotFlow { editController.editCompleteVisible }
                        .collect { toolbarState.editCompleteVisible = it }
                }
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
        // Read here, so that each row gets only its own text and rows whose text did not change are skipped.
        val currentDetailTexts = detailTexts
        val keys = currentDisplay.keys
        val scrollbarAlpha = rememberScrollbarAlpha(listState)
        val scrollbarColor = PlaneatTheme.colors.bgLine1
        // Read once here and passed to the rows, so a row composed while scrolling does not read it again.
        val horizontalPadding = dimensionResource(DimenIds.horizontal_padding_medium)
        // Shared with the sticky header, which scrolls the list when a drag starts on it.
        val overscrollEffect = rememberOverscrollEffect()
        val haptic = LocalHapticFeedback.current
        val listLifecycleState by lifecycle.currentStateAsState()
        // The clamp is two buttons wide, from the same rounded pixels as the clamp layout (#960).
        val clampWidth = with(LocalDensity.current) { ScheduleListSwipeButtonWidth.roundToPx() * 2f }
        val currentClampWidth by rememberUpdatedState(clampWidth)
        val currentLayoutDirection by rememberUpdatedState(LocalLayoutDirection.current)
        // The gesture is not restarted on recomposition, so it reads these through State.
        val currentItems by rememberUpdatedState(items)
        val currentKeys by rememberUpdatedState(keys)
        // The rows drag-to-select reads, in the shown order (#959); set before the layout that follows them.
        val dragSelectRows = remember(items, keys) {
            ScheduleListDragSelectRows(
                keys = keys,
                ids = items.map { item -> (item as? ScheduleListItem.Content)?.resource?.schedule?.id }
            )
        }
        SideEffect { dragSelectController.rows = dragSelectRows }
        // Derived, so a move (a new order) does not recompose every row; only the start and the end of a drag do.
        val listDragging by remember { derivedStateOf { dragController.reorder.isIdle.not() } }
<<<<<<< HEAD
        // Derived, so only the start and the end of editing recompose the rows, not a move between rows.
        val listEditing by remember(editController) { derivedStateOf { editController.focusedKey != null } }
        // Whether a long press on a row starts a drag, given whether the row's state blocks it (#961, #962): the drag
        // passes the state at its DOWN, a range selection or a focused detail, the rows' press guard the live range.
        val canStartLongPressWith: (Any, Boolean) -> Boolean = remember(
            dragController,
            dragSelectController,
            swipeController,
            editController
        ) {
            { key, blocked ->
                dragSelectController.ownsGesture.not() && scheduleListCanStartLongPressDrag(
                    item = currentItems.getOrNull(currentKeys.indexOf(key)),
                    reorderIdle = dragController.reorder.isIdle,
                    conditions = scheduleListLongPressConditionsOf(
                        selectionMode = currentMultiSelectionEnabled,
                        listSwiping = swipeController.ownsGesture,
                        blockedAtDown = blocked,
                        detailFocused = editController.detailFocused(key)
                    )
                )
            }
        }
        val canStartLongPress: (Any) -> Boolean = remember(canStartLongPressWith, editController) {
            { key -> canStartLongPressWith(key, editController.hasRangeSelection(key)) }
        }
        SideEffect { editController.canStartLongPressDrag = canStartLongPress }
        val itemContent: @Composable (
            key: Any,
            item: ScheduleListItem,
            rowDragging: Boolean,
            isMirror: Boolean,
            modifier: Modifier
        ) -> Unit =
            { key, item, rowDragging, isMirror, itemModifier ->
                // A press on the handle is taken by the list's drag gesture in the same event (#958).
                val onHandlePress: (PointerId) -> Unit = remember(key, dragController) {
                    { pointerId -> dragController.reportHandlePress(key, pointerId) }
                }
                // A press on the selection button is taken by the list's drag-to-select gesture in the same event (#959).
                val onSelectionPress: (PointerId) -> Unit = remember(key, dragSelectController) {
                    { pointerId -> dragSelectController.reportSelectionPress(key, pointerId) }
                }
                // The row's clamp (#960), only for a schedule row; a key keeps its kind of item, so the branch never
                // changes for a key. The mirror shows a closed row, as a drag start closes every clamp.
                val swipeOffset: () -> Float
                val swiping: Boolean
                val onClampDeleteClick: (ScheduleId) -> Unit
                if (item is ScheduleListItem.Content && isMirror.not()) {
                    swipeOffset = remember(key, swipeController) { { swipeController.offsetOf(key) } }
                    swiping = remember(swipeOffset) { derivedStateOf { swipeOffset() != 0f } }.value
                    onClampDeleteClick = remember(key, swipeController, clampDeleteGate) {
                        { id ->
                            if (clampDeleteGate.tryPass(id)) {
                                swipeController.markDeleting(key)
                                currentOnDeleteRequested(Delete(id))
                            }
                        }
                    }
                    // A row that leaves the composition (scrolled away, faded out, the list hidden) drops its clamp,
                    // as the View resets it on attach and detach. Not for the mirror, whose disposal at the drop
                    // must not reset the real row.
                    DisposableEffect(key, swipeController) {
                        onDispose { swipeController.reset(key) }
                    }
                } else {
                    swipeOffset = NoSwipeOffset
                    swiping = false
                    onClampDeleteClick = NoClampClick
                }
                // The edit state of a Content row (#961), kept by the list. The real row creates it and drops it when
                // it leaves, which saves an edit in progress; the mirror reads the dragged row's.
                val rowEdit: ScheduleListRowEdit? = if (item is ScheduleListItem.Content) {
                    if (isMirror) {
                        editController.rowEdit(key) ?: remember(key) { item.toDetachedRowEdit(key) }
                    } else {
                        val schedule = item.resource.schedule
                        val edit = remember(key, editController) {
                            editController.attach(
                                key = key,
                                id = schedule.id,
                                title = schedule.title.value,
                                note = schedule.note?.value.orEmpty(),
                                tags = schedule.tags
                            )
                        }
                        DisposableEffect(edit) {
                            onDispose { editController.detach(edit) }
                        }
                        edit
                    }
                } else null
                // The fields of a form (#963), kept by the list like a row's edit; a form is never the mirror.
                val formEdit: ScheduleListFormEdit? =
                    if (item is ScheduleListItem.Form || item is ScheduleListItem.FooterForm) {
                        val form = remember(key, editController) {
                            editController.attachForm(key = key, item = item, newPlanTitle = formResources.newPlanTitle)
                        }
                        DisposableEffect(form) {
                            onDispose { editController.detachForm(form) }
                        }
                        form
                    } else null
||||||| 0976daf6
        val itemContent: @Composable (item: ScheduleListItem, rowDragging: Boolean, isMirror: Boolean, Modifier) -> Unit =
            { item, rowDragging, isMirror, itemModifier ->
=======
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
>>>>>>> origin/feature/issue957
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
<<<<<<< HEAD
                    onHandlePress = onHandlePress,
                    detailText = (item as? ScheduleListItem.Content)?.resource?.schedule?.let { schedule ->
                        currentDetailTexts.find(schedule.id, schedule.timing, schedule.tags)
                    },
                    buildDetailTextNow = buildDetailTextNow,
||||||| 0976daf6
                    timingTextOf = timingTextOf,
=======
                    linkThumbnailHeights = linkThumbnailHeights,
                    timingTextOf = timingTextOf,
>>>>>>> origin/feature/issue957
                    titleFirstLineHeight = titleFirstLineHeight,
                    rowDragging = rowDragging,
                    listDragging = listDragging,
                    isMirror = isMirror,
                    onCompletionToggle = onCompletionToggle,
                    contentRowResources = contentRowResources,
                    onCompletedSchedulesCleanupRequested = onCompletedSchedulesCleanupRequested,
                    modifier = itemModifier,
                    swipeOffset = swipeOffset,
                    swiping = swiping,
                    onClampDetailsClick = onClampDetailsClick,
                    onClampDeleteClick = onClampDeleteClick,
                    rowEdit = rowEdit,
                    formEdit = formEdit,
                    formResources = formResources,
                    listEditing = listEditing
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
<<<<<<< HEAD
                if (item != null) itemContent(draggedKey, item, true, true, Modifier)
||||||| 0976daf6
                if (item != null) itemContent(item, true, true, Modifier)
=======
                if (item != null) itemContent(item, true, true, mirrorSelectionFraction, Modifier)
>>>>>>> origin/feature/issue957
            }
        ) {
<<<<<<< HEAD
            // Clipped, so a header pushed up by the next one is cut at the top of the list, as the View container does.
            Box(modifier = modifier.clipToBounds()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("recyclerview_schedule")
                        .onPlaced { dragController.listCoordinates = it }
                        // Before the drag, so the drag's long-press wait sees what drag-to-select consumes (#959).
                        .scheduleListDragSelect(
                            controller = { dragSelectController },
                            canStart = { key, scrollInProgress ->
                                scheduleListCanStartDragSelect(
                                    item = currentItems.getOrNull(currentKeys.indexOf(key)),
                                    selectionSynced = userInteractionSync.isSelectionSynced,
                                    dragging = dragController.isDragging,
                                    scrollInProgress = scrollInProgress,
                                    conditions = ScheduleListContentConditions(selectionMode = currentMultiSelectionEnabled)
||||||| 0976daf6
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
                    val isDragged by remember(key) { derivedStateOf { dragController.reorder.draggedKey == key } }
                    if (isDragged) {
                        // Keeps the dragged row composed when it scrolls away (#958 auto scroll, #961 edit state).
                        val pinnableContainer = LocalPinnableContainer.current
                        DisposableEffect(pinnableContainer) {
                            val handle = pinnableContainer?.pin()
                            onDispose { handle?.release() }
                        }
                    }
                    itemContent(
                        items[index],
                        isDragged,
                        false,
                        if (isDragged) {
                            Modifier
                                .zIndex(1f)
                                .animateItem(placementSpec = null)
                                .scheduleListDraggedRow(
                                    dragController = dragController,
                                    hidden = dragController.mirrorShown
=======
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
>>>>>>> origin/feature/issue957
                                )
                            }
                        )
                        .scheduleListDrag(
                            controller = { dragController },
                            canStartLongPress = canStartLongPressWith,
                            // The state at the DOWN decides (#932 contract, as the View): a range selection or a focused
                            // detail. A field's own long press may change either before the long press is checked.
                            rangeSelectedAtDown = editController::longPressBlockedAtDown,
                            canStartFromHandle = { key, scrollInProgress ->
                                dragSelectController.ownsGesture.not() && scheduleListCanStartHandleDrag(
                                    item = currentItems.getOrNull(currentKeys.indexOf(key)),
                                    reorderIdle = dragController.reorder.isIdle,
                                    scrollInProgress = scrollInProgress,
                                    conditions = ScheduleListContentConditions(
                                        selectionMode = currentMultiSelectionEnabled,
                                        listSwiping = swipeController.ownsGesture,
                                        titleHasRangeSelection = editController.titleHasRangeSelection(key),
                                        noteHasRangeSelection = editController.noteHasRangeSelection(key),
                                        detailFocused = editController.detailFocused(key)
                                    )
                                )
                            },
                            scaleNeeded = { key ->
                                val item = currentItems.getOrNull(currentKeys.indexOf(key))
                                item is ScheduleListItem.Content && scheduleListDragScaleNeeded(item)
                            },
                            // The View's long press and its handle start both give the LONG_PRESS haptic. A drag start
                            // closes every clamp, as the View's getDragDirs (#960).
                            onStarted = {
                                swipeController.closeAll()
                                dragController.reorder.draggedKey?.let(editController::onDragStarted)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        )
                        // After drag-to-select and the drag, so their consumption is seen first (#959 order).
                        .scheduleListSwipe(
                            controller = { swipeController },
                            keyAt = { y -> listState.layoutInfo.scheduleListItemKeyAt(y) },
                            rowWidth = { listState.layoutInfo.viewportSize.width },
                            clampWidth = { currentClampWidth },
                            isRtl = { currentLayoutDirection == LayoutDirection.Rtl },
                            isListScrolling = { listState.isScrollInProgress },
                            canStart = { key, scrollingAtDown ->
                                val item = currentItems.getOrNull(currentKeys.indexOf(key))
                                val content = item as? ScheduleListItem.Content
                                scheduleListCanStartSwipe(
                                    item = item,
                                    reorderIdle = dragController.reorder.isIdle,
                                    dragSelectOwnsGesture = dragSelectController.ownsGesture,
                                    scrollingAtDown = scrollingAtDown,
                                    conditions = ScheduleListContentConditions(
                                        selectionMode = currentMultiSelectionEnabled,
                                        titleHasRangeSelection = editController.titleHasRangeSelection(key),
                                        noteHasRangeSelection = editController.noteHasRangeSelection(key),
                                        detailFocused = editController.detailFocused(key),
                                        // Read here, when a swipe would start, so a save does not recompose the row.
                                        completionPending = content != null && scheduleListContentCompletionPending(
                                            completionChecked = isCompletionChecked(content),
                                            savedComplete = content.resource.schedule.isComplete
                                        ),
                                        deleteAnimating = scheduleListSwipeDeleteRunning(
                                            key = key,
                                            deletingKeys = swipeController.deletingKeys,
                                            shownKeys = currentKeys
                                        )
                                    )
                                )
                            }
                        )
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
                        val key = keys[index]
                        val isDragged by remember(key) { derivedStateOf { dragController.reorder.draggedKey == key } }
                        if (isDragged) {
                            // Keeps the dragged row composed when it scrolls away (#958 auto scroll, #961 edit state).
                            val pinnableContainer = LocalPinnableContainer.current
                            DisposableEffect(pinnableContainer) {
                                val handle = pinnableContainer?.pin()
                                onDispose { handle?.release() }
                            }
                        }
                        itemContent(
                            key,
                            items[index],
                            isDragged,
                            false,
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
}

/** An edit state for a mirror whose row has none (not expected: the dragged row is pinned); it writes nowhere. */
private fun ScheduleListItem.Content.toDetachedRowEdit(key: Any): ScheduleListRowEdit {
    val schedule = resource.schedule
    return ScheduleListRowEdit(
        owner = null,
        key = key,
        id = schedule.id,
        title = schedule.title.value,
        note = schedule.note?.value.orEmpty(),
        tags = schedule.tags
    )
}

/** Whether the row of [key] is laid out in the viewport; an index loop, as it runs on scrolled frames. */
/** What the scroll-away check of a focused detail reads (#962): the focused detail's key while its row is not shown. */
private data class ScheduleListDetailScrollInput(
    val hiddenDetailKey: Any?,
    val dragging: Boolean,
    val scrollInProgress: Boolean,
)

private fun LazyListLayoutInfo.isVisible(key: Any): Boolean {
    val visibleItems = visibleItemsInfo
    for (i in visibleItems.indices) {
        if (visibleItems[i].key == key) return true
    }
    return false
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

<<<<<<< HEAD
/** The View list's `dragToScaleTargetHeight` (#958). */
private val DragScaleTargetHeight = 150.dp

/** `ItemTouchHelper`'s `item_touch_helper_max_drag_scroll_per_frame` (#958). */
private val MaxAutoScrollPerFrame = 20.dp

/** The View list's `scrollGuardMargin` (#958). */
private val ScrollGuardMargin = 24.dp

/** The smallest drag-to-select hotspot, as the View's `ScheduleListSelectionHelper` (#959). */
private val DragSelectMinHotspot = 120.dp

/** The offset of an item that has no clamp (#960): not a schedule row, or the dragged row's mirror. */
private val NoSwipeOffset: () -> Float = { 0f }

/** The clamp button callback of an item that has no clamp (#960). */
private val NoClampClick: (ScheduleId) -> Unit = {}
||||||| 0976daf6
=======
private const val SELECTION_TRANSITION_DURATION_MILLIS = 250

/** The View's `ContentSelectionAnimDelegate`: 250 ms with FastOutSlowIn, the cubic (0.4, 0, 0.2, 1) (#957). */
private val SelectionTransitionSpec: AnimationSpec<Float> = tween(
    durationMillis = SELECTION_TRANSITION_DURATION_MILLIS,
    easing = FastOutSlowInEasing
)
>>>>>>> origin/feature/issue957

private val AccelerateDecelerateEasing = Easing { fraction -> accelerateDecelerateEasing(fraction) }

/** The detail texts last built by the list pipeline; read when its list is shown. */
private class ScheduleListBuiltDetailTexts {
    @Volatile
    var value: ScheduleListDetailTexts = ScheduleListDetailTexts.Empty
}

/** The Activity that hosts [this] context, or null. */
private fun Context.findActivity(): Activity? {
    var context: Context? = this
    while (context != null) {
        if (context is Activity) return context
        context = (context as? ContextWrapper)?.baseContext
    }
    return null
}
