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

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.view.Choreographer
import android.view.View
import android.view.ViewParent
import android.view.ViewTreeObserver
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.RecyclerView
import androidx.startup.Initializer
import com.nlab.reminder.apps.startup.EmptyDependencies
import java.util.WeakHashMap

private const val NANOS_PER_MILLI = 1_000_000L
private const val VIEW_CFG = "view"

/**
 * Debug-only hook that logs the View list's focus scroll (`impl=view`) in the same format as the spike list,
 * for the OQ-10 comparison. Never merged.
 *
 * It registers [Application.ActivityLifecycleCallbacks] and adds a global focus change listener to each
 * activity's decor view. When focus enters a view inside a [RecyclerView], it logs every frame for
 * [Spike950ScrollLog.RUN_DURATION_MILLIS] (extended by IME inset changes). It references no class of
 * `core:component:schedulelist` and does nothing until a [RecyclerView] child gets focus.
 *
 * @author Thalys
 */
class Spike950ViewScrollLogInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        val application = context.applicationContext as? Application ?: return
        application.registerActivityLifecycleCallbacks(ViewScrollLogActivityCallbacks())
    }

    override fun dependencies() = EmptyDependencies()
}

private class ViewScrollLogActivityCallbacks : Application.ActivityLifecycleCallbacks {
    private val installedActivities = WeakHashMap<Activity, Boolean>()

