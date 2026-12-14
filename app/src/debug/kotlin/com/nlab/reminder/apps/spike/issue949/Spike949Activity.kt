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

package com.nlab.reminder.apps.spike.issue949

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.designsystem.compose.theme.PlaneatTheme

/**
 * Debug-only entry point of the #949 spike. Never merged.
 *
 * Started with
 * `adb shell am start -n com.nlab.reminder.debug/com.nlab.reminder.apps.spike.issue949.Spike949Activity`.
 *
 * @author Thalys
 */
class Spike949Activity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PlaneatTheme {
                BasicText(
                    text = "Spike #949",
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PlaneatTheme.colors.bg1)
                        .statusBarsPadding()
                        .padding(12.dp),
                    style = PlaneatTheme.typography.bodySmall.copy(color = PlaneatTheme.colors.content1),
                )
            }
        }
    }
}
