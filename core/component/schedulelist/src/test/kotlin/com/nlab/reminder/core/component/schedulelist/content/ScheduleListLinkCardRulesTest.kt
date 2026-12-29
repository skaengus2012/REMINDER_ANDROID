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

import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class ScheduleListLinkCardRulesTest {
    @Test
    fun `Given a card width, When text width read, Then the start, the gap and the icon are left out`() {
        assertThat(scheduleListLinkCardTextWidth(cardWidth = 300, metrics = Metrics), equalTo(254))
    }

    @Test
    fun `Given a card narrower than the paddings, When text width read, Then it is 0`() {
        assertThat(scheduleListLinkCardTextWidth(cardWidth = 30, metrics = Metrics), equalTo(0))
    }

    @Test
    fun `Given the texts at the card width, When text start read, Then it is the text start`() {
        assertThat(scheduleListLinkCardTextStart(cardWidth = 300, textWidth = 254, metrics = Metrics), equalTo(10))
    }

    @Test
    fun `Given texts narrower than the card, When text start read, Then they are centred in the text space`() {
        assertThat(scheduleListLinkCardTextStart(cardWidth = 300, textWidth = 224, metrics = Metrics), equalTo(25))
    }

    @Test
    fun `Given texts wider than the text space, When text start read, Then they start before the text start`() {
        assertThat(scheduleListLinkCardTextStart(cardWidth = 270, textWidth = 234, metrics = Metrics), equalTo(5))
        assertThat(scheduleListLinkCardTextStart(cardWidth = 270, textWidth = 254, metrics = Metrics), equalTo(-5))
    }

    @Test
    fun `Given less space than the texts with a half pixel, When text start read, Then the offset is truncated towards 0`() {
        assertThat(scheduleListLinkCardTextStart(cardWidth = 270, textWidth = 315, metrics = Metrics), equalTo(-35))
        assertThat(scheduleListLinkCardTextStart(cardWidth = 270, textWidth = 225, metrics = Metrics), equalTo(10))
        assertThat(scheduleListLinkCardTextStart(cardWidth = 269, textWidth = 224, metrics = Metrics), equalTo(10))
    }

    @Test
    fun `Given more space than the texts with a half pixel, When text start read, Then the offset rounds up`() {
        assertThat(scheduleListLinkCardTextStart(cardWidth = 271, textWidth = 224, metrics = Metrics), equalTo(11))
        assertThat(scheduleListLinkCardTextStart(cardWidth = 273, textWidth = 224, metrics = Metrics), equalTo(12))
    }

    @Test
    fun `Given a thumbnail and a title, When placed, Then the title follows the thumbnail and the url follows both margins`() {
        assertThat(
            scheduleListLinkCardPlacementOf(
                cardWidth = 300,
                thumbnailHeight = 105,
                titleHeight = 19,
                urlHeight = 16,
                metrics = Metrics
            ),
            equalTo(
                ScheduleListLinkCardPlacement(
                    titleTop = 110,
                    urlTop = 131,
                    iconStart = 270,
                    iconTop = 129,
                    height = 157
                )
            )
        )
    }

    @Test
    fun `Given no title, When placed, Then the url sits 8 dp below the thumbnail`() {
        assertThat(
            scheduleListLinkCardPlacementOf(
                cardWidth = 300,
                thumbnailHeight = 105,
                titleHeight = null,
                urlHeight = 16,
                metrics = Metrics
            ),
            equalTo(
                ScheduleListLinkCardPlacement(
                    titleTop = null,
                    urlTop = 113,
                    iconStart = 270,
                    iconTop = 111,
                    height = 139
                )
            )
        )
    }

    @Test
    fun `Given no thumbnail, When placed, Then the title starts 5 dp below the card top`() {
        val placement = scheduleListLinkCardPlacementOf(
            cardWidth = 300,
            thumbnailHeight = null,
            titleHeight = 19,
            urlHeight = 16,
            metrics = Metrics
        )
        assertThat(placement.titleTop, equalTo(5))
        assertThat(placement.urlTop, equalTo(26))
    }

    @Test
    fun `Given no thumbnail and no title, When placed, Then the url sits 8 dp below the card top`() {
        val placement = scheduleListLinkCardPlacementOf(
            cardWidth = 300,
            thumbnailHeight = null,
            titleHeight = null,
            urlHeight = 16,
            metrics = Metrics
        )
        assertThat(placement.urlTop, equalTo(8))
        assertThat(placement.height, equalTo(34))
    }

    @Test
    fun `Given a url taller than the icon, When placed, Then the card ends below the url`() {
        val placement = scheduleListLinkCardPlacementOf(
            cardWidth = 300,
            thumbnailHeight = null,
            titleHeight = null,
            urlHeight = 30,
            metrics = Metrics
        )
        assertThat(placement.iconTop, equalTo(13))
        assertThat(placement.height, equalTo(46))
    }

    @Test
    fun `Given an icon an odd number of pixels taller than the url, When placed, Then the half pixel goes below the url`() {
        val placement = scheduleListLinkCardPlacementOf(
            cardWidth = 300,
            thumbnailHeight = null,
            titleHeight = null,
            urlHeight = 17,
            metrics = Metrics
        )
        assertThat(placement.iconTop, equalTo(7))
    }

    @Test
    fun `Given a url an odd number of pixels taller than the icon, When placed, Then the half pixel goes above the icon`() {
        val placement = scheduleListLinkCardPlacementOf(
            cardWidth = 300,
            thumbnailHeight = null,
            titleHeight = null,
            urlHeight = 21,
            metrics = Metrics
        )
        assertThat(placement.iconTop, equalTo(9))
    }

    @Test
    fun `Given the first width, When thumbnail height read, Then it is 35 percent rounded down`() {
        assertThat(scheduleListLinkThumbnailHeight(width = 301), equalTo(105))
    }

    @Test
    fun `Given a stored height, When the width changes, Then the stored height stays`() {
        val heights = ScheduleListLinkThumbnailHeights<String>()
        assertThat(heights.heightOf(key = "a", width = 300), equalTo(105))
        assertThat(heights.heightOf(key = "a", width = 270), equalTo(105))
        assertThat(heights.heightOf(key = "a", width = 500), equalTo(105))
    }

    @Test
    fun `Given two keys, When heights read, Then each keeps its own first width`() {
        val heights = ScheduleListLinkThumbnailHeights<String>()
        heights.heightOf(key = "a", width = 300)
        assertThat(heights.heightOf(key = "b", width = 200), equalTo(70))
        assertThat(heights.heightOf(key = "a", width = 200), equalTo(105))
    }

    @Test
    fun `Given a zero width, When height read, Then it is 0 and the next width decides`() {
        val heights = ScheduleListLinkThumbnailHeights<String>()
        assertThat(heights.heightOf(key = "a", width = 0), equalTo(0))
        assertThat(heights.heightOf(key = "a", width = 300), equalTo(105))
    }

    @Test
    fun `Given keys no longer shown, When retained, Then their heights are measured again`() {
        val heights = ScheduleListLinkThumbnailHeights<String>()
        heights.heightOf(key = "a", width = 300)
        heights.heightOf(key = "b", width = 300)
        heights.retain(keys = setOf("b"))
        assertThat(heights.heightOf(key = "a", width = 200), equalTo(70))
        assertThat(heights.heightOf(key = "b", width = 200), equalTo(105))
    }
}

/** Pixels at density 1, so each value reads as dp; the half-dp margins round up to 1 px as the View's dimensions. */
private val Metrics = ScheduleListLinkCardMetrics(
    textStart = 10,
    textEndGap = 6,
    iconSize = 20,
    iconEnd = 10,
    titleTop = 5,
    titleBottomMargin = 1,
    urlTopMargin = 1,
    urlTopWithoutTitle = 8,
    bottomPadding = 8,
)
