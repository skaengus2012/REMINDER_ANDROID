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

@file:OptIn(ExperimentalFoundationApi::class) // Change tracking lost @ExperimentalFoundationApi in 1.13; kept in case it has not.

package com.nlab.reminder.apps.spike.issue949

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.text.TextRange
import kotlin.math.max

/**
 * What [Spike949InputTransformation] needs from its field.
 *
 * @author Thalys
 */
internal interface Spike949TagHost {
    /** `F1`…`F5`, for the log. */
    val label: String

    /** 1 when the state starts with the sentinel space (`Prefix: Sentinel`), else 0. */
    val base: Int

    /** The field's tag model, in `TextFieldState` coordinates. */
    var tags: List<Spike949TagRange>

    /** The `TextFieldState.composition` read before the edit is applied (the buffer has no public flag for it). */
    fun currentComposition(): TextRange?

    /**
     * Called once per [Spike949InputTransformation] call with the rule taken ([action], first word `none`, `clamp`,
     * `sentinel-revert`, `partial-delete-revert`, `tag-replaced`, `space-confirm` or `remap`) and the rest of the line.
     * Logged always; shown in the readout unless the action is `none`, so selection-only calls do not hide the last
     * edit.
     */
    fun onInputAction(action: String, details: String)

    /** One log line, not shown in the readout. */
    fun log(message: String)
}

/**
 * The tag editing rules of the View field's `TextWatcher` (`ScheduleDetailsEditText.kt:102-201`), applied to
 * `TextFieldBuffer.changes` in this order (plan, Field behavior):
 * 0. No change (a selection-only call): Sentinel mode moves a selection start below `base` to `base` here, in the same
 *    edit (`:263-268`); the field's selection flow keeps the later clamp as a fallback.
 * 1. Sentinel mode: a change that touches `[0, base)` is reverted and the cursor goes to `base` (`:111-116`).
 * 2. Partial tag deletion (FR-2): a change that removes characters of a tag without removing the whole tag is reverted
 *    and the whole tag is selected (`:118-124, 141-147`).
 * 3. Typing over a tag (FR-3, #556): an insertion strictly inside a tag replaces the whole tag with the typed text,
 *    without tag style; the cursor goes after one character, more characters are selected (`:176-200`). Skipped when
 *    the insertion types a space after a non-space character, which rule 4 handles first, as the View checks the
 *    space (`:149-174`) before the tag style (`:176-200`).
 * 4. Space to confirm (FR-4): a new space anywhere in the inserted text, after a non-space character, re-parses the text
 *    after `base` into tags and rewrites it as `#name ` per tag; the cursor goes to the next space at or after the
 *    typed space (`:149-174`). A Korean commit and the space can arrive as one change, hence "anywhere".
 * 5. Otherwise the tag ranges are remapped through the changes.
 *
 * So a space typed strictly inside a tag confirms it like the View: the remapped tag grows over the space and
 * `#wo rk` becomes one tag (plan, N-3).
 *
 * Never merged.
 *
 * @author Thalys
 */