    override fun onActivityResumed(activity: Activity) {
        if (installedActivities.put(activity, true) != null) return
        val decorView = activity.window.decorView
        val focusLogger = ViewFocusScrollLogger()
        // Posted so the listener is added once the decor view is attached to the window.
        decorView.post {
            decorView.viewTreeObserver.addOnGlobalFocusChangeListener(
                ViewTreeObserver.OnGlobalFocusChangeListener { _, newFocus -> focusLogger.onFocusChanged(newFocus) }
            )
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}

private class ViewFocusScrollLogger {
    private var activeRun: ViewScrollLogRun? = null

    fun onFocusChanged(newFocus: View?) {
        val focused = newFocus ?: return
        val recyclerView = focused.findAncestorRecyclerView() ?: return
        val row = focused.findDirectChildOf(recyclerView) ?: return
        activeRun?.finish()
        viewScrollRunCount++
        val newRun = ViewScrollLogRun(
            run = viewScrollRunCount,
            recyclerView = recyclerView,
            row = row,
            onFinished = { finishedRun -> onRunFinished(finishedRun) },
        )
        activeRun = newRun
        newRun.start()
    }

    /** Drops the finished run, so nothing keeps its [RecyclerView] and row after the run (LeakCanary). */
    private fun onRunFinished(finishedRun: ViewScrollLogRun) {
        if (activeRun === finishedRun) {
            activeRun = null
        }
    }

    private companion object {
        var viewScrollRunCount: Int = 0
    }
}

/**
 * One logging run for the focused row of a [RecyclerView]. Runs on the main thread.
 *
 * `dy` is the focused row's movement since the previous frame (previous top minus top), as in the Compose logger.
 * It is not taken from [RecyclerView.OnScrollListener], because the focus scroll can come from `scrollToPosition`
 * or from the relayout on a keyboard resize, which report no `dy` to the listener (at most `onScrolled(0, 0)`
 * after the layout).
 */
private class ViewScrollLogRun(
    private val run: Int,
    private val recyclerView: RecyclerView,
    private val row: View,
    private val onFinished: (ViewScrollLogRun) -> Unit,
) : Choreographer.FrameCallback {
    private val counter = Spike950ScrollSegmentCounter()
    private var rowAttachChanged: Boolean = false
    private val rowAttachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {
            rowAttachChanged = true
        }

        override fun onViewDetachedFromWindow(v: View) {
            rowAttachChanged = true
        }
    }
    private var startNanos: Long = -1L
    private var deadlineNanos: Long = 0L
    private var frame: Int = 0
    private var lastIme: Int = 0
    private var previousTop: Int? = null
    private var previousPosition: Int = RecyclerView.NO_POSITION
    private var lastTop: Int? = null
    private var lastBottom: Int? = null
    private var lastViewportBottom: Int = 0
    private var finished: Boolean = false

    fun start() {
        row.addOnAttachStateChangeListener(rowAttachListener)
        lastIme = currentImeBottom()
        // Seeded at the focus change, so frame 0's dy includes movement applied before the first frame.
        if (row.parent === recyclerView) {
            previousTop = row.top
            previousPosition = recyclerView.getChildAdapterPosition(row)
        }
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (finished) return
        if (recyclerView.isAttachedToWindow.not()) {
            // The screen is gone; end now rather than keep the RecyclerView until the deadline.
            finish()
            return
        }
        if (startNanos < 0L) {
            startNanos = frameTimeNanos
            deadlineNanos = frameTimeNanos + Spike950ScrollLog.RUN_DURATION_MILLIS * NANOS_PER_MILLI
        }
        val attached = row.parent === recyclerView
        val position = if (attached) recyclerView.getChildAdapterPosition(row) else RecyclerView.NO_POSITION
        // Row edges relative to the RecyclerView; the visible list bottom is height - paddingBottom.
        val top = if (attached) row.top else null
        val bottom = if (attached) row.bottom else null
        val viewportBottom = recyclerView.height - recyclerView.paddingBottom
        val ime = currentImeBottom()
        if (ime != lastIme) {
            lastIme = ime
            deadlineNanos = frameTimeNanos + Spike950ScrollLog.RUN_DURATION_MILLIS * NANOS_PER_MILLI
        }
        // No dy when the row was detached or reattached since the previous frame. A position change only skips one
        // frame: the shift is counted on the next frame, when the relayout moves the row (as in Compose).
        val rowContinuous = rowAttachChanged.not() && position == previousPosition
        rowAttachChanged = false
        val topBefore = previousTop
        val dy = if (top != null && topBefore != null && rowContinuous) topBefore - top else 0
        previousTop = top
        previousPosition = position
        counter.onFrame(dy)
        Spike950ScrollLog.logFrame(
            impl = Spike950ScrollLog.IMPL_VIEW,
            run = run,
            cfg = VIEW_CFG,
            frame = frame,
            timeMillis = (frameTimeNanos - startNanos) / NANOS_PER_MILLI,
            rowId = position,
            top = top,
            bottom = bottom,
            viewportBottom = viewportBottom,
            ime = ime,
            dy = dy,
        )
        lastTop = top
        lastBottom = bottom
        lastViewportBottom = viewportBottom
        frame++
        if (frameTimeNanos >= deadlineNanos) {
            finish()
        } else {
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** Ends the run: logs the summary, removes its callbacks and listener, and tells the logger to drop it. */
    fun finish() {
        if (finished) return
        finished = true
        Choreographer.getInstance().removeFrameCallback(this)
        row.removeOnAttachStateChangeListener(rowAttachListener)
        Spike950ScrollLog.logSummary(
            impl = Spike950ScrollLog.IMPL_VIEW,
            run = run,
            counter = counter,
            gapBottomPx = lastBottom?.let { lastViewportBottom - it },
            gapTopPx = lastTop?.let { it - recyclerView.paddingTop },
            density = recyclerView.resources.displayMetrics.density,
        )
        onFinished(this)
    }

    private fun currentImeBottom(): Int =
        ViewCompat.getRootWindowInsets(recyclerView)
            ?.let { insets -> insets.getInsets(WindowInsetsCompat.Type.ime()).bottom }
            ?: 0
}

private fun View.findAncestorRecyclerView(): RecyclerView? {
    var current: ViewParent? = this.parent
    var found: RecyclerView? = null
    while (found == null && current != null) {
        val candidate: ViewParent = current
        if (candidate is RecyclerView) {
            found = candidate
        } else {
            current = candidate.parent
        }
    }
    return found
}

/** The ancestor of this view (or this view itself) whose parent is [ancestor], that is the row. */
private fun View.findDirectChildOf(ancestor: ViewParent): View? {
    var child: View = this
    var current: ViewParent? = this.parent
    var found: View? = null
    while (found == null && current != null) {
        val candidate: ViewParent = current
        when {
            candidate === ancestor -> {
                found = child
            }

            candidate is View -> {
                child = candidate
                current = child.parent
            }

            else -> {
                current = null
            }
        }
    }
    return found
}
