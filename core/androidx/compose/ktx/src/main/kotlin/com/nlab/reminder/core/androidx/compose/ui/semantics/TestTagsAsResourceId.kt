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

package com.nlab.reminder.core.androidx.compose.ui.semantics

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.testTagsAsResourceId

/**
 * Whether [Modifier.testTagsAsResourceId] exposes test tags as resource ids.
 *
 * The app decides the value once at its root. It is read when the semantics of a node are built,
 * so it is expected not to change while the app is running.
 *
 * @author Thalys
 */
val LocalTestTagsAsResourceId = staticCompositionLocalOf { false }

/**
 * Exposes the test tags of this node and its descendants as resource ids
 * when [LocalTestTagsAsResourceId] is true, so that UI tests such as Maestro can find them by id.
 *
 * A popup, a dialog or a bottom sheet is shown in its own window, which does not inherit the flag
 * from the window behind it, so its content needs this modifier too. The same holds for a
 * `ComposeView` inside a View, such as a list item, because it has its own semantics tree.
 */
fun Modifier.testTagsAsResourceId(): Modifier = this then TestTagsAsResourceIdElement

private data object TestTagsAsResourceIdElement : ModifierNodeElement<TestTagsAsResourceIdNode>() {
    override fun create(): TestTagsAsResourceIdNode = TestTagsAsResourceIdNode()

    override fun update(node: TestTagsAsResourceIdNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "testTagsAsResourceId"
    }
}

private class TestTagsAsResourceIdNode :
    Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    SemanticsModifierNode {
    override fun SemanticsPropertyReceiver.applySemantics() {
        if (currentValueOf(LocalTestTagsAsResourceId)) {
            testTagsAsResourceId = true
        }
    }
}
