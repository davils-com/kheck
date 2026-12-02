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

import com.davils.kheck.katalog.retention.RetentionBuilder
import com.davils.kheck.konfig.internal.serializer.DataSizeSerializer
import com.davils.kheck.konfig.internal.serializer.DurationSerializer
import com.davils.kheck.konfig.internal.shown
import com.davils.kore.core.size.DataSize
import kotlinx.serialization.Serializable
import kotlin.time.Duration

/**
 * Which archives a file sink keeps, `retention` of a file sink; a value set to `null` lifts that limit.
 *
 * @property maxFiles the most archives kept; 30 by default, `null` for no limit.
 * @property maxAge the oldest archive kept, such as `90d`; 30 days by default, `null` for no limit.
 * @property maxTotalSize the most bytes of all archives, such as `2 GiB`; `null`, no limit, by default.
 * @since 2.0.0
 */
@Serializable
public class RetentionSettings(
    public val maxFiles: Int? = RetentionBuilder.DEFAULT_MAX_FILES,
    @Serializable(with = DurationSerializer::class)
    public val maxAge: Duration? = RetentionBuilder.DEFAULT_MAX_AGE,
    @Serializable(with = DataSizeSerializer::class)
    public val maxTotalSize: DataSize? = null,
) {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "maxFiles" to maxFiles,
            "maxAge" to maxAge,
            "maxTotalSize" to maxTotalSize,
        )

    /**
     * Compares by value: two [RetentionSettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [RetentionSettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is RetentionSettings && facts == other.facts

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
    override fun toString(): String = shown(name = "RetentionSettings", facts = facts)
}
