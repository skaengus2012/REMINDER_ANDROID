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

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.TextFieldValue

/**
 * In-memory state of the #950 spike screen. Never merged.
 *
 * @author Thalys
 */
@Stable
internal class Spike950State {
    var rows: List<Spike950RowState> by mutableStateOf(createSpike950Rows())
        private set

    var rendering: Spike950Rendering by mutableStateOf(Spike950Rendering.FIELD)
    var detector: Spike950Detector by mutableStateOf(Spike950Detector.MAIN)
    var disableMode: Spike950DisableMode by mutableStateOf(Spike950DisableMode.DISABLED)
    var rowBringIntoView: Boolean by mutableStateOf(false)

    var focusedRowId: Int? by mutableStateOf<Int?>(null)
        private set
    var focusedField: Spike950Field? by mutableStateOf<Spike950Field?>(null)
        private set

    /**
     * Incremented on every focus gain of a title or note, so the scroll logger can start a new run
     * even when the same field gains focus again.
     */
    var focusGeneration: Int by mutableIntStateOf(0)
        private set

    var draggingRowId: Int? by mutableStateOf<Int?>(null)
        private set
    var dragOffsetY: Float by mutableFloatStateOf(0f)
        private set

    var lastScrollSummary: String by mutableStateOf("-")
    private var scrollRunCount: Int = 0

    /** The current switch values, written into the `cfg` field of every log line. */
    val configLabel: String
        get() = listOf(
            rendering.label,
            detector.label,
            disableMode.label,
            if (rowBringIntoView) "bivOn" else "bivOff"
        ).joinToString(separator = ",")

    /** `cursor` or `range` for the focused field, `-` when nothing is focused. */
    val focusedSelectionLabel: String
        get() {
            val row = rows.firstOrNull { it.id == focusedRowId } ?: return "-"
            val value = when (focusedField) {
                Spike950Field.TITLE -> row.title
                Spike950Field.NOTE -> row.note
                null -> return "-"
            }
            return if (value.selection.collapsed) "cursor" else "range"
        }

    fun toggleRendering() {
        rendering = when (rendering) {
            Spike950Rendering.FIELD -> Spike950Rendering.SWAP
            Spike950Rendering.SWAP -> Spike950Rendering.FIELD
        }
    }

    fun toggleDetector() {
        detector = when (detector) {
            Spike950Detector.MAIN -> Spike950Detector.INITIAL
            Spike950Detector.INITIAL -> Spike950Detector.MAIN
        }
    }

    fun toggleDisableMode() {
        disableMode = when (disableMode) {
            Spike950DisableMode.DISABLED -> Spike950DisableMode.READ_ONLY
            Spike950DisableMode.READ_ONLY -> Spike950DisableMode.DISABLED
        }
    }

    fun toggleRowBringIntoView() {
        rowBringIntoView = !rowBringIntoView
    }

    fun onFieldFocusChanged(rowId: Int, field: Spike950Field, isFocused: Boolean) {
        if (isFocused) {
            focusedRowId = rowId
            focusedField = field
            focusGeneration++
        } else if (focusedRowId == rowId && focusedField == field) {
            focusedRowId = null
            focusedField = null
        }
    }

    fun startDrag(rowId: Int) {
        draggingRowId = rowId
        dragOffsetY = 0f
    }

    fun dragBy(deltaY: Float) {
        dragOffsetY += deltaY
    }

    fun endDrag() {
        draggingRowId = null
        dragOffsetY = 0f
    }

    fun nextScrollRun(): Int {
        scrollRunCount++
        return scrollRunCount
    }

    /** Restores the dummy items. Call after the focus is cleared. */
    fun reset() {
        rows = createSpike950Rows()
        endDrag()
    }
}

/**
 * One row of the spike list. Title and note are held as [TextFieldValue] so the selection
 * (cursor vs range) can be read for the drag gate.
 */
@Stable
internal class Spike950RowState(
    val id: Int,
    initialTitle: String,
    initialNote: String,
) {
    var title: TextFieldValue by mutableStateOf(TextFieldValue(text = initialTitle))
    var note: TextFieldValue by mutableStateOf(TextFieldValue(text = initialNote))

    /** Swap rendering only: true while the row shows text fields instead of plain text. */
    var editing: Boolean by mutableStateOf(false)

    val hasRangeSelection: Boolean
        get() = title.selection.collapsed.not() || note.selection.collapsed.not()
}

internal enum class Spike950Rendering(val label: String) {
    FIELD(label = "Field"),
    SWAP(label = "Swap"),
}

internal enum class Spike950Detector(val label: String) {
    MAIN(label = "Main"),
    INITIAL(label = "Initial"),
}

internal enum class Spike950DisableMode(val label: String) {
    DISABLED(label = "enabledFalse"),
    READ_ONLY(label = "readOnly"),
}

internal enum class Spike950Field(val label: String) {
    TITLE(label = "title"),
    NOTE(label = "note"),
}

/**
 * The dummy items. Keep these strings in sync with the device test procedure in
 * docs/spec/issue950/plan.md, which asks the user to enter the same items in the All screen.
 */
private fun createSpike950Rows(): List<Spike950RowState> = (1..20).map { id ->
    Spike950RowState(
        id = id,
        initialTitle = SPIKE950_TITLES[id] ?: "Item %02d".format(id),
        initialNote = SPIKE950_NOTES[id].orEmpty(),
    )
}

private val SPIKE950_TITLES: Map<Int, String> = mapOf(
    10 to "Item 10 has a long title that wraps onto a second line",
)

private val SPIKE950_NOTES: Map<Int, String> = mapOf(
    4 to "A one-line note",
    7 to "Line one\nLine two\nLine three",
    14 to "First line\nSecond line",
)
