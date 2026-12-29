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

package com.nlab.reminder.core.component.schedulelist.content

import androidx.compose.ui.text.input.TextFieldValue
import com.nlab.reminder.core.component.schedulelist.ui.content.SimpleAdd
import com.nlab.reminder.core.kotlin.tryToNonBlankStringOrNull
import kotlin.math.max

/*
 * Rules of the Compose footer form and inline form (#963), taken from the View's `FormViewHolderDelegate`,
 * `FooterFormViewHolder` and `layout_schedule_adapter_item_form.xml`.
 */

/**
 * The plan a form adds when it loses focus, as the View builds it: the title as typed (not trimmed) and the note as
 * typed, empty when there is none. A blank title adds nothing. The header key is not known yet (a TODO in the View).
 */
internal fun scheduleListSimpleAddOf(title: String, note: String): SimpleAdd? {
    val nonBlankTitle = title.tryToNonBlankStringOrNull() ?: return null
    return SimpleAdd(headerKey = null, title = nonBlankTitle, note = note)
}

/**
 * The title when the note takes focus: a blank title, spaces only too, becomes [newPlanTitle] ("New plan") with the
 * cursor at the start, as the View's `setText`; any other title stays.
 */
internal fun scheduleListFormTitleOnNoteFocus(title: TextFieldValue, newPlanTitle: String): TextFieldValue =
    if (title.text.isBlank()) TextFieldValue(newPlanTitle) else title

/**
 * The height of a form (#963). The View's form is a `wrap_content` ConstraintLayout: the complete decoration and the
 * info button are [minHeight] (the touchable size) tall, the bottom line sits [lineMargin] below the last text (the
 * note, or the title while the note is gone) and is [lineHeight] tall. Without a line ([lineShown] false: `None`, both
 * lines gone) the margin does not count either.
 */
internal fun scheduleListFormHeight(
    minHeight: Int,
    lastTextBottom: Int,
    lineShown: Boolean,
    lineMargin: Int,
    lineHeight: Int,
): Int = max(minHeight, if (lineShown) lastTextBottom + lineMargin + lineHeight else lastTextBottom)

/**
 * Whether a part that hides after a wait (the note, the footer's bottom space) is shown: at once when its [target] is
 * on, and while the wait keeps it ([keptByWait], the last value the wait wrote), as the View's
 * `collectWithHiddenDebounce`, which shows at once and waits only to hide.
 */
internal fun scheduleListFormShownWithHideWait(target: Boolean, keptByWait: Boolean): Boolean = target || keptByWait
