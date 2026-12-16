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

import com.davils.kheck.konfig.internal.nested
import com.davils.kheck.konfig.internal.serializer.LevelSerializer
import com.davils.kheck.konfig.internal.shown
import com.davils.konfig.core.restart.RequiresRestart
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.kheck.LogLevel
import kotlinx.serialization.Serializable

/**
 * The logging of an application as a configuration file reads it, the configuration `logging` of konfig, such as
 * `logging.yaml`. Every section left out keeps what the code of the application declared; a section in the file
 * replaces that section of the code, and a sink or logger in the file adds one of that name.
 *
 * @property level the lowest level of the logging, such as `info`, or `null` for the level of the code.
 * @property loggers the loggers by name, such as `com.example.inventory`.
 * @property masking the masking, or `null` for that of the code.
 * @property sampling the sampling, or `null` for that of the code.
 * @property intake the intake, or `null` for that of the code; a change waits for a restart.
 * @property enrichment the fields every record carries, or `null` for those of the code.
 * @property sinks the console and file sinks by name, each with its `type`.
 * @since 2.0.0
 */
@Serializable
public class LoggingSettings(
    @Serializable(with = LevelSerializer::class)
    public val level: LogLevel? = null,
    public val loggers: Map<String, LoggerSettings> = emptyMap(),
    public val masking: MaskingSettings? = null,
    public val sampling: SamplingSettings? = null,
    @RequiresRestart
    public val intake: IntakeSettings? = null,
    public val enrichment: EnrichmentSettings? = null,
    public val sinks: Map<String, SinkSettings> = emptyMap(),
) : Validatable {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "level" to level,
            "loggers" to loggers,
            "masking" to masking,
            "sampling" to sampling,
            "intake" to intake,
            "enrichment" to enrichment,
            "sinks" to sinks,
        )

    /**
     * Checks every section and every sink, so that a file that would fail is refused before it is applied.
     *
     * @since 2.0.0
     */
    override fun ValidationScope.validate() {
        nested(::masking, masking)
        nested(::sampling, sampling)
        each(::sinks, sinks) { sink -> with(sink) { validate() } }
    }

    /**
     * Compares by value: two [LoggingSettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [LoggingSettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is LoggingSettings && facts == other.facts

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
    override fun toString(): String = shown(name = "LoggingSettings", facts = facts)
}
