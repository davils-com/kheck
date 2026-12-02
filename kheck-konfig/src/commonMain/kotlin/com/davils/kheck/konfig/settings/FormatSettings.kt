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

import com.davils.kheck.core.format.json.JsonLayout
import com.davils.kheck.core.style.ColorMode
import com.davils.kheck.konfig.SettingsViolationCodes
import com.davils.kheck.konfig.internal.Zones
import com.davils.kheck.konfig.internal.serializer.ColorSerializer
import com.davils.kheck.konfig.internal.serializer.FormatTypeSerializer
import com.davils.kheck.konfig.internal.serializer.LayoutSerializer
import com.davils.kheck.konfig.internal.shown
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlinx.serialization.Serializable

/**
 * How a sink encodes its records, `format` of a sink.
 *
 * @property type `plain` text lines or `json`; `plain` by default.
 * @property layout the JSON layout `standard`, `ecs`, `logstash` or `opentelemetry`, only for `json`; `null` for
 * `standard`.
 * @property colors the colors of plain text: `auto`, `always` or `never`; `null` for `auto`.
 * @property zone the time zone of plain timestamps, such as `UTC` or `Europe/Berlin`, or `null` for the zone of the
 * system.
 * @since 2.0.0
 */
@Serializable
public class FormatSettings(
    @Serializable(with = FormatTypeSerializer::class)
    public val type: FormatType = FormatType.Plain,
    @Serializable(with = LayoutSerializer::class)
    public val layout: JsonLayout? = null,
    @Serializable(with = ColorSerializer::class)
    public val colors: ColorMode? = null,
    public val zone: String? = null,
) : Validatable {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "type" to type,
            "layout" to layout,
            "colors" to colors,
            "zone" to zone,
        )

    /**
     * Checks that the time zone is known.
     *
     * @since 2.0.0
     */
    override fun ValidationScope.validate() {
        val name = zone
        if (name != null && !Zones.isKnown(name)) {
            fail(property = ::zone, message = "names no time zone: $name", code = SettingsViolationCodes.UNKNOWN_ZONE)
        }
    }

    /**
     * Compares by value: two [FormatSettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [FormatSettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is FormatSettings && facts == other.facts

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
    override fun toString(): String = shown(name = "FormatSettings", facts = facts)
}
