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

import com.davils.kheck.katalog.rotation.RotationBuilder
import com.davils.kheck.katalog.rotation.RotationInterval
import com.davils.kheck.konfig.SettingsViolationCodes
import com.davils.kheck.konfig.internal.Zones
import com.davils.kheck.konfig.internal.serializer.DataSizeSerializer
import com.davils.kheck.konfig.internal.serializer.IntervalSerializer
import com.davils.kheck.konfig.internal.shown
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * When a file sink rotates its log, `rotation` of a file sink; a value set to `null` turns that rotation off.
 *
 * @property maxSize the largest log before it rotates, such as `64 MiB`; 32 MiB by default, `null` for no rotation by
 * size.
 * @property interval `hourly` or `daily`; `daily` by default, `null` for no rotation by time.
 * @property zone the time zone of the periods and of the dates of archives, or `null` for the zone of the system.
 * @property isRotatedOnStart whether a log that is not empty is archived when the application starts.
 * @since 2.0.0
 */
@Serializable
public class RotationSettings(
    @Serializable(with = DataSizeSerializer::class)
    public val maxSize: DataSize? = RotationBuilder.DEFAULT_MAX_SIZE,
    @Serializable(with = IntervalSerializer::class)
    public val interval: RotationInterval? = RotationInterval.Daily,
    public val zone: String? = null,
    @SerialName("onStart")
    public val isRotatedOnStart: Boolean = false,
) : Validatable {
    private val facts: List<Pair<String, Any?>>
        get() = listOf(
            "maxSize" to maxSize,
            "interval" to interval,
            "zone" to zone,
            "isRotatedOnStart" to isRotatedOnStart,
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
     * Compares by value: two [RotationSettings] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [RotationSettings].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is RotationSettings && facts == other.facts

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
    override fun toString(): String = shown(name = "RotationSettings", facts = facts)
}
