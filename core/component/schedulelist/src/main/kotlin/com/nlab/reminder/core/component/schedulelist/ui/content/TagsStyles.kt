/*
 * Copyright (C) 2025 The N's lab Open Source Project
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

package com.nlab.reminder.core.component.schedulelist.ui.content

import android.content.Context
import android.graphics.Typeface
import android.text.Editable
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.CharacterStyle
import android.text.style.UpdateAppearance
import androidx.core.text.buildSpannedString
import androidx.core.text.inSpans
import com.nlab.reminder.core.android.content.getThemeColor
import com.nlab.reminder.core.component.displayformat.ui.tagDisplayText
import com.nlab.reminder.core.component.displayformat.ui.unwrapTagDisplayText
import com.nlab.reminder.core.data.model.Tag
import com.nlab.reminder.core.designsystem.theme.AttrIds
import com.nlab.reminder.core.kotlin.NonBlankString
import com.nlab.reminder.core.kotlin.trim
import com.nlab.reminder.core.kotlin.tryToNonBlankStringOrNull
import java.util.IdentityHashMap
import kotlin.math.max
import kotlin.math.min

/**
 * @author Thalys
 */
internal class TagStyleSpan(
    private val color: Int
) : CharacterStyle(), UpdateAppearance {
    /** The View list's tag span, coloured by the View theme. */
    constructor(context: Context) : this(context.getThemeColor(AttrIds.point_1_sub))

    override fun updateDrawState(tp: TextPaint) {
        tp.typeface = Typeface.create(tp.typeface, Typeface.BOLD)
        tp.color = color
    }
}

internal object TagStyleParser {
    /**
     * @return An array of TagStyleSpan, TagStyleSpan does not guarantee the applied text order.
     */
    fun findAppliedTagStyles(
        text: Spanned,
        start: Int,
        end: Int,
    ): Array<TagStyleSpan> = text.getSpans(start, end, TagStyleSpan::class.java)

    /**
     * @param output An IntArray with two sizes is required.
     */
    fun findAppliedTagStyleRange(
        text: Spanned,
        start: Int,
        end: Int,
        output: IntArray
    ) {
        val appliedSpans = text.getSpans(start, end, TagStyleSpan::class.java)
        if (appliedSpans.isEmpty()) {
            output[0] = -1
            output[1] = -1
            return
        }

        val sortedAppliedSpans = appliedSpans.sortedBy { text.getSpanStart(it) }

        // Prevent treating adjacent tags as a single drag selection when there is no whitespace between them.
        // E.g., "#Hello#World" should not be recognized as a single combined drag range.
        if (start == end && sortedAppliedSpans.size == 2) {
            val firstEnd = text.getSpanEnd(sortedAppliedSpans.first())
            val lastFirst = text.getSpanStart(sortedAppliedSpans.last())
            if (firstEnd == lastFirst && firstEnd == start) {
                output[0] = -1
                output[1] = -1
                return
            }
        }

        output[0] = text.getSpanStart(sortedAppliedSpans.first())
        output[1] = text.getSpanEnd(sortedAppliedSpans.last())
    }
}

/**
 * Writes tags as the detail field shows them: each tag text in a [TagStyleSpan], then a space.
 *
 * @param tagColor the tag colour (ARGB) of the Compose list (#962), which takes it from the Compose theme and does not
 * cache (its texts are built from plain values and a cache keyed by the tag list would also need the colour); null
 * for the View list, which colours from the View theme and caches by tag list identity.
 */
internal class TagsDisplayFormatter(private val tagColor: Int? = null) {
    private val cache = IdentityHashMap<List<Tag>, CharSequence>()

    fun format(context: Context, tags: List<Tag>): CharSequence =
        if (tagColor == null) cache.getOrPut(tags) { formatTexts(tags.map(::tagDisplayText)) { TagStyleSpan(context) } }
        else formatTexts(tags.map(::tagDisplayText)) { TagStyleSpan(tagColor) }

    /** Writes [tagTexts] (`#name`) in the Compose list's tag colour; the View list never calls it. */
    fun formatTexts(tagTexts: List<String>): CharSequence =
        formatTexts(tagTexts) { TagStyleSpan(checkNotNull(tagColor) { "Only the Compose list formats tag texts" }) }

    private inline fun formatTexts(tagTexts: List<String>, newSpan: () -> TagStyleSpan): CharSequence {
        val spans = Array(tagTexts.size) { index ->
            buildSpannedString {
                inSpans(newSpan()) { append(tagTexts[index]) }
                append(" ")
            }
        }
        return TextUtils.concat(*spans)
    }

