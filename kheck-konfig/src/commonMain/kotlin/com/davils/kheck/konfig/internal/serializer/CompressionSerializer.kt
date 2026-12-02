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

import com.davils.kheck.katalog.LogCompression

internal object CompressionSerializer : TextSerializer<LogCompression>(
    serialName = "com.davils.kheck.konfig.LogCompression",
    expected = "none, gzip or gzip:<level>",
) {
    private val constants: Map<String, LogCompression> =
        mapOf("none" to LogCompression.None, "gzip" to LogCompression.Gzip())

    override fun parsed(text: String): LogCompression? {
        val level = text.removePrefixOrNull(GZIP_PREFIX)?.toIntOrNull()
        return constants[text] ?: level?.let(LogCompression::Gzip)
    }

    override fun written(value: LogCompression): String = when (value) {
        LogCompression.None -> "none"
        is LogCompression.Gzip -> GZIP_PREFIX + value.level
    }
}
