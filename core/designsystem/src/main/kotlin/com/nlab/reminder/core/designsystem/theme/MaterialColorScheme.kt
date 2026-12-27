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

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme

/**
 * Material color schemes built from the planeat colors, for the roles used by material components.
 * Roles not listed here follow the material defaults of the theme.
 *
 * @author Doohyun
 */
internal val LightMaterialColorScheme = lightColorScheme(
    primary = LightPlaneatColorScheme.point1,
    onPrimary = LightPlaneatColorScheme.white,
    error = LightPlaneatColorScheme.red1,
    background = LightPlaneatColorScheme.bg1,
    onBackground = LightPlaneatColorScheme.content1,
    surface = LightPlaneatColorScheme.bg1,
    onSurface = LightPlaneatColorScheme.content1,
    onSurfaceVariant = LightPlaneatColorScheme.content2,
    surfaceContainerLow = LightPlaneatColorScheme.bgDialogSurface,
    surfaceContainer = LightPlaneatColorScheme.bg1Layer,
    outline = LightPlaneatColorScheme.bgLine2,
    outlineVariant = LightPlaneatColorScheme.bgLine1,
)

internal val DarkMaterialColorScheme = darkColorScheme(
    primary = DarkPlaneatColorScheme.point1,
    onPrimary = DarkPlaneatColorScheme.white,
    error = DarkPlaneatColorScheme.red1,
    background = DarkPlaneatColorScheme.bg1,
    onBackground = DarkPlaneatColorScheme.content1,
    surface = DarkPlaneatColorScheme.bg1,
    onSurface = DarkPlaneatColorScheme.content1,
    onSurfaceVariant = DarkPlaneatColorScheme.content2,
    surfaceContainerLow = DarkPlaneatColorScheme.bgDialogSurface,
    surfaceContainer = DarkPlaneatColorScheme.bg1Layer,
    outline = DarkPlaneatColorScheme.bgLine2,
    outlineVariant = DarkPlaneatColorScheme.bgLine1,
)
