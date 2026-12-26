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

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.nlab.reminder.core.androidx.compose.ui.semantics.testTagsAsResourceId
import kotlin.math.roundToInt

/**
 * The top-level layer that draws the drag mirror of the schedule list (#956), above everything inside [content].
 *
 * Put it once at the root of the app, inside the theme and the app's CompositionLocal providers, so the mirror can be
 * drawn over the toolbar and the bottom app bar as the View list's overlay is. A list without a host above it (or
 * with the host in another window) draws its mirror over itself only.
 *
 * The mirror is drawn only while this host's lifecycle is at least STARTED.
 *
 * @author Thalys
 */
@Composable
fun ScheduleListDragOverlayHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val state = remember(view) { ScheduleListDragOverlayState(view) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    Box(modifier = modifier.onPlaced { state.hostCoordinates = it }) {
        CompositionLocalProvider(LocalScheduleListDragOverlay provides state, content = content)
        val mirror = state.mirror
        if (mirror != null && lifecycleState.isAtLeast(Lifecycle.State.STARTED)) {
            DragMirrorLayer(state = state, mirror = mirror)
        }
    }
}

/**
 * The drag layer of the nearest [ScheduleListDragOverlayHost], or `null` without one.
 */
internal val LocalScheduleListDragOverlay: ProvidableCompositionLocal<ScheduleListDragOverlayState?> =
    staticCompositionLocalOf { null }

/**
 * What a list asks the overlay to draw while one of its rows is dragged.
 *
 * @property owner the list that registered it; only the owner can remove it.
 * @property localContext the list's CompositionLocals, so the mirror is composed as the row is. Read in
 * composition, so a change during a drag reaches the mirror.
 * @property listCoordinates the list's coordinates, read when the mirror is placed.
 * @property position where the mirror's unscaled top left is, relative to the list, read in the placement phase.
 * @property width the mirror's width in pixels, read in the measure phase.
 * @property scale the mirror's scale about its centre (#958), read in the draw phase.
 * @property content the row, the same composable the list draws.
 *
 * @author Thalys
 */
internal class ScheduleListDragMirror(
    val owner: Any,
    val localContext: () -> CompositionLocalContext,
    val listCoordinates: () -> LayoutCoordinates?,
    val position: () -> Offset,
    val width: () -> Int,
    val scale: () -> Float,
    val content: @Composable () -> Unit,
)

/**
 * @author Thalys
 */
@Stable
internal class ScheduleListDragOverlayState(
    /** The window view of the host. A list in another window (a dialog, a popup) uses a host of its own. */
    val view: View,
) {
    var mirror: ScheduleListDragMirror? by mutableStateOf(null)
        private set
    internal var hostCoordinates: LayoutCoordinates? = null

    fun show(mirror: ScheduleListDragMirror) {
        this.mirror = mirror
    }

    /** Removes the mirror of [owner]; a newer list's mirror stays. */
    fun hide(owner: Any) {
        if (mirror?.owner === owner) mirror = null
    }
}

@Composable
private fun DragMirrorLayer(
    state: ScheduleListDragOverlayState,
    mirror: ScheduleListDragMirror,
) {
    Box(
        modifier = Modifier
            .testTagsAsResourceId()
            .absoluteOffset {
                val host = state.hostCoordinates
                val list = mirror.listCoordinates()
                val listOrigin =
                    if (host != null && list != null && host.isAttached && list.isAttached) {
                        host.localPositionOf(list, Offset.Zero)
                    } else {
                        Offset.Zero
                    }
                val position = listOrigin + mirror.position()
                IntOffset(position.x.roundToInt(), position.y.roundToInt())
            }
            .layout { measurable, constraints ->
                val width = mirror.width().coerceAtLeast(0)
                val placeable = measurable.measure(
                    Constraints(minWidth = width, maxWidth = width, maxHeight = constraints.maxHeight)
                )
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            .graphicsLayer {
                val scale = mirror.scale()
                scaleX = scale
                scaleY = scale
                alpha = MIRROR_ALPHA
                shadowElevation = MirrorElevation.toPx()
                shape = RectangleShape
            }
            .testTag("scheduleList:dragMirror")
            .focusProperties { canFocus = false }
            // The mirror takes no input: a second finger must not press its buttons.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        CompositionLocalProvider(mirror.localContext()) {
            // The list's registry belongs to the list, not to the row, so the mirror saves nothing.
            CompositionLocalProvider(LocalSaveableStateRegistry provides null, content = mirror.content)
        }
    }
}

private const val MIRROR_ALPHA = 0.8f
private val MirrorElevation = 8.dp
