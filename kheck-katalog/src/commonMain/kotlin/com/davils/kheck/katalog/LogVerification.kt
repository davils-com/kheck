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

package com.davils.kheck.katalog

import com.davils.katalog.core.file.FileFailure
import com.davils.katalog.core.path.Path
import com.davils.kheck.core.integrity.IntegrityReport

/**
 * The result of [verifyLog]: the report of the integrity chain, or why the log or its chain could not be read.
 *
 * @since 2.0.0
 */
public sealed interface LogVerification {
    /**
     * The log and its chain were read and checked.
     *
     * @property report the report of the chain: intact, tampered, incomplete or malformed.
     * @since 2.0.0
     */
    public class Verified(public val report: IntegrityReport) : LogVerification {
        private val facts: List<Any> get() = listOf(report)

        /**
         * Compares by value: two [Verified] values are equal when their reports are equal.
         *
         * @param other the object to compare with.
         * @return whether [other] is an equal [Verified].
         * @since 2.0.0
         */
        override fun equals(other: Any?): Boolean = other is Verified && facts == other.facts

        /**
         * Returns a hash code consistent with [equals].
         *
         * @return the hash code.
         * @since 2.0.0
         */
        override fun hashCode(): Int = facts.hashCode()

        /**
         * Shows the report.
         *
         * @return the result as text.
         * @since 2.0.0
         */
        override fun toString(): String = "Verified($report)"
    }

    /**
     * The log or its chain could not be read, such as when one of them is missing.
     *
     * @property path the file that could not be read.
     * @property failure why it could not be read.
     * @since 2.0.0
     */
    public class Unreadable(public val path: Path, public val failure: FileFailure) : LogVerification {
        private val facts: List<Any> get() = listOf(path, failure)

        /**
         * Compares by value: two [Unreadable] values are equal when their paths and failures are equal.
         *
         * @param other the object to compare with.
         * @return whether [other] is an equal [Unreadable].
         * @since 2.0.0
         */
        override fun equals(other: Any?): Boolean = other is Unreadable && facts == other.facts

        /**
         * Returns a hash code consistent with [equals].
         *
         * @return the hash code.
         * @since 2.0.0
         */
        override fun hashCode(): Int = facts.hashCode()

        /**
         * Shows the path and the failure.
         *
         * @return the result as text.
         * @since 2.0.0
         */
        override fun toString(): String = "Unreadable($path, $failure)"
    }

    /**
     * The log is larger than the limit of the verification, or its archive inflates beyond it, or it is compressed
     * on a platform that cannot inflate gzip; nothing was checked.
     *
     * @property path the log.
     * @property maxSize the limit of the verification in bytes.
     * @since 2.0.0
     */
    public class Unchecked(public val path: Path, public val maxSize: Long) : LogVerification {
        private val facts: List<Any> get() = listOf(path, maxSize)

        /**
         * Compares by value: two [Unchecked] values are equal when their paths and limits are equal.
         *
         * @param other the object to compare with.
         * @return whether [other] is an equal [Unchecked].
         * @since 2.0.0
         */
        override fun equals(other: Any?): Boolean = other is Unchecked && facts == other.facts

        /**
         * Returns a hash code consistent with [equals].
         *
         * @return the hash code.
         * @since 2.0.0
         */
        override fun hashCode(): Int = facts.hashCode()

        /**
         * Shows the path and the limit.
         *
         * @return the result as text.
         * @since 2.0.0
         */
        override fun toString(): String = "Unchecked($path, maxSize=$maxSize)"
    }
}
