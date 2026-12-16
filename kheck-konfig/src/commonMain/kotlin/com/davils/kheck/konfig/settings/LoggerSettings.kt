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

import com.davils.kheck.konfig.internal.serializer.LevelSerializer
import com.davils.kheck.konfig.internal.shown
import com.davils.kore.kheck.LogLevel
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The settings of one logger, the entry under its name in `loggers`; a value left out keeps what the code of the
 * application declared.
 *
 * @property level the lowest level the logger writes, such as `debug`, or `null` for the level of the logging.
 * @property isAdditive whether the records also go to the sinks of the logging, or `null` for `true`.
 * @property isCallerIncluded whether records name the class and line that logged them, or `null` for the default.
 * @property sinks the names of the sinks the logger writes to besides those of the logging.
 * @since 2.0.0
 */
@Serializable
public class LoggerSettings(
    @Serializable(with = LevelSerializer::class)
    public val level: LogLevel? = null,
    @SerialName("additive")
    public val isAdditive: Boolean? = null,
    @SerialName("caller")
    public val isCallerIncluded: Boolean? = null,
    public val sinks: List<String> = emptyList(),
) {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "level" to level,
            "isAdditive" to isAdditive,
            "isCallerIncluded" to isCallerIncluded,
            "sinks" to sinks,
        )

    /**
     * Compares by value: two [LoggerSettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [LoggerSettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is LoggerSettings && facts == other.facts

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
    override fun toString(): String = shown(name = "LoggerSettings", facts = facts)
}
