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

import androidx.compose.foundation.lazy.LazyListLayoutInfo

/**
 * The key of the item under [y] (the list's own pixels; the content padding before the first item is added), or
 * `null` when no item is there.
 */
internal fun LazyListLayoutInfo.scheduleListItemKeyAt(y: Float): String? {
    val itemY = y + viewportStartOffset
    return visibleItemsInfo
        .firstOrNull { itemY >= it.offset && itemY < it.offset + it.size }
        ?.key as? String
}
