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

import com.davils.kheck.core.sink.LogOverflow
import kotlin.time.Duration

internal object OverflowSerializer : TextSerializer<LogOverflow>(
    serialName = "com.davils.kheck.konfig.LogOverflow",
    expected = "drop-oldest, drop-newest or block:<duration>",
) {
    private val constants: Map<String, LogOverflow> =
        mapOf("drop-oldest" to LogOverflow.DropOldest, "drop-newest" to LogOverflow.DropNewest)

    override fun parsed(text: String): LogOverflow? {
        val maxWait = text.removePrefixOrNull(BLOCK_PREFIX)?.let(Duration::parseOrNull)
        return constants[text] ?: maxWait?.let(LogOverflow::Block)
    }

    override fun written(value: LogOverflow): String = when (value) {
        LogOverflow.DropOldest -> "drop-oldest"
        LogOverflow.DropNewest -> "drop-newest"
        is LogOverflow.Block -> BLOCK_PREFIX + value.maxWait
    }
}
