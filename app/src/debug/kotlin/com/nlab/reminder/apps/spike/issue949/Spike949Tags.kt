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

import kotlin.math.max
import kotlin.math.min

/**
 * One confirmed tag, `#name` without the trailing space, as `[start, end)` in `TextFieldState` coordinates.
 *
 * @author Thalys
 */
internal data class Spike949TagRange(val start: Int, val end: Int) {
    val length: Int get() = end - start
}

/**
 * One entry of `TextFieldBuffer.changes`: `[originalStart, originalEnd)` in the original text was replaced by
 * `[newStart, newEnd)` in the changed text.
 */
internal data class Spike949Change(
    val originalStart: Int,
    val originalEnd: Int,
    val newStart: Int,
    val newEnd: Int,
) {
    val originalLength: Int get() = originalEnd - originalStart
    val newLength: Int get() = newEnd - newStart
    val isInsertion: Boolean get() = originalLength == 0 && newLength > 0

    override fun toString(): String = "[$originalStart,$originalEnd)->[$newStart,$newEnd)"
}

/**
 * The tag model of the #949 spike, kept beside each `TextFieldState` (Q-2), in plain Kotlin. Never merged.
 *
 * It mirrors the span-based helpers of the View field (`TagsStyles.kt`), where each tag is a
 * `SPAN_EXCLUSIVE_EXCLUSIVE` span: text inserted at a tag edge stays outside the tag.
 *
 * @author Thalys
 */
internal object Spike949Tags {
    /**
     * Maps [tags] through [changes] (sorted by position, not overlapping, as `TextFieldBuffer.ChangeList` gives them).
     * - A change before a tag shifts it; a change after it leaves it.
     * - An insertion at a tag edge stays outside the tag (exclusive span); an insertion strictly inside grows it.
     * - A change that removes or replaces any character of a tag drops the tag. The input transformation reverts
     *   partial deletions before this is reached, so only whole-tag removals and fallbacks end up here.
     */
    fun remap(tags: List<Spike949TagRange>, changes: List<Spike949Change>): List<Spike949TagRange> {
        if (changes.isEmpty()) return tags
        return tags.mapNotNull { tag ->
            val touched = changes.any { change ->
                change.originalLength > 0 &&
                    change.originalStart < tag.end &&
                    change.originalEnd > tag.start
            }
            if (touched) return@mapNotNull null

            var startDelta = 0
            var endDelta = 0
            for (change in changes) {
                val delta = change.newLength - change.originalLength
                // Start: anything ending at or before the start moves it, an insertion at the start included.
                if (change.originalEnd <= tag.start) startDelta += delta
                // End: an insertion at the end stays outside the tag, so only changes strictly before the end count.
                if (change.originalEnd < tag.end) endDelta += delta
            }
            Spike949TagRange(start = tag.start + startDelta, end = tag.end + endDelta)
                .takeIf { it.start < it.end }
        }
    }

    /**
     * The tags `Spanned.getSpans(start, end)` would return: for a cursor (`start == end`) every tag that contains or
     * touches it, for a range every tag that overlaps it without only touching it.
     */
    fun hits(tags: List<Spike949TagRange>, start: Int, end: Int): List<Spike949TagRange> =
        tags.filter { tag ->
            if (start == end) tag.start <= start && start <= tag.end
            else tag.start < end && tag.end > start
        }.sortedBy { it.start }

    /**
     * `TagStyleParser.findAppliedTagStyleRange` (`TagsStyles.kt:68-97`): the bounds from the first to the last tag
     * that [hits] returns, or null. A cursor on the boundary of two adjacent tags (`#a|#b`) gives null, so the two are
     * never treated as one range (OQ-6).
     */
    fun appliedRange(tags: List<Spike949TagRange>, start: Int, end: Int): Spike949TagRange? {
        val hits = hits(tags, start, end)
        if (hits.isEmpty()) return null
        if (start == end && hits.size == 2 && hits[0].end == hits[1].start && hits[0].end == start) return null
        return Spike949TagRange(start = hits.first().start, end = hits.last().end)
    }

    /**
     * `PartialTagDeletionCapture.check` (`TagsStyles.kt:182-200`): the tag range to select when the deletion
     * `[start, end)` removes characters of a tag without removing the whole tag, or null when the deletion is allowed.
     */
    fun partialDeletion(tags: List<Spike949TagRange>, start: Int, end: Int): Spike949TagRange? {
        if (start >= end) return null
        val range = appliedRange(tags, start, end) ?: return null
        return if (start <= range.start && range.end <= end) null else range
    }

