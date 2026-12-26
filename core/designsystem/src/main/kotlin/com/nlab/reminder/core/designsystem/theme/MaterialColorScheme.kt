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

package com.nlab.reminder.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme

/**
 * Maps planeat colors to the material color roles used by material components.
 * Roles not listed here follow the material defaults of the theme.
 *
 * @author Doohyun
 */
internal fun PlaneatColorScheme.toMaterialColorScheme(isDarkTheme: Boolean): ColorScheme {
    val defaultColorScheme = if (isDarkTheme) darkColorScheme() else lightColorScheme()
    return defaultColorScheme.copy(
        primary = point1,
        onPrimary = white,
        error = red1,
        background = bg1,
        onBackground = content1,
        surface = bg1,
        onSurface = content1,
        onSurfaceVariant = content2,
        surfaceContainerLow = bgDialogSurface,
        surfaceContainer = bg1Layer,
        outline = bgLine2,
        outlineVariant = bgLine1,
    )
}
