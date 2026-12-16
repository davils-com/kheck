/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.davils.kheck.core.internal.platform

import com.davils.kore.kheck.record.LogValue
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.native.concurrent.ThreadLocal

@ThreadLocal
private var boundFields: Map<String, LogValue> = emptyMap()

internal actual fun boundContextFields(): Map<String, LogValue> = boundFields

internal actual fun replaceBoundContextFields(fields: Map<String, LogValue>): Map<String, LogValue> {
    val previous = boundFields
    boundFields = fields
    return previous
}

internal actual fun contextBinding(fields: Map<String, LogValue>): CoroutineContext = EmptyCoroutineContext

internal actual fun isInsideSink(): Boolean = false

internal actual fun sinkBinding(): CoroutineContext = EmptyCoroutineContext