    /** The tag that strictly contains [offset] (`tag.start < offset < tag.end`), as `TagStyleRemover` sees it. */
    fun tagStrictlyContaining(tags: List<Spike949TagRange>, offset: Int): Spike949TagRange? =
        tags.firstOrNull { it.start < offset && offset < it.end }

    /**
     * `TagSelectionAdjustHelper.adjustSelectionToTagBounds` (`TagsStyles.kt:239-259`): the selection after the
     * 500 ms expansion, or null when it stays. A cursor or selection end strictly inside a tag grows to the tag bounds;
     * a cursor on the boundary of two adjacent tags is not expanded.
     */
    fun expansion(tags: List<Spike949TagRange>, selectionStart: Int, selectionEnd: Int): Spike949TagRange? {
        val range = appliedRange(tags, selectionStart, selectionEnd) ?: return null
        if (selectionStart == range.start && selectionEnd == range.end) return null
        val inner = (range.start + 1) until range.end
        if (selectionStart !in inner && selectionEnd !in inner) return null
        return Spike949TagRange(start = min(selectionStart, range.start), end = max(selectionEnd, range.end))
    }

    /**
     * `TagsDisplayParser.parse` (`TagsStyles.kt:121-152`) on the text after [base]: each tag and each unstyled gap
     * between them is one name.
     *
     * One deliberate difference: the View trims the leading `#` before the whitespace
     * (`unwrapTagDisplayText(...).trim()`), and a gap always starts with the space after the previous tag, so typed
     * `#abc` after a tag becomes the name `#abc` there (shown as `##abc`). Here the whitespace is trimmed first, so
     * typed `#a#b` gives the name `a#b` (OQ-6) wherever it is typed.
     */
    fun parse(text: CharSequence, base: Int, tags: List<Spike949TagRange>): List<String> {
        val length = text.length
        val sorted = tags
            .filter { it.start >= base && it.end <= length && it.start < it.end }
            .sortedBy { it.start }
        val names = mutableListOf<String>()
        var cursor = base
        for (tag in sorted) {
            if (cursor < tag.start) nameOf(text, cursor, tag.start)?.let(names::add)
            nameOf(text, tag.start, tag.end)?.let(names::add)
            cursor = max(cursor, tag.end)
        }
        if (cursor < length) nameOf(text, cursor, length)?.let(names::add)
        return names
    }

    private fun nameOf(text: CharSequence, start: Int, end: Int): String? =
        text.subSequence(start, end).toString().trim().trimStart('#').trim().takeIf { it.isNotEmpty() }

    /**
     * `TagsDisplayFormatter.format` (`TagsStyles.kt:103-111`): `#name ` per tag. Returns the text and the tag ranges,
     * shifted by [base].
     */
    fun format(names: List<String>, base: Int): Pair<String, List<Spike949TagRange>> {
        val ranges = mutableListOf<Spike949TagRange>()
        val text = buildString {
            names.forEach { name ->
                val start = base + length
                append('#').append(name)
                ranges += Spike949TagRange(start = start, end = base + length)
                append(' ')
            }
        }
        return text to ranges
    }

    /**
     * The initial text of a field: groups separated by a space, the tags of one group adjacent, a space at the end
     * (`#a#b #c `). Returns the text after [base] characters of [sentinel] and the tag ranges.
     */
    fun initial(groups: List<List<String>>, base: Int, sentinel: Char = ' '): Pair<String, List<Spike949TagRange>> {
        val ranges = mutableListOf<Spike949TagRange>()
        val text = buildString {
            repeat(base) { append(sentinel) }
            groups.forEach { group ->
                group.forEach { name ->
                    val start = length
                    append('#').append(name)
                    ranges += Spike949TagRange(start = start, end = length)
                }
                append(' ')
            }
        }
        return text to ranges
    }

    /**
     * The text with each tag in brackets, the sentinel as `·` and the cursor as `|` (a range as `{` and `}`),
     * for the readout and the log: `·[#a][#b] [#c] 회|`.
     */
    fun describe(
        text: CharSequence,
        base: Int,
        tags: List<Spike949TagRange>,
        selectionStart: Int,
        selectionEnd: Int,
    ): String {
        val opens = tags.map { it.start }.toSet()
        val closes = tags.map { it.end }.toSet()
        val selStart = min(selectionStart, selectionEnd)
        val selEnd = max(selectionStart, selectionEnd)
        return buildString {
            for (index in 0..text.length) {
                if (index in closes) append(']')
                if (selStart == selEnd && index == selStart) append('|')
                if (selStart != selEnd && index == selStart) append('{')
                if (selStart != selEnd && index == selEnd) append('}')
                if (index in opens) append('[')
                if (index < text.length) {
                    val char = text[index]
                    append(if (index < base && char == ' ') '·' else char)
                }
            }
        }
    }
}
