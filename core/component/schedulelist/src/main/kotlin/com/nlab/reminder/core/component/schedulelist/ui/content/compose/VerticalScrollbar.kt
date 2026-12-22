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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.component.schedulelist.content.SCROLLBAR_NOT_SCROLLING
import com.nlab.reminder.core.component.schedulelist.content.ScrollbarItem
import com.nlab.reminder.core.component.schedulelist.content.computeScrollbarThumb
import com.nlab.reminder.core.component.schedulelist.content.scrollbarScrollPosition
import com.nlab.reminder.core.component.schedulelist.content.toScrollbarVisibility
import kotlinx.coroutines.flow.collectLatest

/**
 * The alpha of the scrollbar: 1 at once when a scroll moves [state], then a 250 ms linear fade that starts 300 ms
 * after the last move, as the platform scrollbar of the View list does.
 *
 * @author Thalys
 */
@Composable
internal fun rememberScrollbarAlpha(state: LazyListState): State<Float> {
    // Driven inside the effect, so a scroll start or stop changes only this state, which only drawing reads.
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(state, alpha) {
        snapshotFlow {
            if (state.isScrollInProgress) {
                scrollbarScrollPosition(index = state.firstVisibleItemIndex, offset = state.firstVisibleItemScrollOffset)
            } else {
                SCROLLBAR_NOT_SCROLLING
            }
        }
            .toScrollbarVisibility()
            .collectLatest { visible ->
                if (visible) {
                    alpha.snapTo(1f)
                } else {
                    alpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = SCROLLBAR_FADE_DURATION_MILLIS, easing = LinearEasing)
                    )
                }
            }
    }
    return alpha.asState()
}

/**
 * Draws a vertical scrollbar thumb for [state] at the end edge (the left edge in RTL), with the geometry of the View
 * list's scrollbar. The track ends above [bottomContentPadding], as the View list's does above its bottom padding.
 * Only drawing reads the scroll position, so scrolling does not recompose.
 *
 * @author Thalys
 */
internal fun Modifier.drawVerticalScrollbar(
    state: LazyListState,
    alpha: () -> Float,
    color: Color,
    bottomContentPadding: Dp,
    thickness: Dp = 4.dp,
): Modifier = drawWithContent {
    drawContent()
    val currentAlpha = alpha()
    if (currentAlpha <= 0f) return@drawWithContent

    val layoutInfo = state.layoutInfo
    val thicknessPx = thickness.roundToPx()
    val thumb = computeScrollbarThumb(
        visibleItems = layoutInfo.visibleItemsInfo.map { ScrollbarItem(index = it.index, offset = it.offset, size = it.size) },
        totalItemCount = layoutInfo.totalItemsCount,
        contentEnd = size.height.toInt() - bottomContentPadding.roundToPx(),
        thickness = thicknessPx
    ) ?: return@drawWithContent
    val x = if (layoutDirection == LayoutDirection.Rtl) 0f else size.width - thicknessPx
    drawRect(
        color = color,
        topLeft = Offset(x = x, y = thumb.offset.toFloat()),
        size = Size(width = thicknessPx.toFloat(), height = thumb.length.toFloat()),
        alpha = currentAlpha
    )
}

private const val SCROLLBAR_FADE_DURATION_MILLIS = 250
