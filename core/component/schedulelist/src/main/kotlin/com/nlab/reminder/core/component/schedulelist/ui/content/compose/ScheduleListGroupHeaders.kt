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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme

/**
 * A group header row, as `layout_schedule_adapter_list_group_header_default` in the View list. The list rows and
 * the sticky header both draw it; [horizontalPadding] is read once by the list. The texts carry the View ids as test
 * tags (`textview_title`, `textview_title_sub`), as the Maestro id contract asks.
 *
 * @author Thalys
 */
@Composable
internal fun GroupHeaderRow(
    title: String,
    subTitle: CharSequence,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.groupHeaderContainer(
            background = PlaneatTheme.colors.bg2,
            horizontalPadding = horizontalPadding
        )
    ) {
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp)
                .testTag("textview_title"),
            text = title,
            color = PlaneatTheme.colors.content1,
            style = PlaneatTheme.typography.titleLarge
        )
        HeaderText(
            text = subTitle,
            color = PlaneatTheme.colors.content2,
            style = PlaneatTheme.typography.bodyLarge,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("textview_title_sub")
        )
    }
}

/**
 * A sub group header row, as `layout_schedule_adapter_list_group_header_sub_default` in the View list. The list rows
 * and the sticky header both draw it; [horizontalPadding] is read once by the list.
 *
 * @author Thalys
 */
@Composable
internal fun SubGroupHeaderRow(
    title: CharSequence,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    HeaderText(
        text = title,
        color = PlaneatTheme.colors.content2,
        style = PlaneatTheme.typography.bodyLarge,
        modifier = modifier
            .groupHeaderContainer(
                background = PlaneatTheme.colors.bg2,
                horizontalPadding = horizontalPadding
            )
            .testTag("textview_title")
    )
}

private fun Modifier.groupHeaderContainer(background: Color, horizontalPadding: Dp): Modifier = this
    .fillMaxWidth()
    .background(background)
    .padding(horizontal = horizontalPadding, vertical = 5.dp)

/**
 * Keeps the styles of an [AnnotatedString]; any other text is shown as plain text, without wrapping it in a new
 * [AnnotatedString] on every composition.
 */
@Composable
private fun HeaderText(
    text: CharSequence,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    if (text is AnnotatedString) Text(text = text, modifier = modifier, color = color, style = style)
    else Text(text = text.toString(), modifier = modifier, color = color, style = style)
}
