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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics

/**
 * Draws [content] (the list) and registers the dragged row's mirror with the app's [ScheduleListDragOverlayHost], or
 * with a host of its own when there is none in this window.
 *
 * @param visible the list's lifecycle is at least STARTED; the View list shows its overlay only then.
 * @param mirrorContent the dragged row, drawn by the same composable as in the list.
 *
 * @author Thalys
 */
@Composable
internal fun ScheduleListDragLayer(
    dragController: ScheduleListDragController,
    visible: Boolean,
    mirrorContent: @Composable (draggedKey: String) -> Unit,
    content: @Composable () -> Unit,
) {
    val appOverlay = LocalScheduleListDragOverlay.current
    if (appOverlay != null && appOverlay.view === LocalView.current) {
        DragMirrorRegistration(appOverlay, dragController, visible, mirrorContent)
        content()
    } else {
        ScheduleListDragOverlayHost {
            val ownOverlay = LocalScheduleListDragOverlay.current
            if (ownOverlay != null) DragMirrorRegistration(ownOverlay, dragController, visible, mirrorContent)
            content()
        }
    }
}

@Composable
private fun DragMirrorRegistration(
    overlay: ScheduleListDragOverlayState,
    dragController: ScheduleListDragController,
    visible: Boolean,
    mirrorContent: @Composable (draggedKey: String) -> Unit,
) {
    val localContext = currentCompositionLocalContext
    val currentLocalContext by rememberUpdatedState(localContext)
    val currentMirrorContent by rememberUpdatedState(mirrorContent)
    val owner = remember { Any() }
    DisposableEffect(overlay, dragController, owner, visible) {
        // The controller shows and hides the mirror from the gesture and the drop, outside composition, so the
        // overlay draws it in the same frame in which the row turns invisible (and back).
        val presenter: (String?) -> Unit = { key ->
            if (key == null || visible.not()) {
                overlay.hide(owner)
            } else {
                overlay.show(
                    ScheduleListDragMirror(
                        owner = owner,
                        localContext = { currentLocalContext },
                        listCoordinates = { dragController.listCoordinates },
                        position = { dragController.mirrorPosition() },
                        width = { dragController.draggedWidth },
                        scale = { dragController.mirrorScale },
                        content = { currentMirrorContent(key) }
                    )
                )
            }
        }
        dragController.mirrorPresenter = presenter
        onDispose {
            // Only its own presenter: a newer registration may already be in place.
            if (dragController.mirrorPresenter === presenter) dragController.mirrorPresenter = null
            overlay.hide(owner)
        }
    }
}

/**
 * The dragged row in the list: not drawn while the mirror is (it keeps its space, as the View's `INVISIBLE`), offset
 * by the drop animation while it settles, and scaled about its centre while a row with a link thumbnail is dragged
 * and grows back (#958).
 *
 * @param hidden the mirror is drawn; the row is then also hidden from accessibility, so one copy is announced.
 */
internal fun Modifier.scheduleListDraggedRow(
    dragController: ScheduleListDragController,
    hidden: Boolean,
): Modifier = this
    .graphicsLayer {
        alpha = if (dragController.mirrorShown) 0f else 1f
        translationY = dragController.recoverOffset.value
        val scale = dragController.rowScale
        scaleX = scale
        scaleY = scale
    }
    .semantics { if (hidden) hideFromAccessibility() }
