/*
 * Copyright (C) 2024 The N's lab Open Source Project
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

import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.nlab.reminder.core.androidx.compose.ui.DelayedContent
import com.nlab.reminder.core.androidx.compose.ui.rememberUnsavedDelayedContentState
import com.nlab.reminder.core.designsystem.component.PlaneatLoading

/**
 * Blocks touches and back presses while a tag task is processing.
 *
 * The input is blocked at once. Only the loading is delayed, because most tasks finish quickly.
 *
 * @author Doohyun
 */
@Composable
internal fun TagProcessingDialog() {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        // Without dimming, a quick task does not flicker the screen. Setting the dim amount to 0 is not enough,
        // because the system still shows the system bar icons for a dimmed screen.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND) }
        Box(modifier = Modifier.size(36.dp)) {
            // A saved state could show the loading of the next task without the delay.
            DelayedContent(delayTimeMillis = 500, visibleState = rememberUnsavedDelayedContentState()) {
                PlaneatLoading()
            }
        }
    }
}
