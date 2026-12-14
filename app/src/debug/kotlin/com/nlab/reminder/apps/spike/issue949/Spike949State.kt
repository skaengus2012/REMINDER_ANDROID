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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import java.time.Instant

/**
 * In-memory state of the #949 spike screen: the header switches, the prefix inputs and the five fields. Never merged.
 *
 * @param red the color of an overdue prefix (`red1`).
 * @param baselineShift the repeat symbol's shift, computed once from the display metrics.
 * @param openedAt when the screen was opened; the fixed triggers and `Entry: now` are relative to it.
 *
 * @author Thalys
 */
@Stable
internal class Spike949State(
    private val red: Color,
    val baselineShift: Spike949BaselineShift,
    private val openedAt: Instant = Instant.now(),
) {
    /** Fixed triggers of F1–F4, shared with the View seeder. */
    val timings: Map<Spike949FieldId, Spike949Timing> = createSpike949Timings(now = openedAt)

    var prefixMode: Spike949PrefixMode by mutableStateOf(Spike949PrefixMode.INSERT)
        private set
    var refreshMode: Spike949RefreshMode by mutableStateOf(Spike949RefreshMode.READ)
        private set
    var hapticMode: Spike949HapticMode by mutableStateOf(Spike949HapticMode.OQ9)
        private set
    var expandMode: Spike949ExpandMode by mutableStateOf(Spike949ExpandMode.ON)
        private set
    var shiftMode: Spike949ShiftMode by mutableStateOf(Spike949ShiftMode.COMPOSE)
        private set

    var completed: Boolean by mutableStateOf(false)
        private set
    var timeZone: Spike949TimeZoneOption by mutableStateOf(Spike949TimeZoneOption.SEOUL)
        private set
    var entry: Spike949EntryOption by mutableStateOf(Spike949EntryOption.NOW)
        private set
    var autoRefresh: Spike949AutoRefresh by mutableStateOf(Spike949AutoRefresh.OFF)
        private set

    var fields: List<Spike949FieldState> by mutableStateOf(createFields(Spike949PrefixMode.INSERT))
        private set
    var focusedFieldId: Spike949FieldId? by mutableStateOf<Spike949FieldId?>(null)
        private set

    var lastAction: String by mutableStateOf("-")
        private set
    var lastHaptic: String by mutableStateOf("-")
        private set
    var lastBlockedTap: String by mutableStateOf("-")
        private set
    var lastSave: String by mutableStateOf("-")
        private set
    var lastSeed: String by mutableStateOf("-")
        private set

    val focusedField: Spike949FieldState?
        get() = fields.firstOrNull { field -> field.id == focusedFieldId }

    val entryAt: Instant
        get() = openedAt.plus(entry.offset)

    /** The switch values, written into the `cfg` field of every log line. */
    val configLabel: String
        get() = listOf(
            prefixMode.label,
            refreshMode.label,
            hapticMode.label,
            expandMode.label,
            shiftMode.label,
        ).joinToString(separator = ",")

    /** The prefix inputs (FR-9). */
    val prefixInputsLabel: String
        get() = "done=${if (completed) "On" else "Off"} tz=${timeZone.label} entry=${entry.label} auto=${autoRefresh.label}"

    fun buildPrefix(timing: Spike949Timing): Spike949Prefix = buildSpike949Prefix(
        timing = timing,
        zone = timeZone.zoneId,
        entryAt = entryAt,
        completed = completed,
        red = red,
        baselineShiftMultiplier = baselineShift.multiplier(shiftMode),
    )

    /** Changes the base of F1–F4, so the fields are recreated. Call after the focus is cleared. */
    fun togglePrefixMode() {
        prefixMode = prefixMode.next()
        recreateFields(cause = "prefix")
    }

    fun toggleRefreshMode() {
        refreshMode = refreshMode.next()
        log("switch refresh=${refreshMode.label}")
    }

    fun toggleHapticMode() {
        hapticMode = hapticMode.next()
        log("switch haptic=${hapticMode.label}")
    }

    fun toggleExpandMode() {
        expandMode = expandMode.next()
        log("switch expand=${expandMode.label}")
    }

    fun toggleShiftMode() {
        shiftMode = shiftMode.next()
        logPrefixRefresh(cause = "shift")
    }

    fun toggleCompleted() {
        completed = completed.not()
        logPrefixRefresh(cause = "done")
    }

    fun cycleTimeZone(cause: String = "tz") {
        timeZone = timeZone.next()
        logPrefixRefresh(cause = cause)
    }

    fun toggleEntry() {
        entry = entry.next()
        logPrefixRefresh(cause = "entry")
    }

    fun toggleAutoRefresh() {
        autoRefresh = autoRefresh.next()
        log("switch auto=${autoRefresh.label}")
    }

    /** Restores the initial text and tags of every field. Call after the focus is cleared. */
    fun reset() {
        recreateFields(cause = "reset")
    }

    /** Parses every field into tag names, like `getCurrentTagTexts` (`ScheduleDetailsEditText.kt:207-214`). */
    fun save() {
        lastSave = fields.joinToString(separator = " ") { field -> "${field.label}=${field.parseTagNames()}" }
        log("save $lastSave")
    }

    fun onFieldFocusChanged(id: Spike949FieldId, isFocused: Boolean) {
        if (isFocused) {
            focusedFieldId = id
        } else if (focusedFieldId == id) {
            focusedFieldId = null
        }
    }

    /** An input transformation call, `action` first in the log and the readout; a `none` call is only logged. */
    fun onInputAction(action: String, details: String) {
        if (action.substringBefore(' ') != ACTION_NONE) lastAction = "$action $details"
        log("input action=$action $details")
    }

    fun onHaptic(description: String) {
        lastHaptic = description
        log(description)
    }

    fun onBlockedTap(description: String) {
        lastBlockedTap = description
        log(description)
    }

    fun onSeedResult(description: String) {
        lastSeed = description
        log(description)
    }

    fun log(message: String) {
        Spike949Log.log(message = message, cfg = configLabel)
    }

    private fun recreateFields(cause: String) {
        fields = createFields(prefixMode)
        focusedFieldId = null
        lastAction = "-"
        lastHaptic = "-"
        lastBlockedTap = "-"
        log("$cause fields recreated prefix=${prefixMode.label}")
    }

    private fun createFields(mode: Spike949PrefixMode): List<Spike949FieldState> =
        Spike949FieldId.entries.map { id ->
            val timing = timings[id]
            Spike949FieldState(
                id = id,
                // F5 has no prefix and is the insertion-mode control.
                base = if (timing == null) 0 else mode.base,
                timing = timing,
                app = this,
            )
        }

    private fun logPrefixRefresh(cause: String) {
        fields.forEach { field ->
            val prefix = field.prefix
            log("refresh cause=$cause field=${field.label} prefixLen=${prefix.length} prefix=\"${prefix.text}\" $prefixInputsLabel")
        }
    }
}

