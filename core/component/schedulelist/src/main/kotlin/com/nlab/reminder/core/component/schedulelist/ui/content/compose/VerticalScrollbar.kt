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
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nlab.reminder.core.component.schedulelist.content.SCROLLBAR_NOT_SCROLLING
import com.nlab.reminder.core.component.schedulelist.content.NO_SCROLLBAR_THUMB
import com.nlab.reminder.core.component.schedulelist.content.ScrollbarItems
import com.nlab.reminder.core.component.schedulelist.content.computeScrollbarThumb
import com.nlab.reminder.core.component.schedulelist.content.scrollbarScrollPosition
import com.nlab.reminder.core.component.schedulelist.content.scrollbarThumbLength
import com.nlab.reminder.core.component.schedulelist.content.scrollbarThumbOffset
import com.nlab.reminder.core.component.schedulelist.content.toScrollbarVisibility
import kotlinx.coroutines.flow.collectLatest
import kotlin.time.Duration.Companion.milliseconds

/**
 * The alpha of the scrollbar: 1 at once when a scroll moves [state], then a 250 ms linear fade that starts 300 ms
 * after the last move, as the platform scrollbar of the View list does.
 *
 * Each time the screen starts (first shown, back from the background), it is also 1 at once and fades 1200 ms later,
 * as the View list shows its scrollbar for a moment when its window becomes visible.
 *
 * @author Thalys
 */
@Composable
internal fun rememberScrollbarAlpha(state: LazyListState): State<Float> {
    // Driven inside the effect, so a scroll start or stop changes only this state, which only drawing reads.
    val alpha = remember { Animatable(0f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state, alpha, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow {
                if (state.isScrollInProgress) {
                    scrollbarScrollPosition(
                        index = state.firstVisibleItemIndex,
                        offset = state.firstVisibleItemScrollOffset
                    )
                } else {
                    SCROLLBAR_NOT_SCROLLING
                }
            }
                .toScrollbarVisibility(initialHideDelay = SCROLLBAR_INITIAL_HIDE_DELAY)
                .collectLatest { visible ->
                    if (visible) {
                        alpha.snapTo(1f)
                    } else {
                        alpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = SCROLLBAR_FADE_DURATION_MILLIS,
                                easing = LinearEasing
                            )
                        )
                    }
                }
        }
    }
    return alpha.asState()
}

/**
 * Draws a vertical scrollbar thumb for [state] at the end edge (the left edge in RTL), with the geometry of the View
 * list's scrollbar. The track ends above [bottomContentPadding], as the View list's does above its bottom padding.
 *
 * A modifier node: only drawing reads the scroll position and [alpha], so scrolling neither recomposes nor creates
 * a new modifier, and drawing a frame allocates nothing.
 *
 * @author Thalys
 */
internal fun Modifier.drawVerticalScrollbar(
    state: LazyListState,
    alpha: State<Float>,
    color: Color,
    bottomContentPadding: Dp,
    thickness: Dp = 4.dp,
): Modifier = this then VerticalScrollbarElement(
    state = state,
    alpha = alpha,
    color = color,
    bottomContentPadding = bottomContentPadding,
    thickness = thickness
)

private data class VerticalScrollbarElement(
    val state: LazyListState,
    val alpha: State<Float>,
    val color: Color,
    val bottomContentPadding: Dp,
    val thickness: Dp,
) : ModifierNodeElement<VerticalScrollbarNode>() {
    override fun create(): VerticalScrollbarNode = VerticalScrollbarNode(
        state = state,
        alpha = alpha,
        color = color,
        bottomContentPadding = bottomContentPadding,
        thickness = thickness
    )

    override fun update(node: VerticalScrollbarNode) {
        node.state = state
        node.alpha = alpha
        node.color = color
        node.bottomContentPadding = bottomContentPadding
        node.thickness = thickness
        node.invalidateDraw()
    }
}

private class VerticalScrollbarNode(
    var state: LazyListState,
    var alpha: State<Float>,
    var color: Color,
    var bottomContentPadding: Dp,
    var thickness: Dp,
) : Modifier.Node(), DrawModifierNode {
    private val visibleItems = LazyListScrollbarItems()

    override fun ContentDrawScope.draw() {
        drawContent()
        val currentAlpha = alpha.value
        if (currentAlpha <= 0f) return

        val layoutInfo = state.layoutInfo
        val thicknessPx = thickness.roundToPx()
        visibleItems.items = layoutInfo.visibleItemsInfo
        val thumb = computeScrollbarThumb(
            items = visibleItems,
            totalItemCount = layoutInfo.totalItemsCount,
            contentEnd = size.height.toInt() - bottomContentPadding.roundToPx(),
            thickness = thicknessPx
        )
        visibleItems.items = emptyList()
        if (thumb == NO_SCROLLBAR_THUMB) return

        val x = if (layoutDirection == LayoutDirection.Rtl) 0f else size.width - thicknessPx
        drawRect(
            color = color,
            topLeft = Offset(x = x, y = scrollbarThumbOffset(thumb).toFloat()),
            size = Size(width = thicknessPx.toFloat(), height = scrollbarThumbLength(thumb).toFloat()),
            alpha = currentAlpha
        )
    }
}

/**
 * Reads the list's own row info in place for [computeScrollbarThumb].
 */
private class LazyListScrollbarItems : ScrollbarItems {
    var items: List<LazyListItemInfo> = emptyList()

    override val count: Int get() = items.size
    override fun index(position: Int): Int = items[position].index
    override fun offset(position: Int): Int = items[position].offset
    override fun size(position: Int): Int = items[position].size
}

private const val SCROLLBAR_FADE_DURATION_MILLIS = 250

/** Four times the hide delay, as the View list waits after its window becomes visible. */
private val SCROLLBAR_INITIAL_HIDE_DELAY = 1200.milliseconds
