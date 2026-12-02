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

package com.davils.kheck.konfig.settings

import com.davils.kheck.core.sample.RateLimitKey
import com.davils.kheck.konfig.SettingsViolationCodes
import com.davils.kheck.konfig.internal.serializer.DurationSerializer
import com.davils.kheck.konfig.internal.serializer.RateLimitKeySerializer
import com.davils.kheck.konfig.internal.shown
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlinx.serialization.Serializable
import kotlin.time.Duration

/**
 * A limit of the records written per time, `limit` in the section `sampling`.
 *
 * @property records the most records per period; positive and required.
 * @property per the period, such as `1s`; positive and required.
 * @property key what the limit counts apart: `global`, `logger`, `level` or `field:<name>`; `global` by default.
 * @since 2.0.0
 */
@Serializable
public class RateLimitSettings(
    public val records: Int = 0,
    @Serializable(with = DurationSerializer::class)
    public val per: Duration = Duration.ZERO,
    @Serializable(with = RateLimitKeySerializer::class)
    public val key: RateLimitKey = RateLimitKey.Global,
) : Validatable {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "records" to records,
            "per" to per,
            "key" to key,
        )

    /**
     * Checks that the count and the period are positive.
     *
     * @since 2.0.0
     */
    override fun ValidationScope.validate() {
        if (records < 1) {
            fail(
                property = ::records,
                message = "must be positive, but is $records",
                code = SettingsViolationCodes.INVALID_SAMPLING,
            )
        }
        if (!per.isPositive()) {
            fail(
                property = ::per,
                message = "must be positive, but is $per",
                code = SettingsViolationCodes.INVALID_SAMPLING,
            )
        }
    }

    /**
     * Compares by value: two [RateLimitSettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [RateLimitSettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is RateLimitSettings && facts == other.facts

    /**
     * Returns a hash code consistent with [equals].
     *
     * @return the hash code.
     * @since 2.0.0
     */
    override fun hashCode(): Int = facts.hashCode()

    /**
     * Shows the settings; a secret shows as redacted.
     *
     * @return the settings as text.
     * @since 2.0.0
     */
    override fun toString(): String = shown(name = "RateLimitSettings", facts = facts)
}
