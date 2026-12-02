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

package com.davils.kheck.core.integrity

/**
 * One line of an integrity chain as [ChainLines.parse] reads it: the seal of a line of the log and the length of
 * that line in bytes; the first line of a chain, its anchor, has the length `0`.
 *
 * @property seal the seal of the line.
 * @property length the length of the sealed line in bytes, as UTF-8, zero or more.
 * @since 2.0.0
 */
public class ChainLine internal constructor(public val seal: LogSeal, public val length: Int) {
    private val values: List<Any> get() = listOf(seal, length)

    /**
     * Compares by value: two [ChainLine] values are equal when their seals and lengths are equal.
     *
     * @param other the object to compare with.
     * @return whether [other] is an equal [ChainLine].
     * @since 2.0.0
     */
    override fun equals(other: Any?): Boolean = other is ChainLine && values == other.values

    /**
     * Returns a hash code consistent with [equals].
     *
     * @return the hash code.
     * @since 2.0.0
     */
    override fun hashCode(): Int = values.hashCode()

    /**
     * Shows the sequence and the length, never the MAC.
     *
     * @return the line as text.
     * @since 2.0.0
     */
    override fun toString(): String = "ChainLine(sequence=${seal.sequence}, length=$length)"
}
