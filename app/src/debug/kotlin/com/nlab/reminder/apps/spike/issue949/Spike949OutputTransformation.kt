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

@file:OptIn(ExperimentalFoundationApi::class) // addStyle in an OutputTransformation; kept in case 1.13.1 still marks it.

package com.nlab.reminder.apps.spike.issue949

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.text.SpanStyle

/**
 * Shows the timing prefix before the tags and draws the prefix and tag styles (FR-5, FR-6). Never merged.
 * - `Prefix: Insert` ([base] 0): the prefix is inserted at 0.
 * - `Prefix: Sentinel` ([base] 1): the sentinel space at 0 is replaced by the prefix.
 *
 * Styles are added after the text is final, because styles added in an `OutputTransformation` are not tracked
 * across later edits of the buffer (`TextFieldBuffer.addStyle`). Every range is checked against the buffer, since
 * the tag model and the text can be read in different snapshots for a moment, and `addStyle` throws on a range
 * outside the text.
 *
 * How a prefix refresh reaches the field (Q-4) is decided by the caller through [prefix]:
 * - `Refresh: Read`: one instance whose [prefix] reads snapshot state, so the output is recomputed in place.
 * - `Refresh: Recreate`: a new instance per prefix, whose [prefix] returns the captured value.
 *
 * Nothing here writes state: the transformation runs while the output text is being derived.
 *
 * @author Thalys
 */
internal class Spike949OutputTransformation(
    private val base: Int,
    private val tagStyle: SpanStyle,
    private val tags: () -> List<Spike949TagRange>,
    private val prefix: () -> Spike949Prefix,
) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val currentPrefix = prefix()
        val currentTags = tags()
        val prefixLength = currentPrefix.length

        // Offset from TextFieldState coordinates to the transformed text.
        val offset = when {
            prefixLength == 0 -> 0
            base > 0 && length >= base && charAt(0) == ' ' -> {
                replace(0, base, currentPrefix.text)
                prefixLength - base
            }

            else -> {
                insert(0, currentPrefix.text)
                prefixLength
            }
        }

        currentPrefix.styles.forEach { prefixStyle ->
            if (prefixStyle.start in 0..prefixStyle.end && prefixStyle.end <= prefixLength) {
                addStyle(prefixStyle.style, prefixStyle.start, prefixStyle.end)
            }
        }
        currentTags.forEach { tag ->
            val start = tag.start + offset
            val end = tag.end + offset
            if (start >= prefixLength && start < end && end <= length) {
                addStyle(tagStyle, start, end)
            }
        }
    }
}
