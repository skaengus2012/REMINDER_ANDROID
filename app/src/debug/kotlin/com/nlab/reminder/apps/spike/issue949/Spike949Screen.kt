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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.designsystem.compose.theme.PlaneatTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private const val AUTO_REFRESH_INTERVAL_MILLIS = 3_000L

/**
 * The #949 spike screen: header switches and buttons, a readout for the focused field and the five fields.
 * Never merged.
 *
 * @author Thalys
 */
@Composable
internal fun Spike949Screen(
    state: Spike949State,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    Spike949AutoRefreshEffect(state = state)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PlaneatTheme.colors.bg1)
            .statusBarsPadding()
    ) {
        Spike949Header(
            state = state,
            onPrefixModeClick = {
                focusManager.clearFocus()
                state.togglePrefixMode()
            },
            onClearFocusClick = { focusManager.clearFocus() },
            onResetClick = {
                focusManager.clearFocus()
                state.reset()
            },
            onSeedClick = {
                state.onSeedResult("seed started")
                coroutineScope.launch {
                    val result = runCatching { Spike949ViewSeeder(context).seed(timings = state.timings) }
                    state.onSeedResult(
                        result.getOrElse { throwable ->
                            "seed failed ${throwable::class.java.simpleName}: ${throwable.message}"
                        }
                    )
                }
            },
        )
        Spike949Readout(state = state)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.fields.forEach { field ->
                key(field) {
                    Spike949FieldItem(field = field, state = state)
                }
            }
            // Room to scroll the last fields above the keyboard.
            Spacer(modifier = Modifier.height(240.dp))
        }
    }
}

/** `Auto: 3s` cycles the time zone every 3 s, so prefix refreshes happen while typing and composing (C12). */
@Composable
private fun Spike949AutoRefreshEffect(state: Spike949State) {
    LaunchedEffect(state.autoRefresh) {
        if (state.autoRefresh == Spike949AutoRefresh.OFF) return@LaunchedEffect
        while (true) {
            delay(AUTO_REFRESH_INTERVAL_MILLIS)
            state.cycleTimeZone(cause = "auto")
        }
    }
}

@Composable
private fun Spike949Header(
    state: Spike949State,
    onPrefixModeClick: () -> Unit,
    onClearFocusClick: () -> Unit,
    onResetClick: () -> Unit,
    onSeedClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Spike949Chip(text = "Prefix: ${state.prefixMode.label}", onClick = onPrefixModeClick)
            Spike949Chip(text = "Refresh: ${state.refreshMode.label}", onClick = state::toggleRefreshMode)
            Spike949Chip(text = "Haptic: ${state.hapticMode.label}", onClick = state::toggleHapticMode)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Spike949Chip(text = "Expand: ${state.expandMode.label}", onClick = state::toggleExpandMode)
            Spike949Chip(text = "Shift: ${state.shiftMode.label}", onClick = state::toggleShiftMode)
            Spike949Chip(text = "Done: ${if (state.completed) "On" else "Off"}", onClick = state::toggleCompleted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Spike949Chip(text = "TZ: ${state.timeZone.label}", onClick = { state.cycleTimeZone() })
            Spike949Chip(text = "Entry: ${state.entry.label}", onClick = state::toggleEntry)
            Spike949Chip(text = "Auto: ${state.autoRefresh.label}", onClick = state::toggleAutoRefresh)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Spike949Chip(text = "Save", onClick = state::save)
            Spike949Chip(text = "Clear focus", onClick = onClearFocusClick)
            Spike949Chip(text = "Reset", onClick = onResetClick)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Spike949Chip(text = "Seed View items", onClick = onSeedClick)
        }
    }
}

@Composable
private fun Spike949Chip(
    text: String,
    onClick: () -> Unit,
) {
    // clickable is not focusable in touch mode, so tapping a chip keeps the field's focus and keyboard.
    BasicText(
        text = text,
        modifier = Modifier
            .border(width = 1.dp, color = PlaneatTheme.colors.bgLine2, shape = RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        style = PlaneatTheme.typography.bodySmall.copy(color = PlaneatTheme.colors.content1),
    )
}

/**
 * The focused field's state text with tags in brackets, selection, composition and prefix length, then the switch
 * values (the log `cfg`), the shift numbers and the last action, haptic, blocked tap, save and seed.
 */
@Composable
private fun Spike949Readout(state: Spike949State) {
    val field = state.focusedField
    val focusLine = if (field == null) {
        "focus=none"
    } else {
        val textFieldState = field.textFieldState
        val selection = textFieldState.selection
        val described = Spike949Tags.describe(
            text = textFieldState.text,
            base = field.base,
            tags = field.tags,
            selectionStart = selection.start,
            selectionEnd = selection.end,
        )
        "focus=${field.label} text=\"$described\" sel=${selection.describe()} " +
            "comp=${textFieldState.composition?.describe() ?: "none"} prefixLen=${field.prefix.length}"
    }
    val shift = state.baselineShift
    val shiftLine = String.format(
        Locale.US,
        "shift px=%d ascent=%.1f m=%.4f (Compose) / %.4f (Raw)",
        shift.shiftPx,
        shift.ascentPx,
        shift.composeMultiplier,
        shift.rawMultiplier,
    )
    val lines = listOf(
        focusLine,
        "cfg=${state.configLabel} ${state.prefixInputsLabel}",
        shiftLine,
        "action: ${state.lastAction}",
        "haptic: ${state.lastHaptic}",
        "tap: ${state.lastBlockedTap}",
        "save: ${state.lastSave}",
        "seed: ${state.lastSeed}",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 6.dp),
    ) {
        lines.forEach { line ->
            BasicText(
                text = line,
                style = PlaneatTheme.typography.bodySmall.copy(color = PlaneatTheme.colors.content2),
                overflow = TextOverflow.Ellipsis,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun Spike949FieldItem(
    field: Spike949FieldState,
    state: Spike949State,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText(
            text = "${field.label} · ${field.id.description}",
            style = PlaneatTheme.typography.bodySmall.copy(color = PlaneatTheme.colors.content3),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(color = PlaneatTheme.colors.bg1Layer, shape = RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Spike949Field(field = field, state = state, modifier = Modifier.fillMaxWidth())
        }
    }
}
