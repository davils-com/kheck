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

import com.davils.kheck.core.sample.RateLimitKey

internal object RateLimitKeySerializer : TextSerializer<RateLimitKey>(
    serialName = "com.davils.kheck.konfig.RateLimitKey",
    expected = "global, logger, level or field:<name>",
) {
    private val constants: Map<String, RateLimitKey> = mapOf(
        "global" to RateLimitKey.Global,
        "logger" to RateLimitKey.PerLogger,
        "level" to RateLimitKey.PerLevel,
    )

    override fun parsed(text: String): RateLimitKey? {
        val field = text.removePrefixOrNull(FIELD_PREFIX)?.takeIf(String::isNotBlank)
        return constants[text] ?: field?.let(RateLimitKey::PerField)
    }

    override fun written(value: RateLimitKey): String = when (value) {
        RateLimitKey.Global -> "global"
        RateLimitKey.PerLogger -> "logger"
        RateLimitKey.PerLevel -> "level"
        is RateLimitKey.PerField -> FIELD_PREFIX + value.name
    }
}
