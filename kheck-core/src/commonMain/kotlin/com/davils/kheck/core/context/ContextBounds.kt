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

package com.davils.kheck.core.context

import com.davils.kore.kheck.Limits
import com.davils.kore.kheck.record.LogValue

internal fun Map<String, LogValue>.bounded(): Map<String, LogValue> {
    val isWithin = size <= Limits.MAX_FIELDS && keys.all { name -> name.isAcceptable() }
    if (isWithin) return this
    val kept = LinkedHashMap<String, LogValue>()
    for ([name, value] in this) {
        if (kept.size == Limits.MAX_FIELDS) break
        if (name.isAcceptable()) kept[name] = value
    }
    return kept
}

private fun String.isAcceptable(): Boolean = isNotBlank() && length <= Limits.MAX_NAME_LENGTH
