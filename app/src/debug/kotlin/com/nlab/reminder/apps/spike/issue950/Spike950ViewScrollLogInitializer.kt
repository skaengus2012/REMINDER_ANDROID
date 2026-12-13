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
        activeRun = ViewScrollLogRun(run = viewScrollRunCount, recyclerView = recyclerView, row = row)
            .also { it.start() }
    }

    private companion object {
        var viewScrollRunCount: Int = 0
    }
}

/** One logging run for the focused row of a [RecyclerView]. Runs on the main thread. */
private class ViewScrollLogRun(
    private val run: Int,
    private val recyclerView: RecyclerView,
    private val row: View,
) : Choreographer.FrameCallback {
    private val counter = Spike950ScrollSegmentCounter()
    private var pendingDy: Int = 0
    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
            pendingDy += dy
        }
    }
    private var startNanos: Long = -1L
    private var deadlineNanos: Long = 0L
    private var frame: Int = 0
    private var lastIme: Int = 0
    private var lastTop: Int? = null
    private var lastBottom: Int? = null
    private var lastViewportBottom: Int = 0
    private var finished: Boolean = false

    fun start() {
        recyclerView.addOnScrollListener(scrollListener)
        lastIme = currentImeBottom()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (finished) return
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
        val dy = pendingDy
        pendingDy = 0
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

    fun finish() {
        if (finished) return
        finished = true
        Choreographer.getInstance().removeFrameCallback(this)
        recyclerView.removeOnScrollListener(scrollListener)
        Spike950ScrollLog.logSummary(
            impl = Spike950ScrollLog.IMPL_VIEW,
            run = run,
            counter = counter,
            gapBottomPx = lastBottom?.let { lastViewportBottom - it },
            gapTopPx = lastTop?.let { it - recyclerView.paddingTop },
            density = recyclerView.resources.displayMetrics.density,
        )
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
