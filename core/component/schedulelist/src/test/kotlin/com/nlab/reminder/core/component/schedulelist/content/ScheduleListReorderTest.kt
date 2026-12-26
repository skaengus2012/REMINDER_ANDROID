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

import com.nlab.reminder.core.component.schedulelist.ui.content.FormBottomLine
import com.nlab.reminder.core.component.schedulelist.ui.content.ItemPositionUpdate
import com.nlab.reminder.core.component.schedulelist.ui.content.ScheduleListItem
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListReorderEffect.EndDrag
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListReorderEffect.PositionUpdate
import com.nlab.reminder.core.component.schedulelist.content.ScheduleListReorderEffect.Show
import com.nlab.reminder.core.kotlin.toNonNegativeInt
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.nullValue
import org.hamcrest.CoreMatchers.sameInstance
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Test

/**
 * @author Thalys
 */
class ScheduleListReorderTest {
    private val a = genContentItem()
    private val b = genContentItem()
    private val c = genContentItem()
    private val headline = ScheduleListItem.Headline(text = "All")
    private val keyA = keyOf(a)
    private val keyB = keyOf(b)
    private val keyC = keyOf(c)

    private fun keyOf(item: ScheduleListItem.Content): Any = scheduleListItemKeys(listOf(item)).single()

    private fun shown(vararg items: ScheduleListItem, restore: Boolean = false) = ScheduleListDisplay.Shown(
        items = items.toList(),
        keys = scheduleListItemKeys(items.toList()),
        replayStamp = 0,
        restoreScrollPosition = restore
    )

    private fun idleWith(vararg items: ScheduleListItem): ScheduleListReorder =
        ScheduleListReorder().offer(shown(*items)).reorder

    private fun ScheduleListReorder.shownItems(): List<ScheduleListItem> =
        (display as ScheduleListDisplay.Shown).items

    @Test
    fun `Given idle, When a display offered, Then it is shown`() {
        val display = shown(a, b)
        val step = ScheduleListReorder().offer(display)
        assertThat(step.reorder.display, equalTo(display))
        assertThat(step.effects, equalTo(listOf(Show(display))))
    }

    @Test
    fun `Given a shown Content row, When drag started, Then it is dragged`() {
        val reorder = idleWith(headline, a, b).startDrag(keyA)
        assertThat(reorder?.drag, equalTo(ScheduleListReorderDrag(key = keyA, settling = false, moved = false)))
    }

    @Test
    fun `Given a key that is not a shown Content row, When drag started, Then it is rejected`() {
        val reorder = idleWith(headline, a)
        assertThat(reorder.startDrag("Headline"), nullValue())
        assertThat(reorder.startDrag("missing"), nullValue())
        assertThat(ScheduleListReorder().startDrag(keyA), nullValue())
    }

    @Test
    fun `Given a drag running or settling, When another drag started, Then it is rejected`() {
        val dragging = idleWith(a, b).startDrag(keyA)!!
        assertThat(dragging.startDrag(keyB), nullValue())
        assertThat(dragging.drop().reorder.startDrag(keyB), nullValue())
    }

    @Test
    fun `Given a drag, When moved to a movable row, Then the dragged row is moved there, not swapped`() {
        val moved = idleWith(a, b, c).startDrag(keyA)!!.move(key = keyA, targetKey = keyC)!!
        assertThat(moved.shownItems(), equalTo(listOf(b, c, a)))
        assertThat(moved.drag?.moved, equalTo(true))
        assertThat((moved.display as ScheduleListDisplay.Shown).restoreScrollPosition, equalTo(false))
    }

    @Test
    fun `Given a drag, When moved up, Then the dragged row is inserted before the target`() {
        val moved = idleWith(a, b, c).startDrag(keyC)!!.move(key = keyC, targetKey = keyA)!!
        assertThat(moved.shownItems(), equalTo(listOf(c, a, b)))
    }

