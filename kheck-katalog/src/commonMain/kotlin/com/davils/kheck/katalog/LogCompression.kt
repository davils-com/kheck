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

/**
 * How a file sink compresses the archives it rotates; the active log is never compressed.
 *
 * @since 2.0.0
 */
public sealed interface LogCompression {
    /**
     * Keeps archives as they are.
     *
     * @since 2.0.0
     */
    public object None : LogCompression {
        /**
         * Names the choice.
         *
         * @return `None`.
         * @since 2.0.0
         */
        override fun toString(): String = "None"
    }

    /**
     * Compresses archives as gzip (RFC 1952) into `<archive>.gz`, then deletes the uncompressed archive; the default.
     *
     * On the JVM and Kotlin/Native the archive is deflated as it is read at [level], on Kotlin/Native by the zlib of
     * the platform. On WebAssembly the archive is compressed by the `CompressionStream` of the runtime, which knows no
     * level and holds the archive in memory; where it is missing, the archive stays uncompressed and the diagnostics
     * report it. A compression that fails leaves the archive uncompressed and is tried again when the sink opens.
     *
     * @property level the level of the deflation, from [MIN_LEVEL], the fastest, to [MAX_LEVEL], the smallest.
     * @since 2.0.0
     */
    public class Gzip(public val level: Int = DEFAULT_LEVEL) : LogCompression {
        /**
         * Compares by value: two [Gzip] values are equal when their levels are equal.
         *
         * @param other the object to compare with.
         * @return whether [other] is an equal [Gzip].
         * @since 2.0.0
         */
        override fun equals(other: Any?): Boolean = other is Gzip && level == other.level

        /**
         * Returns a hash code consistent with [equals].
         *
         * @return the hash code.
         * @since 2.0.0
         */
        override fun hashCode(): Int = level

        /**
         * Shows the level.
         *
         * @return the choice as text.
         * @since 2.0.0
         */
        override fun toString(): String = "Gzip(level=$level)"

        /**
         * The levels of gzip.
         *
         * @since 2.0.0
         */
        public companion object {
            /**
             * The fastest level.
             *
             * @since 2.0.0
             */
            public const val MIN_LEVEL: Int = 1

            /**
             * The level that compresses most.
             *
             * @since 2.0.0
             */
            public const val MAX_LEVEL: Int = 9

            /**
             * The default level, a balance of speed and size.
             *
             * @since 2.0.0
             */
            public const val DEFAULT_LEVEL: Int = 6
        }
    }
}