    fun releaseCache() {
        cache.clear()
    }
}

internal object TagsDisplayParser {
    private val tagStyleParser = TagStyleParser

    fun parse(text: Spanned): List<NonBlankString> {
        val textLength = text.length
        val tagStyles = tagStyleParser.findAppliedTagStyles(
            text = text,
            start = 0,
            end = textLength
        )

        val tagRanges = ArrayList<IntRange>(tagStyles.size).apply {
            tagStyles.forEach { style ->
                val start = text.getSpanStart(style)
                val end = text.getSpanEnd(style)
                add(start..end)
            }
            sortBy { it.first }
        }

        val ret = mutableListOf<NonBlankString>()
        for (i in 0..tagRanges.size) {
            val cursor = tagRanges.getOrNull(i - 1)?.last ?: 0
            val range = tagRanges.getOrNull(i)

            val next = range?.first ?: textLength
            if (cursor < next) {
                parseTagNameFromRange(text, startIndex = cursor, endIndex = next)?.let { ret += it }
            }
            if (range != null) {
                parseTagNameFromRange(text, startIndex = range.first, endIndex = range.last)?.let { ret += it }
            }
        }
        return ret
    }

    private fun parseTagNameFromRange(
        text: CharSequence,
        startIndex: Int,
        endIndex: Int
    ): NonBlankString? = unwrapTagDisplayText(text.substring(startIndex = startIndex, endIndex = endIndex))
        .tryToNonBlankStringOrNull()
        ?.trim()
}

internal class PartialTagDeletionCapture {
    private val tagStyleParser = TagStyleParser
    private val appliedTagStyleRange = intArrayOf(-1, -1)

    var deletingTagStart: Int = -1
        private set
    var deletingTagEnd: Int = -1
        private set
    var textForRecovery: CharSequence? = null
        private set

    val isTried: Boolean get() = textForRecovery != null

    fun reset() {
        deletingTagStart = -1
        deletingTagEnd = -1
        textForRecovery = null
    }

    fun check(text: CharSequence?, start: Int, end: Int) {
        reset()
        if (text !is Spanned) return

        tagStyleParser.findAppliedTagStyleRange(
            text,
            start,
            end,
            output = appliedTagStyleRange
        )
        if (appliedTagStyleRange[0] == -1
            || appliedTagStyleRange[1] == -1
            || (start <= appliedTagStyleRange[0] && appliedTagStyleRange[1] <= end)
        ) return

        deletingTagStart = appliedTagStyleRange[0]
        deletingTagEnd = appliedTagStyleRange[1]
        textForRecovery = SpannableString(text)
    }
}

internal class TagStyleRemover {
    private val tagStyleParser = TagStyleParser

    fun remove(text: CharSequence?, start: Int, addedSize: Int): Result {
        if (text !is Editable) return Result.NotFound

        val end = start + addedSize
        for (style in tagStyleParser.findAppliedTagStyles(text, start, end)) {
            val spanStart = text.getSpanStart(style)
            val spanEnd = text.getSpanEnd(style)
            text.removeSpan(style)
            if (spanStart + addedSize != end) {
                return Result.InvalidStyle(
                    styleStart = spanStart,
                    styleEnd = spanEnd
                )
            }
            if (spanEnd > end) {
                text.setSpan(style, end, spanEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                return Result.StyleRemoved
            }
        }
        return Result.NotFound
    }

    sealed class Result {
        data object StyleRemoved : Result()
        data object NotFound : Result()
        data class InvalidStyle(val styleStart: Int, val styleEnd: Int) : Result()
    }
}

internal class TagSelectionAdjustHelper {
    private val tagStyleParser = TagStyleParser
    private val appliedTagStyleRange = intArrayOf(-1, -1)

    inline fun adjustSelectionToTagBounds(
        text: CharSequence?,
        selStart: Int,
        selEnd: Int,
        invokeWhenNewSelectionNeeded: (newSelStart: Int, newSelEnd: Int) -> Unit
    ) {
        if (text !is Spanned) return

        tagStyleParser.findAppliedTagStyleRange(
            text,
            selStart,
            selEnd,
            output = appliedTagStyleRange
        )
        val tagStart = appliedTagStyleRange[0].takeIf { it != -1 } ?: return
        val tagEnd = appliedTagStyleRange[1].takeIf { it != -1 } ?: return
        if (selStart == tagStart && selEnd == tagEnd) return
        if (selStart !in (tagStart + 1)..<tagEnd && selEnd !in (tagStart + 1)..<tagEnd) return

        invokeWhenNewSelectionNeeded(min(selStart, tagStart), max(selEnd, tagEnd))
    }
}