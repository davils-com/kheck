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

import com.davils.kheck.core.sample.SamplingBuilder
import com.davils.kheck.konfig.SettingsViolationCodes
import com.davils.kheck.konfig.internal.serializer.DurationSerializer
import com.davils.kheck.konfig.internal.shown
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlinx.serialization.Serializable
import kotlin.time.Duration

/**
 * The suppression of repeated records, `deduplication` in the section `sampling`.
 *
 * @property window how long a repeated record is suppressed, such as `30s`; positive and required.
 * @property maxEntries the most distinct records remembered; 1 024 by default.
 * @since 2.0.0
 */
@Serializable
public class DeduplicationSettings(
    @Serializable(with = DurationSerializer::class)
    public val window: Duration = Duration.ZERO,
    public val maxEntries: Int = SamplingBuilder.DEFAULT_MAX_ENTRIES,
) : Validatable {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "window" to window,
            "maxEntries" to maxEntries,
        )

    /**
     * Checks that the window is positive and at least one entry is remembered.
     *
     * @since 2.0.0
     */
    override fun ValidationScope.validate() {
        if (!window.isPositive()) {
            fail(
                property = ::window,
                message = "must be positive, but is $window",
                code = SettingsViolationCodes.INVALID_SAMPLING,
            )
        }
        if (maxEntries < 1) {
            fail(
                property = ::maxEntries,
                message = "must be positive, but is $maxEntries",
                code = SettingsViolationCodes.INVALID_SAMPLING,
            )
        }
    }

    /**
     * Compares by value: two [DeduplicationSettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [DeduplicationSettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is DeduplicationSettings && facts == other.facts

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
    override fun toString(): String = shown(name = "DeduplicationSettings", facts = facts)
}
