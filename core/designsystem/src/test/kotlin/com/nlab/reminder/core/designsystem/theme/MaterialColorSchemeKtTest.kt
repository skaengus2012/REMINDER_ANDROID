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
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class MaterialColorSchemeKtTest {
    @Test
    fun `Given light planeat colors, When convert, Then used roles follow planeat colors`() {
        assertRoles(LightPlaneatColorScheme, LightPlaneatColorScheme.toMaterialColorScheme(isDarkTheme = false))
    }

    @Test
    fun `Given dark planeat colors, When convert, Then used roles follow planeat colors`() {
        assertRoles(DarkPlaneatColorScheme, DarkPlaneatColorScheme.toMaterialColorScheme(isDarkTheme = true))
    }

    @Test
    fun `Given theme, When convert, Then unmapped roles follow material defaults of the theme`() {
        val light = LightPlaneatColorScheme.toMaterialColorScheme(isDarkTheme = false)
        val dark = DarkPlaneatColorScheme.toMaterialColorScheme(isDarkTheme = true)

        assertThat(light.secondary, equalTo(lightColorScheme().secondary))
        assertThat(dark.secondary, equalTo(darkColorScheme().secondary))
    }

    @Test
    fun `Given planeat backgrounds, When find content color, Then return content1`() {
        listOf(
            LightPlaneatColorScheme to false,
            DarkPlaneatColorScheme to true
        ).forEach { (planeatColors, isDarkTheme) ->
            val materialColors = planeatColors.toMaterialColorScheme(isDarkTheme)
            listOf(planeatColors.bg1, planeatColors.bg1Layer, planeatColors.bgDialogSurface).forEach { background ->
                assertThat(materialColors.contentColorFor(background), equalTo(planeatColors.content1))
            }
        }
    }

    private fun assertRoles(planeatColors: PlaneatColorScheme, materialColors: ColorScheme) {
        assertThat(materialColors.primary, equalTo(planeatColors.point1))
        assertThat(materialColors.onPrimary, equalTo(planeatColors.white))
        assertThat(materialColors.error, equalTo(planeatColors.red1))
        assertThat(materialColors.background, equalTo(planeatColors.bg1))
        assertThat(materialColors.onBackground, equalTo(planeatColors.content1))
        assertThat(materialColors.surface, equalTo(planeatColors.bg1))
        assertThat(materialColors.onSurface, equalTo(planeatColors.content1))
        assertThat(materialColors.onSurfaceVariant, equalTo(planeatColors.content2))
        assertThat(materialColors.surfaceContainerLow, equalTo(planeatColors.bgDialogSurface))
        assertThat(materialColors.surfaceContainer, equalTo(planeatColors.bg1Layer))
        assertThat(materialColors.outline, equalTo(planeatColors.bgLine2))
        assertThat(materialColors.outlineVariant, equalTo(planeatColors.bgLine1))
    }
}
