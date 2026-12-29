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

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nlab.reminder.core.androidx.compose.ui.tooling.preview.ComponentPreviews
import com.nlab.reminder.core.component.schedulelist.R
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListLinkCardMetrics
import com.nlab.reminder.core.component.schedulelist.content.scheduleListLinkCardPlacementOf
import com.nlab.reminder.core.component.schedulelist.content.scheduleListLinkCardTextStart
import com.nlab.reminder.core.component.schedulelist.content.scheduleListLinkCardTextWidth
import com.nlab.reminder.core.designsystem.theme.DrawableIds
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme
import com.nlab.reminder.core.translation.StringIds
import kotlin.math.max

/**
 * The link card of a Content row (#966), the View's `card_link`: an optional thumbnail, the link title when the
 * metadata has one, and the url with the browser icon. Placement comes from [scheduleListLinkCardPlacementOf].
 *
 * The MaterialCardView draws its stroke over its content, which is not inset, and clips it to the corners; so does
 * the border here. TalkBack reads the card as one "Open link" element, as #966 asks. The View sets the same label but
 * leaves its link title and url accessible (`blocksDescendants` blocks input focus only; only the thumbnail and the
 * icon are not important for accessibility). It has no click (#932 D2).
 *
 * @param thumbnailHeight the fixed thumbnail height for the card width; see `ScheduleListLinkThumbnailHeights`.
 * @param textCardWidth the card width the link title and the url are laid out for, or null for the card's own width.
 * During the selection transition (#957) the row passes the target card width, as the View fixes the texts at the
 * target width: their constraints then stay the same while the card width animates, so they are not measured again
 * every frame, and they are centred in the current text space ([scheduleListLinkCardTextStart]), as the View's.
 * @param thumbnailCardWidth the card width the thumbnail height is taken from, or null for the card's own width. The
 * row passes the card width outside selection mode (#957), so a row first measured in selection mode, as after the
 * screen is recreated there, gets the same thumbnail height as the View's.
 *
 * @author Thalys
 */
@Composable
internal fun ScheduleListLinkCard(
    url: String,
    title: String?,
    imageUrl: String?,
    thumbnailHeight: (width: Int) -> Int,
    modifier: Modifier = Modifier,
    textCardWidth: (() -> Int)? = null,
    thumbnailCardWidth: (() -> Int)? = null,
) {
    val label = stringResource(StringIds.content_description_open_link)
    // Once per density, not on every measure: the card measures every frame while its width animates (#957).
    val density = LocalDensity.current
    val metrics = remember(density) { density.linkCardMetrics() }
    // Whole pixels, as the View's strokeWidth (getDimensionPixelSize): 0.5 dp is 1 px on a 420 dpi screen, where a
    // 1.3 px stroke would be drawn over two pixels and look darker.
    val strokeWidth = remember(density) { with(density) { pixelSize(CardStrokeWidth).toDp() } }
    Layout(
        modifier = modifier
            .clip(CardShape)
            .background(PlaneatTheme.colors.bg2Card)
            .border(width = strokeWidth, color = PlaneatTheme.colors.bgLine1, shape = CardShape)
            .clearAndSetSemantics {
                testTag = "card_link"
                contentDescription = label
            },
        content = {
            if (imageUrl != null) {
                LinkThumbnail(imageUrl = imageUrl, modifier = Modifier.layoutId(LinkCardSlot.Thumbnail))
            }
            if (title != null) {
                Text(
                    text = title,
                    // Paragraph direction from the text, as the View TextView (FIRST_STRONG): a Latin or Hangul
                    // title stays left-aligned under an RTL layout.
                    style = PlaneatTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        textDirection = TextDirection.Content
                    ),
                    color = PlaneatTheme.colors.content1,
                    modifier = Modifier.layoutId(LinkCardSlot.Title)
                )
            }
            // One line with an end ellipsis, as the View's `singleLine`: no soft wrap, so a long url is cut at the
            // last character that fits rather than at a break opportunity.
            Text(
                text = url,
                style = PlaneatTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                color = PlaneatTheme.colors.content2,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.layoutId(LinkCardSlot.Url)
            )
            Image(
                painter = painterResource(DrawableIds.ic_open_browser),
                contentDescription = null,
                colorFilter = ColorFilter.tint(PlaneatTheme.colors.content1),
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.layoutId(LinkCardSlot.Icon)
            )
        }
    ) { measurables, constraints ->
        require(constraints.hasBoundedWidth) { "The link card needs a bounded width." }
        val cardWidth = constraints.maxWidth
        val textWidth = scheduleListLinkCardTextWidth(
            cardWidth = textCardWidth?.invoke() ?: cardWidth,
            metrics = metrics
        )
        val textStart = scheduleListLinkCardTextStart(cardWidth = cardWidth, textWidth = textWidth, metrics = metrics)
        val textConstraints = Constraints.fixedWidth(textWidth)
        fun measure(id: LinkCardSlot, measureConstraints: Constraints): Placeable? =
            measurables.firstOrNull { it.layoutId == id }?.measure(measureConstraints)

        val thumbnail = measurables.firstOrNull { it.layoutId == LinkCardSlot.Thumbnail }
            ?.measure(Constraints.fixed(cardWidth, thumbnailHeight(thumbnailCardWidth?.invoke() ?: cardWidth)))
        val titleText = measure(LinkCardSlot.Title, textConstraints)
        val urlText = measure(LinkCardSlot.Url, textConstraints)
        val icon = measure(LinkCardSlot.Icon, Constraints.fixed(metrics.iconSize, metrics.iconSize))
        val placement = scheduleListLinkCardPlacementOf(
            cardWidth = cardWidth,
            thumbnailHeight = thumbnail?.height,
            titleHeight = titleText?.height,
            urlHeight = urlText?.height ?: 0,
            metrics = metrics
        )
        layout(cardWidth, placement.height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            thumbnail?.placeRelative(x = 0, y = 0)
            if (titleText != null && placement.titleTop != null) {
                titleText.placeRelative(x = textStart, y = placement.titleTop)
            }
            urlText?.placeRelative(x = textStart, y = placement.urlTop)
            icon?.placeRelative(x = placement.iconStart, y = placement.iconTop)
        }
    }
}

