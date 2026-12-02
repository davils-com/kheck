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

package com.davils.kheck.konfig.internal.serializer

import com.davils.kheck.katalog.Durability
import kotlin.time.Duration

internal object DurabilitySerializer : TextSerializer<Durability>(
    serialName = "com.davils.kheck.konfig.Durability",
    expected = "each-batch, on-close or a duration",
) {
    private val constants: Map<String, Durability> =
        mapOf("each-batch" to Durability.EachBatch, "on-close" to Durability.OnClose)

    override fun parsed(text: String): Durability? {
        val interval = Duration.parseOrNull(text)
        return constants[text] ?: interval?.let(Durability::Interval)
    }

    override fun written(value: Durability): String = when (value) {
        Durability.EachBatch -> "each-batch"
        Durability.OnClose -> "on-close"
        is Durability.Interval -> value.interval.toString()
    }
}
