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

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

internal const val PLANEAT_PACKAGE_NAME = "com.nlab.reminder"

private const val UI_TIMEOUT_MILLIS = 30_000L // CI renders with a software GPU, which is much slower than a phone.

/**
 * Texts that the journeys look for, in every language that `core:translation` supports.
 * This module cannot read the resources of the app, so update these together with `strings.xml`.
 */
private enum class PlaneatText(vararg translations: String) {
    HomeCategoryHeader("나의 할일", "My Todo"),
    All("전체", "All");

    val pattern: Pattern = translations
        .joinToString(separator = "|") { Pattern.quote(it) }
        .let(Pattern::compile)
}

/** Starts the app and waits until Home shows its contents, not only the loading state. */
internal fun MacrobenchmarkScope.startAppAndWaitForHome() {
    startActivityAndWait()
    waitFor(planeatText(PlaneatText.HomeCategoryHeader))
}

/** Opens the All screen from Home and waits until its list is drawn. */
internal fun MacrobenchmarkScope.openAllFromHome() {
    waitFor(planeatText(PlaneatText.All)).click()
    // The toolbar appears before the list, and Home still shows the same text during the transition. So wait for the
    // headline inside the list. Change this selector when the list moves to Compose (#968).
    waitFor(
        By.pkg(PLANEAT_PACKAGE_NAME)
            .clazz("androidx.recyclerview.widget.RecyclerView")
            .hasDescendant(planeatText(PlaneatText.All))
    )
    device.waitForIdle()
}

private fun planeatText(text: PlaneatText): BySelector = By.pkg(PLANEAT_PACKAGE_NAME).text(text.pattern)

/** Fails when [selector] matches nothing, so that a changed screen cannot silently produce a smaller profile. */
private fun MacrobenchmarkScope.waitFor(selector: BySelector): UiObject2 =
    checkNotNull(device.wait(Until.findObject(selector), UI_TIMEOUT_MILLIS)) {
        "$selector did not appear in $UI_TIMEOUT_MILLIS ms. Update the journey if the screen has changed."
    }
