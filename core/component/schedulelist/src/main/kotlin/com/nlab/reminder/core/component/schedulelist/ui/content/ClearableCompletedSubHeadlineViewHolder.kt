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

package com.nlab.reminder.core.component.schedulelist.ui.content

import com.nlab.reminder.core.designsystem.theme.PlaneatTheme

/**
 * @author Thalys
 */
internal class ClearableCompletedSubHeadlineViewHolder(
    private val binding: ComposeViewItemBinding,
    private val onClearClicked: () -> Unit
) : ScheduleAdapterItemViewHolder(binding.root) {
    fun bind(item: ScheduleListItem.ClearableCompletedSubHeadline) {
        binding.setContent {
            PlaneatTheme {
                ClearableCompletedScheduleItem(
                    completedScheduleCount = item.completedScheduleCount,
                    onClearClicked = onClearClicked,
                )
            }
        }
    }
}
