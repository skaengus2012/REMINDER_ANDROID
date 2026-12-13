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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.nlab.reminder.core.designsystem.compose.theme.PlaneatTheme

/**
 * The #950 spike screen: header switches, a readout line and the `LazyColumn` under test. Never merged.
 *
 * @author Thalys
 */
@Composable
internal fun Spike950Screen(
    state: Spike950State,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PlaneatTheme.colors.bg1)
            .statusBarsPadding()
    ) {
        Spike950Header(
            state = state,
            onClearFocusClick = { focusManager.clearFocus() },
            onResetClick = {
                focusManager.clearFocus()
                state.reset()
            },
        )
        Spike950Readout(state = state, listState = listState)
        Spike950ComposeScrollLogger(state = state, listState = listState)
        Box(
            // Same inset handling as ScheduleListContent: imePadding on the list container.
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items = state.rows, key = { row -> row.id }) { row ->
                    Spike950Row(row = row, state = state)
                }
            }
        }
    }
}

@Composable
private fun Spike950Header(
    state: Spike950State,
    onClearFocusClick: () -> Unit,
    onResetClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Spike950Chip(text = "Render: ${state.rendering.label}", onClick = state::toggleRendering)
            Spike950Chip(text = "Detect: ${state.detector.label}", onClick = state::toggleDetector)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Spike950Chip(text = "Disable: ${state.disableMode.label}", onClick = state::toggleDisableMode)
            Spike950Chip(
                text = "Row BIV: ${if (state.rowBringIntoView) "On" else "Off"}",
                onClick = state::toggleRowBringIntoView
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Spike950Chip(text = "Clear focus", onClick = onClearFocusClick)
            Spike950Chip(text = "Reset data", onClick = onResetClick)
        }
    }
}

@Composable
private fun Spike950Chip(
    text: String,
    onClick: () -> Unit,
) {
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
 * Focused row and field, selection, drag state, first visible item, IME bottom inset, the switch values
 * (the log `cfg`) and the summary of the last focus scroll.
 */
@Composable
private fun Spike950Readout(
    state: Spike950State,
    listState: LazyListState,
) {
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    val focus = state.focusedRowId
        ?.let { rowId -> "%02d/%s".format(rowId, state.focusedField?.label ?: "-") }
        ?: "none"
    val drag = state.draggingRowId?.let { rowId -> "%02d".format(rowId) } ?: "none"
    val text = buildString {
        append("focus=").append(focus)
        append(" sel=").append(state.focusedSelectionLabel)
        append(" drag=").append(drag)
        append(" first=").append(listState.firstVisibleItemIndex)
        append('/').append(listState.firstVisibleItemScrollOffset)
        append(" ime=").append(imeBottom)
        append('\n')
        append("cfg=").append(state.configLabel)
        append('\n')
        append("last: ").append(state.lastScrollSummary)
    }
    BasicText(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 6.dp),
        style = PlaneatTheme.typography.bodySmall.copy(color = PlaneatTheme.colors.content2),
    )
}
