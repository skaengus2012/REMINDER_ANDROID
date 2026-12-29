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

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.FrameLayout

/**
 * The frame of the Compose list's detail field (#962): it takes every touch that its [ScheduleDetailsEditText] turns
 * down, the timing prefix that the field ignores, so a tap or a long press there does nothing, as in the View list.
 * Without it the touch goes on to the Compose row, which gives the title or the note the focus (#962 device check 7,
 * 8). Only the press is taken: a move still scrolls the list, as Compose lets a parent scroll an Android View's touch.
 *
 * @author Thalys
 */
internal class ScheduleListDetailFieldLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {
    val field: ScheduleDetailsEditText get() = getChildAt(0) as ScheduleDetailsEditText

    // Not clickable: the frame takes the touch only to keep it from the row, with nothing to announce or perform.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = true
}
