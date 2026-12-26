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

package com.nlab.reminder.core.component.schedulelist.content

/**
 * Whether the toolbar shows the title: once the headline (index 0) is scrolled away.
 *
 * @author Thalys
 */
internal fun scheduleListToolbarTitleVisible(itemCount: Int, firstVisibleIndex: Int): Boolean =
    itemCount > 0 && firstVisibleIndex > 0

/**
 * The toolbar background alpha: 0 while the headline (index 0) is the first visible row, the scrolled fraction of
 * the headline padding (index 1) while it is the first visible row, and 1 after that. Null while the headline
 * padding is first but not measured yet (for example right after a rotation): the current alpha is kept.
 *
 * @param firstVisibleOffset how far the first visible row is scrolled past the top, in pixels.
 * @param firstVisibleSize the size of the first visible row, or 0 when it is not measured yet.
 * @author Thalys
 */
internal fun scheduleListToolbarBackgroundAlpha(
    firstVisibleIndex: Int,
    firstVisibleOffset: Int,
    firstVisibleSize: Int,
): Float? = when (firstVisibleIndex) {
    0 -> 0f
    1 -> if (firstVisibleSize <= 0) null else (firstVisibleOffset.toFloat() / firstVisibleSize).coerceIn(0f, 1f)
    else -> 1f
}
