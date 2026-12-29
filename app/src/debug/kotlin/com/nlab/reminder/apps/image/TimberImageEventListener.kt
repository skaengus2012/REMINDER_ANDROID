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

package com.nlab.reminder.apps.image

import coil.EventListener
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.SuccessResult
import timber.log.Timber

/**
 * Logs each Coil image request of the debug app under the `PlaneatImage` tag, so a device check can count the
 * requests per url and see where each result came from (#966): a row that stays composed starts no new request, and a
 * row scrolled back in ends with `MEMORY_CACHE`.
 *
 * @author Thalys
 */
internal object TimberImageEventListener : EventListener {
    override fun onStart(request: ImageRequest) {
        log { "start data=${request.data}" }
    }

    override fun onSuccess(request: ImageRequest, result: SuccessResult) {
        log { "success data=${request.data} source=${result.dataSource}" }
    }

    override fun onError(request: ImageRequest, result: ErrorResult) {
        log { "error data=${request.data} cause=${result.throwable}" }
    }

    override fun onCancel(request: ImageRequest) {
        log { "cancel data=${request.data}" }
    }

    private inline fun log(message: () -> String) {
        Timber.tag(TAG).d(message())
    }

    object Factory : EventListener.Factory {
        override fun create(request: ImageRequest): EventListener = TimberImageEventListener
    }

    private const val TAG = "PlaneatImage"
}
