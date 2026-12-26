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

package com.nlab.reminder.apps.maestro

import java.util.Locale
import kotlin.time.Instant

/**
 * Debug only: plans that the Maestro baseline (`maestro/`, #951) adds through [MaestroSeedReceiver], because no screen
 * of the app adds tags or a timing yet. Each fixture is looked up by [key].
 *
 * Migration tooling for #932: #969 decides whether to delete it with `maestro/`.
 *
 * @author Thalys
 */
internal enum class MaestroSeedFixture(val key: String, val plans: List<MaestroSeedPlan>) {
    /**
     * The H area (timing and tag field): `H-TAG` has two tags and no timing; `H-TIME` has one tag and a timing in the
     * past, so its details line starts with the overdue timing prefix. The details field takes focus only when the plan
     * has a tag, so both have one.
     */
    Tags(
        key = "tags",
        plans = listOf(
            MaestroSeedPlan(title = "H-TAG", tagNames = listOf("alpha", "beta")),
            MaestroSeedPlan(
                title = "H-TIME",
                tagNames = listOf("gamma"),
                triggerAt = Instant.parse("2026-01-01T00:00:00Z")
            ),
        )
    ),

    /** The M area (focus and IME scroll): 20 plain plans, `M-01` to `M-20`, enough to scroll the list. */
    ManyPlans(
        key = "many",
        plans = (1..20).map { MaestroSeedPlan(title = String.format(Locale.ROOT, "M-%02d", it)) }
    );

    companion object {
        fun of(key: String?): MaestroSeedFixture? = entries.firstOrNull { it.key == key }
    }
}

/**
 * One plan of a [MaestroSeedFixture]. A non-null [triggerAt] gives the plan a date-and-time timing without repeat.
 */
internal data class MaestroSeedPlan(
    val title: String,
    val tagNames: List<String> = emptyList(),
    val triggerAt: Instant? = null,
)
