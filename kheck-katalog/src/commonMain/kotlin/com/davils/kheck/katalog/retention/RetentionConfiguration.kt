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

package com.davils.kheck.katalog.retention

import com.davils.kheck.katalog.FileSinkViolationCodes
import com.davils.kore.core.size.DataSize
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.time.Duration

/**
 * Which archives a file sink keeps, as [RetentionBuilder] describes it.
 *
 * @property maxFiles the most archives kept, or `null` for no limit.
 * @property maxAge the oldest archive kept, or `null` for no limit.
 * @property maxTotalSize the most bytes of all archives, or `null` for no limit.
 * @since 2.0.0
 */
public class RetentionConfiguration internal constructor(
    public val maxFiles: Int?,
    public val maxAge: Duration?,
    public val maxTotalSize: DataSize?,
) : Validatable {
    private val values: List<Any?> get() = listOf(maxFiles, maxAge, maxTotalSize)

    /**
     * Checks that [maxFiles] is not negative and [maxAge] is positive.
     *
     * @since 2.0.0
     */
    override fun ValidationScope.validate() {
        val files = maxFiles
        if (files != null && files < 0) {
            fail(
                property = ::maxFiles,
                message = "must not be negative, but is $files",
                code = FileSinkViolationCodes.INVALID_RETENTION,
            )
        }
        val age = maxAge
        if (age != null && !age.isPositive()) {
            fail(
                property = ::maxAge,
                message = "must be positive, but is $age",
                code = FileSinkViolationCodes.INVALID_RETENTION,
            )
        }
    }

    /**
     * Compares by value: two [RetentionConfiguration] values are equal when every property is equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [RetentionConfiguration].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is RetentionConfiguration && values == other.values

    /**
     * Returns a hash code consistent with [equals].
     *
     * @return the hash code.
     * @since 2.0.0
     */
    override fun hashCode(): Int = values.hashCode()

    /**
     * Shows the retention.
     *
     * @return the configuration as text.
     * @since 2.0.0
     */
    override fun toString(): String =
        "RetentionConfiguration(maxFiles=${maxFiles ?: NONE}, maxAge=${maxAge ?: NONE}, " +
            "maxTotalSize=${maxTotalSize ?: NONE})"

    private companion object {
        private const val NONE: String = "none"
    }
}