internal class Spike949InputTransformation(
    private val host: Spike949TagHost,
) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val originalTextForLog = originalText.toString()
        val originalSelectionForLog = originalSelection
        val composition = host.currentComposition()
        val changes = readChanges()
        val action = applyRules(base = host.base, tags = host.tags, changes = changes)
        host.onInputAction(
            action = action,
            details = "field=${host.label} orig=\"$originalTextForLog\" origSel=${originalSelectionForLog.describe()} " +
                "comp=${composition?.describe() ?: "none"} changes=$changes " +
                "text=\"${asCharSequence()}\" sel=${selection.describe()}",
        )
    }

    private fun TextFieldBuffer.readChanges(): List<Spike949Change> {
        val changeList = changes
        return List(changeList.changeCount) { index ->
            val range = changeList.getRange(index)
            val originalRange = changeList.getOriginalRange(index)
            Spike949Change(
                originalStart = originalRange.min,
                originalEnd = originalRange.max,
                newStart = range.min,
                newEnd = range.max,
            )
        }
    }

    private fun TextFieldBuffer.applyRules(
        base: Int,
        tags: List<Spike949TagRange>,
        changes: List<Spike949Change>,
    ): String {
        // 0. Selection-only call: clamp in the same edit in Sentinel mode.
        if (changes.isEmpty()) {
            val current = selection
            if (base > 0 && current.min < base) {
                val clamped = TextRange(base, max(base, current.max))
                selection = clamped
                return "clamp from=${current.describe()} to=${clamped.describe()}"
            }
            return ACTION_NONE
        }

        // 1. Sentinel protection.
        if (base > 0 && changes.any { it.originalStart < base }) {
            revertAllChanges()
            selection = TextRange(base)
            return "sentinel-revert"
        }

        // 2. Partial tag deletion.
        for (change in changes) {
            val tagRange = Spike949Tags.partialDeletion(tags, change.originalStart, change.originalEnd) ?: continue
            revertAllChanges()
            selection = TextRange(tagRange.start, tagRange.end)
            return "partial-delete-revert select=[${tagRange.start},${tagRange.end})"
        }

        // A space typed after a non-space character, for rule 4; rule 3 is skipped when there is one.
        val spacePosition = findTypedSpace(changes, base)

        // 3. Typing over a tag (#556).
        val single = changes.singleOrNull()
        if (single != null && single.isInsertion && spacePosition < 0) {
            val tag = Spike949Tags.tagStrictlyContaining(tags, single.originalStart)
            if (tag != null) {
                val inserted = asCharSequence().subSequence(single.newStart, single.newEnd).toString()
                // After the insertion the tag spans [tag.start, tag.end + inserted.length) in the buffer.
                replace(tag.start, tag.end + inserted.length, inserted)
                val insertedEnd = tag.start + inserted.length
                selection =
                    if (inserted.length > 1) TextRange(tag.start, insertedEnd)
                    else TextRange(insertedEnd)
                val shift = inserted.length - tag.length
                host.tags = tags.mapNotNull { other ->
                    when {
                        other == tag -> null
                        other.start >= tag.end -> Spike949TagRange(other.start + shift, other.end + shift)
                        else -> other
                    }
                }
                return "tag-replaced tag=[${tag.start},${tag.end}) by=\"$inserted\""
            }
        }
        if (changes.size > 1) {
            // Rule 3 handles one change only; with more, the tags are just remapped (logged so it can be spotted).
            host.log("input multi-change field=${host.label} count=${changes.size}")
        }

        // 4. Space to confirm.
        val remapped = Spike949Tags.remap(tags, changes)
        if (spacePosition >= 0) {
            val names = Spike949Tags.parse(asCharSequence(), base, remapped)
            if (names.isNotEmpty()) {
                val (formatted, ranges) = Spike949Tags.format(names, base)
                replace(base, length, formatted)
                val cursor = asCharSequence().indexOf(' ', startIndex = spacePosition).let { index ->
                    if (index == -1) length else index
                }
                selection = TextRange(cursor)
                host.tags = ranges
                return "space-confirm at=$spacePosition names=$names"
            }
        }

        // 5. Remap.
        host.tags = remapped
        return "remap"
    }

    /** The first new space after a non-space character at or after [base], or -1. */
    private fun TextFieldBuffer.findTypedSpace(changes: List<Spike949Change>, base: Int): Int {
        for (change in changes) {
            for (position in change.newStart until change.newEnd) {
                if (charAt(position) != ' ') continue
                val previous = position - 1
                if (previous >= base && charAt(previous) != ' ') return position
            }
        }
        return -1
    }
}

/** The action of a call with no change and nothing to clamp; logged but kept out of the readout. */
internal const val ACTION_NONE = "none"

internal fun TextRange.describe(): String = if (collapsed) "$start" else "$start..$end"
