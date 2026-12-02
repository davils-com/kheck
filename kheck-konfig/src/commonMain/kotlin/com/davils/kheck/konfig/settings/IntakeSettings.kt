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

import com.davils.kheck.core.sink.LogOverflow
import com.davils.kheck.konfig.internal.serializer.OverflowSerializer
import com.davils.kheck.konfig.internal.shown
import kotlinx.serialization.Serializable

/**
 * The intake, the queue between the loggers and the logging, the section `intake`; it takes effect only when the
 * application starts again.
 *
 * @property capacity the most records waiting, or `null` for 16 384.
 * @property overflow what happens to a record when the intake is full: `drop-oldest`, `drop-newest` or
 * `block:<duration>`; `null` for `drop-oldest`.
 * @since 2.0.0
 */
@Serializable
public class IntakeSettings(
    public val capacity: Int? = null,
    @Serializable(with = OverflowSerializer::class)
    public val overflow: LogOverflow? = null,
) {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "capacity" to capacity,
            "overflow" to overflow,
        )

    /**
     * Compares by value: two [IntakeSettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [IntakeSettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is IntakeSettings && facts == other.facts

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
    override fun toString(): String = shown(name = "IntakeSettings", facts = facts)
}
