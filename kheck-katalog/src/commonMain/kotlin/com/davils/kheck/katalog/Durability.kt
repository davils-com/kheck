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

import kotlin.time.Duration

/**
 * When a file sink makes what it wrote durable, so that a crash of the process or of the host keeps it.
 *
 * Making a write durable is a flush of the provider of katalog: on a local disk the data is forced to the device, in
 * the origin private file system of a browser the appends are committed. What was not yet made durable can be lost by
 * a crash, and the last line can be cut; a cut line or a chain that does not match the log is set aside into an
 * archive when the sink opens again.
 *
 * @since 2.0.0
 */
public sealed interface Durability {
    /**
     * Makes every batch durable before the sink takes the next one, the log before its integrity chain; the safest
     * choice and the default, at the cost of one flush per batch.
     *
     * @since 2.0.0
     */
    public object EachBatch : Durability {
        /**
         * Names the choice.
         *
         * @return `EachBatch`.
         * @since 2.0.0
         */
        override fun toString(): String = "EachBatch"
    }

    /**
     * Makes what was written durable at most [interval] after it was written, on the scope of the file system of
     * katalog, and when the logging flushes or closes.
     *
     * @property interval the longest time written data stays volatile; positive, at most one hour.
     * @since 2.0.0
     */
    public class Interval(public val interval: Duration) : Durability {
        /**
         * Compares by value: two [Interval] values are equal when their intervals are equal.
         *
         * @param other the object to compare with.
         * @return whether [other] is an equal [Interval].
         * @since 2.0.0
         */
        override fun equals(other: Any?): Boolean = other is Interval && interval == other.interval

        /**
         * Returns a hash code consistent with [equals].
         *
         * @return the hash code.
         * @since 2.0.0
         */
        override fun hashCode(): Int = interval.hashCode()

        /**
         * Shows the interval.
         *
         * @return the choice as text.
         * @since 2.0.0
         */
        override fun toString(): String = "Interval($interval)"
    }

    /**
     * Makes what was written durable only when the logging flushes or closes; the fastest choice, which can lose
     * everything since the last flush.
     *
     * @since 2.0.0
     */
    public object OnClose : Durability {
        /**
         * Names the choice.
         *
         * @return `OnClose`.
         * @since 2.0.0
         */
        override fun toString(): String = "OnClose"
    }
}
