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

import kotlin.math.floor
import kotlin.math.max

/**
 * The fixed sizes of the link card (#966) in pixels, from `layout_schedule_adapter_item_content.xml`. Each dp is
 * rounded on its own, as the View's dimensions are.
 *
 * @property textStart the start of the link title and the url (10 dp).
 * @property textEndGap the gap between the url and the browser icon (6 dp).
 * @property iconSize the browser icon (20 dp).
 * @property iconEnd the gap between the icon and the card end (10 dp).
 * @property titleTop the gap above the link title (5 dp).
 * @property titleBottomMargin the link title's bottom margin (0.5 dp).
 * @property urlTopMargin the url's top margin below the link title (0.5 dp).
 * @property urlTopWithoutTitle the gap above the url without a link title (the View's `goneMarginTop`, 8 dp).
 * @property bottomPadding the space below the url and the icon (8 dp).
 *
 * @author Thalys
 */
internal data class ScheduleListLinkCardMetrics(
    val textStart: Int,
    val textEndGap: Int,
    val iconSize: Int,
    val iconEnd: Int,
    val titleTop: Int,
    val titleBottomMargin: Int,
    val urlTopMargin: Int,
    val urlTopWithoutTitle: Int,
    val bottomPadding: Int,
)

/**
 * Where the link card places its parts, in pixels from the card's top start. The thumbnail, when there is one, sits
 * at the top over the whole width; the texts start at [ScheduleListLinkCardMetrics.textStart].
 *
 * @property titleTop the top of the link title, or null without one.
 * @property urlTop the top of the url.
 * @property iconStart the start of the browser icon.
 * @property iconTop the top of the browser icon, centred on the url.
 * @property height the height of the card.
 *
 * @author Thalys
 */
internal data class ScheduleListLinkCardPlacement(
    val titleTop: Int?,
    val urlTop: Int,
    val iconStart: Int,
    val iconTop: Int,
    val height: Int,
)

/**
 * The width of the link title and the url in a card [cardWidth] wide: from the text start to the gap before the icon,
 * never below 0. The card computes it for its `textCardWidth` (#957), the target card width during the selection
 * transition, because the View keeps the texts at the target width then.
 */
internal fun scheduleListLinkCardTextWidth(cardWidth: Int, metrics: ScheduleListLinkCardMetrics): Int = with(metrics) {
    max(0, cardWidth - textStart - textEndGap - iconSize - iconEnd)
}

/**
 * The start of the link title and the url when they are laid out [textWidth] wide in a card [cardWidth] wide.
 *
 * During the selection transition (#957) the View fixes the texts at the width for the target card width, while their
 * start and end constraints stay at the text start and the gap before the icon with the default bias 0.5; so the
 * texts are centred in the text space of the current card width and may start before the text start (past the card
 * start, clipped by the card). Without a transition the two widths are equal and this is the text start. The offset
 * from the text start is rounded as ConstraintLayout's direct centring (`Direct.solveHorizontalCenterConstraints`):
 * half up when the free space is positive, truncated towards 0 when it is negative.
 */
internal fun scheduleListLinkCardTextStart(cardWidth: Int, textWidth: Int, metrics: ScheduleListLinkCardMetrics): Int {
    val freeSpace = scheduleListLinkCardTextWidth(cardWidth, metrics) - textWidth
    val offset = if (freeSpace > 0) (0.5f + freeSpace / 2f).toInt() else (freeSpace / 2f).toInt()
    return metrics.textStart + offset
}

/**
 * Places the link card as the View's ConstraintLayout does:
 * - The link title starts [ScheduleListLinkCardMetrics.titleTop] below the thumbnail, or below the card top without
 *   one (a gone view keeps its top).
 * - The link title and the url are a chain, so the title's bottom margin and the url's top margin add up. Without a
 *   title the url takes its `goneMarginTop`.
 * - The icon is centred on the url; an odd half pixel goes below, because the offset rounds half up as in
 *   ConstraintLayout. The card grows to hold the icon when it is taller than the url.
 *
 * @param thumbnailHeight the height of the thumbnail, or null without one.
 * @param titleHeight the height of the link title, or null without one.
 */
internal fun scheduleListLinkCardPlacementOf(
    cardWidth: Int,
    thumbnailHeight: Int?,
    titleHeight: Int?,
    urlHeight: Int,
    metrics: ScheduleListLinkCardMetrics,
): ScheduleListLinkCardPlacement {
    val bodyTop = thumbnailHeight ?: 0
    val linkTitleTop = bodyTop + metrics.titleTop
    val urlTop = if (titleHeight != null) {
        linkTitleTop + titleHeight + metrics.titleBottomMargin + metrics.urlTopMargin
    } else {
        bodyTop + metrics.urlTopWithoutTitle
    }
    val iconTop = urlTop + floor((urlHeight - metrics.iconSize) / 2f + 0.5f).toInt()
    return ScheduleListLinkCardPlacement(
        titleTop = if (titleHeight != null) linkTitleTop else null,
        urlTop = urlTop,
        iconStart = cardWidth - metrics.iconEnd - metrics.iconSize,
        iconTop = iconTop,
        height = max(urlTop + urlHeight, iconTop + metrics.iconSize) + metrics.bottomPadding
    )
}

/**
 * The thumbnail height for the first measured [width]: [ratio] of it, truncated, as the View's
 * `RatioLockedHeightImageView` computes it.
 */
internal fun scheduleListLinkThumbnailHeight(width: Int, ratio: Float = LINK_THUMBNAIL_HEIGHT_RATIO): Int =
    (width * ratio).toInt()

/**
 * The fixed thumbnail height of each row (#966): the height from the first width above 0 that a row's thumbnail was
 * measured with, kept while the list lives. A row scrolled out and in, a selection mode change (a narrower card) and
 * the drag mirror all get the same height. A recreated list measures again, as the View's new ViewHolders do.
 *
 * Read and written during measure. It is not snapshot state, because a write would invalidate the measure that wrote
 * it and a stored height never changes. Measure, prefetch and pausable composition run on the main thread, so a
 * plain map is enough.
 *
 * @author Thalys
 */
internal class ScheduleListLinkThumbnailHeights<K : Any>(private val ratio: Float = LINK_THUMBNAIL_HEIGHT_RATIO) {
    private val heights = HashMap<K, Int>()

    /** The height kept for [key], or the height for [width] kept from now on; 0 for a width of 0, which is not kept. */
    fun heightOf(key: K, width: Int): Int = heights[key] ?: if (width > 0) {
        scheduleListLinkThumbnailHeight(width = width, ratio = ratio).also { heights[key] = it }
    } else {
        0
    }

    /** Drops the heights of keys that are no longer shown. */
    fun retain(keys: Set<K>) {
        heights.keys.retainAll(keys)
    }
}

private const val LINK_THUMBNAIL_HEIGHT_RATIO = 0.35f
