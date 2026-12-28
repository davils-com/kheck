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

package com.davils.kheck.katalog.rotation

import com.davils.kheck.katalog.FileSinkViolationCodes
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.size.kibibytes
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlinx.datetime.TimeZone

/**
 * When a file sink rotates its log, as [RotationBuilder] describes it.
 *
 * @property maxSize the largest log before it rotates, or `null` for no rotation by size.
 * @property interval the period of a log, or `null` for no rotation by time.
 * @property zone the time zone of the periods and of the names of archives.
 * @property isRotatedOnStart whether a log that is not empty is archived when the sink opens.
 * @since 2.0.0
 */
public class RotationConfiguration internal constructor(
    public val maxSize: DataSize?,
    public val interval: RotationInterval?,
    public val zone: TimeZone,
    public val isRotatedOnStart: Boolean,
) : Validatable {
    private val values: List<Any?> get() = listOf(maxSize, interval, zone, isRotatedOnStart)

    /**
     * Checks that [maxSize] is at least [MIN_SIZE].
     *
     * @since 2.0.0
     */
    override fun ValidationScope.validate() {
        val size = maxSize ?: return
        if (size < MIN_SIZE) {
            fail(
                property = ::maxSize,
                message = "must be at least $MIN_SIZE, but is $size",
                code = FileSinkViolationCodes.INVALID_SIZE,
            )
        }
    }

    /**
     * Compares by value: two [RotationConfiguration] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [RotationConfiguration].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is RotationConfiguration && values == other.values

    /**
     * Returns a hash code consistent with [equals].
     *
     * @return the hash code.
     * @since 2.0.0
     */
    override fun hashCode(): Int = values.hashCode()

    /**
     * Shows the rotation.
     *
     * @return the configuration as text.
     * @since 2.0.0
     */
    override fun toString(): String =
        "RotationConfiguration(maxSize=${maxSize ?: NONE}, interval=${interval ?: NONE}, zone=${zone.id}, " +
            "isRotatedOnStart=$isRotatedOnStart)"

    /**
     * The limits of a rotation.
     *
     * @since 2.0.0
     */
    public companion object {
        private const val NONE: String = "none"

        /**
         * The smallest [maxSize].
         *
         * @since 2.0.0
         */
        public val MIN_SIZE: DataSize = 1.kibibytes
    }
}
