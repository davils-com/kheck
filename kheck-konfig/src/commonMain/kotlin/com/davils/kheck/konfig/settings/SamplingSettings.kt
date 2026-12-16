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

import com.davils.kheck.konfig.SettingsViolationCodes
import com.davils.kheck.konfig.internal.nested
import com.davils.kheck.konfig.internal.serializer.LevelSerializer
import com.davils.kheck.konfig.internal.shown
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.kheck.LogLevel
import kotlinx.serialization.Serializable

/**
 * The sampling of records, the section `sampling`; it replaces the sampling the code of the application declared.
 *
 * @property rate the share of records below [alwaysFrom] that is written, from 0 to 1, or `null` for 1.
 * @property alwaysFrom the lowest level that is always written, or `null` for `warn`.
 * @property deduplication the suppression of repeated records, or `null` for none.
 * @property limit the limit of records per time, or `null` for none.
 * @since 2.0.0
 */
@Serializable
public class SamplingSettings(
    public val rate: Double? = null,
    @Serializable(with = LevelSerializer::class)
    public val alwaysFrom: LogLevel? = null,
    public val deduplication: DeduplicationSettings? = null,
    public val limit: RateLimitSettings? = null,
) : Validatable {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "rate" to rate,
            "alwaysFrom" to alwaysFrom,
            "deduplication" to deduplication,
            "limit" to limit,
        )

    /**
     * Checks the rate, the suppression of repeated records and the limit.
     *
     * @since 2.0.0
     */
    override fun ValidationScope.validate() {
        val share = rate
        if (share != null && share !in 0.0..1.0) {
            fail(
                property = ::rate,
                message = "must lie between 0 and 1, but is $share",
                code = SettingsViolationCodes.INVALID_SAMPLING,
            )
        }
        nested(::deduplication, deduplication)
        nested(::limit, limit)
    }

    /**
     * Compares by value: two [SamplingSettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [SamplingSettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is SamplingSettings && facts == other.facts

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
    override fun toString(): String = shown(name = "SamplingSettings", facts = facts)
}