/**
 * The View's `imageview_bg_link_thumbnail`: centre crop over `bg_placeholder_1`, with `ic_schedule_link_error` tinted
 * `content_2` while loading and on error, and a 250 ms crossfade.
 *
 * The request is kept per url, so while the row stays composed (recomposition, completion or selection changes) the
 * painter never requests again; the size is resolved once, so a narrower card in selection mode does not reload.
 * When the row scrolls back in, the memory cache is read before the first draw and Coil skips the crossfade for a
 * memory cache result, so there is no placeholder frame.
 */
@Composable
private fun LinkThumbnail(
    imageUrl: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val request = remember(context, imageUrl) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .crossfade(THUMBNAIL_CROSSFADE_MILLIS)
            .build()
    }
    val placeholder = rememberTintedPainter(
        painter = painterResource(R.drawable.ic_schedule_link_error),
        tint = PlaneatTheme.colors.content2
    )
    AsyncImage(
        model = request,
        contentDescription = null,
        placeholder = placeholder,
        error = placeholder,
        contentScale = ContentScale.Crop,
        modifier = modifier.background(PlaneatTheme.colors.bgPlaceHolder1)
    )
}

@Composable
private fun rememberTintedPainter(painter: Painter, tint: Color): Painter =
    remember(painter, tint) { TintedPainter(painter = painter, tint = tint) }

/**
 * Draws [painter] tinted with [tint], as the View's `setTint` on the placeholder drawable. `AsyncImage`'s own colour
 * filter would tint the loaded image too. The alpha is kept, because the crossfade fades the placeholder through it.
 */
private class TintedPainter(
    private val painter: Painter,
    tint: Color,
) : Painter() {
    private val tintFilter = ColorFilter.tint(tint)
    // A plain field: draw() calls applyAlpha() and then onDraw() in the same call, so nothing needs to observe it.
    private var drawAlpha: Float = 1f

    override val intrinsicSize: Size get() = painter.intrinsicSize

    override fun applyAlpha(alpha: Float): Boolean {
        drawAlpha = alpha
        return true
    }

    override fun DrawScope.onDraw() {
        with(painter) { draw(size = size, alpha = drawAlpha, colorFilter = tintFilter) }
    }
}

private enum class LinkCardSlot { Thumbnail, Title, Url, Icon }

/** Each dp rounded on its own, and a margin above 0 never below 1 px, as the View's `getDimensionPixelSize`. */
private fun Density.linkCardMetrics() = ScheduleListLinkCardMetrics(
    textStart = pixelSize(10.dp),
    textEndGap = pixelSize(6.dp),
    iconSize = pixelSize(20.dp),
    iconEnd = pixelSize(10.dp),
    titleTop = pixelSize(5.dp),
    titleBottomMargin = pixelSize(0.5.dp),
    urlTopMargin = pixelSize(0.5.dp),
    urlTopWithoutTitle = pixelSize(8.dp),
    bottomPadding = pixelSize(8.dp),
)

private fun Density.pixelSize(dp: Dp): Int = max(1, dp.roundToPx())

// From layout_schedule_adapter_item_content.xml.
private val CardShape = RoundedCornerShape(8.dp)
private val CardStrokeWidth = 0.5.dp
private const val THUMBNAIL_CROSSFADE_MILLIS = 250

@ComponentPreviews
@Composable
private fun ScheduleListLinkCardPreview() {
    PlaneatTheme {
        Column(modifier = Modifier.width(300.dp)) {
            ScheduleListLinkCard(
                url = "https://www.example.com/a/very/long/path/that/does/not/fit/on/one/line",
                title = "Example title",
                imageUrl = "https://www.example.com/image.png",
                thumbnailHeight = { width -> width * 35 / 100 }
            )
            ScheduleListLinkCard(
                url = "https://www.example.com",
                title = null,
                imageUrl = null,
                thumbnailHeight = { 0 }
            )
        }
    }
}
