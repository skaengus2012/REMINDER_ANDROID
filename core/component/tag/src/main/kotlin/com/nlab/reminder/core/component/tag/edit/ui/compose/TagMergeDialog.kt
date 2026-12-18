/*
 * Copyright (C) 2025 The N's lab Open Source Project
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

package com.nlab.reminder.core.component.tag.edit.ui.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.androidx.compose.ui.tooling.preview.ComponentPreviews
import com.nlab.reminder.core.component.displayformat.ui.tagDisplayText
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.data.model.TagId
import com.nlab.reminder.core.designsystem.component.PlaneatDialog
import com.nlab.reminder.core.designsystem.theme.PlaneatTheme
import com.nlab.reminder.core.kotlin.toNonBlankString
import com.nlab.reminder.core.translation.StringIds

/**
 * @author Doohyun
 */
@Composable
internal fun TagMergeDialog(
    fromTag: Tag,
    toTag: Tag,
    onDismissRequested: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    PlaneatDialog(onDismissRequest = onDismissRequested) {
        Column(
            modifier = Modifier.width(250.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                modifier = Modifier.padding(start = 15.dp, top = 15.dp, end = 15.dp),
                text = stringResource(StringIds.title_tag_merge_dialog),
                style = PlaneatTheme.typography
                    .bodyLarge
                    .copy(fontWeight = FontWeight.Bold),
                color = PlaneatTheme.colors.content1
            )
            Text(
                modifier = Modifier.padding(start = 15.dp, top = 2.5.dp, end = 15.dp, bottom = 15.dp),
                text = stringResource(
                    StringIds.content_tag_merge_dialog,
                    tagDisplayText(fromTag),
                    tagDisplayText(toTag)
                ),
                style = PlaneatTheme.typography.bodySmall,
                color = PlaneatTheme.colors.content1,
                textAlign = TextAlign.Center
            )
            TagDialogButtons(
                onCancel = onCancel,
                onConfirm = onConfirm
            )
        }
    }
}

@ComponentPreviews
@Composable
private fun TagMergeDialogPreview() {
    PlaneatTheme {
        Box(modifier = Modifier.size(300.dp)) {
            TagMergeDialog(
                fromTag = Tag(
                    id = TagId(rawId = 1),
                    name = "A".toNonBlankString()
                ),
                toTag = Tag(
                    id = TagId(rawId = 2),
                    name = "B".toNonBlankString()
                ),
                onDismissRequested = {},
                onCancel = {},
                onConfirm = {}
            )
        }
    }
}