    @Test
    fun `Given movable types, When moved onto each, Then Content, Form, GroupHeader and SubGroupHeader take the move`() {
        val form = ScheduleListItem.Form(newScheduleSource = null, formBottomLine = FormBottomLine.Type1)
        val group = ScheduleListItem.GroupHeader(title = "G", subTitle = "")
        val subGroup = ScheduleListItem.SubGroupHeader(title = "S")
        listOf(form, group, subGroup, b).forEach { target ->
            val items = listOf(a, target)
            val targetKey = scheduleListItemKeys(items)[1]
            val moved = idleWith(*items.toTypedArray()).startDrag(keyA)!!.move(key = keyA, targetKey = targetKey)
            assertThat(moved?.shownItems(), equalTo(listOf(target, a)))
        }
    }

    @Test
    fun `Given a row that is not movable, When moved onto it, Then it is rejected`() {
        val reorder = idleWith(headline, a).startDrag(keyA)!!
        assertThat(reorder.move(key = keyA, targetKey = "Headline"), nullValue())
        val clearable = ScheduleListItem.ClearableCompletedSubHeadline(completedScheduleCount = 1.toNonNegativeInt())
        val withClearable = idleWith(a, clearable).startDrag(keyA)!!
        assertThat(withClearable.move(key = keyA, targetKey = "ClearableCompletedSubHeadline"), nullValue())
    }

    @Test
    fun `Given stale keys, When moved, Then it is rejected`() {
        val reorder = idleWith(a, b).startDrag(keyA)!!
        assertThat(reorder.move(key = keyB, targetKey = keyA), nullValue())
        assertThat(reorder.move(key = keyA, targetKey = "missing"), nullValue())
        assertThat(reorder.move(key = keyA, targetKey = keyA), nullValue())
        assertThat(idleWith(a, b).move(key = keyA, targetKey = keyB), nullValue())
    }

    @Test
    fun `Given a drag without a move, When dropped, Then it settles and emits the shown order once`() {
        val step = idleWith(a, b).startDrag(keyA)!!.drop()
        assertThat(step.reorder.drag, equalTo(ScheduleListReorderDrag(key = keyA, settling = true, moved = false)))
        assertThat(step.effects, equalTo(listOf(PositionUpdate(ItemPositionUpdate(snapshot = listOf(a, b))))))
        assertThat(step.reorder.drop().effects, equalTo(emptyList()))
    }

    @Test
    fun `Given a moved drag, When dropped, Then the local order is emitted`() {
        val step = idleWith(a, b).startDrag(keyA)!!.move(key = keyA, targetKey = keyB)!!.drop()
        assertThat(step.effects, equalTo(listOf(PositionUpdate(ItemPositionUpdate(snapshot = listOf(b, a))))))
    }

    @Test
    fun `Given settling, When moved, Then it is rejected`() {
        val settling = idleWith(a, b).startDrag(keyA)!!.drop().reorder
        assertThat(settling.move(key = keyA, targetKey = keyB), nullValue())
    }

    @Test
    fun `Given settling without a new list, When settled, Then the local order stays`() {
        val settled = idleWith(a, b).startDrag(keyA)!!.move(key = keyA, targetKey = keyB)!!.drop().reorder.settle()
        assertThat(settled.reorder.drag, nullValue())
        assertThat(settled.reorder.shownItems(), equalTo(listOf(b, a)))
        assertThat(settled.effects, equalTo(emptyList()))
    }

    @Test
    fun `Given a drag, When a list arrives, Then the drag ends at once, emits the local order and keeps the list`() {
        val dragging = idleWith(a, b, c).startDrag(keyA)!!.move(key = keyA, targetKey = keyB)!!
        val newDisplay = shown(c, b, a)
        val step = dragging.offer(newDisplay)
        assertThat(step.reorder.drag, equalTo(ScheduleListReorderDrag(key = keyA, settling = true, moved = true)))
        assertThat(step.reorder.pending, equalTo(newDisplay))
        assertThat(step.reorder.shownItems(), equalTo(listOf(b, a, c)))
        assertThat(
            step.effects,
            equalTo(listOf(EndDrag, PositionUpdate(ItemPositionUpdate(snapshot = listOf(b, a, c)))))
        )
    }