/**
 * One field: its `TextFieldState`, the tag model beside it (Q-2) and the latest text layout for the tap blocker.
 *
 * @author Thalys
 */
@Stable
internal class Spike949FieldState(
    val id: Spike949FieldId,
    override val base: Int,
    private val timing: Spike949Timing?,
    private val app: Spike949State,
) : Spike949TagHost {
    private val initial: Pair<String, List<Spike949TagRange>> = Spike949Tags.initial(groups = id.tagGroups, base = base)

    val textFieldState: TextFieldState = TextFieldState(initialText = initial.first)

    override val label: String
        get() = id.label

    override var tags: List<Spike949TagRange> by mutableStateOf(initial.second)

    /** The layout of the transformed text, from `onTextLayout`. */
    var layoutResult: TextLayoutResult? by mutableStateOf<TextLayoutResult?>(null)

    /** The prefix for the current switch values; reads snapshot state. */
    val prefix: Spike949Prefix
        get() = timing?.let(app::buildPrefix) ?: Spike949Prefix.Empty

    override fun currentComposition(): TextRange? = textFieldState.composition

    override fun onInputAction(action: String, details: String) {
        app.onInputAction(action = action, details = details)
    }

    fun parseTagNames(): List<String> = Spike949Tags.parse(text = textFieldState.text, base = base, tags = tags)

    override fun log(message: String) {
        app.log(message)
    }
}

internal enum class Spike949PrefixMode(val label: String, val base: Int) {
    INSERT(label = "Insert", base = 0),
    SENTINEL(label = "Sentinel", base = 1),
}

internal enum class Spike949RefreshMode(val label: String) {
    READ(label = "Read"),
    RECREATE(label = "Recreate"),
}

internal enum class Spike949HapticMode(val label: String) {
    OQ9(label = "OQ9"),
    VIEW(label = "View"),
    OFF(label = "Off"),
}

internal enum class Spike949ExpandMode(val label: String) {
    ON(label = "On"),
    GUARD(label = "Guard"),
    OFF(label = "Off"),
}

internal enum class Spike949AutoRefresh(val label: String) {
    OFF(label = "Off"),
    EVERY_3S(label = "3s"),
}

private inline fun <reified T : Enum<T>> T.next(): T {
    val values = enumValues<T>()
    return values[(ordinal + 1) % values.size]
}
