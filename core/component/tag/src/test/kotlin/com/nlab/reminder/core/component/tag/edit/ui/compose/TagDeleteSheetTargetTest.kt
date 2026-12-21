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

package com.nlab.reminder.core.component.tag.edit.ui.compose

import com.nlab.reminder.core.component.tag.edit.TagEditState
import com.nlab.reminder.core.component.tag.edit.genDeleteState
import com.nlab.reminder.core.component.tag.edit.genRenameState
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Doohyun
 */
class TagDeleteSheetTargetTest {
    /**
     * Delete: targets itself.
     * Processing of delete: keeps targeting the delete.
     */
    @Test
    fun `Given delete or processing delete, Then sheet targets the delete`() {
        val delete = genDeleteState()
        fun verify(state: TagEditState) {
            assertThat(state.deleteSheetTargetOrNull(), equalTo(delete))
        }

        verify(delete)
        verify(TagEditState.Processing(delete))
    }

    /**
     * Processing other than delete, or neither delete nor processing: no target.
     */
    @Test
    fun `Given state without delete, Then sheet has no target`() {
        fun verify(state: TagEditState) {
            assertThat(state.deleteSheetTargetOrNull(), nullValue())
        }

        verify(TagEditState.Processing(genRenameState()))
        verify(TagEditState.None)
    }
}