    @Test
    fun `Given a forced end, When settled, Then the new list is shown`() {
        val newDisplay = shown(c, b, a)
        val settled = idleWith(a, b, c).startDrag(keyA)!!.offer(newDisplay).reorder.settle()
        assertThat(settled.reorder.drag, nullValue())
        assertThat(settled.reorder.pending, nullValue())
        assertThat(settled.reorder.display, equalTo(newDisplay))
        assertThat(settled.effects, equalTo(listOf(Show(newDisplay))))
    }

    @Test
    fun `Given lists arriving while settling, When settled, Then only the latest is shown and nothing is emitted again`() {
        val first = shown(c, b, a)
        val hidden = ScheduleListDisplay.Hidden
        val latest = shown(b, c)
        val settling = idleWith(a, b, c).startDrag(keyA)!!.offer(first).reorder
        val afterHidden = settling.offer(hidden)
        val afterLatest = afterHidden.reorder.offer(latest)
        assertThat(afterHidden.effects, equalTo(emptyList()))
        assertThat(afterLatest.effects, equalTo(emptyList()))
        assertThat(afterLatest.reorder.shownItems(), equalTo(listOf(a, b, c)))
        assertThat(afterLatest.reorder.settle().effects, equalTo(listOf(Show(latest))))
    }

    @Test
    fun `Given a dropped drag, When a Hidden display arrives, Then it waits for the settle`() {
        val settling = idleWith(a, b).startDrag(keyA)!!.drop().reorder
        val step = settling.offer(ScheduleListDisplay.Hidden)
        assertThat(step.reorder.display, equalTo(shown(a, b)))
        assertThat(step.reorder.settle().reorder.display, equalTo(ScheduleListDisplay.Hidden))
    }

    @Test
    fun `Given idle, When settled or dropped, Then nothing happens`() {
        val idle = idleWith(a)
        assertThat(idle.settle(), equalTo(ScheduleListReorderStep(idle)))
        assertThat(idle.drop(), equalTo(ScheduleListReorderStep(idle)))
    }

    @Test
    fun `Given a drag that moved a row, When disposed, Then the local order is emitted and the drag cleared`() {
        val step = idleWith(a, b).startDrag(keyA)!!.move(key = keyA, targetKey = keyB)!!.dispose()
        assertThat(step.reorder.drag, nullValue())
        assertThat(step.effects, equalTo(listOf(PositionUpdate(ItemPositionUpdate(snapshot = listOf(b, a))))))
    }

    @Test
    fun `Given a drag that moved nothing, When disposed, Then nothing is emitted`() {
        val step = idleWith(a, b).startDrag(keyA)!!.dispose()
        assertThat(step.reorder.drag, nullValue())
        assertThat(step.effects, equalTo(emptyList()))
    }

    @Test
    fun `Given settling with a pending list, When disposed, Then the pending list is shown`() {
        val newDisplay = shown(b, a)
        val step = idleWith(a, b).startDrag(keyA)!!.offer(newDisplay).reorder.dispose()
        assertThat(step.reorder.drag, nullValue())
        assertThat(step.reorder.display, equalTo(newDisplay))
        assertThat(step.effects, equalTo(listOf(Show(newDisplay))))
    }

    @Test
    fun `Given idle, When disposed, Then nothing happens`() {
        val idle = idleWith(a)
        assertThat(idle.dispose(), equalTo(ScheduleListReorderStep(idle)))
    }

    @Test
    fun `Given a drag, When asked, Then the dragged and busy flags follow the phase`() {
        val idle = idleWith(a, b)
        val dragging = idle.startDrag(keyA)!!
        val settling = dragging.drop().reorder
        assertThat(idle.isIdle, equalTo(true))
        assertThat(idle.isDragging, equalTo(false))
        assertThat(dragging.isIdle, equalTo(false))
        assertThat(dragging.isDragging, equalTo(true))
        assertThat(settling.isDragging, equalTo(false))
        assertThat(settling.isIdle, equalTo(false))
        assertThat(dragging.draggedKey, equalTo(keyA))
        assertThat(settling.draggedKey, equalTo(keyA))
        assertThat(idle.draggedKey, nullValue())
    }

