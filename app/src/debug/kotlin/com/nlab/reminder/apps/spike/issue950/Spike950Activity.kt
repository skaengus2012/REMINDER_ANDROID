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

package com.nlab.reminder.apps.spike.issue950

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.nlab.reminder.core.designsystem.compose.theme.PlaneatTheme

/**
 * Debug-only entry point of the #950 spike. Never merged.
 *
 * Started with
 * `adb shell am start -n com.nlab.reminder.debug/com.nlab.reminder.apps.spike.issue950.Spike950Activity`.
 *
 * @author Thalys
 */
class Spike950Activity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PlaneatTheme {
                val state = remember { Spike950State() }
                Spike950Screen(state = state)
            }
        }
    }
}
