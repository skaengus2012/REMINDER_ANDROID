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

import android.util.Log

/**
 * Logcat output of the #949 spike. Never merged.
 *
 * Every line ends with `cfg=<Prefix>,<Refresh>,<Haptic>,<Expand>,<Shift>`, so a run can be filtered with
 * `adb logcat -s Spike949` and each line read with the switch values it ran with. Line kinds:
 * ```
 * input   action=<rule> field=<F> orig="<text>" origSel=<s> comp=<range|none> changes=[<orig>)->[<new>) text="<text>" sel=<s>
 * input   multi-change field=<F> count=<n>
 * state   field=<F> text="<·[#tag] text|>" sel=<s> comp=<range|none>
 * refresh cause=<done|tz|entry|shift|auto> field=<F> prefixLen=<n> prefix="<text>"
 * clamp / expand / expand-skip field=<F> from=<s> to=<s>
 * haptic  field=<F> type=<type> mode=<mode> passed|dropped before=<s> after=<s> <reason>
 * blocked down at=<x,y> | blocked up heldMs=<ms>, then field=<F> line=<n>
 * switch / reset / save / seed ...
 * ```
 *
 * @author Thalys
 */
internal object Spike949Log {
    const val TAG = "Spike949"

    fun log(message: String, cfg: String) {
        Log.d(TAG, "$message cfg=$cfg")
    }
}