    @Test
    fun `Given a shown list, When keys read, Then they are the list keys of the shown order`() {
        val moved = idleWith(headline, a, b).startDrag(keyA)!!.move(key = keyA, targetKey = keyB)!!
        assertThat(moved.shownKeys, equalTo(scheduleListItemKeys(listOf(headline, b, a))))
        assertThat(ScheduleListReorder().shownKeys, equalTo(emptyList()))
    }

    @Test
    fun `Given a schedule shown twice, When the dragged row would pass its twin, Then the move is rejected`() {
        val twin = a.copy(isLineVisible = false)
        val x = genContentItem()
        val keyTwin = scheduleListItemKeys(listOf(a, x, twin))[2]
        val dragging = idleWith(a, x, twin).startDrag(keyA)!!
        // After [x, twin, a] the key of the dragged row would become the twin's, so the drag would follow the twin.
        assertThat(dragging.move(key = keyA, targetKey = keyTwin), nullValue())
        assertThat(dragging.move(key = keyA, targetKey = keyOf(x))?.shownItems(), equalTo(listOf(x, a, twin)))
    }

    @Test
    fun `Given a forced end, When the finger is lifted, Then nothing is emitted again`() {
        val forcedEnd = idleWith(a, b).startDrag(keyA)!!.offer(shown(b, a)).reorder
        val step = forcedEnd.drop()
        assertThat(step.reorder, equalTo(forcedEnd))
        assertThat(step.effects, equalTo(emptyList()))
    }

    @Test
    fun `Given a drag that is not dropped, When settled, Then nothing happens`() {
        val dragging = idleWith(a, b).startDrag(keyA)!!
        assertThat(dragging.settle(), equalTo(ScheduleListReorderStep(dragging)))
    }

    @Test
    fun `Given the same shown list, When the drag starts and drops, Then the keys are not computed again`() {
        val idle = idleWith(a, b)
        val dragging = idle.startDrag(keyA)!!
        assertThat(dragging.shownKeys, sameInstance(idle.shownKeys))
        assertThat(dragging.drop().reorder.shownKeys, sameInstance(idle.shownKeys))
    }

    @Test
    fun `Given rows that take no move, When asked, Then each is not movable`() {
        listOf(
            ScheduleListItem.BottomAppbarPadding,
            ScheduleListItem.ClearableCompletedSubHeadline(completedScheduleCount = 1.toNonNegativeInt()),
            ScheduleListItem.FooterForm(formBottomLine = FormBottomLine.Type1),
            headline,
            ScheduleListItem.HeadlinePadding,
        ).forEach { item -> assertThat(isScheduleListItemMovable(item), equalTo(false)) }
    }

    @Test
    fun `Given a drag whose row is not shown, When moved, Then it is rejected`() {
        val dragOfA = ScheduleListReorderDrag(key = keyA, settling = false, moved = false)
        val hidden = ScheduleListReorder(display = ScheduleListDisplay.Hidden, drag = dragOfA)
        assertThat(hidden.move(key = keyA, targetKey = keyB), nullValue())
        val withoutA = ScheduleListReorder(display = shown(b, c), drag = dragOfA)
        assertThat(withoutA.move(key = keyA, targetKey = keyB), nullValue())
    }

    @Test
    fun `Given a drag over a hidden list, When a list arrives, Then an empty order is emitted`() {
        val dragOfA = ScheduleListReorderDrag(key = keyA, settling = false, moved = false)
        val step = ScheduleListReorder(display = ScheduleListDisplay.Hidden, drag = dragOfA).offer(shown(a))
        assertThat(step.effects, equalTo(listOf(EndDrag, PositionUpdate(ItemPositionUpdate(snapshot = emptyList())))))
    }
}
