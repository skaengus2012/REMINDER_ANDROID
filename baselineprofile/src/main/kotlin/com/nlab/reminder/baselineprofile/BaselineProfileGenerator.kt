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

package com.nlab.reminder.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the Baseline Profile and the Startup Profile of the app.
 * See `docs/guidelines/baseline-profile.md` for how to run it.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun startup() = baselineProfileRule.collect(
        packageName = PLANEAT_PACKAGE_NAME,
        includeInStartupProfile = true
    ) {
        pressHome()
        startAppAndWaitForHome()
    }

    // Kept apart from startup: only code that runs at startup belongs in the Startup Profile.
    @Test
    fun homeToAll() = baselineProfileRule.collect(
        packageName = PLANEAT_PACKAGE_NAME,
        includeInStartupProfile = false
    ) {
        pressHome()
        startAppAndWaitForHome()
        openAllFromHome()
    }
}
